# Design pass 18i2, step 2: class design — findings

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `plans/`.

## Decisions

### D1. Who states which box of the glyph a dynamic's layout X is the left edge of

**Decision:** neither A nor B. `RenderingUtils` gets `glyphOriginXFromLayoutLeft(layoutLeftXSs, glyph)`,
the X sibling of `glyphOriginYFromLayoutTop` (`ui/renderer/RenderingUtils.java:187-193`), in this pass.
`DynamicMarkingRenderer.java:53`, `FermataRenderer.java:58` and `ArticulationRenderer.java:95,106` call
it; the articulation passes the left edge of its centered box. `FermataRenderer.FERMATA_BBOX_LEFT_SS`
(`:34-35`) goes. The rule "a placed X is the left edge of the ink" is a rule of every placed glyph, and
the Y helper already states its other half there, so no structure waits for row 19h.

`DynamicGeometry.footprint` (`layout/DynamicGeometry.java:53-57`) seats a dynamic by the left edge of
its **ink** box (`inkSs`, `:40-42`). `DynamicMarkingRenderer.render`
(`ui/renderer/DynamicMarkingRenderer.java:51-53`) turns the placed X back into the glyph origin with
`decorationLayout.xSs() - SMuFLMetadata.bboxSs(glyph).leftSs()`: it reads the ink box from
`SMuFLMetadata` itself, not from `DynamicGeometry`. The choice of box is stated twice, and nothing
ties the two. `DynamicMarkingRenderer` belongs to row 19h (`plans/design-pass-register.md:221`).

- **A. The renderer reads `DynamicGeometry` now.** `DynamicGeometry` gets the inverse of its own
  seat, the glyph origin X for a placed left edge, and `DynamicMarkingRenderer.java:51-53` calls it.
  - Pro: the box is chosen in one type; a change of the seat box in `DynamicGeometry` moves the drawn
    glyph with it.
  - Con: `FermataRenderer.java:35` and `ArticulationRenderer.java:106` make the same derivation from
    `SMuFLMetadata.bboxSs(...).leftSs()` for their own marks (query: `ide_search_text` `.leftSs()`,
    code, `ui/renderer/**` — five matches, these three among them). After A the dynamic's renderer
    states it one way and its two siblings another, and the Y half of the same conversion stays the
    generic `RenderingUtils.glyphOriginYFromLayoutTop` (`DynamicMarkingRenderer.java:54`).
- **B. Carry it to pass 19h**, as one rule for all three renderers: the X sibling of
  `glyphOriginYFromLayoutTop`, or each renderer reading its mark's geometry type.
  - Pro: the three sibling sites get one form, chosen with all three in view.
  - Con: until 19h, a change of `DynamicGeometry.inkSs` to another box compiles and misdraws every
    dynamic by the difference of the two left edges (`DynamicMarkingRenderer.java:53`).

Leaning to B: the fact that A would centralize is "a placed glyph's X is its ink-left edge", which is
a rule of every glyph mark the stacker places and not of the dynamic, so `DynamicGeometry` is the wrong
owner for the renderer's half of it.

## Confirmations

**Decision:** confirmed as written, except C4, which carries its own line. In C1, the meeting predicate
stays off `SpanEnd`, because the tie and the tuplet share that type (`layout/TieLayout.java:221`,
`stacking/StructuralStacker.java:357`).

### C1. One tip walk over `SpanEnd`, not two mirrored methods

*A structure with one sound form.* What varies inside `HairpinEndpoints` is the end. Today the
precedence of the four rules is written twice: `leftEndpointXSs` (`layout/HairpinEndpoints.java:139-161`)
and `rightEndpoint` (`:163-188`), and the comment at `:169` says only "for the same reason as on the
left". The pair `dynamicLeftTipOffsetSs` / `dynamicRightTipOffsetSs` (`:214-222`) and the ternary at
`:132-134` are the same mirror. The structure:

```
HairpinEndpoints
  compute(hairpin, lineColumns): Footprint        signature unchanged; the minimum-length and
                                                  collapse rules (:91-104) stay here
  tip(hairpin, lineColumns, SpanEnd): Tip         private; the one precedence walk
  ownTipOffsetSs(StaffElement, SpanEnd): double   package-private; see C3
  record Tip                                      private; see C2
```

The facts that differ by end are five: the bound's index (`range.begin()` / `range.end()`), the
neighbor index (`- 1` / `+ 1`, `:159,181`), the predicate for a meeting hairpin (`Span.endingAt` /
`Span.anchoredAt`, `:154,176`), the direction that is into the wedge (`+` / `-`, `:156,178,217,221`),
and the bare tip (column origin / notehead right edge, `:160,187`). Where each of the five is stated is
step 3's question.

Ruled out — keep two methods: a reorder of the rules in one method compiles while the other keeps the
old order, which is the failure the comment at `:145-147` ("Do not reorder") guards by hand. The class
ports a single loop over both directions (class Javadoc, `:35-36`), so one walk is also the shape of
its source.

