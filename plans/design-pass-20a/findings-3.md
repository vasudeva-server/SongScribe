# Findings — pass 20a, step 3: unrepresentable states and placement

**Guards retired: 7** (one of them a `@Nullable`): C1 (1), C2 (2), C3 (1), C8 (the `@Nullable`),
C10 (1), C11 (1). **Types introduced to carry an invariant: 1**, the `Step` enum of D1.

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

## Decisions

### D1. Which type owns "where a Left or Right arrow lands from the selected elements"

**Decision:** Neither A nor B: the rule goes on `Selection`, in `ui/selection`, and `dom/ElementRangeInLine` gets nothing of the selection. `enum Step { PREVIOUS, NEXT }` is nested in `Selection`, and C5 uses it too. `Selection` gets `@Nullable ElementRangeInLine elementRange()`: a `Range` answers its run (it replaces `toElementRangeInLine()`, or that delegates to it), a `Target` of `HitTarget.StaffLine` answers every effective element of the line, or null when the line has none, and any other `Target` answers null. The coordinator's query (`getSelection()`, renamed by C13) is `selection == null ? null : selection.elementRange()`. "Every effective element of a line, or null" is one `@Nullable` static factory on `ElementRangeInLine` that takes the `Line`, used by `elementRange()` and by `allSelectableElementsOfActiveLine`, which keeps only the test of no active line. `Selection` gets `default @Nullable Range stepped(Step step)`: the one-element `Range` that the arrow lands on, computed from `elementRange()` by the three rules below unchanged (collapse; a single step bounded by 0 and by `max(current, effectiveElementCount() - 1)`; a cross to the nearest element of the adjacent line), or null when `elementRange()` is null or the selection stays. `SelectionCoordinator.moveSelection(Step)` assigns `stepped(step)` when it is not null and returns whether it assigned. `KeyAction` maps `VK_LEFT` and `VK_RIGHT` to a `Step`, calls it, and announces on true. `KeyAction.moveSelection`, `crossToAdjacentLine`, `selectSingle`, `MOVE_LEFT` and `MOVE_RIGHT` are deleted.

`KeyAction.moveSelection` and `crossToAdjacentLine` (`ui/component/ScoreInputHandler.java`)
compute it. It is a function of a run of elements and its song:

- a run of several elements collapses one step in from its trailing edge;
- a single element steps by one, up to the last element before the terminal;
- at the edge of a line it crosses to the nearest element of the adjacent line, and stays when
  that line does not exist or has no element.

The input is an `ElementRangeInLine`, not a `Selection.Range`, because a selected line takes the
arrows too (`SelectionCoordinator.getSelection()`, `:392-399`). The direction is an `int`
(`MOVE_LEFT`, `MOVE_RIGHT`); in either structure it becomes an enum `Step { PREVIOUS, NEXT }`,
which C5 uses too.

**Structure A — `dom/ElementRangeInLine`.** `@Nullable ElementRangeInLine stepped(Step)` returns
the one-element run that the arrow lands on, or null when the selection stays. `KeyAction` passes
it to `selectSingleElement` and announces.

- Pro: the rule is on the type that it is a function of, needs no `ScoreView` to test, and
  `ui/component` holds no index arithmetic.
- Con: `dom` gets an operation whose only reason is an arrow key; the collapse "one step in from
  the trailing edge" is a rule of a keyboard gesture, not of the document.

**Structure B — `SelectionCoordinator.moveSelection(Step)`**, which reads its own selected
elements and assigns the result.

- Pro: the rule of the gesture stays in `ui/selection`, and `KeyAction` makes one call.
- Con: a function of one value sits in the class that holds the state, so it is reachable only
  through a coordinator with a `ScoreView`.

Lean: A, with the enum nested in `ElementRangeInLine`.

### D2. Whether each selecting operation of the coordinator announces the change

**Decision:** Structure A: the caller announces. `moveSelection(Step)` of D1 follows it.

