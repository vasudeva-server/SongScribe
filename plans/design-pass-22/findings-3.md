# Design Pass 22 — Step 3: Unrepresentable states and placement

**Guards retired: 15**, 5 of them `@Nullable`: C1 (3 `@Nullable`, 1 guard), C6 (1), C8 (1 `@Nullable`,
1 guard), C9 (1), C11 (1), C12 (1), C14 (1 `@Nullable`, 1 guard), C15 (1), C17 (1), C18 (1).

**Types introduced to carry an invariant: 1**, `GraceModeManager.DragOutcome` (C9).

Paths are under `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

## Decisions

### D1. The element that the toolbar selection describes is built in `EditModeManager`

**Decision:** Structure A. `ui/action/NoteEntrySelection` is a final class with a private constructor,
the statics `newElement()`, `newElement(ElementType)`, `decorate(StaffElement)` and
`clearNoteDecorations()`, and a private `selectedNoteDecorations(Dots)`. The default-type and
rest-mode tests move with them. `Actions.resetToDefaults`, `GraceModeManager.enterGraceNote`,
`ScoreViewController` (`:151`, `:164`, `:171`) and `EditModeManager.renewPreviewElement` call it. The
"must stay in sync" Javadoc is deleted, not moved.

`EditModeManager.makePreviewElement` (both, `ui/edit/EditModeManager.java:147`, `:164`), `decorate`
(`:182`) and `selectedNoteDecorations` (`:194`) read no field of `EditModeManager`, only the
toggles of `ui/action/Actions`. `Actions.clearNoteDecorations` (`ui/action/Actions.java:381-389`)
clears the same toggles, and its Javadoc says that it must stay in sync with `decorate`. The callers
of the first three are `ui/component/ScoreViewController.java:151`, `:164`, `:171` and
`renewPreviewElement` (`:256`).

- **Structure A — a type for the selection that note entry reads.** A new final class
  `ui/action/NoteEntrySelection` with static `newElement()`, `newElement(ElementType)`,
  `decorate(StaffElement)` and `clearNoteDecorations()`. All four leave `EditModeManager` and
  `Actions`. The action constants stay in `Actions`.
  - Pro: the set of toggles that is read and the set that is cleared stand in one file, which holds
    nothing else.
  - Con: No real downside found.
- **Structure B — the three operations move onto `Actions`**, beside `clearNoteDecorations`.
  - Pro: the toggles and their readers are in one class.
  - Con: `Actions`, which registers the actions of the application, then also builds document
    elements.
- **Structure C — they stay.**
  - Con: a toggle added to `selectedNoteDecorations` and not to `clearNoteDecorations`, in another
    package, puts the decoration of the grace note on its host
    (`ui/edit/GraceModeManager.java:483-488` states that case).

Leaning to A.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `PreviewElementDidChangeNotification` carries one value: the element to describe, or null

**Decision:** one field `@Nullable StaffElement positionedElement`, one constructor, one getter. Only
`previewElementDidMove()` posts an element, and only when the preview is visible.
`setPreviewElement` posts null. `setPreviewElementVisible` posts null when the preview becomes
hidden, and posts nothing when it becomes visible. There is no method that computes the described
element from the visibility: a visible preview is not always positioned.

`message/notification/PreviewElementDidChangeNotification.java` carries `@Nullable previewElement`
and `@Nullable line`. Its one reader, `ui/component/StatusBar.java:112-129`, shows content only when
both are present, and reads nothing of the line. So the posts of `setPreviewElementVisible`
(`ui/edit/EditModeManager.java:109`) and `setPreviewElement` (`:121`), which give no line, always
clear the bar.

Structure: one field `@Nullable StaffElement positionedElement`, one constructor, one getter; null
means that no positioned element is described. `setPreviewElement` posts null, and
`setPreviewElementVisible` posts null only on the change to hidden: the bar is already empty while the
preview is hidden. `previewElementDidMove()` takes no line, and posts the preview element when it is
visible; its test `previewElement != null` goes, because a null element is the message "nothing".
`StatusBar.setContent` takes the one value. The app acts as it does today.

Ruled out — keeping the line: no reader uses it, and a post with an element and no line says
"nothing" in a second way.

### C2. Defect: a change of a dot, accidental or articulation empties the status bar

**Decision:** the fix below. `PreviewElementManager.previewElementDidChange` is deleted and
`previewElementTypeDidChange` takes its name. `PreviewOverlayRegistry.previewDidChange` stays, and the
Javadoc of `previewTypeDidChange`, which contrasts it with `previewDidChange` as the call for a change
of decorations, is rewritten.

`ScoreViewController.updatePreviewDecorations` (`ui/component/ScoreViewController.java:167-181`)
calls `EditModeManager.setPreviewElement`, which posts no line, so the bar is cleared. It then calls
`PreviewElementManager.previewElementDidChange()` (`:262`), which records the overlay again and does
not move the preview, so nothing posts the element with its line. With the pointer on a line, a dot
toggled from the keyboard leaves the preview shown and the bar empty until the pointer reaches
another staff position or index (`PreviewElementManager.trackMouse` returns early for an equal
hover). A change of duration does not do this, because it restores the preview.

Fix: after `decorate`, `updatePreviewDecorations` calls `score.setPreviewElement(previewElement)`,
which restores the preview and so posts it. `PreviewElementManager.previewElementDidChange` then has
no caller (query: `ide_find_references` on it shows this one call and one `{@link}`); delete it, and
rename `previewElementTypeDidChange` to `previewElementDidChange`.

Ruled out — `EditModeManager` keeping the line that it last posted: it is a second copy of the hover
that `PreviewElementManager` holds.

### C3. `ScoreView.replacePreviewElement` moves into `EditModeManager.setPreviewElement`

`ui/component/ScoreView.java:429-435` reads and writes no state of `ScoreView`. Its callers are
`ScoreView.setPreviewElement` (`:415`) and `EditModeManager.renewPreviewElement`
(`ui/edit/EditModeManager.java:262`). The holder of the preview element owns the rule that a new
preview note keeps the staff position of the one that it replaces.

Structure: `EditModeManager.setPreviewElement(element)` applies the staff position of the current
preview note to `element`, then stores and posts. `ScoreView.replacePreviewElement` is deleted, and
its two callers call `setPreviewElement`. Its contract (the preview is not placed) moves with it.

Ruled out — a raw setter beside a replacing one: the only other callers pass null
(`PreviewElementManager.java:119`) or the current element itself (C2), for which keeping the
position changes nothing.

### C4. `ScoreView.cancelWaitingElement` moves to `EditModeManager`

`ui/component/ScoreView.java:655-658` is static, and cancels the two modes that `EditModeManager`
holds. It becomes `EditModeManager.cancelWaitingElement()`.

### C5. Playing the placed note leaves `renewPreviewElement`

`renewPreviewElement` (`ui/edit/EditModeManager.java:244-268`) renews the preview and also plays the
placed note. Structure: a private `playPlacedNote(StaffElement)` holds the preference test and the
`NotePreview`, and `elementWasPlaced` and `elementWasPlacedProvisionally` each call it after
`renewPreviewElement`, which takes no argument that it does not use for the preview.

### C6. Dead: the guard of `renewPreviewElement`

`ui/edit/EditModeManager.java:247` returns when there is no preview element. Every placement starts
from a preview element: the callers of `elementWasPlaced` and `elementWasPlacedProvisionally` are
`AcceptedInsertion.land` and `landProvisionally` and two sites of `PreviewElementInserter` (query:
`ide_find_references` on `EditModeManager`), all behind `PreviewElementInserter.resolveClick`, which
returns for a null preview (`ui/component/score/PreviewElementInserter.java:77`), or behind
`GraceModeManager.placeHost` (C11). Delete it, and read the element through
`Objects.requireNonNull`.

### C7. `InsertionPointModeDidChangeNotification` carries no payload

One reader takes the state from the message (`ui/component/score/PreviewElementManager.java:250`),
the other from the mode (`ui/action/UIAction.java:627`). Both posts follow the write of `pending`
(`ui/edit/InsertionPointMode.java:165-166`, `:237-238`), and delivery is synchronous
(`message/MessageCenter.java:50-58`), so the mode answers what the message says. Delete the field,
the parameter and `isActive()`; `PreviewElementManager` asks
`EditModeManager.getInsertionPointMode().isInProgress()`, as it does at `:665`.

Ruled out — keeping the field: the fact then has two sources, and `GraceModeStateDidChangeNotification`
has none.

### C8. The press point and time are components of `ButtonHeld`

**Decision:** a private `record Press(Point screenPoint, long when)`, made from the `MouseEvent` by a
constructor or factory, with `boolean isHeldForDrag(MouseEvent)` and
`boolean isWithinClickSlop(MouseEvent)` (the `dx`/`dy` test of `releaseHeldButton`). The record is
`ButtonHeld(ProvisionalInsertion insertion, LineComponent component, Press press, DragOutcome outcome)`,
with `outcome` from C9. `releaseHeldButton` and `dragFromGraceNote` ask `held.press()`.
`.claude/rules/java.md` requires the parameter object, because `ButtonHeld` would have five components.

`mouseDownPoint` and `mouseDownTime` (`ui/edit/GraceModeManager.java:183-186`) are written at
`:505-506`, after `ButtonHeld` is made. Structure: `ButtonHeld` has the components `Point pressPoint`
and `long pressTime`, filled in `enterGraceNote` from its `MouseEvent`; `isHeldForDrag` takes the
`ButtonHeld`. The `@Nullable`, the guard at `:346` and two lines of `resetState` go.

Ruled out — mutable phase classes: each phase stays a record, and a change of state replaces
`activeGrace`.

### C9. The pending outcome of the drag is one sealed value in `ButtonHeld`

**Decision:** the structure below. `Connect(NoteElement host)` is made only where the next element is a
`NoteElement` whose type is a pitched note, and `joinToNextNote` takes the `Connect` and pairs with its
host. `ButtonHeld` has `withOutcome(DragOutcome)`; `dragFromGraceNote` replaces `activeGrace` and
repaints only when the value differs. `isPendingCancel`, `isPendingConnect` and `hasPendingConnect`
test `activeGrace instanceof ButtonHeld`.

`pendingCancel` and `pendingConnect` (`:190-192`) are exclusive (`:403-405`). Structure:
`sealed interface DragOutcome` with `Undecided`, `Cancel` and `Connect(NoteElement host)`, a
component of `ButtonHeld`. `dragFromGraceNote` replaces `activeGrace` when the value changes, and
repaints then. `Connect` is made only for a next element that is a pitched note, and it holds that
note, so the guard of `joinToNextNote` (`:546-550`) goes, with `hasEligibleHostNote` folded into the
making of the value. `isPendingCancel`, `isPendingConnect` and `hasPendingConnect` answer from a
`ButtonHeld` alone, which retires `isGraceNote`.

This also ends a defect: a button held for a drag and released within the click slop goes to
`enterGraceNoteInsert` (`:356-358`) with whatever flag the last drag event set. The flag stays while
the grace note awaits its host, so the renderer goes on drawing the pending outcome.

Ruled out — a three-value enum: `joinToNextNote` then tests the next element again.

### C10. `AwaitingHost` holds whether a press has followed

**Decision:** one record `AwaitingHost` with the boolean component, which its
`AwaitingHost(ButtonHeld)` constructor makes false.

`pressedWhileAwaitingHost` (`:188`) is a component of `AwaitingHost`; `mousePressed` (`:286-289`)
replaces `activeGrace` with the pressed value, which keeps the same `HostPlace`.

Ruled out — keeping the field: `enterGraceNoteInsert` and `resetState` must then clear it by hand.

### C11. Dead: the note test of `placeHost`

`ui/edit/GraceModeManager.java:563-566` aborts when the preview element is not a `NoteElement`.
Grace entry starts only with a grace note preview (`:300`), then selects a quarter note (`:492`).
While it is in progress, only an action with `ENABLED_IN_GRACE_MODE` is on: the plain durations are,
and the rest, barline, breath mark, key change and mode actions are not (query:
`ide_find_references` on `UIAction.Flag#ENABLED_IN_GRACE_MODE`). The grace action is off in rest mode
(`ui/action/ElementTypeAction.java:73`). Replace the guard with a cast of the required preview
element.

