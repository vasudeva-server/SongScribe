# Design pass 18m, step 2 — findings

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `plans/` or `guides/`.
Every reference query is `ide_find_references` over `src/**`, unless the item says otherwise.

## Class design

### Decisions

#### D1. Where the hit registry of a line lives

**Decision:** B, with one field in place of the pair. `LayoutResult` loses the field `hitRegistry`, `getHitRegistry()`, `withHitRegistry` and the copying constructor (`layout/LayoutResult.java:104-120`), and `HitRegistry.EMPTY` is deleted. `LayoutEngine.buildLayoutResult` is `builder.build(…)` alone. `LineComponent` gets a private record `CommittedLayout(LayoutResult result, HitRegistry hitRegistry)` with a factory `of(Line line, LayoutResult result)` that calls `HitRegionBuilder.build(line, result)`; nothing else uses its canonical constructor. The field `@Nullable LayoutResult layoutResult` becomes one field `@Nullable CommittedLayout committedLayout`, assigned in `performLayout` and set to `null` in `invalidateLayout`. `getLayoutResult()` answers `committedLayout == null ? null : committedLayout.result()`. `LineComponent` gets `HitRegistry requireHitRegistry()`, which calls `ensureLayout()` as `requireLayoutResult()` does; `LineSelectionHandler.java:123` and `src/test/java/songscribe/e2e/HitRegionDriver.java:193` call it. `src/test/java/songscribe/layout/LayoutHitTesterTest.java:430` calls `HitRegionBuilder.build`. A displaced result has no registry. The record `DisplacedLayout` of `LineComponent` is the precedent for a record held in one field.

`LayoutResult` is built twice for every layout. `LayoutResult.Builder.build` makes one that holds
`HitRegistry.EMPTY` (`layout/LayoutResult.java:100`), `HitRegionBuilder.build` reads that one, and
`withHitRegistry` (`:122`) copies the twelve other fields into a second one through the constructor at `:104`
(`layout/LayoutEngine.java:223-226`). The registry is a function of the line and the finished result and of
nothing else (`layout/HitRegionBuilder.java:66`). Its readers are `LineSelectionHandler.java:123` in
production, and `LayoutHitTesterTest.java:430` and `e2e/HitRegionDriver.java:193` in the tests (query on
`LayoutResult#getHitRegistry`: three usages). `HitRegistry.EMPTY` has one reader, `LayoutResult.java:100`
(query on `HitRegistry#EMPTY`: one usage in `src`). `LayoutEngine.displaced` builds a registry too, through
the same `buildLayoutResult`, and its one production caller only draws the result
(`ui/component/score/LineComponent.java:889`).

Both structures delete `withHitRegistry`, the copying constructor and `HitRegistry.EMPTY`.

- **A. The result builds its own registry.** The one constructor of `LayoutResult` ends with
  `hitRegistry = HitRegionBuilder.build(placement.lineColumns().line(), this)`. `getHitRegistry()` stays, and
  no reader changes.
  - Pro: one construction, and a result can never be seen without its registry.
  - Con: `HitRegionBuilder.build` receives a `LayoutResult` whose constructor has not returned. It reads
    the result through fourteen `add…` methods (`HitRegionBuilder.java:69-82`), so a field that is assigned
    after that statement is read as `null` with no compile error.
  - Con: `LayoutResult` then calls `HitRegionBuilder`, a type of Hit resolution (18p), which itself reads
    `LayoutResult`: the two types depend on each other.
  - Con: every preview result of `LayoutEngine.displaced` goes on building a registry that nothing reads
    (`LineComponent.java:889`).
- **B. The result holds no registry.** `LayoutResult` loses the field `hitRegistry` and `getHitRegistry()`,
  and `LayoutEngine.buildLayoutResult` becomes `builder.build(…)`. `LineComponent` builds the registry where
  it takes a committed result (`LineComponent.java:255`), with `HitRegionBuilder.build(line, result)`, and
  holds it beside `layoutResult`. `LineSelectionHandler.java:123` and `e2e/HitRegionDriver.java:193` ask the
  line component, and `LayoutHitTesterTest.java:430` calls `HitRegionBuilder.build`.
  - Pro: `LayoutResult` depends on nothing of Hit resolution, and a preview result builds no registry.
  - Con: `LineComponent` holds two fields that must be assigned together at `:255` and cleared together at
    `:204`. A change that sets one and not the other leaves clicks resolved against the regions of an older
    layout.

