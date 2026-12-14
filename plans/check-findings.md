# Fixes: credits and dates

These are the approved fixes of run 3 in `plans/check-runs.md`. Every item here is approved. Build all of them, and ask only where an item says so. Delete this file when they are committed, because `/check` does not start while it exists.

Paths are relative to `src/main/java/songscribe/`, and tests to `src/test/java/songscribe/` (written `T:`), unless a path says more. Find each place by its name, because the line numbers move as you work.

## How to work

- Read before you start: `~/.claude/guides/design.md`, `guides/conventions/contracts.md`, the sections *Contracts in Javadoc* and *Signature Rules for Contracts* of `.claude/rules/java.md`, `guides/conventions/strings.md`, `guides/conventions/bindings.md`, `guides/conventions/dialogs.md` and `guides/subsystems/change-report.md`.
- Read before you change a test: `guides/conventions/testing-common.md`, `guides/conventions/testing-unit.md`, and `guides/conventions/testing-e2e.md` for an e2e test.
- Build in the order of the sections. Compile and test once at the end of *The dates*, and once at the end of the rest.
- Run only these unit classes: `PartialDateTest`, `PersonYearsTest`, `AttributionTest`, `SongMetadataTest`, `LegacyMusicDateTest`, `MusicXmlDateReadTest`, `ReportRowsTest`, `SongSettingsControllerTest`, `LegacyDamagedMarkTest`, `LegacyLyricScriptTest`, `SongFileLoaderTest`, `SongLoaderTest`, `GraceGlissandoReadTest`, and each class that you add. Run the e2e methods of `SongSettingsDialogTest` that reach the date row, the two name fields, the fonts or the *Take* button.
- `.claude/rules/development.md` says when an e2e run needs the approval of the user.

## The dates

### Finding 8. Split "no date" from "a stated date"

`dom/PartialDate.java` has four kinds: `EmptyDate`, `YearOnly`, `YearMonth` and `YearMonthDay`. `EmptyDate` answers `""` as its text, and the file writer learns from `""` that a song has no date. The other three kinds each repeat the check and the text of the year.

- Split the sealed type one level: `EmptyDate`, and a sealed type for a stated date that permits the other three. Only a stated date answers its `Year` and its ISO text. Write the check of four digits and the text of the year once.
- `PersonYears.contains` then has two cases: no date, and a stated date.
- `HeaderBuilder.HeaderText` (`io/musicxml/HeaderBuilder.java`) asks whether a date is stated, and compares no text with `""`. It still writes the credit for the date of the music when there is no date, as today.
- `SongSettingsDateInputRow.setDate` writes `""` into the year field for no date. `AttributionFormatter.formatDate` gives `""` for no date.
- Move `ISO_DATE_PATTERN` out of the interface, where each field is public.

### Finding 1. Always write the digits 0 to 9

`PartialDate` formats the year, the month and the day with `String.format` and no locale. On a computer set to Bengali, Marathi, Nepali, Persian or Egyptian Arabic, Java writes other digits. The reader accepts only 0 to 9, so the song loses its dates when it opens again. The year field of the settings dialog also refuses the text, and OK then saves no date.

- Give `Locale.ROOT` to each of these calls, and to the call for the copyright year in `HeaderBuilder.HeaderText.of`.
- State in the Javadoc of `isoDate` that the digits are 0 to 9 in every locale.
- Add no test. A test would have to change the default locale of the whole process.

### Change the first year of Sri Chinmoy to 1940

In `dom/PersonYears.java`, `SRI_CHINMOY` becomes 1940 to 2007. The messages take the years from the type, so no string changes.

### Findings 2 and 24. Read no credit from a `.mssw` file

Every `.mssw` file still opens, with Sri Chinmoy as the composer and the lyricist. Version 2 files were made only during development. All version 1 files that were checked name Sri Chinmoy or nobody.

