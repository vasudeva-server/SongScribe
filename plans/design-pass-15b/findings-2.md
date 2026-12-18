# Design Pass 15b — Step 2 findings: class design

```
today                                         after (confirmation C1; D1 and D2 open)

UndoHistory                                   UndoHistory
  steps, clean position, pending name           steps, clean position, pending name
  LabelPrecedence, precedenceOf,                resolveOpName: label → pending → OpNames
  dominantMutation, opName, spanOpNameKey
                                              OpNames
OpNames                                         the names callers ask for
  the names callers ask for                     the name of a batch from its changes
```

## Decisions

### D1. Which type owns "the name of an undo step is label text, never a `Strings` key"

**Decision:** D — a value type for the step name in `songscribe.dom`, beside `DeliveredEdit`, whose
one factory takes a `Strings` key and its format arguments (`OpNames.java:80` needs arguments).
`OpNames` stays in `songscribe.undo` as a set of producers that answer the type: its constructor is
private and it holds only statics (`OpNames.java:50`), so it is not a second type for the concept.
`dom` already imports `Strings` (`Song.java:29`, `Tie.java:27`), and no `undo`→`dom` cycle arises.
Every producer takes the type, the ones outside `OpNames` and `UIAction` included:
`SongTempoController.java:57`, `PasteModeManager.java:91`, `ElementTypeAction.java:300-304`, and the
`label()` of the dialog controllers.

The name of a step is a bare `String` from where it is made to where it is shown, and so is the
`Strings` key it is made from. Both kinds meet in the same classes:

- `UIAction.setUndoOpNameKey(@Nullable String)` takes a key (`ui/action/UIAction.java:421`), and
  `UIAction.getUndoOpName()` answers the label (`:428`).
- `Song.edit(@Nullable String label, Runnable)` (`dom/Song.java`), the `label` of `EditSession`
  (`dom/EditSession.java:214`), `SongWasEditedNotification.getOpName()`,
  `UndoHistory.withPendingOpName(@Nullable String, …)` (`undo/UndoHistory.java:221`) and
  `UndoStep.opName` all take the label.
- `OpNames.deleteKey` answers a key and `OpNames.deleteLabel` a label, as do
  `UndoHistory.spanOpNameKey` and `UndoHistory.opName`.

`song.edit(Strings.ACTION_EDIT_OP_PASTE, body)` compiles, and the Edit menu then shows the raw key
after "Undo". No type carries the difference. The owner is named here; step 3 gives it its form.

- **A. A value type for the step name, in `songscribe.undo`, and `OpNames` dissolves into it.** The
  statics of `OpNames` become its factories, and its one other factory takes a `Strings` key, so a
  name cannot be made from text that is not a key. `Song.edit`, `EditSession`,
  `SongWasEditedNotification`, `UIAction` and `UndoHistory` take the type.
  - Pro: one type is the concept "name of a step", where today it is a `String` plus a class of
    statics.
  - Con: `songscribe.dom` (`Song.edit`, `EditSession`) and `SongWasEditedNotification` then import
    `songscribe.undo`, and `songscribe.undo` imports `songscribe.dom` (`DeliveredEdit`,
    `UndoHistory.java`). No type of `dom` imports `undo` today: `ide_find_references` on
    `songscribe.undo.OpNames` and on `songscribe.undo.UndoHistory`, scope
    `project_production_files`, answer only `ui/…` files and one Javadoc link in
    `UndoStateDidChangeNotification`.
- **B. The same value type, in `songscribe.dom` beside `DeliveredEdit`.** `Song.edit` already
  states the concept there (its `label` is "the name of the undo step").
  - Pro: no package cycle; `undo` and `ui` already import `dom`.
  - Con: the factories that `OpNames` holds either move into `dom`, which puts the wording of the
    Edit menu for slides, ties and attachments in the model package, or stay in `undo` as a second
    type for the one concept.
- **C. No type; the name stays a `String`.**
  - Con: the transposition above stays writable at `Song.edit` (callers in `ScoreViewController`,
    `SlideOperations`, `PreviewElementInserter`, `LyricEditor`) and at
    `UndoHistory.withPendingOpName`.

**Decision:**

### D2. Which message says "the modified state of the document changed"