I lean to B, because the registry is derived data that only a committed layout on screen needs, and A keeps
the dependency of the result on a type that reads it. I am not certain that the pair of fields in
`LineComponent` is the right holder: a record of the two, held in one field, would retire the con of B, and
the advisor can state it.

#### D2. The type of a tuplet's layout entry

**Decision:** C, with the parts common to every structure and these points:

- `TupletGeometry.BracketFrame implements DecorationLayout`, a class with a private constructor, holds `BracketExtent extent`, `Style style`, the top Y at the left end of the run, and the rise. `xSs()` and `widthSs()` answer the run, `heightSs()` answers `style.heightSs()`, and it stores no margin. `Sloped` is deleted.
- The entry holds the style, so no reader derives it again: `numberCenterXSs()` takes no parameter, the entry has an accessor for the style, and `HitRegionBuilder.java:275` and `TupletRenderer.java:72` read the style from the entry, not from `Style.from(tuplet)`.
- The entry answers the footprint that the stacker reserves (`extent.inkFootprint()` for `BRACKETED`, `extent.run()` for `NUMBER_ONLY`), `StructuralStacker.java:124-127` reads it from the entry, and `highestYSs()`/`lowestYSs()` take the extremes of the slope over that footprint. The run is right for `NUMBER_ONLY`: a number-only tuplet does not change, and the height of the line covers exactly what the stacker reserves.
- `BracketExtent.shiftedBy(double dxSs)` moves the run and the arms together.
- With `BracketFrame.from` deleted, the two factories of `BracketExtent` become one public `of(SpanColumns)`. The two-argument `of(Footprint, SpanColumns)` is not kept public for the tests (`src/test/java/songscribe/layout/TupletGeometryTest.java:169,210`), which build their extent through `of(SpanColumns)`, with `shiftedBy` where they need an offset.

Claimed finding 7 of the record settles that the entry stores a `TupletGeometry.BracketExtent`. Today the
entry is `DecorationLayout.Sloped(xSs, ySs, dySs, widthSs, heightSs, marginSs)` (`LayoutResult.java:588`),
which holds only the run. `TupletGeometry.BracketFrame.from(Tuplet, Sloped, LayoutResult)`
(`layout/TupletGeometry.java:299-307`) derives the extent a second time from the columns, for its two
callers, `ui/renderer/TupletRenderer.java:53` and `HitRegionBuilder.java:272`.

These parts are the same in every structure below:

- The entry holds `BracketExtent extent`, `TupletGeometry.Style style`, the top Y at the left end of the run,
  and the rise over the run. `StructuralStacker.stackTuplets` passes the `extent` and the `style` that it
  already has (`layout/stacking/StructuralStacker.java:105,108`).
- The entry stores no height and no margin. Its height is `style.heightSs()` (`StructuralStacker.java:106`).
  Nothing reads the margin of a `Sloped`: the query on `Sloped#marginSs` gives only the two copies inside
  `Sloped` (`LayoutResult.java:614,623`).
- `BracketFrame.from` is deleted. `BracketExtent` gets `shiftedBy(double dxSs)`, which moves the run and the
  arms together, for the user offset (`DecorationLayouts.java:233`) and for
  `DisplacedDecorations.placeTuplet` (`layout/stacking/DisplacedDecorations.java:105-108`), which gives the
  entry the extent of the displaced columns.
