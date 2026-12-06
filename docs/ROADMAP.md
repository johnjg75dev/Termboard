# Suggested next features

Ordered by value-for-effort for a terminal keyboard.

1. **Sticky Ctrl/Alt (done as lock) + real Alt key** — Alt is the one modifier terminals still miss.
2. ~~**Emoji & kaomoji layer**~~ — done in 7.0.1 (grid + persisted recents); a searchable picker and kaomoji tab are the natural upgrade.
3. ~~**Macros**~~ — done in 7.1 (macro studio records taps and cursor movements; bind to any custom key). Next: edit a recorded macro step by step, and macro variables.
4. **Launcher shortcuts / quick actions bar** — send intent-based actions (`KEYCODE_APP_SWITCH`) row optional.
5. **Per-app layout memory** — remember symbol rows per packageName (Termux vs. editor vs. chat).
6. **Searchable command palette** from the keyboard (open settings, switch layout, copy snippet).
7. **Clipboard history** — pinned snippets today; add a scrollable history with pin/unpin.
8. **Key repeat tuning UI** and haptic strength selection.
9. **Multi-window/floating keyboard** — the dead preference was removed in 7.0.1; IME windows cannot float, this needs a separate overlay service.
10. **Themes export/import** as JSON for sharing.
11. ~~**Custom whole-keyboard layouts**~~ — done in 7.1 (per-key caption/width/tap/long-press, layouts ring with swipe, trackpad key, type pad fallback for hosts without text fields).
12. **Per-layout key reuse** — copy a key (or a whole row) between custom layouts, and import/export a layout as text.
