# Check fixes

- **Status:** Fixed
- **Scope:** `/check 48d481dc..HEAD` — the commits after `48d481dc`, through `cd933b34`
- **Diagnosis agent:** aaaf4b201b824a29e
- **Confirming agent:** aaa8e6c34e6381ff9

Production paths are relative to `src/main/java/songscribe/`, and test paths to
`src/test/java/songscribe/`. No fix changes what the user of the app sees or hears. Make the fixes in
the order of the sections.

## ✅ Fix 10: Delete the unused logger of the header writer

**Agent:** haiku, low

`HeaderBuilder` (`io/musicxml/HeaderBuilder.java`) has a field `LOG` that nothing reads. Delete the field
and the imports of `Logger` and `LoggerFactory`.

No test changes.

**Result:** `HeaderBuilder` declared a logger that no code used. The field and the two logger imports are
deleted, and the class now has no logging dependency. Its behavior is unchanged. A references search
found no use of the field. Imports were optimized and an error-level inspection of the file reported no
problems. Compile and tests were not run here; the final check covers them.

## ✅ Fix 11: Write the one real case of `maintainInvariant` as an `if`

**Agent:** sonnet, low

In `KeyInheritance.maintainInvariant` (`dom/KeyInheritance.java`), the `switch` over the mutation has one
real case, `LineDeletion`, and a `default` branch that holds only a comment.

Replace it with `if (mutation instanceof LineDeletion deletion)`, with the body of the case and its two
comments. Delete the `default` branch and its comment. The call of `propagateInheritedKeys` after it
stays, for every mutation.

No test changes. `InheritanceChainTest` and `InheritedKeyPropagationTest` cover the method. Guide:
`guides/subsystems/key-changes.md`.

**Result:** `maintainInvariant` used a `switch` with one real case and an empty `default`. It is now an
`if (mutation instanceof LineDeletion deletion)` with the same body and comments, and the `default` is gone.
Behavior is unchanged: `propagateInheritedKeys` still runs for every mutation. Nothing was compiled or tested,
as the final check does that.

## ✅ Fix 9: State both states in which the first line has no key

**Agent:** sonnet, medium

In `KeyInheritance.propagateInheritedKeys` (`dom/KeyInheritance.java`), the comment above the early return
for a first line with no key names only a load. The state also occurs in an edit: `Song.insertEmptyLine(0)`
puts the new line in the song, and gives it a key in the next step. The undo and the redo of that edit
pass through the same state.

- Rewrite the comment to state both cases and why the return is correct in each. In a load, the first
  line can have no key yet, and the load settles every line at the end. In an edit that puts in a new
  first line, and in its undo and redo, the first line has no key between the change of the lines and the
  change of the key, and the change of the key passes the key on. Warn that the return must not become an
  error.
- In the Javadoc of `inheritedKeyOf`, the `@return` clause must say that the answer is null when nothing
  precedes the line (line 0, or a line that is not in this song), and also while the first line has no key
  of its own: in a load that is still in progress, and inside an edit that puts in a new first line, until
  the key of that line is set.

Change no code, and no test. Guides: `guides/conventions/comments.md`,
`guides/subsystems/key-changes.md`.

**Result:** The comment above the early return in `propagateInheritedKeys` described only a load. It now
states both states in which line 0 has no key: a load, which settles every line at its end, and an edit
that inserts a new first line (with its undo and redo), where the key change that follows passes the key
on. It warns that the return must not become an error. The `@return` of `inheritedKeyOf` now says null also
holds while line 0 has no key, in both states. No code or test changed.

## ✅ Fix 12: Hold the distance of the credits in one field of the header reader

**Agent:** sonnet, medium

`HeaderMapper` (`io/musicxml/HeaderMapper.java`) holds the vertical offset of the credits in
`attributionUserYOffsetSs`, which starts at 0, and a separate `attributionOffsetRead` that says whether the
file stated it. Nothing keeps the two in agreement.

- Make `attributionUserYOffsetSs` a `@Nullable Double` that starts as null. Its meaning is: null until the
  document states an offset.
- `readAttributionOffsetOnce` returns early when the field is not null. The first offset that the file
  states still wins.
- `storedLayout()` gives 0 when the field is null.
- Delete `attributionOffsetRead` and the comment above it. The Javadoc of `readAttributionOffsetOnce`
  already says why only the first is read.

Leave the other scratch fields of the class as they are. `plans/design-pass-register.md` gives them to
pass 16.

No test changes. `HeaderRoundTripTest` and `MusicXmlSchemaTest` cover the offset. Guides:
`guides/subsystems/musicxml.md`, `guides/conventions/null-handling.md`.

**Result:** The header reader kept the credits' vertical offset in a number that started at 0, plus a
separate flag saying whether the file had stated it, and nothing tied the two together. It now keeps one
field that is empty until the file states an offset. The first stated offset still wins, and a file that
states none still gives 0. Files read the same as before.

## ✅ Fix 7: Ask the line for its song in `isPositionBlockedByTerminal`

**Agent:** sonnet, low

`PreviewElementManager.isPositionBlockedByTerminal` (`ui/component/score/PreviewElementManager.java`) takes a
`Song` and a `Line`, and a caller can pass a song that does not hold the line.

Delete the `Song` parameter, and use `line.getSong()` in the body, where `canReplaceTerminal` is called.
Change the two callers: `PreviewElementManager.trackMouse` and `PreviewElementInserter`. In `trackMouse`,
delete the local `song` if nothing else reads it.

No unit test covers the method. Guide: `guides/subsystems/score-view.md`.

