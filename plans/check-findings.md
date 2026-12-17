# Check findings

**Status:** Fixed

**Scope:** `/check d5488226..HEAD`, a commit range that ends at `ffe4a82b`.

**Diagnosis agent:** ab93ed8146c384d71

**Confirming agent:** a9bf7f4d439b8648a

Paths are relative to the working tree. `main/` stands for `src/main/java/songscribe/`, and `test/` stands for `src/test/java/songscribe/`.

`plans/design-pass-12e/` owns the structure of `TerminalMaintainer.maintainOnLastLineChange` and `moveTerminal`, of `Song.addLine` and of `Song.removeLine`. No fix here restructures them.

## ✅ Fix 3: A line that ends in `:|:` becomes the end of the song with `:|`

**Agent:** opus, medium

**Place.** `TerminalMaintainer.terminalTypeToInstall` in `main/dom/TerminalMaintainer.java`.

**What is wrong.** When the last line of the song is deleted, the line before it becomes the last. If that line ends in `:|:` (`ElementType.REPEAT_LEFT_RIGHT`), the code replaces the sign with a final double barline. A load does the same to a file whose last line ends in `:|:`. The closing half of the sign is lost, so the passage before it no longer repeats. When a `|:` opens that passage, the song also gets an unbalanced repeat, which blocks playback and export.

**Change.** When no terminal moves in from another line, the type to install follows the last element of the line:

- An element that closes a repeat (`ElementType.closesRepeat()`, which is true for `:|` and `:|:`) gives `TerminalType.REPEAT_RIGHT`.
- Any other element, and an empty line, gives `TerminalType.FINAL_DOUBLE_BARLINE`.

`TerminalType.elementReplacing` already keeps the annotation. Change nothing else in `moveTerminal`.

**Contracts.**

- `Song.removeLine`: where it says that removing the last line installs the terminal on the new last line, add that a closing repeat at the end of that line stays a closing repeat, so `:|:` becomes `:|`, and that any other line then ends in a final double barline. Keep the sentence about a fresh line.
- `TerminalLoadPass.run`: add an `@invariant` that a last line that the file ends with `:|` or `:|:` ends in a right repeat.

**Plan.** In `plans/design-pass-12e/findings-3.md`, item 4, add to the entry for `ensureTerminalAtEndOf(Line)` that a line that ends in `:|:` gets a right repeat, which keeps the annotation.

**Tests.**

- `LineDeletionTest`: one parameterized test of `Song.deleteLine` on the last line, with the line before it as `|: 3 3 :|:` and as `3 3 :|:` (notation of `SongFactory.compactSong`). Put an annotation on the `:|:`. Assert that the song ends in a right repeat with that annotation, that `RepeatSections.of(song)` has no unclosed opener and no unopened closer, and that one undo restores the song.
- `TerminalLoadPassTest`: one test that loads a song whose last line ends in `:|:`. Assert that its last element is a right repeat and that the load report is empty. It needs a test of its own, because the table there asserts one final double barline in each song.

**Guides.** `guides/subsystems/change-report.md`.

**Result:** Before, a line that ended in `:|:` lost its repeat when it became the end of the song, because the code put a final double barline in place of the sign. This happened when the user deleted the line after it, and when a file ended in that sign. Now the sign becomes `:|` in both cases. The passage before it still repeats, an annotation on the sign stays, and a `|:` that opens the passage keeps its closing repeat, so playback and export are not blocked. One undo of the deletion brings back the `:|:`. A line that ends in anything other than a closing repeat still gets a final double barline. The contracts of the line removal and of the load step now state this, and two new tests check it: one deletes the last line, and one loads a song that ends in `:|:`. The tests have not been run yet. The guide on the change report needed no change, because the song still reports nothing for this change.

## ✅ Fix 1: A key edit lists only the lines that it changes

**Agent:** opus, medium

**Place.** `KeyEdit.projectLines` and `KeyEdit.lines` in `main/dom/KeyEdit.java`. `KeyEditFitCalculator` in `main/layout/` measures these lines.

**What is wrong.** The list always holds the line before the edited one and every following line that inherits its key, also when the edit changes nothing on them. A line that was already too full then refuses a key edit that does not touch it. Two cases show this:

- A key change is inserted or edited in the middle of line 2, and line 1 is too full. The key that line 2 starts in does not move.
- A key change on line 1 is edited, a later key change on line 1 sets the key that line 2 inherits, and line 2 is too full.

**Change.**

- The line before the edited one is in the list only when the edited line will start in a key other than its running key.
- A following line is in the list only while the key that it will start in differs from its running key. The first following line whose key does not differ ends the list, and no line after it is in the list.
- The edited line is always in the list.

`KeyChangeStranding` keeps its own list, and `apply()` does not change. `AccidentalFitGate` measures a line outside the list when the edit changes the accidentals that the line draws, so such a line needs no place in the list. `KeyEdit.walk()` gives the same result over the shorter list, because `ProjectedSong` reads the lines outside it from the song.

**Contracts.**

- `KeyEdit.lines()`: in song order and consecutive. The line before the edited one, when the edit moves the key that the edited line starts in, because its cautionary key signature shows that key; the edited line; then each following line whose starting key the edit moves. No other line is laid out differently, except one where a note gains or loses an accidental.
- Delete the sentence there that names `walk`.
- The class Javadoc of `KeyEdit` says "every line it reaches", and the class Javadoc of `KeyEditFitCalculator` says "every line it reaches". Both say "every line it changes". The paragraph of `KeyEditFitCalculator` that gives a key edit no exception for a line that was already too full stays, and applies to the lines that the edit changes.

**Tests.** None here. The section *Fix 16* writes the test.

**Guides.** `guides/subsystems/key-changes.md`, `guides/concepts/key-changes.md`, `guides/subsystems/horizontal-spacing.md`.

**Result:** Before, a key edit was also checked against the line before it and every following line that takes its key from it, even when nothing on those lines changed. One line that was already too full could therefore refuse a key edit that did not touch it. Now the check covers the edited line, the line before it only when the edited line will start in another key, and the following lines only as far as their starting key changes. In practice, the user can insert or change a key in the middle of line 2 although line 1 is too full, and can change a key on line 1 although line 2 is too full, when a later key change on line 1 sets the key of line 2. An edit that does change a line that is too full is still refused, and so is an edit that gives a note on another line an accidental that no longer fits there. The contracts now say this. The three guides needed no change, because none of them says which lines the check covers. Nothing has been compiled or run yet. The IDE inspections found no errors in the changed files. Fix 16 writes the test.

## ✅ Fix 6: The place of a new key change is stated once

**Agent:** opus, medium

**Place.** `KeyChangeSite.NewPosition` in `main/dom/KeyChangeSite.java`, `KeyEdit.of` in `main/dom/KeyEdit.java`, and `KeyChangeDialogController.addKeyChange` in `main/ui/dialog/`.

