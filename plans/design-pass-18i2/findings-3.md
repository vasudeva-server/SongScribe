# Design pass 18i2, step 3: unrepresentable states and placement — findings

**Guards retired: 1** (C7, `neighbor != hairpin`; no declared `@Nullable` is retired). **Types introduced
to carry an invariant the code checks at runtime: 0.** C1 and C2 make `DynamicGeometry` carry two
invariants that no code checks today.

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `plans/` or `guides/`.

## Decisions

### D1. Where the closed end of a wedge is stated for a `Hairpin.Kind`

**Decision:** B. `Hairpin.Kind.closedTip()` returns `HairpinShape.Tip`, and `HairpinRenderer` calls it.
The con of B names no case that fails: a change of `Tip` edits the switch at
`ui/renderer/HairpinRenderer.java:70-73` under A too, and `dom` imports `shape` already
(`dom/ArticulationType.java:25`).

`ui/renderer/HairpinRenderer.java:68-73` maps `CRESCENDO` to `HairpinShape.Tip.LEFT` and `DIMINUENDO` to
`Tip.RIGHT`. The result is a function of the kind alone, and this is the only mapping
(`ide_search_text` `HairpinShape\.lines` over `songscribe/**`: `HairpinRenderer.java:75` only).

- **A. It stays in `HairpinRenderer`.**
  - Pro: each consumer of `Kind` maps it to its own vocabulary where it uses it
    (`io/musicxml/WedgeTypeMapping.java:44`, `undo/OpNames.java:147,333`,
    `ui/selection/RangeQueries.java:374,381`), and `HairpinShape.Tip` is the vocabulary of a drawing.
  - Con: the notation fact "a crescendo is closed at the left" is stated only inside a render helper of
    row 19g, not on the type whose value decides it, so nothing that holds a `Kind` can ask it.
- **B. `Hairpin.Kind.closedTip()` returns `HairpinShape.Tip`.**
  - Pro: the operation is on the type whose value it is a function of. `dom` already imports `shape`
    (`dom/ArticulationType.java:25`), so no new package direction appears.
  - Con: `dom/Hairpin` then names the parameter type of a drawing primitive, so a change of
    `HairpinShape`'s parameter edits the model.

Leaning to A: the mapping converts a model value into the input of one drawing, as the other consumers
convert it into theirs, and no second consumer of the closed end exists.

## Confirmations

**Decision:** confirmed as written, except C8, which carries its own line.

### C1. `DynamicGeometry` becomes the geometry of the dynamic on one element

*A structure with one sound form; it is the form of step 2's C5.* A final class that holds the element and
its dynamic, with a private constructor and one factory, `static @Nullable DynamicGeometry
on(StaffElement)`, which does the `findAttachment(AttachmentKind.DYNAMIC)` lookup. `dynamic()`, `inkSs()`,
`advanceLeftOffsetSs()`, `advanceRightOffsetSs()` and `footprint` are instance members. A pair of an
element and a dynamic of another element cannot then be written.

Today `inkLeftOffsetSs`, `advanceLeftOffsetSs`, `advanceRightOffsetSs`, `footprint`
(`layout/DynamicGeometry.java:49-68`) and `HairpinEndpoints.dynamicTipOffsetSs`
(`layout/HairpinEndpoints.java:232-233`) take the two apart, and `HairpinEndpoints` does the same lookup
twice (`:184`, `:212`).

`null` from `on` is honestly partial: most elements have no dynamic.

This supersedes the `DynamicGeometry` half of step 2's C7, "no instance": the pairing that step 2's C5
gives this class is state between calls. `HairpinEndpoints` stays static.

Ruled out:
- A separate or nested pair record beside the static methods: a record's canonical constructor is public,
  so any pair can still be built. As a nested private-constructor class it leaves the outer class with no
  member of its own.
- Static methods that take only the element: each of them then returns an optional value or throws, and
  each caller repeats that branch for every edge it asks for.

### C2. `DynamicGeometry.footprint` takes the `LineColumns`

