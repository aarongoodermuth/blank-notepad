# Blank Notepad

A deliberately boring notepad for Android tablets.

- A blank white canvas. Tap it and start typing — the keyboard opens on launch.
- One button, top right: **Clear**. It wipes the note. That's it.
- Notes save automatically on the device only. No account, no cloud, no sync, no ads.

## Get the app

Every push builds a debug APK with GitHub Actions. Download it from the
**Actions** tab → latest run → `blank-notepad-debug-apk`, copy the APK to
your tablet, tap it to install, and allow installing from that source when
asked.

## Build it yourself

Open the project in Android Studio and run it, or build the debug APK from
the command line:

```sh
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

`gradlew` downloads Gradle 8.9 on first run (needs Java 17). On Windows,
use `gradlew.bat` instead, or just open the project in Android Studio.

## How it works

One screen, one `EditText` filling the screen, one `Clear` button.
Text is saved to `SharedPreferences` as you type and restored on launch,
so the note survives closing the app. Tapping Clear empties it (and the
saved copy).
