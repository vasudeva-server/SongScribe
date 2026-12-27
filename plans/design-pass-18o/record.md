# Design Pass — `layout`: edit placement and hit resolution

Run by `/design-pass 18o` — register row `18o + 18p`, *Edit placement and hit resolution*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/layout/MeasuredLine.java`
- `src/main/java/songscribe/layout/InsertionPlacement.java`
- `src/main/java/songscribe/layout/PreviewPlacement.java`
- `src/main/java/songscribe/layout/PreviewSlot.java`
- `src/main/java/songscribe/layout/LayoutElementMemo.java`
- `src/main/java/songscribe/layout/EditFitGate.java`
- `src/main/java/songscribe/layout/KeyEditFitCalculator.java`
- `src/main/java/songscribe/layout/LyricEditFitCalculator.java`
- `src/main/java/songscribe/layout/HitRegionBuilder.java`
- `src/main/java/songscribe/layout/LayoutHitTester.java`
- `src/main/java/songscribe/layout/SweepRange.java`

Tests:

- `src/test/java/songscribe/layout/MeasuredLineTest.java`
- `src/test/java/songscribe/layout/InsertionPlacementTest.java`
- `src/test/java/songscribe/layout/PreviewPlacementTest.java`
- `src/test/java/songscribe/layout/EditFitGateTest.java`
- `src/test/java/songscribe/layout/KeyEditFitCalculatorTest.java`
- `src/test/java/songscribe/layout/LyricEditFitCalculatorTest.java`
- `src/test/java/songscribe/layout/HitRegionBuilderTest.java`
- `src/test/java/songscribe/layout/LayoutHitTesterTest.java`
- `src/test/java/songscribe/layout/LayoutElementMemoTest.java`
- `src/test/java/songscribe/layout/SweepRangeTest.java`

The register's *Notes* cell of the row states: the pass takes the preview placement out of
`LayoutHitTester` and puts it with the edit placement.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: it creates types. For D2: `PreviewElementManager.reanchorPreviewElement` drops the hover before its `validate()`, which places the overlays on the new layout |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | `ElementHitGeometry` is deleted: `LayoutResult` holds `elementHitRectSs` and `lastInsertionIndex`, which steps 4 and 5 cover with the target |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | `PreviewPlacementTest` holds the preview cases that were in `LayoutHitTesterTest`, and `InsertionPlacementTest` is `InsertionSpacingCalculatorTest` renamed. The triage state that *Findings claimed* gives the old classes applies to them |
| 6 Coverage and mutation | ✅ | n/a | — | Mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | Review result: 21 findings confirmed and fixed, 4 declined. Code: `isPositionBlockedByTerminal` and `isBreathMarkInsertionBlocked` take a `PreviewSlot`, `applySlides` makes one `SetSlide` for the check and the edit, and a mouse move searches the line once. Contracts: *line-closing bar* is defined in `guides/concepts/horizontal-spacing.md`, and `InsertionPlacement.shiftForSubsequentElementsSs` promises the move of the next element only. The user declined the change that places each later note of the grace note preview where it lands, so on a line with crowded lyrics the notes can move again when the host lands (in *Settled promises*). The advisor confirmed the four declined findings: the two room checks for a host, the two plain ends of `SweepRange`, the line in the refusal, and the order of the stamps in `InsertionPlacement`. New tests: `LayoutResultTest`, and rows in the preview, hit, fit and lyric tests, which have not run |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- **18o, 18q.** `LineColumns.displacedBy` constructs copies from placed columns, and is not a writer of a
  column's X. Keep it a construction, outside the placing operation `HorizontalPlacement.of`. The shift is in
  the spaced X, because `HairpinEndpoints.footprint` compares the spaced X with the drawn one.
- **18o.** `LineColumns` is the columns of a committed line, or displaced copies of them. The projected columns of
  `MeasuredLine` stay a `List<ElementColumn>`: the column of a key change there holds the line's own element
  with its projected width (`ElementColumn.MeasuredElement`, `layout/ElementColumn.java:104`), which can differ from
  the width that the element answers. `StaffElementRun.glyphWidthSs(index, startKey)`
  (`dom/StaffElementRun.java:779`) gives that width; add no substitute element. Spacing and lyric code that reads
  columns by index takes the list of `LineColumns.columns()`.
- **18p.** The ink of a span mark has one owner in `layout`, and the renderer and the hit region
  both read it: `TupletGeometry.BracketExtent.inkFootprint`, `PlacedMark.armPathsSs`, `numberOriginSs` and
  `inkOutlineSs`; `BracketRange.pathSs` and `labelOriginSs`; `BracketRange.Pair.inkFootprint`; and
  `BeamEnds`, which gives the extent of a beam from the outer edge of its first stem to that of its last. Add no
  half stroke, arm depth or stem offset in a reader.
- **18o.** The preview and marker X, `LayoutHitTester.previewXSs` and
  `LayoutHitTester.insertionMarkerXSs`, move with the private methods they share into the edit-placement
  type, with no change of behavior. `LayoutHitTester.besideElementsXSs` calls
  `InsertionSpacingCalculator.calculateInsertion` for the first and the appended element. `LayoutHitTester` keeps
  the hit tests and `findInsertionIndex`.
  - Give the measured place of the preview one owner, which serves both of these. `LayoutHitTester.insertion`
    projects the song and measures the whole line again each time the insertion index, the staff position or the
    hover state changes while the mouse is past the last element. `GraceModeManager.HostPlace` holds the same
    measurement for the host of a grace note until the layout or the preview changes. Do not add a cache to
    `LayoutHitTester`, and do not take the place from the columns of the old layout, because the new element can
    change the room that the line needs.
  - `LayoutHitTester.besideElementsXSs` reaches through the `InsertionResult` into the columns of its
    `MeasuredLine` for the inserted column. Make the result offer that column.
  - No caller reads all three values of `InsertionResult`.
  - `LayoutHitTester.centeredInRoomSs` takes the start and the end of the room as two adjacent `double`s that can
    be swapped.
  - Build no column for an element that is on no line. The preview before the first element and after the last
    takes its column from the projection of the insertion, so that its lyric slot comes from
    `StaffElementRun.isSyllableMissingAt`, as the slot of the committed element does. A column built for the
    preview alone would state that rule a second time. `LayoutHitTester.onHoveredElementXSs` needs only the
    reach, and reads `ElementColumn.Extents.of` with a `MeasuredElement` of the preview element and
    `Beaming.UNBEAMED`.
- **18o, 18p, 25.** `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`LayoutHitTester.onHoveredElementXSs`, `layout/LayoutHitTester.java:217`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; the preview note, for which
  `ElementFrame.Preview.joiningBeamLayout` answers none), so a pair would have to accept any `Beaming` for any note,
  and a wrong pairing would still compile.