**What is wrong.** Three Javadocs state where a new key change may go, each in other words, and the loosest is on the type that represents the position. Two tests build positions that `Line.canInsertKeyChangeAt` refuses.

**Change.**

- `NewPosition`: `@param index` the index that the key change will land at, which `Line.canInsertKeyChangeAt` accepts.
- `KeyEdit.of`: delete the `@param site`.
- `addKeyChange`: delete the prose. Keep one `@param insertionIndex`, an index that `Line.canInsertKeyChangeAt` accepts.
- Add no check to the code, because no production caller passes a refused index.

**Tests.**

- `KeyChangeDialogControllerTest`: delete `testAKeyChangeEditedOnAFullLineIsMeasuredAsASwapNotAnInsertion` and its helper `swapFitsAt`, with each constant and import that then has no reader. Delete the clause about a swap from the class Javadoc. The case "a key change swapped for one establishing a wider key" in `KeyEditFitCalculatorTest` covers that measurement.
- `KeyChangeSiteTest`: build the line of `keyedLine()` with `SongFactory.compactSong`, with a barline in front of each key change and two notes between the two key changes. Ask about the second of those notes. Correct the index constants and their Javadocs. The line is then in a song, so correct the Javadoc of `keyedLine()` too.

**Guides.** `guides/subsystems/key-changes.md`.

**Result:** Before, three descriptions said in different words where a new key change may go. The one on the type that holds the position said only that no key change is there today, which allows positions that the app refuses. Now that type and the method that opens the key dialog for a new key change both name the one rule that decides whether a position is allowed, and the third description is gone. The app acts as it did before.

The description of the position does not say that the key change will land at that index, as this section asks. When no barline stands in front of the position, the edit inserts one first, and the key change lands one place later, so that statement would be false.

Two tests used positions that the app never offers. The one that compared a swapped key change with an inserted one is deleted, because another test checks that an edited key change is measured correctly. The one that asks which key is in effect at a position now uses a line with a barline in front of each key change, and asks about a position that the rule accepts. The guide needed no change, because it already says to ask the rule. Nothing has been compiled or run yet. The IDE inspections found no errors in the changed files.

## ✅ Fix 5: A key edit requires a key that differs

**Agent:** opus, medium

**Place.** `KeyEdit.of` in `main/dom/KeyEdit.java`, and `KeyChangeSite.wouldChangeAnything` in `main/dom/KeyChangeSite.java`.

**What is wrong.** `KeyEdit.of` does not say that its key must differ from the one in effect. At a new position, the key in effect gives a key change that restates the key before it, and a load refuses a file that holds one. The Javadoc of `wouldChangeAnything` says that it answers whether writing the key would change the document, which is false for that case.

**Change.** Contracts only. Add no check and no edit that does nothing.

- `KeyEdit.of`: `@param key` not the key in effect at `site` (`KeyChangeSite.wouldChangeAnything`), because a new key change that restates the key before it draws nothing, and a song may not hold one.
- `KeyChangeSite.wouldChangeAnything`: false for the key already in effect at this place, and no `KeyEdit` may then be made. Keep the fact that a line that inherits its key answers false for the key that it inherits.

**Tests.** In `KeyChangeSiteTest`, delete `testWritingTheKeyAlreadyInEffectChangesNothing` and `testWritingAKeyThatIsNotInEffectChangesSomething`, and the constant `UNUSED_KEY`. Keep `testEachSiteAnswersTheKeyInEffectThere`, `testCasesCoverEveryKindOfSite` and the test of the inheriting line. Rename the last one to say that a line that inherits its key is in the inherited key, and that this key is no change. Correct the class Javadoc. Write no test of the forbidden call.

**Guides.** `guides/subsystems/key-changes.md`.

**Result:** Before, nothing told a programmer that a key edit must not be given the key that is already in effect at its place. Such an edit at a new position adds a key change that draws nothing, and the app then refuses to open the saved file. Now the description of the method that makes a key edit forbids that key and gives the reason. The description of the question "would this key change anything?" now says that the answer is no for the key already in effect, and that no key edit may then be made.

The app acts as it did before. Its one caller, the key dialog, already obeys the rule: when the user presses OK, the dialog first asks whether the key differs, and closes without an edit when it does not. Every test that makes a key edit also gives it a different key.

Two tests are deleted, because they only repeated the one-line comparison that they checked. The test that each place gives the correct key stays, and so does the test of a line that inherits its key, under a name that says what it checks. The guide needed no change, because it does not say which keys an edit accepts. Nothing has been compiled or run yet. The IDE inspections found no errors in the changed files.

## ✅ Fix 2: The key dialog names the line that is full

**Agent:** opus, medium

**Place.** `KeyEditFitCalculator.fits` in `main/layout/KeyEditFitCalculator.java`, and `KeyChangeDialogController.validate` with its two refusal methods in `main/ui/dialog/`.

**What is wrong.** When a key change in the middle of a line does not fit, the alert always says that "this line" has no room. The full line can be one below, which inherits the new key or gains an accidental.

**Change.** The check answers which line is full, and the controller chooses the text. Replace the boolean `fits` with `judge`, which answers an enum nested in `KeyEditFitCalculator` with four values:

| Value | Meaning | Text for a line's own key | Text for a key change in the middle of a line |
|---|---|---|---|
| `FITS` | every line has room | none | none |
| `EDITED_LINE_FULL` | the line that the key is written on has no room | `ERROR_LINE_FULL_KEY_CHANGE` | `ERROR_LINE_FULL_ELEMENT` with the label of a key change |
| `OTHER_LINE_FULL` | another line of `KeyEdit.lines()` has no room for the key signature or cautionary that the edit gives it | `ERROR_LINE_FULL_KEY_CHANGE` | `ERROR_LINE_FULL_KEY_CHANGE` |
| `ACCIDENTALS_FULL` | a line outside `KeyEdit.lines()` has no room for the accidentals that the edit adds to it | `ERROR_LINE_FULL_OTHER_LINE` | `ERROR_LINE_FULL_OTHER_LINE` |

- The title stays `ALERT_TITLE_LINE_TOO_FULL`. All strings exist, so add none.
- `AccidentalFitGate.judge` already separates the last value: it answers its own `OTHER_LINE_FULL` for a line outside the edit's lines. It evaluates the check of the edit's lines exactly once, so that check can say which line it found full. Do not change the other callers of `AccidentalFitGate.judge`.
- When several lines are full, the first one in song order decides between the two middle values.
- `KeyEdit.lines()` holds only lines that the edit changes. `KeyEdit` must answer which line the key is written on, if the calculator cannot get it otherwise.

**Contracts.** State each value of the enum as in the table, without its text. In the controller, the class Javadoc and the Javadoc of `validate` say that a refusal names the line with no room: "this line" only for the line that holds the key change, and the accidentals when they are what does not fit. Correct or delete the Javadocs of the refusal methods.

**Tests.** Make the calls in `KeyEditFitCalculatorTest` compile with the new answer. The section *Fix 19* writes the test of the texts.

