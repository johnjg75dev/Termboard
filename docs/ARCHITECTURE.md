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

## The AI assistant (7.2)

The assistant is split so that everything with logic is plain Kotlin and can be
unit-tested on the JVM; only the last mile touches Android.

**Wire layer (`agent/`)** — the protocol is OpenAI's `/chat/completions`, because
Ollama, LM Studio, llama.cpp's server, vLLM, OpenRouter, Groq and OpenAI itself all
expose it. One endpoint shape is what makes "local or remote" a URL instead of a
code path per vendor. `OpenAiProtocol` builds the request body, extracts `data:`
lines from the SSE stream, merges fragmented `tool_calls` (they arrive split by
`index`, sometimes with synthetic ids and half-written JSON arguments) and turns
error bodies into `HTTP <code>: <message>`. `OpenAiTransport` does the HTTP with
`HttpURLConnection` — no OkHttp, because 120 s read timeouts and SSE are all it
needs, and a 30-second one-shot `ping()` backs *Test connection*.

**Engine (`agent/AgentEngine.kt`)** — a `StateFlow<AgentState>` transcript plus the
tool loop: request → stream text → if there are tool calls, gate them, execute,
append the results to the context, request again, until the model answers without
tools or `maxSteps` (8) is reached. Two details matter for real servers: an
assistant message that only carries `tool_calls` is still appended to the context
(otherwise the following `tool` message is orphaned and servers reject the request),
and history trimming cuts at a `user` message so a tool result is never sent without
the call that produced it.

**Hosting in the IME** — the chat cannot be a text field: an IME cannot be its own
input client, so a `TextField` inside the input view never gets an editor. Instead
the panel keeps a **draft** in `AgentViewModel`, and while the composer is active
`TermboardIME.handleEvent` routes the keyboard's own key events into that draft
(printable keys and space append, Delete backspaces, Enter sends, Esc leaves) and
swallows everything else, which is also what keeps stray keys out of the app behind
the keyboard. The layout split happens in the IME's Compose root:
`Row(weight 1f / weight 1f)` at a shared `KeyboardMetrics.splitHeightDp` in
landscape, `Column(panel, keys)` in portrait, with the panel height clamped so panel
plus keyboard still fit on screen.

**Tools (`ime/AgentToolService.kt`)** — a normal `AccessibilityService` behind
`BIND_ACCESSIBILITY_SERVICE`, declared with `canRetrieveWindowContent`,
`canPerformGestures` and `canTakeScreenshot`. `screenTree()` dumps the active window
as indented text (class, text, bounds, clickable/editable, ≤ 400 nodes, ≤ 40 deep) —
the cheap path that most models handle better than pixels. Screenshots go through
`takeScreenshot` (API 30+), are downscaled to 900 px wide and sent as base64 only to
vision-enabled models. Taps, long-presses and swipes are `dispatchGesture` strokes;
typing uses `ACTION_SET_TEXT` on the focused editable; keys use `performGlobalAction`
or `ACTION_IME_ENTER`; launching uses `getLaunchIntentForPackage`. A process-wide
`AgentTools` object is the `ToolDispatcher`: the accessibility service and the IME
are separate components in the same process, so they share it, and its
`connected` flow drives the "tools on/off" labels.

**Consent** — `toolsEnabled` is off by default, turning it on raises a dialog and
opens the accessibility settings page, `autoApprove` is a second, separate switch,
and every executed tool call becomes a `AgentEntry.Tool` chip in the transcript. The
engine re-checks both flags and tool availability for each round trip, so revoking
the service mid-conversation degrades to a note ("the accessibility service is not
running") instead of an exception.

**Tests** — `JsonTest`, `OpenAiProtocolTest` and `AgentEngineTest` cover the parser,
the wire format (including fragmented tool calls and orphaned-tool-message
regressions) and the loop (approval, denial, step cap, cancellation, trimming) with
fakes, no device required.
