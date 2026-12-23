# Design Pass — `layout`: line spacing and lyric measurement

Run by `/design-pass 18e` — register row `18e`, *Line spacing and lyric measurement*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/layout/LyricFontMetrics.java`
- `src/main/java/songscribe/layout/LyricMeasurement.java`
- `src/main/java/songscribe/layout/LyricRowGeometry.java`
- `src/main/java/songscribe/layout/LyricWidths.java`

Members that steps 2 and 3 changed or added in types of other rows (`git diff 4fb74610f HEAD -- src`) are
also in the target. `LineSpacing`, `InsetsSs` and `LyricRenderMetrics` are gone: findings documents 2 and 3
state what replaced each.

Tests: no test class has one of these types as its subject. `layout/LineLayouts`,
`layout/KeyEditFitCalculatorTest`, `layout/HorizontalSpacingCalculatorTest`,
`layout/AnnotationPlacementTest` and `ui/dialog/SongSettingsControllerTest` (all under
`src/test/java/songscribe/`) use them, and belong to other rows.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system: `LyricRowGeometry`, `LyricRenderMetrics`, `LyricMeasurement`; `LineSpacing` and `InsetsSs` are placed at step 3. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

- `LyricLayoutBuilder.Widths` (the word space and the hyphen cell) and
  `LyricLayoutBuilder.PLACEHOLDER_TEXT` (`layout/LyricLayoutBuilder.java:129,98`) belong to lyric
  measurement: `LyricRenderMetrics` builds the one and measures the other
  (`layout/LyricRenderMetrics.java:49,59,61`), and also holds the font and the width of the "?". Lyric
  placement (18k) comes later. Move them. Decide whether `LyricLayoutBuilder.opensExtender` (`:474`) and
  `MIN_MELISMA_LENGTH_SS` (`:88`), which `HorizontalSpacingCalculator` reads
  (`layout/HorizontalSpacingCalculator.java:404,600`), are measurement or spacing (18j), and move each to
  that row's types, never to Lyric placement.
- `InsetsSs` has one user, `ui/component/LyricEditor`. Step 3 places it.

## Findings raised

- **→ Step 5.** `LayoutResult.lineHeightSs` has no production caller (`ide_find_references`): only
  `layout/MovedMarkHeightTest` calls it, so it is surface that exists for a test.
- **→ Step 7.** `e2e/LyricEditorLineFitTest` changed in steps 2 and 3.

## Domain promises decided
