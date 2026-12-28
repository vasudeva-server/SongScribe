# Findings of step 3 — states and placement of the line component

Paths are under `src/main/java/songscribe/ui/component/score/` unless they name another directory.

**Guards retired: 7, one of them a `@Nullable`** — the nullable return and three null tests of decision 1;
confirmations 1, 2 and 3 (one each).

**Types introduced to carry an invariant that the code checks at runtime: 0.** `KeyEditTarget` of confirmation 9 holds
the order of three lookups, which no runtime check holds now.

## Decisions

### 1. The layout has a partial read beside the total one

**Decision:** Structure A: delete `LineComponent.getLayoutResult`. `sweepRange` returns
`SweepRange.from(lineComponent.requireLayoutResult())` and stays `@Nullable` only for a line with nothing to sweep.
`shownPreviewOn` reads `requireLayoutResult()` after its other tests and has no layout null test.
`GraceEntry.Unpaired.column()` returns `component().requireLayoutResult().getElementColumn(note())` and stays
`@Nullable`. In the same edit, correct the clauses that become untrue: "when the line has no layout" on
`getSelectionBand` of `LineSelectionHandler` (`:77`) and of `LineComponent` (`:808`), "this component has no layout" on
`sweepRange` (`:372`), "Null when the layout or…" on `column()` (`ui/edit/GraceEntry.java:107`), and "when the layout of
the line or" on `hostPreviewOn`; and drop the name `getLayoutResult` from the *Playback* entry of *Findings claimed* in
`record.md`.

`LineComponent` has `requireLayoutResult` (`LineComponent.java:195`), which lays the line out when it must, and
`getLayoutResult` (`:191`), which answers null when the line is out of date. `ide_find_references` on
`getLayoutResult` answers three callers, and each has a null branch: `LineSelectionHandler.sweepRange`
(`LineSelectionHandler.java:376`), `PreviewElementManager.shownPreviewOn` (`PreviewElementManager.java:341`) and
`GraceEntry.Unpaired.column` (`ui/edit/GraceEntry.java:109`).

**Structure A — delete `getLayoutResult`.** The three callers use `requireLayoutResult`. `sweepRange` stays
`@Nullable` for a line with nothing to sweep, and `column()` stays `@Nullable` for a note that the layout does not
hold.

- Pro: one read of the layout, and a change of the song in the middle of a band drag no longer makes `handleDrag` skip
  the selection (`LineSelectionHandler.java:252`–`:256`).
- Con: a query from a preview or a grace entry can then run a layout, with its one side effect,
  `warnLineOverflows` (`LineComponent.java:226`), outside a paint. The alert is already deferred and shows one time
  for a document.

**Structure B — keep both.**

- Con: three callers handle a state that the sibling method removes, and each handles it by doing nothing, so a
  caller that runs before the next layout fails silently.

Leaning to A: the field is storage of a derivable value, and `requireLayoutResult` is the total query.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. `selectAndPlayElement(StaffElement)` has a dead guard

`LineSelectionHandler.java:340` answers false when the line does not hold the element. `ide_find_references` answers
one caller of this overload, the `Element` arm of `handlePress` (`:165`). Its element comes from
`hitTestViewPoint` on this line, whose registry is made from a layout that every change of the line drops, and nothing
between the hit test (`LineComponent.java:607`) and the switch changes the line. Delete the guard. The method answers
true always, as `selectLyric` and `selectLine` do.

### 2. `lintMarkAt` tests for a null that cannot occur

`LinePointer.java:116` tests `looked == null` after `lookUp`, which always assigns the field (`:82`). Only
`forget` sets the field to null, and `ide_find_references` on it answers one caller, the mouse handler
`LineComponent.exited`, which the post does not reach. `lookUp` returns
the `PointerMark` that it stored, `lintMarkAt` returns `lookUp(pointViewPx).hit()`, and `mouseMoved` ignores the
result.

### 3. The test for no articulations is redundant

`LineRenderer.java:267` tests `!note.getArticulations().isEmpty()`. `ArticulationRenderer.render` loops over the list
(`ui/renderer/ArticulationRenderer.java:52`), and `InLine.decorationLayoutsFor` only returns the layouts of the line
(`ui/renderer/ElementFrame.java:70`). Delete the `isEmpty` test and keep the `instanceof NoteElement` test.

### 4. The line component converts a view point to the layout

**Decision:** `LineComponent` gets private `toSs(int viewPx)`, package-private `double layoutXSs(int xViewPx)`,
package-private `double layoutYSs(int yViewPx)`, and private `Point2D.Double layoutPointSs(Point)`, used only by the hit
test of confirmation 5. No `Point` overload of the X conversion exists. `handlePress` passes `e.getX()` to `layoutXSs`;
`handleDrag` passes the clamped x to `layoutXSs`; `isWithinStaffY` passes `pointViewPx.y` to `layoutYSs`;
`editDoubleClickedKeyChange` and `refusesPreviewAt` pass the `x` of their point to `layoutXSs`;
`PreviewElementManager.placeAt` uses `lineComponent.layoutYSs(pointViewPx.y)`.

