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
./gradlew :app:assembleDebug     # debug APK in app/build/outputs/apk/debug/
./gradlew :app:assembleRelease   # minified/R8 release APK + :app:bundleRelease for the .aab
./gradlew :app:testDebugUnitTest # unit tests
```

Requires JDK 17 and Android SDK 35. `compileSdk = 35`, `minSdk = 26`.

Full terminal-only walkthrough — JDK, SDK, keystore creation, adb IME setup,
GitHub secrets and releases: **[docs/CLI_SETUP.md](docs/CLI_SETUP.md)**.

Override the version without touching the build file:

```bash
./gradlew :app:assembleRelease -PappVersionName=7.1.0 -PappVersionCode=70100
```

## Releasing

Two workflows live in `.github/workflows/`:

* **`android.yml`** — every push and PR: unit tests, debug APK, plus a release-profile
  build so minification problems surface before a release.
* **`release.yml`** — builds the `release` profile and publishes a GitHub Release
  with `Termboard-<version>.apk`, `Termboard-<version>.aab` and `checksums.txt`.

Trigger a release either by pushing a tag:

```bash
git tag v7.0.0 && git push origin v7.0.0
```

or from **Actions ▸ Termboard Release ▸ Run workflow** (version, pre-release and draft
flags). `versionCode` is derived from the version name (`major*10000 + minor*100 + patch`).

### Signing

Add these repository secrets so releases are signed with your own key:

| secret | value |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `RELEASE_STORE_PASSWORD` | keystore password |
| `RELEASE_KEY_ALIAS` | key alias |
| `RELEASE_KEY_PASSWORD` | key password |

Without them the release workflow still succeeds, but the APK is signed with the debug
key (fine for sideloading, not for the Play Store). The same values work locally via
`key.properties` in the repo root:

```properties
storeFile=/absolute/path/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

`key.properties`, `*.jks` and `*.keystore` are git-ignored.

## Structure

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the layer diagram and the key-code
table, and [docs/ROADMAP.md](docs/ROADMAP.md) for the suggested next features.

## Privacy

No network permission, no analytics, no clipboard history leaves the device.
