# Design Pass 18 — Step 1 map

## Decisions

### D1. Where the lyric types cut against the spacing types

**Decision:** Structure A. `Widths` and `PLACEHOLDER_TEXT` move to Lyric measurement (row 18e). Row 18e
also decides whether `opensExtender` and `MIN_MELISMA_LENGTH_SS` are measurement or spacing; each
goes to the earlier row that owns it, never to Lyric placement. A's con names no case that breaks.

Lyrics and horizontal spacing depend on each other in four places, so no order puts every lyric type on one side:

- `ElementColumnBuilder` takes a `LyricMeasurement` (`ElementColumnBuilder.java:62`) and builds `ElementColumn.MeasuredLyric` from it (`:119-124`).
- `LyricRenderMetrics` holds `LyricLayoutBuilder.Widths` and builds it with `LyricLayoutBuilder.PLACEHOLDER_TEXT` (`LyricRenderMetrics.java:48,58-59`; declared `LyricLayoutBuilder.java:97,126`).
- `HorizontalSpacingCalculator` reads `LyricLayoutBuilder.opensExtender` and `MIN_MELISMA_LENGTH_SS` (`HorizontalSpacingCalculator.java:388,584`; declared `LyricLayoutBuilder.java:472,87`) and calls `LyricLift.applyLyricLift` (`:446`).
- `LyricLayoutBuilder` reads three grace-lyric rules that live in `HorizontalSpacingCalculator` (`LyricLayoutBuilder.java:298,426,456`; declared `HorizontalSpacingCalculator.java:570,750`, and `graceSyllableSpansUnion`/`idealGraceHostUnionWidthSs`); `LyricLift` reads `restFactorFor` and `lyricGapRequirementSs` from it (`LyricLift.java:91,105`; declared `:652,685`).

**Structure A — three homes.**
- *Lyric measurement* (before columns): `LyricMeasurement`, `LyricRenderMetrics`, `LyricRowGeometry`, `InsetsSs`.
- *Horizontal spacing* holds `LyricLift` beside `OpticalSpacing` and the grace-lyric rules.
- *Lyric placement* (after the solve): `LyricLayoutBuilder`, `LyricBoxLayout`, `LyricConnectorLayout`.
- The four members that run backward (`Widths`, `PLACEHOLDER_TEXT`, `opensExtender`, `MIN_MELISMA_LENGTH_SS`) belong to measurement, and the later pass moves them there.
- Pros: every dependency then points from a later system to an earlier one. `LyricLift` has the same shape as `OpticalSpacing`: a pass over `Spring` lists that widens rest gaps.
- Con: the lyric concept (`guides/subsystems/lyrics.md`) spans three systems of this row, so a change to how a syllable is measured reaches the measurement pass, the spacing pass and the placement pass.

**Structure B — one lyric system after the solve.** Every lyric type of the target (the seven above plus `LyricLift`) is one system, ordered after Horizontal spacing.
- Pro: one pass holds the whole lyric concept.
- Con: `ElementColumnBuilder` (`:62`) and `HorizontalSpacingCalculator` (`:388,446,584`) then take types from a later system. The spacing pass is reviewed against lyric types that the lyric pass still moves, and `LyricLayoutBuilder`↔`HorizontalSpacingCalculator` stays a cycle across the two systems (`LyricLayoutBuilder.java:298,426,456` against `HorizontalSpacingCalculator.java:388,584`).

### D2. Who owns the staff header's X positions

**Decision:** Structure A, acted on by Staff ends (row 18h). A's con is the normal order of a consumer
after its supplier. `LayoutEngine.lineExitLimitXSs`, the right-end counterpart, has no owner either;
step 2 of row 18h places it.

