# ADVIS Console

A voice-first Android personal assistant, built as a new native app. This repository is independent of earlier ADVIS apps. The package is `com.advis.console`, so a debug install can sit alongside the older phone app.

## Run this build

Open in Android Studio with JDK 17, Android SDK 36, and Gradle 8.14. Alternatively, with those tools already installed:

```sh
gradle assembleDebug lintDebug
bash tests/run.sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Android 8 or newer. Open **ADVIS Console** and try **Battery**, **Time**, or **5 min timer**. Use the always-visible **Write a command** field to run the same local actions with no account or connection. **Speak to ADVIS** launches your installed Android speech provider. It may use the network. If it returns a transcript, review it and press **Send**; no command runs from an unreviewed transcript. After a reply, **Read reply** can use a locally installed offline English voice. Stop it from the reply or the main button; it stops when the app leaves the foreground. If no offline voice is available, the text remains. The timer is prepared first, and only handed to Android Clock after **Continue in Clock**.

This is a first build, not general AI or a replacement for a system assistant yet. It does not contain a model, ask for a key, keep durable conversation history, run a background mic, connect to a backend, or grant broad control.

- [Implementation plan](docs/implementation-plan.md)
- [Product and visual direction](docs/design.md)

**Mode → Android assistant** opens Android’s official chooser or voice-input settings. Where the phone provides an assistant shortcut and the owner chooses ADVIS, it opens the visible console; it does not open the microphone or execute commands automatically. This release does not support a wake phrase, locked-screen recording, or powered-off listening.
