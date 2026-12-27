# Design Pass 18o — Step 2: Class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `plans/`.

Items C1, C2 and D1 create types, so this document covers step 2 only.

## Decisions

### D1. The owner of the measured place of a preview

**Decision:** Structure A, with these terms. The holder is a top-level generic type in `layout`, `LayoutElementMemo<T>`, keyed by the layout and the element, both by identity: `T on(LayoutResult layout, StaffElement element, BiFunction<? super LayoutResult, ? super StaffElement, T> measure)` and `invalidate()`. A new element needs no `invalidate()` call, which is only for a change of the element in place. `RecordedInkOverlay.markInkStale()` becomes non-final, and `PreviewElementOverlay` overrides it, calls super and invalidates; it overrides neither `previewDidChange` nor `retarget` for this, so that `previewDidMove` is covered too: the measurement is stale when the ink is stale, or when the layout or the element differs. `InsertionMarkerOverlay` never invalidates: it measures at `lastInsertionIndex()`, which does not depend on `targetIndex`, and nothing changes its crotchet.

The record claims: *give the measured place of the preview one owner, which serves both*
`LayoutHitTester.insertion` and `GraceModeManager.HostPlace`; no cache in `LayoutHitTester`; no place
taken from the columns of the old layout.

- `LayoutHitTester.insertion` (`layout/LayoutHitTester.java:309`) projects and measures the line at
  each call. It is reached from `besideElementsXSs` at `:248` (empty line) and `:259` (after the last
  element), always with the index `lastInsertionIndex()`.
- `PreviewElementOverlay.calculateElementXSs` (`ui/component/score/PreviewElementOverlay.java:83`)
  calls it from `inkSource`, which `RecordedInkOverlay.placedInk`
  (`ui/component/score/RecordedInkOverlay.java:85`) calls at every ask, also while the recorded ink
  is not stale. `InsertionMarkerOverlay.placedInk` (`ui/component/score/InsertionMarkerOverlay.java:83`)
  calls it with a new crotchet at every ask.
- `GraceModeManager.HostPlace` (`ui/edit/GraceModeManager.java:152-176`) keeps one `InsertionResult`
  for one `LayoutResult`, compared by identity, until `previewDidChange()`. Its one invalidation
  comes from `PreviewOverlayRegistry.previewDidChange` and `previewTypeDidChange`
  (`ui/component/score/PreviewOverlayRegistry.java:63`, `:91`).

Both structures build on C1 and C2.

**Structure A — the preview placement is an object for one layout and one state of the preview, and
one holder type keeps such an object.**

- `PreviewPlacement` (C2) is built as `new PreviewPlacement(LayoutResult layout, StaffElement element)`.
  It holds, in a private field that is filled at the first read, the `InsertionPlacement` (C1) of
  `ProjectedEdit.inserting(line, lastInsertionIndex, List.of(element))`. That is the one index it
  measures. `previewXSs` and `insertionMarkerXSs` lose the element parameter.
- `GraceModeManager.HostPlace` becomes `LayoutElementMemo<T>` (see the decision above).
- Three fields hold one: `GraceModeManager.AwaitingHost.hostPlace` (`T` is `InsertionPlacement`);
  `PreviewElementOverlay` (`T` is `PreviewPlacement`); `InsertionMarkerOverlay` (`T` is
  `PreviewPlacement`, over one crotchet that the overlay holds).
- Pro: one type states the rule *one measurement for one layout and one state of the preview*, and the
  `PreviewPlacement` pairs the measurement with its own layout and element.
- Con: only the held `InsertionPlacement` can be stale, after a change of the element in place that
  reaches no `invalidate()`; `onHoveredElementXSs` and `centeredInRoomSs` read the element live. The
  plain preview already has this obligation: `RecordedInkOverlay` holds ink of the same element until
  `markInkStale()`, and `PreviewElementManager.trackMouse` calls
  `PreviewOverlayRegistry.previewDidChange` after `moveToStaffPosition`.

**Structure B — `PreviewPlacement` holds no measurement, and the caller passes one in.**

