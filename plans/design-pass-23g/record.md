# Design Pass — `ui/dialog`: song settings

Run by `/design-pass 23g` — register row `23g`, *Song settings*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production, all in `src/main/java/songscribe/ui/dialog/`:
`SongSettingsDialog.java`, `SongSettingsController.java`, `SongSettingsInput.java`,
`SongSettings.java`, `SongSettingsTitleTab.java`,
`SongSettingsFontTab.java`, `SongSettingsAttributionTab.java`, `SongSettingsDateInputRow.java`,
`SongSettingsPreviewPadding.java`, `SongSettingsPreviewRow.java`, `SongSettingsPreviewSection.java`,
`TitledSection.java`, `FontSettingRow.java`. Also `layout/LyricEditFitCalculator.fontFits` and
`dom/PartialDate.YEAR_DIGITS`. Tests:
`src/test/java/songscribe/ui/dialog/SongSettingsControllerTest.java`,
`src/test/java/songscribe/e2e/SongSettingsDialogTest.java`,
`src/test/manual/songscribe/ui/dialog/SongSettings.md`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ⏳ | n/a | — | Review complete; no finding declined, no workaround. `SongSettingsOpenAction.openAt` asks the enabled state of the command and answers whether it opened, so a double-click on a title is refused as the menu is. `LyricEditFitCalculator` is now `LyricFitCalculator`; its font rule is tested in `LyricFitCalculatorTest`. `LyricMeasurement` has factories from a font and from a song. Advisor: the Javadoc of `SongSettingsController.validate` states the outcome and links `fontFits` as the one definition of the rule. New `Strings` keys with unchanged texts, to show to the user at step 9: `dialog.song.settings.preview.annotation`, `dialog.song.settings.preview.lyrics`. |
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
each turned out to be. Deleted from that file when claimed.

- `SongSettingsController` holds the `MainFrame`, and has the private members
  `getScoreView` and `getSong`. Whether the controller holds a `MainFrame` or is handed what it edits
  is not judged. The lifetime of the dialog does not require the lookup of the song on each call, because
  `SongSettingsOpenAction` makes a new dialog and a new controller for each opening.
- `ui/dialog/SongSettingsControllerTest` was changed by passes 12e and 15b, and again by the `/check` of
  pass 16d1. It is untriaged.
- The name of an undo step is an `OpName` (`dom/OpName.java`), made only from a `Strings` key. A key is
  turned into an `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing
  else, so a pass that moves one of these keeps the type. The producer of this row is
  `SongSettingsController.java:98`.
- `SongSettingsDialogTest` was promoted from manual dialog checks, and is untriaged.
- A `NonBlankTextField` or `NonBlankTextArea` remembers each text that the program writes through its
  property or `setText`, and restores it when the user leaves the field blank. A dialog makes no call for
  it. A write through `append`, `insert` or `replaceRange` is not remembered.
- The `/check` of pass 16d1 (commit d88aa4fb1) changed `ui/dialog/FontSettingRow` and the three song
  settings tabs (`SongSettingsTitleTab`, `SongSettingsFontTab`, `SongSettingsAttributionTab`). Each tab
  holds a `DocumentFont` for each role. `FontSettingRow` writes the chooser's font only when it differs
  from the font the chooser opened with, so a name that is not installed survives OK and a cancelled
  chooser.
- Pass 23a settled the window that every dialog extends. Every `BaseDialog` is modal, so do not add a
  parameter or an enum for its modality. A subclass adds its content in its constructor, and
  `StandardDialog.willShow` adds the button row, always at the bottom. `BaseDialog.Tab` stays an inner
  class: an interface for its host was refused, because it states the same methods a second time with one
  implementation. A labeled row is a `LabeledField`, whose constructor links the label to the control, a
  gap is a `Gap`, and a titled block is a `TitledSection`. No method takes a container to add a row to.
- These methods of `SongSettingsDialogTest`, from pass 23a, are untriaged:
  `testOneClickOnCancelClosesTheDialogWhenLeavingTheYearResizesIt`,
  `testAFontDialogThatWasMadeLargerReopensAtThatSize`,
  `testAnOpenDialogDisablesTheCommandThatOpensAnotherUntilItCloses` and
  `testEachListAndFieldOfTheFontDialogHasASpokenName`.
- `e2e/SongSettingsDialogTest.testCancelOnAComposerWhoseYearsExcludeTheDateWarnsOfNothing` failed once
  in pass 23a, because Song Settings was built and filled but was not on the screen, and no dialog was
  counted as open. It passed in a repeat of the same order (`--seed=-6220091651649374027`). The cause is
  not known.
- `AttributionRenderer.renderAtOrigin` is static, and draws the attribution preview of
  `SongSettingsAttributionTab`. The tab passes the two keys of a pair of labels as one private record,
  `ColumnLabelKeys`, so that a call cannot swap them.
- Pass 23b settled what a dialog with an OK button is built on. `DialogController.submit`
  (`ui/dialog/DialogController.java:94`) is final, and it alone keeps the order of an OK: `wouldChange`,
  `validate`, `commit`. Its answer is a `SubmitOutcome`, which is an `AfterCommit` or a
  `ValidationFailure`. A test calls `submit`, and never `validate` or `commit` alone. `DialogOps` has a
  package-private constructor and three functions, `read`, `submit` and `removal`. Do not make it an
  interface that a controller implements: a dialog holds no controller. A controller that edits one value
  extends `SingleValueController`, which compares the old value with the new one;
  `KeyChangeDialogController` does not, because it asks the place of the edit. The text of the OK button
  is `StandardDialog.okButtonLabel` (`ui/dialog/StandardDialog.java:185`), and only `MarkDialog`
  overrides it.
- Only a `StandardDialog` has `requireValid` (`ui/dialog/StandardDialog.java:143`), because only its OK
  button reads the conditions. A tab that states one extends `StandardDialog.ValidatingTab` (`:218`), as
  `SongSettingsTitleTab` does. `BaseDialog.Tab` has none.
- Pass 23b added tests that are untriaged for this row:
  `SongSettingsControllerTest.testALyricsFontIsRefusedExactlyWhenItBreaksALineThatFits` and
  `SongSettingsDialogTest.testAcceptingTheFontDialogUnchangedKeepsTheStatedNameOfATitleFontThatIsNotInstalled`,
  with the fixture `title-font-not-installed.musicxml`.
- `TitleKind.editorSection()` answers a `SongSettingsDialog.Section`, and only `TitleComponent` reads it. A
  change to `Section` corrects `ui/component/score/TitleKind.java`. A `TitlePreview` starts with empty
  content, because `SongSettingsTitleTab` builds it before the properties that the content is computed from
  have a value.
- Pass 26f4 added `SongSettingsDialogTest.testTheFrameOfAFontNameTakesTheColorOfANewTheme`, which is
  untriaged.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.


## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