- **18o.** `dom/ProvisionalInsertion` keeps its own list of provisional accidental states and does
  not use `dom/ProvisionalStamps`, because it holds the states from one user action to the next, and a
  `ProvisionalStamps` lives only inside one try-with-resources statement. Do not merge them.
- **18o.** `layout/LayoutHitTesterTest` was added by pass 18c2 and is untriaged: its subject is the
  place of the insertion preview. Pass 18f added cases to it and to `layout/InsertionSpacingCalculatorTest`, for a
  note with a stored sideways offset, a missing lyric and a line with no room; they are untriaged too. Pass 18h
  changed both, for the preview and the appended element at the end of a line; the changes are untriaged.
  Pass 18i2 added `testANoteInsertedInsideACrescendoBetweenDynamicsLandsWhereTheCommittedLayoutPutsIt` and
  `testANoteInsertedBetweenADynamicAndTheCrescendoAfterItLandsWhereTheCommittedLayoutPutsIt` to
  `InsertionSpacingCalculatorTest`; they are untriaged.
- **18o.** `InsertionSpacingCalculator.calculateInsertion` measures from where the element in front of
  the inserted one stands before the edit, and its contract promises nothing when that element moves. A
  hairpin can move it. With *mf* on the first note of a two-note crescendo and *ff* on the note after the
  crescendo, a crotchet inserted in front of the *ff* lands 0.73 staff space right of its preview, together
  with the last note of the crescendo, because the wedge then needs its room between its own two notes.
- **18o.** An insertion reads the line's cautionary and the X of a bar before it from
  `MeasuredLine.solve()`, and the springs too: build no springs over a part of the line, because the lyric lift of
  the line depends on every gap. It matches only the case `LastColumnPin.BarBeforeCautionary` of the pin. The pin
  of the song's terminal is not the place of an inserted element, so the pin offers no X without its case.
  `solve()` solves again at each call; do not store a solution in `MeasuredLine`.
  `InsertionSpacingCalculator.hasRoomForSlides` checks none of its indices: its one caller,
  `ui/MusicEditOperations.applySlides`, passes only notes that do not have that slide. `LineKeys` is built only by
  its two `from` factories: keys that the song does not hold come from a `ProjectedLine`.
- **18o.** `layout/MeasuredLineTest` (a rest in the place of the second note of a glissando)
  holds a case that pass 12c changed, and `layout/EditFitGateTest` (named `AccidentalFitGateTest` until
  pass 18d) and `layout/KeyEditFitCalculatorTest` (whether an edit fits on a line) were changed by pass
  12d. Pass 18d added cases to the last two and to `layout/InsertionSpacingCalculatorTest`, and added
  `layout/LyricEditFitCalculatorTest`. All five are untriaged. Pass 18e added cases to
  `KeyEditFitCalculatorTest`, for which refusal names a key change that overfills two lines.
- **18p.** Decide where the click rectangle of an element is built
  (`ElementHitGeometry.elementHitRectSs`). It is both the region of an element in `HitRegionBuilder` and the
  box of a flagged lint mark in `LintMarkGeometry`, so `HitRegionBuilder` is not its only reader. It
  cannot move to `hit`, which may not import `layout`.