### C12. Dead: the Escape test of `keyPressed`

`ui/edit/GraceModeManager.java:446-450` has one caller, `ui/component/ScoreInputHandler.java:121-123`,
inside its Escape branch. Delete `keyPressed`; the caller calls `cancel()`.

### C13. The tracked target belongs to the pending placement

`InsertionPointMode.target` (`ui/edit/InsertionPointMode.java:125-126`) is non-null only while
`pending` is, by the convention that `exit` calls `clearTarget`. Structure: `PendingPlacement`
becomes a private final class with the three final fields and a `@Nullable Target target`.
`clearTarget` clears the target of the placement that it is given, and the marker. The identity test
of `place` (`:294`) stands.

Ruled out — keeping the field beside `pending`: a target with no client stays writable.

### C14. Dead as a member: `getTargetLineComponent`

It is public, and its one caller is `mouseExited` (`:258`) (query: `ide_find_references`). Delete it;
`mouseExited` compares the line with that of the pending target. Its `@Nullable` goes, and the
`isInProgress()` test beside it, because a target exists only in a pending placement (C13).

### C15. `updateTarget` takes the pending placement

The guard `placement == null` (`:309`) is unreachable: `syncTargetToMouse` runs from `enter` after
`pending` is set (`:165-167`), and `mouseMoved` and `mouseClicked` return first when nothing is
pending (`:248`, `:265`). `updateTarget` takes the placement as a parameter. The test of
`layoutResult` stays.

