# Design Pass — `util`: `UIUtils`

Run by `/design-pass 26f4` — register row `26f4`, *UI utilities*.

**Status:** 🔄 in progress

**Target.** Production, with paths under `src/main/java/songscribe/`: `ui/UIUtils.java`,
`ui/ToolTip.java`, `ui/ComponentKeyBinding.java`, `ui/DialogWindows.java`, `ui/UsableArea.java`, and the
`ActionPresentation.Icon` hierarchy in `ui/action/ActionPresentation.java`. Tests, under
`src/test/java/songscribe/`: `ui/UIUtilsTest.java`, `ui/ToolTipTest.java`, `ui/ComponentKeyBindingTest.java` and
`ui/UsableAreaTest.java`, with the helper `ui/SwingHtmlText.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: it changes types, so step 3 has its own document. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | `Toolbar` is in `ui/component/toolbar`, so item 14's `Toolbar.initButton` is public. |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | `ActionPresentation` has no test: it holds data only. |
| 6 Coverage and mutation | ✅ | n/a | — | Mutation was not run. |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- Pass 26a kept `UIUtils.spacingBorder(FlatLafKey<Insets>)` (`ui/UIUtils.java`) in
  `UIUtils`, because Java cannot declare a member of `FlatLafKey<T>` for one `T` only.
- `UIUtils.isLeftClick` (`ui/UIUtils.java`) is the one rule for the left button, and asks
  `MouseEvent.getButton()`. `SwingUtilities.isLeftMouseButton` also answers yes for a right press while the left
  button is down: do not go back to it.
- `UIUtils.plainTextHtml` (`ui/UIUtils.java`) is public since pass 26f2, because the title bar of
  `MainFrame` shows a file name in HTML. It is the one place that escapes text for HTML.
- `UIUtils.hexRgb` (`ui/UIUtils.java`) is the one format of a color as `#rrggbb`.
  `KeyCellRenderer` and the title bar of `MainFrame` read it. `carry-forward.md` keeps this finding
  for pass 25z, which owns the title bar: when `hexRgb` moves, correct it there.

## Findings raised

- **→ Step 4.** State what `ActionPresentation.Icon.Glyph.fontSize` (a point size of the icon font) and
  `Icon.Svg.scaledSize` (the size that `GraphicUtils.getScaledThemedSVGIcon` takes) mean.

## Domain promises decided

None yet.
