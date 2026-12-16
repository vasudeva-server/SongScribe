# Check Findings — Credits, Dates and Song Settings

**Status:** Fixed

**Scope:** `14e0f289^..87be5e48 -- 'src/*Attribution*' 'src/*Credit*' 'src/*Date*' 'src/*Person*' 'src/*SongMetadata*' 'src/*SongNumber*' 'src/*Title*' 'src/*Subtitle*' 'src/*MonthStyle*' 'src/*LyricsSource*' 'src/*MusicSource*' 'src/*SongSettings*' 'src/*/Header*' 'src/*MiscellaneousField*' 'src/*TranslationComponent*' 'src/*TextBlock*' 'src/*SongLoad*' 'src/*SongMapper*' 'src/*SongIO.java' 'src/*ChangeReason*' 'src/*ChangeHeading*' 'src/*RecordedChange*'`. The range ends at commit `87be5e4835d9fca3a2aead7ffdd1ae6bdf55f096`. The current files were judged.

**Diagnosis agent:** a22b854b71d43e1ea

**Confirming agent:** a8afa67ab51dce770

Production paths are relative to `src/main/java/songscribe/`, and test paths to `src/test/java/songscribe/`.

The sections are in the order to make them. These types get new names or forms on the way:

- Fix 2 makes `SongNumber` a sealed interface.
- Fix 8 replaces `WordsCredit` with `Credit<LyricsSource>`, and `MusicCredit` holds a `Credit<MusicSource>`.
- Fix 15 renames `Person` to `CreditedName`, and `PersonTest` to `CreditedNameTest`.

## ✅ Fix 14: Give "no marks" a name

**Agent:** sonnet, low

`dom/PendingMarks` holds six lists of marks that a file states and the load has not placed. `SongIO.DocumentReader.finishBuild` writes six empty lists for a file with none, and the tests have their own name for that value, `SongFactory.noMarks()`.

- Add the constant `PendingMarks.NONE`.
- Use it in `finishBuild` and in the four uses of `noMarks()` in `dom/SongFactory` and `dom/SongLoadTest`.
- Delete `noMarks()`.

**Result:** A file with no marks used to be written as six empty lists in `finishBuild`, and the tests had their own helper `noMarks()` for the same value. Both now use the one constant `PendingMarks.NONE`, and `noMarks()` is deleted. Nothing the app does changes.

## ✅ Fix 3: Convert the version of an old file in one place

**Agent:** opus, medium

`SongIO.DocumentReader.startElement` cuts the version text at its period. `version="2"` has none, so the cut throws an exception that no one catches, although `LegacySongLoader.load` promises a parse error for an unreadable version. A version older than 1.0 is reported as newer than the program supports.

- Add a package-private record `LegacyVersion(int major, int minor)` in `io`, with one factory from the text of the attribute. The factory throws a `SAXException` for every text that is not two whole numbers of digits with one period between them, and for a version older than 1.0.
- The factory throws `NewerVersionException` for the versions that give it today: every version above 1.x that is not 2.0 to 2.10. The four version constants of `SongIO` move to the record.
- The record answers whether it is the original version, 1.0. Use that answer in place of each comparison of the two numbers in `DocumentReader`, the ones with the literals 1 and 0 included.
- `DocumentReader` holds one `LegacyVersion` in place of `majorVersion` and `minorVersion`. `finishBuild` gives its numbers to the `MigrationContext`.

Fix 35 adds the tests.

**Result:** An old file whose version had no period, such as `version="2"`, made the program throw an exception that nothing caught. A file that stated a version older than 1.0 was reported as too new. Both now give the parse error that the loader promises, and so does every other text that is not two whole numbers with one period between them. A number too large for the program to hold, as in `version="99999999999.0"`, was an unreadable version, and now counts as a newer version. The versions 1.0 and later, up to 2.10, open as before.

Three things differ from the section:

- `io` already had a record for this version, `FormatVersion`, which only `MigrationContext` used. A second record would have stated the same fact twice, so `FormatVersion` is renamed to `LegacyVersion`, and the factory is added to it.
- `MigrationContext` takes the `LegacyVersion` itself when it is created, not its two numbers, so it cannot exist without a version.
- The four version constants are now two: the original version and the latest version that the program reads.

The version in `DocumentReader` is absent until the `<song>` or `<composition>` tag opens. `finishBuild` now uses that absence to find a document with no song.

## ✅ Fix 12: Split the reader of old files by the form of the file

**Agent:** opus, medium

`SongIO.DocumentReader` reads two forms of the old format: version 1.0, and all later versions. Its four helpers, `noteReader`, `tempoReader`, `lineReader` and `viewReader`, can each be absent. Ten checks in the methods for the start and the end of a tag return silently when one is, and five in `characters` skip the text. No file can reach them. A mistake here would drop music with no message.

- Make two body readers beside `SongIO`, one for version 1.0 and one for the later versions, behind one package-private type. Each holds its own helpers as fields that always exist. The reader for version 1.0 reads the notes and the tempo changes. The other reads the lines, the view block and the tempo.
- `DocumentReader` creates the body reader when it has the `LegacyVersion` of fix 3. It can be absent only before the first tag, and its absence in `finishBuild` is the error "The document has no <song> or <composition> element."
- `DocumentReader` keeps the values of the song, and has one handler for the leaf tags of the song. Today `endElement10` and `endElement12` each handle the key, the key type, the number, the title, the lyrics and the footnotes. The tags that only later versions write go through the same handler. Check that no version 1.0 file can be read differently because of that.
- The body reader answers the pending marks (`PendingMarks.NONE` for version 1.0) and the fonts, so `finishBuild` asks no helper whether it exists.
- `LegacySongLoader` does not change.

**Result:** One class used to read both forms of the old format. It held four helpers, each of which could be absent, and it skipped music silently wherever one was. Now `OriginalBodyReader` reads the notes and the tempo changes of version 1.0, and `LaterBodyReader` reads the lines, the view block and the tempo of every later version. Both extend the package-private type `LegacyBodyReader`, and each always has all its helpers, so the silent skips are gone. A well-formed old file opens as before.

`DocumentReader` reads every simple value of the song in one place, for all versions. The tags that only later versions write, such as the place and the date, now also take effect in a file that says it is version 1.0. No real version 1.0 file has them: the oldest reader in the git history, from 2007, lists them as added in version 1.1, and its own reader for version 1.0 ignores them. Only a file edited by hand can differ.

Two things differ from the section:

- `LegacyBodyReader` itself holds the reader of tempos, the lines and the tempo of the song, because both forms have them.
- The body reader also holds the version, so `DocumentReader` has one value that is absent before the first tag, not two.

## ✅ Fix 35: Test every result of the reader of old files

**Agent:** sonnet, low

`io/LegacySongLoaderTest` checks two documents that are no song. `LegacySongLoader.load` also promises "newer version", "I/O error" and a parse error for an unreadable version.

- Put the expected `SongLoadResult` type into the table, and name the test for the promise: each document that cannot be read gives the result that names its fault.
- Add rows for the versions `2`, `a.b` and `0.9` (`ParseError`), and for a version newer than the program reads (`NewerVersion`). Add a case for a file that does not exist (`IoError`).
- Correct the Javadoc of the class to match.

**Result:** The test checked only two unreadable documents, and only that each gave a parse error. It now names the result each fault must give: a parse error for no song, no version, and the versions `2`, `a.b` and `0.9`; a newer-version result for `99.0`; and an I/O error for a file that does not exist. Not run yet; the final check runs it.

## ✅ Fix 4: Refuse a damaged "unofficial translation" value

**Agent:** sonnet, medium

`HeaderMapper.applyMiscField` and the old reader (`SongIO`, tag `unofficialTranslation`) read this value with `Boolean.parseBoolean`, so "tru" becomes "no", and the score then credits the translation to Sri Chinmoy. Both writers have only ever written "true".

- Add one method to `io/DocumentValidation` that throws `corrupt` for every text except "true", and use it in both readers. The field or tag that passes it sets the flag.
- Add a test for each reader, because a damaged file can reach the check: a row in `io/LegacySongLoaderTest` that expects `ParseError`, and a case for MusicXML in `io/SongFileLoaderTest`.

