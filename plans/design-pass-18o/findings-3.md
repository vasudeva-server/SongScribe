# Design Pass 18o — Step 3: Unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `plans/`.

**Guards retired: 3, and 1 `@Nullable`** (C2: the two null returns of `SweepRange.from` and the
`@Nullable` of `rightLimitSs`; C4: the index comparison of `isBarBeforeCautionaryAt`).

**Types introduced to carry an invariant: 1** (C3: `SweepRange.Band`).

## Decisions

### D1. What `InsertionPlacement.of` accepts

**Decision:** Structure A. `InsertionPlacement` has two factories, `of(LayoutResult layout, int index, StaffElement element)`, which builds `ProjectedEdit.inserting(layout.lineColumns().line(), index, List.of(element))`, and `ofHost(LayoutResult layout, ProvisionalInsertion grace, StaffElement host)`, which builds `grace.projectedPairing(host)`; neither takes a `ProjectedEdit`, and the private body that they share reads the one that each builds. `PreviewPlacement.appendedPlacement` calls `of(layoutResult, lastInsertionIndex, element)`, `GraceModeManager.AwaitingHost.hostInsertion` calls `ofHost(layout, insertion, element)`, `PreviewElementInserter` keeps building its own edits for the gate, and there is no `ProjectedInsertion` type.

`InsertionPlacement.of(ProjectedEdit edit, LayoutResult layout)` (`layout/InsertionPlacement.java:54-57`)
requires that the edit *inserts one element, at or before the line's effective end, and removes none*,
and that `layout` is the layout of `edit.line()`. `ProjectedEdit` also has `substituting`, `replacing`
and runs of several elements (`dom/ProjectedEdit.java:74`, `:124`, `:144`), and each compiles here:
`of` reads `edit.index()` alone (`:60`) and answers for one element. The production edits come from
`ProjectedEdit.inserting` of a list of one (`layout/PreviewPlacement.java:167`) and from
`ProvisionalInsertion.projectedPairing` (`ui/edit/GraceModeManager.java:139`).

**Structure A — two factories that build the edit themselves.**
`of(LayoutResult layout, int index, StaffElement element)` inserts into
`layout.lineColumns().line()`, and `ofHost(LayoutResult layout, ProvisionalInsertion grace,
StaffElement host)` uses `grace.projectedPairing(host)`.

- Pro: no edit that removes, or that inserts several elements, can be measured. The first factory
  cannot pair a layout with another line.
- Con: `ofHost` still takes a layout and an insertion that the caller must take from one line
  (`GraceModeManager.java:136-139`). A layout of another line compiles, and `layout.spacedXSs`
  (`InsertionPlacement.java:86`) is then asked for an element that it does not hold.

**Structure B — a type in `dom` for an edit that inserts one element.** `ProvisionalInsertion.projectedPairing`
and a new one-element factory beside `ProjectedEdit.inserting` answer a `ProjectedInsertion`, which
holds the `ProjectedEdit`. `InsertionPlacement.of(ProjectedInsertion, LayoutResult)` accepts no other.
`PreviewElementInserter.java:242` passes the wrapped edit to the gate.

- Pro: the one-element rule is in a type that any reader of such an edit can require.
- Con: the line and the layout stay a pair in both uses: a layout of another line compiles for the
  preview too.
- Con: `InsertionPlacement.of` is its one reader that needs the rule.

**Structure C — as now**, with the precondition.

- Con: a substitution or a run compiles, and the answer is the place of its first element only.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `HitRegionBuilder.build` and `SweepRange.from` take the layout alone

- **Structure.** `HitRegionBuilder.build(LayoutResult)` and `SweepRange.from(LayoutResult)` read the
  line from `layoutResult.lineColumns().line()`, as `LayoutHitTester.java:39` does.
  `LineComponent.CommittedLayout.of(Line, LayoutResult)` loses its line.
- **Evidence.** One production caller each, `LineComponent.java:100` and
  `LineSelectionHandler.java:485`, and each passes the line of the component whose layout it passes
  (text search for `HitRegionBuilder\.build|SweepRange\.from`: these, and
  `src/test/java/songscribe/layout/HitRegionBuilderTest.java:148`, which already passes
  `layout.lineColumns().line()`).
- **Ruled out: the pair.** A line with the layout of another line compiles.

### C2. `SweepRange.from` has no case for a stale layout

- **Structure.** The columns come from `layoutResult.requireElementColumn`. The null returns at
  `layout/SweepRange.java:84-86` and `:93-95` are deleted, and `rightLimitSs` answers `double`. `from`
  still answers null for a line with nothing to sweep (`:75-77`).
