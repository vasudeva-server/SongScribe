# Design Pass 15b — Step 3 findings: unrepresentable states and placement

**Yield.** Guards retired: **3** (C3, C4, C5), and no `@Nullable` among them: all six that
the target holds stay (C10). A fourth guard is retired only if D1 takes B. Types introduced to
carry an invariant the code now checks at runtime: **0** (D1 B would introduce one).

## Decisions

### D1. The form of "every step of a history is an edit of its document's song"

**Decision:** B, with the listener called after the post, not before. `EditSession.deliver` posts
`SongWasEditedNotification`, then hands the edit to the one recorder of its song. A call before
the post breaks the order `ScoreViewController.songDidChange` needs: it runs at `ABOVE_HIGH`
(`ScoreViewController.java:338`) and calls `selectionCoordinator.revalidate`, which no reader of
the range may precede, and the history's `UndoStateDidChangeNotification` reaches
`UIAction.updateEnabledState`, which reads the selection. After the post every reader of the
history refreshes on the history's own notification. No production handler of
`SongDidChangeNotification` edits the song (`ide_find_references`: `ActionReflector:229`,
`TupletAction:106`, `TrillAction:91`, `ScoreViewController:339`, `SelectionCoordinator:625`,
`PreviewElementManager:163`, `EditModeManager:333`, `TupletPopupButton:78`, and the inherited
`UIAction` handlers; none calls an edit), so no step is pushed under the outer one. The recorder
is attached for the life of the song, so `UndoHistory` leaves the bus and is no longer
`Disposable`, and both prose obligations go. `SongWasEditedNotification` loses its `opName`,
whose only reader was `UndoHistory.resolveOpName`. The "two paths" con names no case that breaks.

