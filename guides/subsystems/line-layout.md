# Line Layout

Read `LayoutEngine` first.

## Membership

- `LayoutEngine`
- `LayoutResult`
- `ElementColumn`
- `ElementColumnBuilder`
- `ColumnsByElement`
- `HorizontalSpacingCalculator`
- `InsertionSpacingCalculator`
- `Spring`
- `SpringSpacer`
- `SpringSolveResult`
- `OpticalSpacing`
- `LyricLift`
- `LyricLayoutBuilder`
- `LyricRowGeometry`
- `LyricEditFitCalculator`
- `KeyEditFitCalculator`
- `LineKeys`
- `LyricMeasurement`
- `MeasuredLine`
- `CautionaryKeySignature`
- `StaffExtents`
- `ShapeProfile`
- `VerticalStackingCalculator`
- `NoteAttachedStacker`
- `StructuralStacker`
- `SystemStacker`
- `StackingLayer`
- `DynamicGrouper`
- `HairpinEndpoints`
- `DynamicGeometry`
- `MetronomeContent`
- `TextBlock`
- `LineStack`
- `AnnotationSquiggle`
- `HitRegionBuilder`

## Rules

- Write every reservation a mark makes into the `StaffExtents` layer of the tier that places it, because a later tier clears only what an earlier one wrote.
- Draw in the renderer only geometry that layout measured, because the hit region and the collision reservation derive from the same numbers and a second measurement cannot be noticed when it differs.