- In `io/SongIO.java`, delete the reading of the tags `composer`, `lyricist`, `lyricssource`, `arrangement`, `lyricsDate` and `rightinfo`, with the constant and the field of each one.
- Delete `parseLyricsDate`, `invalidLyricsDate`, `parseLegacyAttributionBlob`, `parseLegacyDateLine`, `legacyDateLine`, `MONTH_NAMES`, `BY_PREFIX`, `isV10File`, `isLegacyAttributionFile` and `FIRST_ATTRIBUTION_TAGS_VERSION`.
- Keep the tags `subtitle`, `place`, `year`, `month`, `day` and `unofficialTranslation`. A version 1.0 file has no such tag for the place or the date, so both are empty, with no report.
- `finishBuild` gives a blank composer and a blank lyricist, which `Attribution` makes Sri Chinmoy. The source of the words is `LyricsSource.LYRICIST`, with no arrangement and no date of the words.
- Delete the alert for a bad date of the words: the class `LoadWarning`, the loop over `warnings()` in `ScoreView.openFile`, and the strings `alert.lyrics.date.invalid` and `alert.title.lyrics.date`.
- Delete only the `warnings` component of `SongLoadResult.Success`, `ReaderBuild`, `LegacyBuild` and `SongMapper.Build`. The last three types stay, because item 10 of pass 12b decides them.
- Delete the fixture `src/test/resources/fixtures/lyrics-date-invalid.mssw`. No test names it.
- Remove the credit tags from the documents in `T:io/LegacyLyricScriptTest.java`, `T:io/SongFileLoaderTest.java` and `T:io/musicxml/GraceGlissandoReadTest.java`.
- In `T:io/LegacyMusicDateTest.java`, delete the six `dateLine` rows and `V1_0_DOCUMENT`.

### Findings 4 and 7. One conversion from the text of a date to a date

Today `SongIO.musicDate` and `HeaderMapper.parsedDateOr` each have their own rules for a damaged date. `SongIO` can also report one date twice, first "a part was kept" and then "out of range", and the first message is then false.

Build one conversion in `dom`, beside `PartialDate`. Each reader gives it the parts that its file states and the original text. It answers one value that holds the date and, when something was lost or changed, the entry for the report. It reports nothing itself.

`Attribution.ofFile` takes two of these values in place of its two dates, and it is the only code that reports them. For each date it reports the range entry alone when the year is out of range, and otherwise the entry that the value holds. No reader reports a date itself, so one date gives at most one entry.
These are the rules for both formats, and for the music and the words:

| The file states | The song gets | The report |
|---|---|---|
| Nothing, or blank text | no date | nothing |
| A year that is not four digits, or no year | no date | the text is not a date, as today |
| A month that is not 1 to 12, or a day with no month | the year | a part was kept, as today |
| A day that the month does not have in that year | the last day of that month | the day was changed, and to which date |
| A year out of the range of the person | no date | out of range, as today |

- The calendar decides the last day: 31 February 1983 becomes 28 February 1983, and 31 February 1984 becomes 29 February 1984. Use `java.time.YearMonth.lengthOfMonth`.
- The range of the person is judged last, on the date that the conversion gives.
- MusicXML today drops a date with a month that does not exist. With the table it keeps the year, as the old format does.
- MusicXML text that is not in the form of an ISO date, such as "1970s", states no readable year.
- In `SongIO`, the `month` and `day` tags stay integers that refuse the file when they are not numbers. Hold them as integers, and delete `NO_SUCH_DAY` and `dayNumber`.
- Delete `parsedDateOr` and its fallback argument, which is always "no date".
- The reason "a part was kept" exists only for the music. Give it and the new reason a `ChangeReason.DatedPart`, as `NoDate` has, with a string for each part.
- The heading `ChangeHeading.DATES_REMOVED` ("A date, or a part of a date, was removed") is not true for a changed day. Give the heading a text and a name that cover both cases.
- `PartialDate.parseIsoDate` keeps its present promise where `parseYear` uses it. If nothing else in production calls it after this change, let the conversion hold that code, and move the cases of `T:dom/PartialDateTest.java`.
- Write a full contract for the conversion, and a table of test cases from it: one row for each row above, and February in a leap year and in another year.
- `T:io/LegacyMusicDateTest.java` and `T:io/musicxml/MusicXmlDateReadTest.java` then keep only what differs between the readers: which tags or fields each one reads, and that its report arrives. The old reader has no date of the words and no other person, so `T:io/PersonDateCase.java` serves only the MusicXML test. One row for the old reader gives a year out of the years of Sri Chinmoy.
- In `MusicXmlDateReadTest`, the two rows with `1983-02-31` now give `1983-02-28`, which is `VALID_DATE`, and `Attribution` merges two equal dates. Use another valid date beside the impossible one.
- Add one row with a damaged day in a year that is out of range, and expect one entry.

### Finding 6. `Attribution` refuses a year out of the range of its person

No song holds such a year today, because the load drops it and the dialog refuses it. But the type accepts it, so a later commit route could save it.