The history holds no `Song`: `songWasEdited` (`undo/UndoHistory.java:119-136`) pushes the edit of
any song, and `UndoHistory(ChangeReport)` (`:103`) is built by `SongDocument.java:73` and by
`SongUndo.java:53`. A second history is live at the same time at `ScoreView.java:339`: the new
`SongDocument` subscribes its history before `setDocument` runs `cancelPendingEntry` on the old
song (`ScoreView.java:742`), and that is safe only because the cancel records nothing. The
obligation is stated twice as prose ("whoever replaces a history disposes it before the next
edit": `UndoHistory.java:59-60`, `SongDocument.java:43-44`). `ReportPanel.java:187` is the only
other handler of `SongWasEditedNotification` (`ide_find_references`, 23 usages, all test, plan or
the two handlers). The only production `Song` construction outside the loader is
`SongDocument.blank` (`ide_find_references` on `Song#Song(Ss)`: 1 usage).

- **A. The history holds its song and ignores the edits of any other.**
  `UndoHistory(Song, ChangeReport)`; `songWasEdited` returns when `message.getSong() != song`.
  `SongDocument` passes its `song` (`SongDocument.java:73`); `SongUndo` takes a song.
  - Pro: both prose obligations go. At `ScoreView.java:339` the old song's edit goes to the old
    history and the new history ignores it, so the ordering stops mattering. `EditSession` and the
    bus are untouched.
  - Con: a guard stays, with two producers that can reach it: the old song during `setDocument`,
    and a second `SongUndo` on the bus. Its early return drops an edit silently, and nothing
    types it.
- **B. Edits reach the history without the bus.** `dom` declares one listener type that
  `EditSession.deliver` (`dom/EditSession.java:214`) calls before it posts; the history registers
  on its own song in the constructor and unregisters in `dispose()`. The history leaves the bus.
  - Pro: no guard: an edit of another song cannot reach the history, and the call before the post
    replaces the `HandlerPriority.HIGH` ordering at `UndoHistory.java:119` with an order the code
    states. `guides/conventions/messages.md` (*Posting*) says a request to one known receiver is
    a method call, because a bus post with no handler fails silently.
  - Con: one event has two paths (a listener for the history, the bus for `ReportPanel`), and
    `Song` gains registration state and a type for it (the one type this document would
    introduce). `SongUndo` and `UndoHistoryTest` build the history from a `Song`.
- **C. The lifecycle rule stays.** Con: the bullet for `ScoreView.java:339` stays true only
  while `cancelPendingEntry` records nothing; a second history on the bus (`SongUndo`) takes the
  same step.

**Decision:**

### D2. Which type posts the save message

**Decision:** A. B makes `markSaved()` a public way to change `isModified` with no post. A's con is
one constraint comment (`SongDocument.java:112`), which the comment rules allow.

`SongDocument.markSavedTo` (`ui/component/SongDocument.java:111-115`) sets `file`, then calls
`UndoHistory.markSaved` (`undo/UndoHistory.java:230-236`), which moves the clean position and
posts `DocumentWasSavedNotification`. The comment at `SongDocument.java:112` carries the order: the
title and Revert to Saved read the file when the message arrives. `MainFrame.java:878` and
`RevertToSavedAction.java:59` handle `ModifiedStateDidChangeNotification` once. `markSaved` has
one production caller and two test callers (`UndoHistoryTest.java:79`, `:102`).

- **A. `markSaved` keeps posting.**
  - Pro: `ModifiedStateDidChangeNotification`'s Javadoc ("the answer of `isModified` changes only
    with a notification of this type") is true of `UndoHistory` alone: no caller can move the
    position without the post.
  - Con: the order "file before the post" is a comment, and a reorder of the two lines in
    `markSavedTo` shows the old file name in the title after a Save As.
- **B. `markSaved` only moves the position; `markSavedTo` sets the file, then posts.**
  - Pro: the order is the order of the statements, and a message about the file is posted by the
    owner of the file.
  - Con: `isModified()` then changes with no notification when `markSaved` is called alone
    (`UndoHistoryTest.java:79`, `:102` do), so the invariant above moves to `SongDocument` and
    `UndoHistory` no longer keeps it.

**Decision:**

### D3. Which type owns the labels that are a function of one domain value

**Decision:** A, for the reason of C1: the wording of the Edit menu stays out of `dom`. In the same
change, the ternaries over `Slide` and `Hairpin.Kind` (`OpNames.java:148`, `:155`, `:161`) become
exhaustive switches, as `spanLabel` (`:284`) is, so a new constant fails to compile there instead
of taking the wrong label.

`OpNames` is a class of statics. Six of its producers take one value of a `dom` type and answer
its label: `addLabel(ElementType)` (`undo/OpNames.java:131`), `addSlideLabel(Slide)` (`:147`),
`deleteSlideLabel(Slide)` (`:154`), `deleteHairpinLabel(Hairpin)` (`:160`),
`removeArticulationLabel(ArticulationType)` (`:190`), `removeAttachmentLabel(Attachment)` (`:198`).
`dom` types already hold localized text: `ElementType`, `NoteValue`, `Tie`, `ChangeReason` import
`Strings`. `OpNames.deleteLabel(List<ElementType>)` (`:97`), the five zero-argument producers
(`:166-188`) and the name from a batch (C1) have no single value, so they stay in `OpNames` under
either answer.

- **A. They stay in `OpNames`.**
  - Pro: the rule that states the verbs of the Edit menu ("Elements are Deleted; slides, ties,
    beams … are Removed", `OpNames.java:71-72`) has one place, and a producer is found by its
    verb.
  - Con: a label that is a function of one `Slide`, `Hairpin` or `Attachment` sits away from the
    type, which `~/.claude/guides/design.md` (*Extraction*, placement) places on that type.
- **B. Each moves onto its value's type** (`Slide.addLabel()`, `Hairpin.deleteLabel()`,
  `Attachment.removeLabel()` …), and the exhaustive switches over the sealed `Attachment` become
  one method per record.
  - Pro: a new `Slide` constant or `Attachment` record fails to compile at its own type.
  - Con: `OpNames` survives for the producers above, so the 18 verbs are in two kinds of place,
    and the Delete/Remove vocabulary rule no longer has one reader.

**Decision:**

## Confirmations

**Decision:** Confirmed as written, except C2, which carries its own line. C5's guard is
unreachable: production calls `undo()` and `redo()` only at `UndoAction.java:44` and
`RedoAction.java:45`. C7 changes no label the user sees: no production path nests a nameless
inner action inside a named outer one.

### C1. What stays: the label switches over `Mutation` stay in `OpNames`

The step 3 question of *Findings claimed*: `precedenceOf` (`undo/OpNames.java:234`), `changeLabel`
(`:259`) and `dominantMutation` (`:247`) stay, and `Mutation` gains no label method.

- **Evidence.** Both switches are exhaustive with no `default` (`guides/subsystems/undo.md`,
  *Rules*), so a new record already fails to compile at `OpNames`. `message/mutation` imports no
  `Strings` and no `OpName` today (`rg -l songscribe.Strings src/main/java/songscribe/message`:
  no file), and the record files of `message/mutation` hold data and `inverse()` only.
- **Con that rules out a label on each record.** The Edit menu's wording enters the payload
  package; and `precedenceOf` compares records with each other, so one rank per record would
  spread the rule "a restamp never leads" (`LabelPrecedence.ACCIDENTAL_RESTAMP`, `:227`) over
  three files with no place that shows the order. `spanLabel` would be written twice, for
  `SpanAddition` and `SpanRemoval`.

### C2. `UIAction` stores the name as an `OpName`, built when the action is built

**Decision:** Confirmed, and `ElementTypeAction.Entry.undoOpNameKey` (`ElementTypeAction.java:233`)
also becomes a `@Nullable OpName`, as does every constructor parameter that carries the key to
`setUndoOpNameKey`.

- **Structure.** `UIAction.setUndoOpNameKey(@Nullable String)` (`ui/action/UIAction.java:421`)
  becomes `setUndoOpName(@Nullable OpName)`, the field becomes `@Nullable OpName`, and
  `getUndoOpName()` (`:428-430`) returns it. The 13 callers
  (`ide_find_references` on `UIAction#setUndoOpNameKey`) pass `OpName.of(KEY)`:
  `FirstSecondEndingAction.java:41`, `ToggleNotationAction.java:159`, `StemDirectionAction.java:74`,
  `CutAction.java:49`, `TrillAction.java:58`, `InsertLineAction.java:61`, `PasteAction.java:47`,
  `ElementTypeAction.java:239`, `ArticulationAction.java:84`, `DynamicMarkingAction.java:103`,
  `FermataAction.java:48`, `AccidentalAction.java:159`, `DotAction.java:91`.
- **Evidence.** A key is a bare `String` from the setter to `getUndoOpName` and is read only when
  the action runs, so a key that is not one fails (`MissingResourceException`,
  `scripts/templates/Strings.java.template:16`) at the first Undo of that action, not at
  start-up. `TupletAction.java:122` and `ElementTypeAction.java:288` already answer an `OpName`.
- **Con that rules out leaving it.** The one place a key crosses a layer as a `String`, and the
  failure waits for the user.

### C3. Dead guard: `OpNames.addLabel` tests `isGraceNote` and then switches over the same field

- **Structure.** Delete the `if (type.isGraceNote())` (`undo/OpNames.java:132-134`), and give the
  switch its own arm `case GRACE_NOTE -> Strings.ACTION_EDIT_OP_ADD_GRACE_NOTE`. The arm
  `NOTE, GRACE_NOTE -> ADD_NOTE` (`:138`) loses `GRACE_NOTE`.
- **Evidence.** `ElementType.isGraceNote()` is `kind == Kind.GRACE_NOTE` (`dom/ElementType.java`,
  `find_symbol ElementType/isGraceNote`), so the arm at `:138` is unreachable, and the one answer
  it holds (`Add Note`) is the wrong one for a grace note, which the Javadoc at `:122-124` says
  must be `Add Grace Note`. One caller: `PreviewElementInserter.java:144`.
- **Con that rules out leaving it.** An arm whose answer is wrong and that nothing reaches.

### C4. `lyricLabel` takes the typed values, not two strings with `""` for absent

- **Structure.** `OpNames.lyricLabel(String beforeText, String afterText)` (`:208`) becomes
  `lyricLabel(Lyric existing, @Nullable SyllableText after)`: Add when `existing` is not a
  `Lyric.Syllable` and `after` is present; Delete when it is a syllable and `after` is `null`;
  Edit otherwise. The three `isEmpty` tests (`:209`, `:213`) go.
- **Evidence.** The one caller (`ide_find_references`, `OpNames#lyricLabel`:
  `ui/component/LyricEditor.java:823`) builds `""` for a `Lyric.Carrier` and for a `null`
  `SyllableText` (`:819-823`), and `SyllableText` is never blank (`dom/SyllableText.java`,
  `from` answers `null` for blank). The `""` is a sentinel for "absent", and two adjacent
  `String` parameters swap with no compile error: Add and Delete would swap.
- **Con that rules out the strings.** The sentinel and the transposition.

### C5. Dead guard: the empty-stack return in `replayTop`

- **Structure.** Delete `if (step == null) { return; }` (`undo/UndoHistory.java:167-169`) and
  take `source.pop()` after the replay. `undo()` and `redo()` get the precondition `canUndo()`
  and `canRedo()` (step 4 writes it). `UndoHistoryTest.undoEverything` (`:172-176`) loops while
  `canUndo()`.
- **Evidence.** `ide_find_references`, `UndoHistory#undo` and `#redo`, scope
  `project_production_files`: one call each, `UndoAction.java:44` and `RedoAction.java:45`.
  Both actions enable on `canUndo` and `canRedo` (`UndoRedoAction.enableFromOwnRule`, refreshed by
  `UndoStateDidChangeNotification` and `DocumentDidLoadNotification`). `UIAction.perform` (the call
  that skips the enabled state) has six callers (`ActionGroup.java:129`, `CycleModeAction.java:61`,
  `LineComponent.java:752`, `ModeCycleButton.java:59`, `DurationToolbar.java:56`,
  `MainFrame.java:530`), none of which names an undo action. The only caller that reaches the
  empty stack is `UndoHistoryTest.java:174` (200 undos against a depth of 50).
- **Con that rules out leaving it.** An early return that fails silently.

### C6. A clean position that names a dropped step becomes `Unreachable`

- **Structure.** Replace `redoStack.clear()` (`undo/UndoHistory.java:122`) with one private
  method that clears the redo stack and, when `cleanPosition` is `After(step)` and `step` was on
  the redo stack, sets `Unreachable`. The invariant "an `After` names a step that is on a stack"
  then holds.
- **Evidence.** Save at step S (`After(S)`), undo S (S is on the redo stack), make an edit:
  `redoStack.clear()` drops S and `cleanPosition` stays `After(S)`. `isModified` (`:216-222`)
  answers `true` for it exactly as for `Unreachable`, so no answer changes; `After(S)` also keeps
  S, and through it the `DeliveredEdit` and its song session, until the next save. The eviction
  case is handled (`:128-132`), the failed replay sets `Unreachable` (`:188`).
- **Con that rules out leaving it.** Two spellings of one state, and a reference to a step no
  stack holds.

### C7. A nested `withPendingOpName` with no name keeps the outer name

- **Structure.** `withPendingOpNameResult` (`undo/UndoHistory.java:205-214`) sets
  `pendingOpName = opName != null ? opName : priorOpName`. A `null` then means "no name of its
  own", as `design.md` (*Nesting*) states and as the class Javadoc ("whoever opens the outermost
  bracket decides", `:49-50`) says of the step.
- **Evidence.** Two callers (`ide_find_references`, scope `project_production_files`):
  `UIAction.java:434` and `ScoreViewController.java:239`. The nested case is an action that
  performs another action: `UIAction.perform` callers listed in C5, of which `CycleModeAction`
  and `ActionGroup.select` perform mode actions. I did not open the target of each. If one makes
  an edit with a name of its own it keeps it, and one with none takes the outer name where today
  it takes the name of its changes.
- **Con that rules out the current form.** Today an inner `null` erases the outer name for the
  edits of the inner action.

### C8. `ModifiedStateDidChangeNotification` is sealed over its two subtypes, which are final

- **Structure.** `abstract sealed class ModifiedStateDidChangeNotification permits
  UndoStateDidChangeNotification, DocumentWasSavedNotification`; both subtypes `final`.
- **Evidence.** `jet_brains_type_hierarchy` (sub) answers exactly those two, and
  `UndoStateDidChangeNotification` has none. `SongDidChangeNotification`
  (`message/notification/SongDidChangeNotification.java:30`) is the same shape. The handlers
  `MainFrame.java:878` and `RevertToSavedAction.java:59` handle the supertype, so a third subtype
  would reach them with no review.
- **Con that rules out leaving it.** An open subtype set for a supertype whose Javadoc states a
  closed fact (the only messages after which `isModified` changed).

### C9. `OpName` stays a class built from a key

- **Structure.** `OpName` keeps its private constructor and two factories taking a `Strings`
  key (`dom/OpName.java:35-47`). No key type is added.
- **Evidence.** A producer cannot build one from label text silently: `Strings.get` throws on a
  string that is not a key (`Strings.java.template:16`, `ResourceBundle.getString`), and keys
  match `[a-z][a-z0-9]*(\.[a-z][a-z0-9]*)*` (`guides/conventions/strings.md`) so label text is
  never one. After C2 every producer builds the name where it is written: `Song.java:340`,
  `ProvisionalPitchShift.java:118`, `SongSettingsController.java:101`,
  `ScoreViewController.java:629`, `MusicEditOperations.java:285` (key from
  `HairpinResolution.nameKey()`), `PasteModeManager.java:92`, `SongTempoController.java:58`,
  `TupletAction.java:124-127`, `ElementTypeAction.java:302-306`.
- **Con that rules out each alternative.** A `record OpName(String text)` needs a public
  canonical constructor, which takes any text. A key type closes the hole at compile time only by
  retyping the generated `Strings` constants and every `Strings.get` caller of the project, which
  is not this system.

### C10. What stays: every `@Nullable` of the target

- `SongWasEditedNotification.opName` (`message/notification/SongWasEditedNotification.java`),
  the `label` of `EditSession.OpenEdit` (`dom/EditSession.java:65`), and the parameter of
  `Song.edit` and `ModificationSession.edit`: honestly partial. An edit is named by the batch it
  makes, which does not exist when the edit starts, so its author may leave the name to the
  history (`UndoHistory.resolveOpName`, `:142-150`). Production passes `null` at
  `ScoreViewController.java:549` (cut) and `:964` (paste), which take the name of the action.
  `ScoreViewController.deleteSelectedRange`'s and `editSelection`'s `@Nullable OpName` (`:558`,
  `:590`) are the same case.
- `UndoHistory.pendingOpName` and the `opName` parameters of `withPendingOpName` and
  `withPendingOpNameResult` (`:96`, `:195`, `:205`): the scoped state of findings-2 C5.
- `UIAction.getUndoOpName()` and its field (`:428`, C2) and the override
  `ElementTypeAction.java:288`: an action has a name or it has none.
- `OpName.equals(@Nullable Object)` (`dom/OpName.java:54`): the contract of `Object.equals`.

### C11. What stays: the catch in `replayTop`, `UndoStep`, `CleanPosition`, the precondition of `deleteLabel`

- `catch (RuntimeException e)` → `handleReplayFailure` (`undo/UndoHistory.java:176-189`): the
  producer cannot be prevented, because a replay throws when a rule or a record has a defect
  (`DeliveredEdit.undo` states it, `dom/DeliveredEdit.java:55-62`); the handler clears both
  stacks and sets `Unreachable`, so no silent default is returned.
- `UndoStep` (`:73`) and the sealed `CleanPosition` (`:76-87`): closed, and every switch is
  exhaustive (`:128-132`, `:217-221`). `UNDO_STACK_MAX_DEPTH` (`:70`) is a named constant.
- `OpNames.deleteLabel(List)` needs a non-empty list (`:98`, `getFirst()`): its one caller,
  `ScoreViewController.java:656`, names the elements of a selected range. Step 4 states the
  precondition; a non-empty list type for one caller is not added.
- `OpNames.deleteKey` folds `GRACE_NOTE` into `NOTE` (`:112`): reachable, and the Javadoc at
  `:83-85` states it.
