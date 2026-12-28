# Design Pass 25q — Step 3 Findings: Unrepresentable States and Placement

Paths are relative to `src/main/java/songscribe/`.

**Guards retired: 4** (C1, C2, C3, C4), no `@Nullable` among them. **Types introduced: 0.**

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. A defect: a drag that deletes a grace note sounds the wrong element or throws

**Decision:** As *Structure* below states, except that the handler answers the note and not an index.
`NoteDragHandler.getDragElementIndex` becomes `@Nullable NoteElement getDragNote()`, null when no
drag is open. `LineComponent.pressHitIndex` becomes `@Nullable NoteElement pressHitNote`, set from it
at the release, before `end()` commits. `editLyricOnDoubleClickedElement` takes its index from
`line.getElementIndex(pressHitNote)` when `pressHitNote != null && line.contains(pressHitNote)`, and
otherwise from `elementIndexOf(clickHit, line)`; the `contains` test is needed because the commit can
delete the dragged grace note, and `getElementIndex` throws for an element that is not on the line.
The `selectElementAtIndex` call of the `KEPT_RANGE` branch takes `line.getElementIndex(grab.note())`.

**Structure.** `Grab` holds the grabbed `NoteElement` in place of `elementIndex`. `Drag.finish` plays
`grab.note()`. The two places that need an index ask the line for it while the note is still on it:
`getDragElementIndex`, and the `selectElementAtIndex` call of the branch that commits nothing. The
field `Drag.line` is deleted.

**Evidence.** `Drag.finish` commits and then plays `line.noteAt(grab.elementIndex())`
(`ui/component/score/NoteDragHandler.java:132`–`:136`). The commit runs the modification rules as
the edit closes (`dom/EditSession.java:150`), and `SamePitchRule.deleteSamePitchGraceNotes` deletes
a paired grace note that sounds the pitch of its host. So a drag of the host onto the pitch of its
grace note shifts the host from index `i` to `i - 1`. `noteAt(i)` (`dom/StaffElementRun`, `noteAt`)
then answers the element after the host: the app sounds another note, throws
`IllegalStateException` on an element that is not a note, or reads past the end of the line when
the host is last. A dragged grace note that the commit deletes still has its pitch, which is the
pitch of its host, so `NoteFeedback.play` of the held note sounds the same as today.

**Ruled out:** keep the index and read the note before the commit. The con: `Grab` still names the
grabbed note by a position that the drag's own commit changes, and `noteAt` still tests at run time
what `handlePress` proved.

### C2. A press converts its hit to the note once

**Structure.** `handlePress` declines unless the hit matches
`HitTarget.Element(var element)` with `element instanceof NoteElement note`, and takes the index from
`line.getElementIndex(note)`. `LineComponent.elementIndexOf` becomes private.

**Evidence.** `ui/component/score/NoteDragHandler.java:178`–`:186` turns the hit into a nullable
index, tests it for null, and turns the index back into an element. `HitTarget.Element` holds the
element. `ide_find_references` on `LineComponent#elementIndexOf` answers this call and
`LineComponent.java:531`.

**Ruled out:** keep the round trip. The con: a null test and a second lookup for a value that the
hit already holds.

### C3. `handleDrag` answers whether a drag took the event

**Structure.** `NoteDragHandler.handleDrag` returns a `boolean`, false when no drag is open, as
`handlePress` does. `LineComponent` writes `if (noteDragHandler.handleDrag(e)) { return; }` and does
not ask `isDragActive()` there.

**Evidence.** `ui/component/score/LineComponent.java:406`–`:408` asks `isDragActive()`, and
`handleDrag` (`NoteDragHandler.java:219`–`:223`) tests `drag != null` again. It has that one caller.
`isDragActive` keeps its other caller, `ScoreView.isDraggingNotes`.

**Ruled out:** delete the test inside `handleDrag`. The con: `drag` is `@Nullable`, so the method
would need an assertion that throws, to rely on a test its caller made.

### C4. The type test in `endIfReleaseWasLost` is deleted

**Structure.** `var mouseEvent = (MouseEvent) event;`, with no `instanceof` branch.