**Result:** The method used to take a song beside the line, so a caller could pass a song that did not
hold the line. It now takes only the line and asks it for its song when it checks whether the preview
element may replace the terminal. Both callers were changed, and the local `song` in `trackMouse` was
deleted. What the user sees does not change.

## ✅ Fix 1: Pass the line rest through the layout code as a `LineRest`

**Agent:** opus, medium

`LineRest` (`dom/LineRest.java`) refuses a value below its minimum, but each layout reader takes the number
out of it at once and passes a `double` on. The layout methods therefore accept any number.

Make these take a `LineRest`, named `lineRest`, in place of the `double`:

- both forms of `HorizontalSpacingCalculator.buildSpring`;
- `HorizontalSpacingCalculator.GapKind.restSs`;
- `CautionaryKeySignature.of(LineKeys, StaffElement, …)`;
- the last component of the `CautionaryKeySignature` record.

The readers pass `song.getLineRest()` unchanged: `HorizontalSpacingCalculator.buildSprings` and
`glyphTrailingReservationSs`, `CautionaryKeySignature.of(Line)`, the flush-right placement of the terminal
in `LayoutEngine`, and the preview position in `LayoutHitTester`.

Call `valueSs()` only where arithmetic uses the number: in `GapKind.restSs`, in
`CautionaryKeySignature.leadInSs`, and for the trailing gap in `glyphTrailingReservationSs`.

Correct the `@param` clauses that name `lineRestSs`. Delete a clause that only repeats the new name and
type. The clause of the record keeps its fact: the line rest separates the music from a barline that the
cautionary draws for itself.

In `layout/CautionaryKeySignatureTest.java`, the constant `LINE_REST_SS` becomes a `LineRest` of the same
value, named `LINE_REST`. The two calls of `of` pass it, and the two assertions read `valueSs()`.

Guides: `guides/subsystems/horizontal-spacing.md`, `guides/subsystems/key-changes.md`,
`guides/conventions/spatial-units.md`.

**Result:** The line rest is the space that a line keeps between two neighboring elements. The song holds it
in a type that refuses a value that is too small, but the layout code took the plain number out and passed
that on. A method that calculates the space between two elements, or the size of the key warning at the end
of a line, therefore accepted any number, such as a width passed by mistake. These methods now accept only
the checked type, so the compiler rejects such a mistake. The number is taken out only in the three places
that calculate with it. The calculations are the same, so every line is laid out as before. The test of the
key warning uses the checked type with the same value. The guides did not mention the changed parameters and
needed no change. An error-level inspection of the five changed files reported no problems. Compile and
tests were not run here; the final check covers them.

## ✅ Fix 3: Give the credits a type for their two fonts

**Agent:** opus, medium

`TextBlock.forAttributionLines` (`layout/TextBlock.java`) reads two fonts and takes a `DocumentFonts`, which
holds eight. The credits preview of the Song Settings dialog has only two, and fills the other six with
defaults that nothing reads.

- Add the public record `AttributionFonts(Font credits, Font details)` in the package `font`, beside
  `DocumentFonts`. Its Javadoc states its purpose: the fonts of the credit lines and of the detail lines
  below them.
- Add `DocumentFonts.attributionFonts()`, which answers the fonts of the roles `ATTRIBUTION` and
  `SUB_ATTRIBUTION`. Delete `getAttributionFont` and `getSubAttributionFont` if `ide_find_references` then
  finds no caller.
- `TextBlock.forAttributionLines` takes an `AttributionFonts`. `TextBlock.forAttribution` passes
  `song.getFonts().attributionFonts()`.
- In `ui/dialog/SongSettingsAttributionTab.java`, the `PreviewState` record holds an `AttributionFonts` in
  place of the `DocumentFonts`. `buildPreviewState` builds it from the two font properties of the tab.
  Read them through the properties, because the preview is bound to them. `withChosenFonts` stays, because
  the dialog uses it for its answer.
- `FontSettingRow.defaultFonts()` becomes private when nothing outside the class calls it.
- Keep two separate `Font` parameters out of every signature, because a call could swap them.

Change the one call in `layout/TextBlockAttributionTest.java`.

Guides: `guides/conventions/dialogs.md`, `guides/conventions/bindings.md`.

**Result:** The credits of a song use two fonts: one for the lines that name the people, and one for the date
and the place below them. The code that sets the credits used to ask for all eight fonts of a document. The
preview in the Song Settings dialog has only two, so it filled the other six with defaults that nothing
read. A reader could not see from the code which fonts the credits use. The code now asks for one value that
holds exactly those two fonts. The score takes the value from the fonts of the song, and the preview makes it
from the two fonts chosen in the dialog, so the preview still follows each font change. The two methods that
each gave one of these fonts had no other caller, so they were deleted. The method that gave the preview its
defaults is now private to its class. The credits look the same in the score and in the preview. The test of
the credits passes the two fonts directly, and its checks did not change. No guide needed a change. An
inspection of the six files found no errors. Compile and tests were not run here; the final check covers
them.

## ✅ Fix 5: Let the terminal find its own two lines

**Agent:** opus, medium

`TerminalMaintainer.moveTerminal(Line from, Line to)` (`dom/TerminalMaintainer.java`) moves the final barline
to a new last line. A call with the two lines in the wrong order compiles, and closes the application.

Rename it to `moveTerminalToLastLine()`, with no parameter. It takes the two lines from the song: the last
line receives the terminal, and the line before it gives it. Its contract must hold these words, and no
more:

