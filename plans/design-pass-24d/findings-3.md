# Design pass 24d, step 3 — unrepresentable states and placement

- **Guards retired: 1**, a `@Nullable` (item 1).
- **Types introduced to carry an invariant: 0.**

Paths with no directory are in `src/main/java/songscribe/ui/action/`. `MusicEditOperations.java` is in `ui/`,
`ScoreViewController.java` in `ui/component/`, `OpNames.java` and `UndoHistory.java` in `undo/`.

## Decisions

None. No item below has two sound structures that each have a real con.

## Confirmations

**Decision:** confirmed as written.

### 1. The beam edit and the tie edit name their own undo step

**Structure.** `OpNames` gets `toggleBeamName()` and `toggleTieName()`. Every bracket of
`MusicEditOperations.toggleBeaming`, `toggleBeamWithPredecessor` and `applyTieToggle` opens with that name.
`ToggleNotationAction` loses the field `undoOpName`, the `undoOpName` component of `Behavior` with its Javadoc, the
override of `getUndoOpName`, and its `@Nullable` import. `ScoreViewController.editLastInsertion` loses its
`targetAction` parameter and calls `operation.apply(insertion)` with no pending name.
`UndoHistory.withPendingOpNameResult` then has no caller but `withPendingOpName`: its body moves into that method,
which returns nothing, and it is deleted. `Behavior.operation` stays a `Consumer<? super ToggleNotationAction>`,
because glissando and fall go through `ScoreViewController` for the lyric measurement.

**Evidence.** Two of the four commands of `ToggleNotationAction` already name their own bracket
(`MusicEditOperations.applySlides`, with `OpNames.removeSlideName` and `addSlideName`), which is the only reason for
the `@Nullable` (`ToggleNotationAction.java:122-130`). `ide_find_references` on `editLastInsertion` answers the four
`toggle…` methods at `ScoreViewController.java:209-232`. The glissando and fall callers pass an action only to read a
null name from it, and the beam and tie callers pass one to borrow its name (`ScoreViewController.java:198-199`).
`ide_find_references` on `UndoHistory.withPendingOpNameResult` answers `editLastInsertion` and `withPendingOpName`.

**Ruled out.** The `@Nullable` stays. The action and the key path then share a name only because
`editLastInsertion` is handed the right constant of `Actions`, and a fifth command can name its step in either place
or in neither.

### 2. The tuplet edit names its own undo step

**Structure.** `OpNames` gets `addTupletName(TupletGrade)`, the switch of `TupletAction.baseAddKey`, and
`changeTupletGradeName()`. `MusicEditOperations.placeTuplet` opens its bracket with `changeTupletGradeName()` when
`replaced` is not null, and with `addTupletName(grade)` otherwise. `TupletAction` loses `getUndoOpName` and
`baseAddKey`.

**Evidence.** One fact is decided twice. `MusicEditOperations.makeTuplet` decides from `TupletOverlap` whether the
edit changes the number of a tuplet or makes one, and `TupletAction.java:83-90` decides it again from
`tupletMenuState().checkedGrade()`, to name the step. `ide_find_references` on `makeTuplet`, production scope, answers
`ScoreViewController.makeTuplet` only, which no key path reaches. The pattern is `addHairpinToSelection`, which names
its bracket from the answer it acts on.

**Ruled out.** `baseAddKey` moves to `OpNames` and the action goes on choosing between add and change. The two
decisions then stay, and a change to the cases of `makeTuplet` can leave the step with the wrong name.

### 3. `TupletAction.getName` stays on the action

**Structure.** No change.

**Evidence.** It is the label of the command, read once, by the constructor (`TupletAction.java:42`).
`ide_search_text` for `ACTION_TUPLET_TRIPLET` answers that switch only.

**Ruled out.** A name key on `TupletGrade`. A type of `dom/` would then hold the text of a menu command.

### 4. `InsertLineAction` takes its name from its placement

**Structure.** The constructor takes `(MainFrame, LinePlacement)`. A `private static` switch on the placement gives
the name, as `getActionCommand` and `getAcceleratorModifiers` do for the command and the keystroke. The three
factories pass only the placement.

**Evidence.** `InsertLineAction.java:37-61`: each factory passes a name and a placement, and nothing stops a pair
such as the label "before" with `INSERT_AFTER`. The command and the keystroke are already functions of the placement.

**Ruled out.** The name, command and keystroke move onto `LinePlacement`. It is also the argument of
`ScoreViewController.insertLine`, and would then hold the text and keystroke of a menu command.

### 5. Defect: `EditLyricAction` throws the wrong error for an unexpected null

**Structure.** `EditLyricAction.performAction` keeps its null check, which does `throw RuntimeError.exit(…)` with the
same message.

**Evidence.** `guides/conventions/null-handling.md:23-24` requires `RuntimeError.exit` when something is unexpectedly
null. `EditLyricAction.java:70-73` throws `IllegalStateException`. No production caller reaches it:
`ide_find_references` on `Actions.EDIT_LYRIC_ACTION` answers a toolbar button and a menu item, which Swing does not
fire while disabled, and the six callers of `UIAction.perform`, which runs a disabled action, name mode actions and
application menu actions only. The check stays because `getSelectedSyllableHolder` is `@Nullable`.

### What stays

- **The focus guard of `ScoreFocusedAction.performAction`.** The menu and the accelerators reach it while another
  component holds focus.
- **`SelectionCoordinator.getSelectedSyllableHolder` stays `@Nullable`**, a lookup that can miss: a selection need
  not be one element with a syllable holder.
- **`TupletMenuState.checkedGrade` stays `@Nullable`**: a selection need not be exactly a tuplet.
- **`UIAction.getUndoOpName` stays `@Nullable`**: an action that names no step answers null.
- **`TupletPopupButton.tripletAction` keeps its `orElseThrow`.** `Actions.TUPLET_ACTIONS` is built from
  `TupletGrade.values()`, so it cannot fail, and a stream lookup has no total form. A lookup by grade on `Actions`
  would hold the same check.
- **`TupletAction` and `TupletMenuItems` go on asking `tupletMenuState()` for each action.**
  `SelectionCoordinator.tupletMenuState` answers from `tupletMenuStateCache`, keyed by the range.