- **A defect, with its fix.** `Sloped.highestYSs` and `lowestYSs` (`LayoutResult.java:602-609`) read the
  slope only at the two ends of the run, and the arms of a bracket stand outside the run
  (`TupletGeometry.BracketExtent.of`). For a steep rising bracket the height of the line misses the top of
  the right arm by about 0.25 staff spaces. The entry takes both extremes over the footprint that the
  stacker reserves for the style: `extent.inkFootprint()` for `BRACKETED` and `extent.run()` for
  `NUMBER_ONLY` (`StructuralStacker.java:124-127`). The stacker reads that footprint from the entry and no
  longer chooses it itself. I am not certain that the run is right for `NUMBER_ONLY`: it is what the
  reservation uses today, and the number is drawn inside it.

The fork is which type the entry is. Every method of `BracketFrame` (`TupletGeometry.java:310-343`) is then
a function of the entry alone.

- **A. Two types.** `Sloped(BracketExtent extent, Style style, double ySs, double dySs)` stays in
  `DecorationLayout`. `BracketFrame` stays in `TupletGeometry`, holds only the `Sloped`, and has a public
  factory that takes one.
  - Pro: `DecorationLayout` and `DecorationLayouts` keep every permitted type in one file.
  - Con: two types state one concept. `TupletRenderer.java:53` and `HitRegionBuilder.java:272` must each
    wrap the entry before they can ask it where an arm is.
- **B. One type, in `DecorationLayout`.** `Sloped` takes the methods of `BracketFrame`, and `BracketFrame`
  is deleted.
  - Pro: one type.
  - Con: the arithmetic of a tuplet's bracket is then in two files. `Sloped` needs
    `TupletGeometry.TUPLET_GAP_ITALIC_CORRECTION_SS`, which is private to `TupletGeometry`, and
    `TupletGeometry.bracketLineOffsetSs`.
- **C. One type, in `TupletGeometry`.** `TupletGeometry.BracketFrame implements DecorationLayout` is the
  entry. Its constructor stays private, and a factory takes the extent, the style, the top Y and the rise.
  It gets `shiftedBy(UserOffset)` and `movedTo(BracketExtent)`. `Sloped` is deleted, `DecorationLayout`
  permits `TupletGeometry.BracketFrame`, and `DecorationLayouts.tuplets()` is a `Map<Tuplet, BracketFrame>`.
  - Pro: one type, with the arithmetic where `BracketExtent` is. `TieLayout` and `SlideLayout` have this
    form already: each is the computed geometry of its mark and the entry that the result stores (claimed
    finding 3 of the record).
  - Con: none that I can name. `TupletGeometry` is a reviewed system
    (`plans/design-pass-register/reviewed.md`), and this gives one of its types a second role.

I lean to C, for the precedent of `TieLayout` and `SlideLayout`.

#### D3. How `DecorationLayouts` keeps the marks that are laid out as a `Plain`

**Decision:** A. `putPlain`, `getPlain` and `requirePlain` take `<E extends OffsetMark & IntrinsicHeight>`; `StackingLayer.reserveAndRecord` and `DisplacedDecorations.placePlain` become generic with the same bound; `<E extends OffsetMark & IntrinsicHeight> List<Map.Entry<E, Plain>> plainsOf(Class<E> kind)` answers the hairpins and the trills. `getDecorationLayoutsByType` and `layoutsByExactType` are deleted. `LayoutResult.java:88` reads the annotations from their typed table. `DecorationLayouts` gets no accessor of all its layouts, which would exist only for a test: `decorationsIn` of `src/test/java/songscribe/layout/DisplacedLayoutTest.java:277-280` takes its marks from the line (the articulations and attachments of each element, and the spans of the line) and asks `getDecorationLayout(mark)` for each. This replaces the statement below that the test reads the keys of all layouts.

Five kinds of mark get a `Plain`: `Articulation`, `FermataAttachment`, `DynamicAttachment`, `Hairpin` and
`Trill`. They are exactly the implementers of `dom/IntrinsicHeight` (`jet_brains_find_implementations`: those
five), and every stacking call that records a `Plain` is bounded by `<E extends OffsetMark & IntrinsicHeight>`
(`layout/stacking/StackingLayer.java:120,138,158,174`). `DecorationLayouts.Builder.putPlain(OffsetMark, Plain)`
(`layout/DecorationLayouts.java:178`) accepts any mark, a `Tuplet` or an `Ending` included, so the rule of the
builder, that an element is recorded through one kind of entry only (`:164`), is a convention:
`allLayouts()` (`:267-275`) then keeps whichever `putAll` comes last.