*An invariant no type carries.* `footprint(column, dynamic)` accepts a column of another element
(`layout/DynamicGeometry.java:64-68`). With C1 the object holds the element, so `footprint(LineColumns)`
reads `lineColumns.require(element).getXSs()` itself. If C1 is refused, the signature is
`footprint(LineColumns, StaffElement, DynamicAttachment)`.

Ruled out — `footprint(ElementColumn)` on the object: the column of another element compiles.

### C3. `DynamicGrouper.Member.OfDynamic` carries the `DynamicGeometry`

*A move onto the type of C1.* `OfDynamic(DynamicGeometry geometry, int elementIndex)`, built in
`DynamicGrouper.addDynamics` (`layout/stacking/DynamicGrouper.java:153-159`) from `on`.
`StructuralStacker.dynamicColumn` (`layout/stacking/StructuralStacker.java:435-439`), which finds the
element again by index, is deleted. The `dynamic == null` skip in `addDynamics` stays, on the result of
`on`. If C1 is refused, `OfDynamic` stays as it is.

### C4. `DynamicGeometry.widthSs` becomes private

`ide_find_references` shows callers only inside `DynamicGeometry` (`layout/DynamicGeometry.java:50,67`).

### C5. `DynamicGeometry.inkLeftOffsetSs` becomes private

`ide_find_references` on `songscribe.layout.DynamicGeometry#inkLeftOffsetSs`: `DynamicGeometry.java:55,66`
only.

### C6. The ink box stays on `DynamicGeometry`, not on `DynamicType`

*What stays.* `inkSs` and `widthSs` depend on the dynamic's type alone. The invariant that makes
`DynamicGeometry` the owner is the choice of box: the seat uses the ink box
(`layout/DynamicGeometry.java:36-42`) and a wedge pads from the advance box (`:53-62`). On
`DynamicAttachment.DynamicType` (`dom/DynamicAttachment.java:37`) the ink box would be apart from the
advance box and from the seat that reads both.

### C7. `HairpinEndpoints.hasOtherHairpin` is deleted

*A guard no caller can reach.* `neighbor != hairpin` (`layout/HairpinEndpoints.java:197-202`) rejects the
hairpin itself. The query asks for a hairpin that ends on this hairpin's anchor, or starts on its end
(`:123,125`), so the hairpin matches only when its anchor is its end. No path makes such a hairpin: it
needs `MIN_PITCHED_NOTES`, which is 2 (`dom/Hairpin.java:56`), in `spanning` and in both reshape paths
(`outcomeForRepointing`, `outcomeForDeletion`, which also reject `end <= anchor`), and `createCopy`
(`:398`) copies an existing hairpin.

`tip` calls `lineColumns.line().spanRegistry().hasSpan(Hairpin.class, bound.meetsHere())`. The method, its
comment and the `hairpin` argument it needed go.

### C8. `Bound` holds the dynamic on the bound and the dynamic just outside it

**Decision:** `Bound(ElementColumn column, @Nullable DynamicGeometry outsideDynamic, Span.RangePredicate
meetsHere)`. The record holds no dynamic of its own column: `tip` reads that one with
`DynamicGeometry.on(column.getElement())`, so a `Bound` whose dynamic is not the dynamic of its column
cannot be written. The rest of the item stands.

*A structure with one sound form; it answers where step 2's C1 five facts are stated.*
`Bound(ElementColumn column, @Nullable DynamicGeometry dynamic, @Nullable DynamicGeometry outsideDynamic,
Span.RangePredicate meetsHere)`. `Bound.of` states per end the index, the neighbor index (`begin - 1`,
`end + 1`) and the predicate. `dynamicTipXSs(LineColumns, DynamicGeometry, SpanEnd)` is then total: its
`int index` parameter, its two early returns and its `OptionalDouble`
(`layout/HairpinEndpoints.java:176-192`) go.

The `line.hasIndex` check stays, once, in `Bound.of` where the neighbor index is computed: the anchor at
index 0 and the end at the last index produce it. Both `@Nullable` components are honestly partial.
`ownTipOffsetSs` (`:211-219`) reads `DynamicGeometry.on(element)` and keeps its `null` branch, which every
element without a dynamic reaches.

If C1 is refused, `Bound` holds `@Nullable ElementColumn outsideColumn` instead.