- `SongSettingsDateInputRow.getDate` answers no date when the year is out of the range of its person. Delete the sentence in its Javadoc that says otherwise.
- `isDateInRange` and the clearing must judge the date that the controls hold, not the answer of `getDate`. Replace the pair "in range?" and "clear" with one operation of the row: clear the date if the person excludes it, and answer whether it did. `SongSettingsAttributionTab.PersonVerifier` uses it. `verify` still only asks and clears nothing.
- The constructor of `Attribution` throws for a music date out of the years of the composer, and for a words date out of the years of the resolved lyricist. It judges both dates before it makes a words date that equals the music date absent.
- The tab and the constructor find the person with the same functions from the same two fields, so the preview cannot make the constructor throw. Keep that: `composerYears` uses the composer, and `lyricistYears` uses `resolveLyricist`.
- Delete the comment that argues that "at most one date is out of range" only if the new code does not need it.
- Add a unit test for the two refusals.

### Finding 9. The list of days holds values

`SongSettingsDateInputRow` reads the day as a position in the list that can be null, with position 0 for "no day".

- Give the list values, with one value for "no day", as `MonthChoice` does for the months. Delete `NONE_INDEX` and the throw in `getDate`.
- Keep the drop of a day that the month does not have in `getDate` (`PartialDate.ofDayInMonth`). When the month changes, the preview can ask for the date before the list offers the days of the new month.
- Correct the class Javadoc, which describes the positions.

### Finding 3. Tab goes from the year to the month

The row learns of a new year only when the year field loses the focus. Java picks the next control before that, and the month list is still disabled then, so Tab goes past the month and the day.

- Enable the month list and the day list from the year as it is typed (`Timing.WHILE_TYPING`).
- Keep the rest on the commit of the field: the clearing of the month and the day, the list of days, and the preview. An unfinished year must clear nothing, and the preview must not change the height of the window while the user types.
- `BoundText.associate` keeps only the last property made for a field. Make the property that follows the typing first, so that a write from the code still goes to the property of the commit.
- Add an e2e test: type a year in a song with no date, press Tab, and find the focus in the month list.

## The rest

### Finding 5. Count the words of a title correctly

`SongMetadata.titleFromLyrics` counts each space and each line feed as the end of a word. Two together use up two of the words that the user asked for, so the title is too short.

- Count a run of spaces and line feeds as one end of a word, and write one space for it.
- Change nothing else. "one--two" stays whole in a title, as item 16 of `plans/design-pass-12e/findings-3.md` states.
- Add no unit test, because that item deletes the method.

### Finding 11. The settings dialog hands back only the six fonts that it edits

`SongSettingsDialog` keeps a copy of its input that can be null, only to carry the Bangla font and the footnote font through.

- `SongSettingsOutput` holds the metadata and the edited fonts, as a record of their own. The record holds a map from `FontKey` to `Font` that cannot change, and its constructor refuses a map whose keys are not exactly the six edited roles. So `validate` always finds a lyrics font. Six `Font` components are ruled out, because a call site could swap them.
- `SongSettingsController.commit` copies the fonts of the song, puts the edited fonts on the copy, and gives the copy to `Song.setFonts`. Item 1 of `plans/design-pass-12e/findings-3.md` later replaces the copy with `DocumentFonts.withFont`. An OK that changes nothing still adds no undo step. `validate` reads the lyrics font from the map.
- Delete the field `input`, `requireInput` and the exit in the dialog. Correct the Javadoc of `SongSettingsOutput`.

### Finding 12. Delete two methods that nothing calls

In `ui/component/NumericTextField.java`, delete `hasValidValue`, `isValidValue`, the field `range`, and the second paragraph of the class Javadoc. Delete the Javadoc of the first constructor, which repeats the class Javadoc. On the second constructor, state that the range is asked for again at each check.

### Finding 13. Write the missing contracts

- `Attribution.ofFile`: a full contract. A date out of the years of its person is absent in the result. Each date gives at most one report, as *Findings 4 and 7* states. Both dates are judged before equal dates are merged. Delete the comment in its body that says this.
- `PersonYears`: a full contract for `of` and `contains`. The name may be raw text. A blank name is Sri Chinmoy. A name that holds Sri Chinmoy and another person is another person. The first and the last year belong to the range. No date is in every range.
- `LyricsSource`: the names of the constants are written to MusicXML files, so a new name makes each saved file that holds the old one unreadable.

### Finding 15. Correct the Javadocs