Guides: [MusicXML](../guides/subsystems/musicxml.md).

**Result:** Both readers turned any text other than "true" (such as "tru") into "no", so the score credited the translation to Sri Chinmoy. Now `DocumentValidation.requireTrue` refuses every other text as a corrupt document, and the MusicXML field and the legacy tag set the flag only after it passes. A damaged file is reported as a parse error. Tests: a row in `LegacySongLoaderTest` and a case in `SongFileLoaderTest`; both classes ran and passed (11 tests).

## ✅ Fix 5: Use one definition of whitespace

**Agent:** sonnet, medium

`StringUtils.processText`, `Person.lyricist`, `Song.normalizeBanglaLyrics` and `SongNumber` trim with `trim()`, which leaves wide spaces, such as the ideographic space U+3000. Other code judges the same text with `isBlank()`, which counts them. So a pasted ideographic space becomes a person whose name cannot be seen.

- Use `strip()` and `isBlank()` in the first three. Fix 2 does `SongNumber`.
- A no-break space is not whitespace by this definition and stays text.
- Correct the Javadoc of `processText` if its word "trims" does not say which spaces it means.
- Add a row with an ideographic space at both ends, and one with nothing else, to the `processText` table of `util/StringUtilsTest`.

**Result:** Before, a pasted ideographic space survived `trim()` in field text, in the lyricist and in Bangla lyrics, so a person could be created with a name that cannot be seen. Now `processText` and `normalizeBanglaLyrics` use `strip()`, and `Person.lyricist` uses `isBlank()`, so such text becomes empty (and the lyricist falls back to the composer). A no-break space stays text. The `processText` Javadoc now says which spaces it strips. The table in `StringUtilsTest` has two new rows. Nothing was compiled or run; the final check does that.

## ✅ Fix 6: Write the day of a date with the digits 0 to 9

**Agent:** sonnet, medium

`PartialDate.YearMonthDay.displayText` passes the day as a number to a `MessageFormat` pattern, which writes it with the digits of the default locale. The year always has the digits 0 to 9. On a computer set to Arabic (Egypt), the score mixes the two.

- Pass the day as text with the digits 0 to 9, made as `Stated.yearText` makes the year. State in a comment why the number is not given to the pattern, because `guides/conventions/strings.md` asks for the opposite.
- The Javadoc of `displayText` promises: every digit of the date is 0 to 9 in every locale.
- Run the display cases of `dom/PartialDateTest` and the round trip of `isoDate` in `dom/FileDateTest` also with a default locale that has its own digits. Restore the locale in `@AfterEach`.

Guides: [Strings](../guides/conventions/strings.md).

**Result:** Before, a full date such as "May 4, 1975" wrote its day with the digits of the computer's language, so on an Arabic (Egypt) computer the day came out in Arabic-Indic digits beside a year in 0 to 9. Now the day is passed to the pattern as text with the digits 0 to 9, with a comment saying why, and the `displayText` Javadoc promises that every digit of the date is 0 to 9 in every locale. `PartialDateTest` repeats the display cases, and `FileDateTest` the `isoDate` round trip, under `ar-EG-u-nu-arab`; the locale is restored afterward. Not compiled or run: the final check does that.

## ✅ Fix 7: Make the parts of a file's date give their own text

**Agent:** opus, medium

`FileDate.of(Parts parts, String stated)` takes one date twice. Its first line looks only at the text, and the rest only at the parts. Nothing ties the two together, so a caller can lose a date or make the message quote something that the file does not say.

- `FileDate.Parts` gives its own text. Move the body of `SongIO.DocumentReader.statedMusicDate` and the constant `UNSTATED_PART` there. `statedMusicDate` goes.
- `FileDate.of(Parts)` is the entry for parts, and `ofIsoText(String)` stays the entry for text. What the two share is private.
- The contract of `of` says: parts with no year, no month and no day give no date, and no change to report. A year of only spaces counts as no year. The clause that `stated` decides goes, and the other clauses stay.
- In `dom/FileDateTest`, the "parts" rows lose their text argument, `PARTS_TEXT` goes, and each expected reason quotes the text that the parts give, such as `1983-?-14`. Correct the missing space after `=` at the constant `FEBRUARY`.
- `io/LegacyMusicDateTest` does not change.

**Result:** Before, the code that read an old file gave a date as its year, month and day, and separately as the text to quote to the user. Nothing checked that the two agreed, so a wrong text could lose the date or quote something that the file does not say. Now the caller gives only the year, month and day, and the text is made from them. A user sees the same dates and messages as before, such as `1983-?-14` for a day with no month. The contract now also states the form of the quoted text, because the test checks it. `FileDateTest` expects the real text in each row, and has a new row for a year of only spaces. It also restores the locale in `@AfterEach`, as fix 6 asked. Nothing was compiled or run; the final check does that.

## ✅ Fix 2: Make a song number a whole number from 1 to 1000, or nothing

**Agent:** opus, medium

`SongNumber` holds any text, and the number field of Song Settings accepts digits only. The filter of the field also refuses text that the program puts in. So the dialog opens on song "12a" with the number of the song that it showed before, and OK stores that number in the wrong song.

**The type.** `SongNumber` becomes a sealed interface in the form of `PartialDate`: no number, or a whole number from 1 to 1000 that the constructor checks. The two limits are public constants on it. `text()` gives the digits 0 to 9 with no leading zero, and `""` for no number.

**What each source gives:**

| Text | Result | Reported |
|---|---|---|
| blank | no number | no |
| digits with a value from 1 to 1000, spaces around them ignored, such as `" 12 "` and `"012"` | that number, 12 in both examples | no |
| anything else, such as `"12a"`, `"0"`, `"1200"`, `"+12"`, `"12.0"`, or more digits than an `int` holds | no number | yes, when a file states it |

Both readers convert the text of the file with one factory on `SongNumber`, which takes a `Consumer<RecordedChange>`, as `withFileDate` does for a date. The dialog uses a factory with no report. While the user types a number that is out of range, the preview shows no number, as the date row does for a year out of range.

**The message.** The user approved both texts word for word. Do not change them:

- Heading: `The song number was removed`
- Reason: `The file gives “{0}” as the number of the song, which is not a song number.`

Add the keys `report.song.number.removed` and `report.reason.song.number`, a `ChangeHeading` constant, a `ChangeReason` record that holds the text as the file states it, and a package-private factory on `RecordedChange`. The generated `Strings` gets the constants at the next compile, so the inspections show them as missing until then.

**The rest:**

- `SongSettingsTitleTab` takes its range from the two constants of `SongNumber`.
- `Song` and `SongIO` start with no number. The key `song.default.number` then has no user, so delete it.
- Add `dom/SongNumberTest`, a table over the cases above with their reports. Add `io/SongNumberReadTest`, which reads "12a" through each of the two readers and checks the number and the report.
- Correct the two tests of `numbered` in `dom/SongTitleTest` for the new type.

Guides: [Strings](../guides/conventions/strings.md), [The Change Report](../guides/subsystems/change-report.md), [Dialogs](../guides/conventions/dialogs.md), [MusicXML](../guides/subsystems/musicxml.md).

**Result:** Before, a song could hold any text as its number, such as "12a" from a file. The number field of Song Settings refuses such text, so the field kept the number of the song shown before, and OK stored it in the wrong song. Now a song has no number or a whole number from 1 to 1000. A file that states anything else opens with no number, and the Messages panel says that the number was removed and quotes the text of the file. A number such as "012" becomes 12 with no message.

The section did not name two other changes. `ScoreView.getSuggestedFileName` had a branch for a number that is not digits, which can no longer happen, so the branch is gone; the suggested names are the same. Three test files wrote a song to MusicXML text with the same lines, or would have with the new test, so they now share `XmlFixtures.musicXmlDocument`. Nothing was compiled or run; the final check does that.

## ✅ Fix 8: Give the two credits one shared record

**Agent:** opus, medium

`dom/MusicCredit` and `dom/WordsCredit` each hold a name, a source and a date, with the same constructor check, the same `withFileDate` with the same contract, and the same `creditForm`.