> Must be called inside an open modification bracket. The last line of the song must be empty, and the line
> before it must end in the terminal.

Change the one call, in `Song.insertEmptyLine`. The condition `line.isLast()` there stays.

No test changes. `TerminalMoveTest` covers the move.

**Result:** When a line is added at the end of a song, the final barline moves from the old last line to the
new one. The code that moves it used to be told both lines. A programmer who gave them in the wrong order got
no warning, and the application closed when the code ran. The code now takes the last line and the line before
it from the song itself, so there is no order to get wrong. The barline moves as it did before, with its
annotation and its hand-placed position. One place in the code asks for this move, and it now passes no lines.
An inspection of the two changed files found no errors. Compile and tests were not run here; the final check
covers them.

## ✅ Fix 6: Remove the sentences that repeat a method name from four Javadocs

**Agent:** sonnet, medium

Four Javadocs open with a summary of the method. Rewrite each to hold only these facts. Change no code and
no test.

- `LyricChain.deleteWord` (`dom/LyricChain.java`): a melisma that the last syllable of the word starts is
  deleted with the word. Keep the `@param`, which says that the first syllable can be on any run.
- `LyricRun.stopMelismasAt` (`dom/LyricRun.java`): the notes after the gap that held carriers of the melisma
  hold no lyric afterwards. A word that crosses the gap still crosses it.
- `LyricRun.stopMelismasAtSongEnd`: a file can hold a melisma that no note follows. The method must be
  called during a load, on the song's last line.
- `StaffElement.isSongTerminal` (`dom/StaffElement.java`): the `@return` clause alone.

Guides: `guides/subsystems/lyrics.md`, `guides/concepts/lyrics.md`.

**Result:** Each of the four Javadocs began with a sentence that said what the method does, which its name
already says. Each now holds only the facts listed above, and no code or test changed. In practice a reader
of `deleteWord`, `stopMelismasAt`, `stopMelismasAtSongEnd` and `isSongTerminal` sees only what the name does
not tell. `stopMelismasAtSongEnd` keeps its "Idempotent" promise.

## ✅ Fix 13: Test the tie across a new line with the edit that the user makes

**Agent:** opus, medium

In `dom/TieRuleTest.java`, the second case of `crossLineCases` puts a line that already holds a note between
two tied notes, by `Song.insertLine`. No edit does that. The user inserts an empty line, and the tie is
then removed for another reason.

- Replace the case with one for an empty line inserted between the two lines. Its song is the same, and its
  edit is `song.insertEmptyLine(SECOND_LINE)`.
- Its expected reason is `Tie.Judgment.Reason.NO_FOLLOWING_NOTE`, and its expected place is the first line
  alone, which is the constant `ON_FIRST_LINE`.
- `CrossLineCase` gets the expected place as a component, because the two cases differ in it. The other
  case keeps `ACROSS_THE_LINE_BREAK`. Correct the Javadoc of the record and of the two constants, and the
  name of the test method, so that they cover both cases.

The case derives from the contract of `TieRule.apply`, with those of `Tie.startingOn` and
`Judgment.Broken`. Change no contract.

Guides: `guides/subsystems/ties.md`, `guides/subsystems/change-report.md`.

**Result:** The test put a line that already held a note at another pitch between two tied notes, and
expected the tie to go because the two pitches differ. No command in the app makes that edit. The test now
inserts an empty line between the two lines, as the user does. It expects the tie to go because no note
follows its first note, and it expects the Messages panel to name the first line alone. In practice the test
now fails if a tie stays across a new empty line, or if the panel gives the wrong reason or the wrong lines
for its removal. The other case, which moves the second line's first note to another pitch, checks what it
did before. The test method is now named `testAnEditAfterTheLineOfAnAnchorRemovesTheTieItBreaks`, and no
contract changed.

## ✅ Fix 16: Replace the moved line in the key tests with the undo of a deletion

**Agent:** opus, medium

In `dom/InheritedKeyPropagationTest.java`, the helper `moveLine` deletes a line that holds notes and puts it
back with `Song.insertLine`. No edit moves a line. A line with notes comes into an open song only when the
user undoes its deletion.

- Delete `moveLine`, and the case "a keyed line arriving at index 0 keeps its own key and displaces the line
  there".
- The other two cases that use it, "a keyed line arriving ahead of inheriting lines …" and "an inheriting
  line arriving ahead of inheriting lines …", become the undo of the deletion of the second line. Delete the
  line in a modification bracket, take the recorded edit from a `BatchRecorder`, and call `undo()`. Dispose
  the recorder in a `finally`. Put this in one helper that both cases use. Their expected keys stay, and
  their descriptions name the undo.
- Rewrite the class Javadoc. It must not speak of a line that arrives at index 0 or of a line that moves. A
  line enters a song as a new empty line, or by the undo of its deletion.

Guides: `guides/subsystems/key-changes.md`, `guides/subsystems/undo.md`.

**Result:** Three cases took a line with notes out of the song and put it back in one edit, which no command
in the app does. Two of them now delete the second line and undo that deletion, as the user can. They expect
the same keys as before: the line that comes back, and each line after it that has no key of its own, run in
the keys they had before the deletion. In practice the test now fails if an undo of a line deletion leaves a
later line in the wrong key. The third case put a line with notes above the first line, which the user cannot
do, and it is deleted. The class Javadoc now names only the two ways a line comes into an open song. Its
paragraph about how the search for the affected lines stops is also gone, because it described the code and
not what the test checks. Compile and tests were not run here; the final check covers them.

## ✅ Fix 14: Check the key of a line inserted above the first line

