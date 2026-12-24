# Check Findings

- **Status:** Fixed
- **Scope:** no arguments; everything that the branch `design-pass-28b` added since it forked from `develop` (`git diff develop...HEAD`, HEAD `46acad76b`)
- **Diagnosis agent:** a462d7e86cca30024
- **Confirming agent:** a3c43d9d209805a1b

Paths are under `src/main/java/songscribe/` unless they start with `src/`, `plans/` or `guides/`. The fixes
are in the order to make them, one at a time, because several change the same files. Do not compile or run tests in a fix;
the final check does both.

## ✅ Fix 2: Give "the cleaned lines of a text" one definition

**Agent:** opus, medium

Read `.claude/rules/contracts.md`, `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`.

`SongTitle`, `SongSubtitle`, `CreditedName` and `Attribution` (its place) in `dom` each combine
a split into lines with `TextRule.clean` in a different way, so the same typing is stored differently.
`LineBudget.fold` holds a second copy of the split of `TextRule.visibleLines`, and `LineBudget.foldWhileEditing`
converts and splits its text twice.

1. Add an instance method `String cleanEachLine(String text)` to `dom/TextRule.java`: the lines that have
   visible text, in order, each cleaned by this rule, joined with `LINE_FEED`. Its contract:
   - `@return` `""` when `text` has no visible text
   - `@invariant` every line of the result has visible text, and none has white space, as `String.strip()` defines it, at either end
   - `@invariant` idempotent: `cleanEachLine(cleanEachLine(text))` equals `cleanEachLine(text)`
2. Make the committed `LineBudget.fold` take a text whose lines all have visible text and are separated by line feeds,
   and state that as its precondition. It only joins the surplus lines and drops none.
3. Make `LineBudget.foldWhileEditing` convert and split its text once, drop the lines with no visible text itself, and
   give the rest to the joining step that `fold` uses. It must not clean the lines, because the field keeps
   what the user typed. Its behavior does not change.
4. `SongTitle` and `SongSubtitle` fold the result of `TYPOGRAPHIC_PLAIN_A.cleanEachLine(text)`. `CreditedName` uses
   `TYPOGRAPHIC.cleanEachLine(text)`, and still becomes Sri Chinmoy's name when that is empty. `Attribution` uses
   `PLACE_RULE.cleanEachLine(place)`. Its Javadoc states that every line of the place has visible text and no white
   space at either end.
5. The place field in `ui/dialog/SongSettingsAttributionTab.java` normalizes with `Attribution.PLACE_RULE::cleanEachLine`.
6. Leave `clean` for the lyrics, the translation and the footnotes in `dom/Song.java`: an indent and a blank line mean
   something there. Leave `Annotation` on `TextRule.visibleLines`.

Tests:

- `src/test/java/songscribe/dom/TextRuleTest.java`: a table for `cleanEachLine`, with spaces in front of a second line, spaces
  at the end of a first line, a blank line in the middle, a line of only a no-break space, and a text with nothing visible;
  and idempotence over the same rows.
- `src/test/java/songscribe/dom/CreditedNameTest.java`: a row in `nameCases` for spaces in front of a second line, which go.
- `src/test/java/songscribe/e2e/SongSettingsDialogTest.java`, `testOkCommits…TheScoreShowsTheTitle`: the expected place is
  `Attribution.PLACE_RULE.cleanEachLine(TYPED_PLACE)`.

**Result:** The title, the subtitle, a credited name and the place of a song each cleaned a text of several lines in their own way.
Spaces in front of the second line of a name or a place were kept, but a title dropped them. A place also kept a blank line between
two lines, and spaces at the end of its first line. One operation on the text rule, `cleanEachLine`, now does this for all four:
it drops each line that shows nothing, and removes the white space at both ends of every other line. In practice, an author of the words typed as
"First", then "  Second" on the next line, is now stored without the two spaces. The place field in Song Settings cleans its text in the same way.
The step that limits a title to two lines and a subtitle to one now receives lines that are already clean, and only joins the
surplus ones. The version of that step that runs while the user types a title now splits the text once, and gives the same result as before.
New test rows check the lines that go, the spaces that go, and that a second cleaning changes nothing.
One change is not in the list above: `AttributionTest.testNormalizePlaceCleansTheTextAndIsIdempotent` called the old operation for the
place, so it now calls `cleanEachLine`. No test or compile was run; the IDE shows no errors in the seven production files, `TextRuleTest` and
`SongSettingsDialogTest`.

## ✅ Fix 9: Make the description of the line budget agree with its editing fold

**Agent:** opus, medium

Read `.claude/rules/contracts.md`. Fix 2 changed both folds of `dom/LineBudget.java`.

The class Javadoc says that a line with no visible text is dropped, but `foldWhileEditing` keeps such a line when it is the last
one and the budget has room.

