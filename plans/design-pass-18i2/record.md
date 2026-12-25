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
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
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
- `SpanEnd` stays one type, in the hairpin system. Its three readers are `HairpinEndpoints`, the tuplet's
  `StructuralStacker.boundEdgeXSs` and `TieLayout.attachedXSs`. `HairpinEndpoints` and
  `TieLayout.attachedXSs` also call its `inwardSign()`. Settled at the map of row 18i.
- `HairpinEndpoints` owns the reference element and the offset of a wedge tip for all four tip rules. Spacing
  asks it for the least distance between the origins of the two reference columns
  (`HairpinEndpoints.requiredRoom`) and states no tip rule of its own. Settled at the map of row 18i.

## Findings raised

## Domain promises decided

- A wedge keeps its minimum length while the line has room, and gets shorter on a line that would otherwise
  run past the margin. This applies to every hairpin. A hairpin never makes a line too long and never causes
  an edit to be refused.
- A wedge between notes that the notator moved together keeps its minimum length, or the length that spacing
  gave it on a full line, even when it then passes its last note and crosses the next hairpin. Only a right
  tip that a text dynamic placed stays in its place there.
