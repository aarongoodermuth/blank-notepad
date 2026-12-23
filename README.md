# Retro Desk

A little retro desktop for Android tablets, with exactly four apps:

- **Paint** — white canvas, pencil, eraser, fill bucket, line, rectangle and
  oval tools, a 28-color palette, brush sizes, undo, and Save to PNG
  (Pictures/RetroDesk). Your drawing auto-saves on the device and comes back
  when you reopen Paint.
- **Notepad** — a blank white canvas. The keyboard opens on launch, there is
  one Clear button at the top right, and your note auto-saves on the device
  only. No account, no cloud, no sync, no ads.
- **Solitaire** — Klondike with draw-1 stock and unlimited redeals, drag and
  drop, tap a card to send it to a foundation, undo, a move counter and
  timer, and your game in progress is saved on the device.
- **Calculator** — big buttons, memory keys (MC/MR/MS/M+), percent, square
  root, square, reciprocal, and a Sci toggle for sin/cos/tan/log/ln/π/e/^.

The home screen is a teal desktop with four large icons and a gray taskbar
with a Start menu and clock. Each app opens in a gray window with a navy
title bar; tap the × to go back to the desktop. Generic names and original
artwork throughout — no Microsoft branding or copied icons.

Everything is local-only: no account, no cloud, no ads, and the app does not
ask for internet access.

## Get the app

Every push builds a debug APK with GitHub Actions. Download it from the
**Actions** tab → latest run → `blank-notepad-debug-apk`, copy the APK to
your tablet, tap it to install, and allow installing from that source when
asked.

Note: debug builds are signed with a throwaway debug key that can differ
between build machines. If Android refuses to install an update over the old
version (signature mismatch), uninstall the old version first, then install
the new APK. Your Notepad note is stored by the app, so copy it somewhere
safe before uninstalling if you need to keep it.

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

One activity per app, all UI built in code with a shared retro window
helper (`RetroUi.kt`): gray beveled windows, navy title bars, large touch
targets and readable text. Notepad saves to `SharedPreferences` as you
type; Paint auto-saves a PNG to internal storage; Solitaire saves the game
state to `SharedPreferences` after every move.
