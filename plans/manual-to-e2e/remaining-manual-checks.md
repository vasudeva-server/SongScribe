# Manual Checks That No E2E Test Covers

Each row names a check in `src/test/manual/songscribe/ui/` that stays manual, and what
blocks an e2e test for it. To automate a row, remove its blocker first.

| Checklist | Check | Blocker |
|---|---|---|
| `component/MessagesPanel.md` | 1, 2, 3, 18, 32, the tooltip-position clauses | The bounds of a lint mark's item are not public. `LintToolTipPlacementTest` covers the placement rule; only the wiring from the item to the rule is unchecked. |
| `component/MessagesPanel.md` | 14, the distinct-marks clause | Whether the three marks look different is a visual judgment. |
| `component/MessagesPanel.md` | 15, the playing clause | The playing color shows only during real MIDI playback. |
| `component/MessagesPanel.md` | 19, 20 | The mark must sit at the bottom or right edge of the screen, which needs the main window moved and sized to the display. `LintToolTipPlacementTest` covers the rule. |
| `component/MessagesPanel.md` | 31, the row-text clause | The text component of a report row is private to `ReportPanel`. |
| `dialog/KeyChange.md` | 6 | It needs a second monitor of a different height. |
| `dialog/SongSettings.md` | 24 | "No perceptible delay" is a judgment of time. |
| `dialog/Preferences.md` | 2, 8 | Each needs a restart of the application. |
| `dialog/Preferences.md` | 7, 7a, 8a | Each switches the theme of the main window, and every e2e class of a run shares that one window. |
| `dialog/Preferences.md` | 4 | The macOS application menu is native, so the robot cannot open it. |
| `dialog/Preferences.md` | 5 | "No perceptible delay" is a judgment of time. |
| `dialog/Preferences.md` | 11, 12, 13, 14 | Each promise is audible, and `MidiController` exposes no state that shows which instrument or volume played. |