**Decision:** A — an abstract supertype of the two messages, which `MainFrame` and
`RevertToSavedAction` each handle once, at the default priority. The `MEDIUM` of
`RevertToSavedAction.documentWasSaved` orders against nothing: the only other handler of a save is
`MainFrame.documentWasSaved` at the default (`MainFrame.java:878`), and neither reads what the
other sets. The same reaction already runs at the default at `RevertToSavedAction.java:65`. B is
ruled out by a con the item did not state: a save also changes the file, which
`MainFrame.getDisplayName` reads and `SongDocument.java:112-113` sets before the post, so one
message named for the steps would also carry "the file changed".

`UndoHistory.isModified()` changes at an edit, an undo, a redo and a save. `UndoHistory` posts
`UndoStateDidChangeNotification` for the first three (`undo/UndoHistory.java:161`, `:206`) and
`DocumentWasSavedNotification` for the save (`:261`). Each reader of `isModified()` handles both
with one reaction:

- `MainFrame.documentWasSaved` and `MainFrame.undoStateDidChange` both call `updateTitle()`
  (`ui/component/MainFrame.java:879-886`).
- `RevertToSavedAction.documentWasSaved` and `.undoStateDidChange` both call
  `updateEnabledState()` (`ui/action/RevertToSavedAction.java:60-68`).

`DocumentWasSavedNotification` has no other handler: `ide_find_references` on the class answers
these two handlers and the post in `UndoHistory.markSaved`. The Javadoc of
`UndoStateDidChangeNotification` exists to tell a reader of `isModified()` which other messages it
must also handle. `UndoRedoAction` handles `UndoStateDidChangeNotification` alone
(`ui/action/UndoRedoAction.java`), because a save changes no step.

- **A. An abstract supertype of the two messages, for "the modified state may have changed".**
  `MainFrame` and `RevertToSavedAction` handle the supertype once, as *Handlers* in
  `guides/conventions/messages.md` states; `UndoRedoAction` keeps the subtype.
  - Con: `RevertToSavedAction.documentWasSaved` runs at `HandlerPriority.MEDIUM` and
    `.undoStateDidChange` at the default (`RevertToSavedAction.java:60`, `:65`). One handler has one
    priority, so the build must first establish which other handler of a save the `MEDIUM` orders
    against; it is not in the target.
- **B. `DocumentWasSavedNotification` dissolves; `markSaved` posts the one notification of the
  history**, renamed for what it then means (the steps or the clean position changed).
  - Pro: one message for one owner's state; a reader of `isModified()` subscribes once.
  - Con: `UndoRedoAction` then refreshes its label on a save, where nothing it shows changed. The
    priority question of A applies here too.
- **C. Both messages stay as they are.**
  - Con: a new reader of `isModified()` that handles only `UndoStateDidChangeNotification` shows a
    stale answer after a save, and nothing fails.

**Decision:**

## Confirmations

**Decision:** Confirmed as written, except C1 and C2, which carry their own line.

### C1. `UndoHistory` is two concepts: the name of a batch from its changes leaves it

**Decision:** Confirmed. The members are at `UndoHistory.java:297-365`, and their one caller is
`resolveOpName` at `:175`. Under D1 the entry that names a batch joins `OpNames` and answers the
type of D1.

- **Structure.** `LabelPrecedence`, `precedenceOf`, `dominantMutation`, `opName(Mutation)` and
  `spanOpNameKey` (`undo/UndoHistory.java:296-365`) leave `UndoHistory` and join the type that
  names an edit — `OpNames`, or the type of D1 — behind one entry that takes a `MutationBatch`.
  `UndoHistory.resolveOpName` keeps the order (the edit's label, else the pending name, else the
  name from the changes), because `pendingOpName` is its state.