The read side loses the type. `getDecorationLayoutsByType(Class)` (`:125`) answers `DecorationLayout` for a
`Hairpin` and a `Trill`, whose layout is always a `Plain`, from an index of every layout by its exact class
(`layoutsByExactType`, `:61,75-83`). `DisplacedDecorations.placeSpans` therefore takes only the key from it
and asks again with `requirePlain` (`DisplacedDecorations.java:82-90,102`). Its callers are
`LayoutResult.java:88` (annotations, which have a typed table at `DecorationLayouts.java:59`),
`HitRegionBuilder.java:116,191`, `DisplacedDecorations.java:82,87`, `ui/renderer/TrillRenderer.java:50`,
`ui/renderer/HairpinRenderer.java:92`, and `src/test/java/songscribe/layout/DisplacedLayoutTest.java:278`
with `OffsetMark.class`.

Both structures delete `getDecorationLayoutsByType` and `layoutsByExactType`. `LayoutResult.java:88` reads
the annotations from their typed table, and `DisplacedLayoutTest.java:278` reads the keys of all layouts.

- **A. One table, bounded by `IntrinsicHeight`.** `putPlain`, `getPlain` and `requirePlain` take
  `<E extends OffsetMark & IntrinsicHeight>`, and `<E extends OffsetMark & IntrinsicHeight>
  List<Map.Entry<E, Plain>> plainsOf(Class<E> kind)` answers the hairpins and the trills.
  - Pro: `putPlain(tuplet, …)` does not compile, and `StackingLayer.reserveAndRecord`
    (`StackingLayer.java:209-218`) goes on recording through one call.
  - Con: the bound names another property than the one it guards. A mark that gets an intrinsic height and
    another kind of layout would pass `putPlain`.
  - Con: a class token stays in the read of hairpins and trills.
- **B. One table for each kind.** `hairpins()` and `trills()` are typed maps beside `tuplets()` and
  `endings()`, with `putHairpin`, `putTrill`, `putArticulation`, `putFermata` and `putDynamic`.
  - Pro: no class token, and each kind is named in the type.
  - Con: `StackingLayer.reserveAndRecord` records whatever `E` it is given, and
    `StructuralStacker.DynamicPlacement<E>` (`StructuralStacker.java:265`) holds a hairpin or a dynamic in
    one loop (`:214`). Each stacking call must then be given the table to write, or the layer must branch on
    the runtime type of the mark.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

#### C1. `LayoutResult` stops delegating to `LayoutHitTester`

**Decision:** confirmed, with the con against a tester held by `LineComponent` as stated below.

Claimed finding 6. The field `hitTester` (`LayoutResult.java:73`), its two constructions (`:101,119`) and
the seven delegates (`:329-341,381-398`) are deleted. The constructor of `LayoutHitTester`
(`layout/LayoutHitTester.java:56`) becomes public, and each caller builds a tester from the result that it
holds: `LineComponent.java:616,623,630` (one tester for the three calls), `PreviewElementManager.java:455,456`
(one tester), `PreviewElementOverlay.java:82`, `InsertionMarkerOverlay.java:82`,
`ui/edit/InsertionPointMode.java:338`, and `LayoutHitTesterTest.java:312,358,378,447,451`. The queries on the
seven delegates give these usages and no other.

Ruled out: an accessor `LayoutResult.hitTester()`. The result would still build a tester of itself inside
its constructor, and still depend on a type of Hit resolution that reads it. Ruled out: a tester held by
`LineComponent`. `ui/component/score/PreviewElementOverlay.java:82` tests against `preview.layoutResult()`,
the result that the shown preview captured, and not against the current layout of the line component, so a
tester that the line component hands out can be of another layout than the one the caller holds.