- The class Javadoc says that a line without visible text takes no line of the budget and is dropped, except as
  `{@link #foldWhileEditing}` states.
- Delete "Folds a text that a field still edits." from the Javadoc of `foldWhileEditing`. Keep the paragraph on the last
  line and the tagged clauses.

**Result:** The description of the line limit for a title or a subtitle said that a line that shows nothing is always dropped.
That was not true while the user types: an empty last line stays when the limit has room for it, so that Enter
can start a new line. The description now names that exception and points to the operation that states it. A sentence that only repeated
the name of that operation is gone. Only descriptions changed, so the app acts as before. The IDE shows no warnings in the file.

## ✅ Fix 1: Make a song without a title impossible

**Agent:** opus, medium

Read `.claude/rules/contracts.md`, `guides/subsystems/change-report.md`, `guides/subsystems/musicxml.md`,
`guides/subsystems/load.md`, `guides/conventions/strings.md`, `guides/conventions/dialogs.md`,
`guides/conventions/bindings.md`, `guides/conventions/guides.md`, `guides/conventions/testing-common.md` and
`guides/conventions/testing-unit.md`.

`SongTitle` can hold an empty text, so the check in `Output`, the Song Settings dialog and the file readers each deal with it. A
file with no title, or with one that has no visible text, now opens with the title "Untitled", and the Messages panel says that
the title was added. MusicXML and `.mssw` files act the same.

**The title.** In `dom/SongTitle.java`:

- Add `static String cleanedText(String raw)`: the text that a title made of `raw` holds, or `""` when `raw` has no visible text.
  It holds what the constructor does now.
- The constructor uses it, and throws `IllegalArgumentException` when the result is empty. Its Javadoc states the precondition
  that `text` has visible text, and loses the clause about an empty text.
- Add `static SongTitle untitled()`, made from `Strings.DOCUMENT_UNTITLED`. `dom/Song.java` uses it for a new song.
- Add `static SongTitle ofFileText(String stated, Consumer<RecordedChange> report)`, beside the pattern of
  `SongNumber.ofFileText`. Its contract: it returns `untitled()` when `stated` has no visible text, and `report` gets one entry
  then, and nothing otherwise.
- `fromLyricWords` returns a `String`, still empty for lyrics that give nothing, and is renamed `textFromLyricWords`. Its text
  is what a title made of those words holds.

**The report.** Add `RecordedChange.songTitleAdded()`, `ChangeHeading.SONG_TITLE_ADDED` and `ChangeReason.General.NO_SONG_TITLE`,
with no place in the song. Add to `strings.properties`:

- `report.song.title.added = The title of the song was added`
- `report.reason.song.title = The file gives no title for the song.`

**The readers.** `io/musicxml/HeaderMapper.java`, in `metadata`, and `io/SongIO.java`, in `finishBuild`, make the title with
`SongTitle.ofFileText`, after the number, so both report in the same order. In `SongIO` the field `title` starts as `""`, and `readSongTag` stores the
title as the file states it, so a missing and an empty title are both reported. Add to the Javadoc of `HeaderMapper.read`: a title that is missing or has no visible text becomes "Untitled" and is reported
as a change. In `guides/subsystems/musicxml.md`, state in the rule that refuses a file that lacks a value that the title is the exception,
because the song is worth opening without it.

**The save check.** In `ui/Output.java`, delete `refusalKey` and its override, the `title` parameter of `confirm`, the
branch that shows the refusal, and every sentence about the title. `ui/component/ScoreView.java`, in `confirmOutput`, no longer passes a
title. Delete `alert.output.save.without.title` from `strings.properties`.

**Song Settings.** In `ui/dialog/SongSettingsTitleTab.java` the title field can be blank for a moment while the user types, so nothing
there builds a `SongTitle` before the commit:

- The `title` property normalizes with `SongTitle::cleanedText`.
- The condition for OK is that the cleaned text is not empty.
- The title preview works on the cleaned text. It must show exactly what it shows now, for a blank field with a song number too.
  Move the form of a numbered title to one operation on `SongNumber` that takes the text of the title. `SongTitle.numbered` and the preview both use it.
- `takeTitleFromLyrics` sets the property to the text that `textFromLyricWords` returns.
- `getSongTitle` stays for the commit in `SongSettingsDialog.gatherMetadata`, where OK guarantees visible text.

**Documents.** In *Settled promises* of `plans/design-pass-register.md`, replace the entry that starts "A song with no title is not
saved" with: "A song always has a title. A file with no title, or with one that shows nothing, opens with the title "Untitled", and the Messages
panel says that the title was added." In `plans/design-pass-28b/record.md`, in the note on behavior that changed, replace the sentence about a numbered
song with an empty title with this behavior.

**Tests.**

- Add `src/test/java/songscribe/io/SongTitleReadTest.java`, on the pattern of `SongNumberReadTest`. For each reader: a file with no title element, one with an empty title, one of
  spaces, and one of a no-break space. Each opens with `SongTitle.untitled()` and reports the reason `NO_SONG_TITLE` once under `SONG_TITLE_ADDED`.