- **Evidence.** The one production caller, `LineSelectionHandler.sweepRange` (`:479-485`), passes
  `lc.getLayoutResult()`, which is null from a change that makes the layout out of date until the next
  one (`LineComponent.java:213-221`), and returns before `from`. A committed edit drops the layout of
  each line that it reaches (`ui/component/ScoreViewController.java:312-364`), and a provisional
  insertion, which posts no notification, drops it in the same method
  (`GraceModeManager.java:453`, `:601`). No test asks for the null
  (text search for `SweepRange\.from`: the one production call).

### C3. The band of a drag is a type that only `SweepRange` makes

**Decision:** `SweepRange.Band` is a nested final class with a private constructor, made only by `SweepRange.band(double anchorSs, double leadSs)`, which clamps both ends and orders them. It holds the columns of the range that made it and answers `Ss leftSs()`, `Ss rightSs()` and `@Nullable ElementRange overlapping()`, the columns of that range that it touches. `SweepRange` has no `overlapping` method that takes an argument, and `clamp` is private. `LineSelectionHandler.SelectionBand` and `bandWithin` are deleted, `selectSweptColumns` takes the `Band` alone, and `getSelectionBand` answers a `SweepRange.Band`, which `LineRenderer.java:281` and `LineComponent.java:913` read.

- **Ruled out: `overlapping(Band)` on `SweepRange`.** A band that one range made can be passed to
  another, whose columns are then judged against a band clamped to other limits
  (`LineSelectionHandler.java:502-504` takes the range and the band separately). Both production uses
  make the band and ask for the columns from the same fresh range (`:111-118`, `:349-353`).
- **Evidence.** `overlapping(double leftSs, double rightSs)` requires *rightSs must not be less than
  leftSs* (`SweepRange.java:114-117`). `SelectionBand` is a record whose canonical constructor accepts
  two ends in either order, clamped or not (`LineSelectionHandler.java:94-105`). One caller of
  `overlapping` (`LineSelectionHandler.java:504`), one of `spanning` (`:493`).
- **Ruled out: `overlapping(double, double)` that orders its own arguments.** The painted band would
  still be built in `ui` from two `clamp` calls, so *no edge where a drag cannot go*
  (`SweepRange.java:102-105`) stays a convention there.
- **Ruled out: a record.** Its canonical constructor would be as public as the record.

### C4. The last insertion index is a query of `LayoutResult`

- **Structure.** `int lastInsertionIndex()`, package-private, moves from `LayoutHitTester`
  (`layout/LayoutHitTester.java:169-175`) to `LayoutResult`. `isBarBeforeCautionaryAt` (`:164-167`)
  is inlined into it without `index == line.elementCount() - 1`, which is always true: its one caller
  passes that value (`:172-174`). `PreviewPlacement` then holds no `LayoutHitTester` (`:51`, `:60`).
- **Evidence.** It is a function of the line and the cautionary placement of one layout. Readers:
  `LayoutHitTester.java:113`, `PreviewPlacement.java:113`, `:167`, `:176` (text search for
  `lastInsertionIndex\(\)`).
- **Ruled out: stay on `LayoutHitTester`.** `PreviewPlacement` builds a tester of what is under the
  mouse only to ask a fact of the layout.

### C5. The click rectangle of an element is `LayoutResult.elementHitRectSs(StaffElement)`

- **Structure.** The method and `MIN_HIT_SIZE` move to `LayoutResult`, beside `lyricBoxRectSs`, and
  `ElementHitGeometry` is deleted.
- **Evidence.** Its contract is a function of a `LayoutResult` and one of its elements
  (`layout/ElementHitGeometry.java:41-45`), and the class holds nothing else. Readers:
  `HitRegionBuilder.java:84`, `LintMarkGeometry.java:43`,
  `src/test/java/songscribe/e2e/ScoreDriver.java:669`,
  `src/test/java/songscribe/layout/HitRegionBuilderTest.java:130`.
- **Ruled out: a method of `HitRegionBuilder`.** `LintMarkGeometry` outlines a flagged element and
  builds no region.

### C6. `MeasuredLine` is a class that only its factories build

- **Structure.** A final class with a private constructor, the two `from` factories, `columns()`,
  `solve()` and `fits()`. The accessors `line()` and `keys()` go.
- **Evidence.** The canonical constructor accepts any columns and keys for any line; only `from`
  calls it (text search for `new MeasuredLine\(`: `layout/MeasuredLine.java:44`, and an unrelated
  nested record of `ui/component/score/TitleText.java:198`). Outside the record, only `columns()` is
  read (`InsertionPlacement.java:70`, `:100`,
  `src/test/java/songscribe/layout/MeasuredLineTest.java:122`).
- **Ruled out: the record.** A record cannot hide its canonical constructor.

### C7. The gate finds the detached notes itself