The header geometry has three holders and no owner:
- `StaffHeader(clefXSs, keySignatureXSs, key)` (`StaffHeader.java:36`) is built by `LayoutEngine.createStaffHeader` (`LayoutEngine.java:964`) from `LayoutEngine.CLEF_X_POSITION_SS` (`:59`) and `HorizontalSpacingCalculator.calculateKeySignatureXSs` (`:104`).
- `HorizontalSpacingCalculator.calculateFirstInkXSs`, `calculateHeaderRightEdgeSs` and `isWithinHeaderXSs` (`:84-128`) compute the right edge from `LayoutEngine.CLEF_X_POSITION_SS` (`:95,105,118`) — a type cycle `HorizontalSpacingCalculator`↔`LayoutEngine`.
- Four more systems read the right edge through the spacing calculator: `HitRegionBuilder.java:262`, `SweepRange.java:97`, `SystemStacker.java:104`, `LayoutHitTester.java:50`.

**Structure A — a system of its own, ahead of the solve.** The header rules (clef X, key signature X, first ink, right edge, within-header test) move out of the spacing calculator and the engine onto `StaffHeader`. The system is `StaffHeader`, `LineKeys` and `CautionaryKeySignature`: the three types that say what a staff line shows at its two ends (`CautionaryKeySignature` takes `LineKeys`; `HorizontalSpacingCalculator.java:407` reads it).
- Pros: the four readers above depend on the header, not on the solver; the cycle with `LayoutEngine` ends.
- Con: `LineKeys`, which `MeasuredLine` and `HorizontalSpacingCalculator.solveLine` (`:444`) also take, is then reviewed ahead of the solve it feeds, and `KeyEditFitCalculator` (an edit-fit type) reads the same types from a later system.

**Structure B — the header rules stay in Horizontal spacing; `StaffHeader` joins it.** `CLEF_X_POSITION_SS` moves to the spacing system and `LineKeys` and `CautionaryKeySignature` join it too.
- Pro: one system fewer; the spacing calculator keeps the right-edge rules it already computes.
- Con: `HitRegionBuilder`, `SweepRange`, `SystemStacker` and `LayoutHitTester` keep a dependency on the whole solver for a constant-width header query, and the spacing system grows by three types.

### D3. Who writes a column's X

**Decision:** Structure A, acted on by Horizontal spacing (row 18j), not by Layout engine. `solveLine` and
`place` are two operations, and nothing breaks at `MeasuredLine.java:65`,
`InsertionSpacingCalculator.java:67` or `LayoutHitTester.java:272`. A boundary that this map decides is
acted on by the row of the owner it names: a later row would move code out of a system whose pass is
closed. The claimed `setXSs` finding goes to row 18j.

`ElementColumn.setXSs` (`ElementColumn.java:372`, package-private) is written in three contiguous steps of `LayoutEngine.layoutHoldingBeamDirections`: `placeColumnsHorizontally` (`LayoutEngine.java:220`) writes the solved X, `positionTerminalFlushRight` (`:254,274`) moves the terminal on the last line, and `applyHorizontalNudges` (`:160,304`) adds the notator's offset. Nothing reads a column's X between the three (`:160-165` states it: nudges land "before anything below reads a column's X"). Four test fixtures write X as well.

**Structure A — one placing operation in Horizontal spacing.** `HorizontalSpacingCalculator` (or a type beside it) gains a `place` operation that runs the solve, the snap and the nudge, and the engine calls it. `solveLine` stays the read-only solve.
- Pro: one owner writes X, once per layout; the order of the three steps is the operation's body, not a contract between a spacing type and the engine.
- Con: `MeasuredLine.java:65`, `InsertionSpacingCalculator.java:67` and `LayoutHitTester.java:272` call the solve without a last-line flag or any nudge, so they must keep calling the read-only `solveLine`, and `place` is a second entry that the three solves of an edit-fit must not reach.

**Structure B — the engine keeps the writes.** `ElementColumn.getXSs` is documented as final only after `applyHorizontalNudges`, and `setXSs` stays package-private.
- Pro: no new entry point; edit-fit and hit testing keep the one solve.
- Con: X stays mutable across three steps in two types (`ElementColumn` holds it, `LayoutEngine` writes it), and the four fixtures (`EndingBracketGeometryTest`, `LyricLayoutBuilderTest`, `HairpinEndpointsTest`, `HorizontalSpacingCalculatorTest`) write it as a fourth and fifth writer.

The claimed finding belongs to the later system of the two (Layout engine), by *One system per pass*.