- `PreviewPlacement` is built from the `LayoutResult` alone. `previewXSs` and `insertionMarkerXSs`
  take the element and a `Supplier<InsertionPlacement>` that is read only in the two cases that
  measure. The same `MeasuredForLayout<InsertionPlacement>` as in A is the holder at the three
  places, and each supplier reads it.
- Pro: `PreviewPlacement` has no state, so no instance can be stale.
- Con: the supplier is paired with the element and the layout only by the caller. A supplier for
  another element, index or layout compiles, and `besideElementsXSs` then compares the X of one
  element with the right extent of another (`layout/LayoutHitTester.java:260-270`).

### D2. What the preview placement takes from the pointer

**Decision:** Structure A, and the sealed interface `PreviewSlot` declares `int index()`, for the readers that use the index of either kind (`PreviewClick.insertionIndex`, `appends`, `isPositionBlockedByTerminal`, `pressToPlaceGraceNote`). The build confirms that every path that replaces a line's layout re-tracks the hover before the next paint (on a change of the song: `reanchorPreviewElement`/`restorePreviewElement`), and adds no guard in `PreviewPlacement`.

`PreviewElementManager.trackMouse` asks `findInsertionIndex` and `findElementAtXSs` for the same X
(`ui/component/score/PreviewElementManager.java:452-454`) and stores the index and only whether an
element was found (`PreviewHover.insertionIndex`, `PreviewHover.overElementX`, `:71-76`).
`previewXSs` then takes the index and the mouse X again, and searches the element again
(`layout/LayoutHitTester.java:199`). The place of a preview is one of two things: on an element, or
beside elements at an insertion index. No type names that.

**Structure A — a sealed type names the place.**

- `layout/PreviewSlot`, sealed: `OnElement(int elementIndex)` and `Beside(int insertionIndex)`.
  `LayoutHitTester.previewSlotAt(double mouseXSs)` answers one. `PreviewHover` holds the slot in
  place of `insertionIndex` and `overElementX`; its seven readers of `overElementX`
  (`ide_find_references` on `PreviewHover#overElementX`: `PreviewElementManager.java:367`, `:515`,
  `PreviewElementInserter.java:83`, `:105`, and three in `src/test/java/songscribe/e2e/PreviewTest.java`)
  read the slot. `PreviewPlacement.previewXSs(PreviewSlot)` takes no mouse X, and
  `PreviewElementManager.getCurrentMouseXSs`, whose one reader is `PreviewElementOverlay.java:87`, is
  deleted. `PreviewPlacement` then does not call `findElementAtXSs`.
- Pro: the element under the pointer is searched once, and the preview is drawn on the element that
  the click will replace.
- Con: the slot is found in the layout of the last mouse event, so the hover must be re-tracked when
  a line gets a new layout. `PreviewElementManager` owns that: its class Javadoc promises it after
  each change of the song. An `OnElement(i)` with `i >= line.elementCount()` in the painted layout
  throws in `line.getElement(i)`, where `besideElementsXSs` tolerates a stale index.
- In grace mode `trackMouse` constructs `new Beside(hostIndex)` itself, and
  `PreviewElementOverlay.calculateElementXSs` returns the locked X without `previewXSs`.

**Structure B — as now.** `PreviewPlacement.previewXSs(int insertionIndex, double mouseXSs)` searches
the hovered element itself, through `LayoutHitTester.findElementAtXSs`.

- Pro: the X always follows the layout that is painted.
- Con: `PreviewHover.overElementX` and the search in `previewXSs` are two answers to one question,
  and they differ in the case above: the click then replaces or inserts by the hover
  (`PreviewElementInserter.java:105`) while the preview is drawn by the search.

### D3. Which element the room check for a grace note measures

**Decision:** neither structure. `pressToPlaceGraceNote` asks no room check, and `InsertionSpacingCalculator.hasRoomForGraceNote` is deleted with no replacement call. The gate in `PreviewElementInserter.acceptGraceNote` is the one check for the note that lands. `PreviewElementInserter.accept`/`fits` take the `FitRefusals.EditedLineFullAlert` from the caller: `acceptGraceNote` passes `new EditedLineFullAlert(Strings.ALERT_TITLE_GRACE_NOTE_ERROR, LocalizedMessage.of(Strings.ERROR_GRACE_NOTE_NO_ROOM))`, and `acceptHost` and the other callers pass `FitRefusals.elementDoesNotFitAlert(kind)`. A refusal returns null, and `enterGraceNote` then calls `resetState()`. `InsertionPlacement.fits()` keeps its reader at `GraceModeManager.java:539`, the host.

