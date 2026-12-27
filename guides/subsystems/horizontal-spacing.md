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
