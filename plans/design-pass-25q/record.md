# Design Pass — `ui/component/score`: `NoteDragHandler`, `PitchShifter`

Run by `/design-pass 25q` — register row `25q`, *Pitch moves*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/ui/component/score/NoteDragHandler.java`,
`MusicEditOperations.shiftPitch` in `src/main/java/songscribe/ui/MusicEditOperations.java`. Tests:
`src/test/java/songscribe/e2e/PitchMoveSignsTest.java`. No unit test names either type.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 alone. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ⏳ | n/a | — | Result: ten findings, all fixed, none declined, none for the advisor. `ProvisionalPitchShift.commit` answers whether the song kept the move, and both callers play the note only then. The other nine corrected Javadocs, comments, `guides/subsystems/undo.md` and `ProvisionalPitchShiftTest`. The new refusal test and the changed tests of that class compile and did not run yet. |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- Pass 13: the live pitch drag is `dom/ProvisionalPitchShift`. `moveBy` writes staff positions only, so
  no accidental sign changes while the mouse moves, and `commit()` records one undo step across
  every line of the group. `commit()` records nothing and leaves no undo step when the last
  `moveBy` distance is zero, so a caller commits at every release and never tests for movement
  itself. It has no `abort()`, because nothing cancels a drag. It has two callers:
  `NoteDragHandler` holds one from the press to the end of the drag, and
  `MusicEditOperations.shiftPitch` makes, moves and commits one for an arrow key. A
  cancelable drag adds the abort to the type, never a second live-write path in the UI.
  `ProvisionalPitchShift.of` (`dom/ProvisionalPitchShift.java:55`) adds every note tied to a given one, so a
  caller passes `Line.notesIn` (`dom/Line.java:466`) and collects no tied notes itself.
- Pass 23h: the drag of notes has one owner. `ScoreView` holds the only
  `NoteDragHandler` (`ui/component/ScoreView.java:164`), and `NoteDragHandler.end`
  is the one end of a drag. The release calls it, and so does
  `ScoreView.finishPendingEntry` (`:635`). A listener that exists only during a drag calls it when Swing did
  not deliver the release (`NoteDragHandler.handlePress`, `#endIfReleaseWasLost`); no test covers that case, because no gesture
  reaches it. While a drag is open, a command does nothing. Two places keep that rule, and both ask
  `ScoreView.isDraggingNotes` (`:382`): `ScoreView.processKeyEvent` (`:387`) for each key, and
  `UIAction.actionPerformed` (`ui/action/UIAction.java:491`) for each action. Do not add the drag to the
  enabled state of an action, because each press on a note would then make the toolbar flicker. A quit is the
  exception, because the app cannot tell Cmd+Q from a logout: it ends the drag, records the move and asks
  whether to save. *Settled promises* (*Dragging notes*) holds this decision. The register keeps this item
  for rows 25s and 25v.
- `hit/HitTarget` is the one name of a thing on a staff line, for a click and for the selection. Do not add a
  second hierarchy in `ui/selection`. What a press does stays a switch at the consumer, because `hit` imports
  no UI type. The full item is in `plans/design-pass-register/carry-forward.md`, tagged for rows 25s and 25v.
- **→ Step 5.** `e2e/PitchMoveSignsTest` is untriaged. Its subject is the signs after a pitch drag or an
  arrow-key move. That includes the two tests of pass 23h:
  `testACommandDuringADragDoesNothingAndTheDragGoesOn` and
  `testClosingTheWindowDuringADragRecordsTheMoveBeforeItAsksToSave`.

## Findings raised

- **→ Step 3.** The form of C1 and C2 of `findings-2.md`. They are built in this form, which this step
  can change: `ProvisionalPitchShift.moveBy` limits the distance itself and answers whether the notes
  moved from where they stood, and `clamp` is private.
- **→ Step 3.** `NoteDragHandler.handleDrag` tests `drag != null`, and its one caller tests
  `isDragActive()` on the line before (`ui/component/score/LineComponent.java:406`–`:407`). The two
  are one question.
- **→ Step 3.** `NoteDragHandler.handlePress` turns the hit into an index and the index back into an
  element: `LineComponent.elementIndexOf` and then `line.getElement(hitIndex) instanceof NoteElement`,
  where `HitTarget.Element` already holds the element.
- **→ Step 3.** `Drag.pressScreenYViewPx` is a bare `int`, and `Drag.follow` wraps the difference in
  `ViewPx` to convert it.
- **→ Step 3.** The pitch move of an arrow key takes a bare `int` distance. Its only values are
  `RAISE_PITCH_DELTA_SP` and `LOWER_PITCH_DELTA_SP` (`ui/component/ScoreInputHandler.java:232`,
  `:235`).
- **→ Step 3.** The guards that a caller reaches: `notes.isEmpty()` in `MusicEditOperations.shiftPitch`,
  for a selection that holds no note; the `moveBy` that answers false there, which keeps the move silent at the limit of
  the staff; and `drag == null` in `NoteDragHandler.end`, which `LineComponent.released` and
  `ScoreView.finishPendingEntry` call with no drag open.

- **→ Step 4.** The class Javadoc of `dom/Direction` lists the senses of a direction (stem, tie,
  bracket, side of the staff) and must also cover a pitch move (C5 of `findings-3.md`).

## Domain promises decided
