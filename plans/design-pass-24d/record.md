# Design Pass — commands on the selection of `ui/action`

Run by `/design-pass 24d` — register row `24d + 24e`, *Commands on the selection*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/ui/action/TrillAction.java`
- `src/main/java/songscribe/ui/action/TupletAction.java`
- `src/main/java/songscribe/ui/action/HairpinAction.java`
- `src/main/java/songscribe/ui/action/FirstSecondEndingAction.java`
- `src/main/java/songscribe/ui/action/StemDirectionAction.java`
- `src/main/java/songscribe/ui/action/ToggleNotationAction.java`
- `src/main/java/songscribe/ui/action/UndoRedoAction.java`
- `src/main/java/songscribe/ui/action/UndoAction.java`
- `src/main/java/songscribe/ui/action/RedoAction.java`
- `src/main/java/songscribe/ui/action/CutAction.java`
- `src/main/java/songscribe/ui/action/CopyAction.java`
- `src/main/java/songscribe/ui/action/PasteAction.java`
- `src/main/java/songscribe/ui/action/DeleteAction.java`
- `src/main/java/songscribe/ui/action/SelectAllElementsAction.java`
- `src/main/java/songscribe/ui/action/DeselectAction.java`
- `src/main/java/songscribe/ui/action/InsertLineAction.java`
- `src/main/java/songscribe/ui/action/EditLyricAction.java`
- `src/main/java/songscribe/ui/action/SelectionMirroredUIAction.java`
- `src/main/java/songscribe/ui/action/ScoreFocusedAction.java`
- `src/main/java/songscribe/ui/action/ScoreFocusedEditAction.java`
- `src/main/java/songscribe/ui/action/RangeEditAction.java`

Tests:

- no unit test class in `src/test/java/songscribe/ui/action/` is named for a type of the target
- the e2e tests that *Findings claimed* names, in `src/test/java/songscribe/e2e/CommandUndoTest.java`,
  `src/test/java/songscribe/e2e/SelectionActionStatesTest.java` and
  `src/test/java/songscribe/e2e/ScoreMarkSelectionTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | For step 8: `SelectionActionStatesTest.testAFallOnALineWithNoRoomForItShowsAnAlertAndAddsNothing` changed and has not run. |
| 6 Coverage and mutation | ✅ | n/a | — | No coverage run: the target has no unit test class, and the script measures unit tests. |
| 7 Review | 🔄 | n/a | — | The review is complete: 10 fixes, no finding declined, no decision of the advisor or the user, and no workaround. Each edit of `MusicEditOperations` names its own undo step; `Actions.tupletAction` finds a tuplet command; `UIAction.showFaceOn` shows an action on a button without its check mark; `UIAction.updateEnabledState` has one list of rules for a selection and one for the next entry. One visible change: when the shown command of the tuplet button changes while its popup is open, the button keeps its pressed look. `MusicEditOperationsTest` has a new test of the fall toggle.<br>For step 8, e2e methods: `SelectionActionStatesTest.testTheFermataIsDisabledInsideANewTripletAndEnabledAgainAfterUndo` and `.testARefusedDotLeavesItsCheckMarkShowingWhatTheSelectedNotesHave` (changed), `CommandUndoTest.testUndoAndRedoOfTheCommandMoveItsCheckMarkOnTheSameSelection` and `ChangeReportTest.testATupletOverTwoTupletsReplacesThemReportsItAndOneUndoRestoresThem` (changed triplet lookup), `MenuButtonTest.testAMenuButtonKeepsItsOwnToolTipWhenItShowsAnotherItem` (affected by `showFaceOn`), `SelectionActionStatesTest.testAnAccidentalIsEnabledForANoteSelectedAfterARest` and `PreviewTest.testADurationARestAndABarlineChosenInTurnShowInTheToolbarAndThePreview` (affected by `updateEnabledState`). |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed. A line number is from the pass that wrote the item.

