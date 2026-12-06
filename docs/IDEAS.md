# Termboard — idea backlog

Brainstormed after 7.1 (toggle notification, opacity, fonts, swipe layouts, custom
layouts, macros, trackpad). Not a promise list — a menu. Sizes are rough: **S** ≈ a
sitting, **M** ≈ a day or two, **L** ≈ a week+, **★** = do this next.

The through-line worth protecting: Termboard is *the keyboard for hosts you can't
touch* — terminals over ssh, remote-support sessions, apps that draw their own UI,
boxes with no text field. Every idea below is judged by "does it make that job
faster or less fiddly".

---

## 1. Input power features (what terminal users actually miss)

| Idea | Why | Size |
|---|---|---|
| **★ Real Alt key** | The one modifier terminals still lack: `Alt+b/f` (readline word jump), `Alt+.`, emacs chords, tmux prefix workarounds. Add `KeyCode.ALT`, `ModifierState.alt`, `metaState` in `InputConnectionHandler.keyEventMeta`. | S |
| **Modifier chords on long-press** | Long-press `Ctrl` shows `^C ^D ^Z ^L ^R ^A ^E ^K ^W` as a one-tap palette (chips laid out like the alternates strip that already exists). Kills the "latch Ctrl then hunt for the letter" dance. | S |
| **Fn layer / F-key paging** | F1–F12 exist in `KeyCode` but are only reachable from custom layouts. A sticky `Fn` key that re-labels the top row (or a dedicated row) makes them universally available. | S |
| **★ Key repeat tuning** | `KeyView` hardcodes `REPEAT_DELAY_MS`/`REPEAT_INTERVAL_MS`. Terminals want fast arrows and a slow backspace. Expose both in Settings; remember per key class. | S |
| **Space-drag cursor** | Drag on the space bar sends arrows (same trick as the trackpad key, already implemented in `TouchpadKey`). Long-press space keeps the IME picker; a small dead-zone avoids misfires. Huge for editing a long command. | S |
| **Gesture keys** | Swipe left on backspace → `Ctrl+W` (delete word); swipe up on `Tab` → completion double-tap; swipe on `Shift` → enter select mode. | M |
| **Unicode / compose entry** | `U+` mode: type hex, commit the code point. Second key: a compose table for accented characters without hunting the symbol rows. | M |
| **Dictation key** | Fire `ACTION_VOICE_INPUT` / `showInputMethodPicker`-adjacent intent so one key starts voice typing. Genuinely useful in remote-support calls. | S |
| **Word/line movement set** | `Ctrl+←/→`, `Alt+←/→`, `Ctrl+Home/End` as first-class keys, plus a select-mode toggle that pairs with Shift. | M |
| **Hardware keyboard coexistence** | `onEvaluateInputViewShown()` is hardcoded `true` (a deliberate 7.0.1 fix). Add an opt-out setting for docked/Chromebook users who want the soft keyboard suppressed. | S |

## 2. Macros & automation (the newest surface — lots of headroom)

- **★ Live recording from the notification.** The IME already sees *every* key of a
  real session. Add a "Record macro" action to the ongoing notification: the user
  types normally in the target app, taps "Stop", and the captured `KeyPressed` /
  `CommitText` events become a macro. Recording against a *live* app — not a preview
  keyboard — is the difference between a demo and a tool. Needs a small recording
  buffer in `TermboardIME.handleEvent` and a `MacroRecorder` that accepts
  `KeyboardEvent`s (it currently takes `KeyDefinition`s).
- **★ Step editor.** The studio can only record and delete. Add: reorder steps,
  insert/remove pauses, edit text steps inline, duplicate a macro, "append recording"
  to an existing macro.
- **Variables & placeholders in macros and snippets**: `{date}`, `{time}`,
  `{clipboard}`, `{uuid}`, `{prompt:Label}`, and `{}` as a cursor stop. Turns a macro
  into a template (`ssh {prompt:host}`).
- **Repeat / loop count** on a macro (e.g. 10× down-arrow) with a stop button.
- **Macro triggers outside the keyboard**: a broadcast API
  (`adb shell am broadcast -a com.alphabitlabs.termboard.RUN_MACRO --es id …`) plus
  optional launcher shortcuts — lets people automate Termboard from Tasker/adb.