**Decision:** `EditFitGate.Edit.detached` is deleted, `ProvisionalStamps.release(Collection)` becomes `releaseDetached()`, which releases each stamp whose `restamp().note().getParentLine() == null`, and `EditFitGate.judge` calls it where it now calls `release` (`layout/EditFitGate.java:118`). The contract of `judge` defines a detached note as *a note on no line*, not as a component of `Edit`.

- **Evidence.** `Edit.of` derives the list by `getParentLine() == null` over the inserted elements
  (`:66`). A projection also holds copies that are on no line and are not inserted
  (`ProjectedLine.write`, which `ProjectedEdit.pairing` uses on the grace note), and a restamp can name
  one (`dom/AccidentalChain.java:277`). `releaseDetached()` releases such a copy. That breaks no
  promise of `judge`: the copy is not a live note, it exists only in the caller's `ProjectedSong`, and
  the state it keeps is the state the edit gives it, which `MeasuredLine.from` requires of any later
  measure of that projection (`layout/MeasuredLine.java:41-43`). The same holds for
  `KeyEditFitCalculator.java:78-79`, which passes `List.of()`. `release` has this one caller (text
  search for `\.release\(`: the others are of other types).
- **Ruled out: the component.** The record accepts a live note in `detached`, and the note then keeps
  its provisional state after `Fits`, against the invariant of `judge` (`EditFitGate.java:103-104`).

### C8. `EditFitGate.Edit` and `judge(Edit, LyricMeasurement)` are package-private

- **Structure.** Both lose `public`. `judge(ProjectedEdit, LyricMeasurement)` stays public.
- **Evidence.** `ide_find_references` on `EditFitGate.Edit`: `EditFitGate`, `KeyEditFitCalculator`
  and `src/test/java/songscribe/layout/EditFitGateTest.java`, all in `songscribe.layout`. A code
  outside the package can now pair a projected song with restamps of another edit.

### C9. The room behind an element is not passed as two `double`s

**Decision:** `PreviewPlacement.centeredInRoomSs(double, double)` (`:193-195`) becomes `centeredBehindSs(ElementColumn previousColumn, double roomEndSs)`, whose room starts at `previousColumn.getXSs() + previousColumn.getElement().getGlyphWidthSs()`, for the callers at `:139` and `:156-158`; the hovered case (`:105-107`) is written as `hoveredXSs + (hovered.getGlyphWidthSs() - element.getGlyphWidthSs()) / 2`.

- **Evidence.** Three callers, all in the class. Both callers that become `centeredBehindSs` fetch the
  column of exactly the element behind the room (`:124-125` with `:139`; `:145-146` with `:156-158`),
  and `ElementColumn.getElement()` answers it.
- **Ruled out: the element beside its column.** The column of one element with another element
  compiles.
- **Ruled out: a record of the start and the end**, which `.claude/rules/java.md` names for adjacent
  parameters. Its constructor takes the same two `double`s in the same swappable order.

### C10. `HitRegionBuilder.addSlides` reads every element

- **Structure.** The index loop over `effectiveElementCount()` (`layout/HitRegionBuilder.java:122-126`)
  becomes `for (var element : line.getElements())` with the same `instanceof NoteElement` test, as
  `addArticulations` has.
- **Evidence.** The bound leaves out only the song's terminal, which is a barline and fails the
  `instanceof` test.

### C11. What stays

- `LayoutHitTester`: the three `hitTest…KeyEdit` nulls and `findElementAtXSs` are lookups that can
  miss. `findInsertionIndex` needs its `lastInsertionIndex == 0` return before it reads element 0.
- `PreviewPlacement`: `@Nullable appended` is a value not yet measured. `effectiveElementCount() > 0`
  (`:74`) is reached by the pointer over the terminal of an otherwise empty line. The branches of
  `besideElementsXSs` and `endOfInsertionRoomXSs` are cases of the line, not guards.
- `LayoutElementMemo`: `@Nullable measured` is an empty memo.
- `SweepRange`: the nulls of `from` (nothing to sweep) and `overlapping` (nothing touched). The left
  limit stays left of the right limit because the line width and the terminal are right of the
  header; no check is added.
- `HitRegionBuilder`: the null lyric box, placeholder, slide layout, attribution and song tempo mark
  are marks that a line need not have.
- `MeasuredLine.fits` keeps `columns.isEmpty()` for an empty line. `solve` keeps its precondition:
  `InsertionPlacement` measures a line that holds the inserted element, and `fits` checks first.
- *The line holds the elements that the layout lays out* (`LayoutHitTester`, `PreviewPlacement`) is
  carried by no type. Its owner is `LineComponent`, which drops the layout on a change.
- `PreviewSlot.OnElement(int)` and `Beside(int)` keep public constructors:
  `PreviewElementManager.java:450` builds `Beside` for grace mode.
