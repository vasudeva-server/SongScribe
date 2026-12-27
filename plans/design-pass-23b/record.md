# Design Pass — Dialog contract and other-value prompt

Run by `/design-pass 23b` — register row `23b + 23c`, *Dialog contract and other-value prompt*.

**Status:** 🔄 in progress

**Target.** Production, all in `src/main/java/songscribe/ui/dialog/`: `StandardDialog.java`,
`DialogOps.java`, `DialogController.java`, `AfterCommit.java`,
`ValidationFailure.java`, `OtherValueComboBox.java`, `OtherValue.java`,
`OtherValuePrompt.java`, `OtherValueController.java`, `OtherValueDialog.java`, `ConfList.java`.
Tests: `src/test/java/songscribe/ui/dialog/OtherValueComboBoxTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: C1, C2 and a structure of D1 dissolve a type |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | `findings-3.md` |
| 4 Contracts | ✅ | n/a | — | `dataWasModified` and `DialogOps.wasModified` are both `wouldChange`. No promise about music |
| 5 Tests and test-only surface | ✅ | n/a | — | `OtherValueComboBoxTest` triaged. No test-only surface |
| 6 Coverage and mutation | ✅ | n/a | — | Coverage run once; no mutation run |
| 7 Review | ✅ | n/a | — | Result: 31 findings fixed, compiled, unit tests not run. `DialogController` owns the order of an OK and answers a `SubmitOutcome`; `SingleValueController` holds the comparison of a controller of one value. The user keeps the title "Tempo" for the prompt that `Other…` opens from "Tempo Change". The advisor declined one finding: `SongSettingsController.read` needs no promise about stated fonts, because `DocumentFont` and `FontSettingRow` hold it. No finding is open |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | Every e2e method named here passed. Step 2 changed `e2e/SongTempoDialogTest.testTheOtherRowKeepsTheSelectionAndOpensThePromptWhichRefusesInvisibleTextAndOkSelectsTheEnteredDescription`, which has not been run. Step 3 changed the tempo description combo, which `e2e/SongTempoDialogTest` drives, and moved the OK label of each mark dialog to `okButtonLabel`: both count as affected. Step 7 added `e2e/SongSettingsDialogTest.testAcceptingTheFontDialogUnchangedKeepsTheStatedNameOfATitleFontThatIsNotInstalled`, which has not been run, and moved the order of an OK from `StandardDialog` to `DialogController`. No drawing package reached, no comparison. The four new or changed methods passed. No revision was made. The four: the two methods above, and `SongTempoDialogTest.testThePromptRefusesADescriptionThatTheListShowsAndStaysOpen` and `.testOkWritesAnEnteredDescriptionAsOneUndoStep` (new). Then the affected: `SongTempoDialogTest.testShowOnlyTheDescriptionNeedsADescriptionAndKeepsIt`, `.testOkWritesTheSongsTempoAsOneUndoStep`; `AttachmentDialogTest.testAnUnchangedOkWritesNothing`, `.testAnAddOnAnElementCarryingNoneAddsOneUndoStepWhichUndoTakesBack`, `.testOkOnATempoChangeThatRestatesTheSongsTempoKeepsTheDialogOpenAndTheSongUnchanged`, `.testAHandPlacedAnnotationEditedInTheDialogKeepsItsOffsetAndStaysSelected`; `SpeedRangeTest.testTheDialogRefusesABeatChangeThatLeavesTheRange`; `KeyChangeTest.testAnUnchangedOkWritesNothing`, `.testAKeyThatChangesTheLineWritesOneUndoStep`; `SongSettingsDialogTest.testOkCommitsTheTitleTheNumberTheSubtitleThePlaceAndTheDateOfBothTabsAndTheScoreShowsTheTitle`, `.testOkOnASongWithEveryPartOfItsHeaderOtherThanTheDefaultChangesNothing`, `.testABlankTitleDisablesOkAndLeavingItRestoresTheTitleWithAnAlert` |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- The name of an undo step is an `OpName` (`dom/OpName.java`), made only from a `Strings` key. A key is
  turned into an `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing
  else, so a pass that moves a producer keeps the type. The producer of this row is
  `SongSettingsController.commit`.
- **→ Step 5.** Pass 18c2 changed `ui/dialog/OtherValueComboBoxTest`. It is untriaged.
- A `NonBlankTextField` or `NonBlankTextArea` remembers each text that the program writes through its
  property or `setText`, and restores it when the user leaves the field blank. A dialog makes no call for
  it. A write through `append`, `insert` or `replaceRange` is not remembered.
- The validity conditions of a dialog are on `StandardDialog`. A tab that states one extends
  `StandardDialog.ValidatingTab`.
- Pass 23a settled the window that every dialog extends. Every `BaseDialog` is modal, so do not add a
  parameter or an enum for its modality. A subclass adds its content in its constructor, and
  `StandardDialog.willShow` adds the button row, always at the bottom. `BaseDialog.Tab` stays an inner
  class: an interface for its host was refused, because it states the same methods a second time with one
  implementation. A labeled row is a `LabeledField`, whose constructor links the label to the control, a
  gap is a `Gap`, and a titled block is a `TitledSection`. No method takes a container to add a row to.

## Findings raised

- **→ Step 3.** `StandardDialog.okButton` is a `protected final JButton` (`StandardDialog.java:79`). Its one
  reader outside the class is `MarkDialog.java:57`, which sets the text. A subclass that holds the button can
  also set its enablement, which the binding to `valid` (in the constructor of `StandardDialog`) owns.
- **→ Step 3.** `DialogOps` states "assembled by `DialogController.ops()` and nowhere else"
  (`DialogOps.java:37-38`), and it is a public record, so its canonical constructor is public. No code but
  `ops()` calls it today.
- **→ Step 3.** `ConfValues.read(String fileName)` takes a raw resource name and throws for one that the
  installation does not hold (`ConfValues.java:50-52`). The names come from `AnnotationDialog.ANNOTATION_FILE`
  and from `TempoDialog.Subject.descriptionFileNames`, through `TempoSection` and `OtherValueComboBox`.
- **→ Step 3.** `OtherValueDialog` gathers a `String`, and `OtherValueController.validate` and `commit` take
  it as "already known to be non-blank" (`OtherValueController.java:57`, `:72`). The condition is the
  `requireValid` of `OtherValueDialog.java:59`.
- **→ Step 4.** `DialogOps` names its component `wasModified`, and `DialogController` names the method
  `dataWasModified`.

## Domain promises decided
