# Design Pass — `ui/dialog`: mark and key change dialogs

Run by `/design-pass 23d` — register row `23d + 23e`, *Mark and key change dialogs*.

**Status:** 🔄 in progress

**Target.** Production, all in `src/main/java/songscribe/ui/dialog/`: `MarkDialog.java`,
`AttachmentDialogController.java`, `MetronomeDialogController.java`,
`AnnotationController.java`, `AnnotationDialog.java`, `AnnotationDraft.java`,
`BeatChangeController.java`, `BeatChangeDialog.java`, `TempoChangeController.java`,
`SongTempoController.java`, `TempoDialog.java`, `TempoSection.java`, `KeyChangeDialog.java`,
`KeyChangeDialogController.java`.

Tests, in `src/test/java/songscribe/ui/dialog/`: `MetronomeDialogControllerTest.java`,
`AnnotationDraftTest.java`, `TempoSectionTest.java`, `KeyChangeDialogControllerTest.java`. In
`src/test/java/songscribe/e2e/`: `AttachmentDialogDriver.java`, `AttachmentDialogTest.java`,
`KeyChangeDriver.java`, `KeyChangeTest.java`, `SongTempoDialogTest.java`, and of
`MenuButtonTest.java` only the methods about the presets button of `AnnotationDialog`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only. For the whole pass, keep this warning: in this worktree Serena's `jet_brains_*` tools and `replace_in_files` read and write the main checkout, so use the `ide_*` tools with `project_path`, `Read` and `Edit`. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
| 7 Review | ✅ | n/a | — | The user decided the undo names of a key edit (*Settled promises*, *Undo names*): "Add/Remove Key Change" only for a key change inside a line that an OK adds or takes out, "Edit Key" for the rest. `KeyEdit.effect()` answers which, and `KeyChangeSite.holdsOwnKey` is gone. Only `BeatChangeController` checks the range of the speed; the tempo change shares the redundancy checks alone. The rule for the offset of a replaced mark is tested on `StaffElement.putAttachment`, in `StaffElementAttachmentsTest`; `AnnotationControllerTest` and `AttachmentDialogControllerTest` are deleted. No finding was declined, no fix is a workaround, and the advisor settled nothing. The review ran no test. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison. Each e2e test passed in its first run: new, `AttachmentDialogTest.testOkAfterTwoLinesAreMovedAboveTheStaffSavesOnlyTheLineThatShows`; then affected, `AttachmentDialogTest`: `testAnAddOnAnElementCarryingNoneAddsOneUndoStepWhichUndoTakesBack`, `testRemoveClosesTheDialogAndTakesTheMarkOffWhichUndoBringsBack`, `testAHandPlacedAnnotationEditedInTheDialogKeepsItsOffsetAndStaysSelected`, `testOkOnATempoChangeThatRestatesTheSongsTempoKeepsTheDialogOpenAndTheSongUnchanged`; `SpeedRangeTest.testTheDialogRefusesABeatChangeThatLeavesTheRange`; `KeyChangeTest`: `testAKeyThatChangesTheLineWritesOneUndoStep`, `testAKeyChangeToTheKeyInFrontOfItIsRemovedAndTheNextLineFollowsAndOneUndoRestoresIt`, `testANewKeyChangeRemovesTheOneItStrandsFurtherAlongTheLineAndOneUndoRestoresIt`. |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

Settled structure, which this pass keeps:

