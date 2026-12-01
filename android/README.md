# Talk with Shebi – Android app

A small native Android wrapper around the web app (https://shabeer-pk.github.io/Talk-with-shabee/).
The calling itself still runs in the web page, so every web update shows up in the app automatically.
The native part adds what a web page cannot do:

* rings like a normal phone call (full-screen "Incoming call" over the lock screen) even when the app is closed
* keeps the call and sound alive when you leave the app, and floats the call in a small window (picture-in-picture)
* speaker / earpiece / wired / Bluetooth switch (the speaker icon in the call screen)

## Build it (once)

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