**Agent:** sonnet, medium

The contract of `Song.insertEmptyLine` promises: "the line after a new first line keeps the key that it ran
in, and the new line runs in that key". No test compares the two lines with that key.

In `dom/InheritedKeyPropagationTest.java`, add a case to `propagationCases`: an empty line inserted before
the first line. The song is one line in `OWN_KEY`, made with the helper `lineIn`. The edit is
`song.insertEmptyLine(FIRST_LINE)`. Both lines must run in `OWN_KEY`. The key must not be
`Key.NO_ACCIDENTALS`, because a new line that always had no sharps or flats would then pass.

The case in `redundancyCases` for the same edit stays, because it checks another promise.

Guide: `guides/subsystems/key-changes.md`.

**Result:** No test checked that a line inserted above the first line runs in the same key as the line that
moves down. A new case in `propagationCases` now builds a one-line song in a key with sharps, inserts an
empty line at the top, and asserts that both lines run in that key. A new line that always had no sharps or
flats would fail it. Compile and tests were not run here; the final check covers them.

## ✅ Fix 15: Run the real undo in the test of the accidentals

**Agent:** opus, medium

In `dom/SongAccidentalWalkTest.java`, each of the 15 cases gives an edit and a second edit, written by hand as
its opposite. The contract of `Song.applyChange` promises that **undo** restores the accidentals, and no
case runs undo.

- The shared check records the edit with a `BatchRecorder`, asserts that the song matches a fresh walk,
  calls `undo()` on the recorded edit, and compares the notes. Dispose the recorder in a `finally`.
- Remove the second edit from `Fixture` and from every case. Delete each local that only it used.
- Delete the case "a line inserted with its own key" and its builder. No edit inserts a line that holds a
  note or a key, and the undo of "a line with its own key removed" makes that change.
- Rewrite the class Javadoc. It must say that undo restores the state of every note, and it must not say
  that a case records the opposite of an edit. It must not name `insertLine`, which the user interface does
  not call.
- The comments on the cases say which factory of `ChainEdit` the edit goes through. Rewrite each to say what
  the case covers, or delete it when the description of the case says the same.

Guides: `guides/subsystems/accidentals.md`, `guides/subsystems/undo.md`, `guides/conventions/comments.md`.

**Result:** Before, each case made an edit and then a second edit that reversed it, so a fault in undo
itself could not make the test fail. Now each case makes only its edit. The test checks that every accidental
is what a fresh decision over the whole song gives, then runs the real undo of that edit and checks that
every note has the position and the accidental that it had before. If undo leaves a wrong accidental on a
note that the edit changed, the test now fails. The hand-written reversals are gone, and so is the case of a
line inserted with its own key, so 14 cases remain. The class description says that undo restores the notes.
It does not name the operations, because a list of them would say nothing that the cases do not show.
Comments that named the internal function an edit goes through are deleted or say what the case covers. The
IDE inspection of the file shows no error. The test was not run; the final check runs it.

## ✅ Fix 2: Name the line steps that repair nothing, and make `deleteLine` one edit

**Agent:** opus, medium

It comes after fixes 13, 15 and 16, which remove the test calls of the two methods that it renames.

In `dom/Song.java`, the names `insertLine`, `takeOutLine`, `removeLine` and `deleteLine` do not say which of
them repair the song. `insertEmptyLine` opens its own modification bracket, and `deleteLine` requires its
caller to have one open.

- Rename `insertLine` to `insertLineStructurally`, and `takeOutLine` to `removeLineStructurally`. `Line` uses
  that word for the same distinction, in `setElementStructurally`. Their callers are `Song`,
  `MutationReplayer` and `LineDraft.place`. Their contracts keep their facts under the new names.
- Fold the private `removeLine` into `deleteLine`, its only caller. Keep the order of the steps: sweep the
  stranded key changes, read the scripts with a word end, delete the split words, untie the note before
  the line, give the new first line its key or put in the line that replaces a sole one, take the line out,
  end the song in a terminal, and repair the lyric chains. Keep the comments that say why a step is where
  it is.
- `deleteLine` opens one modification bracket around its whole body, as `insertEmptyLine` does. Brackets
  nest, so `ScoreViewController` still makes one undo step, with its own label.
- Delete the sentence "Must be called inside a modification bracket." from the contract of `deleteLine`. The
  other clauses stay.

`InheritedKeyPropagationTest` and `ChangeReportResolutionTest` call `deleteLine` with no open edit. That is
correct after this fix, so do not open one there.

The rename changes Markdown. Restore what records history in `plans/design-pass-12/` and
`plans/design-pass-12e/`, as `.claude/rules/ide.md` states.

Guides: `guides/subsystems/undo.md`, `guides/subsystems/key-changes.md`, `guides/subsystems/lyrics.md`.

**Result:** Four methods of the song put a line in or took one out, and their names did not show which of them
also repair the keys, the words, the ties and the last barline. The two that repair nothing now say so: they
are `insertLineStructurally` and `removeLineStructurally`. The other two were halves of one edit, and they are
now one method, `deleteLine`, with its steps in the same order as before.

Deleting a line also relied on its caller to group the changes. A caller that forgot would have split one
deletion into several undo steps. `deleteLine` now groups its own changes, so each caller gets one undo step.
The Delete command already grouped them, so the user sees no difference, and the undo step keeps its name.

The rename also changed the old name in the findings of design pass 12e and in fixes 13 and 16 of this file.
Those sentences record what was found, so they have the old name again. No guide named these methods, so no
guide changed. The IDE inspections show no error in the three changed files. Compile and tests were not run
here; the final check covers them.