- `src/test/java/songscribe/dom/SongTitleTest.java`: the title cases check `cleanedText`, and the rows with nothing visible stay there. One
  case checks that the constructor gives the same text. The tests of `textFromLyricWords` compare its text. The numbered case with a title stays. Write no test for the
  exception of the constructor.
- `src/test/java/songscribe/ui/OutputTest.java`: delete the enum `Title` and its axis. Four rows stay, one for each output with and without a finding. Rename the test
  `testASaveNeedsConsentAndAPrintNeedsNoFinding` and the coverage test to match. Keep the class comment that dialogs are suppressed.
- `src/test/java/songscribe/e2e/SaveBlockedByLintTest.java`: delete `testSaveOfASongWithNoTitleWarnsBeforeAnyQuestionAndWritesNothing`, the sentence about a song
  with no title in the class comment, and the imports that this leaves unused.
- `src/test/java/songscribe/dom/SongMetadataTest.java`: delete the two rows with an empty title. Add a row for the title "?" with no number, which gives an empty name.
- Give a title to every test document that has none, so that none reports a change by accident:
  - the frame in `scoreOf` of `src/test/java/songscribe/io/musicxml/MusicXmlRoundTripSupport.java`, with a `<movement-title>` in front of the identification;
  - `retired-accidental`, `accidental-load`, `sharp-chain-around-g` and `spring-spacing-infeasible-lyric` (`.musicxml`) in `src/test/resources/fixtures`. The first three have no
    `<movement-title>`, and the last has an empty one.

The user approved the wording of the two new strings. Do not ask again.

**Result:** A song could hold an empty title. Such a song opened with nothing above the music, could be printed, and was refused only at
Save. An old `.mssw` file with an empty title opened as "Untitled" without a message. Now no song can hold an empty title. A file of either format whose title is
missing, empty, or made only of spaces or a no-break space opens as "Untitled", and the Messages panel shows "The title of the song was
added" with the reason "The file gives no title for the song." The refusal at Save and its message are gone, because no song can reach it.
In Song Settings the title field can still be blank while the user types: OK is not available then, and the preview shows what it showed
before, which for a song with a number is the number and its period.
A new test opens a file of each format with each of the four kinds of missing title. The test files that had no title now have one, so they report no change by accident.
Two changes are not in the list above. The comment on `TitleComponent` spoke of an empty title on the score, and now speaks only of an
empty subtitle. The comment on the shared MusicXML test block said that it comes directly after the root element, where the title now is, so that statement is gone.
No test or compile was run. The IDE reports two errors, both for the constants of the two new strings, which the next build generates.

## ✅ Fix 8: State the rule for surplus lines only on the line budget

**Agent:** sonnet, low

Read `.claude/rules/contracts.md`.

`MAX_LINES` in `dom/SongTitle.java` and in `dom/SongSubtitle.java` each repeats that surplus lines are joined with single spaces.
`dom/LineBudget.java` owns that rule. Change the two Javadocs to "The most lines that a title holds." and "The most lines that a subtitle holds."

**Result:** The descriptions of the two line limits, for the title and the subtitle, each also said how extra lines are joined. They now say only what the limit is, so the joining rule is written in one place, on the line budget. Nothing changes in the app.

## ✅ Fix 6: Take the straight quote out of the file-name rule

**Agent:** opus, medium

Read `.claude/rules/contracts.md`.

`SongMetadata.suggestedFileName` in `dom/SongMetadata.java` promises to replace `"`, but a `SongTitle` holds no straight
quote, because it turns each into a curly one.

- Remove `"` from `FILE_NAME_GAP_PATTERN`. Its comment adds that a title holds no straight double quote, which Windows also refuses.
- The clause becomes: "one space stands for each run of white space and of the characters `/ \ : * ? < > |` in the title, and
  the result neither starts nor ends with one".

The row "each character that a file name cannot hold is a space" of `SongMetadataTest` then covers the whole list and does not change.

**Result:** The rule for the file name that Save suggests listed the straight double quote among the characters that become a
space. That could never happen, because a title turns each straight quote into a curly one, and a curly quote is permitted in a
file name. The rule and its promise now list only the characters that a title can hold, and a comment says why the straight quote
is absent. The suggested names do not change, and the existing test now covers every character in the list.

## ✅ Fix 12: Join the letters that the suggested file name splits

**Agent:** sonnet, medium

Read `.claude/rules/contracts.md` and `guides/conventions/testing-unit.md`.

`SongMetadata.suggestedFileName` in `dom/SongMetadata.java` splits each letter into its parts (Unicode form NFD) to delete accents, and
never joins what is left. A Korean syllable stays as three characters, and the Bengali vowel sign `ো` as two.

