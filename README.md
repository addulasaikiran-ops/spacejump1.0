<p align="center">
  <img src="docs/icon.png" alt="SpaceJump logo" width="160">
</p>

<h1 align="center">SpaceJump</h1>

<p align="center"><b>Talk to your Android phone. It taps, types and scrolls for you.</b></p>

<p align="center">
  <a href="https://github.com/addulasaikiran-ops/spacejump1.0/releases/latest"><img alt="Download the latest APK" src="https://img.shields.io/badge/download-latest%20APK-9BEA2E?style=for-the-badge&logo=android&logoColor=white"></a>
  <a href="https://github.com/addulasaikiran-ops/spacejump1.0/actions/workflows/build-apk.yml"><img alt="Build status" src="https://img.shields.io/github/actions/workflow/status/addulasaikiran-ops/spacejump1.0/build-apk.yml?branch=main&label=build&style=for-the-badge"></a>
  <img alt="Android 7.0 or newer" src="https://img.shields.io/badge/android-7.0%2B-3FB045?style=for-the-badge&logo=android&logoColor=white">
  <a href="LICENSE"><img alt="License: Apache 2.0" src="https://img.shields.io/badge/license-Apache%202.0-232552?style=for-the-badge"></a>
</p>

<h3 align="center">Say what you want. Watch your phone do it.</h3>

SpaceJump is a voice-driven AI agent that operates your Android phone in real time. Tap
**Talk**, leave the app and say one sentence. SpaceJump turns it into every step it takes,
across apps:

- *"Open WhatsApp and tell Ravi I'm 10 minutes late"*
- *"Find the nearest petrol bunk on Maps and start navigation"*
- *"Split the screen with YouTube and Calculator"*
- *"YouTube lo paatalu search cheyyi"* (search YouTube for songs)

It reads the screen, decides what to do, and taps, types and scrolls for you, right on the
phone. No computer and no cable needed.

---

## Contents

