# Talk with Shebi – Android app

A small native Android wrapper around the web app (https://shabeer-pk.github.io/Talk-with-shabee/).
The calling itself still runs in the web page, so every web update shows up in the app automatically.
The native part adds what a web page cannot do:

* rings like a normal phone call (full-screen "Incoming call" over the lock screen) even when the app is closed
* keeps the call and sound alive when you leave the app, and floats the call in a small window (picture-in-picture)
* speaker / earpiece / wired / Bluetooth switch (the speaker icon in the call screen)

## Get the app (no Play Store)

Every change to `android/` on `main` builds a signed APK and publishes it on GitHub Releases.
Download link (always the newest): https://github.com/shabeer-pk/Talk-with-shabee/releases/latest/download/TalkWithShebi.apk
The website shows a "Download Android app" button on Android phones, and the app shows "Update available" when a newer one is out.

### An app for another person
Add them to `android/people.json`, e.g. `[{"id":"anu","name":"Anu"}]` (id: 2-20 lowercase letters/digits, never change it).
The next build makes "Talk with Anu" (`com.shebi.talk.anu`), which installs next to Shebi's app and has its own links,
alerts and history. Download: Releases > newest `android-anu-v…` > `TalkWith-anu.apk`. It updates itself from those releases.

### Signing key (set up once, keep it safe)
Updates only install over the old app if every APK is signed with the same key. The key lives in GitHub Secrets
(repo Settings > Secrets and variables > Actions):
* `SIGN_KEYSTORE_B64` – the keystore file, base64
* `SIGN_STORE_PASS` – its password (key alias `shebi`, same password)

Keep a backup copy of the keystore and password. If they are lost, phones must uninstall the app once to install a new key's APK.
Without the secrets, CI still builds an APK (throwaway debug key) as an Actions artifact, but publishes nothing.

## Build it yourself (optional)

1. Install **Android Studio** (https://developer.android.com/studio).
2. Open this `android` folder: **File > Open** and pick it. Wait for "Gradle sync" to finish (first time takes a few minutes; it downloads what it needs).
3. On the phone: Settings > About phone > tap **Build number** 7 times, then Settings > Developer options > turn on **USB debugging**. Connect the phone with a cable and allow the prompt.
4. Pick your phone at the top of Android Studio and press the green **Run** button.

To get an installable file for other phones: **Build > Build Bundle(s) / APK(s) > Build APK(s)**. The file is in `app/build/outputs/apk/debug/`.

## First start

1. Open the app. Allow Microphone, Camera and Notifications.
2. Allow "Unrestricted" battery use and "Full-screen notifications" when the next screens appear (they make the ring reliable).
3. Create (or already have) your links in the app. The app now listens for calls on your private alert topic.
4. Remove the old **ntfy** app subscription for this topic, otherwise you hear two alerts.
5. On Xiaomi phones also turn on **Autostart** for Talk with Shebi (Settings > Apps > Manage apps > Talk with Shebi).

## How it fits together

* `MainActivity` – shows the web app in a WebView, grants microphone/camera to the page, picture-in-picture, and exposes `window.TwsNative` to the page.
* `ListenerService` – foreground service that keeps a streaming connection to `https://ntfy.sh/<your topic>/json`. A message means someone is calling.
* `Ringer`, `Notif`, `IncomingCallActivity` – ring sound, vibration, notification, full-screen call screen (Answer / Decline).
* `CallService` – foreground service while a call is on, so Android keeps the microphone and network alive in the background.
* `AudioRoutes` – speaker / earpiece / wired / Bluetooth.
* `BootReceiver` – starts listening again after the phone restarts.

Pressing **Answer** opens the app and answers the call automatically as soon as the caller's connection arrives (the caller's page keeps retrying for about a minute).
