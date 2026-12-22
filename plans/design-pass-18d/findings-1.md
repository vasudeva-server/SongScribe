# Findings 1: Map of row 18d, Hit vocabulary

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except the entry that carries its own line.

### The row holds one system after `ElementHitGeometry` leaves

**System: Hit vocabulary.** Types: `hit/HitPriority`, `hit/HitRegion`, `hit/HitRegistry`,
`hit/HitTarget`. Test: `hit/HitTargetLivenessTest`. These share one invariant, that a click
resolves to one `HitTarget` by priority and then by smallest area (`HitRegistry.winsOver`,
`HitRegistry.java:98`). `package-info` states that the package imports only `songscribe.dom`.

**Order.** Nothing in this system takes a type from another row: `HitTarget` imports only `dom`
and `error`. Its consumers are `HitRegionBuilder` (18p), `LayoutResult` (18m) and
`ui/selection`, `ui/renderer` and `ui/component` (rows 19, 20, 25), so it comes before all of
them, which the register's order already says.

### `ElementHitGeometry` moves to row 18p, Hit resolution

**Decision:** `ElementHitGeometry` moves to row 18p. Row 18d holds `hit` alone.

**Structure.** `ElementHitGeometry` leaves this row. Row 18p takes it and decides where the
element's click rectangle is built. Row 18d's *Where* becomes `hit` alone.

**Evidence.**

- It is not vocabulary. It builds a `Rectangle2D.Double` from a `StaffElement`, the element's X,
  `NoteGeometry.noteStaffPositionToCoordinateSs` and `ElementSeat.seatSp`, and it names no
  `hit` type (`ElementHitGeometry.java:44-68`).
- It cannot join `hit`. `hit/package-info.java` allows `songscribe.dom` only, and both
  `NoteGeometry` and `ElementSeat` are in `layout`.
- It has one caller, `LayoutResult.elementHitRectSs` (`LayoutResult.java:175`; query
  `ide_find_references` on `ElementHitGeometry#elementHitRectSs` answered that one site). That
  method's callers are `HitRegionBuilder.addElements` (`:96`) and `LineSelectionHandler.markBoundsSs`
  (`:216`), plus three e2e drivers. The first builds the element's hit region, as its siblings
  `decorationHitRectSs`, `tieBoundsSs` and `beamGroupRectSs` build theirs inside
  `HitRegionBuilder`. The second is the hit box of a lint mark (`lintMarkAt`, `:203`).

**Con that rules out the other placements.**

- *Stay in row 18d.* It shares no invariant with the four `hit` types: it returns a
  `Rectangle2D.Double` and names none of them. The row would hold two systems.
- *Row 18c2, Note geometry.* That row would own `MIN_HIT_SIZE`, a click-size rule that none of
  its types read. Both readers of the rectangle are hit tests (`HitRegionBuilder.java:96`,
  `LineSelectionHandler.java:203,207`).
- *A row of its own.* It would split the rule "which region each kind registers, and its shape"
  between two rows, because its siblings are in `HitRegionBuilder`.

**Acts on.** 18p decides whether the rectangle becomes a member of `HitRegionBuilder`. 18m, which
comes before 18p, removes the delegate `LayoutResult.elementHitRectSs`. 18d does not follow 18c.

### Nothing in the row has no owner

Every state and operation has one owner among the four types:

- Priority rank: `HitPriority.rank`, assigned per kind by `HitTarget.*.priority()`.
- Resolution of overlapping regions: `HitRegistry.hitRegion` and `winsOver`.
- Whether a selected target still exists on a line: `HitTarget.Selectable.isLiveOn`, with the
  span test in the private `HitTarget.isRegisteredOn`.
- Which region each kind registers, and its shape: `HitRegionBuilder` (18p), outside this row.