- [Download](#download)
- [Getting started](#getting-started)
- [Use it](#use-it)
- [Check that it works](#check-that-it-works)
- [Troubleshooting](#troubleshooting)
- [How it works](#how-it-works)
- [Safety and privacy](#safety-and-privacy)
- [License](#license)

---

## Download

**[⬇ Download the latest APK](https://github.com/addulasaikiran-ops/spacejump1.0/releases/latest)**

Open that link **on your phone**, scroll to **Assets**, and tap the file named
`SpaceJump-<number>.apk`. This page always has the latest published build.
Check the [changelog](CHANGELOG.md) for what changed. Items under **Unreleased**
are on the main branch and may be newer than the APK on the Releases page.

**You need:**

- An Android phone with **Android 7.0 (Nougat) or newer**. Check it in **Settings → About phone →
  Android version**. On Android 7–10, screenshot-based visual understanding is unavailable;
  SpaceJump uses Accessibility screen information instead, so some tasks may be less reliable.
- An **OpenRouter account with a little credit**. The AI model runs there, and you pay
  OpenRouter directly for what you use. [Getting started](#getting-started) shows how to get one.

---

## Getting started

Setup takes about five minutes and has four parts: install the app, get an OpenRouter key,
give SpaceJump the permissions it needs, and save the key in the app.

### 1. Install the app

1. Tap the downloaded APK, in your browser's downloads or in the **Files** app.
2. If Android says your browser or Files app **isn't allowed to install unknown apps**, tap
   **Settings**, turn on **Allow from this source**, and go back.
3. Tap **Install**.
4. If **Google Play Protect** warns that it doesn't recognise the developer, tap
   **More details → Install anyway**. This happens with any app installed from outside the
   Play Store.
5. Tap **Open**.

> **Updating later:** download the newer APK and install it over the old one. Your settings
> and key stay.

### 2. Get an OpenRouter API key

**What it is:** SpaceJump doesn't run its own AI servers. It uses AI models through
[OpenRouter](https://openrouter.ai), a service that gives one account access to many models.
An **API key** is a long password that lets the app use your OpenRouter account. You pay
OpenRouter directly for what the app uses. SpaceJump never sees your payment details.

**Do I need to pay?** Yes, a little. The default models are paid models, so your account
needs credit before SpaceJump can work. They're cheap: the main model is listed at about
3 US cents per million tokens (pieces of words) it reads and 60 cents per million it writes.
OpenRouter adds a small card fee on top of the credit you buy. Current prices are on each
model's page at [openrouter.ai/models](https://openrouter.ai/models).

**Steps:**

1. Go to **[openrouter.ai](https://openrouter.ai)** and sign in. Google sign-in works, or you
   can create an account with your email address.
2. Open **[openrouter.ai/settings/credits](https://openrouter.ai/settings/credits)** and add
   credit with a card. A small amount is enough to start.
3. Open **[openrouter.ai/keys](https://openrouter.ai/keys)** and create a new key.
4. Give it a name you'll recognise, such as `SpaceJump`. Setting a **credit limit** is a good
   idea: if the key is ever misused, it can't spend more than that.
5. Create it, then **copy the key straight away**. It starts with `sk-or-v1-`, and
   OpenRouter shows the whole key **only once**. If you lose it, delete it and create a new one.

**Keep the key private.** Anyone who has it can spend your credit. Don't share it in chats,
screenshots or code. If you think someone has seen it, delete it at
[openrouter.ai/settings/keys](https://openrouter.ai/settings/keys) and create a new one.

### 3. Give SpaceJump its permissions

Open SpaceJump and tap the **Finish setup** card, or the **⚙ settings** button in the top
right. The **Setup** list has three required items and an optional list of excluded apps.

#### Accessibility

SpaceJump uses Android's **Accessibility** permission to read what's on the screen and to tap
and type for you. Without it, the app can't do anything.

1. Tap **Accessibility**. Android's Accessibility settings open.
2. Find the list of installed apps. Its name depends on your phone:

   | Phone | Where SpaceJump is listed |
   |---|---|
   | Samsung | **Installed apps** |
   | Xiaomi, Redmi, POCO | **Downloaded apps** |
   | OnePlus, Oppo, Realme | **Downloaded apps** or **Installed services** |
   | Pixel, Motorola, Nothing | **Downloaded apps** |
   | Vivo, iQOO | **Installed services** |

3. Tap **SpaceJump**, turn the switch **on**, and tap **Allow**.
4. Go back to SpaceJump.

Turn on **only SpaceJump**. Leave everything else on that page, such as TalkBack, as it is.

#### Is the switch greyed out, or does it say "Restricted setting"?

Android 13 and newer block Accessibility for apps installed from an APK file until you allow
it once:

1. Go to **Settings → Apps → SpaceJump**.
2. Tap the **⋮** menu in the top-right corner and choose **Allow restricted settings**.
   Confirm with your PIN or fingerprint.
   *If the menu doesn't show that option, try turning the Accessibility switch on once first,
   then come back to the menu.*
3. Go back to Accessibility and turn SpaceJump on.

#### Microphone

Tap **Microphone** and choose **While using the app**. SpaceJump only listens while a session
is running.

#### Notifications

On Android 13 and newer, the first time you tap **Talk**, Android asks to allow notifications.
Tap **Allow**. Android 7–12 do not show a separate notification permission prompt.

### 4. Save your key in the app

1. In the same **Setup** list, tap **OpenRouter key**.
2. Paste the key you copied and tap **Save**.
3. The row now shows **Saved** and the last four characters of your key.

The key is encrypted with your phone's Android Keystore and is only ever sent to OpenRouter.
To change it later, tap **OpenRouter key** again. **Remove** deletes it from the phone.

That's it. Go back to the home screen and tap **Talk**.

### Choose models (optional)

The defaults work out of the box:

| | Model | Why |
|---|---|---|
| Main | `deepseek/deepseek-v4.1-flash-1214` | Very fast, so it reacts while you're still talking |
| Backup | `openai/gpt-6.1-terra` | Used automatically if the main model fails |

To change them, open settings and tap **Main** or **Backup** under **Models**. Pick one from the
list, or choose **Custom model ID…** and type any [OpenRouter model](https://openrouter.ai/models)
ID that accepts images.

Under **Settings → Models → Speech language**, choose **Auto: English and Telugu** to
switch between languages. Auto starts in English and uses the words it hears to choose
the next listening language. Try “YouTube open cheyyi” or “యూట్యూబ్ ఓపెన్ చెయ్యి”.
If your phone has no Telugu voice, spoken replies fall back to English. New installations
default to Auto. Updates keep an explicitly saved language. Restart the voice session
after changing this setting.

---

## Use it

1. Tap **Talk**. The app goes to the background, and a dark status pill appears at the top
   of the screen.
2. Say what you want, in one sentence, as you'd say it to a person.
3. Say **"stop"** or tap **Stop** on the pill to stop the task and keep listening.
   To end the session, tap **Stop** in the notification or on SpaceJump's home screen.

**Things to try:**

- "Open the calculator and work out 20 times 4"
- "Open YouTube next to the calculator" (split screen)
- "Add a meeting tomorrow at 10 am to my calendar"
- "Open YouTube and search for lo-fi music"
- "Open Settings and turn on dark mode"
- "What's the battery percentage?" (it answers on the pill)
- "Open WhatsApp and send hi to Ravi" (it counts down before sending; see below)

**Instant commands**, which act at once without asking the AI:

| Say | What happens |
|---|---|
| "stop", "cancel", "never mind" | Stops the current task |
| "home", "go home" | Goes to the home screen |
| "back", "go back" | Presses Back |
| "scroll down", "scroll up" | Scrolls the current screen. Try "kindiki" or "paiki" in Telugu. |
| "close everything", "close all apps" | After the countdown, taps **Clear all** or swipes away the cards one at a time, then goes home |
| "close it", "close this app" | Closes the app in front from the recent apps screen, then goes home |
| "wait", "hold on" | Pauses the current task and keeps listening |
| "go on", "carry on" | Carries on after "wait" |
| "no", "not that" | Stops what it's doing; your next sentence says what to do instead |
| "be quiet", "stop talking" | Stops speaking out loud (it still shows everything on the pill) |
| "talk to me", "speak" | Speaks out loud again |
| "what are you doing?", "what did you search for?" | Answers from what it has done so far, without opening any app |

**It talks back.** It says its answers out loud, its plan for longer tasks, and short notes
like "Opening YouTube". Taps and scrolls stay silent. You can talk over SpaceJump to correct it.
It checks what it hears against its own replies, including words that arrive a little late.

**While a video plays**, try saying "scroll down". SpaceJump keeps listening so you can
still give commands. On compatible phones running Android 13 or newer, it uses Android's
echo canceler to reduce sound picked up from the speaker. If the phone or recognizer
can't use that audio, SpaceJump falls back to the usual microphone input.

**While you speak**, SpaceJump asks Android to keep the screen on. A few seconds after
you finish, your normal screen timeout takes over. You don't need to change your display
settings.

**Plain requests skip the AI.** "Open YouTube", or "open YouTube and search for lo-fi music",
open straight away. Search works this way in YouTube, Play Store, Maps, Chrome and Spotify.

**App names don't have to be exact.** SpaceJump checks the different ways your phone heard
you against your installed apps. It can match "యూట్యూబ్" to YouTube. If two apps fit, it
asks which one you mean.

**It listens while you talk.** If you start with "open", SpaceJump can open the app while
you're still speaking. Other requests wait for the full sentence. If you pause on a word
like "the" or "open", it waits 2 seconds for the rest.

**You can interrupt it.** When SpaceJump hears you, it pauses before the next tap.
Try *"open Maps"* … *"no, Chrome"*. If it only hears noise, it carries on after about
2.5 seconds. You can also correct a task within 6 seconds of it finishing, or within
30 seconds after you say "no".

**Without internet**, supported phones can still listen using a downloaded speech pack.
Try an instant command like "go back". Requests that need the AI still need internet access.

---

## Check that it works

Run through this once after setup:

- [ ] In SpaceJump's settings, **Setup** shows **Accessibility: On**, **Microphone: Allowed** and **OpenRouter key: Saved**, each with a tick, and the home screen no longer shows the **Finish setup** card.
- [ ] Tapping **Talk** sends the app to the background, and the **status pill** appears at the top.
- [ ] While you speak, the pill shows your words in quotes.
- [ ] Say **"open the calculator and work out 20 times 4"**. The calculator opens and shows **80**.
- [ ] Say **"stop"**. The pill shows **Stopped**, then **Listening**.

If a step fails, open SpaceJump's settings and tap **Session log** under **Help**. It shows
what was heard, what the AI replied, and any error.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| Accessibility switch is greyed out | See [Is the switch greyed out?](#is-the-switch-greyed-out-or-does-it-say-restricted-setting) |
| "Turn on SpaceJump in Accessibility settings first" | Accessibility was switched off. Phones sometimes do this after an update or a battery-saver clean-up. Turn it back on. |
| "Add your OpenRouter API key first" | Paste the key and tap **Save key**. |
| **Model Error** with "HTTP 402" | Your OpenRouter credit has run out. Add credit. |
| **Model Error** with "HTTP 401" | The key is wrong or was deleted. Create a new one and save it. |
| **Model Error** with "HTTP 404" or "no endpoints" | That model ID isn't available. Pick another, or reset to the defaults. |
| It doesn't hear me | Check the microphone permission. Some phones also need the **Google** app installed and up to date, because it provides speech recognition. |
| It beeps each time it starts listening | That's Android's speech recognizer. Some phones let you turn the sound off in the Google app's voice settings. |
| It doesn't hear me without internet | Offline listening needs a supported phone and a downloaded speech pack. Open **Settings**, search for **offline speech recognition** (on some phones it is under **Google → Voice**), and download your language. |
| It stops listening after a while | A session ends after 5 idle minutes. Tap **Talk** to start another. If it stops earlier, check your phone's battery settings. |
| It answers a video or its own voice | Lower the speaker volume or try headphones. In **Settings → Help → Session log**, look for “Native AEC enabled” followed by “recognizer reading processed audio”, or “Standard microphone” and the fallback reason. Echo reduction varies by phone. |
| The screen still goes dark while I talk | Check that the pill is visible and shows your words. If it happens again, note the phone model, Android version and display timeout. |
| Google Pay says "Payments blocked for safety" | Close the payment app. Check that SpaceJump is off in Android Accessibility settings before reopening it. If the warning stays, follow [Google Pay’s recovery steps](https://support.google.com/pay/india/answer/17165523). |
| SpaceJump turned off when I opened another app | Some multipurpose apps register for UPI. Close the app and turn SpaceJump back on manually in Android Accessibility settings. |
| "App not installed" when updating | The new APK was signed with a different key. Uninstall SpaceJump, then install the new APK. |

---

## How it works

```mermaid
flowchart LR
    A[You speak] --> B[Android speech<br/>recognizer]
    B -->|words as you say them| C[Agent loop]
    C -->|on-screen items +<br/>optional screenshot| D[Vision model<br/>on OpenRouter]
    D -->|actions, streamed<br/>one line at a time| C
    C -->|tap, type, swipe,<br/>open, back, home| E[Accessibility<br/>service]
    E --> F[Your phone]
    F -->|new screen| C
```

1. **Listen.** Android turns your voice into text. SpaceJump checks for instant commands
   and simple app requests it can handle on the phone.
2. **Look.** The Accessibility service lists the items it can read and where they are.
   If there's little text or the last step didn't work, it can also take a screenshot.
3. **Decide.** For tasks that need the AI, SpaceJump sends your request, the list and any
   screenshot to the model through OpenRouter. It streams back moves as small JSON objects:

   ```json
   {"do":"launch","app":"Calculator"}
   {"do":"tap","id":12}
   {"do":"type","text":"hello","submit":true,"sensitive":true}
   {"do":"split","app":"YouTube"}
   {"do":"finish","note":"Opened the calculator"}
   ```

4. **Act.** Each move runs the moment it arrives, so the phone starts moving before the AI
   has finished replying. If the screen changes under a planned tap, SpaceJump stops and
   looks again instead of tapping blind.
5. **Repeat.** Once the screen goes quiet, SpaceJump looks again and asks for the next moves,
   until the AI says `finish`.

Each task is limited to 30 moves and 20 rounds, so it can't run away.

---

## Safety and privacy

- **Before paying**, tap **Turn off SpaceJump access before paying** on the home screen.
  Check that SpaceJump is off in Android Accessibility settings before opening your bank.
- **Automatic switch-off.** Some payment apps check Accessibility as soon as they open.
  Even when idle, SpaceJump checks app package names on your phone. When it detects
  Google Pay, PhonePe, Paytm, BHIM or another protected app, it switches off its own
  Accessibility service and ends any voice session. Detection can be late or miss an app.
- **Settings → Excluded apps** lets you choose any other app that should turn off
  SpaceJump’s Accessibility service when opened. Saving the list ends the current session.
  Recognized payment apps are already excluded, so they don’t appear in the picker.
- **After paying**, close the payment app and [turn SpaceJump back on](#accessibility)
  in Android Accessibility settings. Tap **Talk** to start a new session.
- **Checkout in other apps.** SpaceJump stops when it recognizes payment buttons or UPI PIN
  prompts in English or Telugu.
  Never dictate payment details or PINs. Handle payments yourself.
- **Other sensitive actions** such as sending or deleting still have a countdown with a Cancel button.
- **It stops listening by itself** after 5 idle minutes. Speech and time spent on a task count as activity.
- **To stop listening**, tap **Stop** in the notification or on SpaceJump's home screen.
  Saying "stop" or tapping **Stop** on the pill stops the current task and keeps listening.
- **What leaves your phone.** During a session, SpaceJump can send your words, the phone's
  other guesses, on-screen items and screenshots to OpenRouter and your chosen model provider.
  Stop the session before opening anything private.

- **Your key** is stored encrypted on your phone and is only sent to OpenRouter.
- **No accounts, no analytics, no servers of our own.** SpaceJump talks only to OpenRouter.

---

## License

Licensed under the [Apache License 2.0](LICENSE).

SpaceJump is experimental. It acts on your phone for you, so keep an eye on it, especially in
apps where a wrong tap matters.
