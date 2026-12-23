package com.spacejump.app.phone

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.view.Display
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.spacejump.app.agent.AppMatch
import com.spacejump.app.agent.Guard
import com.spacejump.app.model.Dir
import com.spacejump.app.model.Move
import com.spacejump.app.model.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AccessibilityPhone(
    private val service: AccessibilityService,
    private val payments: PaymentPolicy,
    private val stopSession: () -> Unit,
    private val disableAccess: () -> Unit,
) : PhoneControl {
    private var invalid = false

    fun invalidate() {
        invalid = true
        readings.clear()
    }

    private fun appPackages() = service.windows
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        .map { it.root?.packageName?.toString() }

    private fun stopForPayment(protectedApp: Boolean = false): Nothing {
        if (!invalid) {
            invalidate()
            if (protectedApp) disableAccess() else stopSession()
        }
        throw PhoneException(if (protectedApp) "SpaceJump stopped for an excluded app." else "SpaceJump stopped. Handle payments yourself.")
    }

    private fun checkWindows() {
        val active = frontPackage()
        val apps = appPackages()
        if (invalid || payments.protects(active) || apps.any(payments::protects)) stopForPayment(protectedApp = true)
        if (!payments.permits(active, apps)) {
            throw PhoneException("Cannot verify the active app")
        }
    }

    private fun checkPackage(pkg: String?) {
        if (payments.protects(pkg)) stopForPayment(protectedApp = true)
        if (pkg.isNullOrBlank()) throw PhoneException("Unknown app")
    }

    private fun checkNode(node: AccessibilityNodeInfo) {
        checkWindows()
        checkPackage(node.packageName?.toString())
    }


    @Volatile
    private var lastEventAt = 0L
    private var lastShotAt = 0L
    private var apps: List<Pair<String, String>>? = null
    private val readings = LinkedHashMap<Long, Reading>()

    /** Called by the service for every accessibility event, so [waitQuiet] knows when the screen settles. */
    fun noteEvent() {
        lastEventAt = SystemClock.elapsedRealtime()
    }

    private fun bounds(): Rect = Rect(service.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds)

    override suspend fun capture(includeImage: Boolean): Screen {
        val size = bounds()
        val (roots, active) = roots(size)
        checkWindows()
        roots.forEach { checkPackage(it.packageName?.toString()) }
        val reading = withContext(Dispatchers.Default) { ScreenReader(size).read(roots) }
        checkWindows()
        if (Guard.paymentScreen(reading.elements)) stopForPayment()
        val pkgs = roots.map { it.packageName?.toString().orEmpty() }.filter { it.isNotEmpty() }.distinct()
        val pkg = active.ifEmpty { pkgs.firstOrNull().orEmpty() }
        val takenAt = SystemClock.elapsedRealtimeNanos()
        readings[takenAt] = reading
        while (readings.size > 4) readings.remove(readings.keys.first())
        val label = if (pkgs.size > 1) pkgs.joinToString(" and ") { labelOf(it) } + ", split screen" else labelOf(pkg)
        return Screen(
            widthPx = size.width(),
            heightPx = size.height(),
            elements = reading.elements,
            appLabel = label,
            pkg = pkg,
            keyboard = service.windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD },
            jpeg = if (includeImage) shot(size) else null,
            takenAt = takenAt,
            pkgs = pkgs.ifEmpty { listOf(pkg) },
        )
    }

    /**
     * The windows to read: both apps when the screen is split, otherwise the active one. Right
     * after an app opens, Android can briefly report no active window, so this retries for a
     * moment and falls back to the largest app window instead of failing.
     */
    private suspend fun roots(size: Rect): Pair<List<AccessibilityNodeInfo>, String> {
        repeat(ROOT_TRIES) {
            val apps = appWindows()
            val active = service.rootInActiveWindow
            val activePkg = active?.packageName?.toString().orEmpty()
            val panes = SplitState.panes(apps.map { it.first }, size.width(), size.height())
            if (panes.size >= 2) {
                val roots = panes.mapNotNull { pane -> apps.firstOrNull { it.first == pane }?.second }
                if (roots.size >= 2) return roots to activePkg
            }
            if (active != null) return listOf(active) to activePkg
            apps.maxByOrNull { it.first.area }?.let { return listOf(it.second) to it.first.pkg }
            delay(ROOT_RETRY_MS)
        }
        throw PhoneException("Can't read the screen right now")
    }

    private fun appWindows(): List<Pair<Win, AccessibilityNodeInfo>> = service.windows.mapNotNull { w ->
        if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) return@mapNotNull null
        val root = w.root ?: return@mapNotNull null
        val r = Rect()
        w.getBoundsInScreen(r)
        Win(Win.Kind.APP, root.packageName?.toString().orEmpty(), r.left, r.top, r.right, r.bottom) to root
    }

    private fun windowsNow(): List<Win> = service.windows.map { w ->
        val r = Rect()
        w.getBoundsInScreen(r)
        val kind = when (w.type) {
            AccessibilityWindowInfo.TYPE_APPLICATION -> Win.Kind.APP
            AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> Win.Kind.DIVIDER
            else -> Win.Kind.OTHER
        }
        val pkg = if (kind == Win.Kind.APP) w.root?.packageName?.toString().orEmpty() else ""
        Win(kind, pkg, r.left, r.top, r.right, r.bottom)
    }

    private fun splitNow(): Boolean {
        val b = bounds()
        return SplitState.isSplit(windowsNow(), b.width(), b.height())
    }

    override suspend fun fingerprint(): Int = capture(includeImage = false).fingerprint

    override suspend fun screenshot(): ByteArray? = shot(bounds())

    override suspend fun waitQuiet() {
        val start = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - start < QUIET_MAX_MS) {
            if (SystemClock.elapsedRealtime() - lastEventAt >= QUIET_GAP_MS) return
            delay(60)
        }
    }

    override suspend fun perform(move: Move, screen: Screen) {
        checkWindows()
        screen.pkgs.forEach(::checkPackage)
        if (Guard.paymentAction(move, screen)) stopForPayment()
        when (move) {
            is Move.Tap -> {
                val e = screen.element(move.id) ?: throw PhoneException("No element ${move.id} on this screen")
                val node = readings[screen.takenAt]?.nodes?.get(move.id)
                if (e.editable || node == null || !clickNode(node)) tap(e.cx.toFloat(), e.cy.toFloat())
            }
            is Move.TapAt -> tap(screen.px(move.gx).toFloat(), screen.py(move.gy).toFloat())
            is Move.Type -> type(move.text, move.submit, screen)
            is Move.Scroll -> {
                val scroller = readings[screen.takenAt]?.scroller
                if (!scrollNode(scroller, move.dir)) scroll(move.dir)
            }
            is Move.Launch -> launch(move.app, beside = false)
            is Move.Search -> search(move.app, move.query)
            is Move.Split -> split(move.app)
            Move.Back -> global(AccessibilityService.GLOBAL_ACTION_BACK, "Back")
            Move.Home -> global(AccessibilityService.GLOBAL_ACTION_HOME, "Home")
            Move.Recents -> {
                global(AccessibilityService.GLOBAL_ACTION_RECENTS, "Recent apps")
                delay(350)
            }
            is Move.Pause, is Move.Plan, is Move.Reply, is Move.Finish -> Unit
        }
        noteEvent()
    }

    // ---- touch ----

    private suspend fun clickNode(node: AccessibilityNodeInfo): Boolean {
        if (!node.refresh() || !node.isVisibleToUser || !node.isEnabled) return false
        val target = generateSequence(node) { it.parent }.take(4).firstOrNull { it.isClickable } ?: return false
        checkNode(target)
        if (!target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return false
        delay(60)
        return true
    }

    private suspend fun scrollNode(node: AccessibilityNodeInfo?, dir: Dir): Boolean {
        if (node == null || !node.refresh()) return false
        val action = when (dir) {
            Dir.DOWN, Dir.RIGHT -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            Dir.UP, Dir.LEFT -> AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        if (dir == Dir.LEFT || dir == Dir.RIGHT) return false
        checkNode(node)
        if (!node.performAction(action)) return false
        delay(150)
        return true
    }

    private suspend fun tap(x: Float, y: Float) {
        stroke(Path().apply { moveTo(x, y) }, 50)
        delay(60)
    }

    private suspend fun scroll(dir: Dir) {
        val b = bounds()
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        val p = Path()
        when (dir) {
            Dir.DOWN -> { p.moveTo(w / 2, h * 0.75f); p.lineTo(w / 2, h * 0.28f) }
            Dir.UP -> { p.moveTo(w / 2, h * 0.28f); p.lineTo(w / 2, h * 0.75f) }
            Dir.RIGHT -> { p.moveTo(w * 0.85f, h / 2); p.lineTo(w * 0.15f, h / 2) }
            Dir.LEFT -> { p.moveTo(w * 0.15f, h / 2); p.lineTo(w * 0.85f, h / 2) }
        }
        stroke(p, 300)
        delay(120)
    }

    private suspend fun stroke(path: Path, ms: Long) {
        checkWindows()
        val done = suspendCancellableCoroutine<Boolean> { cont ->
            val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, ms)).build()
            val sent = service.dispatchGesture(g, object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(false)
                }
            }, null)
            if (!sent && cont.isActive) cont.resume(false)
        }
        if (!done) throw PhoneException("The touch was interrupted")
    }

    private fun global(action: Int, what: String) {
        checkWindows()
        if (!service.performGlobalAction(action)) throw PhoneException("$what didn't work here")
    }

    // ---- text ----

    private suspend fun type(text: String, submit: Boolean, screen: Screen) {
        val field = service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: focusOnlyField(screen)
            ?: throw PhoneException("No text field is selected: tap one first")
        if (field.isPassword) throw PhoneException("SpaceJump never types passwords. Please type it yourself")
        // The field's old text is replaced, not added to: typing the same name again into a search
        // box that already holds it used to make "NameName" and nothing matched.
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        checkNode(field)
        if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            throw PhoneException("This field won't take text")
        }
        delay(100)
        if (submit) checkNode(field)
        if (submit && !field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) {
            throw PhoneException("Typed, but this keyboard has no action key to press")
        }
    }

    private suspend fun focusOnlyField(screen: Screen): AccessibilityNodeInfo? {
        val reading = readings[screen.takenAt] ?: return null
        val fields = screen.elements.filter { it.editable }
        if (fields.size != 1) return null
        val node = reading.nodes[fields[0].id] ?: return null
        if (!node.refresh()) return null
        checkNode(node)
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        checkNode(node)
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        delay(250)
        return service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: node
    }

    // ---- apps ----

    private fun installed(): List<Pair<String, String>> {
        apps?.let { return it }
        val pm = service.packageManager
        val list = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL
        ).map { it.loadLabel(pm).toString() to it.activityInfo.packageName }.distinctBy { it.second }
        apps = list
        return list
    }

    override suspend fun appNames(): List<String> = installed().map { it.first }

    override suspend fun installedApps(): List<AppMatch.App> = installed().map { AppMatch.App(it.first, it.second) }

    private fun match(name: String): AppMatch.Result =
        AppMatch.find(name, installed().map { AppMatch.App(it.first, it.second) })

    /** The package for an app name the user said, allowing for speech getting it slightly wrong. */
    private fun resolve(name: String): String {
        var result = match(name)
        if (result == AppMatch.Result.None) {
            apps = null
            result = match(name)
        }
        return when (result) {
            is AppMatch.Result.Found -> result.app.pkg
            is AppMatch.Result.Unsure -> throw PhoneException(
                "\"$name\" could be " + result.choices.joinToString(" or ") { it.label } + ". Ask the user which one"
            )
            AppMatch.Result.None -> throw PhoneException("No app called \"$name\" is installed. Ask the user which app they mean")
        }
    }

    /** Opens an app straight on its search results, for apps whose search can be opened by a link. */
    private suspend fun search(name: String, query: String) {
        val pkg = resolve(name)
        checkPackage(pkg)
        val q = Uri.encode(query)
        val link = when (pkg) {
            "com.google.android.youtube" -> "https://www.youtube.com/results?search_query=$q"
            "com.android.vending" -> "market://search?q=$q"
            "com.google.android.apps.maps" -> "geo:0,0?q=$q"
            "com.android.chrome" -> "https://www.google.com/search?q=$q"
            "com.spotify.music" -> "spotify:search:$q"
            else -> throw PhoneException("This app can't open search results directly: open it and use its search box")
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        checkWindows()
        try {
            service.startActivity(intent)
        } catch (e: Exception) {
            throw PhoneException("This app didn't open its search: open it and use its search box")
        }
        if (waitFor(4000) { SplitState.shows(windowsNow(), pkg) }) delay(600)
    }

    override suspend fun closeFrontApp(selfPkg: String) {
        val front = frontPackage()
        val launcher = homePackage()
        if (front.isNotEmpty() && front != selfPkg && front != launcher) {
            global(AccessibilityService.GLOBAL_ACTION_RECENTS, "Recent apps")
            delay(600)
            val b = bounds()
            val p = Path().apply {
                moveTo(b.width() / 2f, b.height() * 0.5f)
                lineTo(b.width() / 2f, b.height() * 0.08f)
            }
            try {
                stroke(p, 220)
            } catch (e: PhoneException) {
                // The swipe didn't land: going home still gets the app out of the way.
            }
            delay(350)
        }
        global(AccessibilityService.GLOBAL_ACTION_HOME, "Home")
        noteEvent()
    }

    override suspend fun dismissRecentCards(selfPkg: String, max: Int): Int {
        val b = bounds()
        var closed = 0
        repeat(max) {
            val before = capture(includeImage = false)
            val p = Path().apply {
                moveTo(b.width() / 2f, b.height() * 0.5f)
                lineTo(b.width() / 2f, b.height() * 0.06f)
            }
            try {
                stroke(p, 200)
            } catch (e: PhoneException) {
                return closed
            }
            delay(450)
            val after = capture(includeImage = false)
            // The same screen after a swipe: nothing was left to close, or the swipe isn't how this phone does it.
            if (after.contentPrint == before.contentPrint) return closed
            closed++
            // An empty recents screen closes itself and shows the home screen.
            if (after.pkg != before.pkg) return closed
        }
        return closed
    }

    private fun homePackage(): String = try {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        service.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName.orEmpty()
    } catch (e: Exception) {
        ""
    }

    private fun startApp(pkg: String, name: String, beside: Boolean) {
        val intent = service.packageManager.getLaunchIntentForPackage(pkg)
            ?: throw PhoneException("\"$name\" can't be opened")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (beside) intent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        else intent.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        checkWindows()
        service.startActivity(intent)
    }

    private suspend fun waitFor(ms: Long, test: () -> Boolean): Boolean {
        val until = SystemClock.elapsedRealtime() + ms
        while (SystemClock.elapsedRealtime() < until) {
            if (test()) return true
            delay(100)
        }
        return test()
    }

    private suspend fun launch(name: String, beside: Boolean) {
        val pkg = resolve(name)
        checkPackage(pkg)
        startApp(pkg, name, beside)
        if (waitFor(4000) { SplitState.shows(windowsNow(), pkg) }) delay(200)
    }

    private fun frontPackage(): String = service.rootInActiveWindow?.packageName?.toString().orEmpty()

    /**
     * Puts [name] beside the app in front. Phones differ, so this tries in order:
     * 1. Already split: open the app in the other half.
     * 2. Android's split screen shortcut, then wait until the screen really splits.
     * 3. Open the app with the "launch beside" flag: on Android 12L and newer this splits a
     *    full-screen app by itself on many phones.
     * Each step is checked against the windows on screen, so success is never assumed.
     */
    private suspend fun split(name: String) {
        val pkg = resolve(name)
        checkPackage(pkg)
        val front = frontPackage()
        if (splitNow()) {
            startApp(pkg, name, beside = true)
            if (!waitFor(3000) { SplitState.shows(windowsNow(), pkg) }) throw PhoneException("\"$name\" didn't open in the other half")
            delay(200)
            return
        }
        if (front == pkg) throw PhoneException("\"$name\" is the app in front. Open the other app first, then split with \"$name\"")

        checkWindows()
        val toggled = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN) &&
            waitFor(2000) { splitNow() }
        if (toggled) delay(250)
        startApp(pkg, name, beside = true)
        if (waitFor(3000) { splitNow() && SplitState.shows(windowsNow(), pkg) }) {
            delay(200)
            return
        }
        throw PhoneException(
            if (frontPackage() == pkg) "\"$name\" opened full screen: this phone didn't split by itself. Try recents and the app card's split option"
            else "This phone didn't split the screen. Try recents and the app card's split option"
        )
    }

    private fun labelOf(pkg: String): String {
        if (pkg.isEmpty()) return ""
        return try {
            val pm = service.packageManager
            "${pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))} ($pkg)"
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    // ---- screenshot ----

    private class ShotFailed(code: Int) : Exception("Screenshot failed ($code)")

    private suspend fun shot(size: Rect): ByteArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        for (attempt in 1..3) {
            val wait = SHOT_GAP_MS - (SystemClock.elapsedRealtime() - lastShotAt)
            if (wait > 0) delay(wait)
            checkWindows()
            // Accessibility screenshots were added in Android 11 (API 30).
            // On older devices, continue with the accessibility node tree only.
            val bitmap = try {
                grab()
            } catch (e: ShotFailed) {
                null
            }
            lastShotAt = SystemClock.elapsedRealtime()
            if (bitmap != null) {
                try {
                    checkWindows()
                } catch (e: Exception) {
                    bitmap.recycle()
                    throw e
                }
                return withContext(Dispatchers.Default) {
                    val scale = minOf(1f, IMAGE_WIDTH.toFloat() / size.width().coerceAtLeast(1))
                    val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
                    val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
                    val small = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, w, h, true) else bitmap
                    val out = ByteArrayOutputStream()
                    small.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                    if (small !== bitmap) small.recycle()
                    bitmap.recycle()
                    out.toByteArray()
                }
            }
        }
        return null
    }

    private suspend fun grab(): Bitmap = suspendCancellableCoroutine { cont ->
        service.takeScreenshot(Display.DEFAULT_DISPLAY, service.mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    val buffer = result.hardwareBuffer
                    val hw = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                    val copy = hw?.copy(Bitmap.Config.ARGB_8888, false)
                    hw?.recycle()
                    buffer.close()
                    if (!cont.isActive) return
                    if (copy != null) cont.resume(copy) else cont.resumeWithException(ShotFailed(-1))
                }

                override fun onFailure(errorCode: Int) {
                    if (cont.isActive) cont.resumeWithException(ShotFailed(errorCode))
                }
            })
    }

    companion object {
        const val IMAGE_WIDTH = 720
        const val JPEG_QUALITY = 62
        const val SHOT_GAP_MS = 350L
        /** The screen counts as settled after this long with no accessibility events... */
        const val QUIET_GAP_MS = 200L
        /** ...or after this long at most, because video and animations never stop sending events. */
        const val QUIET_MAX_MS = 700L
        const val ROOT_TRIES = 15
        const val ROOT_RETRY_MS = 100L
    }
}