## ✅ Fix 23: Check only the promise in the test of the closing repeat

**Agent:** sonnet, medium

In `dom/LineDeletionTest.java`, the test
`testDeletingTheLineAfterAClosingRepeatKeepsTheRepeatAndReplacesNothing` also checks which records the edit
makes. Nothing promises that.

- Keep the check that the last element of the first line is the same object. Delete the check of the batch,
  and the recorder. Rename the test to `testDeletingTheLineAfterAClosingRepeatKeepsTheRepeat`.
- The contract of `Song.deleteLine` does not state the promise that the test checks. Add this clause after
  the one about the last line:

  > `@effects` when the last line is deleted and the new last line already ends in a terminal, that barline
  > stays the same element, so a span that ends on it stays whole

The code already does this, through `TerminalMaintainer.ensureTerminalAtEndOf`. Change no code.

Guide: `guides/subsystems/span-invalidation.md`.

**Result:** The test of the closing repeat also checked which records the deletion makes, which nothing
promises. It now checks only that the closing repeat ending the first line is the same element after the
following line is deleted, and it is named `testDeletingTheLineAfterAClosingRepeatKeepsTheRepeat`. The
contract of `Song.deleteLine` now states that promise, so a span ending on that barline stays whole. No
production code changed. The IDE inspections show no error; compile and tests were not run here.

## ✅ Fix 24: Test the lyrics when the first or the last line is deleted

**Agent:** opus, medium

The contract of `Song.deleteLine` promises, for any line, that each split word is deleted on every line and
that a melisma is repaired. Every lyric case of `dom/LineDeletionTest.java` and `dom/SplitWordsTest.java`
deletes the middle line of three.

- In `LineDeletionTest`, give `LineDeletionCase` the index of the deleted line, and correct the Javadoc of the
  record, which speaks of a line between two others. Add four cases to `lineDeletionCases`:
  - a word that begins on the deleted first line: its syllables on the next line are deleted;
  - a melisma whose syllable is on the deleted first line: its notes on the next line hold no lyric;
  - a word that ends on the deleted last line: its syllables on the line before are deleted;
  - a melisma whose last notes are on the deleted last line: it closes on the last note left under it.
- `LyricNotes.notation` has one entry for each element. The new last line ends in a final double barline after
  a last line is deleted, so its expected list ends with an empty entry.
- In `SplitWordsTest`, give `DeletionCase` the index too. Add a word that leaves the deleted first line, with
  the answer `START_OF_NEXT_LINE`, and a word that enters the deleted last line, with the answer
  `END_OF_PREVIOUS_LINE`.

Guides: `guides/subsystems/lyrics.md`, `guides/concepts/lyrics.md`.

**Result:** The tests of the lyrics after a line deletion always deleted the middle line of three. If the
deletion of the first or the last line left half of a word, or a melisma with no syllable or no end, no test
failed. Each case now names the line that it deletes. Four new cases check the lyrics that stay when the first
or the last line is deleted, for a word and for a melisma, and that one undo brings every lyric back. Two new
cases check where the app finds the split word: at the start of the next line when the first line is deleted,
and at the end of the previous line when the last line is deleted. The test in `LineDeletionTest` had a name
and a class description that spoke only of words across a gap between two lines, so both now speak of the
lyrics on the other lines. The test is now
`testDeleteLineLeavesWholeWordsAndWholeMelismasAndUndoRestoresTheLyrics`. No production code changed. The IDE
inspections show no error. No compile and no test was run, so the new cases have not run yet.

## ✅ Fix 17: Run the lyric cases of a line edit in each script

**Agent:** opus, medium

It comes after fix 24, and covers the cases that fix 24 adds.

`SplitWords` promises its answer in every script, and the class Javadoc of `dom/LineDeletionTest.java` says
that its lyric cases run in each script. All their lyrics are Latin, and `LyricNotes.notation` reads only
Latin.

- In `dom/LyricNotes.java`, give `notation(Song)` and `notation(Line)` forms that take a `Script`. The forms
  with no script answer Latin, as the class Javadoc says. `pairedGrace` also gets a form with a script.
- Run `lyricCases` and `lineDeletionCases` of `LineDeletionTest`, and `deletionCases` and `insertionCases` of
  `dom/SplitWordsTest.java`, once for each value of `Script.values()`. Each case builds its elements for its
  script, because an element can be in one song only. The description of a case names the script.
- Delete the case "a word enters in the script that is not the first" of `SplitWordsTest`, because the table
  then covers it.
- Add one case to `SplitWordsTest` that is outside the loop over the scripts: a Latin word that enters the
  deleted line, and a Bengali word that leaves it. The answer is `BOTH`.

Guides: `guides/subsystems/lyrics.md`, `guides/concepts/lyrics.md`.

**Result:** The tests of the lyrics after a deletion or a new line used only Latin lyrics, except for one case
with Bengali lyrics. If one of these edits repaired the Latin lyrics and left a broken word or melisma in the
Bengali ones, almost no test could fail. Each case of the four tables now runs once for each script that the app
has, and a script that is added later is covered with no change to the tests. The name of each case ends with its
script. The one Bengali case is gone, because the tables cover it. One new case has a Latin word that enters the
deleted line and a Bengali word that leaves it, and it checks that the app finds both.

The loop over the scripts is one new helper, `inEachScript` in `dom/LyricNotes.java`, which all four tables use.
The section did not name it. It also adds the script to the name of each case, so no description repeats it. No
production code changed. The IDE inspections show no error. No compile and no test was run, so the Bengali cases
have not run yet.

