# Design Pass — Span mark geometry

Run by `/design-pass 18i3` — register row `18i3 + 18i4 + 18i5`, *Span mark geometry*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/layout/TrillGeometry.java` (18i3)
- `src/main/java/songscribe/layout/TupletGeometry.java` (18i4)
- `src/main/java/songscribe/layout/EndingBracketGeometry.java` (18i5)
- `src/main/java/songscribe/layout/BracketRange.java` (18i5)
- `src/main/java/songscribe/layout/stacking/StructuralStacker.java` (18i4): only what feeds the tuplet bracket,
  `stackTuplets`, `collectNonRestSpannedColumns`, `rawObstacleTopSs` and `scriptObstacles`. The rest of the class
  is row 18n.

Tests:

- `src/test/java/songscribe/layout/EndingBracketGeometryTest.java` (18i5)
- `src/test/java/songscribe/layout/BracketRangeTest.java` (18i5)
- `src/test/java/songscribe/layout/TupletGeometryTest.java` (18i4)

No unit test names `TrillGeometry` or `StructuralStacker`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Changes on the page or for a click: a beam's clickable area is where the beam is drawn; the room of a tuplet bracket holds its arms (`BracketExtent.inkFootprint`); the clickable box of a bracketed number is on the number; a trill is drawn 0.04 staff space higher, in its box. Design: `layout/BeamEnds`, and one outline of an ending for the reservation and the drawing (`BracketRange`). Declined by the advisor: a record for the two ends of a `Trill` or a `Tuplet`, because each site would build it in place and a swap still compiles. No workaround is left. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | the user keeps the two changes of the page: the gap from a tuplet bracket, and the height of a trill |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed. The first two stay there
too, tagged for passes 18l and 18n only.

- **18i3, 18i4, 18i5.** `Footprint` (`layout/Footprint.java:28`) is absolute on the
  line; `StaffExtents.ySet` and `yGet` clamp it to the line as it is. `CollisionRegion`
  (`layout/CollisionRegion.java:27`) is an offset from its mark's top-left corner;
  `CollisionRegion.footprintAt(markXSs)` converts. `CollisionRegion` holds no `Footprint`, because a
  relative X would then sit in a type that every reader takes as absolute. Do not merge them, and do
  not make `CollisionRegion` a `BBox`: `BBox` is glyph ink about a glyph origin, and a region is a
  reservation that need not be ink, such as a text line box. Settled at pass 18c1.
- **18i3, 18i4, 18i5.** The components of `Footprint` and `CollisionRegion` stay bare
  `double`s with the `Ss` suffix. Operations that build one from another value are on the records:
  `Footprint.spanning(leftXSs, rightXSs)`, `expandedBy` and `rightXSs`; `CollisionRegion.footprintAt`,
  `bottomYSs`, `rightXSs` and `translateYSs`. The sites that remain construct from named locals or
  constants (for example `NoteAttachedStacker.java:230,301`, `StackingLayer.java:78`,
  `VerticalStackingCalculator.java:100,149`, `DynamicGeometry.java:93`). A role type for each component
  was refused because each construction site would wrap a bare `double` in place (for example
  `StackingLayer.java:78`), so a transposed argument still compiles: the role types prevent nothing.
  Do not reopen it for a call site that transposes two arguments.
- **18i5.** `EndingBracketGeometry.computeCollisionRegions` (`EndingBracketGeometry.java:184`)
  returns the regions of the whole ending (both brackets) as one `MarkRegions`, measured from
  `inkLeftXSs`; every region of an ending describes ink. A producer of a mark's regions keeps two facts,
  which `MarkRegions` rejects when broken: its highest region starts at vertical offset 0 and its leftmost
  at horizontal offset 0.
- **18i5.** The ending system owns the whole horizontal ink of an ending, as one `Footprint` of the
  `BracketRange.Pair`: `HairpinEndpoints.footprint` and `TrillGeometry.inkExtentSs` return a `Footprint`
  too. Today `EndingBracketGeometry.inkLeftXSs` gives the left edge, and
  `LayoutResult.DecorationLayout.Volta.widthSs` (`layout/LayoutResult.java:632-635`) computes the right edge
  from the second bracket and `HALF_STROKE_SS`. `Volta` reads the footprint. Settled at the map of row 18i.
- **18i4.** `SpanEnd` stays one type, in the hairpin system. Its three readers are
  `HairpinEndpoints`, the tuplet's `TupletGeometry.BracketExtent.boundEdgeXSs` and `TieLayout.attachedXSs`.
  `HairpinEndpoints` and `TieLayout.attachedXSs` also call its `inwardSign()`. Settled at the map of row 18i.
  `SpanEnd` holds only what its three readers share; the predicate for a hairpin that meets another stays in
  `HairpinEndpoints`.
- **18i4.** One rule gives the bound edge of one column for a `SpanEnd`: at the left, the notehead
  width less the stem thickness for an up-stem, and otherwise 0; at the right, the notehead width.
  `TupletGeometry.BracketExtent.boundEdgeXSs` (`layout/TupletGeometry.java:217`) is that rule.
  `TupletGeometry.BracketExtent.of` (`layout/TupletGeometry.java:120-122`) states it again and then subtracts
  `ARM_EXTENSION_SS`. The two are not equal: the first reads the first column that is not a rest, and the second
  reads the tuplet's anchor, so they differ where the tuplet starts on a rest. The up-stem test goes on the note
  element, and `Tuplet.anchorStemUp` (`dom/Tuplet.java:134`) delegates to it. Settled at the map of row 18i.
- **18i4.** `TupletGeometry.BracketExtent.slopeDySs` (`layout/TupletGeometry.java:148`) has a `size() < 2`
  guard. `Tuplet.MIN_PITCHED_NOTES` is 1, and *Tuplets* in `plans/design-pass-register/settled-promises.md`
  offers "rest, rest, note" as a triplet, so a list of one column is reachable. Only the empty list is not.
  Decide the guard at step 3.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 3.** `TrillGeometry.isSingleNote(Trill)` (`layout/TrillGeometry.java:42`) reads only the
  `Trill`. Its two readers are `TrillGeometry.inkExtentSs` (`:49`) and `TrillRenderer.java:91`.
- **→ Step 3.** `TrillGeometry.inkExtentSs` (`layout/TrillGeometry.java:46`) returns a `Footprint`
  and carries the `Ss` suffix of a bare `double`. Its siblings are `HairpinEndpoints.footprint` and
  `DynamicGeometry.footprint`.
- **→ Step 3.** `EndingBracketGeometry` measures the literals `"1."` and `"2."`
  (`layout/EndingBracketGeometry.java:61-65`), and `BracketRange.Slot.label()`
  (`layout/BracketRange.java:35-37`) builds the same two strings for `EndingRenderer.java:89`. The
  reservation and the drawing agree only while the two statements do.
- **→ Step 3.** The up-stem test is stated three times: `Tuplet.anchorStemUp` (`dom/Tuplet.java:134`),
  `TupletGeometry.BracketExtent.boundEdgeXSs` (`layout/TupletGeometry.java:230-232`) and
  `ElementColumn.stemDirection` (`layout/ElementColumn.java:199-203`), which returns the drawn
  direction of the column's element.
- **→ Step 3.** `TupletGeometry.BracketFrame(BracketExtent, Sloped)`, as `findings-2.md` C1 builds it,
  states the anchor X and the width twice, in the extent and in `Sloped.xSs` and `widthSs`, and its
  canonical constructor accepts a pair that disagrees. Pass 18m stores the extent in `Sloped`
  (`plans/design-pass-register/carry-forward.md`, *→ Pass 18m, and 18n*), so the form holds until then.
- **→ Step 3.** For an empty obstacle list the tuplet clearance is `+∞`
  (`TupletGeometry.BracketExtent.clearanceLeftYSs`, `layout/TupletGeometry.java:189`), so the rise that
  `StructuralStacker.stackTuplets` reads from the chord as `yEndSs - yStartSs` is NaN. The guard decision
  for that list settles this case.
- **→ Pass 18n.** `StackingUtils.STAFF_TOP_Y_SS` and `STAFF_BOT_Y_SS`
  (`layout/stacking/StackingUtils.java:43,49`) derive from
  `StaffPosition.OUTERMOST_STAFF_LINE_SP * Staff.HALF_SPACE_SS` the Y that `Staff.STAFF_HALF_SS` gives.
- **→ Step 5.** `StructuralStacker.rawObstacleTopSs` is package-private, and its one caller is
  `stackTuplets`, in its own class.
- **→ Step 5.** `StructuralStacker.collectNonRestSpannedColumns` is package-private, and its one caller is
  `stackTuplets`, in its own class.
- **→ Step 5.** `Tuplet.anchorStemUp` (`dom/Tuplet.java:128`) is public. Its one production caller is
  `Tuplet.isNumberOnly`, in its own class, and `TupletTest.java:474` is the other.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

None: an earlier decision settles each domain promise that step 4 wrote.
