# Vertical Stacking

Read `VerticalStackingCalculator` first.

## Membership

- `songscribe.layout.stacking`
- `StaffExtents`
- `ShapeProfile`
- `SupportPadding`
- `Chord`
- `LinearRun`
- `Footprint`
- `CollisionRegion`
- `MarkRegions`
- `IntrinsicHeight`
- `DecorationLayouts`
- `DecorationLayout`
- `AttributionMetrics`

## Rules

- Write every reservation a mark makes into the `StaffExtents` layer of the tier that places it, because a later tier clears only what an earlier one wrote.
- Describe the space a composite mark reserves as `MarkRegions`, offset from the top-left corner of the mark's box, and place it with `StackingLayer.reserveTypeset` when it is a `DecorationContent` and with `StackingLayer.reserve` when it is not.
- Move content drawn in the frame of a mark's regions by the same `MarkRegions.Aligned.topYSs` as the regions, because a shift of only one separates the reservation from the ink.
- Take the height of a line above its staff from the content that no mark offset moves and from each mark
  where it is drawn, because a layer that holds a mark at its natural place leaves empty space when the
  user moves the mark.
- Write the signs of a key change and of a cautionary key signature only into layers that marks clear,
  and take them out of a layer before you read the height of the line from it, because key signs reserve
  room for marks and not for the line.
- Place the attribution block against the reservations without the key signs, because it is not a mark:
  it clears a mark that stands higher to clear a sign, and never the sign itself.
- Never store a `Footprint` in a `CollisionRegion`, or a `CollisionRegion` in a `Footprint`.