- The name of an undo step is an `OpName` (`dom/OpName.java`), made only from a `Strings` key. A key is turned into
  an `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that moves
  one of these keeps the type. `UIAction.getUndoOpName` (`ui/action/UIAction.java:479`) answers null, and each action
  that names its undo step overrides it. `UIAction` holds no name and no setter, by a decision of pass 24a, so that
  the name cannot change after construction. The overrides of this row: `CutAction.java:55`,
  `FirstSecondEndingAction.java:45`, `InsertLineAction.java:64`, `PasteAction.java:50`, `StemDirectionAction.java:84`,
  `ToggleNotationAction.java:151`, `TrillAction.java:60` and `TupletAction.java:121`. `TupletAction.baseAddKey()`
  (`:129`) holds a key until then.
- `e2e/CommandUndoTest.testUndoAndRedoOfTheCommandMoveItsCheckMarkOnTheSameSelection` is untriaged: its subject is
  the check mark of `TrillAction` and `TupletAction` after Undo and Redo.
- Pass 20a gave the selection two queries for its elements, both on `SelectionCoordinator`. `getSelectedElementRange`
  counts a selected line as all of its elements; `getRangeInLine` answers null for a selected line. Both answer a
  `dom/ElementRangeInLine`, which is a run of elements on one line, selected or not. An operation takes the query that
  states whether it accepts a selected line. `RangeQueries.canChangeTempo` and `canChangeBeat` are there because a
  question about what a run may become belongs in `RangeQueries`, and not on `ElementRangeInLine` or on the
  coordinator. `NoteElement.acceptsStemDirection` is the one statement of which notes a stem command changes.
  `MusicEditOperations.modifyStemDirection` (`ui/MusicEditOperations.java:434`) turns whole stem groups: a beam, or a
  note that no beam joins. `dom/StemGroup.groupsOf` (`dom/StemGroup.java:44`) states which notes turn together.
- Pass 20b made `MusicEditOperations` the holder of each question and each edit over the selection, the trill
  included: `canToggleTrill`, `selectionHasTrill` and `toggleTrill` (`ui/MusicEditOperations.java:410-420`). An action
  asks it, and imports no question of `RangeQueries`. An edit throws for a selection that its question refuses, so an
  action gates each route to its edit. `RangeQueries.HairpinResolution` (`ui/selection/RangeQueries.java:405`) keeps
  `nameKey` and `tooltipKey`, because `HairpinAction` and `addHairpinToSelection` must name one edit in the same way. A
  sealed answer, such as `TieToggle` or `TrillToggle`, gets no common type with the others: the cases differ, and no
  caller reads what they share.
- The command that makes a tuplet or changes its number is `makeTuplet` (`ui/MusicEditOperations.java:304`), and
  `Actions.TUPLET_ACTIONS` lists its six actions. It is not a toggle: the number that is already there does nothing.
  What the menu shows is a `TupletMenuState`, which checks a number only when the selection is exactly that tuplet
  (*Settled promises*, *Tuplets*).
- `SelectionActionStatesTest.testAFallOnALineWithNoRoomForItShowsAnAlertAndAddsNothing`, which pass 18o added, is
  untriaged. It opens the fixture `overfull-line.musicxml`, which shows a modal warning when it opens, so a test on it
  calls `DialogDriver.dismissOverflowWarning` first.
- `PasteAction` (`ui/action/PasteAction.java:53`) asks `ScoreView.hasClipboardContent`
  (`ui/component/ScoreView.java:896`), a yes or no. An empty clipboard has one form, a clipboard with no fragment, and
  `ClipboardManager.requireFragment` throws on it. No `Fragment` is empty.
- Each action of the Notation menu states in its own rules that a selected line turns it off, with
  `AvailabilityRules.onSelectedLine(LineRule.DISABLES)` (`ui/action/AvailabilityRules.java:45`). `NotationMenu` sets
  nothing on an action, by a decision of pass 24a, because the rule then does not depend on whether the menu was built.
- `TupletAction` keeps a checked state with `putValue(SELECTED_KEY, …)` (`ui/action/TupletAction.java:112`) and is not
  a `SelectableUIAction`. Pass 24a left it, because `PopupMenuButton.setCurrentAction`
  (`ui/component/PopupMenuButton.java:106`) checks every `Selectable` that is chosen, so the change alters what the
  tuplet button does.
- `TrillAction.enableFromSelection` (`ui/action/TrillAction.java:65`) and `EditLyricAction.enableFromSelection`
  (`ui/action/EditLyricAction.java:64`) state the action's own rule in an override of a flag check, and not in
  `enableFromOwnRule`. The second does not call `super`, so the flag `DISABLE_WHEN_BAR_SELECTED` of its rules is not
  checked for a selection. A move to `enableFromOwnRule` adds that check: find out first whether a selected element
  that holds a syllable always passes it. With both moved, `UIAction.enableFromSelection` can be private.
- `ScoreMarkSelectionTest.testDeselectInTheMenuIsEnabledForASelectedMarkAndClearsIt`, which pass 24a added, is
  untriaged.
- A fermata may not be placed inside a tuplet, by a decision of the user (*Settled promises*, *Tuplets*).
  `Tuplet.removeFermatas` (`dom/Tuplet.java`) takes them out when `MusicEditOperations.makeTuplet` makes a tuplet, with
  no report. `SpanAttachmentRule` does it after every other edit and in a load, with a report. `TupletAction` therefore
  offers the same numbers for a run with a fermata as for that run without one.
- `SelectionActionStatesTest.testATripletOverAFermataRemovesItDisablesTheFermataAndOneUndoRestoresIt`, which pass 24b
  added, is untriaged.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 3.** `TupletAction.getName` and `baseAddKey` are two maps from a `TupletGrade` to a `Strings` key, held
  by the action. `undo/OpNames` holds the names of the other edits (`addSlideName`, `removeTupletName`). Place each.
- **→ Step 3.** `ToggleNotationAction` holds a `@Nullable OpName`: the beam and the tie take their name from the
  action, and the glissando and the fall name their own bracket in `MusicEditOperations.applySlides`. Its `operation`
  takes the action itself, because two edits go through `ScoreViewController` for the lyric measurement.
- **→ Step 3.** `EditLyricAction.performAction` throws for a null syllable holder. Name the callers that can reach
  it: `UIAction.perform` runs an action also while it is disabled.
- **→ Step 3.** `TupletMenuItems.checkedGrade` and `TupletAction` each ask `tupletMenuState()` once for each of the
  six actions on every evaluation.
- **→ Step 4.** `TrillAction` and `HairpinAction` carry comments and a class Javadoc that describe the body.

- **→ Step 4.** `PopupMenuButton.setCurrentAction` (`ui/component/PopupMenuButton.java`) ends with `setSelected(false)`
  under a comment about a call when an item is selected from the popup, which no code makes. State what the line is for.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

None.