- Normalize to form NFC after the diacritics are deleted.
- Add to the contract: "`@invariant` the result is in Unicode normalization form NFC".
- Add two rows to `src/test/java/songscribe/dom/SongMetadataTest.java`: a title with the Korean syllable U+D55C, and one with a Bengali letter followed by the vowel
  sign U+09CB. Each stays as it is. Write them as `\u` escapes, so that the source shows which form is expected.

**Result:** To remove accents, the program takes each letter of the title apart into its pieces. Before, it never put the remaining pieces back together, so the name it offered for a new file held a Korean syllable as three separate characters and the Bengali vowel sign "o" as two. It now joins them again after the accents are removed, so such a title appears in the suggested file name as it was typed, and accented Latin letters still lose their accents. The description of the method now promises the joined form, and two new test cases cover the Korean syllable and the Bengali vowel sign. No test was run; the final check runs them.

## ✅ Fix 22: Derive the expected name of the largest song number

**Agent:** sonnet, low

In `src/test/java/songscribe/dom/SongMetadataTest.java`, the row "a longer number stays whole" builds its number from
`SongNumber.MAX` and expects the literal `"1000 Aspiration"`. Expect `SongNumber.MAX + " Aspiration"`.

**Result:** The test of the suggested file name took the largest allowed song number from the program but had the expected name typed out as "1000 Aspiration", so raising that limit would have made it fail although nothing was wrong. It now builds the expected name from the same limit. No test was run; the final check runs it.

## ✅ Fix 7: Correct the file-name rule in the register

**Agent:** sonnet, low

In *Settled promises* of `plans/design-pass-register.md`, the entry on the file name that Save suggests says that a space replaces each
character. Write: "The file name that Save suggests for a song that was never saved holds one space in place of each run of white
space, line breaks included, and of the characters of the title that a file name cannot hold (`/ \ : * ? < > |`): "AC/DC" and "AC / DC" both suggest "AC DC"."

In `plans/design-pass-28b/record.md`, delete the *Findings raised* item that starts "The line on the suggested file name". In the item on behavior that
changed, remove `"` from the list of characters.

**Result:** The project's list of settled behavior said that the file name Save suggests has a space in place of each character
that a file name cannot hold, and it listed the straight quote among them. It now says that one space stands for each run of such
characters and of white space, line breaks included, without the straight quote. The working notes of this pass were brought in
line. Only documents changed, so the app behaves as before.

## ✅ Fix 11: Turn a short A into a plain letter with one pattern

**Agent:** sonnet, medium

Read `guides/conventions/comments.md`.

In `dom/TextRule.java`, `shortAPattern` takes two texts that can be swapped without a compile error, and `withPlainA` states the plain letters a second time.

- Replace `SHORT_SMALL_A_PATTERN` and `SHORT_CAPITAL_A_PATTERN` with one pattern for the four forms: U+0103, U+0102, and `a` or `A` followed by U+0306, each with
  no combining mark after it.
- `withPlainA` replaces each match with the first character of the match in Unicode form NFD, which is its plain letter.
- Delete `shortAPattern`.

The behavior does not change, and `testOnlyAShortAWithNoFurtherMarkBecomesThePlainLetter` of `TextRuleTest` already covers it.

**Result:** Before, the code searched each text twice, once for a small short A and once for a capital one, and each search was told in two places which plain letter to use. The helper that built the searches took two texts that could be swapped by mistake. Now one search finds all four forms, and the plain letter comes from the letter that was found, by splitting it into its base letter and its breve. The helper is gone. A user sees no change: `ă` and `Ă` still become `a` and `A`, and a short A with a further mark still stays. No test changed; `TextRuleTest` is the class that covers this.

## ✅ Fix 13: Clean the text of a text-only tempo mark once

**Agent:** sonnet, low

In `dom/TempoMarking.java`, the constructor of `TextOnly` calls `accepts`, which cleans the text, and then cleans it again. Clean
it once at the start, then throw the same exception when the result is empty. `accepts` and its contract stay for its other two callers.

**Result:** When a tempo mark that is only text was created, its text was cleaned twice: once to check that something was left, and again to store it. It is now cleaned once, and the cleaned text is both checked and stored. A user sees no difference: the same text is kept, and text that cleans to nothing is refused as before.

## ✅ Fix 3: Add a missing file extension in one place

**Agent:** sonnet, medium

`PlatformFileDialog.showSaveDialog` in `ui/dialog/PlatformFileDialog.java` adds a missing extension with a loop of its own.
`FileUtils.ensureExtension` in `util/FileUtils.java` holds the same rule and has no caller.

- `ensureExtension` returns the file when `hasExtension(file, extensions)` is true. Otherwise it adds a period and the first extension. Delete `toDotExt`.
- Its Javadoc states the precondition: each extension is lower case and has no period.
- `showSaveDialog` returns `FileUtils.ensureExtension(dialog.getFile(), extensions)`, and its loop is deleted.
- Delete `getFilename`, `getDirectory` and `getDocumentsDirectory` from `FileUtils`. They have no caller.