`LineComponent` owns the view scale and the middle line, and holds the other direction, `toBoundsViewPx`
(`LineComponent.java:699`). It takes `toSs(int)`, `layoutXSs(Point)`, `layoutYSs` and `layoutPointSs` from
`LineSelectionHandler` (`LineSelectionHandler.java:102`–`:116`), with package-private `layoutXSs(Point)` and
`layoutPointSs(Point)`. The X conversion reads no layout. `PreviewElementManager.placeAt`
(`PreviewElementManager.java:454`–`:459`) uses `lc.layoutPointSs(pointViewPx).y`, and `isWithinStaffY` and `handleDrag`
use the same methods (`handleDrag` converts its clamped x with a `Point`).

A value type of the view scale and the middle line is ruled out: each caller would build it from the component, and a
kept one converts at the old zoom or layout.

### 5. The line component answers its own hit test

`LineComponent` owns `CommittedLayout`, which holds the registry. It gets `@Nullable HitTarget hitTest(Point)`,
package-private, in place of `LineSelectionHandler.hitTestViewPoint` (`LineSelectionHandler.java:93`). The private
`LinePointer.hitTest` (`LinePointer.java:123`) is deleted, and `LinePointer` no longer reaches into the selection
handler. The visibility of `requireHitRegistry` is left to step 5, which the record already holds. To keep the query in
the selection handler is ruled out: it reads nothing of the selection, and two of its callers are not selection.

### 6. The header test leaves the selection handler

**Decision:** delete `isWithinHeaderX` and `isWithinHeaderXSs`; `refusesPreviewAt` states
`requireLayoutResult().staffHeader().containsXSs(layoutXSs(pointViewPx.x))`.

`isWithinHeaderX` and `isWithinHeaderXSs` (`LineSelectionHandler.java:121`, `:352`) read only the layout.
`ide_find_references` answers one caller, `LineComponent.refusesPreviewAt` (`LineComponent.java:339`), which states
`requireLayoutResult().staffHeader().containsXSs(layoutXSs(pointViewPx))`. Delete both.

### 7. Forwards of `LineComponent` with callers that can ask the owner

Delete each, and the caller asks the owner. `ide_find_references` answers the one production caller given.

- `getStaffTopYSs`, `getStaffBottomYSs` (`LineComponent.java:161`, `:165`): `LineRenderer.renderSelectionBand` computes
  both from `lineComponent.getMiddleLine()` and `Staff.STAFF_HALF_SS`.
- `getSelectionBand` (`:811`): `renderSelectionBand` calls `lineComponent.getSelectionHandler().getSelectionBand()`.
- `getLyricMeasurement` (`:722`): `PreviewElementInserter.java:260` asks `getScoreView().getLyricMeasurement()`.
- `isPreviewPlacedHere` (`:302`): `LineSelectionHandler.handleEditModePress` asks
  `getScoreView().getPreviewManager().isPreviewPlacedOn(lineComponent)`.

`buildInvariants` and `getSelectionHandler` stay: the first keeps `LineRenderer` private from two overlays, and the
second gives out an object that two types operate.

### 8. The pending states of a grace note are asked of `GraceEntry`

**Decision:** `GraceEntry` gets `@Nullable NoteElement pendingConnectNoteOn(Line line)`, which answers null unless
`activeGrace` is a `ButtonHeld` whose outcome is `Connect` and whose `line()` is `line`, as `hostPreviewOn` answers null
for another line. `renderPendingConnectGlissando` has one null test, with no `line.contains` test, and draws at
`line.getElementIndex(note)`. `isPendingCancel(StaffElement)` stays a predicate, and `getElementColor` asks it through
`EditModeManager.getGraceEntry()`. Delete `isPendingCancelElement`, `isPendingConnectElement` and `hasPendingConnect` of
`LineComponent`, and `isPendingConnect` and `hasPendingConnect` of `GraceEntry`.

`isPendingCancelElement`, `isPendingConnectElement` and `hasPendingConnect` (`LineComponent.java:734`–`:744`) are
deleted, and `LineRenderer` asks `EditModeManager.getGraceEntry()`. `GraceEntry` replaces `isPendingConnect` and
`hasPendingConnect` (`ui/edit/GraceEntry.java:226`, `:232`), whose only callers are those forwards, with
`@Nullable NoteElement pendingConnectNote()`. `renderPendingConnectGlissando` (`LineRenderer.java:200`) returns when it
is null or `!line.contains(note)`, and otherwise draws at `line.getElementIndex(note)`, with no loop.