### D4. Whether the hit system is one system or two

**Decision:** Structure B. Hit vocabulary follows Element geometry, because `ElementHitGeometry.java:55`
uses `NoteGeometry` and `ElementSeat`. B's cons are a split test, a split guide and a changed call
form, and none of them is a con. The Layout result row (18m) removes the delegation
`LayoutResult`→`LayoutHitTester`. `HitTargetLivenessTest` imports no `layout` type, so it goes to Hit
vocabulary (row 18d).

`LayoutResult` holds the finished hit registry and a tester of itself: `hitRegistry` (`LayoutResult.java:73,215`), `withHitRegistry` (`:145`), `new LayoutHitTester(this)` (`:114,138`), six delegating methods (`:348-416`), and `ElementHitGeometry.elementHitRectSs` (`:175`). `HitRegionBuilder` and `LayoutHitTester` take a finished `LayoutResult`, so the two types are cyclic in any order. Callers of the six delegates: `LineComponent.java:682,689,696`, `PreviewElementOverlay.java:146`, `InsertionMarkerOverlay.java:95`, `PreviewElementManager.java:476,481`, `InsertionPointMode.java:339`. `hit/package-info.java` already makes the vocabulary a package that depends only on `dom`.

**Structure A — one Hit system after Layout result.** `hit/*`, `HitRegionBuilder`, `ElementHitGeometry`, `LayoutHitTester` and `SweepRange`. `LayoutResult`'s three references to it are backward edges.
- Pro: one system for what `guides/subsystems/selection.md` already lists as one membership.
- Con: the Layout result pass reads `HitRegistry` (field and getter), `ElementHitGeometry` and `LayoutHitTester` from a later system that still changes.

**Structure B — two systems.** *Hit vocabulary* (`HitPriority`, `HitRegion`, `HitRegistry`, `HitTarget`, `ElementHitGeometry`) before Layout result; *Hit resolution* (`HitRegionBuilder`, `LayoutHitTester`, `SweepRange`) after it. The one backward edge left is the delegation `LayoutResult`→`LayoutHitTester`, which the Layout result pass removes so that the nine callers above hold a tester.
- Pro: Layout result takes only earlier types; `hit/` is reviewed as the vocabulary its `package-info` says it is.
- Con: `HitTargetLivenessTest` and `selection.md`'s one membership split across two passes, and the nine callers change from `layoutResult.x(...)` to a tester call.

### D5. Who computes where a previewed or inserted element lands

**Decision:** Structure B, acted on by Edit fit and insertion placement (row 18o). B's stated con is false:
`InsertionSpacingCalculator.calculateInsertion` already takes a `LayoutResult`
(`InsertionSpacingCalculator.java:58,76`). `LayoutHitTester.firstElementXSs` (`:323-328`) restates
`InsertionSpacingCalculator.java:73-74`, and `LayoutHitTester.java:270-272` restates its rule at `:76-77`.
The behavior does not change. Edit fit therefore comes after Layout result and before Hit resolution.

Two types answer "where does an inserted element go" with the same spring engine:
- `InsertionSpacingCalculator.calculateInsertion` places an inserted element on a `MeasuredLine` as the edit will leave it (`InsertionSpacingCalculator.java:67,74`: `buildSprings`, `LyricLift.applyLyricLift`, `calculateAnchorXSs`).
- `LayoutHitTester.calculateInsertionXSs` (`LayoutHitTester.java:196`) places the preview on a committed `LayoutResult`, with `ElementColumnBuilder.buildLightweightColumn` (`:265`), `HorizontalSpacingCalculator.buildSpring` (`:272`) and `calculateAnchorXSs` (`:328`), and its own `PREVIEW_BEFORE_FIRST_OFFSET_SS`. `LayoutHitTester` otherwise only answers "what is under the mouse" (`:49-131`).

**Structure A — stay.** The preview placement stays in `LayoutHitTester` (Hit resolution / Hit); `InsertionSpacingCalculator` stays in Edit fit.
- Pro: each reads its own input (a committed result against a measured line); no move.
- Con: the spring-and-anchor placement rule has two implementations, and a change to how a gap is built (a grace host, a line rest) is made in `buildSpring` callers at `LayoutHitTester.java:272` and `InsertionSpacingCalculator.java:67` separately.