`setSelection` repaints and posts nothing. Each caller then calls `ScoreView.selectionChanged()`:
`ui/component/ScoreView.java:436-439, 482-486`,
`ui/component/score/LineSelectionHandler.java:412, 428, 437, 444`,
`ui/component/ScoreInputHandler.java` (`selectSingle`), `ui/component/ScoreViewController.java:937`.
`revalidate` announces itself (`SelectionCoordinator.java:310-312`).

**Structure A — the caller announces, as now.** The one double post that nothing needs is deleted
by C9.

- Pro: a drag assigns on each mouse move and announces once at the release; an assignment that
  must be silent needs no second method.
- Con: a new caller of a selecting operation that does not call `selectionChanged()` leaves the
  menu states of the old selection, and nothing fails.

**Structure B — each public selecting operation announces**, with a silent sweep operation for the
drag and an announcement at its end.

- Pro: no caller can forget the announcement.
- Con: `ScoreViewController.editSelection` clears through `whenAccepted`
  (`ui/component/ScoreViewController.java:579`), and must stay silent. An announcement there runs
  `ActionReflector.musicSelectionDidChangeSaveRestoreActionStates`
  (`ui/selection/ActionReflector.java:193-208`), which restores the stale enabled states and empties
  the saved map before `endSelectionEdit` calls `restoreSelectedActionStates` (`:592`). So the
  class needs silent twins beside the announcing operations, and a caller can still pick the wrong
  one.

Lean: A.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `Selection.Range` holds an anchor and a focus, not a range and an anchor

**Decision:** As written. The clause on the two boundary predicates is a comment on the two functions, `shiftedByInsertion` and `shiftedByDeletion`, not a part of the Javadoc, and the sentence on the anchor clamp of `splicedFor` (`:117-119`) goes with the guard.

Structure: `record Range(Line line, int anchor, int focus)`. `range()` derives
`ElementRange(min, max)`. The guard "the anchor lies within the range"
(`ui/selection/Selection.java:81-86`) is deleted. `KeyAction.extendSelection` reads `focus()`
where it computes `movingEnd`.

Evidence: the anchor is always an end of the range. The constructing sites give `begin`
(`selectRange`, `SelectionCoordinator.java:194`), 0 of `0..n` (`selectAll`, `:219`), the anchor of
`min(anchor, i)..max(anchor, i)` (`extendSelectionTo`, `:205-208`) and one element (`single`). The
splice keeps it at its end: an insertion maps equal indices equally
(`Selection.java:144-146`), a deletion that covers an anchor at `begin` gives `from` to both, and
one that covers an anchor at `end` gives `from` to the anchor, which the clamp (`:176`) brings to
`from - 1`, the new end. The splice computes `begin` and `end` as now and gives them back to
`anchor` and `focus` in their old order.

Ruled out: `(range, anchor)` with the guard, which can write an anchor inside the range that no
gesture produces.

### C2. The line of a sweep and of an extension is not optional

Structure: `selectRange(Line line, ElementRange range)`; the silent return for no active line
(`SelectionCoordinator.java:187-192`) goes. `extendSelectionTo` takes `requireRange()`; its silent
return (`:198-202`) goes, with the comment at `ui/component/ScoreView.java:483`.
`LineSelectionHandler.selectSweptColumns` calls `activateLine(line)` when the band touches
nothing, and else `selectRange(line, touched)`. `clearActiveSelection()` then has no caller
outside the class (its one is `LineSelectionHandler.java:529`, a no-op after `activateLine`), and
is deleted; `repairSelection` assigns `ActiveLine` itself.

Evidence: a text search of `src/main` for `selectRange` answers one call
(`LineSelectionHandler.java:533`), after `activateLine` (`:524`). `extendSelectionTo` is reached
from `LineSelectionHandler.java:391-395` and `ScoreInputHandler` `extendSelection`, both after a
test of `getRange() != null`.

### C3. The splice backstop is deleted

Structure: the test `range.range().end() >= range.line().elementCount()`
(`SelectionCoordinator.java:353-356`) and the Javadoc sentence that keeps it are deleted.