**Guides.** `guides/conventions/dialogs.md`, `guides/conventions/strings.md`, `guides/subsystems/key-changes.md`, `guides/subsystems/horizontal-spacing.md`.

**Result:** Before, the check of a key edit answered only yes or no, so the key dialog had to guess which line was full. For a key change in the middle of a line, it always said that there is not enough room on "this line", also when the full line was a different one. For example, a user could add a key change to a line with much free space, and the app refused it because the next line had no room for the new key signature. The alert then sent the user to the wrong line.

Now the check answers which line is full, and the alert agrees with it:

- The line that holds the key change is full: the alert says that "this line" has no room for the key change.
- Another line is full because of the key signature that the edit gives it: the alert says that the key change would push one or more lines past the right margin.
- Another line is full because the edit adds accidentals to it: the alert says that a line has no room for the accidentals.

A change to a line's own key gives the second text for the first two cases, as before. It now gives the third text when accidentals are the cause; before, it gave the second one. Which edits the app refuses did not change.

One thing is not in the section. The text "not enough room on this line for this …" was put together in two places, the key dialog and the alert for an element that does not fit. Both now get it from one new method, `FitRefusals.elementDoesNotFit` in `main/ui/FitRefusals.java`. The guides needed no change, because none of them says which line a refusal names. No test checks the texts yet; *Fix 19* adds one. Nothing has been compiled or run yet. The IDE inspections found no errors in the changed files.

## ✅ Fix 16: Test that a full line outside the edit does not refuse it

**Agent:** opus, medium

**Place.** `test/layout/KeyEditFitCalculatorTest.java`.

**What is wrong.** `testAnEditThatFitsOverAnInheritingLineFitsWhenThatLineHasAKeyOfItsOwn` and `testALineInheritingTheEditedKeyIsMeasuredAndCanRefuseTheEdit` pass also when the code measures a line that the edit does not change.

**Change.** Delete both tests, the measurement in `@BeforeAll`, and each record, helper and constant that only they use. The table `keyEditCases` covers an inheriting line that refuses the edit.

Add one parameterized test of `KeyEditFitCalculator.judge`: an edit is accepted although the song holds a too full line that the edit does not change. The rows:

- A change to the own key of the first line. The second line has a key of its own and is too full.
- A key change inserted in the middle of the second line. The first line is too full.
- A change of a key change on the first line, with a later key change on that line. The second line inherits the key of the later one and is too full.

Each row uses a line width at which the edited line fits after the edit and the other line does not fit. Assert in the test that the other line does not fit, so that the fixture cannot miss its case. No note of the full line may gain an accidental from the edit.

Correct the class Javadoc: the edit is judged on the lines that it changes, and only on those.

**Guides.** `guides/subsystems/key-changes.md`.

**Result:** The two deleted tests compared the answers for two songs over many line widths. They also passed when the check measured a line that the edit does not change, so nobody would have noticed if the app began to refuse a key change because some other line was already too full.

One test with three rows replaces them: a new key for the first line, a key change inserted in the second line, and a swapped key change that a later one on the same line follows. In each song the line that the edit does not change holds 24 notes, and the line width is 40 staff spaces, which is too narrow for it. The test first asserts that this line does not fit, and then that the edit is accepted. If the check measured that line, the edit would be refused and the test would fail.

No note of the full line can gain an accidental. In the first and third rows, a key of its own or a later key change stands between the edit and the full line and ends the effect of the edit. In the second row, the full line comes before the edit.

The line width comes from the spacing rules and not from a run, because a fix agent runs no test. The final check runs this test for the first time.

## ✅ Fix 23: The measurement table claims only what it shows

**Agent:** sonnet, medium

**Place.** `test/layout/KeyEditFitCalculatorTest.java`, the test `testAKeyEditIsAcceptedExactlyWhereTheSongItLeavesFits` and the class Javadoc.

**What is wrong.** `KeyEditFitCalculator.judge` judges only the lines that the edit changes. The test name says that an edit is accepted exactly where the whole song fits, which is true only because no row has another full line. The class Javadoc says that every kind of key edit is measured, and nothing asserts it.

**Change.**

- Rename the test to say that an edit is accepted exactly where every line that it changes fits.
- State in the Javadoc that in each song of the table, the edit changes every line that can overflow, so the whole song is the measure.
- Add a test that the rows use every type of `KeyChangeSite.class.getPermittedSubclasses()`. Take the type of a row from the site that the row builds. `KeyChangeSiteTest.testCasesCoverEveryKindOfSite` shows the form.

