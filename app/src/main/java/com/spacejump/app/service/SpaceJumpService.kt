package com.spacejump.app.service

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.SystemClock
import android.os.Build
import androidx.core.app.NotificationCompat
import android.view.accessibility.AccessibilityEvent
import com.spacejump.app.R
import com.spacejump.app.agent.Pilot
import com.spacejump.app.agent.AgentStatus
import com.spacejump.app.agent.AppMatch
import com.spacejump.app.agent.Hearing
import com.spacejump.app.data.AppSettings
import com.spacejump.app.data.SecretStore
import com.spacejump.app.model.BackedUpPlanner
import com.spacejump.app.model.OpenRouterPlanner
import com.spacejump.app.phone.AccessibilityPhone
import com.spacejump.app.phone.PaymentApps
import com.spacejump.app.phone.PaymentPolicy
import android.view.accessibility.AccessibilityWindowInfo
import com.spacejump.app.speech.SpeechListener
import com.spacejump.app.ui.MainActivity
import com.spacejump.app.ui.StatusOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The accessibility service: it reads and drives the screen, draws the status pill, and while
 * a session runs, listens and hands what it hears to the agent loop.
 */
class SpaceJumpService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: SpaceJumpService? = null
            private set

        private const val CHANNEL = "session"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.spacejump.app.STOP_SESSION"
        private const val IDLE_STOP_MS = 5 * 60_000L
        /** The banner warns this long before the idle stop. */
        private const val IDLE_WARN_MS = 30_000L
    }

    private var scope: CoroutineScope? = null
    private var pilot: Pilot? = null
    private lateinit var payments: PaymentPolicy
    private var disabling = false
    private var phone: AccessibilityPhone? = null
    private var speech: SpeechListener? = null
    private var speaker: Speaker? = null
    private var knownApps: List<AppMatch.App> = emptyList()
    private var overlay: StatusOverlay? = null

    private val stopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            stopSession()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        disabling = false
        payments = PaymentApps.policy(this)
        instance = this
        SessionBus.serviceConnected.value = true
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(stopReceiver, IntentFilter(ACTION_STOP), Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(stopReceiver, IntentFilter(ACTION_STOP))
        }
        if (protectedAppVisible()) turnOffAccess()
    }

    // Only inspect package identities while idle. Never start a voice session for detection.
    private fun protectedAppVisible(): Boolean =
        payments.protects(rootInActiveWindow?.packageName?.toString()) || windows.any {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && payments.protects(it.root?.packageName?.toString())
        }

    fun reloadPaymentApps() {
        if (disabling) return
        stopSession()
        payments = PaymentApps.policy(this)
        if (protectedAppVisible()) turnOffAccess()
    }

    fun turnOffAccess() {
        if (disabling) return
        disabling = true
        phone?.invalidate()
        try {
            disableSelf()
        } finally {
            stopSession()
            instance = null
            SessionBus.serviceConnected.value = false
            SessionBus.add("SpaceJump accessibility switch-off requested")
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (disabling || !::payments.isInitialized || event == null) return
        val changed = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        if (payments.protects(event.packageName?.toString()) || (changed && protectedAppVisible())) {
            turnOffAccess()
            return
        }
        phone?.noteEvent()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        stopSession()
        try {
            unregisterReceiver(stopReceiver)
        } catch (e: IllegalArgumentException) {
            // It was never registered.
        }
        instance = null
        SessionBus.serviceConnected.value = false
        super.onDestroy()
    }

    /** Starts listening and acting. Returns a problem to show the user, or null when it started. */
    fun startSession(): String? {
        if (pilot != null) return null
        if (disabling) return "Turn on accessibility after leaving the excluded app"
        payments = PaymentApps.policy(this)
        if (protectedAppVisible()) {
            turnOffAccess()
            return "Close excluded apps before starting SpaceJump"
        }
        val hands = AccessibilityPhone(this, payments, ::stopSession, ::turnOffAccess)
        val key = SecretStore(this).openRouterKey
        if (key.isBlank()) return "Add your OpenRouter API key first"
        val settings = AppSettings(this)
        val main = OpenRouterPlanner(settings.primaryModel, key)
        val backupId = settings.fallbackModel
        val backup = if (backupId.isBlank() || backupId == settings.primaryModel) null else OpenRouterPlanner(backupId, key)

        startForegroundNotice()

        val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = sessionScope
        val statusOverlay = StatusOverlay(this, onStop = { pilot?.stop() }, onCancel = { pilot?.cancelCountdown() })
        overlay = statusOverlay
        statusOverlay.show()

        val voice = Speaker(
            this, settings.language,
            onSpeaking = { text -> speech?.speaking = text },
            onVoices = { telugu ->
                pilot?.speaksTelugu = telugu
                if (!telugu) SessionBus.add("This phone has no Telugu voice, so replies are in English")
            },
        )
        speaker = voice

        phone = hands
        val planner = BackedUpPlanner(main, backup, note = { SessionBus.add(it) })
        val agent = Pilot(
            phone = hands,
            planner = planner,
            scope = sessionScope,
            onStatus = { status ->
                SessionBus.status.value = status
                statusOverlay.update(status)
            },
            log = { SessionBus.add(it) },
            selfPkg = packageName,
            onStep = { what, detail -> SessionBus.step(what, detail) },
            speak = { text -> voice.say(text) },
        )
        pilot = agent

        val activity = SessionActivity(SystemClock.elapsedRealtime())
        fun heardSpeech() {
            activity.speech(SystemClock.elapsedRealtime())
            statusOverlay.keepScreenOn(true)
        }

        val listener = SpeechListener(
            context = this,
            language = settings.language,
            onPartial = { text ->
                heardSpeech()
                SessionBus.heard.value = text
                statusOverlay.updateHeard(text)
                agent.onHeard(text, final = false)
            },
            onFinal = { text, others ->
                if (text.isNotBlank()) {
                    heardSpeech()
                    SessionBus.heard.value = text
                    statusOverlay.updateHeard(text)
                }
                agent.onHeard(text, final = true, alsoHeard = others)
            },
            onProblem = { problem ->
                SessionBus.add(problem)
                statusOverlay.update(AgentStatus(com.spacejump.app.agent.Phase.ERROR, "Speech", problem))
            },
            onNote = { note -> SessionBus.add(note) },
            choose = { guesses -> Hearing.pick(guesses, knownApps) },
            onBargeIn = {
                voice.quiet()
                SessionBus.add("You spoke over me, so I stopped talking")
            },
            onVoice = {
                // While a video or music plays, its own sound would pause the work: wait for words instead.
                val audio = getSystemService(AudioManager::class.java)
                if (audio?.isMusicActive != true) {
                    heardSpeech()
                    agent.onVoice()
                }
            },
            onSpeechEnd = { activity.speechEnded(SystemClock.elapsedRealtime()) },
        )
        speech = listener
        listener.start()
        sessionScope.launch {
            knownApps = hands.installedApps()
            listener.bias = Hearing.biasing(knownApps)
        }

        SessionBus.timeline.value = emptyList()
        sessionScope.launch { planner.warm() }
        sessionScope.launch {
            var warned = false
            while (true) {
                delay(5_000)
                val now = SystemClock.elapsedRealtime()
                statusOverlay.keepScreenOn(activity.keepScreenOn(now))
                val quiet = activity.quietTime(now, agent.busy)
                if (quiet > IDLE_STOP_MS) {
                    SessionBus.add("No speech for 5 minutes, so the session stopped")
                    stopSession()
                    break
                }
                if (quiet > IDLE_STOP_MS - IDLE_WARN_MS) {
                    if (!warned) {
                        warned = true
                        statusOverlay.update(
                            AgentStatus(com.spacejump.app.agent.Phase.LISTENING, "Still listening?", "I'll stop in 30 seconds if I hear nothing")
                        )
                    }
                } else if (warned) {
                    warned = false
                    statusOverlay.update(SessionBus.status.value)
                }
            }
        }

        voice.say("I'm listening.")
        SessionBus.running.value = true
        SessionBus.add("Session started with ${main.name}" + (backup?.let { ", backup ${it.name}" } ?: ""))
        return null
    }

    fun stopSession() {
        if (pilot == null) return
        speech?.stop()
        speech = null
        speaker?.shutdown()
        speaker = null
        pilot?.shutdown()
        pilot = null
        phone?.invalidate()
        phone = null
        scope?.cancel()
        scope = null
        overlay?.hide()
        overlay = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
        SessionBus.running.value = false
        SessionBus.status.value = AgentStatus.idle
        SessionBus.heard.value = ""
        SessionBus.add("Session stopped")
    }

    private fun startForegroundNotice() {
        val manager = getSystemService(NotificationManager::class.java)
        // Notification channels exist only on Android 8.0 (API 26) and newer.
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                android.app.NotificationChannel(
                    CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val flags = if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), flags
        )
        val stop = PendingIntent.getBroadcast(
            this, 1, Intent(ACTION_STOP).setPackage(packageName), flags
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_spacejump)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(R.drawable.ic_stat_spacejump, "Stop", stop)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        // The three-argument overload and microphone service type are API 29+ only.
        startForeground(NOTIFICATION_ID, notification)
    }
}