To keep the two predicates is ruled out: the renderer searches the line, element by element, for a note that the entry
holds. The new `@Nullable` is an honest absence.

### 9. One lookup answers which key a double-click edits

**Decision:** `KeyEditTarget` is a top-level public sealed interface in `layout`, as `PreviewSlot` is, with records
`LineKey(Line line)` and `MidLine(KeyChangeElement keyChange)`. `@Nullable LayoutHitTester.hitTestKeyEdit(double
mouseXSs)` tries header, mid-line, cautionary in that order, and the three tests become private. The switch of the
component is exhaustive, with no `default`.

`LineComponent.editDoubleClickedKeyChange` (`LineComponent.java:540`) calls `hitTestHeaderKeyEdit`,
`hitTestMidLineKeyEdit` and `hitTestCautionaryKeyEdit` of `LayoutHitTester` in turn (`ide_find_references`: one caller
each). `layout/LayoutHitTester` gets `@Nullable KeyEditTarget hitTestKeyEdit(double mouseXSs)`, with a sealed
`KeyEditTarget` of `LineKey(Line)` and `MidLine(KeyChangeElement)`. The three tests become private, in the same order.
The component switches over the result and opens the dialog.

To leave it is ruled out: which key is at an x is a function of one layout, and the caller must know all three tests
and that two of them lead to the same dialog.

### 10. The layout answers the displacement of a preview

**Decision:** as stated below, and `src/test/java/songscribe/layout/DisplacedLayoutTest.java` loses
`endOfMovableElements` (`:492`–`:496`): `displacementOf` calls `committed.displacementFrom(FIRST_MOVED_INDEX, shiftSs)`,
and `:354` calls `committed.displacementFrom(0, shiftSs)`.

`LineComponent.previewDisplacement` (`LineComponent.java:784`–`:796`) walks the line for the first element that
`LayoutResult.isPinnedAtStaffEnd` names. `LayoutResult` gets `ColumnDisplacement displacementFrom(int fromIndex,
double shiftSs)`, whose run ends at the first pinned element or at the element count, and the component calls it with
the values of the host preview. The layout owns which elements are pinned, and `DisplacedLayoutTest.java:495` states
the same rule a second time.

### 11. The abbreviations `lc` and `me`

The field `lc` of `LineSelectionHandler` and `LineRenderer`, the `lc` parameters of `PreviewElementManager` and of the
other types of the package, and `me` of `SelectionDragTracker.java:39` become `lineComponent` and `mouseEvent`, as
`.claude/rules/java.md` requires.

### 12. The other guards and `@Nullable`s stay

- `committedLayout`, `displacedLayout`, `LinePointer.pointerMark` and the fields of `PointerMark`: stored values that
  are absent until made or after they are dropped.
- `playing`, `getSelectionBand`, `sweepRange`, `SweepRange` tests in `handleDrag` and `hasSweepableColumns`,
  `selectSweptColumns` with no touched column, `editedLyric`, `elementHighlight`, `cautionaryPlacement`,
  `previewDisplacement`, `hostPreviewOn`: honest absences.
- The hit target parameters and results (`hitTest`, `targetAt`, `handleEditModePress`, `handlePress`,
  `editableLyricElement`, `elementIndexOf`, `isLyricOrMissingLyric`, the three double-click methods): a point can be on
  nothing.
- `lintMarkOf`, `markableElementOf`, `lintMarkAt`: a point can be on no mark. `lintMarkOf` and `isHoveredAt` stay two
  switches. One switch over the target would lose the exhaustiveness over `LintMark`, so a new mark kind would never
  show a tooltip and would compile.
- `getToolTipText`, `getToolTipLocation`: Swing reads null as no tooltip.
- The playback tests in `clicked`, `handlePress` and `isSelectionActive`; the in-progress tests in `clicked`,
  `mouseDragged` and `handlePress`; `isPreviewClickTarget`; `line.contains(note)` and the two null tests of
  `editLyricOnDoubleClickedElement`: a user reaches each. A drag can delete its note, and the keyboard can start a
  placement under a held button.
- `handleDrag` with `BandState.None`, and `getRange() != null` with `isShiftDown` in `handleClick`: a drag can follow a
  press that armed no band, and the keyboard can clear the selection or the user can release Shift before the click.
- The change tests of `setPlayingNote` and `setEnteringLyricMark`, and `claimOverflowWarning`: each stops a repeated
  effect.
- `Press` and `LintMarkHit` hold no guard and no `@Nullable`. The `@Nullable Press` of `GraceEntry.mousePressed` and
  the `@Nullable NoteDrag` of `NoteDragHandler.handlePress` mean that the press is for another owner.
- `playSelectionFeedback` stays: it turns an index of the line into the sound, for `handleClick`, `selectAndPlayElement`
  and `NoteDragHandler`.