- Add the record `Credit<S extends CreditSource>(Person name, S source, PartialDate date)` in `dom`. It has the constructor check, `withFileDate(FileDate, Consumer<RecordedChange>)`, `withoutDate` and `creditForm`, once each.
- `CreditSource` is a small interface in `dom` that `MusicSource` and `LyricsSource` implement. It answers the `CreditForm` of the source, and the `ChangeReason.DatedPart` that the source dates: the music or the words. So no reader names the part.
- `WordsCredit` goes. `Attribution.words` is a `Credit<LyricsSource>`.
- `MusicCredit` is a record of a `Credit<MusicSource>` and the arrangement flag, and delegates nothing that a caller can ask the credit for.
- The contract of `withFileDate` says: the credit with that date, or with no date when its year is out of the years of its name. `report` gets at most one entry, for a date that the file states and the credit does not hold.
- Update `Attribution`, `Song`, `SongIO`, `HeaderBuilder`, `HeaderMapper`, `SongSettingsAttributionTab`, and the tests `AttributionTest`, `MusicSourceReadTest`, `MusicXmlDateReadTest`, `LegacyMusicDateTest` and `SongSettingsDialogTest`.

**Result:** Before, the credit of the music and the credit of the words were two types that each held a name, a source and a date. Each had its own copy of the rule that refuses a date outside the years of the person, of the code that takes a date from a file, and of the code that chooses "by", "from" or a colon. A change to one copy could miss the other, and then the score would treat the music and the words differently. Now one type, `Credit`, holds all three parts and each rule once. The source says whether the credit is for the music or for the words, so a message about a date cannot name the wrong one. The credit of the music adds only whether Sri Chinmoy arranged it. Nothing changes for the user.

The section did not name three other changes. `CreditForm`, the type that holds "by", "from" and the colon, is now public, because the public interface `CreditSource` returns it. `CreditSource` permits only the two sources. In `HeaderMapper`, the MusicXML library's own type named `Credit` is written with its full package name, because the two names are the same. Nothing was compiled or run; the IDE inspections show no error in the changed files, and the final check does the rest.

## ✅ Fix 15: Rename `Person` to what it holds

**Agent:** opus, medium

`dom/Person` holds the name that a credit prints. That can be "Traditional" or the title of a book, so the name of the type is false.

- Rename the type to `CreditedName` and its component `name` to `text`, as the other text types of the header have it. `PersonTest` becomes `CreditedNameTest`.
- `Person.lyricist(String, Person composer)` becomes a factory whose name and parameter say: the name for the words, which is that of the music when the text is blank.
- The Javadoc of the type says that the name can be that of a person, of several people, or of a source that is no person. The promises stay: a blank name is Sri Chinmoy, and the name decides the years. `PersonYears` keeps its name.
- In `SongSettingsAttributionTab`, the fields that the user sees as the composer and the lyricist keep those names.
- After the rename, read the diff of the Markdown files, and restore each plan or record under `plans/` that the rename changed.

**Result:** Before, the type for the name in a credit was called `Person`, although the name can be "Traditional" or the title of a book. A reader of the code could think that a credit always names a person. Now the type is `CreditedName`, its text is `text`, and its description says that the name can be that of a person, of several people, or of a source that is no person. The factory `lyricist` is now `forWords(String text, CreditedName nameForMusic)`: it gives the name for the words, which is that of the music when the text is blank. Nothing changes in the app or in a saved file.

	The section did not name these changes. The parameters and the local names that held such a name were called `person`, and are now called `name`. Two test methods of `CreditedNameTest` have new names that fit the type. The description of the credit lines in `Attribution` says that roles credited to one name share a credit, where it said one person. The rename changed no Markdown file. Nothing was compiled or run; the IDE inspections show no error in the changed files, and the final check does the rest.

## ✅ Fix 9: State the credits of a song that states nothing once

**Agent:** sonnet, medium

`Song`, `SongIO.DocumentReader.finishBuild` and the starting values of `HeaderMapper` each write out the same default: words and music by Sri Chinmoy, the sources `LYRICIST` and `PERSON`, no date, no arrangement.

- Add one default `Attribution` as a constant on `Attribution`.
- `Song` uses it. `SongIO` takes the credits from it, and gives the music credit the date of the file.
- `HeaderMapper` takes the starting values of its sources and flags from it, and so does the fallback in `musicSource()` for words that are not from `OTHER`.
- Delete the sentence in `HeaderMapper` that says the values mirror "the SongMetadata defaults". The collecting fields stay.

**Result:** Before, three places each built the same default credits: words and music by Sri Chinmoy, no date, no arrangement. Now `Attribution.DEFAULT` holds them once, and `Song`, `SongIO` (which adds the date of the file to the music credit) and `HeaderMapper` (starting values and the fallback music source) read from it. A song with no stated credits looks the same as before. Unused imports were removed. No compile or test was run.

## ✅ Fix 10: Let the song say whether it has a translation

**Agent:** sonnet, low

`TextBlock.forAttribution` and `SongSettingsController.read` each work out `!song.getTranslatedLyrics().isEmpty()`.

- Add `Song.hasTranslation()`, and call it in both places and in the three checks of `ui/component/score/TranslationComponent`.

**Result:** Two places and the three checks in `TranslationComponent` each worked out whether the translation text is empty. They now all ask `Song.hasTranslation()`. Behavior is unchanged.

## ✅ Fix 11: Create the credit preview with its content

**Agent:** sonnet, medium

In `SongSettingsAttributionTab`, the `AttributionPreviewWidget` is created before its first content exists. `getPreferredSize` and `paintComponent` check for absent content, which no caller can cause, and would hide a wrong order as an empty preview.

- Create the widget in the constructor of the tab, with the first preview state as its constructor argument.
- The field `content` is not nullable. Delete both checks, the comment above the field, and the comment in `getMaximumSize` that says the size is zero at first.
- Keep the order of the bindings and the re-pack effect as it is.

Guides: [Bindings](../guides/conventions/bindings.md), [Dialogs](../guides/conventions/dialogs.md).

**Result:** Before, the preview was created empty and answered a size of zero and painted nothing until a binding wrote to it, so a wrong construction order would have shown as a blank preview. Now the tab computes the first preview state in its constructor and the preview is created holding it, so it always has something to measure and draw. The two checks for missing content and the comments about the empty start are gone. The bindings and the re-pack effect keep their order. The `previewState` property, which only the constructor used, is now a local variable there (nothing in `binding` holds observers weakly), and the stale comment over the field went with it. No difference in what the user sees.

## ✅ Fix 46: Remove the required order of two fields in the date row

**Agent:** opus, medium

`SongSettingsDateInputRow` makes two properties for the year field, `typedYear` and `year`. `BoundText.associate` keeps only the last one, so a write to the field notifies the row only while `year` is declared second, and only a comment says so. `typedYear` is only read.

`Controls` has no read-only view of a text field: each of its text factories answers a `Property` and associates it with the field. Every view over a control is a `ViewProperty`, which needs a writer.

- In `binding`, take the read-only part of `ViewProperty` (the reader, `get`, `observe` and `notifyObservers`) into a class that implements `ObservableValue`. `ViewProperty` extends it and adds the write.
- In `Controls`, add a factory that answers an `ObservableValue<String>` of the text of a field as it is typed. It notifies from the document listener, and does not call `BoundText.associate`. Share the document listener with `textProperty`. Its Javadoc says which Swing route it observes, and that the route also fires on a write from the program.
- `typedYear` becomes that view, and `year` is the only `Property` of the field. Delete the comment about the order.
- The Javadoc of `BoundText.associate` says that a field has at most one property, in place of what a second call does.
- The order inside `setDate` stays, because the days that the list offers depend on the year and the month.

No unit test: this is wiring, and the e2e tests in *Final check* cover it.

Guides: [Bindings](../guides/conventions/bindings.md).

**Result:** The date row made two writable views of its year field: one that reports each keystroke, and one that reports when the user leaves the field. When the program writes to the field, only the view made last hears of it, so the row worked only while the two were declared in the right order. Now the view that reports each keystroke can only be read (`Controls.typedText`), and the field has one writable view. The two can stand in any order, and the comment about the order is gone. The read-only part of `ViewProperty` is the new class `ObservableView`, which `ViewProperty` extends. The rule that a text field has at most one writable view is also in the class Javadoc of `Controls`, because the code that makes a view reads that and not `BoundText.associate`. Nothing the user sees changes. Not compiled or run yet; the IDE inspections show no error. `BindingsTest` is added to the final check, because it tests `ViewProperty`.

