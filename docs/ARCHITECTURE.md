# Termboard architecture

`com.alphabitlabs.Termboard` — Kotlin rewrite of CodeBoard (v6.0.3, Java).

## Layers

```
ui/keyboard  Compose KeyboardView / KeyView            (no Android framework deps beyond Compose)
ui/settings  Compose settings screens + SettingsViewModel (Hilt)
ime          TermboardIME (InputMethodService) → InputConnectionHandler, FeedbackHelper, ClipboardHelper
domain/model pure Kotlin models: KeyboardUiState, KeyDefinition, KeyboardTheme, ModifierState, Snippet
layout       KeyCode constants, LayoutBuilder DSL, Layouts (all 6 layouts + symbol/clip/pad layers)
data         DataStore preferences (KeyboardPreferences) + Room (SnippetEntity/Dao) + repositories
di           Hilt SingletonComponent module + ImeEntryPoint
```

Data flow: `DataStore/Room → Repository → KeyboardViewModel (StateFlow) → Compose → KeyboardEvent → IME → InputConnection`.
The IME never reads preferences directly and the ViewModel never touches Android views, so every
key-handling rule can be unit tested.

## Key handling (ported from CodeBoardIME.java)

| code | meaning |
|---|---|
| `-2` | Esc |
| `-1` | SYM (Ctrl+SYM → clipboard layer) |
| `-4` / `-5` | Enter / Backspace |
| `-6…-17` | F1–F12 |
| `-18…-23` | Home, End, Insert, ForwardDel, PgUp, PgDn |
| `16` / `17` | Shift / Ctrl (tap = one-shot, long-press = lock) |
| `5000…5003` | arrow keys (DPAD) |
| `53737…53742` | select-all, cut, copy, paste, undo, redo (`performContextMenuAction`) |

Printable keys go through `commitText`; everything else through a synthetic `KeyEvent`, exactly
like the original — that is what makes Esc/Tab/F-keys work inside terminals (Termux, ssh, etc.).

## New features added in the rewrite

* Colemak DH + Workman layouts, dedicated numeric layer (auto-shown for number/phone fields)
* Unlimited snippets (Room) instead of 7 hard-coded pins
* Auto-pairing of brackets/quotes with skip-over and pair-aware backspace
* Long-press alternates strip (accents, smart quotes, extra symbols)
* Auto-repeat for backspace and arrows
* One-handed + floating toggles, per-orientation height, font-size setting
* Material 3 settings UI (Compose) replacing the PreferenceFragment screens
* Structure prepared for emoji picker / sticky-keys / macro recorder (see ROADMAP.md)