**Structure B — one placement type.** The marker/preview X moves to the edit-placement type (Edit fit), taking a `LayoutResult`-free input (the columns and line); `LayoutHitTester` keeps only hit tests and `findInsertionIndex`.
- Pro: one statement of the placement rule; `LayoutHitTester` has one purpose.
- Con: `LayoutResult.calculateInsertionXSs` (`LayoutResult.java:416`) has two callers (`PreviewElementOverlay.java:146`, `InsertionMarkerOverlay.java:95`) that then call a type of Edit fit, which takes its types from Horizontal spacing and not from Layout result.

### D6. Where a tuplet's bracket frame stands against the layout result

**Decision:** Neither. The column-based statics of `TupletGeometry` stay in Span geometry, before Layout
result. The tuplet's layout entry stores its arm edges, as `DecorationLayout.Volta` holds
`BracketRange.Pair` (`LayoutResult.java:643-660`), and `BracketFrame.from(…, LayoutResult)` goes. The
renderer and the hit region read the stored edges. Under A, "holds the four numbers" restates the slope
evaluation that `BracketFrame.boxTopYAtSs` delegates to `Sloped.topYAtSs`. The Layout result row (18m)
acts on it, and the Stacking row (18n) writes the edges.

`TupletGeometry.BracketFrame` holds a `LayoutResult.DecorationLayout.Sloped` and is built from a `LayoutResult` (`TupletGeometry.java:125-128`). `LayoutResult.DecorationLayout.Volta` holds `BracketRange.Pair` and reads `EndingBracketGeometry.HALF_STROKE_SS` (`LayoutResult.java:643-660`). So the span-geometry types are both taken by Layout result (ending) and take from it (tuplet).

**Structure A — all span geometry before Layout result.** `TupletGeometry` sits with the ending, hairpin, trill and dynamic geometry; `BracketFrame.from` stops taking a `LayoutResult` (it takes the two columns) and stops holding the `Sloped` record (it holds the four numbers). Readers: `StructuralStacker`, `HitRegionBuilder`, `TupletRenderer`.
- Pro: one order; `TupletGeometry` takes only columns.
- Con: `BracketFrame`'s three readers pass columns and numbers instead of the layout entry.

**Structure B — tuplet geometry after Layout result.** `TupletGeometry` is a system of its own (155 lines), taken between Layout result and the stackers.
- Pro: `BracketFrame` keeps `Sloped`.
- Con: `TupletGeometry` is a system of one type whose arm formulas (`bracketLeftEdgeXSs`, `bracketRightEdgeXSs`, `:109-120`) are shared with the stacker, the renderer and the hit region, and it does not share a reason to change with any other type of its pass.

### D7. Who owns the tie curve

**Decision:** Structure A, acted on by Span geometry (row 18i). A's con is the normal direction, Layout
result after Span geometry. `calculateTies` (`LayoutEngine.java:530-548`) needs the header's right edge,
so Span geometry follows Staff ends. `shape/BezierBow.java` exists; step 2 of row 18i decides whether
the Bezier evaluation of `NoteAttachedStacker.java:340-372` lands on it.

The tie curve is split across three systems. `LayoutEngine` computes it (`calculateTies` `:530`, `tieLayout` `:599`, 21 `TIE_*` constants from `:78`). `LayoutResult.TieLayout` stores it. `NoteAttachedStacker` evaluates its Bezier (`NoteAttachedStacker.java:340-372`). `TieRenderer` reads `LayoutEngine.TIE_OUTLINE_THICKNESS_SS` (`TieRenderer.java:51`). Slides (`SlideGeometry`) and trills (`TrillGeometry`) each have a geometry type; ties have none.

**Structure A — a tie-geometry type in Span geometry.** The computation, the constants and the Bezier evaluation move out of the engine and the stacker into one type beside `SlideGeometry`/`TrillGeometry`.
- Pros: one statement of the tie shape; `TieRenderer` stops reaching into the engine; Layout engine shrinks to orchestration.
- Con: `TieLayout` and its evaluation methods must reach the type from `LayoutResult`, so `LayoutResult` takes a type of Span geometry (already true of `BracketRange`).