**Evidence.** `NoteDragHandler.java:225`–`:228`. The listener is registered only with
`MOUSE_EVENT_MASK | MOUSE_MOTION_EVENT_MASK` (`:213`–`:214`), and AWT delivers only `MouseEvent`s
for those masks. `lostReleaseListener` has no other use.

**Ruled out:** keep the test. The con: it is a guard that no caller can reach.

### C5. The arrow-key pitch move takes a `Direction`

**Structure.** `ScoreViewController.shiftSelectionPitch(Direction)` and
`MusicEditOperations.shiftPitch(Direction)`, which passes `direction.ySign()` to `moveBy`. Up and
Down pass `Direction.UP` and `Direction.DOWN`. `RAISE_PITCH_DELTA_SP` and `LOWER_PITCH_DELTA_SP`
are deleted.

**Evidence.** The only values are -1 and 1 (`ui/component/ScoreInputHandler.java`,
`KeyAction`), passed by the two calls that `ide_find_references` on `shiftSelectionPitch` answers.
`dom/Direction.ySign()` is the sign of a step up or down in staff positions.

**Ruled out:** an `int`, with which a distance of zero or of many positions compiles for a command
that moves one position up or down. A new enum would be a second `Direction`.

### C6. What stays: `moveBy(int)` limits the distance itself and answers a `boolean`

**Structure.** `ProvisionalPitchShift.moveBy` stays as built: `clamp` private, the parameter an
`int`, the result whether the notes moved.

**Evidence.** The drag's distance is any count of half spaces
(`Staff.ssToHalfSpaces`, `NoteDragHandler.java:108`), which no closed type holds. Both callers
branch on the result (`NoteDragHandler.java:108`, `ui/MusicEditOperations.java:107`).

**Ruled out:** a `void` `moveBy` with a query of the distance. The con: each caller then keeps the
earlier distance to compare.

### C7. What stays: the empty-selection guard and the precondition of `ProvisionalPitchShift.of`

**Structure.** `if (notes.isEmpty()) return;` stays in `shiftPitch`, and `of` keeps a non-empty list
as a precondition.

**Evidence.** `ui/MusicEditOperations.java:99`–`:105`: a selected range can hold only barlines or
rests that are not notes, and `notesIn` (`dom/Line.java`) then answers an empty list. The other
caller's list holds the pressed note (`NoteDragHandler.java:208`).

**Ruled out:** `of` accepts an empty list. The con: a shift with no note has no song
(`dom/ProvisionalPitchShift.java:68`) and no limit (`:71`–`:81`), so both become special cases.

### C8. What stays: the other guards of the move

- `!shift.moveBy(...)` in `shiftPitch`: at the limit of the staff the notes do not move. Without it,
  the note would sound.
- `!shift.moveBy(...)` in `Drag.follow`: most mouse events do not change the distance.
- `limitedDelta == appliedDelta` in `moveBy` answers that result.
- `appliedDelta == 0` in `commit`: a drag out and back calls `commit`.
- `drag == null` in `end`: `LineComponent.released` calls it after every press, and
  `ScoreView.finishPendingEntry` with no drag open.
- `!isInSelectMode()`, `isShiftDown()` and the hit test of `handlePress`: the user produces each.
- `range != null` in `handlePress`: a press with no range selected.
- `refusesEditDuringPlayback()` in `shiftSelectionPitch`: an arrow key during playback.
- `requireSelectedRange()` in `shiftPitch`: the precondition check of the class, which throws.

### C9. What stays: the `@Nullable`s

**Decision:** as written below, with `NoteDragHandler.drag` and `getDragNote` (C1) in the first entry.

Each is honestly partial.

- `NoteDragHandler.drag` and `getDragElementIndex`: usually no drag is open.
- The `hitTarget` parameter of `handlePress`: a press can hit nothing.
- The result of `LineComponent.elementIndexOf`: a click can be on something that is no element.

### C10. What stays: `Drag.pressScreenYViewPx` is an `int`

**Structure.** No change.

**Evidence.** It is private, written once and read once, in the subtraction that `ViewPx` then
wraps (`NoteDragHandler.java:89`, `:102`–`:105`).

**Ruled out:** store a `ViewPx`. The con: `ViewPx` is a distance (`dom/ViewPx.java:4`), and this is a
position on the screen.