- Delete the Javadoc of `SongSettingsDialog.populate`. It says that the attribution preview reads the title tab, which is false.
- `SongMetadata.normalizeTitle` and `normalizeSubtitle`: keep the `@invariant` lines and the one fact that the code does not show, which is that a blank last line is dropped. Delete the steps, the callees and the list of callers.
- `Attribution.normalizePlace` and `normalizePerson`: state the result and not "as `StringUtils.processText` returns it". Read `StringUtils.processText` for the result.
- The constructor of `SongSettingsDateInputRow` and `SongSettingsAttributionTab.getAttribution`: keep only what a caller needs.
- `SongSettingsDateInputRow.setDate` and `SongSettingsAttributionTab.populate`: replace the order of the steps with what goes wrong in another order.
- `SongIO.DocumentReader.finishBuild`: keep "must be called once", and delete the `@throws`. `musicDate` goes or changes with Finding 7, and its `@effects` goes too.

### Finding 16. Rename

Use `ide_refactor_rename` with `relatedRenamingStrategy: "none"`, with `dryRun: true` first. A rename also changes Markdown files, and this file and others in `plans/` are not committed. So run `git add plans/` directly before each rename. After it, list the changed files with `git diff --name-only -- plans specs`, and restore each one with `git restore -- <path>`, which takes the text from the index.

- `Attribution.date` becomes `musicDate`.
- `PartialDate.YearMonth` becomes `MonthOfYear`.
- `SongSettingsDialog.textTab` becomes `titleTab`.

Do not rename `AttributionFormatter.oxfordJoin` or `Attribution.normalizePerson`. Pass 12b decides them.

### Finding 17. Small corrections

- `io/musicxml/HeaderBuilder.java`: five methods repeat the chain `song.getMetadata().attribution()`. Use local variables.
- `SongIO`, at two places: an empty title becomes the literal "Untitled". Use `Strings.get(Strings.DOCUMENT_UNTITLED)`.
- `AttributionFormatter.sharedAuthor`: delete the check for an empty lyricist, which the record never holds, and the word "non-empty" in the Javadoc.
- `SongIO`: delete the heading "version 1.4", which has nothing under it.
- `AttributionFormatter`: keep one of the three blank lines before `buildCredits`.

### Finding 18. Add tests for three promises

- `T:dom/AttributionTest.java`: a words date that equals the music date is absent.
- `T:dom/PartialDateTest.java`: `parseYear` ignores the spaces around a year, and answers null for a text that is not a year.
- `T:dom/SongMetadataTest.java`: the constructor removes the spaces around the number.

### Finding 19. Complete `SongSettingsControllerTest`

- In `testALineThatAlreadyOverflowsDoesNotRefuseAFontChange`, the font in effect is `LYRICS_FONT` and the new font is `WIDER_LYRICS_FONT`. The message of the first check is then true.
- Add a song of two lines: the first line overflows already, and the wider font breaks the second. The change is refused.
- Delete the paragraph of the class Javadoc about the fonts and the mock. In the test of the single undo step, change a font too, and check that one undo takes back both.

### Finding 20. `PersonYearsTest` takes the years from the type

- Check that each name gives the right constant. Add a name with spaces around it, a blank name, and two names on two lines.
- Take the years at the edges from `firstYear()` and `lastYear()`, and write no year as a literal.

### Finding 21. Small corrections in the tests

- `T:dom/SongMetadataTest.java`: give `testNormalizeTitle` a name that states the promise. In the Javadoc of `testConstructorNormalizesTheTitleAndTheSubtitleDifferently`, delete the part about what once went wrong.
- `T:report/ReportRowsTest.java`: delete `testChangesWithNoPlaceComeFirstAndTheOthersFollowByFirstLine`. The next test checks the full order of the same changes.

## After the fixes

Change these documents so that they describe the code as it then is. Read `~/.claude/guides/documents.md` first.

- `plans/design-pass-12b/findings-3.md`, item 10: `parseLyricsDate`, `LoadWarning`, the alert and its strings are gone. What is left is the decision about `SongBuild.Built`, `ReaderBuild`, `LegacyBuild` and `SongMapper.Build`. Correct the table *The yield* too.
- `plans/design-pass-12b/findings-3.md`, items 13 and 15: `date` is now `musicDate`, `PartialDate` has the new shape, and the credit factories take the values of the date conversion.
- `plans/design-pass-12b/record.md`, *Findings raised*: delete the entry about a date that the load reports on two routes.
- `plans/design-pass-12/findings-1-2.md`, the decision of item 13: the range of Sri Chinmoy is 1940 to 2007. A file with a day that the month does not have gets the last day of that month. The legacy reader reads no person.
- `plans/design-pass-12e/findings-3.md`, the defect about a title taken from the lyrics: the title no longer has too few words. The other two faults stay.