- **Macro library export/import** as text, sharing one macro with a friend.

## 3. Snippets & clipboard (small features, daily payoff)

- **Clipboard history** (roadmap item): keep the last N copies, pin entries, swipe to
  delete; the clipboard layer already exists, this is a list above it.
- **Transforms**: shell-escape, quote, unquote, uppercase, base64, JSON-pretty,
  strip-newlines, `sed`-like one-liners. Implement as a `KeyAction` type so they can
  also be bound to a custom key.
- **Yank / paste stack**: `y` to copy selection, `p` to paste previous, so a
  remote session can move text without leaving the keyboard.
- **Snippet variables** (same engine as macros) with a live preview in the editor.

## 4. Layouts

- **★ Layout template gallery**: "Termux", "Vim/tmux", "ssh + build", "Numpad",
  "Hex/bits", "Password". One tap creates a custom layout instead of asking a new user
  to build 20 keys from scratch.
- **Drag-and-drop editor**: long-press a chip to pick it up, drop to reorder, drag the
  edge to change width. Today width is a slider in a dialog — usable but clunky.
- **Copy / import / export**: copy a key or row into another layout; export a layout
  as text (the codec already produces text); import by paste or QR.
- **Undo/redo in the editor** (it writes straight to DataStore, so a mis-tap is a
  lost layout).
- **Per-app profiles** (roadmap 5): auto-select a layout/symbol rows per
  `EditorInfo.packageName` — terminal vs. editor vs. chat vs. password.
- **Split / ergo layouts** for tablets and foldables: two halves, thumb arcs, and an
  optional center gap.
- **Number/calculator layout**: operators, parentheses, hex digits for the numeric
  layer; a "programmer" variant with `0x`/`0b`.
- **Live preview in the editor**: render the real `KeyboardView` under the row chips
  so width and caption decisions are visible immediately.

## 5. Trackpad, grown up

- **Dockable trackpad strip**: a row-level setting (`TRACKPAD` as a row type, not just
  a key) that spans the full width — the natural shape for a touchpad.
- **Two-finger scroll → PgUp/PgDn**, and two-finger tap → right-click-ish
  (`Shift+F10`).
- **Ctrl-drag → word movement**, Shift-drag → selection. Turns the trackpad into a
  cursor tool rather than an arrow-key firehose.
- **Acceleration + dead zone**: distance → keys-per-dp curve, so short taps stay
  precise and long swipes travel far.
- **Tap behaviour setting**: Enter vs. nothing vs. left-click (for remote-desktop-ish
  hosts).

## 6. Look & feel

- **★ Settings search**: the settings screen is already 238 lines with ~25 controls.
  A search box (Compose `LazyColumn` filter over a settings registry) pays for itself
  as soon as one more section lands.
- **Key shape/radius options, gradients, per-key-class accent colors** (modifier vs.
  text vs. function), font weight, shadow/elevation — all cheap in `KeyView`.
- **Dynamic type**: honour the system font scale and add a "compact" density mode.
- **Theme export/import** (roadmap 10) as JSON, plus "share this theme" via the codec
  pattern already used for layouts.
- **Backdrop blur** behind the keyboard now that the IME window is translucent
  (`applyWindowTranslucency`). `Window.setBackgroundBlurRadius` on API 31+ is one
  line; older devices fall back to the opacity setting.
- **Sound packs and haptic strength** (roadmap 8), plus per-key-class silencing.
- **Keyboard resize handle**: drag the top edge to change height, snapping to the
  portrait/landscape percentages.
- **ThemeMode is dead code**: `enum class ThemeMode` exists but nothing uses it —
  either wire it to "follow system light/dark" or delete it.

## 7. Onboarding & settings hygiene

- **Gesture tour**: swipe-to-switch-layout, long-press alternates, trackpad, swipe on
  backspace — all invisible until discovered. A three-card tour in `SetupScreen` (with
  a live keyboard to try them on) fixes the biggest discoverability gap in the app.
- **Profile export/import**: every setting + layouts + macros in one text blob. This is
  the backup story for a keyboard this configurable.
- **"What's new" sheet** driven by a version constant, plus a settings entry for it.
- **Per-section reset** instead of only "reset everything".

## 8. Accessibility & localisation