`InsertionSpacingCalculator.hasRoomForGraceNote` (`layout/InsertionSpacingCalculator.java:98-103`)
measures the line with a new `ElementType.GRACE_QUAVER.newInstance()`. Its one caller,
`GraceModeManager.pressToPlaceGraceNote` (`ui/edit/GraceModeManager.java:330`), then lands
`previewNote` (`:340`, through `enterGraceNote` and
`PreviewElementManager.acceptGraceNote(lineComponent, previewNote)`). The class promises that *an
edit this accepts always lays out* (`layout/InsertionSpacingCalculator.java:38-40`).

**Structure A — measure the note that lands**:
`ProjectedEdit.inserting(line, xIndex, List.of(previewNote))`.

- Pro: the verdict is for the element that the edit places.
- Con: it is the same check twice. `acceptGraceNote` reaches the gate with the same line, index, note
  and walk one call later (`PreviewElementInserter.acceptGraceNote` → `accept` → `fits`), and nothing
  changes `previewNote` between `GraceModeManager.java:330` and the first statement of
  `enterGraceNote`.

**Structure B — measure a bare grace quaver**, as now:
`ProjectedEdit.inserting(line, xIndex, List.of(ElementType.GRACE_QUAVER.newInstance()))`.

- Pro: no dependence on the state of the preview.
- Con: when the walk gives the landed grace note a drawn accidental, its column is wider than that of
  the bare one, so the check can accept a grace note that overfills the line. It is also a second
  check beside the gate.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `InsertionPlacement` is the type of one measured insertion; `InsertionResult` and `calculateInsertion` dissolve into it

**Decision:** as the structure states, and `InsertionPlacement` holds no `MeasuredLine`: `of` has the solution, so it stores `xSs`, the shift, `fits` (`solution.staffFit() == StaffFit.WITHIN_STAFF`; the projected line is never empty after an insertion) and the column at `edit.index()`. `fits()` does not solve a second time.

- **Structure.** New `layout/InsertionPlacement`, a final class with a private constructor.
  `static InsertionPlacement of(ProjectedEdit edit, LayoutResult layout)` holds the body of
  `InsertionSpacingCalculator.calculateInsertion` and the private `measure`. Queries: `xSs()`,
  `shiftForSubsequentElementsSs()`, `fits()`, and `column()`, the projected `ElementColumn` of the
  inserted element. It holds no `MeasuredLine`.
- **Readers.** `GraceModeManager.java:241` reads the X, `:539` reads `measuredLine().fits()`,
  `LineComponent.java:900` reads the shift, `LayoutHitTester.java:248`, `:261` read the X and `:260`
  reads `measuredLine().columns().get(lastInsertionIndex)`
  (`ide_search_text` for `(insertedElementXSs|shiftForSubsequentElementsSs|measuredLine)\(\)`: these,
  three in `InsertionSpacingCalculatorTest` and one in `e2e/GraceEntryTest.java:447`). The record
  claims `column()` and that no caller reads all three components.
- **Ruled out: keep the record inside `InsertionSpacingCalculator`.** The canonical constructor of a
  public record is public, so any X can be paired with any `MeasuredLine`. With C4 and D3 the class
  has no other member left, so `InsertionSpacingCalculator` is deleted.
  `InsertionSpacingCalculatorTest` becomes `InsertionPlacementTest`.

### C2. `PreviewPlacement` is a second type, and not part of `InsertionPlacement`

