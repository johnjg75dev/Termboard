# Termboard

A terminal-first Android keyboard rebuilt in Kotlin — Compose, Material 3, Hilt, Room, DataStore.

## Install

1. Download `Termboard-<version>.apk` below.
2. Open it on your phone (allow "install unknown apps" for your browser/file manager).
3. Open **Termboard** → **Setup** → *Enable Termboard*, then *Select Termboard*.
4. Long-press the space bar at any time to switch keyboards.

`Termboard-<version>.aab` is the Play Store bundle, only needed for store uploads.

## What's in this build

- Terminal keys: Esc, Tab, F1–F12, Home/End/Insert/Del, PgUp/PgDn, arrows, Ctrl and Shift
  (tap to latch, long-press to lock)
- Always-visible symbol strips, editable in **Symbol rows**
- Clipboard layer (Ctrl + SYM) with the current clipboard text and all your snippets
- Six layouts: QWERTY, AZERTY, DVORAK, QWERTZ, Colemak DH, Workman
- Nine themes plus custom colors; sound, vibration, previews, borders, keyboard height, font size
- New: auto-pairing brackets/quotes, long-press alternates, auto-repeat backspace/arrows,
  one-handed mode, numeric layer for number fields

## Notes

- `minSdk 26` (Android 8.0), `targetSdk 35`
- No network permission, no analytics, no clipboard history leaves the device

**Full changelog:** see the commit list for this tag on GitHub.
