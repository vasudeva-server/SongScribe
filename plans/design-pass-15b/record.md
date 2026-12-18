# Design Pass — `undo`

Run by `/design-pass 15b` — register row `15b`, *Undo*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/undo/` (`UndoHistory.java`, `OpNames.java`,
`package-info.java`), `src/main/java/songscribe/message/notification/UndoStateDidChangeNotification.java`,
`src/main/java/songscribe/message/notification/DocumentWasSavedNotification.java`. Tests:
`src/test/java/songscribe/undo/` (`UndoHistoryTest.java`, `OpNamesTest.java`, `SongUndo.java`).
The two notifications have no test class.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Undo history and its labels*: `UndoHistory`, `OpNames`, `UndoStateDidChangeNotification`, `DocumentWasSavedNotification`; tests `UndoHistoryTest`, `OpNamesTest`, `SongUndo`. No order to decide. No unowned state: `UndoHistory` owns the modified state and is the only poster of both notifications; the label rule's split is claimed above. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- **Undo replays one switch, and a `Mutation` states its own inverse.**
  `Mutation.inverse()` (`message/mutation/Mutation.java`) answers the records that take the song
  back; `dom/MutationReplayer` replays the inverses of a batch in reverse order through the redo
  arms, and there is no `applyUndo`. A new `Mutation` record implements `inverse()`, and compiles
  only after `UndoHistory.precedenceOf` (`undo/UndoHistory.java:306`) and `UndoHistory.opName`
  (`:331`) classify it: neither has a `default` arm. `opName` gives each `DocumentMutation` record
  its own label, so a new document record needs a label string there. `AccidentalRestamp` has the
  lowest `LabelPrecedence` (`ACCIDENTAL_RESTAMP`, `:299`) because a restamp never leads an undo
  step: it follows the recorded change that caused the chain walk. A pass that changes how
  `UndoHistory` labels a step keeps that order, or states why the restamp may lead one. Both label
  tables (`precedenceOf` and `opName`) are parallel switches over `Mutation`; placement of those
  switches on the mutation type is a step 3 question for 15b.
- **`undo/UndoHistoryTest` was changed by pass 13 and is untriaged.**
- **`undo/UndoHistory` reads the edit notifications as pass 14b left them.**
  `SongWasEditedNotification(DeliveredEdit, ChangeReport, @Nullable String opName)`
  (`message/notification/SongWasEditedNotification.java:40`) takes its song and its batch from the
  edit (`dom/DeliveredEdit.java`), so a handler never pairs an edit with a song of another edit.
  `UndoHistory.songWasEdited` (`undo/UndoHistory.java:146`) is its handler, and
  `UndoHistory.resolveOpName` (`:168-176`) owns what a missing `opName` becomes, because
  `pendingOpName` is `UndoHistory` state; `opName` stays `@Nullable`, the one honest partial there.
  `EditWasReplayedNotification(Song, MutationBatch)` is one type for undo and for redo and has no
  handler in `undo`: its only handler is `ui/component/ReportPanel`. A direction on it is state with
  no reader, so pass 15b adds one only with a reader. `UndoHistory.dominantMutation`
  (`undo/UndoHistory.java:319`) reads `MutationBatch.first()` and `mutations()`
  (`message/mutation/MutationBatch.java:53`, `:49`); a batch is never empty, so `first()` is total,
  and the one place that builds a batch is `dom/EditSession` through `MutationBatch.of`, which
  answers `null` for an empty list. The label ranking in `precedenceOf` (`:306`) stays in `undo`: a
  `dominant()` on the batch would have no domain meaning without the labels.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 3.** The label rule has two halves. Callers pass `OpNames.*Label` into `song.edit`,
  and `UndoHistory.opName` and `precedenceOf` are the fallback. `OpNames` has callers outside the
  target: `SlideOperations`, `PreviewElementInserter`, `ScoreViewController` and `LyricEditor`.
- **→ Step 3.** The form of the invariant "every step is an edit of its document's song"
  (findings-2 C2): the history holds its `Song` and takes only that song's edits, or edits reach it
  without the bus. `ReportPanel` is the only other handler of `SongWasEditedNotification`.
- **→ Step 3.** After `redoStack.clear()` or an eviction drops the clean step, `cleanPosition`
  stays `After(droppedStep)`, a second spelling of `Unreachable`.
- **→ Step 3.** The form of the step-name type of findings-2 D1, if chosen: the only raw factory
  takes a `Strings` key. `UIAction.undoOpNameKey`/`getUndoOpName` and the `TupletAction` and
  `ElementTypeAction` overrides are its producers outside the target.
- **→ Step 3.** In `withPendingOpName`, an inner `null` replaces the outer name instead of
  inheriting it (`UndoHistory.java:232-233`), the opposite of the nesting default in `design.md`.
  Change it, or step 4 states it.
- **→ Step 3.** Whether `SongDocument.markSavedTo`, not `UndoHistory.markSaved`, posts the save
  message: a save also changes the file, which `SongDocument.java:112-113` sets.
- **→ Step 3.** The C2 hazard of findings-2: at `ScoreView.java:339` the new history subscribes
  before `setDocument` runs `cancelPendingEntry` on the old song (`:742-746`); it is safe today
  only because that cancel records nothing.
- **→ Step 4.** The "dispose before the next edit" clause on `UndoHistory` and at
  `SongDocument.java:43-44` falls away if findings-2 C2 is built. The Javadoc of
  `UndoStateDidChangeNotification` lists the other messages a reader must handle, and changes with
  findings-2 D2.
- **→ Step 4.** The Javadoc of `OpNames.deleteLabel` narrates `deleteKey` and the folding mechanism.
- **→ Step 5.** `SongUndo` builds a second `UndoHistory` on the global bus.
  `UndoHistoryTest.nameCases` pins the name-from-changes rule through the history, and moves with
  findings-2 C1. A deleted `removeAccidentalLabel` needs no `OpNamesTest` change.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