## ✅ Fix 18: Test a closing repeat that does not end the song

**Agent:** sonnet, medium

In `dom/LineTest.java`, `testOnlyTheBarThatEndsTheSongIsItsTerminal` tries no other barline. If
`StaffElement.isSongTerminal` did not check that its line is the last one, the test would pass.

Use a song of two lines that each hold a note and end in a closing repeat. `SongFactory.compactSong` builds
it. Expect `true` for the closing repeat of the second line. Expect `false` for the closing repeat of the
first line, for the note of the second line, and for a copy of the closing repeat of the second line.
Remove the note that is in no line, because the copy covers an element in no line.

**Result:** `testOnlyTheBarThatEndsTheSongIsItsTerminal` tried only the bar of the default song, so it would have passed even if `isSongTerminal` ignored which line it stood on. It now builds a two-line song whose lines each end in a closing repeat, and expects `true` for the last line's repeat, and `false` for the first line's repeat, the last line's note, and a copy of the last repeat. The case of an element in no line is removed, because the copy covers it.

## ✅ Fix 22: Delete the test of an element's location

**Agent:** haiku, low

In `dom/LineTest.java`, delete `testAnElementAnswersTheLineAndTheIndexItStandsAt`, and each import that only
it used. `StaffElement.location()` is a trivial accessor, and its contract holds a precondition and no
promise. Add no other test for it.

**Result:** The test `testAnElementAnswersTheLineAndTheIndexItStandsAt` is deleted from `dom/LineTest.java`. It checked that the last element of a line reports that line and its index. Nothing else in the suite checks the location of an element, and the accessor now has no test, as the section asks. `ide_optimize_imports` ran on the file; the IDE inspection at error level reports no errors.

## ✅ Fix 19: Replace the element by the edit that the app uses

**Agent:** haiku, low

In `dom/DeliveredEditTest.java`, the case "an element replaced" calls `Line.setElementStructurally`, which
only undo and redo use. Call `setElement(FIRST_ELEMENT, quaver())` in its place. The class Javadoc promises
that each row uses the operation of an edit.

**Result:** The "an element replaced" row of the test now replaces the element with `Line.setElement`, the operation that an edit uses, instead of `Line.setElementStructurally`, which only undo and redo call. The row still checks that the batch holds an `ElementReplacement`, that the edit changes the song, and that undo and redo restore it. The imports of the file were optimized as well. Nothing was compiled or run, as the final check does that.

## ✅ Fix 26: Show the description as the name of each test case

**Agent:** sonnet, low

It comes after fixes 13 and 18, which change the same files.

These case records hold a description and have no `toString`, so a report prints the whole record. For those
that hold a lambda or an array, the name changes on each run. Add the `toString` that returns
`description`, in the form that the other case records of the same classes have:

- `dom/LineDeletionTest.java`: `DeletedEndCase` and `LastLineCase`;
- `dom/EndingSectionRuleTest.java`: `RemovedCase` and `KeptCase`;
- `dom/TieRuleTest.java`: `EditCase` and `CrossLineCase`;
- `dom/SongLoadTest.java`: `OrderCase` and `StrandedCase`;
- `dom/LineTest.java`: `MembershipEdit`, `KeyAfterRemovingCase` and `SetKeyCase`.

Add it also to any other case record of these five classes that has a description and no `toString`.

**Result:** These case records had a description but no `toString`, so a test report named each case by printing the whole record, and for cases holding a lambda or an array that name changed on every run. Each now returns its description, so the report shows the same readable name every time. Done for the 12 named records, plus `RefusedLoadCase` (`SongLoadTest`), `FollowerEdit` and `PositionCase` (`LineTest`), which also had a description and no `toString`. `EndingSectionRuleTest.Fixture` has no description and was left alone. Compile and tests were not run here; the final check covers them.

## ✅ Fix 20: Read each kind of damaged file with a valid number

**Agent:** sonnet, medium

In `io/musicxml/MusicXmlDamagedNumberReadTest.java`, every damaged file is refused with the same exception.
Only the file with a page width is also read with a valid number. For the other three kinds, nothing shows
that the bad number is the reason for the refusal.

Replace `testTheFixtureOfAPageWidthIsReadWhenTheWidthIsPositive` with a parameterized test of four cases: a
page width, a line rest, a row height adjustment and the position of a note. Each case builds its file with
the helper that the damaged cases use (`withPageWidth`, `withField` and `withNoteOffset`) and a valid
number. Each expects the song to open with that number, read through the public API of the song or of the
note. Use numbers that are not the defaults of the song. The page width and the position of a note are in
tenths of a staff space in the file.

Guide: `guides/subsystems/musicxml.md`.

**Result:** Before, only the page width had a test showing that a good number is read, so for a line rest, a row height adjustment and the position of a note nothing showed that the bad number was the reason for the refusal. Now a test of four cases opens a file with a good number for each kind (a line rest of 3.5, a row height adjustment of 1.5, a note offset of 25 tenths, and the page width as before) and checks that the song holds that number. None is a default. Compile and tests were not run here; the final check covers them.

## ✅ Fix 21: Give each layout value of the round trip its own number

**Agent:** sonnet, low

In `io/musicxml/HeaderRoundTripTest.java`, `testTheLayoutValuesOfAFileSurviveASaveAndAReopen` gives the offset
of the attribution and the row height adjustment the same value. A reader that exchanged the two would
pass.

