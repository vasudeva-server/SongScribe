# Design pass 18e, step 1 — Map

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

1. **Decision:** One system, no split: `LyricRowGeometry`, `LyricRenderMetrics`, `LyricMeasurement`.
`LYRICS_ROW_MARGIN_SS` and `EMPTY_BELOW_STAFF_LYRIC_INSET_SS` move into `LyricRowGeometry`. `LyricRowGeometry`
takes the ink above the baseline and alone applies the row margin, so `LyricRenderMetrics` does not add it.
`LineSpacing` is then a constants class of line stacking that shares nothing with lyric measurement; step 3 places
it, as it places `InsetsSs`. `BELOW_LYRICS_ANNOTATION_MARGIN_SS` belongs to Stacking (18n), its only reader
being `SystemStacker`.

**The row holds one system, so it is not split.** The system is the room a line's lyrics and staff
   take: `LineSpacing`, `LyricRowGeometry`, `LyricRenderMetrics`, `LyricMeasurement`. No test class has
   one of these as its subject.
   - Evidence: `LyricRenderMetrics` builds `LyricRowGeometry` (`layout/LyricRenderMetrics.java:65-67`),
     and both apply `LineSpacing.LYRICS_ROW_MARGIN_SS` to the same row (there, and
     `layout/LyricRowGeometry.java:45`). `LyricRowGeometry` also takes
     `EMPTY_BELOW_STAFF_LYRIC_INSET_SS` from `LineSpacing` (`:59`).
   - Ruled out: line spacing and lyric measurement as two systems. The lyric row's margin and height
     would then be a rule that each system keeps half of.

2. **`InsetsSs` is a member of no system. It stays claimed by this pass, and step 3 places it.**
   - Evidence: `ide_find_references songscribe.layout.InsetsSs` answers one user,
     `ui/component/LyricEditor.java:133` (row 25). No type of the system above reads it.

3. **Decision:** `MIN_MELISMA_LENGTH_SS` is a constant on the moved `Widths` type, not a font-derived accessor of
`LyricRenderMetrics`.

**The minimum melisma length (`MIN_MELISMA_LENGTH_SS`) belongs to lyric measurement, in this
   system, beside the width of the hyphen cell.** Not to Horizontal spacing (18j) or Lyric placement
   (18k).
   - Evidence: `layout/HorizontalSpacingCalculator.java:405,600,809` reserves the length, and
     `layout/LyricLayoutBuilder.java:571` draws it (`ide_find_references`). The hyphen's counterpart is
     already measurement's (`layout/LyricRenderMetrics.java:61-63`).
   - Ruled out: Horizontal spacing. The least room of the two connectors would then have two owners,
     and the length of a drawn extender would be a property of the solver.

4. **Decision:** Delete `LyricLayoutBuilder.opensExtender`; both callers call `Lyric.Syllable.sustainsMelisma()`,
which already states the same fact. Keep the `instanceof Lyric.Syllable` at
`HorizontalSpacingCalculator:404`, because a `MELISMA` carrier also sustains.

**`opensExtender` belongs to `Lyric.Syllable` in `dom`, not to measurement or to spacing.**
   - Evidence: its body reads only `syllable.end()` (`layout/LyricLayoutBuilder.java:474-476`). Its
     callers are `layout/LyricLayoutBuilder.java:295` and `layout/HorizontalSpacingCalculator.java:404`.
   - Ruled out: a type of measurement or of 18j. The answer depends on no width, font or spacing, and
     the operation would sit apart from the one value it is a function of.