## ✅ Fix 1: Store every font of a song on its own

**Agent:** opus, medium

A song has eight fonts. The file stores the annotation and lyrics fonts in `<defaults>` and the date-and-place font as two `<miscellaneous-field>`s. The other five are only attributes of a `<credit>`, which the writer leaves out for blank text. `HeaderMapper.mapCredit` reads the font of the title and the subtitle only. So the fonts of the credits, the Bangla lyrics and the footnotes are lost on every reopen, and so is a subtitle font with no subtitle.

**The writer.** `HeaderBuilder.buildMiscellaneous` writes two fields for each `FontKey`, the PostScript name and the size, in one loop, whether or not a text uses the font. `MiscellaneousField` has the constants, with tokens in the form of the existing pair: `title-font` and `title-font-size`. The pair `sub-attribution-font` and `sub-attribution-font-size` keeps its tokens, because saved files hold them. One exhaustive switch or table maps a `FontKey` to its pair, so a new role does not compile without one. The fonts on the credits and in `<defaults>` stay in the file for other programs.

**The reader.** `HeaderMapper` restores each role from its pair in one loop. For a role whose pair is absent, which is every file saved before this change, it takes the font from `<defaults>` or from a credit. `CreditType.fontKey` says which role a credit holds, so `mapCredit` has no case for each type about fonts. The two fields `subAttributionFontFamily` and `subAttributionFontSize` go.

**Signatures and Javadoc:**

- `applyFont` takes the name and the size as one small record, so a call cannot swap them.
- Its Javadoc says only that the weight and the style are not read, because the name of the font states them.
- Correct the comment on `documentFonts`, the Javadoc of `buildDefaults`, and the comments in `mapCredit` that say where a font comes from.

Fix 34 adds the test.

Guides: [MusicXML](../guides/subsystems/musicxml.md).

**Result:** A song kept the fonts of its title, its lyrics, its annotations and its date-and-place line when it was saved and opened again. The fonts of the credits, the Bangla lyrics and the footnotes went back to the defaults, and so did the font of a subtitle with no text. Now the file has a name and a size for each of the eight fonts, whether or not a text uses the font, and the reader takes each font from there. The new record `FontFields` says which two fields hold the font of a role, and a new role does not compile without them.

A file saved before this change has only the two fields of the date-and-place font. For the other roles, the reader takes the font that `<defaults>` or a credit states. So an old file whose credits, Bangla lyrics or footnotes have a font of their own now opens with that font, where it opened with the default before. A font that such a file does not state stays the default. When a file has both, the fields win.

`applyFont` takes the new record `FontAttributes`, and serves only `<defaults>` and the credits. The loop over the fields reads the size as a whole number, as before, so that the error for a damaged size names the field. The class Javadoc of `HeaderMapper` now lists the fonts with the values that the head decides. Not compiled or run yet; the IDE inspections show no error.

## ✅ Fix 20: Pass one credit as one value

**Agent:** sonnet, medium

`HeaderBuilder.addCredit` and `addAttributionCredit` take five values each, above the limit of four. `buildCredits` calls them thirteen times with the same first two.

- Add a private record for one credit: its `CreditType`, its text and its `CreditStyle`. `buildCredits` reads as a list of them.
- Blank text still writes no credit.

**Result:** `addCredit` took five values, and `addAttributionCredit` repeated the same five with a different style. Now a private record `CreditEntry` holds the type, the text and the style, and `buildCredits` first lists the entries, then writes each with `addCredit(context, credits, entry)`. `addAttributionCredit` is gone, replaced by `CreditEntry.attribution`. A blank text still writes no credit, and the file written is the same. Not compiled or run yet.

## ✅ Fix 21: Pass the XML element, not its two texts

**Agent:** sonnet, low

`HeaderMapper.applyCreator` and `applyMiscField` each take a name and a value side by side. A swap compiles, and the value is then dropped with no message.

- Each takes the element of the MusicXML object graph and reads both texts from it. Fix 1 changed `applyFont`.

**Result:** Before, the two methods took a name and a value as two strings, so the caller could swap them. Now `applyCreator` takes the creator element and `applyMiscField` takes the miscellaneous-field element, and each reads its own name and text. The swap cannot be written any more. Nothing was compiled, as the fix rules say.

## ✅ Fix 34: Test that a full header survives a save and a reopen

**Agent:** sonnet, medium

`HeaderMapper` is documented as "the inverse of `HeaderBuilder`", and no unit test checks that for the number, the subtitle, the place, the dates, the arrangement, the unofficial translation or the fonts.

- Add `io/musicxml/HeaderRoundTripTest`. One song has a value other than the default in every part: two different names, two different dates that their names allow, and eight fonts that are not the defaults. After a round trip, compare the whole `SongMetadata` and the whole `DocumentFonts`.
- A second case has no subtitle, no footnotes and no Bangla lyrics, and fonts of its own for all three.
- A third case reads a file with no font pairs, whose credits state their fonts, and expects those fonts. Every file saved before fix 1 has this form.
- Use fonts that exist on every machine, because `InstalledFonts.createFont` decides what a name gives.

**Result:** Nothing checked that the header of a song comes back from a save and a reopen. Now `HeaderRoundTripTest` has three cases, and all pass. The first saves a song with a number, a title, a subtitle, two different names with two different dates, a place, an arrangement, an unofficial translation and a non-default font for each of the eight roles, and compares the whole `SongMetadata` and the whole `DocumentFonts` after reopening. The second has no subtitle, no footnotes and no Bangla lyrics, and keeps the fonts of those three roles. The third removes every font field from the saved text and expects the fonts that the credits state; the role with no credit keeps its default. The fonts are faces taken from `InstalledFonts.getAllFonts()`, so each name resolves on any machine. As a separate correction, `HeaderMapper` now imports `TypedText` instead of writing its package name. Ran `./scripts/test.sh HeaderRoundTripTest`: 3 passed.

## ✅ Fix 39: Validate a written file against the MusicXML schema

**Agent:** opus, medium

The last rule of `guides/subsystems/musicxml.md` asks for a schema-validation test of every construct that the writer emits. There is none.

- Add `io/musicxml/MusicXmlSchemaTest`. It writes a song with every construct that the writer can emit, and validates the text against `reference/musicxml-4.0-schema/musicxml.xsd`.
- Resolve the schemas that this one imports to the files in the same folder. The test must not use the network.
- Find the constructs from the builders in `io/musicxml`, and state in the Javadoc of the test which ones the song holds.
- If the writer emits something that the schema refuses, correct the writer, and say so in the **Result:** paragraph.

**Result:** Nothing checked that a saved file is a correct MusicXML 4.0 document, so SongScribe could write a file that it reads itself and that another program refuses. Now `MusicXmlSchemaTest` writes two songs and checks each against the schema in `reference`. The first holds every kind of mark, bar, duration, lyric and header text that the writer can write, and the Javadoc of the test lists them. The test also checks that those items are really in the file, so a song that loses one fails. The second is a new song with no content, for the parts that the writer leaves out. The test can open only local files, so it cannot use the network. A failure lists every error, with its line.

The schema refuses nothing in either song, so the writer is not changed. Ran `./scripts/test.sh MusicXmlSchemaTest HeaderRoundTripTest`: 5 passed, 2 of them in `MusicXmlSchemaTest`. A separate check with `xmllint` also found all 43 MusicXML fixtures valid.

The header with a value in every part, which `HeaderRoundTripTest` made for itself, is now `SongMetadataFactory.fullMetadata`, and both tests use it.

## ✅ Fix 16: Say which part of a date was kept

**Agent:** sonnet, low

The Javadoc of `ChangeReason.DatePartKept` says that the year was kept. For a day of zero or less, `FileDate.of` keeps the year and the month.

- The Javadoc says: The file states a date that is no date, and the part of it that is a date was kept: the year, or the year and the month.

**Result:** The Javadoc of `ChangeReason.DatePartKept` said only that the year was kept, although a day of zero or less keeps the year and the month. It now says that the part of the date that is a date was kept: the year, or the year and the month. The report texts already said this, so they did not change.

