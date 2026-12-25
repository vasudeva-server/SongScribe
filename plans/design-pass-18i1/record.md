# Design Pass — Tie curve

Run by `/design-pass 18i1` — register row `18i1`, *Tie curve*. The branch is `design-pass-18i`.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/layout/TieLayout.java`,
`src/main/java/songscribe/shape/BezierBow.java`, and the readers of a tie layout:
`seedTieBounds` and `seedTieArcIntoExtents` in
`src/main/java/songscribe/layout/stacking/NoteAttachedStacker.java`, `addTies` in
`src/main/java/songscribe/layout/HitRegionBuilder.java`, and
`src/main/java/songscribe/ui/renderer/TieRenderer.java`. Tests, under `src/test/java/songscribe/`:
`layout/TieLayoutTest.java` and `shape/BezierBowTest.java`.

Step 3 also changed these members, and they belong to the target. Production, under
`src/main/java/songscribe/`: `dom/NoteOffsetLimits.java`, `layout/OpeningNoteOffsetLimits.java`,
`layout/HorizontalNudges.java`, `dom/Tie.java`, and the members that commits `482752e6d`, `bea0a7ab6` and
`6af4409a6` changed in `dom/Direction.java`, `dom/ChangeReason.java`, `dom/RecordedChange.java`,
`dom/SongLoad.java`, `layout/LayoutEngine.java`, `layout/LayoutResult.java` and
`layout/LineCrossingLimits.java`. Tests, under `src/test/java/songscribe/`:
`io/musicxml/NoteOffsetReadTest.java`, `dom/TieTest.java`,
`layout/HorizontalNudgesTest.java`, and the tie cases of `layout/LineCrossingLimitsTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

- The tie curve gets a geometry type beside `SlideLayout` and `TrillGeometry`. The
  computation and the `TIE_*` constants (`LayoutEngine.calculateTies` `:478`, `tieLayout` `:486`,
  constants from `:76`) and the Bezier evaluation (`NoteAttachedStacker.java:336-368`) move into it.
  `ui/renderer/TieRenderer.java:51` reads `LayoutEngine.TIE_OUTLINE_THICKNESS_SS` and then reads the
  new type. `shape/BezierBow.java` exists; step 2 decides whether the evaluation lands on it. Step 2
  also decides whether `LayoutResult.TieLayout` stays a stored result apart from that type, or whether
  one type is both, as `SlideLayout` is.
- `SlideLayout` is the precedent: it is a top-level type, and it is both the computed geometry of a slide
  and the result that `LayoutResult` stores. Do not nest it in `LayoutResult`: the two would then depend
  on each other. Do not move its computation to a class of its own: the constructor of
  `SlideLayout.Glissando` is private, and only the factory beside it stops a glissando that is too short
  to draw.
- The tie geometry type takes a `LineCrossingLimits` (`layout/LineCrossingLimits.java`)
  for the two open ends of a tie, and defines no pair of its own. `LineCrossingLimits.forTies` reads
  `LayoutEngine.NOTE_HEAD_GAP_SS` (`LayoutEngine.java:83`), so the two types depend on each other. Move the
  constant with the tie geometry, and let `forTies` read it there.
- `LayoutEngine.tieLayout` (`LayoutEngine.java:486`) takes the `Line.TiePlacement`, the
  `LineColumns` and the `LineCrossingLimits`, and reads the column of an end only where
  `placement.holdsAnchor()` or `holdsEnd()` says that the line holds it (`:548`). Add no type for the
  columns of a tie's two ends when the computation moves: it
  would state the three values of `TiePlacement.openEdge` a second time. `LineColumns.spanColumns` is the one
  resolution of the two columns of a span.
- Pass 18f added the tie cases of `layout/LayoutEngineTest` (`TiedPair`, `tieSeatSs` and the
  three `testATie…` methods), for the two lines of *Settled promises → Ties*. Their subject is the tie curve, so
  they move to the test of the tie geometry type.
- `LayoutResult.TieLayout` (`LayoutResult.java:493`) has twelve adjacent `double`s and needs
  a point type. Also `LayoutEngine.tieLineAvoidedHeightSs` (`LayoutEngine.java:731`; its two `double`s can
  be swapped past the `int` between them), `tieOuterEdgeDistSs` (`:770`) and
  `tieHeightForOuterEdgeDistSs` (`:774`).

## Findings raised

- **→ Step 7.** The unit test classes of the target are `TieLayoutTest`, `BezierBowTest`, `HorizontalNudgesTest`,
  `LineCrossingLimitsTest`, `TieTest` and `NoteOffsetReadTest`.
- **→ Step 9.** For pass 18n, which owns `NoteAttachedStacker`: `TieLayoutTest` asserts that a fermata and an
  accent clear the tie of their note by their padding (`NoteAttachedStacker.seedTieArcIntoExtents`).
  - Move the fermata test and the accent test of `TieLayoutTest` to a new `NoteAttachedStackerTest`.
  - State in the contract of `NoteAttachedStacker` that a mark clears the tie of its note by its padding.
  - Add rows for a staccato and for a trill, which clear a tie by the same rule and have no test.
  - State in the contract that a tie reserves its painted ink, the outline included, which reaches
    `TieLayout.OUTLINE_THICKNESS_SS / 2` past `outerCurve()`, and make the reservation do so. The moved rows
    measure from that edge. A mark over a tie then stands 0.025 staff space farther away, so the visual gate
    of pass 18n covers it.

## Domain promises decided

- Neither the middle of a tie nor either end touches a staff line.
- Two tied notes on a line keep at least the smallest gap between two notes, whatever offset a file holds.
- The part of a tie at a line break keeps at least 0.5 staff space, whatever offset a file holds, on a line
  that fits.
- A tie above a dotted note on a line passes over the dot, and its ends are never on a staff line or on a ledger
  line.
- A tie between undotted notes on the top or bottom staff line that curves into the staff is drawn as on an inner
  staff line.
