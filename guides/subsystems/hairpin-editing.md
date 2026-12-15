# Hairpin Editing

Read `Hairpin` first.

## Membership

- `Hairpin`
- `Spanning`
- `PendingHairpin`
- `RangeQueries`
- `HairpinAction`
- `AddHairpinCommand`

## Rules

- Recompute `RangeQueries.resolveHairpin` on every ask, because a hairpin added or undone
  without moving the selection makes a cached answer wrong.