### C2. A tip carries the rule that placed it, for both ends; `HairpinEndpoints` owns it

*An invariant no type carries; owner named, form left to step 3.* `RightTip(double xSs, boolean
placedByDynamic)` (`:109-110`) is a mode-selecting boolean: it selects between the collapse branch and
the lengthen branch of `compute` (`:91-104`). The left tip is a bare `double` (`:87`). With C1 the walk
returns one private record for either end, and the record names what placed the tip. The owner is that
record inside `HairpinEndpoints`; no reader outside the class sees it (`compute` returns a `Footprint`,
`:106`).

### C3. `HairpinEndpoints.ownTipOffsetSs(element, end)` is the offset of a tip from its own element

*Confirmation of the claimed finding (record, "Findings claimed", fourth entry), as step 2 builds it.*
One package-private method gives the offset of a tip from the origin of its own element's column, for
the two rules that one element decides: beside its text dynamic (rule 1), and otherwise the bare tip
(rule 4) — 0 at the left, the notehead width at the right. The walk of C1 composes rules 1 and 4 from
the same two pieces, with rules 2 and 3 between them.

- `HorizontalSpacingCalculator.hairpinReservationFloorSs` (`layout/HorizontalSpacingCalculator.java:656-658`)
  becomes `MINIMUM_LENGTH_SS + ownTipOffsetSs(anchorElement, LEFT) - ownTipOffsetSs(endElement, RIGHT)`.
- `hairpinLeftTipOffsetSs` and `hairpinRightTipOffsetSs` (`:661-681`) are deleted. They restate the
  bare tip (`return 0` at `:665` against `anchorColumn.getXSs()` at `HairpinEndpoints.java:160`;
  `noteheadWidthSs` at `:677` against `getNoteheadRightEdgeXSs()` at `HairpinEndpoints.java:187`, which
  is `xSs + getNoteheadWidthSs()`, `layout/ElementColumn.java` `getNoteheadRightEdgeXSs`), and they
  repeat the lookup of the element's dynamic (`:662,674` against `HairpinEndpoints.java:126`).
- `dynamicLeftTipOffsetSs` and `dynamicRightTipOffsetSs` lose their one outside caller
  (`ide_find_references` on `songscribe.layout.HairpinEndpoints`: the only uses of the two outside the
  class are `HorizontalSpacingCalculator.java:668,680`) and fold into the walk.
- The floor's sum stays in `HorizontalSpacingCalculator`: what the floor reserves for is the item the
  register carries to pass 18j (`plans/design-pass-register.md:874-876`).

### C4. `DynamicGeometry` owns the advance box of a dynamic on its note

**Decision:** `DynamicGeometry` owns the offset of the glyph origin from the column origin, and the two
edges of the advance box as offsets from the column origin. The ground is not a second reader:
`HairpinEndpoints.java:210-211` derives the glyph origin, which is a fact of the dynamic alone, and `:216`
reads `SMuFLMetadata` past `DynamicGeometry`.

*A structure with one sound form.* The concept "where the glyph's advance box sits on the note" has
no owner: `HairpinEndpoints.advanceLeftEdgeOffsetSs` (`layout/HairpinEndpoints.java:206-212`) derives
the glyph origin from `DynamicGeometry.inkLeftOffsetSs` and `inkSs`, and `:216` adds
`SMuFLMetadata.advanceWidthSs(dynamic.getType().getGlyph())`. Neither depends on a hairpin. Both edges
of the advance box, as offsets from the column origin, move to `DynamicGeometry`, beside the ink box
(`layout/DynamicGeometry.java:40-51`). `HairpinEndpoints` keeps only `BOUND_PADDING_SS` and the
direction it is applied in.

Ruled out — leave them in `HairpinEndpoints`: `DynamicGeometry`'s Javadoc (`:29-30`) already names
itself the place where the dynamic's glyph sits on its note, and a second reader of the advance box
would have to call into the hairpin's class for a fact about a dynamic.

### C5. `DynamicGeometry` owns "this dynamic is the one on this element"

*An invariant no type carries; owner named, form left to step 3.* `inkLeftOffsetSs(StaffElement,
DynamicAttachment)` (`layout/DynamicGeometry.java:49`), `footprint(ElementColumn, DynamicAttachment)`
(`:53`) and the three private and package-private methods of `HairpinEndpoints` that take the same
pair (`:206,214,220`) accept a dynamic that is attached to another element. A `DynamicAttachment`
holds no owner (`jet_brains_get_symbols_overview` on `dom/DynamicAttachment.java`: one field, `type`),
so the pair is the only link. Every caller found the dynamic on that element one line earlier
(`HairpinEndpoints.java:125-126`; `stacking/StructuralStacker.java` `dynamicColumn`, from
`DynamicGrouper.Member.OfDynamic(dynamic, elementIndex)`, `stacking/DynamicGrouper.java:84`).
`DynamicGeometry` is the type every such pair enters, so it owns the pairing.