#### C2. `LayoutResult.elementHitRectSs` is deleted

Claimed finding 6. `ElementHitGeometry.elementHitRectSs` becomes public and takes
`(LayoutResult layoutResult, StaffElement element)`, so that no caller repeats
`layoutResult.getElementXSs(element)`. Its callers are those of the delegate: `HitRegionBuilder.java:94`,
`LineSelectionHandler.java:175`, `e2e/ScoreDriver.java:658` (and the `@link` at `:449`),
`e2e/MessagesPanelTest.java:523` and `e2e/MessagesPanelDriver.java:309` (query on
`LayoutResult#elementHitRectSs`: these six usages). The finding of the carry-forward file that is tagged 18p
decides later whether `ElementHitGeometry` is the home of the rectangle.

#### C3. `DecorationLayout` becomes a top-level type

`DecorationLayout`, with the records it permits, moves from `LayoutResult` to
`layout/DecorationLayout.java`. Today `DecorationLayouts` imports five types of `LayoutResult`
(`DecorationLayouts.java:39-43`) and `LayoutResult` holds a `DecorationLayouts` (`LayoutResult.java:61`), so
the two files depend on each other, and every stacker and renderer names `LayoutResult` to reach a record
that reads nothing of it. Claimed finding 3 refused to nest `TieLayout` and `SlideLayout` for the same
dependency.

Ruled out: leaving it nested. The mutual dependency stays.

#### C4. `Plain` holds a `Footprint` and a `VerticalBand`

Claimed finding 9. `Plain(Footprint footprint, VerticalBand band, double marginSs)` replaces the five
adjacent `double`s of `LayoutResult.java:529-534`, which a call can transpose
(`StackingLayer.java:165,203`). `xSs()`, `ySs()`, `widthSs()` and `heightSs()` answer from the two
components. `shiftedBy(UserOffset)` shifts both, with a new `Footprint.shiftedBy(double)` beside
`VerticalBand.shiftedBy` (`layout/VerticalBand.java`), and `movedTo(Footprint)` replaces the footprint and
keeps the band. `Typeset` keeps no stored width or height.

Ruled out: a new record for the box of a mark, which holds the footprint and the band. After D2 and C6
`Plain` is its only holder, and it carries no invariant that its two components do not carry.

#### C5. `Typeset` stores no margin, and `marginSs()` leaves `DecorationLayout`

Dead state. Nothing reads the margin of a `Typeset`: the query on `Typeset#marginSs` gives only the two
copies inside `Typeset` (`LayoutResult.java:575,580`). The one reader of `DecorationLayout#marginSs` is
`HitRegionBuilder.decorationHitRectSs` (`HitRegionBuilder.java:261`), and its four callers pass the layout of
a hairpin, an ending, an articulation or a trill (`:117,123,169,192`), a `Plain` or a `Volta`. `Typeset` is
`(double xSs, double ySs, C content)`. `marginSs()` is a component of `Plain` and of `Volta` only, and
`decorationHitRectSs` takes the ink rectangle and the margin.

#### C6. `StackingLayer.reserve` answers the top Y, and `Volta` stores no height

`StackingLayer.reserve` returns a `Plain` (`StackingLayer.java:76-93`) that no caller records. All five
callers hand it to `Typeset.of` or `Volta.of` (`layout/stacking/SystemStacker.java:110-114,125-131,183-187,
209-213`, `StructuralStacker.java:294-298`), and each of those drops a part of it: `Typeset.of` the width and
the height (`LayoutResult.java:559`), `Volta.of` the X and the width (`:638-640`). `Plain` is therefore two
concepts, the entry of a plain mark and the result of a reservation.

`reserve` returns the top Y of the mark as a `double`. `Typeset.of` and `Volta.of` are deleted, and the
callers use the constructors. `Volta` is `(double ySs, double marginSs, BracketRange.Pair brackets)`: the
height that it stores today is `regions.heightSs()` of `brackets.collisionRegions()`
(`StructuralStacker.java:290`, `StackingLayer.java:92`), so `heightSs()` answers it from the brackets, as
`xSs()` and `widthSs()` do (`LayoutResult.java:644-651`).