- **18p, 25q, 25s, 25v.** `hit/HitTarget` is the one name of a thing on a staff line,
  for a click and for the selection. `Selection.Target` stores its `Selectable` part and the line, and
  `Selectable.isLiveOn` stays on the target. A selected line is the shape `Selection.WholeLine`, and
  `HitTarget.StaffLine` is not `Selectable`. Do not add a second hierarchy in `ui/selection`: each kind
  would repeat the components of a `HitTarget` kind, with a conversion at each boundary. The five span
  kinds (`Hairpin`, `Ending`, `Beam`, `Trill`, `Tuplet`) and the four kinds that name a place on an
  element (`Lyric`, `Slide`, `Articulation`, `Attachment`) have no common supertype below `Selectable`, so
  that a new kind does not compile until each consumer decides what to do with it. What a press, a
  double-click or Delete does stays a switch at the consumer, because `hit` imports no UI type.
  A slide target is made only by `HitTarget.ofSlide(note)`: the constructor of `Slide` is private, and the
  glissando of a grace note is a `GraceGlissando`, which is not `Selectable` and holds no note.
  `HitRegistry.hitTest(Point2D.Double)` is the one point query; the pair of a shape and a target is private
  to the registry, so no caller holds a region. A "?" is the kind `MissingLyric`, not `Selectable`.
  `Slide.requireSlide` and `Attachment.requireAttachment` hold the one throw for a target whose occupant is
  gone; a consumer writes none.
- **18o, 18q, 25e.** `Key.AccidentalRun` (`dom/Key.java:171`) is the one model of a drawn key
  signature: each sign with its X from the left edge of the run, and the width of the run. `KeySignatureExtent` is
  deleted. Walk no list of signs to add up a width or an X, and store no pair of keys to ask for them again.
- **18p.** `LayoutResult` holds no hit tester and no hit registry. A caller builds a `LayoutHitTester` from the
  layout that it holds, because `PreviewElementOverlay` tests against the layout that its preview captured and not
  against the current one (`ui/component/score/PreviewElementOverlay.java:83`): store no tester in `LayoutResult` or
  in `LineComponent`. `LayoutHitTester.findElementAtXSs` is
  the one search for the element under an X. It looks at every element, because a stored offset can put a note right
  of the note after it: add no early stop.
- **18p.** `DecorationLayout.Cleared.clearedRectSs` is the click region of a hairpin, an ending, an articulation
  and a trill. A trill has a depth of 0, because the padding of a trill differs for each note under it.
- **18p.** `HitRegistry.hitTest` applies the margin at the right and the bottom edge (`INCLUSIVE_EDGE_MARGIN`) to every
  shape, because `Shape.contains` leaves those edges out. Add no margin to a region in `HitRegionBuilder`, and
  promise no Java class for an outline.
- **18p.** Pass 19d changed `layout/HitRegionBuilderTest`. The change is untriaged.
- **18p.** `layout/HitRegionBuilderTest` was added by pass 18m, with the beam test that pass 18i3 added to
  `LayoutHitTesterTest`. Pass 18m also added cases to `LayoutHitTesterTest`. All are untriaged.
- **18p.** `TieLayout.inkSs()` is the painted ink of a tie, outline included. The renderer fills it, and
  `NoteAttachedStacker.seedTieBounds` reserves its outer edge, so a mark clears that ink by its padding.
  `TieLayout.outerCurve()` leaves out the outline, and its one production reader is the click region of the tie
  (`layout/HitRegionBuilder.java:197`), so that region is not measured from the ink. Pass 18n left `outerCurve()`
  as it is for that reader.

## Findings raised

- **→ Step 3.** `HitRegionBuilder.build(Line, LayoutResult)` (`layout/HitRegionBuilder.java:56`) and
  `SweepRange.from(Line, LayoutResult)` (`layout/SweepRange.java:72`) take a line beside the layout that holds
  it (`layoutResult.lineColumns().line()`). `SweepRange.from` answers null for a layout that has no column for
  an element of the line (`:84`, `:147`); name the caller that can pass such a layout.
- **→ Step 3.** Place `LayoutHitTester.lastInsertionIndex` and `isBarBeforeCautionaryAt`: `findInsertionIndex`
  and the preview placement both read them, and they are a function of the layout alone.
- **→ Step 3.** Place `ElementHitGeometry.elementHitRectSs`: its contract is a function of a `LayoutResult` and
  one of its elements, and its class holds nothing else.
- **→ Step 3.** The canonical constructor of the record `MeasuredLine` is public and accepts any columns and
  keys for any line. Only `MeasuredLine.from` calls it. `keys()` is read only by `solve()`
  (`layout/MeasuredLine.java:59`).
- **→ Step 4.** Both `MeasuredLine.from` factories state *the notes that the edit reaches hold the accidental
  states that the edit gives them*, which reads as a promise and is a precondition: the caller stamps
  (`layout/InsertionPlacement.of`, `layout/EditFitGate.judge`).

## Domain promises decided
