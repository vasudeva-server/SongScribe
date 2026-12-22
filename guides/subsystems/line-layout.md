# Line Layout

Read `LayoutEngine` first.

## Membership

- `LayoutEngine`
- `LayoutResult`
- `StaffHeader`
- `StaffHeaderMetrics`
- `BeamScoring`
- `HorizontalNudges`
- `Beaming`
- `NoteGeometry`
- `AccidentalGeometry`
- `StemGeometry`
- `DotGeometry`
- `DotRow`
- `SlideGeometry`
- `SlideLayout`
- `TrillGeometry`
- `TupletGeometry`
- `EndingBracketGeometry`
- `BracketRange`
- `SpanEnd`
- `DynamicGeometry`
- `ElementAtColumn`
- `DecorationContent`
- `TypesetItem`
- `LineStack`
- `LineSpacing`

## Rules

- Draw in the renderer only geometry that layout measured, because the hit region and the collision reservation derive from the same numbers and a second measurement cannot be noticed when it differs.