**Structure B — the evaluation moves onto `TieLayout`; the computation stays in the engine.** `evaluateBezierXSs/YSs` (`NoteAttachedStacker.java:365,372`) become members of the record.
- Pro: smaller than A; stacker stops owning a curve rule.
- Con: the engine keeps 21 constants and about 15 tie methods (`LayoutEngine.java:530-960`), and `TieRenderer.java:51` still reads an engine constant.

## Confirmations

**Decision:** Corrected by the advisor. The row splits into 17 systems, in this order:

1. **18a Page model** — `PageModel`. Tests: none. A leaf; only `ui` takes it.
2. **18b Beam positioning** — `BeamScoring`. Tests: none. It takes no target type.
3. **18c Element geometry** — `Beaming`, `NoteGeometry`, `StemGeometry`, `DotGeometry`,
   `AccidentalGeometry`, `NoteColumnGeometry`, `SlideGeometry`, `ElementSeat`, `ElementAtColumn`,
   `Footprint`, `CollisionRegion`. Tests: none.
4. **18d Hit vocabulary** — `hit/HitPriority`, `hit/HitRegion`, `hit/HitRegistry`, `hit/HitTarget`,
   `ElementHitGeometry`. Tests: `HitTargetLivenessTest`. After 18c (`ElementHitGeometry.java:55`).
5. **18e Line spacing and lyric measurement** — `LineSpacing`, `LyricMeasurement`, `LyricRenderMetrics`,
   `LyricRowGeometry`, `InsetsSs`. Tests: none. `PageModel` and `LineSpacing` share nothing; the
   lyric-row margin rule is stated over `LineSpacing` (`LyricRenderMetrics.java:65`,
   `LyricRowGeometry.java:45,59`). Before 18f (`ElementColumnBuilder.java:62`).
6. **18f Columns** — `ElementColumn`, `ElementColumnBuilder`, `ColumnsByElement`. Tests: none. After 18c, 18e.
7. **18g Typeset content** — as item 6 below. After 18c.
8. **18h Staff ends** — `StaffHeader`, `LineKeys`, `CautionaryKeySignature`, and the header rules of D2.
   Tests: `CautionaryKeySignatureTest`.
9. **18i Span geometry** — as item 8 below, and the tie type of D7. After 18c, 18f, 18h.
10. **18j Horizontal spacing** — as item 9 below, and the placing operation of D3. Tests: none.
    After 18e, 18f, 18h, 18i.
11. **18k Lyric placement** — `LyricLayoutBuilder`, `LyricBoxLayout`, `LyricConnectorLayout`. Tests:
    `LyricLayoutBuilderTest`, `LayoutEngineTest`, `HorizontalSpacingCalculatorTest` (it reads
    `LyricLayoutBuilder`, the later system). After 18f, 18j.
12. **18l Skyline** — as item 12 below. After 18c.
13. **18m Layout result** — `LayoutResult`, `DecorationLayouts`. Tests: `EndingInkRectTest`.
    After 18d, 18e, 18f, 18g, 18h, 18i, 18k.
14. **18n Stacking** — `StackingLayer`, `StackingContext`, `StackingUtils`, `NoteAttachedStacker`,
    `StructuralStacker`, `SystemStacker`, `DynamicGrouper`, `VerticalStackingCalculator`. Tests:
    `AnnotationPlacementTest`, `MovedMarkHeightTest`. The two stacking systems below are one: both
    claimed stacking findings span their cut, `StructuralStacker` takes `NoteAttachedStacker`, and
    `VerticalStackingCalculator` runs all three over one `StackingContext`. After 18g, 18h, 18i, 18l, 18m.
15. **18o Edit fit and insertion placement** — as item 11 below, and the preview placement of D5.
    After 18e, 18h, 18j, 18m (`InsertionSpacingCalculator.java:58`).