Give the line width, the line rest, the offset of the attribution and the row height adjustment four
different values, from named constants. The line rest must be at least `LineRest.MIN_SS`. In the class
Javadoc, add the text blocks below the score to what the class covers.

**Result:** The layout round-trip test gave the attribution offset and the row height adjustment the same number, so a reader that swapped them passed. The line width, line rest, attribution offset and row height adjustment now each have their own named value, and the line rest stays above its minimum. The class Javadoc now also names the text blocks below the score.

## ✅ Fix 25: Correct the description of the mark height test

**Agent:** haiku, low

In the class Javadoc of `layout/MovedMarkHeightTest.java`, replace "for each kind of mark that the user can
move" with "for each kind of mark that can stand away from its natural place, by the hand of the user or by
the file". Only a file states the offset of the credits, and no edit changes it. Change nothing else.

**Result:** The class Javadoc of `MovedMarkHeightTest` now says the test covers each kind of mark that can
stand away from its natural place, either by the hand of the user or by the file. Before, it said only the
user could move a mark, which was wrong for the credits. No other text changed. Imports were optimized; no
compile or test was run, as the final check does that.

## ✅ Fix 4: Keep one search for the narrowest song that fits, and one sweep of widths

**Agent:** sonnet, medium

Two test helpers search for the narrowest song in which a line fits, and four loops step through line
widths.

- `SongFactory.lineWidths` (`dom/SongFactory.java`) takes the step as a third parameter. Delete
  `LINE_WIDTH_STEP_SS` from `SongFactory`. `KeyEditFitCalculatorTest.lineWidths` passes a step of one staff
  space, from a constant of its own.
- These loops call it, each with its own step: `LineLayouts.narrowestSongToFit` (`layout/LineLayouts.java`),
  `InsertionSpacingCalculatorTest.fineLineWidths`, and the margins in `HorizontalSpacingCalculatorTest`. The
  sweep of `InsertionSpacingCalculatorTest` starts at `FINE_STEP_SS` and not at 0, because
  `SongFactory.atLineWidth` requires a positive width.
- `LineLayouts.narrowestSongToFit` gets a second form that also takes a `LyricMeasurement`. The present form
  calls it with `LYRIC_MEASUREMENT`.
- `ui/dialog/SongSettingsControllerTest.java` calls the new form with the measurement for its `LYRICS_FONT`.
  Delete its `narrowestSongThatFits` and each constant that only it used.

`LineLayouts` sweeps 1 to 100 staff spaces. The deleted helper swept 5 to 400. If a song of
`SongSettingsControllerTest` fits at no width up to 100, raise `WIDEST_LINE_WIDTH_SS` of `LineLayouts`.

Guide: `guides/subsystems/horizontal-spacing.md`.

**Result:** Before, four test loops each stepped through line widths on their own, and two helpers each
searched for the narrowest song in which a line fits. Now `SongFactory.lineWidths` takes the step, and
`KeyEditFitCalculatorTest`, `InsertionSpacingCalculatorTest`, `HorizontalSpacingCalculatorTest` and
`LineLayouts` all call it. `LineLayouts.narrowestSongToFit` has a second form that takes a
`LyricMeasurement`, and `SongSettingsControllerTest` calls it with the measurement of its lyrics font; its
own search is gone. In practice the tests behave the same, except that the song settings test now judges
"fits" as `InsertionSpacingCalculator.fitsInPlace` does. The widest width that `LineLayouts` tries stays at 100
staff spaces: each song of `SongSettingsControllerTest` fits at a width within it, as the final check
confirmed by a run of the tests.

## ✅ Fix 27: Remove the two unread places of the split word fixture

**Agent:** haiku, low

In `e2e/SongFixture.java`, the constant `WORD_ACROSS_LINE_BREAK` names two places, and no test reads them.
Replace its map of places with `Map.of()`. Its Javadoc already says where the word is, and stays. The
values of the `Place` enum stay, because other fixtures use them.

**Result:** The `WORD_ACROSS_LINE_BREAK` fixture in `src/test/java/songscribe/e2e/SongFixture.java` named two places, the last note of the first line and the first note of the second. No test read them. It now has an empty map, `Map.of()`, and its Javadoc stays. The `Place` enum and the helper methods are unchanged. The IDE inspections on the file report nothing, and the imports were optimized. No unit test class covers this fixture, so the final check needs no addition.

## ✅ Fix 8: Delete the to-do entry about the ownership of the attribution

**Agent:** haiku, low

In `TODOS.md`, delete the whole section "Attribution ownership across line insert/delete under undo", with
its note. The credits belong to the song, and the layout draws them above whichever line is the first
(`layout/stacking/SystemStacker.java`). No ownership moves, so there is nothing to record. Put nothing in
its place.

**Result:** `TODOS.md` no longer has the section "Attribution ownership across line insert/delete
under undo". Its description and its note are gone with it, and nothing replaces them. The
to-do list now goes straight from the "RESOLVED" section to "Automated guard". No code or test
changed.

## ✅ Fix 28: Make two accidental cases change what they name

**Agent:** sonnet, medium

In `dom/SongAccidentalWalkTest.java`, two cases do not cover what their descriptions say. Each case must
leave every note as a fresh walk decides it, and the undo must restore the state of every note, as the
contract of `Song.applyChange` promises.

- `accidentalAdoptionCase`, "a note adopting the chain's accidental": the second F has no accidental in the
  fixture, so it already sounds the flat that the first F puts in force. The edit changes nothing, and the
  case passes when undo does nothing. Write the second F with a natural (`F + "f " + F + "n"`). The edit
  then changes it to flat, and the undo must bring the natural back.
