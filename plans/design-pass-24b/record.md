# Design Pass — entry tools and note modifiers of `ui/action`

Run by `/design-pass 24b` — register row `24b + 24c`, *Entry tools and note modifiers*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/ui/action/ModeAction.java`
- `src/main/java/songscribe/ui/action/CycleModeAction.java`
- `src/main/java/songscribe/ui/action/RestModeAction.java`
- `src/main/java/songscribe/ui/action/ElementTypeAction.java`
- `src/main/java/songscribe/ui/action/FinalDoubleBarlineAction.java`
- `src/main/java/songscribe/ui/action/ElementModifierAction.java`
- `src/main/java/songscribe/ui/action/DurationTypeAction.java`
- `src/main/java/songscribe/ui/action/BarTypeAction.java`
- `src/main/java/songscribe/ui/action/BreathMarkAction.java`
- `src/main/java/songscribe/ui/action/GraceNoteAction.java`
- `src/main/java/songscribe/ui/action/NoteOnlyAction.java`
- `src/main/java/songscribe/ui/action/DotAction.java`
- `src/main/java/songscribe/ui/action/AccidentalAction.java`
- `src/main/java/songscribe/ui/action/ArticulationAction.java`
- `src/main/java/songscribe/ui/action/DynamicMarkingAction.java`
- `src/main/java/songscribe/ui/action/FermataAction.java`
- `src/main/java/songscribe/message/notification/ModeDidChangeNotification.java`

Tests:

- `src/test/java/songscribe/ui/action/AccidentalActionTest.java`
- the e2e tests that *Findings claimed* names, in `src/test/java/songscribe/e2e/CommandUndoTest.java` and
  `src/test/java/songscribe/e2e/ScoreModeKeysTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Reviewed, 32 fixes made, none open and none a workaround. By the user's decision the app changed: a fermata may not be placed inside a tuplet, and where the two meet the tuplet stays and the fermata goes (`SpanAttachmentRule`, before `HairpinDynamicRule`). The other fixes change comments, tests and small duplications. The advisor kept the contract tags of `ElementWrite` and cut one clause. `DynamicReplacesDynamicTest` is deleted, because a unit test covers it. The fixes are compiled, and no test has run on them. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | `GraceEntryTest.testAPlacedHostFormsAPairAndTheToolbarShowsTheQuarterNote` failed one time ("Grace Note is selected" was false after the click), then passed alone and in the same order with the same seed. The cause is not known. `ScoreDriver.selectWith` now asserts that the button is enabled before the click, so a second failure tells a disabled button from a lost click. |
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
each turned out to be. Deleted from that file when claimed. Where an item also carries the
tag of another row, that file keeps it for that row alone.

