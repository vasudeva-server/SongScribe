# Design Pass 25q — Step 2 Findings: Class Design

Paths are relative to `src/main/java/songscribe/`.

## Decisions

### D1. Where the arrow-key pitch move lives

**Decision:** none of A, B, C: an instance edit of `MusicEditOperations`, the owner of the edits over
the selection (`ui/MusicEditOperations.java:58`–`:61`). `MusicEditOperations.shiftPitch(<distance>)`,
its parameter type settled by step 3, takes the range from `requireSelectedRange()` (`:71`) and holds
the body of `PitchShifter.shiftPitch`: the notes of the range, the `ProvisionalPitchShift`, the move,
the commit, then `NoteFeedback.SELECTED.play` of the first note, which stays in the body because it
must follow the commit. `ScoreViewController.shiftSelectionPitch(<distance>)` forwards to
`operations.shiftPitch`, as `toggleGlissando` does, after the playback test of C8.
`handleSelectionArrow` calls `callback.getController().shiftSelectionPitch(...)` for Up and Down,
where it has already tested for a selected range (`ui/component/ScoreInputHandler.java:278`).
`PitchShifter` is deleted. The guards for a range with no note and for a zero distance are step 3's.

`PitchShifter` (`ui/component/score/PitchShifter.java:34`) is a final class with a private
constructor and one static method, `shiftPitch(Line, ElementRange, int)` (`:42`). It models no
concept: the pitch move itself is `dom/ProvisionalPitchShift`, and what `shiftPitch` adds is what one
command needs around it — it does nothing for a range that holds no note (`:45`), it plays no sound
when the notes are already at the limit of the staff (`:52`), and it plays the first note after the
commit (`:61`). `ide_find_references` on `PitchShifter#shiftPitch` answers two production calls,
both in `ScoreInputHandler.KeyAction.handleSelectionArrow`
(`ui/component/ScoreInputHandler.java:303`, `:304`), and no test.

Every structure below gives the user of the app the same result.

- **A. `PitchShifter` stays.**
  - Pro: the two UI entries to a pitch move, the drag and the arrow key, stand beside each other in
    `ui/component/score`.
  - Con: it is the static holder that *Extraction* in `~/.claude/guides/design.md` rules out, for
    an operation that is caller-defined: its contract cannot be stated without the selection and
    the feedback sound of the one command that calls it.
- **B. A private method of `ScoreInputHandler.KeyAction`**, `shiftSelectionPitch(Line,
  ElementRange, int)`, with the body of `shiftPitch`. `PitchShifter` is deleted.
  - Pro: the command and its only caller are one place, beside `moveSelection` (`:314`), which is
    the same kind of member for the Left and Right keys.
  - Con: `KeyAction` then holds the only edit of the song that a score key makes itself. Every
    other one goes through `callback.getController()` to `ScoreViewController`
    (`ui/component/ScoreInputHandler.java:166`–`:172`, `:219`).
- **C. A method of `ScoreViewController`**, `shiftSelectionPitch(int deltaSp)`, which reads the
  selected element range from the selection coordinator itself. `handleSelectionArrow` calls
  `callback.getController().shiftSelectionPitch(...)`. `PitchShifter` is deleted.
  - Pro: `ScoreViewController` already holds the edits that a key on the score starts
    (`toggleBeamWithPrevious`, `ui/component/ScoreViewController.java:196`;
    `toggleFallOnLastInsertion`, `:218`), so the arrow-key move is found where the others are.
  - Con: `handleSelectionArrow` already holds the range (`:299`–`:300`), and the method reads it a
    second time from the coordinator. With the range as a parameter instead, the con is that the
    controller method takes a `Line` and an `ElementRange` that only a selection supplies.

Lean: C, because the type that owns the score's edit commands exists, and B and A each leave one
edit command outside it.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `ProvisionalPitchShift` owns the limit of a move

**Structure.** The invariant "a move never puts a note beyond `StaffPosition.MIN` or
`StaffPosition.MAX`" belongs to `ProvisionalPitchShift`. No caller limits a distance before it
passes it. Step 3 decides the form.