Ruled out: a record for the result of a reservation, with the top Y and the margin. The margin is the
`anchor.marginSs()` that the caller passed in (`StackingLayer.java:92`).

#### C7. The heights of a line are one value, and `build` takes it

A concept with no type. `contentAboveStaffSs`, `contentBelowStaffSs` and `markDepthBelowLyricsSs` are three
fields of the builder that default to 0 (`LayoutResult.java:678-680`) and three setters (`:724-740`). Each
setter has one caller, `layout/stacking/VerticalStackingCalculator.java:133-135`, and `copyHeightsFrom`
(`LayoutResult.java:714`) has one, `LayoutEngine.java:132`. A producer that leaves one out compiles, and the
line is then drawn with no room above its staff.

A record `LayoutResult.LineHeights(double contentAboveStaffSs, double contentBelowStaffSs, double
markDepthBelowLyricsSs)` holds the three. `VerticalStackingCalculator.calculate` returns it,
`LayoutResult.Builder.build(LyricLayoutBuilder.Result, LineHeights)` takes it, and `LayoutEngine.displaced`
passes the heights of the committed result. The three fields, the three setters and `copyHeightsFrom` are
deleted, and `placeDecorations` of `LayoutEngine.layOutMarks` (`LayoutEngine.java:187-201`) supplies the
heights.

Ruled out: the setters. This is the reason for which claimed finding 10 refuses a lyric setter on the
builder.

#### C8. `staffBottomYSsInLine` is private

`LayoutResult.staffBottomYSsInLine` (`LayoutResult.java:277`) is public, and its two usages are inside
`LayoutResult` (`:283,347`; query on the method, production scope: those two).

#### C9. What stays

- `StemLayout`, `BeamLayout`, `BeamLine` and `LyricAnchor` stay nested in `LayoutResult`. None of them reads
  `LayoutResult`, so no file depends on another in both directions.
- `LayoutResult.Builder` stays the one object that the passes of a layout write, and that later passes read:
  `getStemLayout` (`layout/stacking/NoteAttachedStacker.java:284`), `requireStemLayout`
  (`StructuralStacker.java:148`), `tieLayouts()` (`NoteAttachedStacker.java:298`), `staffHeader()`
  (`SystemStacker.java:107`), `cautionaryPlacement()` (`VerticalStackingCalculator.java:147`) and
  `lyricRowGeometry()` (`:110`). A type for the result of each pass is not introduced: the order of the
  passes belongs to `LayoutEngine` (18q), which reads the tree that this pass leaves.
- `LayoutResult` goes on answering `staffHeader()`, `cautionaryPlacement()`, `isPinnedAtStaffEnd` and
  `overflowsStaffWidth()` from its `HorizontalPlacement`, by claimed finding 5, and `getElementColumn`,
  `requireElementColumn` and `getElementXSs` from its columns, whose accessor `lineColumns()` is
  package-private (`LayoutResult.java:140`).
- The lyric layout stays one `LyricLayoutBuilder.Result` that `build` takes (claimed finding 10).
- `MIN_ABOVE_MIDLINE_SS` and `MIN_BELOW_MIDLINE_SS` stay private to `LayoutResult` (claimed finding 4), and
  the reservation of `AnnotationSquiggle.depthBelowBaselineSs()` at `LayoutResult.java:89` is not tightened
  (claimed finding 11).
- `BeamLayout.stemInsetSs` stays on `BeamLayout` (claimed finding 12).
- `DecorationLayouts.requireDecorationLayout(OffsetMark)` and `getDecorationLayout(OffsetMark)` stay, with
  the merged table `layouts`: `ui/renderer/AttachmentRenderer.java:64,71`, `HitRegionBuilder.java:184` and
  `LineSelectionHandler.java:181` ask for the layout of a mark whose kind of layout they do not name.
- `DecorationLayouts.size()` stays for `LayoutResult.toString` (`LayoutResult.java:409`).