### C16. `updateTarget` takes the mouse X, not an event

`syncTargetToMouse` (`:218-225`) builds a `MouseEvent` only to call `updateTarget`, which reads
`e.getX()` alone (`:313`). The parameter becomes `ViewPx mouseX`, and the synthetic event goes.

### C17. Dead: the refusal of a second client by `enter`

**Decision:** as below. `enter` states the precondition and gets no throwing check, which would be a
dead guard.

`enter` (`:159-162`) returns false while a placement is pending. Its callers are
`KeyChangeAction.performAction` (`ui/action/KeyChangeAction.java:62`) and
`PasteModeManager.enter`, whose one caller chain is `PasteAction.performOn` (query:
`ide_find_references`). Every `UIAction` is off while a placement is pending
(`ui/action/UIAction.java:622-628`). Neither caller reads the result. `enter` returns nothing, has
the precondition that no placement is pending, and the sentences about a second client leave it and
`PasteModeManager.enter`.

Ruled out — keeping the refusal: no caller can reach it, and it fails in silence.

### C18. Dead: the test before `cancel` in `cancelPlacementAndDeselect`

`ui/component/ScoreView.java:466-470` tests `isInProgress()` before `cancel()`, which does nothing
when nothing is pending (`ui/edit/InsertionPointMode.java:228-234`). Delete the test.