16. **18p Hit resolution** — `HitRegionBuilder`, `LayoutHitTester`, `SweepRange`. Tests: none.
    After 18d, 18m, 18o.
17. **18q Layout engine** — `LayoutEngine`. Tests: none directly. It takes all of the above.

`VoltaAlignmentFixtureTest` goes to no open row: `io/musicxml` is in *Reviewed*. The register gets a
new row for it, and its claimed finding is tagged to that row. The items below stand where this line
does not change them.

Order, with the dependency that fixes each position. Ordering assumes the structure A of every decision above; where a decision's structure B changes a position, the item says so.

**1. Page and line spacing** — `PageModel`, `LineSpacing`.
- Tests: none.
- Position: a leaf. `LineSpacing` is taken by `LyricRenderMetrics`, `LyricRowGeometry`, `LayoutResult` and `SystemStacker`; `PageModel` by the UI only.
- Claimed: `PageModel.fitsEveryPageSize` (`PageModel.java:110`) belongs here.

**2. Beam positioning** — `BeamScoring`.
- Tests: none.
- Position: references no type of the target (dependency query over the 80 target files: empty); only `LayoutEngine` calls it.
- `Beaming` is not here: it is a two-value enum (`Beaming.java`) taken by `StemGeometry`, `DotGeometry`, `SlideGeometry`, `NoteColumnGeometry`, `ElementColumn`, `ElementColumnBuilder`, `LayoutHitTester`, and shares no code with `BeamScoring`.

**3. Element geometry** — `Beaming`, `NoteGeometry`, `StemGeometry`, `DotGeometry`, `AccidentalGeometry`, `NoteColumnGeometry`, `SlideGeometry`, `ElementSeat`, `ElementAtColumn`, `Footprint`, `CollisionRegion`.
- Tests: none.
- Position: after nothing of the target but `Beaming` (inside it). `StemGeometry`→`Beaming`; `DotGeometry`→`Beaming`,`StemGeometry`; `NoteGeometry`→`AccidentalGeometry`,`ElementAtColumn`,`Footprint`,`StemGeometry`; `SlideGeometry`→`NoteColumnGeometry`,`NoteGeometry`. Taken by Columns, Typeset content (`MetronomeContent`→`CollisionRegion`), Span geometry, Skyline.
- Claimed: the grace stem anchor derived in `NoteGeometry.GRACE_STEM_UP_SE` and the dead `getLedgerLineBaseExtentSs`/`getLedgerLineExtentSs` (`NoteGeometry.java:639,649`, per the record) belong here.

**4. Lyric measurement** — `LyricMeasurement`, `LyricRenderMetrics`, `LyricRowGeometry`, `InsetsSs` (under D1 A).
- Tests: none.
- Position: after Page and line spacing (`LyricRowGeometry`, `LyricRenderMetrics` → `LineSpacing`); before Columns (`ElementColumnBuilder.java:62`).
- `InsetsSs` has one user, `ui/component/LyricEditor.java` (reference query over `src/main/java/songscribe`); it is placed here only because no other system takes it.

**5. Columns** — `ElementColumn`, `ElementColumnBuilder`, `ColumnsByElement`.
- Tests: none.
- Position: after Element geometry (`ElementColumn`→`StemGeometry`,`ElementSeat`,`Beaming`; builder→`AccidentalGeometry`,`DotGeometry`,`SlideGeometry`) and Lyric measurement; before everything that reads a column.

**6. Typeset content** — `TypesetItem`, `TextItem`, `GlyphItem`, `TextBlock`, `LineStack`, `MetronomeContent`, `DecorationContent`, `AnnotationSquiggle`.
- Tests: `TextBlockAnnotationTest`, `TextBlockAttributionTest`, `MetronomeContentTest`, `LineStackTest`, `AnnotationSquiggleTest`.
- Position: after Element geometry only (`MetronomeContent`→`CollisionRegion`); taken by Layout result (`DecorationLayouts`, `LayoutResult.DecorationLayout.Typeset`) and Tier 3–4 stacking (`SystemStacker`→`MetronomeContent`,`TextBlock`).
- Claimed: `TextBlockAttributionTest` belongs here.