**Evidence.** Today the invariant is a precondition that the type does not check:
`dom/ProvisionalPitchShift.java:93` says of `moveBy`'s `delta` "already limited by `clamp`", and
`moveBy` (`:95`) builds `new StaffPosition(start + delta)`, which throws outside the range.
`ide_find_references` on `ProvisionalPitchShift#clamp` and on `#moveBy` answers the same two
production callers for each, and each one writes the same pair of calls:
`ui/component/score/NoteDragHandler.java:120` then `:127`, and
`ui/component/score/PitchShifter.java:50` then `:56`.

**Ruled out:** the callers keep the pair. The con: the sequence is duplicated at both call sites,
and a third caller that omits `clamp` compiles and throws at the first move past the staff.

### C2. `ProvisionalPitchShift` owns how far the group stands from its start

**Structure.** The distance that the notes have moved is state of `ProvisionalPitchShift` alone,
and whether a move changed it is a question that the shift answers. `Drag` holds no staff position.
Its fields `originalStaffPositionSp` and `reachedStaffPositionSp` are deleted; `moved` stays,
because it records that the notes left their places at some time in the drag, which the present
distance does not show (a drag out and back). Step 3 decides the form of the answer.

**Evidence.** `ProvisionalPitchShift.appliedDelta` (`dom/ProvisionalPitchShift.java:44`, written
at `:96`) is the distance. In `Drag`, `reachedStaffPositionSp`
(`ui/component/score/NoteDragHandler.java:86`) is always `originalStaffPositionSp + ` that same
distance (`:121`, `:128`), and its only reader is the test at `:123`, which is therefore "the
limited distance equals the distance already applied". `originalStaffPositionSp` (`:71`, `:94`) has
no other reader than `:95` and `:121`.

**Ruled out:** `Drag` keeps its own copy. The con: two fields in two types hold one fact, and
`Drag.follow` must keep them in step at each move (`:127`–`:128`).

### C3. `Drag` holds one list of the line components that a move changes

**Structure.** `Drag` holds `lineComponents`: `shift.lines()` mapped through
`ScoreView.requireLineComponent`, the line of the grabbed note included. `invalidateLines`
invalidates each. The field `foreignLineComponents`, the identity filter and its
`//noinspection ObjectEquality` are deleted.

**Evidence.** `ui/component/score/NoteDragHandler.java:101`–`:104` removes the grabbed line from
`shift.lines()`, and `:139`–`:143` adds it again by hand. The shift always holds the grabbed line:
`handlePress` makes it from `line.notesIn(dragRange)` (`:227`), `dragRange` holds the pressed note
(`:217`, `:221`), and `ProvisionalPitchShift.of` records each note with its own line
(`dom/ProvisionalPitchShift.java:55`). `ide_find_references` on `ProvisionalPitchShift#lines`
answers this one production caller.

**Ruled out:** the split into the grabbed line and the others. The con: a special case with an
identity comparison, for a line that the general case already holds.

### C4. The drag does not take down or restore the note-entry preview

**Structure.** `PreviewElementManager.clearPreviewElement()` in `handlePress`
(`ui/component/score/NoteDragHandler.java:235`) and
`PreviewElementManager.restorePreviewElement(...)` in `end` (`:277`) are deleted.

**Evidence.** A drag opens only in SELECT mode (`:188`; `ScoreView.isInSelectMode` is
`getMode() == Mode.SELECT`), and the mode cannot change while it is open:
`ide_find_references` on `ScoreViewController#setMode` answers one production caller,
`ui/action/ModeAction.java:69`, a `UIAction`, and `UIAction.actionPerformed` refuses every action
during a drag (`ui/action/UIAction.java:491`).

- `restorePreviewElement` calls `placeUnderPointer`, which returns `OverlayUpdate.NONE` unless
  `shouldHandlePreviewElement` holds, and that requires `Mode.EDIT`
  (`PreviewElementManager.shouldHandlePreviewElement`). `updateOverlays(NONE)` does nothing.