- **Evidence.** None of the five members reads a field of `UndoHistory`: all are `static`, and
  their one caller is `resolveOpName` (`:176`). `OpNames` states the concept in its Javadoc ("Names
  an edit for the Edit menu"). `Strings.ACTION_EDIT_OP_DELETE_NOTE` is resolved in both types:
  `OpNames.deleteKey` and `UndoHistory.opName`.
- **What rules out leaving them.** `UndoHistory` then changes for every new `Mutation` record and
  every new `Span` subtype, neither of which touches a stack or the clean position.
- Whether the switches go further, onto `Mutation`, is the step 3 item in the record.

### C2. `UndoHistory` owns "every step of a history is an edit of its document's song"

**Decision:** Confirmed, with corrected evidence. A song under load posts nothing
(`Song.java:116-118`), so that case is not one. The real case is `ScoreView.java:339`: the new
history subscribes before `setDocument` runs `cancelPendingEntry` on the old song (`:742-746`), and
it is safe today only because that cancel records nothing (`ProvisionalInsertion.abort`).
`SongDocument.java:70-73` has the song at construction, so a history can hold it.

- **Structure.** The invariant gets an owner: `UndoHistory`, the only holder of steps.
  `SongDocument` has the song at the construction (`ui/component/SongDocument.java:69-73`). Step 3
  decides the form.
- **Evidence.** `UndoHistory.songWasEdited` (`undo/UndoHistory.java:146`) pushes the edit of any
  song; the class holds no `Song`. The class Javadoc and `SongDocument.java:43-44` both state the
  obligation that results ("whoever replaces a history disposes it before the next edit").
  `DeliveredEdit.song()` (`dom/DeliveredEdit.java`) gives each step its song, and `undo()` replays
  on that song, whichever document the history belongs to.
- **What rules out the lifecycle rule as the carrier.** A second live history takes the same step:
  `SongUndo` (`src/test/java/songscribe/undo/SongUndo.java`) builds a history on the same bus, and
  a song under load is a second `Song` (`dom/Song.java:121`) while the document it replaces may
  still be subscribed.

### C3. Dead member: `OpNames.removeAccidentalLabel`

- **Structure.** Delete `OpNames.removeAccidentalLabel()` (`undo/OpNames.java:164`), and
  `Strings.ACTION_EDIT_OP_REMOVE_ACCIDENTAL` with its text if the deletion leaves it unread.
- **Evidence.** `ide_find_references`, `songscribe.undo.OpNames#removeAccidentalLabel`, scope
  `project_files`: 0 usages, production and test. The reference to the `Strings` key was not
  queried.

### C4. What stays: `UndoStep`, `CleanPosition`, and one path for undo and redo

- `UndoStep(DeliveredEdit, String)` and the sealed `CleanPosition` (`BeforeEveryStep`, `After`,
  `Unreachable`) each hold one concept, and every `switch` over `CleanPosition` is exhaustive
  (`UndoHistory.java:153-157`, `:243-247`).
- Undo and redo differ only in the stack and the replay call, and `replayTop` takes both
  (`:187-207`). No direction type is added: nothing in the target reads a direction.

### C5. What stays: the pending name is scoped state of `UndoHistory`

- **Structure.** `pendingOpName` stays `@Nullable` on `UndoHistory`, set only inside
  `withPendingOpName` and `withPendingOpNameResult`, which restore it in a `finally`.
- **Evidence.** Both have a production caller: `UIAction.actionPerformed`
  (`ui/action/UIAction.java:434`) and `ScoreViewController.editLastInsertion`
  (`ui/component/ScoreViewController.java:238`).
- **Why not a parameter.** `UIAction.actionPerformed` wraps the `performAction` of every action,
  and the edits are made any number of calls below it; the *Reach* test of `design.md` does not
  hold. The lifetime is a stack, and the value belongs to one history, not to the process.
- `null` is honest: an action with no name of its own lets the step take the name of its changes.

### C6. What stays: the two notifications carry no document and no state

- **Structure.** `UndoStateDidChangeNotification` and `DocumentWasSavedNotification` stay empty
  messages, whichever of them D2 keeps.
- **Evidence.** Every handler reads the one history of the window: `MainFrame.updateTitle`
  (`MainFrame.java:854`), `RevertToSavedAction.enableFromOwnRule` (`RevertToSavedAction.java:54`),
  `UndoAction` and `RedoAction` through `getScoreView().getUndoHistory()`.
- **What rules out a payload.** A copied `isModified` or label in the message is a second holder of
  state that `UndoHistory` answers.

### C7. No other dead member in the target

- `ide_find_references` on `ScoreView.getUndoHistory` and `SongDocument.getUndoHistory`, scope
  `project_production_files`, answers production calls of `undo`, `redo`, `canUndo`, `canRedo`,
  `undoLabel`, `redoLabel`, `isModified`, `withPendingOpName` and `withPendingOpNameResult`;
  `markSaved` is called at `SongDocument.java:114`, and `dispose` at `:83`.
- `ide_find_references` on `songscribe.undo.OpNames`, scope `project_production_files`, answers a
  production call of each of its other fourteen public methods.