**7. Staff ends** — `StaffHeader`, `LineKeys`, `CautionaryKeySignature` (under D2 A).
- Tests: `CautionaryKeySignatureTest`.
- Position: leaves; taken by Horizontal spacing (`HorizontalSpacingCalculator.java:407,444`), Edit fit (`MeasuredLine`), Layout result (`StaffHeader`).

**8. Span geometry** — `HairpinEndpoints`, `DynamicGeometry`, `SpanEnd`, `TrillGeometry`, `TupletGeometry`, `EndingBracketGeometry`, `BracketRange` (under D6 A, D7 A adds the tie type).
- Tests: `HairpinEndpointsTest`, `EndingBracketGeometryTest`.
- Position: after Columns and Element geometry (`HairpinEndpoints`→`ColumnsByElement`,`DynamicGeometry`,`ElementColumn`; `DynamicGeometry`→`Footprint`,`NoteGeometry`; `EndingBracketGeometry`→`AccidentalGeometry`,`CollisionRegion`); before Horizontal spacing (`HorizontalSpacingCalculator.java:278` reads `HairpinEndpoints` through `hairpinReservationFloorSs`) and Layout result (`Volta`).

**9. Horizontal spacing** — `HorizontalSpacingCalculator`, `Spring`, `SpringSolveResult`, `SpringSpacer`, `OpticalSpacing`, `LyricLift`.
- Tests: `HorizontalSpacingCalculatorTest` (its subject is the solve against a syllable that opens a melisma; the connector check reads `LyricLayoutBuilder`).
- Position: after Columns, Span geometry, Staff ends, Lyric measurement; before Lyric placement (`LyricLayoutBuilder` reads its grace rules), Edit fit.
- Claimed: the `ElementColumn.setXSs` item names the engine's three writes, so it belongs to Layout engine (the later system); see D3.

**10. Lyric placement** — `LyricLayoutBuilder`, `LyricBoxLayout`, `LyricConnectorLayout` (under D1 A).
- Tests: `LyricLayoutBuilderTest`, `LayoutEngineTest` (a hyphen entering a line is a connector laid out by `LyricLayoutBuilder` with the entering mark; the test goes through the engine only to reach it).
- Position: after Columns and Horizontal spacing; before Layout result (`LayoutResult` holds `LyricBoxLayout`, `LyricConnectorLayout`).
- Claimed: `LayoutEngineTest` belongs here, not to the engine.

**11. Edit fit** — `MeasuredLine`, `InsertionSpacingCalculator`, `AccidentalFitGate`, `KeyEditFitCalculator`, `LyricEditFitCalculator`.
- Tests: `AccidentalFitGateTest`, `InsertionSpacingCalculatorTest`, `KeyEditFitCalculatorTest`.
- Position: after Horizontal spacing (`MeasuredLine.java:65`, `InsertionSpacingCalculator.java:67`), Staff ends (`MeasuredLine`→`LineKeys`), Lyric measurement; nothing in the target takes it (consumers `ui/*`).
- Claimed: `InsertionSpacingCalculatorTest`, `AccidentalFitGateTest`, `KeyEditFitCalculatorTest` belong here.

**12. Skyline** — `StaffExtents`, `ShapeProfile`, `SupportPadding`, `Chord`, `stacking/AlignedSide`, `stacking/InnerEdge`, `stacking/Outline`, `stacking/StaffAnchor`.
- Tests: none.
- Position: after Element geometry (`Outline`→`Footprint`; `StaffExtents`→`Footprint`,`Chord`,`SupportPadding`); before the stackers and nothing in Layout result.
- `stacking/InnerEdge.java:24` imports `LayoutResult` without using it in code (the reference query returns only the import).