- In SELECT mode there is nothing to take down. `PreviewElementManager.modeDidChange` calls
  `setPreviewElement(null)` for every mode but EDIT, which runs `takeDown`: `hover` is null and the
  preview is not visible. `hover` becomes non-null only in `placeAtMouse`, after
  `shouldHandlePreviewElement` holds. So `clearPreviewElement` finds `hover == null`, repaints no
  line, changes no visibility, and tells overlays that are already hidden to hide
  (`RecordedInkOverlay.previewDidChange(null)`).
- The move itself re-places the preview where one can show: the commit posts
  `SongDidChangeNotification`, and `PreviewElementManager.songDidChange` runs
  `reanchorPreviewElement`.

**Ruled out:** the calls stay. The con: they state that a drag and the preview interact, and no
state can reach either call in which it changes anything.

### C5. What stays: the types of the drag, and no abstraction over the two gestures

**Decision:** confirmed; after D1 the second caller of `ProvisionalPitchShift` is
`MusicEditOperations.shiftPitch`, not `PitchShifter`.

**Structure.** `NoteDragHandler`, `Drag`, `Grab` and `PressSelection` stay as they are, each one
concept: the owner of the at-most-one open drag (pass 23h, in the record's *Findings claimed*), one
drag from its press to its end, what the press took hold of, and what the press did to the
selection. The drag and the arrow key get no common interface or supertype.

**Evidence.** What the two gestures share is the pitch move, and it already has its one type,
`ProvisionalPitchShift`, with both as its callers (`ui/component/score/NoteDragHandler.java:227`,
`ui/component/score/PitchShifter.java:49`). What differs is everything else: the drag lives across
events and holds a press position and a selection decision; the key makes, moves and commits in one
call. `Grab` is the parameter object that keeps the constructor of `Drag` (`:89`) at three
parameters, and `PressSelection` is an enum where a boolean would select a mode (`:156`).

**Ruled out:** a "pitch gesture" abstraction over both. The con: it would have two implementations
that share no member, since `ProvisionalPitchShift` already holds all that they share.

### C6. What stays: `drag` is `@Nullable`, and so is `getDragElementIndex`

**Structure.** `NoteDragHandler.drag` (`ui/component/score/NoteDragHandler.java:49`) stays
`@Nullable`, and `getDragElementIndex` (`:173`) stays, with its null result.

**Evidence.** Both are honestly partial: at most times no drag is open. `ide_find_references` on
`NoteDragHandler#getDragElementIndex` answers one caller, `LineComponent.released`
(`ui/component/score/LineComponent.java:693`), which keeps the index of the pressed note for the
double click that follows (`:531`); a release with no drag is its ordinary case.

### C7. No dead member

**Evidence.** `ide_find_references` answers at least one production caller for each
non-private member: `NoteDragHandler#isDragActive` (`LineComponent.java:406`,
`ScoreView.java:380`), `#getDragElementIndex` (`LineComponent.java:693`), `#handlePress`
(`LineComponent.java:676`), `#handleDrag` (`LineComponent.java:407`), `#end`
(`LineComponent.java:699`, `ScoreView.java:631`, `NoteDragHandler.java:256`), and
`PitchShifter#shiftPitch` (`ScoreInputHandler.java:303`, `:304`). Each private field of `Drag` is
read in `Drag` or in `NoteDragHandler.end`, except the two that C2 deletes.

### C8. A defect: the arrow keys edit the song during playback

**Decision:** during playback, Up and Down on a selected range change nothing and beep.
`ScoreViewController.shiftSelectionPitch` makes the test, shared with `editLastInsertion`, not a
second copy of it.

**Evidence.** No test of playback stands on the path: `KeyAction.actionPerformed`
(`ui/component/ScoreInputHandler.java:248`–`:281`) and `PitchShifter.shiftPitch` make none,
`ScoreView.processKeyEvent` stops keys for a drag only, and a selection can exist during playback. The
score keeps the keyboard focus, because it binds the keys `WHEN_FOCUSED` and the toolbar buttons are
not focusable (`ui/component/toolbar/Toolbar.java:55`). The app refuses edits during playback on
purpose: commit `75381f22e` (issue 140), the refusal of a press (`LineComponent`, `mousePressed`), and
the beep of the key-bound edits (`ui/component/ScoreViewController.java:174`–`:180`).