## ✅ Fix 17: Correct two texts that say a reader checks nothing

**Agent:** sonnet, medium

Both readers convert the dates and the number of a file, drop what cannot be, and report it. That is right, because a song cannot hold such a value.

- In `dom/SongLoad`, delete the second paragraph of the class Javadoc, "A reader builds the raw song ...". The contract of `run` holds the promises.
- In `guides/subsystems/musicxml.md`, limit the rule about a load-time fix-up to one that needs the built song. Add a rule: a reader converts each value that it reads into its domain type, and reports through the song what it changed.

**Result:** The `SongLoad` class Javadoc said a reader checks nothing and that every check and repair is a load stage. That is false, because both readers convert the dates and the number of a file and report what they drop. The paragraph is deleted. The MusicXML guide said every load-time fix-up runs in `SongLoad`. It now says so only for a fix-up that needs the built song, and it adds the rule that a reader converts each value into its domain type and reports through the song what it changed.

Guides: [Guides](../guides/conventions/guides.md).

## ✅ Fix 18: Delete the Javadocs that describe the code

**Agent:** sonnet, low

- `SongSettingsDialog.show(Section)`: delete its Javadoc, "One switch maps ...". In the Javadoc of `Section`, delete the clause that `show(Section)` owns the mapping, and keep that the order of the constants has no meaning.
- `SongSettingsController.commit`: the Javadoc says only: An OK is one undo step. An OK that changes nothing adds none, and leaves the document clean.
- `SongSettingsInput.copy`: delete the Javadoc. `Copyable` states the promise.
- `SongSettingsTitleTab.getTitleField`: delete the first sentence, and keep the one about the scroll pane.
- `AttributionRenderer`: delete "It decides nothing ...", and keep the rest.
- `Attribution.lines`: delete "The attribution as the score shows it."
- `HeaderBuilder.buildIdentification`: delete the Javadoc. The Javadoc of `HeaderText` holds the real reason for the parameter.

**Result:** Seven Javadocs restated their code. They are deleted or cut to what a caller needs, as the section lists. No behavior changed. Not compiled or inspected (fix.md forbids a compile here).

## ✅ Fix 19: Promise the form of a numbered title

**Agent:** sonnet, low

- The Javadoc of `SongTitle.numbered` says: the number, a period, a space and the title, such as "12. Aspiration", or the title alone for a song with no number.
- In `dom/SongTitleTest`, make the two tests of `numbered` rows of one table.

**Result:** The Javadoc of `SongTitle.numbered` only said that a song with no number gives the title alone. It now also promises the form of a numbered title: the number, a period, a space and the title, such as "12. Aspiration". The two separate tests of `numbered` are now two rows of one parameterized test in `SongTitleTest`, so a further form is one more row. Nothing was compiled or run, as this file asks.

## ✅ Fix 13: Record the change of two font signatures in the plan that owns them

**Agent:** sonnet, low

`SongSettingsOutput.EditedFonts` is a table whose six valid keys are listed in three places. `TextBlock.forAttributionLines` and the preview state of `SongSettingsAttributionTab` take two adjacent fonts that a call can swap. Both should take a `DocumentFonts`. Change no Java now: a `DocumentFonts` can be changed by anybody who holds it, until item 1 of `plans/design-pass-12e/findings-3.md` is built.

- Add to the list "The correct structure" of that item 1: the Song Settings dialog answers with a `DocumentFonts`, which is the one it was given with the edited roles replaced. `EditedFonts`, its `ROLES` and both of its checks go, with `editedFontsOf` in `SongSettingsControllerTest`.
- Add: `TextBlock.forAttributionLines` and the preview state take a `DocumentFonts` in place of two `Font`s.
- Delete the entry "→ Pass 18" about the two fonts from *Findings raised* in `plans/design-pass-12b/record.md`.

**Result:** The plan that makes `DocumentFonts` immutable now lists two follow-on changes: the Song Settings dialog answers with a `DocumentFonts`, and the attribution text block and its preview take a `DocumentFonts` instead of two adjacent fonts. The note in the pass 12b record that deferred the two-font change is deleted. No Java changed.

## ✅ Fix 22: Test the centering as a relation, and check the fonts

**Agent:** sonnet, medium

`layout/TextBlockAttributionTest` computes each position with the formula of `TextBlock.forAttributionLines`, so one mistake can be in both. It relies on a letter whose ink starts left of its origin, and does not check that the font has one. It says that it catches a wrong conversion of units, and does not look at the fonts.

- For each line, check that the space left of the ink equals the space right of it, within the block.
- Before that, check that at least one line has a left bearing that is not zero.
- Check the text of each line, and that its font is the credit or detail font converted to staff spaces.
- Keep the check that the width is that of the widest ink. Correct the Javadoc of the class.

Guides: [Spatial Units](../guides/conventions/spatial-units.md).

**Result:** The test used to compute each line's position with the same formula as the production code, so a mistake in that formula would have been in both and passed. It now measures the ink itself and checks that the space left of the ink equals the space right of it within the block. It first checks that at least one line has a left bearing that is not zero, so the test cannot pass by ignoring the bearing. It also checks each line's text and that its font is the stand-in credit or detail font converted to staff spaces, and still checks that the block is as wide as the widest ink. The class Javadoc no longer claims to catch a wrong unit conversion by itself. Not compiled or run; the final check does that.

## ✅ Fix 25: Check what the place is cleaned into

**Agent:** sonnet, low

`AttributionTest.testNormalizePlaceIsIdempotent` would pass for a method that returns its input.

- Give each row its expected text, and check it together with the present property. A short A stays.

**Result:** The test only compared the cleaned place with a second cleaning, so a method that returned its input unchanged would have passed. Each row now carries the text it must be cleaned into (for example "  New   York  " becomes "New York", and the straight quotes, double hyphen and dots become curly quotes, an em dash and an ellipsis), and the test, now named `testNormalizePlaceCleansTheTextAndIsIdempotent`, checks that text as well as idempotence. The short A row expects "Brahmă" unchanged. Not run: the final check compiles and runs it.

## ✅ Fix 28: Delete a duplicate row

**Agent:** sonnet, low

- In `AttributionTest.creditCases`, delete the row "a song with no translation credits none". It has the input and the result of "two people each have a credit, words first".

**Result:** The credit table had two rows with the same input and the same expected credit, so one of them checked nothing the other did not. The duplicate row is gone, and the table checks the same cases as before. Nothing was compiled or run.

## ✅ Fix 36: Test roles of one person that are not neighbors

**Agent:** sonnet, low

In every row of `AttributionTest.creditCases`, the roles that share a credit are neighbors. Code that joins only neighbors would pass.

- Add a row: words by Sri Chinmoy, music by Bob, and an official translation. It expects "Words and Translation by Sri Chinmoy", then "Music by Bob".

**Result:** The credit table had no row where one person's roles were split by another's. It now has one: words and an official translation by Sri Chinmoy, music by Bob. Code that joined only neighboring roles would now fail. `AttributionTest` passes (37).

## ✅ Fix 29: Split the credit table by rule

**Agent:** sonnet, medium

`AttributionTest.testTheCreditsNameEachRoleOnce` checks several rules under the name of none.

- Make two tests, each with its own table. One checks the wording of each source, and that Sri Chinmoy is always credited "by". The other checks that the roles of one name in one form share a credit, in the order of the roles, and where the name stands.
- Keep every row. Name each test for its rule.

**Result:** One test ran 19 rows of two different rules under a name that fit neither. There are now two tests in `AttributionTest`. `testTheWordingOfACreditFollowsItsSourceAndSriChinmoyIsAlwaysBy` has 8 rows for the wording of each source and for Sri Chinmoy always being credited "by". `testTheRolesOfOneNameShareACreditInRoleOrderAndTheNameStandsBelow` has 11 rows for the sharing of a credit, the order of the roles, and where the name stands. Every row is kept and none changed in content; only "words and music by Sri Chinmoy under any source" was renamed to "...are by", because it belongs to the wording rule. Not compiled or run: the final check does that.

## ✅ Fix 26: Check that a named lyricist is kept

