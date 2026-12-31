# Horizontal Spacing

Read `HorizontalSpacingCalculator` first.

## Membership

- `HorizontalSpacingCalculator`
- `HorizontalPlacement`
- `InsertionPlacement`
- `PreviewPlacement`
- `PreviewSlot`
- `LayoutElementMemo`
- `EditFitGate`
- `ElementColumn`
- `ElementColumnBuilder`
- `ColumnGap`
- `GapKind`
- `SprungGap`
- `LineColumns`
- `VerticalBand`
- `MeasuredLine`
- `Spring`
- `SpringSpacer`
- `SpringSolveResult`
- `OpticalSpacing`
- `LyricLift`

## Rules

- Take the place of a hairpin's tip only from `HairpinEndpoints`.
- Give a hairpin its room as yielding room, never as a strut, because a hairpin must never make a
  line too long or cause an edit to be refused.
- Make a change of where `HorizontalPlacement` puts a column in `MeasuredLine` and `InsertionPlacement` too, because
  these two do not use it. Without that, an edit that the fit check accepts can overfill its line, and a preview can
  stand where its element does not land.
- Keep two neighboring stems of a beam at least `BeamMetrics.STUB_LENGTH_SS` divided by LilyPond's
  `beamlet-max-length-proportion` apart, because SongScribe draws a partial beam at a fixed length and does not apply
  LilyPond's limit.