### C19. `Outcome.CANCELLED` goes

`Outcome.Cancelled` is a public record in a public interface, so its constructor cannot be
restricted, and two instances are equal. The constant and the sentence "Use `CANCELLED` rather than
constructing one" (`ui/edit/InsertionPointMode.java:99-105`) state a rule that nothing needs.
`cancel` makes `new Outcome.Cancelled()`, and the class Javadoc names the type.

Ruled out — a one-constant enum: it adds an `INSTANCE` name to say what an empty record says.

### C20. What stays: a position in staff spaces is a `double`

`HostPreview.hostXSs` and `getLockedInsertionXSs` (`ui/edit/GraceModeManager.java:177`, `:228`) keep
`double` and `Double`. Their readers, `ui/component/score/PreviewElementOverlay.java:80` and
`ui/component/score/GraceGlissandoPreviewOverlay.java:62`, pass the value to layout code that takes
`double`, and `HostPreview` has no second `double` to transpose.

Ruled out — `Ss`: it would be wrapped here and unwrapped at both readers.

### C21. What stays in `EditModeManager` and the notification

- `@Nullable INSTANCE` with the exit of `instance()` (`:52-66`): the singleton holds a `ScoreView`.
- `@Nullable previewElement`, its getter, the parameter of `setPreviewElement` and the value of C1:
  there is no preview outside edit mode.
- The early return of `setPreviewElementVisible` (`:104`): the score posts the same visibility on
  many mouse moves.
- The tests of the selected actions and the default type (`:149-184`, `:199-213`), wherever D1 puts
  them: a delete can leave both groups with no selection.

### C22. What stays in `LastInsertion` and `Insertion`

Both `@Nullable` fields and the result of `get()`: a pending and a last insertion are each absent at
times. The test of the parent line (`ui/edit/LastInsertion.java:62`): a rule can delete the placed
element as the edit closes. `Insertion.line()` keeps `requireParentLine`. `PasteModeManager` has no
guard and no `@Nullable`.

### C23. What stays in `InsertionPointMode`

`@Nullable pending` and the target of C13 are states of the interaction. The `isInProgress()` tests of
`mouseMoved` and `mouseClicked` are reached by every event of a line. The test of the component under
the mouse (`:214`), of `layoutResult` (`:309`), of the staff span, `canInsertElementAt`,
`acceptsInsertionIndex`, and of the target in `place` each meet a case that a user produces.
`placement != null` in `cancel` is the idle mode.

### C24. What stays in `GraceModeManager`

- `@Nullable activeGrace`, `getGraceLineComponent`, `hostPreviewOn`, `getHostInsertionPreview`,
  `getLockedInsertionXSs` and `AwaitingHost.hostInsertion`: no entry, or no place for a host.
- `@Nullable column()` and the two thresholds, and `HostPlace.measured`: a line has no layout between
  a change and the next layout (`ui/component/score/LineComponent.java:214-222`); the last is a cache.
- The tests of `pressToPlaceGraceNote` (button, grace preview, hover, insertion slot, room), of
  `accepted == null` in `enterGraceNote` (its `resetState` re-anchors the preview), of the host
  insertion and its fit in `enterGraceNoteInsert`, of the button, the following press and the line in
  `clickToPlaceHost`, of the same pitch, of a null `acceptHost`, and of `Unpaired` in `cancel`.
- The throw of `getHostInsertionIndex` (`:259`): it narrows the sealed phase, and its readers call it
  only for a placeable host.