- **★ French and German strings.** `method.xml` already advertises `fr_FR` and `de_DE`
  subtypes but `res/` only has `values/` — the keyboard tells users it speaks French
  and then greets them in English. Add `values-fr`, `values-de` and a language note in
  the subtype labels.
- **High-contrast theme** and a **large-target mode** (wider keys, taller rows) beyond
  the existing size sliders.
- **TalkBack**: `a11yLabel()` exists; add custom actions (long-press action, alternates)
  so screen-reader users can reach the second function of a key.
- **Sticky keys / reduce motion** for users who can't hold a key and for those who
  don't want the layout flash animation.

## 9. Privacy & security (a differentiator, not a checkbox)

- **Password-field policy**: in `InputType.TYPE_TEXT_VARIATION_PASSWORD`, disable
  snippets, macros and clipboard content, and show a subtle "secrets" shield. Nobody
  wants their ssh passphrase one long-press away in a chat app.
- **Clipboard guard**: never offer clipboard history entries marked
  `ClipDescription.EXTRA_IS_SENSITIVE`.
- **Explicit no-learning statement** in the About screen (true today — there is no
  telemetry, no network code at all) and keep it that way.
- **Host-mode safety**: when the type pad is used in a support session, offer a
  "session log off" that clears the pad and the clipboard on exit.

## 10. Engineering & release hygiene

- **★ Screenshot/golden tests** for the keyboard (Roborazzi/Paparazzi): layout rows,
  pressed states, opacity, fonts, trackpad. Right now nothing catches a visual
  regression, and the keyboard is entirely visual.
- **Codec fuzzing**: the layout/macro text format is hand-rolled; a small fuzz test that
  feeds random control characters and truncations would prove the "corrupt entry is
  skipped" promise.
- **Instrumented IME tests**: `app/src/androidTest` has dependencies but no tests. An
  IME can be driven with `InputMethodService` + a test `EditorInfo` to assert
  commit/delete behaviour end to end.
- **Baseline profile + macrobenchmark** so the keyboard appears under ~100 ms on cold
  start; also measure composition time for big custom layouts.
- **Lint + detekt + ktlint in CI** (today: tests + assemble only) and a `CHANGELOG.md`
  generated from PR titles.
- **Release automation**: the workflow already supports a keystore; add tag-driven
  version bump, changelog extraction and F-Droid/Play metadata generation.

## 11. Distribution & docs

- **F-Droid / IzzyOnDroid metadata** (`fastlane/metadata/android`), a reproducible-build
  note, and a privacy-policy stub that says "no data leaves the device".
- **README screenshots and a GIF** of the swipe/trackpad/macro flow — the repo currently
  has no images at all, and this app is hard to explain in prose.
- **Issue templates** for "keyboard doesn't appear" with the exact checklist the
  architecture doc already contains (enable IME, select IME, hardware keyboard, etc.).

## 12. Wild cards (fun, but think twice)

- **Remote-control panel**: a Host Mode screen combining type pad, trackpad, a bank of
  macro buttons and a live "what I sent" log. Basically a companion app for support
  sessions, using the pieces we already have.
- **Layout sharing via QR** between two phones in the same room.
- **Command palette** (roadmap 6): `⌘K`-style search over settings, layouts, snippets and
  macros, triggered by a key or by typing `:` at the start of a line.
- **A CLI companion** (`termboard-cli`) that pushes a macro into the keyboard over adb —
  cute for demos, mostly a test harness for the broadcast API.
- **Game pad layout** (custom layout template, no new code) — a nice showcase of what
  custom layouts can do.
- **On-device "did you mean" for shell commands**: an offline dictionary of common
  commands offered as alternates when a token is 1–2 characters off. No network, no
  model, just a small table — the kind of thing that fits the app's privacy stance.

---

## If only five things land next

1. **Alt key + Ctrl long-press chord palette** — closes the biggest terminal gap. (S)
2. **Live macro recording from the notification** — makes macros useful outside a demo. (M)
3. **Space-drag cursor + configurable key repeat** — the two most-felt typing frictions. (S)
4. **Settings search + gesture tour** — the app is now too configurable to discover by tap. (S/M)
5. **Golden screenshot tests + lint in CI** — protect the visual surface before adding more. (M)