**Agent:** sonnet, low

`CreditedNameTest` (`PersonTest` before fix 15) gives only blank text to the factory of the name for the words. A factory that always answered the name of the music would pass.

- Make the test a table of text and expected name, with the blank texts and one other name.

**Result:** The test of the name for the words used only blank texts, so a factory that always answered the composer would pass. It is now a table of three rows: empty text and whitespace-only text give the name of the music, and "Lyricist" gives its own name. Such a factory now fails.

## ✅ Fix 27: Test the last day of a month

**Agent:** sonnet, low

The two tests of `PartialDate.ofDayInMonth` in `dom/PartialDateTest` use April 4 and April 31. Code that also dropped April 30 would pass.

- Replace them with one table: April 30, April 31, and February 29 in a leap year and in another year.

**Result:** The two tests checked April 4 (kept) and April 31 (dropped), so code that wrongly dropped April 30 would have passed. One table now covers April 30 (kept), April 31 (dropped), February 29, 2024 (kept) and February 29, 2023 (dropped). Not compiled or run; the final check does that.

## ✅ Fix 37: Test the name of every month

**Agent:** sonnet, low

`dom/MonthStyle` joins 12 months to 24 texts by hand, and the tests show five.

- Add `dom/MonthStyleTest` over every `Month`. The full name is the English name of the month, and the short name is the first three letters of it. Take the expected name from `java.time`, and not from a list in the test.

**Result:** Before, only five months had a test. Now `MonthStyleTest` checks all twelve months, for both styles. The expected full name comes from `java.time` in English, and the short name is its first three letters. Not run: the final check compiles and runs it.

## ✅ Fix 24: Take the rows of a table from its domain

**Agent:** sonnet, low

`MusicSourceReadTest.testAFileWithNoSourceOfTheMusicKeepsTheColonThatTheWordsGaveIt` lists the three sources of the words by hand, and its name is true for one of them.

- Use `@EnumSource` over `LyricsSource`. The expected source is `OTHER` for words from `OTHER`, and `PERSON` for every other. Name the test for that rule.

**Result:** The test listed the three sources of the words by hand, so a new source would have gone untested. It now runs once for every `LyricsSource` and expects `OTHER` for words from `OTHER` and `PERSON` for all others. It is renamed `testAFileWithNoSourceOfTheMusicGivesTheMusicTheColonOnlyWhenTheWordsHaveIt`.

## ✅ Fix 30: Name the test of dates by the years of their names

**Agent:** sonnet, low

`MusicXmlDateReadTest.testADateOutOfTheYearsOfItsPersonIsDroppedAndReported` has a row, in `io/musicxml/PersonDateCase`, whose two dates are both kept.

- Rename the test for the whole rule: each date is judged by the years of its own name, and one that is out of them is dropped and reported.
- Move `PersonDateCase` into the test class as a private record with its rows, and delete the file. Its comment states the same rule.

**Result:** The test was named for only the out-of-range case, though one of its rows keeps both dates, and its rows lived in a separate file. It is now `testEachDateIsJudgedByTheYearsOfItsOwnNameAndOneOutOfThemIsDroppedAndReported`, and the rows are a private record inside `MusicXmlDateReadTest`. `PersonDateCase.java` is deleted. Not compiled or run; the final check does that.

## ✅ Fix 31: Make the ordering test claim only what it checks

**Agent:** opus, medium

`SongLoadTest.testEachOrderingConstraintOfTheStagesHoldsAfterALoad` has five cases, and its comment points to `SongLoad.STAGES`, which does not exist. The reasons for the order are in the Javadocs of `RawLoad.settle`, `KeyedLoad.stamp`, `StampedLoad.place` and `PlacedLoad.repair`.

- Correct the comment and the name.
- Delete the case "a tie between two notes with no written accidental holds". `TieLoadPassTest` has it.
- Compare the nine reasons of `PlacedLoad.repair` with the other cases and with the test classes of the single stages. Add a case only for a reason that has none, and name the reason in its description.

Guides: [The Change Report](../guides/subsystems/change-report.md).

**Result:** The test claimed to check every reason for the order of the load stages, but it checked only some, and its comment pointed to a list that does not exist. It is now `testASongWhoseLoadDependsOnTheOrderOfTwoStagesIsSettledAsTheirOrderPromises`, and its comment points to `StampedLoad.place` and `PlacedLoad.repair`. The tie case is deleted. Three cases are new, each for a reason, or a part of one, that no test checked:

- A fermata on a final barline in the middle of a line is reported, and then the barline is. In the other order the fermata disappears and the user is not told.
- A melisma that stops on a grace note is shortened first, so the syllable of the note after it can move onto the grace note.
- A tempo change that stands first after a leading barline is removed is itself removed and reported.

One of the nine reasons still has no case: that the gaps in words are filled before the lyric repairs. No valid file was found, by reading the code, that loads differently in the other order, so a case for it could not fail. The other reasons have cases here or in the test classes of the stages. An unused constant, `FIRST_SHARPED_POSITION`, is also deleted. Not compiled or run; the final check does that.

## ✅ Fix 32: Put each load test with the stage that promises it

**Agent:** opus, medium

Five tests in `SongLoadTest` check promises that the contract of `SongLoad.run` does not make:

| Test | Goes to |
|---|---|
| `testALoadRemovesARedundantTempoChangeAndARedundantBeatChangeAndReportsBothOnTheirLines` | `MetronomeMarksTest` |
| `testAMarkOnTheFirstElementIsRemovedAndReportedAndTheSongsTempoDoesNotChange` | `MetronomeMarksTest` |
| `testALineWhoseOwnKeyEqualsItsInheritedKeyLoadsWithNoKeyOfItsOwn` | a test class of `KeyInheritance` |
| `testASpanAStageRemovalTakesIsReportedAfterTheEntryForThatRemoval` | the test class of the stage that removes the element, one case each |
| `testAnAttachmentItsElementCannotHoldIsTakenAndReported` | a new `AttachmentLoadPassTest` |

- `AttachmentLoadPassTest` takes its attachments from `AttachmentCase.cases()`, so every class of attachment has a row. The expected heading is the one for that class. Keep the case of an annotation, which a barline can hold, and the case of a breath mark.
- For the order of the two entries, add this clause to the contract of each of those stages that lacks it: the entry for a removed element precedes the entry for a span that its removal takes.
- Move a helper that two classes then need to `SongFactory`.

Guides: [The Change Report](../guides/subsystems/change-report.md), [Span Invalidation](../guides/subsystems/span-invalidation.md).

**Result:** Five tests of the whole load checked rules that belong to single stages of it, so a person who changed a stage would not find them with that stage. Each is now in the test class of its stage:

- The two tests of tempo changes and beat changes are in `MetronomeMarksTest`.
- The test of a line that restates the key it inherits is in a new class, `KeyInheritanceLoadTest`. The existing classes for `KeyInheritance` test edits and the inheritance chain, not a load.
- The order of two entries in the report, first the removed barline or breath mark and then the ending or tuplet that goes with it, has one test each in `LeadingBarLoadPassTest`, `BreathMarkLoadPassTest` and `TerminalLoadPassTest`.
- The test of a mark on an element that cannot hold it is in the new `AttachmentLoadPassTest`. Before, it tried only a fermata and a tempo change. It now tries every class of attachment on a breath mark and every class except an annotation on a barline, and checks that each is removed and reported under its own heading. A second test checks that an annotation on a barline stays.

No contract changed, because all three stages already promise the order of the entries; `LeadingBarLoadPass.run` does so through `SongStart.removeLeadingBars`. The code that loads a song with one ending, which two of the classes need, is now `SongFactory.loadCompactSongWithEnding`, and an older test in `TerminalLoadPassTest` uses it too. Not compiled or run; the final check does that.

## ✅ Fix 23: Test "no undo and no notification" on a load that repairs

**Agent:** sonnet, medium

`SongLoadTest.testTheLoadPostsNothingAndAnEditAfterwardsPostsANotification` loads a song that needs no repair, although the repairs are what could post. Nothing checks the two promises of `SongLoad.run` about undo.

- Load a song that several stages repair, such as the one of the report test in the same class, and check that its report is not empty.
- Check that the load posted nothing and that the undo history is empty.
- After one edit, check for one notification and one undo step. `undo/SongUndo` reads the history.
- Name the test for all four promises.