Evidence: a text search for `elementList.` in `src/main` answers three writers, `Line.java:339,
402, 542`. The two that change the count, `addElement` and `removeRange`, go through
`applyChange`, which records in an edit and in a replay (`dom/EditSession.java`, `applyChange`,
`replay`). A refused edit is reversed whole. The unrecorded uses are `withoutMutationTracking`:
the construction of a song (`dom/Song.java:110`), a load, after which the selection is cleared
(`ScoreView.showDocument`, `:681`), and `ProvisionalInsertion` (`:55, :155`), which removes what
it adds.

Ruled out: keeping it. No caller reaches it, and it would hide a mutation that is not recorded.

### C4. `Selection.Range` keeps the terminal out of a range of several elements

Structure: the compact constructor, when `anchor != focus`, lowers each of the two to
`line.effectiveElementCount() - 1`. `setRange` (`SelectionCoordinator.java:176-185`) is deleted,
and `selectRange`, `extendSelectionTo` and `selectAll` construct the `Range`. The fold of C6
constructs one `Range`, after the last mutation, because a clamp against the final line must not
see the indices between two mutations.

Evidence: `Range` holds the line that the rule is a function of; `spliced`
(`Selection.java:168-177`) constructs past the clamp today. This is the owner that step 2
confirmed.

Ruled out: a constructor that throws, which makes each constructing site clamp; a class with a
factory, which adds nothing that the compact constructor does not give.

### C5. The end that Shift+arrow moves to is a query of `Selection.Range`

**Decision:** As written, with `Step` as `Selection.Step` (D1). `KeyAction` keeps its `range == null` test.

Structure: `@Nullable Integer extensionTarget(Step step)`: the focus moved by one, or null past
either end of the line (`0` and `effectiveElementCount() - 1`, with the asymmetry of today: a
step back is bounded by 0 only, a step forward by the last element only). `KeyAction` passes a
result to `callback.extendSelectionTo`.

Evidence: `KeyAction.extendSelection` computes it from `anchor()`, `range()` and `line()` of the
range and nothing else. Its `range == null` guard stays: a selected line has elements and no
`Range`.

Ruled out: a coordinator operation, since the value is a function of the range alone.

### C6. `Selection` owns what an edit leaves of it

**Decision:** As written, in the form that C4 forces. The `Range` constructor reads `line.effectiveElementCount()`, so the splice of one mutation cannot return a `Range`. The fold runs on a private pair of indices (a private nested record of `anchor` and `focus`, or of `begin` and `end` plus which is the anchor, that holds `afterInsertion`, `afterDeletion` and the empty test), and `after` constructs the one `Range` after the last mutation. The switch over `Mutation` with no `default` arm moves onto that private step unchanged. `Target.after` answers itself when `target.isLiveOn(line)`, else null. `repairSelection` keeps the test of the deleted line first, which also covers `ActiveLine`, and maps null to `ActiveLine(line)`. `after` carries the precondition now on `splicedFor` (`Selection.java:112-115`): the batch does not delete the line of the selection.

Structure: `@Nullable Selection after(MutationBatch batch)` on the sealed interface. `Range` folds
`splicedFor(Mutation)`, which becomes private, over the batch. `Target` returns itself when
`target.isLiveOn(line)`, else null. `repairSelection` keeps the test of the deleted line, then
maps null to `ActiveLine(line)`. `spliceElementRange` is deleted.

Evidence: `SelectionCoordinator.java:325-359` switches on the shape by `instanceof` and folds by
hand. `splicedFor` has that one caller (text search of `src/main` and `src/test`). The switch over
`Mutation` stays without a `default` arm.

Ruled out: `Range.splicedFor(MutationBatch)` alone, which leaves the coordinator choosing by shape;
a deleted-line test inside `after`, since a line with nothing selected needs it too.

### C7. The selected target comes with its line

