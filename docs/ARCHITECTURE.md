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

## IME host: why the view-tree owners live on the window decor

`TermboardIME` is an `InputMethodService` that also implements `LifecycleOwner`,
`ViewModelStoreOwner` and `SavedStateRegistryOwner`, because `ComposeView`
requires all three. The important subtlety:

* Compose creates the window recomposer by walking up from the `ComposeView` **to
  the root of the window** (the soft-input dialog's decor view) and resolving
  `ViewTreeLifecycleOwner` / `ViewTreeSavedStateRegistryOwner` there.
* Tagging only the view returned by `onCreateInputView()` is therefore not
  enough: the attach throws `IllegalStateException: ViewTreeLifecycleOwner not
  found from DecorView[…InputMethod]`, the IME process dies and no keyboard is
  ever drawn.

`installViewTreeOwners()` tags the decor view, the host `FrameLayout` and the
`ComposeView` itself, and runs again from `onStartInputView`, `onWindowShown` and
on every view attach (the framework rebuilds the IME window after it is hidden).

Two more IME rules are encoded there:

* `onEvaluateInputViewShown()` returns `true`, otherwise Android suppresses the
  soft keyboard whenever a hardware keyboard is present.
* the returned view is a `FrameLayout` measured to `wrap_content`; the framework
  adds the input view with `MATCH_PARENT` parameters, which would otherwise
  stretch the Compose root over the whole display.

Lifecycle states: `CREATED` in `onCreate`, `RESUMED` in `onStartInputView` /
`onWindowShown` / `onCreateInputView`, `STARTED` when the window is hidden, and
`DESTROYED` in `onDestroy`.

## New features added in the rewrite

* Colemak DH + Workman layouts, dedicated numeric layer (auto-shown for number/phone fields)
* Unlimited snippets (Room) instead of 7 hard-coded pins
* Auto-pairing of brackets/quotes with skip-over and pair-aware backspace
* Long-press alternates strip (accents, smart quotes, extra symbols)
* Auto-repeat for backspace and arrows
* One-handed + floating toggles, per-orientation height, font-size setting
* Material 3 settings UI (Compose) replacing the PreferenceFragment screens
* Emoji layer with a persisted recently-used row (DataStore), clipboard refresh and Insert keys
* Live setup screen: reports whether the IME is enabled/selected and offers a test field
* Structure prepared for emoji picker / sticky-keys / macro recorder (see ROADMAP.md)