**Result:** The test that compares the query with the song the edit leaves was named as if it judged the whole song. It is now `testAKeyEditIsAcceptedExactlyWhereEveryLineItChangesFits`, which says what it checks. A new test, `testCasesCoverEveryKindOfSite`, builds the site of each row and fails if a kind of key change site (a line's own key, an existing key change, a new position) has no row, so the claim that every kind is measured is now asserted. The Javadoc already said, from fix 16, that the whole song is the measure where the edit changes every line that can overflow, so it was not changed. Nothing was compiled or run.

## ✅ Fix 19: Test that a key change that does not fit is refused

**Agent:** opus, medium

**Place.** `test/ui/dialog/KeyChangeDialogControllerTest.java`.

**What is wrong.** The contract of `KeyChangeDialogController` says that an edit that cannot be drawn is refused before it is written, and which line the refusal names. No test expects a refusal.

**Change.** Add one parameterized test. Each row has a song, a line width, a place, a key and the expected message. It calls `controller.ops().validate()` and asserts that the result is invalid, with the title `ALERT_TITLE_LINE_TOO_FULL` and the message of the row:

| Place | Line with no room | Message |
|---|---|---|
| a line's own key | the edited line | `ERROR_LINE_FULL_KEY_CHANGE` |
| an existing key change | the edited line | `ERROR_LINE_FULL_ELEMENT` with the label of a key change |
| a new position | the edited line | `ERROR_LINE_FULL_ELEMENT` with the label of a key change |
| an existing key change | a line below that inherits the key | `ERROR_LINE_FULL_KEY_CHANGE` |
| an existing key change or a new position | a line below that only gains an accidental | `ERROR_LINE_FULL_OTHER_LINE` |
| a line's own key | a line below that only gains an accidental | `ERROR_LINE_FULL_OTHER_LINE` |

Assert that the rows use every type of `KeyChangeSite.class.getPermittedSubclasses()`. A line gains an accidental without a new key when it has a key of its own and takes over an accidental from the line before it. `AccidentalFitGateTest` has a song in which a change on one line fills another one. If the edit of a line's own key cannot produce the last row, leave it out and say so in the **Result:**.

State the refusals in the class Javadoc of the test.

**Guides.** `guides/subsystems/key-changes.md`, `guides/subsystems/accidentals.md`, `guides/conventions/dialogs.md`.

**Result:** Before, no test expected the key dialog to refuse a key change. If the dialog accepted a key change that has no room, or named the wrong line, nobody would have noticed until a user saw it.

Now one test with seven rows asks the dialog to check a change to seven sharps in a song where one line has no room to spare. It expects a refusal with the exact title and text of the table above. The row "an existing key change or a new position" became two rows. A second test fails if a kind of key change site has no row.

The last row of the table is possible, so it is included. The second line has seven sharps as its own key. When the first line also gets seven sharps, the second line no longer needs a key of its own and inherits it. A natural on the first line then stays in force across the line break, and the first note of the second line must show a sharp to cancel it. The second line gains an accidental, and its key signature does not change.

Two things are different from the section:

- A row does not state a line width. It names the line that must be full, and the test finds the narrowest width at which that line fits before the edit. `AccidentalFitGateTest` already had a private method for this. It is now `narrowToFit` in the shared test helper `test/layout/LineLayouts.java`, and both tests use it.
- `KeyChangeDialogControllerTest` now uses the text measurement of `LineLayouts` instead of a copy of its own, so the width is found with the same measurement that the dialog gets.

Nothing has been compiled or run yet. The IDE inspections found no errors in the three changed files.

## ✅ Fix 24: Test all four undo names of a key edit

**Agent:** sonnet, medium

**Place.** `KeyChangeDialogController.label` in `main/ui/dialog/`, and the test `testALineKeyChangeIsNamedAddOrChangeByWhetherTheLineHadAKeyOfItsOwn` in `test/ui/dialog/KeyChangeDialogControllerTest.java`.

**What is wrong.** The Undo menu names a key edit "Add" or "Change". The test covers the two names of a line's own key, and no Javadoc states the rule for all four.

**Change.**

- `label()`: the name says whether the notator added a key or changed one: "Add" for a new key change and for a line that had no key of its own, "Change" for an existing key change and for a line that had one.
- Put the place in each row of the test, in place of the line index. Add a row for an inserted key change ("Add") and one for an edited key change ("Change"). Rename the test to cover every key edit.

**Result:** Before, the test checked the Undo name only for a line's own key: "Add" when the line had no key of its own, "Change" when it had one. The names for an inserted key change and for an edited key change were never checked, and no Javadoc stated the rule.

Now the test has four rows, each naming its song, its place and the key it writes: a line that inherits its key and an inserted key change are named "Add", and a line with its own key and an edited key change are named "Change". The test is renamed `testAKeyEditIsNamedAddWhenItAddsAKeyAndChangeWhenItChangesOne`. `label()` has a Javadoc that states the rule. Its code already followed the rule, so only the Javadoc changed. The edited-key-change row writes two sharps, because writing the key it already has would change nothing and make no edit. Nothing was compiled or run.

## ✅ Fix 18: The key dialog controller holds its line once

**Agent:** sonnet, low

**Place.** `main/ui/dialog/KeyChangeDialogController.java`.

**What is wrong.** The field `line` stores what `site.line()` answers.

**Change.** Delete the field. `commit` uses `site.line()`. `label()` matches `KeyChangeSite.LineKey(var line)` and passes the line to `lineKeyLabel`.

**Result:** The controller kept a copy of the line that its site already answers. It now keeps only the site, and asks the site for the line when it commits. The Undo menu label for a line key is worked out from the line the site holds, so the behavior is the same. Nothing was compiled, as the section on the final check requires.

## ✅ Fix 4: Each edit that moves a key runs its own steps

**Agent:** opus, medium

**What is wrong.** A paste at the start of the song, the deletion of a line and the deletion of a selected range each have steps that must run in a fixed order. `ScoreViewController` runs them, and only prose in Javadocs states the order. A caller that leaves out a step produces a key change that restates the key before it, and a load refuses such a file.

**Paste.** `main/ui/clipboard/Fragment.java`, `main/ui/clipboard/FragmentPaste.java`, `main/dom/Line.java` and `main/ui/component/ScoreViewController.java`:

- `Fragment.Reduction` gets a third component, the `StaffElementRun.LeadingBars` that were dropped. It is null when none were.
- `Reduction.withoutLeadingBars()` returns a `Reduction`. It is the same one when the fragment does not start with a barline. Delete `LeadingBarDrop`. Its Javadoc links `Line`, which the file imports, without the package name.
- `FragmentPaste.paste` gives the line the key of the dropped barlines as its first step, before it reads any key of the line.
- Rename `Line.adoptDroppedLeadingBars` to `adoptKeyOfDroppedLeadingBars`. It takes the body of the private `adoptKeyAndReport`, which goes. `Line.removeLeadingBars` calls it.
- `ScoreViewController`: delete `landFragment`. `projectedPaste` takes the reduction in place of the two values that it reads from it. The landing calls `FragmentPaste.paste` and then the step for the starting mark. The branch that removes a leading breath mark keeps the other components of the reduction.

Contract of `FragmentPaste.paste`: delete the sentence that says the caller has already made the key the line's own. State that at the start of the song, the fragment is also reduced by `Reduction.withoutLeadingBars`. Add:

- `@effects` when the reduction dropped barlines, `line`'s own key is the key that they moved, if they moved one, and the first entry of the report names them.

`Line.adoptKeyOfDroppedLeadingBars` is public, because the paste is in another package. It keeps its precondition: called before the rest of the run lands, or before the barlines are removed.

**Deletion of a line.** `Song.deleteLine` computes `KeyChangeStranding.ofLineDeletion` before any change, sweeps it, and then does what it does now. The controller keeps only the question about the starting mark, the call and the step of the starting mark. `Song.removeLine` does not change, because undo and redo call it. Contract: replace the paragraph that tells the caller to sweep with `@effects` each key change that the deletion leaves restating the key before it is removed, on every line that the moved key reaches.

**Deletion of a range.**

- Move `ScoreViewController.deletionStranding` to a factory `KeyChangeStranding.ofRangeDeletion(Line, EffectiveRange)`, beside the others, with a Javadoc in their form.
- Add `Line.deleteElements(EffectiveRange)`, which computes that stranding before any change, sweeps it, and calls `deleteRange`. Contract: `@effects` as `deleteRange`, and each key change that the deletion leaves restating the key before it is removed, on this line and on every line that the moved key reaches.
- `ScoreViewController.deleteSelectedRange` calls it in place of the sweep and `deleteRange`.
- `deleteRange` stays for the paste, the rules and `ElementSubstitution`. Its Javadoc keeps the precondition and names `deleteElements` as the deletion that an edit makes.

Correct each comment that says a stranding is computed before the bracket opens.

**Tests.**

- `StrandedKeyChangeRemovalTest`: the line-deletion case calls `song.deleteLine` alone. Add a case for `Line.deleteElements`: the deletion of the key change on one line strands the key change on the next line. The test finds the stranded key change as the first one on its line, so it must stand on another line than the deleted one.
- `SongStartRuleTest`: `testTheKeyOfBarsDroppedFromARunBecomesTheKeyOfTheLineTheRunLandsOnAndIsReported` pastes a fragment that starts with the barline and the key change, through `withoutLeadingBars` and `FragmentPaste.paste`. It asserts the elements of the line, its key and the report. Correct the class Javadoc.
- `FragmentTest`: the test that calls `withoutLeadingBars` reads the reduction. Assert that it holds the dropped barlines.
- `PasteSpanReconciliationTest` and `StrandedKeyChangeRemovalTest` build a `Reduction` with the new component.

**Plan.** In `plans/design-pass-12d/record.md`, the target list names `adoptDroppedLeadingBars`. Give it the new name. Leave `plans/design-pass-12d/findings-3.md` as it is, because it records what was decided.

**Guides.** `guides/subsystems/clipboard.md`, `guides/subsystems/key-changes.md`, `guides/subsystems/undo.md`, `guides/subsystems/change-report.md`.

**Result:** Before, the controller of the score had to run extra steps around three edits. It had to remove the key changes that a deletion makes redundant before it deleted a line or a range, and it had to give the first line its new key before a paste. Nothing but prose told a new caller to do this, and a caller that forgot produced a song that does not load again. Now the paste, the deletion of a line and the deletion of a range each do all of their own steps, so a caller cannot leave one out. The app acts as it did before.

The test of a line deletion now calls only the deletion. A new case deletes a key change on one line and checks that the key change it makes redundant on the next line goes too. The test of a paste at the start of the song now makes a real paste and checks the notes, the key and the report. The fragment test also checks which barlines were dropped.

Two things go past the section. The contract of `Line.deleteRange` also allows a caller to remove its own line's redundant key changes after the deletion, with the indices shifted, because the paste does that. `guides/subsystems/key-changes.md` has one new rule: the removal belongs in the operation that makes the edit, never in the controller. The other three guides needed no change, because none of them describes these steps.

Nothing has been compiled or run yet. The IDE inspections report no error in the changed lines. They report two errors in lines of `PasteSpanReconciliationTest` that this fix did not change, both on a call to `containsExactlyInAnyOrder`.

## ✅ Fix 13: One statement of the order of the report entries

**Agent:** sonnet, low

**Place.** The Javadoc of `Line.removeLeadingBars` in `main/dom/Line.java`.

**What is wrong.** It promises that the report has one entry for the barlines, before the entries of the spans that go with them. `SongStartRule.removeLeadingBars` states the same promise, and is its one production caller.

**Change.** Delete that sentence from `Line.removeLeadingBars`, and keep the `@return`. The contract of `SongStartRule.removeLeadingBars` does not change.

**Result:** The Javadoc of `Line.removeLeadingBars` used to promise the order of the report entries, as `SongStartRule.removeLeadingBars` does. It now holds only the `@return`, so the promise is stated once, in `SongStartRule`.

## ✅ Fix 17: No final double barline can be inserted in an edit

**Agent:** sonnet, medium

**Place.** `TerminalMaintainer.checkTerminalPolicyForInsertion` in `main/dom/TerminalMaintainer.java`, its caller `Line.addElement(int, StaffElement)`, and `testAFinalDoubleBarlineMayBeAppendedToTheLastLine` in `test/dom/LineTest.java`.

**What is wrong.** The check accepts a final double barline behind the last element of the last line. That line already ends in the terminal of the song, so it then holds two. The test asserts that this is allowed.

**Change.**

- While the policy is enforced, refuse every inserted `FINAL_DOUBLE_BARLINE`. The message says that a final double barline cannot be inserted, because only the song places its terminal. The method takes the incoming type alone.
- Keep the bypass, which covers the moves of the terminal, a load, a suspension and a replay. The checks for a replacement and a removal do not change.
- Delete the test, and the clause of the class Javadoc about "the one final double barline the policy allows". Remove imports that then have no reader.

**Result:** Before, an edit could append a final double barline behind the last element of the last line, which left that line holding two. Now every inserted final double barline is refused while the policy is enforced, with a message that only the song places its terminal. A load, a suspension, a replay and the song's own moves of the terminal are not affected. The check takes only the incoming type. The test that allowed the append, its unused import and the clause of the test class Javadoc are removed.

## ✅ Fix 22: No test of the checks on the song's ending

**Agent:** sonnet, low

**Place.** `test/dom/LineTest.java`: the record `TerminalEdit`, `terminalEdits` and `testAnEditThatBreaksTheTerminalPolicyThrows`.

**What is wrong.** The six cases call the line directly to break the rule for the terminal, and expect an exception. No file and no user action reaches that check, so it gets no test.

**Change.** Delete the test, its record and its cases, and the sentence of the class Javadoc about an edit that breaks the terminal policy. Delete `twoLineSong`, if no test uses it. Keep `lastLine` and `terminalIndex`, which the test of an append uses. The checks in `TerminalMaintainer` stay.

**Result:** `LineTest` had a parameterized test that broke the song's ending rule six ways by calling the line directly, and expected an exception; nothing a user or a file can do reaches that check. The test, its record, its cases, the `twoLineSong` fixture, the class Javadoc sentence about it and two imports that became unused are deleted. `lastLine` and `terminalIndex` stay for the append test. The checks in `TerminalMaintainer` are unchanged. Nothing was compiled, as the final check does that.

## ✅ Fix 15: A contract for changing the song's ending

**Agent:** opus, medium

**Place.** `Song.canReplaceTerminal` and `Song.replaceTerminal` in `main/dom/Song.java`, and the two methods of the same names in `main/dom/TerminalMaintainer.java`.

**What is wrong.** The methods have no Javadoc, although `TerminalReplacementTest` tests their promises and `ElementTypeAction` relies on one of them. Both compare the new type with the current one.

**Change.**

- `Song.canReplaceTerminal`: `@return` false when the song already ends with that type.
- `Song.replaceTerminal`:
  - `@effects` the song ends with a barline of `incomingType`, which carries the annotation of the barline it replaces, with its hand-placed offsets
  - `@effects` nothing changes, and nothing is recorded, when the song already ends with that type
- `TerminalMaintainer.replaceTerminal` asks `canReplaceTerminal` in place of its own comparison.

**Result:** The two methods that change the barline at the end of the song stated no promise, so a reader could not tell whether an annotation on that barline survives, or what happens when the song already ends with the requested barline. `Song.replaceTerminal` now promises that the new barline carries the old one's annotation with its hand-placed offsets, and that asking for the barline that is already there changes and records nothing. `Song.canReplaceTerminal` states when it answers no. The rule for "already ends with that type" was written twice, and is now written once, in `TerminalMaintainer.canReplaceTerminal`. The app acts as before.

## ✅ Fix 20: Test that a changed ending keeps its annotation as it was

**Agent:** sonnet, medium

**Place.** `testTheTerminalBecomesTheIncomingTypeAndKeepsItsAnnotation` in `test/dom/TerminalReplacementTest.java`, and `test/dom/TerminalMoveTest.java`.

**What is wrong.** The contract of `Song.replaceTerminal` is that the new barline carries the annotation of the old one, with its hand-placed offsets. The test checks only that there is an annotation, so a changed text or lost offsets would pass.

**Change.** Give the annotation both hand-placed offsets. Assert its text and both offsets on the new barline. `TerminalMoveTest` builds and asserts the same thing, so move that into shared helpers in the test tree, one that builds the annotated barline and one that asserts the annotation, and use them in both classes.

**Result:** The replacement test used to give the ending an annotation with no hand-placed offsets and checked only that some annotation was there, so a changed text or lost offsets would have passed. Now the ending carries an annotation with both offsets, and the test checks the text and both offsets on the new barline. The new test helper class `AnnotatedTerminals` (in the dom test tree) holds the builder and the assertion, and `TerminalMoveTest` uses it too instead of its own copy. Nothing was compiled or run, as the instructions require.

## ✅ Fix 21: The test of a key's reach uses the recorded change

**Agent:** opus, medium

**Place.** `ReachCase`, `reachCases` and `testAKeyMoveReachesTheOriginAndEveryLineInheritingPastIt` in `test/dom/InheritanceChainTest.java`.

**What is wrong.** `KeyInheritance.keyMoveReach` takes a record that the song made of an edit. Each row makes the edit and then builds a record by hand, so a record with a wrong line would not fail the test. The name says that every inheriting line is reached, and two of the four rows expect no line.

**Change.**

- Each row makes its edit and says which record of the delivered batch it asks about. Take the batch from `BatchReplay.BatchRecorder`, and dispose the recorder in `finally`.
- Move the two rows that expect no line into a test named for that result.
- Name the remaining test for the contract: the line that the move is felt from, the line before it when its cautionary changes, and every line that inherits past it.
- Correct the Javadoc of `ReachCase`.

**Guides.** `guides/subsystems/key-changes.md`, `guides/subsystems/undo.md`.

**Result:** When a key moves, the app asks which lines it must lay out again, and it asks with the record that the song made of the edit. The test used to make each edit and then write that record itself, so it would have passed even if the song had recorded the wrong line, which leaves an old key signature on the screen. Now each row makes its edit, takes the record from the batch that the song delivers, and asks with that one. A row fails if the edit delivers more than one batch, or if the batch does not hold exactly one record of the kind that the row asks about. The two edits that reach no line have a test of their own, and each test is named for what it promises. The edit and the choice of record are in a new test record, `RecordedEdit`, which both tests use, so `ReachCase` now holds only a `RecordedEdit` and the expected lines. Nothing was compiled or run, as the instructions require. The IDE inspections show no error.

## ✅ Fix 25: Test the reach of every change that can move a key

**Agent:** sonnet, medium

**Place.** `reachCases` in `test/dom/InheritanceChainTest.java`.

**What is wrong.** The contract of `KeyInheritance.keyMoveReach` covers every edit that moves a key. The rows cover a line's own key, an inserted key change and a line deletion that reaches nothing. A wrong answer leaves an old key signature on the screen.

**Change.** Add these rows over `fiveLineSong()`. The indices are those of the song after the edit:

| Edit | Lines reached |
|---|---|
| an empty line inserted at index 2 | 1, 2, 3 |
| the key change on line 1 deleted, with its barline | 1, 2 |
| the key of the key change on line 1 changed in place | 1, 2 |
| line 1 deleted | 0, 1 |
| the own key of line 0 changed | 0, 1, 2 |

Derive each expected list again from the contract before you write it. Write no row for a replaced key change, because `StaffElementRun.canReplaceElementAt` refuses one.

**Guides.** `guides/subsystems/key-changes.md`.

**Result:** When a key moves, the app asks which lines it must lay out again, and a wrong answer leaves an old key signature on the screen. The test used to cover only a line's own key and an inserted key change. It now also covers an empty line inserted, a key change deleted, a key change edited in place, a line deleted, and the own key of the first line changed. Each row makes the edit, takes the record the song made, and checks the lines against the contract. I derived each list again from the contract and all five matched the table, so the table needed no change. Nothing was compiled or run, as the instructions require. The IDE inspections show no error.

## ✅ Fix 26: Test a key edit on a line after the first

**Agent:** opus, medium

**Place.** `test/dom/KeyEditTest.java`.

**What is wrong.** `KeyEdit.walk` predicts the accidentals that a key edit leaves. All cases edit the first line, so nothing tests the prediction where the edit has a line before it.

**Change.** Put the index of the edited line in `KeyEditCase`. Add one row for each type of `KeyChangeSite`, on the second of three lines. The first line ends with an accidental in force at a staff position that the second line uses in front of any key change. The third line inherits. The test requires that the edit changes the accidental state of some note.

**Guides.** `guides/subsystems/accidentals.md`, `guides/subsystems/key-changes.md`.

**Result:** Before a key edit is made, the app predicts which accidentals it will leave, and uses them to decide whether the line still fits. The test of that prediction used to edit only the first line of a song. Three new cases edit the second of three lines: a new key for the line, a new key change inserted in the line, and a key change deleted from it. In each, the first line ends with a flat E and a flat F that the second line still sounds, and the third line takes its key from the second. Each case makes the prediction, makes the edit, and checks that every note has the accidental that was predicted. An accidental carried over a line break wrongly, or lost at one, now fails the test.

The first line leaves two flats in force and not one. The second line uses the F in front of its key change, as the section asks. It uses the E only behind the key change that is deleted, because only then does the prediction have to look back to the first line. Only the cases for the new line key and the deleted key change depend on that flat for the notes they predict. An inserted key change ends every accidental in force, so its case checks instead that the note in front of it keeps its flat, and that the prediction names the correct line. Nothing was compiled or run, as the instructions require. The IDE inspections show no error.

## ✅ Fix 7: The start of a projected line names its kind

**Agent:** sonnet, low

**Place.** The private record `Start(Key key, boolean isOwn)` in `main/dom/ProjectedLine.java`.

**What is wrong.** A bare `true` or `false` says whether the line's starting key is its own or inherited.

**Change.** Make `Start` a private sealed interface with `Key key()` and two records, `Own(Key key)` and `Inherited(Key key)`. `rekeyedTo` builds `Own`, and `inheriting` builds `Inherited`. `asItStands` builds `Own` when the line has a key of its own, and `Inherited` with its running key otherwise. `ownKey()` matches `Own`.

**Result:** A projected line's starting key carried a bare true or false to say whether the line owns it. It now carries one of two named kinds, `Own` or `Inherited`, and `ownKey()` returns the key only for `Own`. Behavior is unchanged. Nothing was compiled or run.

## ✅ Fix 33: One statement of when a line's own key counts

**Agent:** opus, medium

**Place.** `Line.normalizedOwnKey` in `main/dom/Line.java`, `ProjectedSong.ownKey` in `main/dom/ProjectedSong.java`, and `main/dom/RedundantKeyRule.java`.

**What is wrong.** The rule that an own key equal to the inherited key counts as none is written in both methods.

**Change.**

- Add a static, package-private operation to `RedundantKeyRule` that takes the own key and the inherited key, both nullable, and answers the own key that the line keeps. It answers null when the own key is null or equals the inherited key. The inherited key is null when nothing precedes the line, and the line then keeps its own key. State those null meanings in its Javadoc.
- `Line.normalizedOwnKey` and `ProjectedSong.ownKey` call it. `ProjectedSong.ownKey` still returns at once when the own key is null or the line is the first one, because the key at the end of the line before takes a walk, and line 0 has no line before it.

**Plan.** In `plans/design-pass-12e/findings-3.md`, add to item 4 that the edits `Song.insertEmptyLine` and `Song.removeLine` give the first line its key, so `KeyInheritance.settleFirstLine` no longer asks `repairsItself()`. `plans/design-pass-12d/record.md`, under *Findings raised*, states the point. Change no code for it.

**Guides.** `guides/subsystems/key-changes.md`.

**Result:** A line keeps a key of its own only where the key changes, so an own key equal to the key the line inherits counts as none. Two methods each made that comparison: one when a line is given a key, and one when the app predicts what an edit will do. Both now ask `RedundantKeyRule.keptOwnKey`, so a change to the rule reaches the edit and its prediction together. The app acts as before. The guide already names `RedundantKeyRule` and needed no change. In `plans/design-pass-12e/findings-3.md`, item 4 now covers the first line's key, and its count of retired mode checks went from three to four, in the item and in the table at the top. Nothing was compiled or run.

## ✅ Fix 11: The prediction of accidentals states its result

**Agent:** sonnet, low

**Place.** `KeyEdit.walk` in `main/dom/KeyEdit.java` and `ProjectedEdit.walk` in `main/dom/ProjectedEdit.java`.

**What is wrong.** The Javadoc of both says only "Touches no note." A caller cannot learn that the result can name notes on lines that the edit does not hold.

**Change.** Write on both: "Touches no note." and `@return` the accidental state of each note whose state the edit changes, as it will be once the edit lands; the notes can be on lines that this edit does not hold.

**Result:** The Javadoc of `walk()` on `KeyEdit` and on `ProjectedEdit` said only that it touches no note. Both now also say what it returns: the accidental state of each note whose state the edit changes, as it will be once the edit lands, including notes on lines the edit does not hold. No behavior changed.

## ✅ Fix 12: A projection keeps the terminal last

**Agent:** sonnet, low

**Place.** The class Javadoc of `ProjectedLine` in `main/dom/ProjectedLine.java`.

**What is wrong.** `effectiveElementCount` is right only when the edit leaves the song's terminal in place and adds nothing behind it. Nothing says so.

**Change.** Add to the class Javadoc: the edit leaves the song's terminal, when the line holds it, as the last element.

**Result:** The class Javadoc of `ProjectedLine` did not say that the element count it reports assumes the song's terminal stays last. It now says the edit leaves the song's terminal, when the line holds it, as the last element. No behavior changes.

## ✅ Fix 14: The rules for repeats state each fact once

**Agent:** sonnet, low

**Place.** The Javadoc of `RepeatSections` in `main/dom/RepeatSections.java`.

**What is wrong.** Two facts are each stated more than once: that a nested opener is not also reported as never closed, and what happens when a song starts with a closing repeat.

**Change.** No promise changes.

- End the last rule of the list after "unless it is nested".
- Delete the rule about a song whose first element is a `:|` or `:|:`. The rule for the song start, and the last `@invariant` of `sectionStart`, state it.
- Delete the Javadoc of `unclosedOpeners()`.
- Keep the class `@invariant` that no nested opener is an unclosed one.

**Result:** The `RepeatSections` Javadoc said twice that a nested opener is not also reported as never closed, and said twice what a leading closing repeat does. Each is now said once: the list rule ends after "unless it is nested", the leading-closer rule is gone (the song-start rule and the `sectionStart` invariant cover it), and `unclosedOpeners()` has no Javadoc. No behavior changed.

## ✅ Fix 8: The load step for leading barlines states only its own facts

**Agent:** sonnet, low

**Place.** `main/dom/LeadingBarLoadPass.java`.

**What is wrong.** Its Javadocs repeat promises of `SongStartRule.removeLeadingBars`, which can then change without them.

**Change.** The class Javadoc is its first sentence, and a link to `SongStartRule` as the rule. Delete the rest of its second paragraph. In the Javadoc of `run`, delete the first sentence, and keep the `@param` and the `@effects as` link.

**Result:** The class and `run` Javadocs of `LeadingBarLoadPass` used to repeat what `SongStartRule.removeLeadingBars` promises, so they could drift from it. The class Javadoc now says only that it removes leading barlines of a freshly parsed song by the rule of `SongStartRule`, and `run` keeps its `@param` and `@effects as` link. No behavior changed.

## ✅ Fix 31: The line that ends an inheritance chain states its condition

**Agent:** sonnet, low

**Place.** The record `KeyInheritance.InheritanceChain.Stop` in `main/dom/KeyInheritance.java`.

**What is wrong.** The record `Inheritance` states that its line establishes no key of its own. `Stop` does not state the opposite condition of its line.

**Change.** Add `@param line` establishes a key of its own, in front of the `@param inheritedKey`.

**Result:** The Javadoc of `Stop` said nothing about its line. It now says the line establishes a key of its own, the opposite of what `Inheritance` states, so a reader sees why the chain ends there. Documentation only; no behavior changed.

## ✅ Fix 28: Two comments name the step that settles the keys

**Agent:** sonnet, low

**Place.** The comment above `lineStartMeasureIndex` in `main/io/musicxml/MeasureMapper.java`, and `assertInheritedKeyChainInvariant` in `test/UnitTest.java`.

**What is wrong.** The comment names `KeyInheritance.rebuildAfterParsing`, which is private. The Javadoc in `UnitTest` says that a reader works under suspended mutation tracking, which is not how a load works, and tells callers when to use a method that only `assertKeyPropagationInvariant` calls.

**Change.** The comment names `KeyInheritance.settleAfterParsing`. `assertInheritedKeyChainInvariant` becomes private, and its Javadoc loses its second paragraph.

**Result:** The comment in `MeasureMapper` named a private method that no reader can call; it now names `KeyInheritance.settleAfterParsing`, the step a load runs. The test helper `assertInheritedKeyChainInvariant` was public with a Javadoc that described load behavior wrongly; it is now private, and its Javadoc states only what it asserts. Nothing else called it, so no behavior changes.

## ✅ Fix 27: Two assertions that a reader can follow

**Agent:** sonnet, low

**Place.** `testALineWhoseOwnKeyEqualsItsInheritedKeyLoadsWithNoKeyOfItsOwn` in `test/dom/KeyInheritanceLoadTest.java`, and `replacementCase` in `test/dom/ProjectedEditTest.java`.

**What is wrong.** The first asserts `report().isEmpty()` with `isTrue()`, so a failure does not name the reported change. The second writes the index `2` twice.

**Change.** Assert that `loaded.report().changes()` is empty. Give the index a constant named for the element at it, the note behind the barline.

**Result:** The load test now asserts that the report's change list is empty, so a failure prints the reported changes instead of "expected true". In `replacementCase` the index 2 is one local named `noteBehindTheBarline`, used for both the projected edit and the direct replacement. It is a local variable, not a class constant, because only that one case uses it. No behavior changed. Nothing was compiled or run.

## ✅ Fix 10: The register names the types that exist

**Agent:** sonnet, low

**Place.** The row for pass 12d in `plans/design-pass-register.md`.

**What is wrong.** The row lists `SongStart`, which no longer exists, and says that the pass resumes at step 3.

**Change.** Remove `SongStart` from the list of types. Replace the last sentence of the notes with one that says that `plans/design-pass-12d/record.md` holds the progress of the pass. Change no other row.

**Result:** The register row for pass 12d listed `SongStart`, a type that no longer exists, and said that the pass resumes at step 3. It now omits `SongStart`, and its last sentence points to `plans/design-pass-12d/record.md` for the progress of the pass. No other row changed.

## ✅ Fix 34: The key dialog controller declares no logger

**Agent:** sonnet, low

**Place.** The field `LOG` in `main/ui/dialog/KeyChangeDialogController.java`.

**What is wrong.** Nothing in the class uses the field. It suggests that the key dialog writes to the log, and it does not.

**Change.** Delete the field and the imports of `Logger` and `LoggerFactory`.

**Result:** The key dialog controller declared a logger that nothing used, which suggested the dialog logs. The field and its two imports are deleted. Nothing else changed.

## ✅ Fix 35: No false reason for the first note of a test line

**Agent:** sonnet, low

**Place.** The comment at the start of `testARestampThatWidensAnotherFullLineIsRefusedAndLeavesEveryNoteAsItWas` in `test/layout/AccidentalFitGateTest.java`.

**What is wrong.** The comment says that the first accidental of a line hangs into the gap after the header and widens nothing, so the tested note must follow another one. `HorizontalSpacingCalculator.calculateAnchorXSs` does the opposite: it places the first note to the right by the space that its accidental takes, so the line gets wider.

**Change.** Delete the comment, and write no other one, because nothing requires a note in front of the tested one. Leave the song and the assertions as they are.

**Result:** The test carried a comment claiming that a line's first accidental widens nothing, which is false: the spacing code makes room for it, so the line gets wider. The comment is deleted and nothing replaces it. The song and the assertions are unchanged, so the test behaves as before.

## ✅ Fix 36: A test constant has the name of its note

**Agent:** sonnet, low

**Place.** The constant `D` in `test/layout/AccidentalFitGateTest.java`.

**What is wrong.** The constant holds staff position 1. `PitchClass` gives that position to the note A, and gives D the position 5.

**Change.** Rename the constant to `A`, and keep its value. Two tests of the class use it. `F`, at position 3, is correct.

**Result:** The test constant for staff position 1 was called `D`, but that position is the note A. It is now called `A`, with the same value, so the two tests that use it read correctly. Nothing the tests check has changed.

## ✅ Final check

**Agent:** opus, medium

**Unit tests.** The fixes affect more than 20 unit test classes, so run the whole unit suite with `./scripts/test.sh unit`. These classes cover the fixes: `KeyEditFitCalculatorTest`, `KeyChangeDialogControllerTest`, `KeyChangeSiteTest`, `KeyEditTest`, `ProjectedEditTest`, `AccidentalFitGateTest`, `LineDeletionTest`, `TerminalLoadPassTest`, `TerminalMoveTest`, `TerminalReplacementTest`, `StrandedKeyChangeRemovalTest`, `KeyChangeStrandingTest`, `SongStartRuleTest`, `LeadingBarLoadPassTest`, `FragmentTest`, `PasteSpanReconciliationTest`, `LineTest`, `InheritanceChainTest`, `InheritedKeyPropagationTest`, `KeyInheritanceLoadTest`, `EditRefusalTest` and `MetronomeMarksTest`.

**E2e tests.** Only the main session runs these, after the unit tests pass. Each one is affected:

- `KeyMoveStrandsKeyChangeTest.testDeletingALineRemovesTheKeyChangeItStrandsAndOneUndoRestoresBoth`: its Delete step reaches `Song.deleteLine`, which now sweeps the stranded key changes (fix 4).
- `KeyMoveStrandsKeyChangeTest.testAPastedKeyChangeThatChangesTheKeyLandsAndRemovesTheOneItStrandsAndOneUndoRestoresIt`: its paste step reaches the changed landing in `ScoreViewController` and `FragmentPaste` (fix 4).
- `KeyMoveStrandsKeyChangeTest.testALineKeyThatStrandsItsKeyChangeRemovesItAndOneUndoRestoresIt`, `KeyMoveStrandsKeyChangeTest.testAKeyChangeToTheKeyInFrontOfItIsRemovedAndTheNextLineFollowsAndOneUndoRestoresIt` and `KeyMoveStrandsKeyChangeTest.testANewKeyChangeRemovesTheOneItStrandsFurtherAlongTheLineAndOneUndoRestoresIt`: the OK step of each reaches the changed check of the key dialog, one for each place that a key can be written (fixes 1, 2 and 18).
- `SoleLineDeletionTest.testDeletingTheSoleLineShowsAFreshLineAndOneUndoShowsTheLineAgain`: its Delete step reaches `Song.deleteLine` (fix 4) and the choice of the terminal (fix 3).

**Result:** I ran the whole unit suite with `./scripts/test.sh --keep-going unit`. All 3460 tests pass after three corrections.

**E2e result:** the main session ran the six methods above once, and all six pass. No test needed a revision.

The three corrections:

- **The tests did not compile (fix 4).** Two tests, in `StrandedKeyChangeRemovalTest` and `PasteSpanReconciliationTest`, build the record of what a paste leaves out of a fragment, and they passed null for "no barlines were dropped". The record allows null there, but the compiler does not write that permission into the compiled constructor, so the null check refused the two tests. The record in `main/ui/clipboard/Fragment.java` now has a second constructor for the case where no barlines were dropped. The two tests and the two places in `Fragment` that have this case use it, so none of them passes null.
- **The test of a key change edited in place (fixes 21 and 25).** The test in `InheritanceChainTest` expected one record of a changed element. The edit delivers three, because the song also changes the accidentals of two notes to keep their pitch. The test now asks about the one record that changes a key. The lines that it expects are the same.
- **The test of a song that ends in `:|:` (fix 3).** The song in `TerminalLoadPassTest` started with `|:`. A song may not start with a barline, so the load removed that sign and reported it, and the test expected an empty report. The song now has a note before the `|:`. The test still checks that the `:|:` becomes `:|` and that nothing is reported.