- **Structure.** New `layout/PreviewPlacement`, a final class over one `LayoutResult`. It takes from
  `LayoutHitTester`: `previewXSs`, `insertionMarkerXSs`, `onHoveredElementXSs`, `besideElementsXSs`,
  `endOfInsertionRoomXSs`, `insertion`, `centeredInRoomSs`, `PREVIEW_BEFORE_FIRST_OFFSET_SS`, and the
  second paragraph of the class Javadoc. `LayoutHitTester` keeps the three key-edit hit tests,
  `findElementAtXSs`, `findInsertionIndex`, `lastInsertionIndex` and `isBarBeforeCautionaryAt`.
  `lastInsertionIndex` becomes package-private, and `PreviewPlacement` reads it and
  `findElementAtXSs` from a `LayoutHitTester` that it builds from its layout. Step 3 places
  `lastInsertionIndex` (see the record). Callers: `PreviewElementOverlay.java:83`,
  `InsertionMarkerOverlay.java:83`.
- **Ruled out: the preview X as members of `InsertionPlacement`**, which the words of the record
  allow (*move … into the edit-placement type*). Three of the five places of a preview are not where
  the committed layout puts the element: 1.875 staff spaces before the first element
  (`LayoutHitTester.java:251-254`), centered in the room between two elements (`:279-292`), and on
  the hovered element (`:198-226`). A type with both would answer two different X for one index, and
  a reader that takes the wrong one compiles.

### C3. `EditFitGate` measures the edited lines itself, and its verdict names the full line

**Decision:** as the structure states. `EditFitGate.Edit.editedLines` stays `List<Line>`.

- **Structure.** `judge(Edit, LyricMeasurement)` measures each of `editedLines` with
  `MeasuredLine.from(projectedSong.projectedLine(line), lyricMeasurement).fits()`, in list order, with
  the stamps in place, before the other lines. The parameter `BooleanSupplier editedLinesFit` is deleted. `EditFitGate.Verdict` becomes a sealed
  interface: `Fits`, `EditedLineFull(Line line)` with the first line that has no room, and
  `OtherLineFull`. `Edit.of(ProjectedEdit)` passes `List.of(edit.line())`, as now.
  `KeyEditFitCalculator.judge` passes `edit.lines().stream().map(ProjectedLine::line).toList()`, as
  now, and maps `EditedLineFull(line)` to
  `EDITED_LINE_FULL` when `line == edit.editedLine()` and to `OTHER_LINE_FULL` otherwise, and
  `OtherLineFull` to `LINE_IN_SAME_KEY_FULL`; `judgeChangedLines` is deleted.
  `LyricEditFitCalculator.judge` answers `new EditedLineFull(position.run())`. `FitRefusals.fitsOrTellsUser`
  (`ui/FitRefusals.java:57-70`) switches on the three types.
- **Evidence.** The supplier form has two callers: `EditFitGate.java:85`, which measures
  `MeasuredLine.from(edit, …)`, equal to the projected line of `edit.line()`
  (`dom/ProjectedEdit.projectedLine`: `projectedSong.projectedLine(line)`), and
  `KeyEditFitCalculator.java:85`, which measures `edit.lines()`
  (`ide_find_references` on `EditFitGate`, production scope). `KeyEditFitCalculator.java:81-94` takes
  its own verdict out of the supplier through an `AtomicReference`, because the supplier can answer
  only a boolean.
- **Ruled out: the supplier.** The gate removes `editedLines` from the lines it measures itself
  (`EditFitGate.java:136`) and trusts the supplier to measure them. A line that is in the list and
  that the supplier does not measure is measured by nobody, and the edit is accepted.
- **Ruled out: `editedLines` as `List<ProjectedLine>`.** Beside `projectedSong` in one record it can
  hold lines of another projection, and compiles. The gate already measures the other lines through
  `projectedSong.projectedLine(line)` (`EditFitGate.otherLinesFit`).

### C4. `hasRoomForSlides` dissolves into the gate at its one caller

**Decision:** as the structure states. `lineFullMessage(slide)` returns a string key, so the alert is `new EditedLineFullAlert(Strings.ALERT_TITLE_INSERT_ERROR, LocalizedMessage.of(lineFullMessage(slide)))`.

