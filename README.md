# Termboard

A terminal-first Android keyboard, rebuilt from scratch in Kotlin.
Package: `com.alphabitlabs.Termboard`

Termboard is a modern rewrite of the CodeBoard terminal keyboard: every symbol, brace,
Tab, Esc, F-key, arrow and clipboard action stays one tap away, but the app now uses
Compose, Material 3, Hilt, Room and DataStore instead of custom canvas views and
`SharedPreferences`.

## Why a rewrite

| CodeBoard 6.0.3 (Java) | Termboard 7.0 (Kotlin) |
|---|---|
| custom `View` drawing on a `Canvas` | Jetpack Compose `KeyboardView` / `KeyView` |
| `SharedPreferences` + `PreferenceFragment` | DataStore + Compose Material 3 settings |
| 7 hard-coded clipboard pins in `array.xml` | unlimited snippets in Room |
| `InputMethodService` with all logic inline | ViewModel + `InputConnectionHandler`, unit tested |
| no long-press, no repeat | long-press alternates + auto-repeat backspace/arrows |
| 4 layouts | 6 layouts (QWERTY, AZERTY, DVORAK, QWERTZ, Colemak DH, Workman) |

## Features

**Terminal keys** — Esc, Tab, F1–F12, Home/End/Insert/Del, PgUp/PgDn, arrows, Ctrl and
Shift (tap to latch, long-press to lock). Printable keys use `commitText`, control keys
send real `KeyEvent`s, so they work in Termux, `ssh` sessions and code editors.

**Always-visible symbols** — three customizable strips: above the letters, around the
space bar, and the dedicated symbol layer. Edit them in *Symbol rows*.

**Clipboard layer** — Ctrl + SYM opens the clipboard layer: the current clipboard text
plus every snippet you have saved. Snippets are unlimited, editable and persistent.

**Themes** — nine presets (Material Dark/Light, Pure Black, White, Blue, Purple, Dracula,
Solarized, Monokai) plus custom background/foreground colors.

**Comfort** — sound, vibration length, popup previews, key borders, portrait/landscape
height, font size, one-handed mode, numeric layer that appears automatically for number
fields, auto-paired brackets and quotes.

## Build

```bash
./gradlew :app:assembleDebug     # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest # unit tests
```

Requires JDK 17 and Android SDK 35. `compileSdk = 35`, `minSdk = 26`.

## Structure

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the layer diagram and the key-code
table, and [docs/ROADMAP.md](docs/ROADMAP.md) for the suggested next features.

## Privacy

No network permission, no analytics, no clipboard history leaves the device.