- `rangeDeletionCase`, "a range deletion": the edit deletes one note, and the state of the note after it
  does not change. Make it delete a range, and keep its name:
  - the song is an F flat, an `OTHER` sharp, a bare F and a bare `OTHER`
    (`F + "f " + OTHER + "s " + F + " " + OTHER`);
  - the edit deletes the first two notes together, with `line.deleteRange` on the `effectiveRange` of
    `new StaffElementRun.ElementRange(0, 1)`.

  The last two notes take their accidentals from the deleted ones, so the deletion must decide both again,
  at two staff positions, and the undo must restore both.

Guide: `guides/subsystems/accidentals.md`.

**Result:** The adoption case used a second F that already sounded the first F's flat, so the edit changed
nothing and the case passed even if undo did nothing. The second F is now written with a natural, so the
edit changes it to flat and undo must bring the natural back. The range-deletion case used to delete one
note, which changed nothing for the note after it. It now builds F flat, other sharp, bare F, bare other,
and deletes the first two together, so both remaining notes lose their accidentals and are decided again
at two staff positions, and undo must restore both. Nothing was compiled or run here; the final check
covers it.

## ✅ Final check

**Agent:** opus, medium

The fixes affect more than 20 unit test classes, so run the whole unit suite: `./scripts/test.sh unit`.
These classes cover the fixes, and a failure in one of them points to the fix beside it:

- Fix 1: `CautionaryKeySignatureTest`, `HorizontalSpacingCalculatorTest`, `LayoutEngineTest`
- Fix 2: `LineDeletionTest`, `SplitWordsTest`, `DeliveredEditTest`, `InheritedKeyPropagationTest`,
  `InheritanceChainTest`, `ChangeReportResolutionTest`, `StrandedKeyChangeRemovalTest`, `SongStartRuleTest`,
  `EndingSectionRuleTest`, `MetronomeMarksTest`, `EditRefusalTest`, `SongLoadTest`
- Fix 3: `TextBlockAttributionTest`
- Fix 4: `KeyEditFitCalculatorTest`, `InsertionSpacingCalculatorTest`, `HorizontalSpacingCalculatorTest`,
  `AccidentalFitGateTest`, `KeyChangeDialogControllerTest`, `SongSettingsControllerTest`
- Fix 5: `TerminalMoveTest`
- Fixes 9 and 11: `InheritanceChainTest`, `InheritedKeyPropagationTest`
- Fixes 10, 12 and 21: `HeaderRoundTripTest`, `MusicXmlSchemaTest`
- Fixes 13 and 26: `TieRuleTest`
- Fixes 14 and 16: `InheritedKeyPropagationTest`
- Fixes 15 and 28: `SongAccidentalWalkTest`
- Fixes 17 and 24: `LineDeletionTest`, `SplitWordsTest`, and the other classes that use `LyricNotes`
- Fixes 18, 22 and 26: `LineTest`
- Fix 19: `DeliveredEditTest`
- Fix 20: `MusicXmlDamagedNumberReadTest`
- Fix 23: `LineDeletionTest`
- Fix 25: `MovedMarkHeightTest`
- Fix 26: `EndingSectionRuleTest`, `SongLoadTest`

The main session runs these e2e methods after the unit suite passes. The final check agent does not run
them.

- `SplitWordPromptTest.testInsertLineAsksAndContinueDeletesTheWordInOneUndoStep`,
  `SplitWordPromptTest.testCancelOfInsertLineChangesNothing`,
  `SplitWordPromptTest.testDeleteLineAsksAndContinueDeletesTheWordInOneUndoStep` and
  `SplitWordPromptTest.testCancelOfDeleteLineChangesNothing` — changed: fix 27 changes the fixture that each
  one loads. The third also deletes a line, which fix 2 changes.
- `SoleLineDeletionTest.testDeletingTheSoleLineShowsAFreshLineAndOneUndoShowsTheLineAgain` and
  `SoleLineDeletionTest.testAClickEntersANoteOnTheFreshLine` — affected: each deletes the sole line, and fix 2
  rewrites `Song.deleteLine`.
- `KeyMoveStrandsKeyChangeTest.testDeletingALineRemovesTheKeyChangeItStrandsAndOneUndoRestoresBoth` —
  affected: it deletes a line and expects one undo step, and fix 2 moves the modification bracket of
  `Song.deleteLine`.
- `UndoLabelTest.testUndoNamesTheCommandThatEditedTheSongAndNamesNothingInTheNextSong` — affected: it adds a
  line at the end of the song, which moves the terminal, and fix 5 changes that move.
- `SongSettingsDialogTest.testTheSourceOfTheMusicChangesThePreviewAndOkCommitsIt` — affected: it reads the
  credits preview, and fix 3 changes how the preview gets its fonts.
- `PreviewAfterSongChangeTest.testAfterAnAppendThePreviewIsOverTheNewNote` — affected: its click after the last
  note passes `PreviewElementManager.isPositionBlockedByTerminal`, and fix 7 changes that method.

**Result:** I ran the whole unit suite once with `./scripts/test.sh unit`, which also compiled the
production and test code. All 3555 tests passed, so no fix needed a correction. Each class named above ran
in it, with no test skipped. Before the run I set the widest width that `LineLayouts` tries back to 100 staff
spaces, as the result of fix 4 states. I did not run the e2e methods.

**E2e results:**

- The four methods of `SplitWordPromptTest`: passed, with no revision.
- The other six methods: passed, with no revision.