### C6. `SpanEnd` stays one type in `layout`, and `HairpinShape.Tip` stays apart from it

*Confirmation of the claimed finding (record, "Findings claimed", third entry), and what stays.*
`SpanEnd` (`layout/SpanEnd.java:26-30`) is read by `HairpinEndpoints`, `TieLayout.attachedXSs`
(`layout/TieLayout.java:221`) and `StructuralStacker.boundEdgeXSs` (`stacking/StructuralStacker.java:357`)
(`ide_find_references` on `songscribe.layout.SpanEnd`: 16 uses in those three files, none elsewhere in
`src/`).

`HairpinShape.Tip { LEFT, RIGHT }` (`shape/HairpinShape.java:33-39`) has the same two values and says
which end of the wedge is closed. It is not dissolved into `SpanEnd`: `songscribe.shape` imports no
project package (`ide_search_text` `import songscribe.` in `shape/**`: 0 matches), and taking `SpanEnd`
would make `shape` depend on `layout`. No site holds both values: `Tip` has three uses, its parameter
at `HairpinShape.java:42` and `ui/renderer/HairpinRenderer.java:71-72` (`ide_find_references` on
`songscribe.shape.HairpinShape.Tip`, `src/**`).

The other two enums with `LEFT` and `RIGHT` constants, in `dom/Annotation.java:44-46` and
`ui/dialog/BaseDialog.java:107`, are an alignment and a dialog placement (`ide_search_text`, regex
`^\s*(LEFT|RIGHT)\b`, code, `src/main/java/**`).

### C7. What is deliberately not abstracted

*What stays.*

- **No type for a hairpin's layout.** `compute` returns a `Footprint`
  (`layout/HairpinEndpoints.java:81,106`), the stacker places it as an `OffsetMark`
  (`stacking/StructuralStacker.java:443-450,488-490`), and the renderer reads the generic
  `LayoutResult.DecorationLayout` (`ui/renderer/HairpinRenderer.java:57-66`). `LayoutResult.java` and
  `LayoutEngine.java` hold no hairpin entry (`ide_search_text` `airpin` over both: 0 matches). The
  footprint and the mark's height are all a hairpin's layout holds, so a record would add no field.
- **No instance of `HairpinEndpoints` or `DynamicGeometry`.** Neither holds state between calls: each
  result is a function of its arguments (`HairpinEndpoints.java:81-107`, `DynamicGeometry.java:40-57`).
- **`Hairpin.Kind` does not vary the geometry.** `HairpinEndpoints` never reads it (no `getKind` in
  `layout/HairpinEndpoints.java`); a crescendo and a diminuendo over the same notes have the same tips.
  The kind enters only at `ui/renderer/HairpinRenderer.java:70-73`.
- **No interface over the span geometries.** Both callers of `compute` are hairpin-specific methods
  (`StructuralStacker.resolveHairpinPlacement` `:443`, `stackHairpin` `:488`), so nothing would call
  through one. That each returns a `Footprint` is settled at the map of row 18i
  (`plans/design-pass-register.md:865-869`).
- **`compute(hairpin, lineColumns)` keeps the precondition that the hairpin is a span of that line.**
  `LineColumns.spanColumns` states it (`layout/LineColumns.java`, `@param span`), and `LineColumns`
  owns it; `HairpinEndpoints` adds no check.
- **`Footprint` components stay bare `double`s** (record, "Findings claimed", first and second
  entries): `compute` builds its result with `Footprint.spanning` (`:106`) and
  `DynamicGeometry.footprint` from named values (`DynamicGeometry.java:54-56`).

### C8. No dead member

*Dead members: none.*

- `HairpinEndpoints` — `ide_find_references` on `songscribe.layout.HairpinEndpoints`: `compute` at
  `stacking/StructuralStacker.java:443,488`; `dynamicLeftTipOffsetSs` and `dynamicRightTipOffsetSs` at
  `layout/HorizontalSpacingCalculator.java:668,680`. Every private member is called inside the class
  (`:87,88,148,154,159,170,176,181,210,215,221`).
- `DynamicGeometry` — `ide_find_references` on `songscribe.layout.DynamicGeometry`: `inkSs` at
  `HairpinEndpoints.java:211` and `StructuralStacker.java:466`; `inkLeftOffsetSs` at
  `HairpinEndpoints.java:210`; `footprint` at `StructuralStacker.java:461,495`. `widthSs` —
  `ide_find_references` on the method: `DynamicGeometry.java:50,56` only, both inside the class; it is
  live, and its visibility is already in the record for step 3.
- `SpanEnd` — both constants are read (`HairpinEndpoints.java:148,170`, `TieLayout.java:129,132`).