- **Structure.** `MusicEditOperations.applySlides` (`ui/MusicEditOperations.java:244-275`) builds the
  stand-ins (`new ElementWrite.SetSlide(slide).applied(line.noteAt(index))`, keyed by index) and asks
  `FitRefusals.fitsOrTellsUser(EditFitGate.judge(ProjectedEdit.substituting(line, standIns),
  lyricMeasurement), null, new EditedLineFullAlert(Strings.ALERT_TITLE_INSERT_ERROR,
  LocalizedMessage.of(lineFullMessage(slide))))`. `InsertionSpacingCalculator.hasRoomForSlides` is deleted.
- **Evidence.** One caller (`ide_find_references` on `InsertionSpacingCalculator`:
  `MusicEditOperations.java:265`). `SelectionActionApplier.java:169-175` judges every other edit that
  widens a column in this form.
- **Ruled out: move it as it is to `EditFitGate` or `MeasuredLine`.** It would be a second statement
  of *stand-ins, substitute, measure*, and it measures only the edited line, which the gate's
  contract does not allow for an edit that is checked before it is made (`EditFitGate.java:36-47`).

### C5. What stays: three judges of a fit, and two verdict types

**Decision:** the enum of four and the three judges stay, for the reason below.

- `EditFitGate`, `KeyEditFitCalculator` and `LyricEditFitCalculator` stay three types with no common
  interface. Their inputs differ (`ProjectedEdit`, `KeyEdit`, `LyricPosition` with `LyricEdit`), and
  so does the rule: a lyric edit is let through on a line that overflowed before it
  (`LyricEditFitCalculator.java:50-52`), and a key edit is not (`KeyEditFitCalculator.java:36-39`,
  *decided by the domain owner*).
- `KeyEditFitCalculator.Verdict` stays an enum of four beside the gate's verdict.
  `KeyChangeDialogController.java:103-108` gives each value its own message, and its
  `OTHER_LINE_FULL` means a line of the edit, which the gate's `OtherLineFull` does not.
- **Ruled out: one verdict type.** `KeyChangeDialogController.validate` (`:103-108`) would compare
  `line == edit.editedLine()` itself to choose between *this line* and `ERROR_LINE_FULL_KEY_CHANGE`,
  which puts the rule of `KeyEditFitCalculator.Verdict`'s Javadoc (the first full line of
  `KeyEdit.lines()` in song order decides) in a UI class. A key-edit verdict passed to
  `FitRefusals.fitsOrTellsUser` would also compile, and say *this line* for a line that the user did
  not edit.

### C6. What stays: `ElementHitGeometry` is not part of `HitRegionBuilder`

- `ElementHitGeometry.elementHitRectSs` has two production readers, `HitRegionBuilder.java:84` and
  `LintMarkGeometry.java:43` (`ide_find_references` on the method). The record asks where the
  rectangle is built. No type is created or dissolved for it in this step: which type owns the
  operation is a placement, and it is tagged for step 3 in the record.
- **Ruled out: a private method of `HitRegionBuilder`.** `LintMarkGeometry` would then build a
  `HitRegistry`, or state the rectangle a second time.

### C7. What stays, and the owner of each invariant that no type carries

- `MeasuredLine`, `HitRegionBuilder`, `SweepRange` and `LayoutHitTester` after C2 are one concept
  each: a projected line ready for the solve; the regions of one layout; the drag band of one layout;
  what is under an X of one layout.
- *The line is the one that the layout lays out* is passed as a pair at `HitRegionBuilder.java:56`
  (`build(Line, LayoutResult)`, one caller, `LineComponent.java:100`) and `SweepRange.java:72`
  (`from(Line, LayoutResult)`, one caller, `LineSelectionHandler.java:485`). The owner is
  `LayoutResult`, which holds the line (`layoutResult.lineColumns().line()`,
  `LayoutHitTester.java:53`).
- *The columns and the keys are those of the line's projection* is owned by the two factories of
  `MeasuredLine` (`MeasuredLine.java:43-55`); the one `new MeasuredLine(` of `layout` is at `:44`
  (`ide_search_text` for `new MeasuredLine\(`).
- *The start of a room is left of its end* is owned by `PreviewPlacement`
  (`LayoutHitTester.centeredInRoomSs`, `:319`), as the record claims.