Guides: [Undo](../guides/subsystems/undo.md).

**Result:** The test used to load a song that needed no repair, so it said nothing about loads that do repair. It now loads the song of the report test, which several stages repair (the report test and this one share one helper). It checks that the report is not empty, that the load posts nothing, that the undo history holds no step, and that one edit afterward posts one notification and makes one undo step (one undo empties the history). The test is renamed for these promises. Not run: the final check compiles and runs `SongLoadTest`.

## ✅ Fix 33: Make the two double-click tests one

**Agent:** sonnet, low

`e2e/AttributionBlockTest` has one test for select mode and one for edit mode, on different songs.

- Make one parameterized test with the two modes as a private enum, as `SongSettingsDialogTest.testDoubleClickingATitleOpensTheTitleTabWithTheCaretInThatTitlesField` does. Both modes load `SongFixture.THREE_NOTES`.

**Result:** The select-mode and edit-mode double-click tests were two methods on different songs. They are now one parameterized test, `testADoubleClickOnTheBlockOpensTheAttributionTab`, that runs once per mode, and both modes load the three-note song.

## ✅ Fix 38: Test that an OK keeps every value of the Attribution tab

**Agent:** sonnet, medium

`SongSettingsAttributionTab.populate` promises that what is put in comes back out. No test presses OK on a song with a words date of its own, a source of the words other than the default, an arrangement or an unofficial translation.

- Add a MusicXML fixture and a `SongFixture` value for a song with a value other than the default in every part of its header, and with a translation.
- Add one test to `e2e/SongSettingsDialogTest`: load it, open the dialog, press OK, and check that the metadata of the song equals what it was before.

**Result:** Before, every e2e test that pressed OK on the Attribution tab used a song with the default credit or a plain date, so a value that OK dropped or changed (the date of the words, a source other than the default, an arrangement, an unofficial translation) went unseen. Now the fixture `EVERY_ATTRIBUTION_PART` (file `every-attribution-part.musicxml`) holds music from "Traditional" with an arrangement, words from a text with their own date, a place and an unofficial translation. The new method `testOkOnASongWithEveryPartOfItsAttributionOtherThanTheDefaultChangesNothing` loads it, checks that each part is as the file states it, presses OK on the Attribution tab and requires the metadata to equal what it was. The test is written and not run; the main session runs it.

## ✅ Fix 47: Report a tempo change that a version 1.0 file places after its last note

**Agent:** sonnet, medium

A version 1.0 file states its tempo changes after its notes, each with a position in the run of notes. `OriginalBodyReader.placeTempo` drops one whose position is after the last note. The song opens, and the user is not told that the tempo change is missing.

- When the loop of `placeTempo` finds no line for the position, report `RecordedChange.damagedMark` with `ChangeHeading.TEMPO_CHANGES_REMOVED` and `MarkDamage.UNBOUND`, through `song.report`, as `LineIO.LineReader` reports a damaged dynamic. The MusicXML reader gives the same heading and reason to a tempo change that no note follows (`MeasureMapper`), so no new text is necessary.
- The entry names the last line of the file, and has no place when the file has no line.
- The position of a line break still refuses the file, as it does now.

Fix 49 adds the test.

Guides: [The Change Report](../guides/subsystems/change-report.md).

**Result:** A version 1.0 file with a tempo change after its last note used to open with that tempo change silently gone. It still opens without it, and now the Messages panel reports it as a removed tempo change that no note follows, on the last line of the file (with no place when the file has no line). A position that falls on a line break still refuses the file. Not run; Fix 49 adds the test.

## ✅ Fix 48: Refuse a damaged value in an opening tag of an old file

**Agent:** sonnet, medium

`LegacySongLoader.load` promises a parse error for a value damaged beyond reading. Two values in an opening tag throw a runtime exception that it does not catch. `SongFileLoader` catches it, so the user sees the alert for a damaged file, but the log calls it a defect of the program.

Both are in `StaffElementIO`:

- `StaffElementReader.startElement11` reads the number of a lyric with `Integer.parseInt`. Use `DocumentValidation.parseIntOrThrow`. A lyric with no number stays number 1.
- `StaffElementReader.startElement10` calls a method on the type of a note, which is absent when the tag has no `type`. `startElement11` catches the `NullPointerException` of the same case. Let `resolveElementType` take an absent name and refuse it as a corrupt document, as it refuses an unknown one. Then delete the catch in `startElement11`, and compare the type with `"NEWLINE"` in `startElement10` so that an absent type reaches `resolveElementType`.

Do not add a catch for every runtime exception to `SongIO.DocumentReader.startElement`. It would also hide a defect of the program as a damaged file, and `SongFileLoader` logs such a defect so that it can be found.

Add three rows to `io/LegacySongLoaderTest` that expect `ParseError`: a lyric number that is no number, and a note with no type in a version 1.0 document and in a later one.

**Result:** A lyric number that is no number, or a note with no `type`, used to escape the reader as a runtime exception, and the log called it a defect of the program. Both now give the parse error for a damaged file, as an unknown type already did. `resolveElementType` refuses an absent name, so the catch in `startElement11` is gone. Three rows in `LegacySongLoaderTest` cover the cases. Nothing was compiled or run, as the fix rules require.

## ✅ Fix 49: Test the reader of version 1.0 files

**Agent:** sonnet, medium

No test opens a version 1.0 file, so nothing checks `OriginalBodyReader`. No real file of that version is at hand, so the test writes its own document. Do this fix after fixes 47 and 48.

The form of the document, under `<composition version="1.0">`:

- The leaf tags of the song, such as `keys`, `keytype`, `number` and `songtitle`.
- `<notes>`, with one `<note type="...">` for each element of the song. `<note type="NEWLINE"/>` ends a line.
- `<tempochanges>` after it, with one `<tempochange>` for each. Its children are `position`, `visibletempo`, `tempotype` and `tempodescription`. A position counts the elements from 0, and each `NEWLINE` takes a position too. Position 0 is the tempo of the song.

Add `io/OriginalVersionReadTest`, and a builder for such a document in `io/XmlFixtures`, beside `legacyDocument`. The test loads through `LegacySongLoader.load`:

- A song of two lines of two notes, with different staff positions. Check that each line has its notes in their order, and that the song has its number, its title and its key.
- In the same song, a tempo change at position 0 and one on the second note of the second line, which is position 4. Check that the first is the tempo of the song, that the second is on that note and on no other, and that the report is empty.
- A tempo change after the last note. Check that the song opens, that no element has a tempo change, and that the report has one entry, with the heading and the reason of fix 47, on the second line.

A load adds the final barline of the song, so compare the notes and not all elements.

**Result:** Nothing opened a version 1.0 file in a test, so `OriginalBodyReader` went unchecked. `io/XmlFixtures` now builds such a document (`originalDocument`, `originalNote`, `originalNewline`, `originalTempoChange`), and `io/OriginalVersionReadTest` loads three of them: two lines of two notes with the number, title and key of the song; a tempo change at position 0 and one on the second note of the second line, with an empty report; and a tempo change after the last note, which is dropped and reported on the second line. `LegacySongLoaderTest` uses the builder for its version 1.0 row. So that the builder can use the codec's tag names, `SongIO.XML_NUMBER`, `SongIO.XML_TITLE`, `TempoIO.XML_TEMPO_CHANGE` and `TempoIO.XML_POS` are package-private now. Written and not compiled or run, as the fix rules require. Add `OriginalVersionReadTest` and `LegacySongLoaderTest` to the final check.

## ✅ Fix 50: Write the number in a suggested file name with the digits 0 to 9

**Agent:** sonnet, low

`ScoreView.getSuggestedFileName` formats the song number with `String.format("%03d %s", ...)`, which uses the digits of the default locale. On a computer set to Arabic (Egypt), the suggested name starts with other digits than the title on the score.

- Pass `Locale.ROOT`. The three digits with leading zeros stay.

No test: the method needs a whole score view, and the change is one argument.

**Result:** The suggested file name formatted the number with the digits of the computer's language, so an Arabic (Egypt) computer wrote other digits than the score shows. It now always uses 0 to 9, still padded to three digits. No other deviation.

