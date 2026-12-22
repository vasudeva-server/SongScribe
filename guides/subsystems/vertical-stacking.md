# Vertical Stacking

Read `VerticalStackingCalculator` first.

## Membership

- `songscribe.layout.stacking`
- `StaffExtents`
- `ShapeProfile`
- `SupportPadding`
- `Chord`
- `Footprint`
- `CollisionRegion`
- `MarkRegions`
- `IntrinsicHeight`
- `DecorationLayouts`
- `AttributionMetrics`

## Rules

- Write every reservation a mark makes into the `StaffExtents` layer of the tier that places it, because a later tier clears only what an earlier one wrote.