- **The name of an undo step is an `OpName`** (`dom/OpName.java`), made only from a `Strings` key. A key is
  turned into an `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so
  a pass that moves one of these keeps the type. `UIAction.getUndoOpName` (`ui/action/UIAction.java:479`) answers
  null. `UIAction` holds no name and no setter, by a decision of pass 24a, so that the name cannot change after
  construction. `AccidentalAction`, `ArticulationAction`, `DotAction`, `DynamicMarkingAction` and `FermataAction`
  pass their `OpName` to the `ElementModifierAction` constructor, directly or through `NoteOnlyAction`, and
  `ElementModifierAction` holds the one final override (`ui/action/ElementModifierAction.java:49`). The other
  overrides of this row are `DurationTypeAction.java:133`, `BarTypeAction.java:124` and
  `FinalDoubleBarlineAction.java:70`.
- **An action never writes the live element.** `UIAction.ElementModifiable.writeFor` (`ui/action/UIAction.java:240`)
  answers an `ElementWrite<? super E>` for an element; `plan` applies it to a stand-in clone through
  `ElementWrite.applied`, and `Plan.run` lands it through `Line.write`. The six implementers (`DotAction`,
  `NoteOnlyAction`, `ArticulationAction`, `DynamicMarkingAction`, `AccidentalAction`, `FermataAction`) hold no
  `ElementField` set. An action the actions pass adds answers a write: the element setters are package-private in
  `dom`, so a direct write does not compile outside `dom`.
- **`e2e/CommandUndoTest.testOneUndoTakesBackTheChangeToTheNoteAndRedoMakesItAgain` is kept by step 5.** Its subject
  is the undo of a note command of the toolbar.
- **What the next click enters has one owner, `EntryState`** (`ui/edit/EntryState.java`), which
  `EditModeManager.getEntryState()` answers. It holds an immutable `EntryChoices`: the element type, rest mode, the
  dots, the accidental and the articulations. An action that chooses a part of it implements
  `UIAction.EntryChooser` (`ui/action/UIAction.java:181`) and calls `choose()`, which posts
  `EntryStateDidChangeNotification` (`ui/edit/EntryState.java:62`). `ScoreViewController` (`:150`) rebuilds the
  preview element from it, and `ActionReflector` (`:80`) the check marks. A check mark only shows the entry state or
  the selected run: never read one to find what the next click enters. A new decoration of a new note goes into
  `EntryChoices`, and `NoteEntrySelectionTest` takes its cases from the enums.
- **The score view alone holds the mode.** `CycleModeAction` asks it, and each `ModeAction` is a `MirroredUIAction`
  that sets its own check mark. `ModeCycleButton` writes no check mark.
- **`ModeCycleButton` takes its enabled state from `Actions.SELECT_MODE_ACTION`**
  (`ui/component/ModeCycleButton.java:55`), and computes none. Do not make it follow `CYCLE_MODE_ACTION`, which is
  off while the user edits text, because M is a letter.
- **Two e2e tests that pass 24a added are kept by step 5:**
  `ScoreModeKeysTest.testAClickOnTheStaffHeaderSwitchesToSelectModeAndTheModeButtonShowsIt` and
  `CommandUndoTest.testUndoAndRedoMoveTheToolbarButtonOfAMarkOnTheSameRun`.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 3.** `ModeAction.performAction` (`ui/action/ModeAction.java:69`) posts `ModeDidChangeNotification` while
  the mode is still the old one. The mode is written by a handler of that post, at `HandlerPriority.HIGH`
  (`ui/component/ScoreViewController.java:404`–`:406`, the one caller of `ScoreView.setMode`), so the post is a request
  to one receiver. *Posting* in `guides/conventions/messages.md` gives a request to a method call.
- **→ Step 3.** *Apply to the selection, or choose when none is selected* is written four times:
  `ui/action/ElementModifierAction.java:41`, which tests `this instanceof UIAction.EntryChooser`,
  `ui/action/DurationTypeAction.java:181`, `ui/action/BarTypeAction.java:176` and
  `ui/action/AccidentalAction.java:224`.
- **→ Step 3.** `BarTypeAction.replacedBarOpName` (`ui/action/BarTypeAction.java:109`) names the undo step of
  replacing a bar, and `FinalDoubleBarlineAction` calls it too. Place it in one owner.
- **→ Step 3.** Confirmations 4 and 5 of `findings-2.md` name an owner and leave the form to this step.
- **→ Step 3.** `CycleModeAction.otherAction` (`ui/action/CycleModeAction.java:54`–`:58`) finds the other mode by
  comparing two actions. The other mode is a function of the value of `Mode`.
- **→ Step 3.** The right repeat entry admits the song's terminal (`ui/action/BarTypeAction.java:137`–`:138`) in a
  range of more than one element, where `replaceTerminalIfSelected` (`:158`) does not act, because
  `SelectionCoordinator.isTerminalSelected()` is true for a single element only. The plan then holds the terminal in
  an `ElementChange.Replacement`. Whether `Line.replace` accepts the terminal slot was not read.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
