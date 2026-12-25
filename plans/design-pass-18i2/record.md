# Design Pass — Hairpin geometry

Run by `/design-pass 18i2` — register row `18i2`, *Hairpin geometry*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/layout/HairpinEndpoints.java`,
`src/main/java/songscribe/layout/DynamicGeometry.java`,
`src/main/java/songscribe/layout/SpanEnd.java`. Tests:
`src/test/java/songscribe/layout/HairpinEndpointsTest.java`. `DynamicGeometry` and `SpanEnd` have no
test class.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system: `HairpinEndpoints`, `DynamicGeometry`, `SpanEnd`, with `HairpinEndpointsTest`. `DynamicGeometry` and `SpanEnd` come before `HairpinEndpoints`. No state or operation lacks an owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds. When a step completes, delete every note that no later step
acts on. A finding for a later step goes in *Findings raised*, not here.

## Findings claimed

- `Footprint` (`layout/Footprint.java:28`) is absolute on the line; `StaffExtents.ySet` and `yGet` clamp it
  to the line as it is. `CollisionRegion` (`layout/CollisionRegion.java:27`) is an offset from its mark's
  top-left corner; `CollisionRegion.footprintAt(markXSs)` converts. `CollisionRegion` holds no `Footprint`,
  because a relative X would then sit in a type that every reader takes as absolute. Do not merge them, and
  do not make `CollisionRegion` a `BBox`: `BBox` is glyph ink about a glyph origin, and a region is a
  reservation that need not be ink. Settled at pass 18c1.
- The components of `Footprint` and `CollisionRegion` stay bare `double`s with the `Ss` suffix. Operations
  that build one from another value are on the records: `Footprint.spanning(leftXSs, rightXSs)`,
  `expandedBy` and `rightXSs`; `CollisionRegion.footprintAt`, `bottomYSs`, `rightXSs` and `translateYSs`.
  The sites that remain construct from named locals or constants (for example `DynamicGeometry.java:54`). A
  role type for each component was refused. Do not reopen it for a call site that transposes two arguments.
- `SpanEnd` stays one type, in the hairpin system. Its three readers are `HairpinEndpoints.dynamicTipXSs`
  (`HairpinEndpoints.java:118`), the tuplet's `StructuralStacker.boundEdgeXSs`
  (`layout/stacking/StructuralStacker.java:331,357`) and `TieLayout.attachedXSs`
  (`layout/TieLayout.java:221`). Settled at the map of row 18i.
- `HairpinEndpoints` owns the offset of a wedge tip from its own element: the origin of the anchor column,
  the right edge of the end notehead, and the tip beside a text dynamic.
  `HorizontalSpacingCalculator.hairpinLeftTipOffsetSs` and `hairpinRightTipOffsetSs`
  (`layout/HorizontalSpacingCalculator.java:660-681`) state the same rules again, with equal values, and read
  `HairpinEndpoints` instead. A tip that a meeting hairpin or the dynamic of a neighbor column decides
  (`HairpinEndpoints.java:159,181`) is not an offset from one element, so it stays apart. Settled at the map
  of row 18i.

## Findings raised

- **→ Step 4.** The comment in the minimum-length branch of `HairpinEndpoints.compute` names
  `HorizontalSpacingCalculator.hairpinReservationFloorSs`.
- **→ Step 4.** `HairpinEndpoints.compute` does not state that the hairpin must be a span of the
  line of `lineColumns`.
- **→ Step 4, row 19g.** `HairpinRenderer.java:54-56,79-80` have `@param` tags that describe the state of
  the caller.
- **→ Step 5.** `HairpinRenderer.computeHairpinLines` (`:57`) is package-private and static. Check whether
  only tests call it.
- **→ Step 4.** The comment on `HairpinEndpoints.dynamicTipXSs` and the Javadoc of the members of
  `DynamicGeometry` describe the structure before step 3. Write them against the tree that step 3 leaves.
- **→ Step 5.** `HairpinEndpointsTest` builds against `compute` and `spanColumns`
  (`src/test/java/songscribe/layout/HairpinEndpointsTest.java:116,120`). Check it for a case that depends on
  a hairpin of one element.

## Domain promises decided