Structure: `Selection.@Nullable Target getTarget()` beside `getRange()`.
`ScoreViewController.delete()` matches it once, in place of `getSelectedTarget()` paired with
`getActiveLine()` (`ui/component/ScoreViewController.java:626-629, 645-646`). `getSelectedTarget()`
stays for the readers that need no line.

Evidence: step 2 put the line in `Selection.Target`; `delete()` still tests
`targetLine != null` (`:645`), which cannot fail when a target is selected. That null test goes.
It is not in the counts, since it is half of one condition.

Ruled out: `requireNonNull` on `getActiveLine()`, which keeps two reads of one fact.

### C8. One query for "a line is selected"

**Decision:** As written. The callers to change also include `ui/action/DeleteAction.java:77` and `ui/component/ScoreView.java:912`. The Javadoc sentence "Deleting the sole remaining line is allowed" (`SelectionCoordinator.java:361`) is a promise of the delete and not of the query: step 4 places it on the member that deletes the line, or drops it.

Structure: `isLineSelected()` stays. `hasLineSelection()`, `canDeleteLine()` of the coordinator and
of `ScoreView`, and `getSelectedLine()` are deleted. `requireSelectedLine()` matches
`Selection.Target(var line, HitTarget.StaffLine _)` and throws otherwise. `InsertLineAction`,
`UIAction` (`:492, :664`) and `ScoreViewController` (`:647`) ask `isLineSelected()`.

Evidence: the four answer the same question (`SelectionCoordinator.java:237-239, 362-364, 429-449`);
`getSelectedLine()` has callers only in the class (text search of `src/main`). The `@Nullable` of
`getSelectedLine()` goes with it.

Ruled out: keeping `canDeleteLine()` as the name of a permission: it holds no rule beyond the
query.

### C9. A press on a mark clears once

Structure: delete `scoreView.clearSelection()` from `LineSelectionHandler.selectTarget`
(`:435`).

Evidence: `selectTarget` is called only from the switch of `handlePress` (`:301-311`), which runs
after `handlePress` cleared (`:280`). The second clear posts "nothing selected" again. The first
post stays, and `saveActionStates` is a no-op over saved states
(`ui/selection/ActionReflector.java:120-123`), so the menu states end the same.

### C10. The drag tracker does not ask whether there is a drag

Structure: `SelectionDragTracker.endDrag` calls `handleRelease()` with no `isDragging()` test
(`ui/component/score/SelectionDragTracker.java:50`).

Evidence: `handleRelease` (`LineSelectionHandler.java:403-415`) tests `dragging` itself, and its
other act, `bandArmed = false`, is right after any release. `isDragging()` stays for
`LineComponent.java:455`.

### C11. `selectionContent` tests once

Structure: delete `if (!hasActiveSelection())` (`SelectionCoordinator.java:481-483`).

Evidence: it calls `getSelection()` and tests null, which the next two lines do.

### C12. "In select mode" is a question for `ScoreView`

**Decision:** As written, and four more sites that write the condition by hand ask it too. `ui/component/score/NoteDragHandler.java:102`, `ui/component/score/LineSelectionHandler.java:421` and `ui/component/score/PreviewElementManager.java:304` take `ScoreView.isInSelectMode()`. `ui/component/ScoreInputHandler.java:128` takes `isInSelectMode()` declared on `InputHandlerCallback`, which `ScoreView` implements. `getMode()` stays on the callback, since `ScoreInputHandler.java:222` also reads it.

Structure: `ScoreView.isInSelectMode()`; the coordinator's method is deleted.
`ActionReflector` takes the `ScoreView` beside the coordinator. `UIAction.enableInSelectMode`
(`ui/action/UIAction.java:475`), `ScoreView.cancelPlacementAndDeselect` (`:470`) and
`ActionReflector.updateGraceNoteActionEnabled` (`:351`) ask it.

Evidence: `SelectionCoordinator.java:227-229` reads `scoreView.getMode()` and nothing of the
selection.

Ruled out: `getMode() == Mode.SELECT` written at the three sites, which repeats the condition.

### C13. The names say "selected elements", not "selection"