**Result:** The save window had its own code to add a missing file extension, and an unused second copy of the rule
existed. The save window now uses that second one, and it is the only code that adds the extension. Three unused
file helpers are deleted. Saving works as before: a name without `.musicxml` gets it, and a name that has it in any
case stays unchanged. The save window now also states what form its extensions must have, which the section did not ask for.

## ✅ Fix 4: State what the line filter of a text field does

**Agent:** opus, medium

Read `.claude/rules/contracts.md` and `guides/conventions/comments.md`.

The Javadoc of `MaxLinesDocumentFilter` in `ui/component/InputUtils.java` leaves out what the author of a dialog must know. Keep what it
says about Enter past the limit, pasted text and why a filter may only beep. Add:

- It beeps whenever it refuses or changes an edit, except when the only change is that a line break becomes a line feed.
- Every line break that goes in becomes a line feed.
- A line with no visible text is removed as it is typed, except a last line that `{@link LineBudget#foldWhileEditing}` keeps. So a space typed into an empty field is taken
  out again.

The comment in `applyEdit` says that the comparison answers "was a break dropped?". Make it say "was a break or a line dropped?", and keep its reason for the conversion.
The behavior does not change.

**Result:** The description of the filter that limits the lines of a text field, such as the title, covered only a surplus line. It did not say that
the filter also takes out a line that shows nothing, so a space typed into an empty field disappears with a beep. It now says this, and
that every line break is stored in one form, and when the filter beeps. The comments in the code now also speak of a dropped line, not only of a
dropped line break. One of them, on why the surplus is taken out in a second step, is not in the list above. Only descriptions changed, so the
app acts as before. The IDE shows no warnings in the file.

## ✅ Fix 5: Correct the promise of the guard for a required field

**Agent:** opus, medium

Read `.claude/rules/contracts.md` and `guides/conventions/dialogs.md`.

`NonBlankGuard`, `NonBlankTextArea` and `NonBlankTextField` in `ui/component` promise that the field is never blank once focus has left it.
A field that started blank stays blank, as in `OtherValueDialog`, which opens with an empty field.

- `NonBlankGuard` promises instead: "When focus leaves the field blank, the field gets its last remembered text back. It stays blank when it never had any, so the dialog must still
  refuse a blank value. The field never carries leading or trailing whitespace once focus has left it."
- `NonBlankTextArea` and `NonBlankTextField` lose the sentence in bold and refer to `NonBlankGuard` for the rule. They keep what each says about `rememberCurrentText`, and the area
  keeps what it says about line breaks.

**Result:** The description of the guard for a required field, such as the title, said that the field is never blank after the user leaves it.
That is wrong for a field that opened empty, because the guard has no earlier text to put back. The description now says so, and it tells
the author of a dialog that the dialog must still refuse a blank value. The two text fields that use the guard now refer to it and do not
repeat the rule. A second sentence in the guard, on why the user can always leave the field, made the same wrong claim. It is corrected too,
although the section does not name it. Only descriptions changed, so the app acts as before.

## ✅ Fix 10: State only what a caller of `cancelSavePanel` needs

**Agent:** sonnet, low

Read `.claude/rules/contracts.md`.

The Javadoc of `cancelSavePanel` in `src/test/java/songscribe/e2e/AppDriver.java` opens with a list of its steps. Replace that
sentence with "The save panel need not be open yet." Keep the warning about the event thread and the `@return`.

**Result:** The description of this test helper said that it waits for the save panel and then cancels it. It now says that the save panel need not be open
yet, which is what a test must know before it calls the helper. The warning about the event thread and the description of the returned file name are
unchanged. No code changed.

## ✅ Fix 14: Test the place on an attribution