- The name of an undo step is an `OpName` (`dom/OpName.java`), made only from a `Strings` key. A key is
  turned into an `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing
  else, so a pass that moves one of these keeps the type. The producers of this row:
  `AnnotationController.java:49`, `BeatChangeController.java:44`, `TempoChangeController.java:48`,
  `SongTempoController.java:53`, the abstract `AttachmentDialogController.opName(AttachmentOp)` (`:67`),
  and `KeyChangeDialogController.java:134-149`.
- `AnnotationDialog.SingleLineWhileUpFilter` (`ui/dialog/AnnotationDialog.java:232`) stays a plain
  `DocumentFilter`. Do not put it on `EditFilter`, which is package-private in `ui/component`: the user
  decided that a cut paste gives no beep (*Settled promises*), so it would share nothing but the adapter.
- A `NonBlankTextField` or `NonBlankTextArea` remembers each text that the program writes through its
  property or `setText`, and restores it when the user leaves the field blank. A dialog makes no call for
  it. A write through `append`, `insert` or `replaceRange` is not remembered.
- Pass 23a settled the window that every dialog extends. Every `BaseDialog` is modal, so do not add a
  parameter or an enum for its modality. A subclass adds its content in its constructor, and
  `StandardDialog.willShow` adds the button row, always at the bottom. `BaseDialog.Tab` stays an inner
  class: an interface for its host was refused, because it states the same methods a second time with one
  implementation. A labeled row is a `LabeledField`, whose constructor links the label to the control, a
  gap is a `Gap`, and a titled block is a `TitledSection`. No method takes a container to add a row to.
- `KeyEditFitCalculator.Verdict` stays an enum of four beside `EditFitGate.Verdict`. Its `OTHER_LINE_FULL`
  is another line of the same key edit, and `EditFitGate.OtherLineFull` is a line that the edit does not
  write on, so one type would make the controller choose the message itself.
  `KeyChangeDialogController.commit` must build the same edit that `validate` judged.
- `ChevronMenuButton` stays a menu of `String` labels, with no type parameter for the item, because the
  chosen label is the value in `AnnotationDialog`, its only user.
- `KeyCellRenderer.createCombo()` and `BeatUnitCellRenderer.createCombo()` each build a complete combo box:
  its items, its renderer and its colors. No other code can construct either renderer. A dialog only names
  the combo and binds its selection. The colors of a cell that is not selected come from
  `ListCellLabel.unselectedColors`, and the black on white of the key list is stated once, in
  `KeyCellRenderer.SCORE_COLORS`.
- Pass 23b settled what a dialog with an OK button is built on. `DialogController.submit`
  (`ui/dialog/DialogController.java:94`) is final, and it alone keeps the order of an OK: `wouldChange`,
  `validate`, `commit`. Its answer is a `SubmitOutcome`, which is an `AfterCommit` or a
  `ValidationFailure`. A test calls `submit`, and never `validate` or `commit` alone. `DialogOps` has a
  package-private constructor and three functions, `read`, `submit` and `removal`. Do not make it an
  interface that a controller implements: a dialog holds no controller. A controller that edits one value
  extends `SingleValueController`, which compares the old value with the new one;
  `KeyChangeDialogController` does not, because it asks the place of the edit. The text of the OK button is
  `StandardDialog.okButtonLabel` (`ui/dialog/StandardDialog.java:185`), and only `MarkDialog` overrides it.
- `OtherValueComboBox` (`ui/dialog/OtherValueComboBox.java`) opens its own prompt, and takes the
  `MainFrame`, an `OtherValuePrompt` and the values. `TempoSection` reads the chosen text from its property
  `value()`, never from the selected item, whose rows are typed so that a description that reads `Other…`
  is a value and not the command. The lists that ship with the app are the enum `ConfList`:
  `TempoDialog.Subject` and `AnnotationDialog` read it, and `TempoSection` and the combo take the values
  already read, so that a test does not depend on a shipped list.

Untriaged tests. **→ Step 5.**

- `ui/dialog/KeyChangeDialogControllerTest`, which passes 12d and 15b changed.
- `ui/dialog/MetronomeDialogControllerTest`, whose cases pass 23b moved out of
  `AttachmentDialogControllerTest`.
- `ui/dialog/TempoSectionTest`, which pass 18c2 changed.
- `e2e/AttachmentDialogDriver` (the driver) and `e2e/AttachmentDialogTest`, promoted from manual checks.
  Pass 25a added `testEnterInAOneLineAnnotationAcceptsTheDialog`, and pass 23a added
  `testRemoveClosesTheDialogAndTakesTheMarkOffWhichUndoBringsBack`.
- `e2e/KeyChangeDriver` (the driver) and `e2e/KeyChangeTest`, promoted from manual checks. Pass 18h added
  the double-click on a cautionary to both. Pass 18o added
  `testAKeyThatALineHasNoRoomForShowsAnAlertAndWritesNothing`, which opens the fixture
  `overfull-line.musicxml`. That fixture shows a modal warning when it opens, so a test on it calls
  `DialogDriver.dismissOverflowWarning` first.
- `e2e/SongTempoDialogTest`: the two cases of pass 18c2, for when the checkbox is enabled and when the
  (none) row can be chosen, and of pass 23b
  `testThePromptRefusesADescriptionThatTheListShowsAndStaysOpen` and
  `testOkWritesAnEnteredDescriptionAsOneUndoStep`.
- `e2e/MenuButtonTest`, for the presets button of `AnnotationDialog` only.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 3.** `KeyChangeDialogController.label` and `lineKeyName`
  (`ui/dialog/KeyChangeDialogController.java:134-149`) and `editedLineFull` (`:113-119`) each switch on
  the `KeyChangeSite`. `lineKeyName` reads `line.getKey() != null` to ask whether the line has its own
  key. Place each, and name which answer of *`@Nullable` is a design flag* applies to `getKey` here.
- **→ Step 3.** `AnnotationDialog.draft` (`ui/dialog/AnnotationDialog.java:90`) starts as a draft of
  `DEFAULT_ANNOTATION` that `populate` (`:173`) always replaces, and `populate` builds the same default
  a second way, through `Annotation.of(DEFAULT_ANNOTATION)` (`:171`).
- **→ Step 3.** `AnnotationDialog.gather` (`ui/dialog/AnnotationDialog.java:182`) passes the text through
  `draft.withEdit(...).shownText()`, which cuts it to its first line under a one-line placement, though
  `SingleLineWhileUpFilter` (`:232`) already keeps a line break out of the text area then. Find whether a
  caller can reach `gather` with a line break under such a placement.
- **→ Step 3.** `AttachmentDialogController.openOnSelection`
  (`ui/dialog/AttachmentDialogController.java`) returns early when
  `ScoreView.getSingleSelectedElement()` is null, though every caller carries
  `REQUIRES_SINGLE_SELECTION`. Find whether the guard is dead.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

None.