Ruled out:
- Keep the raw index: the neighbor's position is derived from `intoWedge`
  (`:161`, `bound.index() - intoWedge`), a sign with another meaning, and the function accepts any `int`.
- A nullable neighbor accessor on `Line`: it adds model surface for this one reader.

### C9. The direction into a span is on `SpanEnd`

*A structure with one sound form.* `SpanEnd.inwardSign()`: 1 for `LEFT`, -1 for `RIGHT`.
`HairpinEndpoints.intoWedge` (`layout/HairpinEndpoints.java:133-138`) is deleted, and
`TieLayout.attachedXSs` (`layout/TieLayout.java:229-232`) returns
`centerXSs + end.inwardSign() * inwardOffsetSs`. The tuplet's `boundEdgeXSs` uses no sign. This does not
move the meeting predicate, which step 2 keeps off `SpanEnd`.

### C10. The tip's placer has two values

*Step 2's C2, form.* `enum Placer { DYNAMIC, NOTE }`. The only read is `placedBy() == Placer.DYNAMIC`
(`layout/HairpinEndpoints.java:85`). `MEETING_HAIRPIN` and `COLUMN` (`:103-107`) are written at `:158,167`
and never told apart; both place the tip from a notehead. The minimum-length rule that `compute` states
treats them alike (`:68-70`).

Ruled out:
- Three constants: two of them are dead as distinct values.
- `boolean placedByDynamic`: a boolean that selects between the two branches of `compute`.

### C11. The stacker has one path for a group of any size

*A duplication.* `StructuralStacker` computes a wedge's footprint and anchor in two paths
(`layout/stacking/StructuralStacker.java:443-446` and `:488-490`), and a dynamic's footprint and side
likewise (`:461-468` and `:495`). The second path exists for a group of one (`:388-391`), where the general
path gives the same placement: the group's reference line is that member's own, so the edge is
`innerEdgeYSs - offset + offset` with the same margin, which is what `stackAtAnchor`
(`layout/stacking/StackingLayer.java`, `placeAtInnerEdge` at `anchoredInnerEdge`) and
`placeAndReserveClamped` (`placeAtInnerEdge` at `clampedInnerEdgeYSs`) pass.

The `members.size() == 1` branch, `stackSoloMember`, `stackHairpin` and `stackTextDynamic` (`:416-423`,
`:486-496`) are deleted. `StackingLayer.stackAtAnchor` (`StackingLayer.java:68`) goes too: its only call
is `:490` (`ide_search_text` `stackAtAnchor\(` over `layout/**`). `placeAndReserveClamped` keeps its
callers in `NoteAttachedStacker`.

Ruled out — keep the solo path: a change of a wedge's anchor or a dynamic's side made in one path moves a
lone mark and not a grouped one, or the reverse.

### C12. `TieLayout.attachedXSs` asks the column for the notehead

*A duplication in a reader of `SpanEnd`.* `layout/TieLayout.java:223-224` derives the notehead width from
`getType().getElementWidthSs()` and the center from it. `ElementColumn.getNoteheadWidthSs()` and
`getNoteheadCenterXSs()` own both, and give the same values for a note, which every tie end is.

### C13. What stays with its guards

*What stays.*

- `HorizontalSpacingCalculator.hairpinReservationFloorSs` keeps both guards
  (`layout/HorizontalSpacingCalculator.java:643-652`): an insertion preview spaces a column whose element
  the line does not contain, and most adjacent pairs have no hairpin. That the floor ignores a meeting
  hairpin and a neighbor's dynamic is carried to pass 18j (`plans/design-pass-register.md`).
- `LineColumns.require` keeps its throw, and `compute` keeps its precondition (step 2's C7).
- `compute`'s `Math.max(x2Ss, x1Ss)` and minimum-length branch (`layout/HairpinEndpoints.java:85-98`) are
  engraving rules on reachable input, not guards.
- `StructuralStacker.boundEdgeXSs` (`:357`) stays for pass 18i4, which owns its move
  (`plans/design-pass-register.md`, "→ Pass 18i4").
- `HairpinShape` and `HairpinRenderer` hold no guard and no `@Nullable`.