**13. Layout result** — `LayoutResult`, `DecorationLayouts`.
- Tests: `EndingInkRectTest`, `MovedMarkHeightTest` (the line's height reaching each moved mark is `LayoutResult`'s height queries; the marks come from the stackers).
- Position: after Typeset content, Staff ends, Span geometry, Element geometry, Lyric placement, Page and line spacing, Columns (it holds all of them: `LayoutResult.java` field list); before the stackers (`StackingContext`, `StackingUtils.java:106`, `NoteAttachedStacker.java:340` take `LayoutResult.Builder`/`TieLayout`) and Hit resolution. Under D4 B the Hit vocabulary precedes it.
- `DecorationLayouts`→`LayoutResult.DecorationLayout`, `DecorationContent`, `TextBlock`.
- Claimed: `MovedMarkHeightTest` belongs here.

**14. Stacking frame and tier 1–2** — `stacking/StackingLayer`, `stacking/StackingContext`, `stacking/StackingUtils`, `stacking/NoteAttachedStacker`.
- Tests: none.
- Position: after Skyline (`StackingLayer`→`StaffExtents`,`Outline`,`StaffAnchor`,`InnerEdge`,`AlignedSide`), Layout result, Span geometry (`TrillGeometry`); before tier 3–4 (`StructuralStacker`→`NoteAttachedStacker`,`StackingContext`,`StackingLayer`,`StackingUtils`).
- Claimed: `StackingUtils` as a `*Utils` bag (13 constants, 6 statics) is a type of this system, and it goes to the stackers that read it; the pass places each member.

**15. Tier 3–4 stacking** — `stacking/StructuralStacker`, `stacking/SystemStacker`, `stacking/DynamicGrouper`, `stacking/VerticalStackingCalculator`.
- Tests: `AnnotationPlacementTest` (annotations are stacked by `SystemStacker.stackAnnotations`, `SystemStacker.java:84`).
- Position: after tier 1–2, Span geometry (`StructuralStacker`→`HairpinEndpoints`,`EndingBracketGeometry`,`TupletGeometry`,`DynamicGeometry`), Typeset content, Staff ends (the right edge of the header, `SystemStacker.java:104`), Page and line spacing (`SystemStacker`→`LineSpacing`); before Layout engine (`LayoutEngine`→`VerticalStackingCalculator`).
- Claimed: `botContentExtentSs` (`StackingContext.java:42,71-76`) is written by `NoteAttachedStacker` (tier 1–2) and read once by `VerticalStackingCalculator.java:100` (this system); the item spans two systems and belongs to this, the later.

**16. Hit** — `HitPriority`, `HitRegion`, `HitRegistry`, `HitTarget`, `HitRegionBuilder`, `ElementHitGeometry`, `LayoutHitTester`, `SweepRange` (under D4 A).
- Tests: `HitTargetLivenessTest`.
- Position: `hit/*` takes only `dom` (`hit/package-info.java`); `HitRegionBuilder`, `LayoutHitTester`, `SweepRange` take `LayoutResult` (+`HorizontalSpacingCalculator`, `SlideGeometry`, `TupletGeometry`, `ElementColumnBuilder`); `ui/selection` and the score view take it.
- Claimed: `HitTargetLivenessTest` belongs here.

**17. Layout engine** — `LayoutEngine`.
- Tests: none directly; the helper `LineLayouts` (test) drives it for the engine-level tests (`AccidentalFitGateTest`, `AnnotationPlacementTest`, `LayoutEngineTest`, `InsertionSpacingCalculatorTest`, `MovedMarkHeightTest`, `EndingInkRectTest`).
- Position: last. It takes `BeamScoring`, `ElementColumnBuilder`, `HorizontalSpacingCalculator`, `HitRegionBuilder`, `LyricLayoutBuilder`, `VerticalStackingCalculator`, `StaffHeader`, `LayoutResult` (`LayoutEngine.java:153-185`), and nothing in the target takes it once the header constant leaves it (D2).

**Not in any system of this row.** `src/test/java/songscribe/io/musicxml/VoltaAlignmentFixtureTest.java` has no layout subject: its subject is the markup `MusicXmlWriter` writes for an ending (it compares the `<part>` element with `fixtures/volta-alignments.musicxml`; it imports no `songscribe.layout` type). It goes back to the register's MusicXML row.

**All 80 target files land in exactly one system above:** the 64 types of `layout/` (65 files less `package-info`), the 12 of `layout/stacking/`, and the 4 of `hit/` — counts from `ls`.