## ✅ Fix 51: Correct two reasons in the Javadoc of `PlacedLoad.repair`

**Agent:** opus, medium

The Javadoc gives the reasons for the order of the repairs. Two of them are not true. Change no code and no order.

- The second reason says that every repair after the word gaps "reads a word by its carriers". The repairs look for the syllables and pass over notes with no lyric. It says instead: The word gaps are filled next and unreported, because a file stores no lyric on a note inside a word, and each repair after them then starts from lyrics that hold the rule that `LyricChain` states for the notes of a word.
- The eighth reason says that "a removed element can hold a mark". The stages after `AttachmentLoadPass` remove only barlines, breath marks and key changes, and none of these can hold a tempo change or a beat change (`ElementType.canHold`). It says instead: The metronome marks are settled after every stage that removes an element, because a removal can leave a mark on the song's first element. Keep its sentence about the speeds.

**Result:** The description of the repairs that a load makes gave two false reasons for their order. It said that the later lyric repairs find a word by the marks on the notes inside it, and that an element which a repair removes can hold a tempo change or a beat change. It now says that the gaps inside words are filled early so that each later repair starts from complete words, and that the tempo and beat changes are settled late because a removal can make the element that holds one the first in the song. Only the description changed, so a file loads as before. The statement that an attachment is not reported when its element is removed stays, as the user decided.

## ✅ Fix 52: Give the fixture of fix 38 a number, a title and a subtitle

**Agent:** sonnet, low

`src/test/resources/fixtures/every-attribution-part.musicxml` is a file that `HeaderMapper` accepts, and its place, its names, its sources, both dates, the arrangement and the unofficial translation are not the defaults. But it states no number and no subtitle, and its title is "Untitled", which is the default. So the test of fix 38 does not show that OK keeps those three.

- In the file, add `<movement-number>` before `<movement-title>`, with a whole number from 1 to 1000. Give the title another text. The text of the title credit is the number, a period, a space and the title. Add a subtitle credit after the title credit, in the form of `title-and-subtitle.musicxml`.
- The song now has a value in every part of its header. Rename the file to `every-header-part.musicxml` and the value `SongFixture.EVERY_ATTRIBUTION_PART` to `EVERY_HEADER_PART`, keep the values in alphabetical order, and correct its Javadoc.
- In `SongSettingsDialogTest`, rename `testOkOnASongWithEveryPartOfItsAttributionOtherThanTheDefaultChangesNothing` for the header. Check before the dialog opens that the number is a `SongNumber.Numbered`, and that the title and the subtitle are those of the file.

**Result:** The test that checks OK keeps every value of the header loaded a file whose number, title and subtitle were all defaults, so it could not show that OK keeps those three. The file (now `every-header-part.musicxml`) states song number 7, the title "Morning light" and the subtitle "A song of dawn", and the test (renamed `testOkOnASongWithEveryPartOfItsHeaderOtherThanTheDefaultChangesNothing`) checks those before the dialog opens. The fixture value is now `EVERY_HEADER_PART`, still in alphabetical order. Not compiled or run; no e2e test was run.

## ✅ Final check

**Agent:** opus, medium

First run `ide_optimize_imports` on each Java file that `git diff --name-only HEAD` lists, with the working directory as `project_path`, because several projects are open. Some fixes did not run it.

Run these unit test classes:

- `OriginalVersionReadTest` (fixes 12, 47 and 49)
- `LegacySongLoaderTest` (also for fix 48), `SongFileLoaderTest`, `LegacyMusicDateTest`, `LegacyDamagedMarkTest`, `LegacyLyricsImporterTest`, `AnnotationIOTest`, `TempoIOTest`, `AccidentalLoadTest` and `SongNumberReadTest` (fixes 2, 3, 4, 12, 14 and 35)
- `SongNumberTest`, `SongTitleTest`, `SongSubtitleTest`, `StringUtilsTest` (fixes 2, 5 and 19)
- `PartialDateTest`, `FileDateTest`, `MonthStyleTest` (fixes 6, 7, 27 and 37)
- `AttributionTest`, `CreditedNameTest`, `PersonYearsTest`, `TextBlockAttributionTest` (fixes 8, 9, 10, 15, 22, 25, 26, 28, 29 and 36)
- `MusicSourceReadTest`, `MusicXmlDateReadTest`, `HeaderRoundTripTest`, `MusicXmlSchemaTest`, `UnstorableCharacterRoundTripTest`, `FileWithNoLineReadTest`, `MusicXmlOffsetRoundTripTest` (fixes 1, 8, 20, 21, 24, 30, 34 and 39)
- `SongLoadTest`, `AttachmentLoadPassTest`, `MetronomeMarksTest`, `TieLoadPassTest`, `BreathMarkLoadPassTest`, `LeadingBarLoadPassTest`, `TerminalLoadPassTest` and `KeyInheritanceLoadTest` (fixes 14, 23, 31 and 32)
- `SongSettingsControllerTest` (fixes 8, 10 and 15)
- `BindingsTest` (fix 46, which moves the reading part of `ViewProperty` into a class of its own)

These e2e methods are necessary. Only the main session runs them, the new and changed ones first:

- New: `SongSettingsDialogTest.testOkOnASongWithEveryPartOfItsHeaderOtherThanTheDefaultChangesNothing`, which fix 38 adds and fix 52 renames.
- Changed: the method of `AttributionBlockTest` (fix 33).
- Affected, in `SongSettingsDialogTest`:
  - `testTheNumberChangesTheTitlePreviewAsItIsTyped`: fix 2 changes what the typed number gives.
  - `testOkCommitsTheTitleTheNumberTheSubtitleThePlaceAndTheDateOfBothTabsAndTheScoreShowsTheTitle`: fix 2 changes the number that OK stores.
  - `testTheMonthAndTheDayFollowTheYearAndTheMonthAndTheAttributionPreviewChangesAtEachStep`: fix 46 changes the view that enables the month and the day, and fix 11 the preview.
  - `testTabGoesFromATypedYearToTheMonth`: fix 46 changes the view that enables the month while the year is typed.
  - `testTheSourceOfTheMusicChangesThePreviewAndOkCommitsIt`: fix 8 changes the credit that the source goes into.
  - `testOkOnAComposerWhoseYearsExcludeTheDateClearsItWithAWarningAndTheNextOkCommits`: fixes 8 and 15 change the credit and its assertions.
  - `testATypedYearOutsideTheYearsOfTheComposerWarnsAndKeepsTheFocus`: fix 8 changes its assertion on the composer of a new song.
  - `testLeavingAComposerWhoseYearsExcludeTheDateClearsThatDateWithAWarningAndMovesTheFocus`, `testTheWordsTakeTheYearsOfTheLyricistNotOfTheComposer`, `testABlankLyricistTakesTheComposerAndClearsAWordsDateThatTheComposersYearsExclude` and `testCancelOnAComposerWhoseYearsExcludeTheDateWarnsOfNothing`: fix 8 changes the helper `yearOfTheMusicDate`, which each one calls when it opens the dialog.
- Affected, in `AttachmentNotHeldReportTest`: `testOpeningAnOldFileListsTheMarksThatTheLoadTook`, because fix 12 changes the reader that opens the old file.

**Result:** The import cleanup ran on every changed Java file and removed one unused import, from `SongTitleTest`. Then all the unit test classes above ran, which also built both trees. Two faults came up, both in the new test of fix 49 and neither in the app:

- `OriginalVersionReadTest` did not compile, because it read the tempo change of a note without a check that the note has one. It now checks that the note has a tempo change, and then its speed.
- The three tests of `OriginalVersionReadTest` then failed, because the document that they build gave each note the type `NOTE`. No such type exists, so the reader correctly refused the file as damaged. `XmlFixtures.originalNote` now writes a crotchet.

The other classes passed in the full run: 502 tests passed, and only those three failed. After the correction, `OriginalVersionReadTest` and `LegacySongLoaderTest`, which shares the builder of the document, ran again, and all 14 tests passed. 

**E2e results:** every e2e method above passed on its first run. The new and the changed method ran first (3 tests passed), and then the twelve affected methods (13 tests passed). No test needed a revision.