**Decision:** As written. The renamed query of the coordinator delegates to `Selection.elementRange()` (D1). It differs from `getRangeInLine()` of C15 only in that a selected line counts, so the name or the Javadoc null clause of each says so.

Structure: `getSelection()` of the coordinator and of `ScoreView` becomes
`getSelectedElementRange()`, `hasActiveSelection()` becomes `hasSelectedElements()` (in the
coordinator and the private one of `UIAction`), and the locals and parameters of type
`ElementRangeInLine` named `selection` that receive it are renamed to say what they hold,
`SelectionCache.Entry` and `get` among them.

Evidence: the value is an `ElementRangeInLine`, not a `Selection`; with a mark selected it is null
and `hasActiveSelection()` answers false although something is selected.

Ruled out: keeping the names, which give "selection" two meanings in one class.

### C14. Delete asks "is anything selected"

Structure: `boolean hasSelection()` on the coordinator (the state is `Selected`).
`DeleteAction.hasOperand` returns it.

Evidence: its four terms (`ui/action/DeleteAction.java:74-77`) are a lyric target, elements, a
decoration target and a selected line, which together are every `Selected` state: a `Range` has
elements, and every `Target` is a lyric, a decoration or a line.

### C15. One query for the run of the element range

Structure: `@Nullable ElementRangeInLine getRangeInLine()` on the coordinator: the `Range` as a
run, null for a target (a selected line included) and for nothing.
`MusicEditOperations.selectedRange` and `TrillAction.selectedRangeOf` are deleted.

Evidence: the two bodies are the same (`ui/MusicEditOperations.java:68-72`,
`ui/action/TrillAction.java:128-132`).

### C16. A run gives its elements

Structure: `ElementRangeInLine.elements()`, used by `getSelectedElements`,
`SelectionContent.from`, `selectionCanCarryAnnotation` and, through `toElementRangeInLine()`,
`ScoreViewController.delete()`.

Evidence: `line.getElements(range)` over the two halves of one value at
`SelectionCoordinator.java:458, 494, 518` and `ScoreViewController.java:634`.

### C17. "Can take a tempo or beat change" is a question about a run

Structure: `RangeQueries.canChangeTempo(ElementRangeInLine)` and `canChangeBeat`: one element,
and `Line.takesTempoChangeAt` or `takesBeatChangeAt` for it. `MusicEditOperations` asks them on
`getRangeInLine()` (C15), as it asks its other questions. The coordinator's
`canChangeTempo`, `canChangeBeat` and `isSingleElementWhere` are deleted.

Evidence: `SelectionCoordinator.java:366-380` reads the range only; `MusicEditOperations`
(`:453-459`) is the one caller (text search of `src/main`); `RangeQueries` is "what an
`ElementRangeInLine` may become" (`ui/selection/RangeQueries.java:46-52`).

Ruled out: `ElementRangeInLine` itself, which would put two of the run's permissions apart from
the others.

### C18. What stays

- `requireRange`, `requireSelectedLine` and the throw of `selectAll`: each is a checked
  precondition that the state of the coordinator cannot type.
- `repairSelection`'s `line != null && deletes(line)`: no line is a real state.
- `linesDrawingSelection`'s `Stream.ofNullable(note.getParentLine())`: a removed note of a
  selected tie is in no line.
- The empty-splice test of `Selection.Range.spliced`: a deletion can remove the whole range.
- `KeyAction`'s tests of `selection != null`: arrows with nothing selected do nothing.
- `@Nullable` on `getActiveLine`, `getRange`, the private `selection()`, `getSelectedTarget`,
  `getSelectedElementRange`, `allSelectableElementsOfActiveLine`, `getSingleSelectedElement`,
  `Range.singleElement`, the splice results and `SelectionCache.entry`: each is a lookup that can
  miss, or an empty cache.
- `Range` and `ElementRangeInLine` do not type "the indices are on the line": the line is mutable,
  so no value can hold that.
- `SelectionContent` and the two caches stay in the coordinator, and `isApplicableToSelection`
  takes an action, which `dom` cannot.
