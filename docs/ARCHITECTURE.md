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

## Custom layouts, macros and the notification toggle (7.1)

**Data model** — `CustomLayout` (id, name, rows of `CustomKey`) lives in
`domain/model/CustomLayout.kt`; each `CustomKey` has a caption, a `weight`, a
`KeyAction` for tap and another for long-press. `KeyAction` covers text, special
key codes, modifiers, macros, layout cycling and the trackpad
(`domain/model/KeyAction.kt`). `Layouts`/`CustomLayoutBuilder` turn a custom
layout into the same `List<List<KeyDefinition>>` the built-in layouts produce, so
`KeyboardView` needs no special case: keys carry their `action` and
`KeyboardViewModel` dispatches it before the built-in key-code handling.

**Persistence** — DataStore only stores primitives, so layouts and macros are
serialised by `data/codec/KeyboardCodec.kt` using four ASCII control characters as
structural separators (never JSON: two small collections do not justify a
dependency, and there is no schema to migrate). Decoding is defensive — a corrupt
entry is skipped rather than throwing in the IME, which would leave the user with
no keyboard. Captions and names are stripped of the separators on encode; typed
text and macro step values are stored verbatim.

**Layout ring** — `KeyboardViewModel.cycleLayout(direction)` treats the six
built-in layouts plus every custom layout as one ring, persists the selection
with `setActiveCustomLayout`/`setLayout`, and rebuilds. A custom layout only
replaces the *normal* layer; symbol, clipboard, emoji and numeric layers keep
their pads and the custom layout comes back when the user returns to the letters.

**Macros** — `MacroRecorder` maps a pressed key to a step: printable characters
and `outputText` (snippets/clipboard) become `TEXT`, while arrows, Tab, Enter,
Backspace, clipboard keys and F-keys become `KEY` steps carrying the code.
Modifiers and layer-switch pseudo keys are not recorded. Playback runs the steps
in order (with clamped delays) through the same event path as a real press,
which is what lets a macro move the cursor. The macro studio records against a
*preview* `KeyboardView` that is not connected to any `InputConnection`.

**Notification toggle** — `TermboardNotification` targets `TermboardIME` with a
`PendingIntent.getService` (`ACTION_TOGGLE_KEYBOARD`), so no activity is launched
and the field the user was in keeps focus. The service hides the keyboard with
`requestHideSelf` when `isInputViewShown`, otherwise calls `requestShowSelf`. With
no `currentInputConnection` there is nothing to attach to, so it opens
`MainActivity` with `EXTRA_OPEN_TYPEPAD` and the type pad focuses itself, which
raises the IME normally. The notification title/icon reflect the state and are
refreshed from `onWindowShown`/`onWindowHidden`.

**Translucency** — the opacity setting only works if the IME window itself is
translucent, so `onCreateInputView` sets `PixelFormat.TRANSLUCENT`, a transparent
window background and zero dim amount. `KeyboardTheme.withOpacity` scales the
panel and key background alphas only; `blend()` keeps the base alpha so a pressed
key does not jump back to opaque.