**Agent:** sonnet, medium

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`. Fix 2 made `Attribution` clean each line of the place.

In `src/test/java/songscribe/dom/AttributionTest.java`, `testNormalizePlaceCleansTheTextAndIsIdempotent` calls `PLACE_RULE` and never builds an `Attribution`, so it passes when the
constructor cleans nothing.

- Replace it with `testThePlaceIsCleanedOnConstructionAndKeepsAShortA`, which builds an `Attribution` from each raw place and checks `place()`.
- Its rows are `"  New   York -- \"Brahmă\" "`, which gives `New York — “Brahmă”`, and a place of two lines with a blank line between them and spaces in front of the second, which gives the two lines alone.
- Delete the rows that only repeat `TextRuleTest`.

**Result:** The old test cleaned raw text with the cleaning rule by itself and never built an attribution, so it passed even if a new attribution kept the place exactly as typed. It now builds an attribution from each raw text and reads the place back. One row checks that extra spaces go, that two hyphens become a dash, that straight quotes become curly and that a short A stays. The other checks that a place typed over two lines, with a blank line between them and spaces in front of the second, becomes the two lines alone. The other rows are deleted. A change that stopped cleaning the place of a song would now fail this test.

## ✅ Fix 17: Use one list of line breaks in the text tests

**Agent:** sonnet, low

This fix includes finding 19, because both remove a copy of the same list. Read `guides/conventions/testing-unit.md`.

- `testFoldWhileEditingReadsEveryLineEndingTheSameWay` in `src/test/java/songscribe/dom/LineBudgetTest.java` lists five line breaks and leaves out U+000B and
  U+2029. Make `LINE_BREAKS` of `src/test/java/songscribe/dom/TextRuleTest.java` package-private, and use it there.
- In `src/test/java/songscribe/dom/AnnotationTest.java`, delete `testEveryLineBreakSplitsABelowStaffAnnotation`, `lineBreaks` and its Javadoc. `TextRuleTest` checks the same
  breaks on the operation that an annotation uses.
- In the class comment of `AnnotationTest`, remove "and whether it holds a line break".

**Result:** The test that folds a text while the user types had its own list of line breaks, which missed two of them (the vertical tab and the paragraph separator). It now uses the one list that the text-rule tests use, so all eight kinds are checked. The annotation test that repeated the same check with a third copy of the list is deleted, and the annotation test's class comment no longer mentions line breaks. No test was run; the final check runs them.

## ✅ Fix 18: Delete the test of an error that no caller can cause

**Agent:** sonnet, low

In `src/test/java/songscribe/dom/AnnotationTest.java`, delete `testOfRejectsTextThatHasNoText` and `textCasesWithoutText`. Visible text is a precondition of
`Annotation.of`, and every production caller meets it. Keep `testOfAcceptsTextThatHasText`.

**Result:** The annotation tests also checked that making an annotation from text with nothing visible in it fails with an error. The app never does that, because every place that makes an annotation checks for visible text first. That test and its list of cases are deleted. The test that text with something visible is accepted stays, and the cases with nothing visible are still used to check how the app decides whether a text is visible. The app is unchanged.

## ✅ Fix 20: Test a quote after an en dash and before a digit

**Agent:** sonnet, low

Add three rows to `punctuationCases` in `src/test/java/songscribe/dom/TextRuleTest.java`. Give each a description of its own:

- `1931–"om"` gives `1931–“om”`: an en dash before a quoted word opens.
- `"I was–"` gives `“I was–”`: an en dash before a quote that ends a phrase closes.
- `a--"108"` gives `a—“108”`: a dash before a quoted number opens.

**Result:** No test showed which way a quotation mark curls after an en dash (the shorter dash), or before a number. Three new
test rows now do: the mark before a quoted word after an en dash opens, the mark that ends a phrase after an en dash closes, and
the mark before a quoted number after a long dash opens. In practice, a later change that curls one of these marks the wrong way
makes a test fail. No app code changed. No test or compile was run; the IDE shows no errors in `TextRuleTest`.

## ✅ Fix 15: Test that every text of a song survives a save

**Agent:** sonnet, medium

Read `guides/conventions/testing-unit.md` and `guides/subsystems/lyrics.md`.

`src/test/java/songscribe/io/musicxml/UnstorableCharacterRoundTripTest.java` checks five of a song's texts. Each text is cleaned at a place of its own, and a song file with a character that XML cannot hold
does not open again.

- Add a row for the subtitle, the place, the composer, the lyricist, a syllable, the lyrics below the score, the translation and the footnotes. For the lyricist, give the composer another name.
- The class comment says that there is one row for each text that a song stores, because each is cleaned at a place of its own. Remove the sentence about the title.

**Result:** The test gave characters that a file cannot hold to five texts of a song. It now also gives them to the subtitle, the place, the composer, the lyricist, a syllable, the lyrics below the score, the translation and the footnotes, so it covers thirteen texts. The lyricist row names another composer. Each row checks that the text is clean in the song and unchanged after a save and reopen. The class comment states one row for each stored text. The test has not been run yet; the final check runs it.

## ✅ Fix 16: Check the words of a wrapped title on every searched text

**Agent:** sonnet, medium

Read `guides/conventions/testing-unit.md`.

In `src/test/java/songscribe/ui/component/score/BalancedWrapTest.java`, `testWrapKeepsEveryWordInOrder` can fail only when the exact lines beside it are wrong.

- Delete it.
- In `testNoOtherSplitUsesFewerLinesOrBalancesThemBetter`, also assert that the wrapped lines joined with single spaces equal the input text. Rename the test so that its name covers this promise too.
- In `searchedTexts`, make the word at each position of a letter of its own, so that two words of one length differ.

**Result:** The test that checked that wrapping keeps every word ran only on the hand-written examples, where it added nothing to the check of the exact lines. It is deleted. The test that tries many generated titles now also checks that the wrapped lines, put back together, are the original text, and it is renamed to `testWrapKeepsTheWordsInOrderAndNoOtherSplitIsShorterOrBetterBalanced`. Words in different positions of a generated title now use different letters, so a wrap that swapped or repeated words of one length now fails the test.

## ✅ Fix 21: Test an edit that replaces a selection

**Agent:** sonnet, medium

Read `guides/conventions/testing-unit.md`.

In `src/test/java/songscribe/ui/component/MaxLinesDocumentFilterTest.java`, every case inserts at one position. Give `EditCase` a start and an end, and pass both to `replaceRange`. Add two rows on
`"One\nTwo"`:

- replacing `"\nTwo"` with a line feed gives `"One\n"`;
- replacing `"Two"` with `"x\ny"` gives `"One\nx y"`.

**Result:** Before, the test of the line limit only typed or pasted at one spot, so nothing checked what happens when text is selected first. It now also covers two such cases in a two-line field that holds "One" and "Two": pressing Enter with the line break and "Two" selected leaves "One" and an empty second line, and pasting the two lines "x" and "y" over "Two" gives the second line "x y". This means a mistake in how the field counts lines while replacing a selection would now be caught. The tests have not been run yet; the final check runs them.

## ✅ Fix 23: Take the word for a dotted note from the strings

**Agent:** sonnet, low

Read `guides/conventions/testing-e2e.md`.

In `src/test/java/songscribe/e2e/PreviewHoverTest.java`, the check that the status bar names the dot and the duration expects the literal `"Dotted "`. Build the expected text from
`Strings.get(Strings.STATUS_BAR_DURATION_DOTTED)`, with its first letter in upper case, a space and the label of the note type.

**Result:** The test expected the English word "Dotted", written into the test itself. It now takes the word from the app's strings, gives it a capital first letter and adds the name of the note's duration. A change to the wording
of that string no longer makes the test fail. The test is not run yet; the *Final check* already lists it.

## ✅ Fix 24: Write invisible test characters as escapes

**Agent:** sonnet, low

Some strings hold characters that a reader cannot see. Replace each with its `\u` escape, and change no other character:

- `PASTED_TEXT` in `src/test/java/songscribe/io/musicxml/UnstorableCharacterRoundTripTest.java`;
- the row "characters that a file cannot hold alone have no text" in `src/test/java/songscribe/dom/AnnotationTest.java`;
- in `src/test/java/songscribe/dom/TextRuleTest.java`, the lists `storable` and `unstorable` of `testOnlyTheCharactersThatAnXmlDocumentCannotHoldAreRemoved`, and three rows of `typographicCases`: the character that a file cannot hold, and the two with an ideographic space.

Write a character beyond the basic plane as its two surrogates. Read the code points of the present characters before the change, and compare them after it.

**Result:** Before, these test strings held the characters themselves, so a reader saw a blank or nothing and could not tell which character a test used. Now each one is written as its `\u` escape: U+D7FF, U+FFFD, U+FFFE, U+FFFF, U+3000 (the ideographic space), and U+10000 and U+10FFFF as their two surrogates. The code points are the same as before, so the tests check the same text.

## ✅ Fix 26: Reduce the file window class to the two windows that the app shows

**Agent:** opus, medium

Read `.claude/rules/contracts.md`.

`PlatformFileDialog` in `ui/dialog/PlatformFileDialog.java` has two uses: `MainFrame.showOpenDialog`, which opens a window with several filters, and its own static `showSaveDialog`, which uses one
filter. `getFileFilter`, `setMultiSelectionEnabled`, `getFiles` and the constructor with `directoriesOnly` have no caller. The extension loop of `getFileFilter` goes with the method. The fields `originalFilters` and
`convertedFilters` are read only there. `isOpenDialog` is fixed by which of the two windows is shown, `directoriesOnly` is always false, and `initialFilterIndex` is always 0.

- Make `PlatformFileDialog` a final class with a private constructor, no fields and two static methods. Both return null when the user cancels.
- Add `static @Nullable File showOpenDialog(Window mainFrame, String title, SystemFileChooser.FileNameExtensionFilter... filters)`. It makes the chooser as the constructor with several filters does now, with the first
  filter selected. State that there is at least one filter.
- `showSaveDialog` keeps its signature, its contract and its call to `FileUtils.ensureExtension`. It makes its chooser with the one filter, as `setFileFiler` does now, and sets the suggested name.
- Keep the calls on the chooser and their order as they are for each window. The open window calls `addChoosableFileFilter` for each filter, and the save window does not.
- Delete every other member of the class.
- `MainFrame.openFilters` builds `SystemFileChooser.FileNameExtensionFilter` values, and `MainFrame.showOpenDialog` opens the file that the new method returns, unless it is null.
- Delete `util/ExtensionFileFilter.java`. It only adds the extensions in parentheses to the description, and `convertFilter` takes them off again. Pass the description from `strings.properties` directly, so the user sees the same text.
- In row `28c` of `plans/design-pass-register.md`, remove `ExtensionFileFilter`.

Add no test: the class only shows native windows.

**Result:** The class that shows the native file windows could be set up in several ways that the app never used: to choose folders, to choose several files, and to report which kind of file the user picked. It now has
two methods, one that shows the open window and one that shows the save window. Each gives the chosen file, or nothing when the user cancels. A second class, which added the file extensions to the name of each kind of
file only for the first class to take them off again, is deleted. By reading the code, the user sees the same windows, with the same names and the same first choice. No window was shown to confirm this; the final check
asks the user to look at them.

## ✅ Fix 27: Test that the app keeps the character U+E000

**Agent:** sonnet, low

In `src/test/java/songscribe/dom/TextRuleTest.java`, `testOnlyTheCharactersThatAnXmlDocumentCannotHoldAreRemoved` takes the character at each end of each range that an XML document can hold. In its list `storable`, the entry between
`"\uD7FF"` and `"\uFFFD"` is an empty string, which always passes. Replace it with `"\uE000"`, written as that escape, the first character of its range.

**Result:** The test listed an empty string where it meant to check the character U+E000, so nothing checked that the app keeps it. The list now holds `"\uE000"`. If text cleaning ever removed the first character of that range, the test would now fail. The test has not been run; the final check runs it.

## ✅ Final check

**Agent:** opus, medium

1. Run `ide_optimize_imports` on each Java file that the fixes changed.
2. Run the whole unit suite with `./scripts/test.sh unit`, because the readers, the shared MusicXML test frame and the song files changed. It builds both trees. The classes that cover the fixes
   are `TextRuleTest`, `LineBudgetTest`, `SongTitleTest`, `SongSubtitleTest`, `CreditedNameTest`, `AttributionTest`, `AnnotationTest`, `SongMetadataTest`, `TempoMarkingTest`,
   `SongTitleReadTest`, `SongNumberReadTest`, `SongFileLoaderTest`, `AccidentalLoadTest`, `HeaderRoundTripTest`, `HeaderDamagedReadTest`, `UnstorableCharacterRoundTripTest`, `OutputTest`, `ReportRowsTest`,
   `SongSettingsControllerTest`, `MaxLinesDocumentFilterTest` and `BalancedWrapTest`. When a test finds a report entry that it did not expect, look first for a test document with no title.
3. The main session then runs these e2e methods, and no others. The first two are changed tests and run first:
   - `PreviewHoverTest.testThePreviewFollowsThePointerWithItsDotAndSignAndTheStatusBarNamesEachPitchOnce`: fix 23 changed it.
   - `SongSettingsDialogTest.testOkCommitsTheTitleTheNumberTheSubtitleThePlaceAndTheDateOfBothTabsAndTheScoreShowsTheTitle`: fix 2 changed its expected place, the cleaning of the place field and how OK makes the title.
   - `SongSettingsDialogTest.testABlankTitleDisablesOkAndLeavingItRestoresTheTitleWithAnAlert`: fix 1 changed what a blank title field does to OK and to the preview.
   - `SongSettingsDialogTest.testTakeFillsTheTitleFromTheLyricsAndChangesThePreview`: fix 1 changed the text that the Take button gives.
   - `SongSettingsDialogTest.testEnterStartsTheSecondTitleLineWhichKeepsATypedSpaceAndAThirdLineIsRefused`: fix 2 changed the fold that runs on each key.
   - `SaveBlockedByLintTest.testYesOnSaveWritesTheFile`: fix 1 changed the check that Save makes.
   - `MessagesPanelMarksTest.testOpeningAFileWithFindingsShowsTheHiddenPanel` and `MessagesPanelMarksTest.testAChangeRowWithNoPlaceDrawsNoPlaceLine`: fix 1 gave their song files a title. Both read the change rows, and a file
     with no title now adds one.
   - `SuggestedFileNameTest.testSaveAsOfANewSongSuggestsItsNumberAndTitle`: fixes 6 and 12 changed the suggested name, and fix 26 changed how the save window is made. The test shows that window and reads the name.
4. No e2e test shows the native open window, and none accepts the save window. In the final message, ask the user to choose File > Open and check that the window lists the same three kinds of file, with all supported files selected, and
   that Cancel opens nothing. Ask them also to save a new song under a name without an extension and check that the file gets `.musicxml`.

**Result:** Steps 1 and 2 are done. `ide_optimize_imports` ran on the 44 Java files that the fixes changed or added, and it changed none of them. `./scripts/test.sh --keep-going unit` built both trees and ran the whole
unit suite: 5566 tests passed, none failed, and nothing needed a correction. Each of the 21 classes that step 2 names ran. Step 3 is done by the main session: all nine e2e methods passed on their first run, with no revision. Step 4 waits for the user.
