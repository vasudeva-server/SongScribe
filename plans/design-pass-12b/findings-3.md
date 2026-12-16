# Design pass 12b — Credits and dates: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`.

**The yield.** Guards and `@Nullable`s retired: 7 (item 13: the second normalization in `PersonYears.of`; item 15a: `sharedAuthor` and the test of its null, the empty list, and `firstSubAttributionIndex` and the test of its null; item 19: the result of `changeFor` and the test of its null). Types introduced to carry an invariant: 7 (item 13: `Person`, `MusicCredit`, `WordsCredit`; item 14: `SongNumber`, `SongTitle`, `SongSubtitle`; item 15a: `AttributionLines`).

Items 16 and 17 are in `plans/design-pass-12e/findings-3.md`.

## Decisions

None. Each item below has one sound structure.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### 10. A reader hands back only its pending marks

`ReaderBuild`, `LegacyBuild` and `SongMapper.Build` each hold nothing but the pending marks of `SongLoad.SongBuild.Built`. No production code reads `LoadedSong.built()`: `SongLoadResult.Success.loaded` is its one reader of a `LoadedSong`, and it takes the song and the report.

`SongLoad.SongBuild.build` answers a `PendingMarks`. `SongBuild.Built`, `ReaderBuild`, `LegacyBuild` and `SongMapper.Build` are deleted, with the type parameter and the `built` component of `LoadedSong`. Item 17 can later put a `SongBuild.Result` in place of the `PendingMarks`.

### 13. A person, and one credit for the music and one for the words

**Decision:** Confirmed, with two changes. Each credit holds its own source, as question A decides. `withFileDate(FileDate, Consumer<RecordedChange>)` on each credit replaces the two static factories.

`Attribution` (`dom/Attribution.java:35`) has seven components. `composer` and `lyricist` are adjacent strings, and `musicDate` and `wordsDate` have one type, so a call site can transpose them. The rule "a blank name is Sri Chinmoy" runs in the constructor, and `PersonYears.of` runs it again on a normalized name (`dom/PersonYears.java:47`). "Is it Sri Chinmoy" is a comparison of strings in `PersonYears.of` and in `Attribution.connectorFor`.

- `Person(String name)`. Its constructor normalizes, with the body of `normalizePerson`. `Person.SRI_CHINMOY` is a value of it. It answers `isSriChinmoy()` and `years()`, which replaces `PersonYears.of(String)`. `Person.lyricist(String text, Person composer)` answers the composer for a blank text.
- `MusicCredit(Person composer, PartialDate date, boolean arrangement)`.
- `WordsCredit(Person lyricist, LyricsSource source, PartialDate date)`.
- `Attribution(String place, MusicCredit music, WordsCredit words, boolean unofficialTranslation)`, with the last component of item 18. Its constructor keeps the one rule that spans both credits: a words date equal to the music date is absent.
- The constructor of each credit refuses a date out of the years of its person. One check, on `PersonYears`, serves both.
- `MusicCredit.ofFile` and `WordsCredit.ofFile` replace `Attribution.ofFile`, with its eight parameters. Each takes the values of its credit, with the date as a `FileDate`, and a `Consumer<RecordedChange>`. The two readers build their credits with them. Both dates are judged before the constructor of `Attribution` compares them, because it takes finished credits.

The comment at `ui/dialog/SongSettingsAttributionTab.java:504` warns that the tab must find the person of each date as the constructor does. The tab then makes one `Person` for each credit and takes the years from it, so the comment goes.

A `dateInRange` that a reader calls itself is ruled out: the reader can then give the years of the composer and the part of the words.

### 14. A type for the number, the title and the subtitle

`SongMetadata` (`dom/SongMetadata.java:39`) starts with three adjacent strings, so a call site can transpose them. Each has its own normal form.

- The records `SongNumber`, `SongTitle` and `SongSubtitle`, each over its `text`. Each constructor normalizes.
- The title tab normalizes a field through the type: `new SongTitle(text).text()`.
- `MAX_TITLE_LINES` becomes `SongTitle.MAX_LINES`, and `MAX_SUBTITLE_LINES` becomes `SongSubtitle.MAX_LINES`.
- `SongTitle.numbered(SongNumber)` replaces both `numberedTitle` methods.
- `SongTitle.fromLyricWords(List<String> words, int maxWords)` replaces `SongMetadata.titleFromLyricWords`, and answers a `SongTitle`.
- `SongMetadataTest.testConstructorNormalizesTheTitleAndTheSubtitleDifferently` is deleted, because the types prevent the swap that it guards against.

### 15a. The attribution answers its own lines

**Decision:** `Attribution.lines(boolean hasTranslation)` answers an `AttributionLines(List<String> credits, List<String> details)`. `AttributionLine`, `TextBlock.firstSubAttributionIndex` with its `@Nullable`, and the precondition that every credit line comes first are deleted, because the type carries the order. A name stands on its own line when one group holds the words and the music.

`AttributionFormatter` (`dom/AttributionFormatter.java:37`) is a class of static methods over an `Attribution` and one boolean.

- `Attribution.lines(boolean hasTranslation)` answers the lines. The grouping of credits by person stays private to `Attribution`. `AttributionFormatter` is deleted.
- `SongMetadata.creditsTranslation`, with its two adjacent booleans, and `Song.showTranslation` are deleted. `TextBlock.forAttribution` and the attribution tab pass whether a translation exists.
- `sharedAuthor`, with its `@Nullable`, is deleted.
- `oxfordJoin` is deleted, with its case of an empty list: each `CreditGroup` is made with a role (`dom/AttributionFormatter.java:139`), so no caller gives an empty list. Item 15c replaces it.

A formatter that takes the `Attribution` is ruled out: the lines are a function of the value of the attribution, so the operation belongs on that type.

### 15b. A stated date answers the text that the score shows

`formatDate` (`dom/AttributionFormatter.java:194`) is a function of one `PartialDate.Stated`. It becomes `Stated.displayText()`, beside `isoDate()`. An `EmptyDate` has no such text, so the empty string that stands for "no date" in `buildSubAttributionLines` goes.

### 15c. The words of a credit come from `strings.properties`

**Decision:** Headings, with one more key for the heading and the name on one line, `{0} {1}`. `java.text.ListFormat` joins the roles, with its patterns from `strings.properties`.

The connectors `" by "`, `" from "` and `": "` (`dom/LyricsSource.java:31`), and `" and "` and `", "` in `oxfordJoin`, are text that the user reads, in Java.

- Each `LyricsSource` names the key of a heading: `{0} by`, `{0} from` and `{0}:`. The name follows the heading on the same line, after a space, or on the next line for a shared author. So each source has one string, and no code strips the space at the end of a connector.
- The patterns of a list of roles and of a date, such as `May 4, 1975`, move too.
- The grouping compares the `LyricsSource`, and not its text.

Whole patterns with the name, such as `{0} by {1}`, are ruled out. The shared author needs the same words with no name, so each source then has two strings that must agree.

### 18. `unofficialTranslation` moves to `Attribution`

This changes item 14 of step 2, which put it on `SongMetadata`. The flag states whose translation it is: with it, the translation has no credit line. The attribution tab edits it. Its readers are the credit lines, `HeaderBuilder` (`io/musicxml/HeaderBuilder.java`, `buildMiscellaneous`), and `TranslationComponent.headerText`.

`unofficialTranslation` is a component of `Attribution`. `SongMetadata` then holds the number, the title, the subtitle and the attribution.

On `SongMetadata`, the rule for the translation credit needs two booleans from each caller, because the preview of the attribution tab has an `Attribution` and no `SongMetadata`.

### 19. A file date gives the date for one person

`Attribution.dateInRange` (`dom/Attribution.java:113`) takes a `FileDate` apart: it judges `date()`, and then asks `changeFor`, whose null means "nothing to report". Both factories of item 13 need this logic.

`FileDate.dateWithin(PersonYears years, ChangeReason.DatedPart part, Consumer<RecordedChange> report)` replaces both accessors. It is package-private. It answers the date, or no date when the year is out of range, and gives `report` at most one entry. The `@Nullable` result of `changeFor` goes, and so does the guard of its caller.

### 20. The headers of the translation come from `strings.properties`

`TranslationComponent` holds "Sri Chinmoy's translation:" and "Unofficial translation:" as Java constants (`ui/component/score/TranslationComponent.java:44`). Both move to `strings.properties`. The straight apostrophe becomes a curly one, as in every other text that the score shows (`StringUtils.processText`).

### 21. `TODOS.md` asks for an attribution export that exists

The entry "MusicXML attribution export via `AttributionFormatter`" (`TODOS.md:188`) names methods that do not exist, and `HeaderBuilder.buildCredits` writes the credits. The entry is deleted.

### What stays

- **`requireFourDigitYear`** in the members of `PartialDate.Stated`. `java.time.Year` has a wider range, so the constructor is the one place that keeps the four digits.
- **The refusal of a date out of range** in the constructors of the two credits. No production caller gives such a date: `SongSettingsDateInputRow.getDate` and item 19 give none. The check is what makes the invariant hold for every instance, and no closed type can hold it, because the range depends on the person.
- **`PartialDate.parseYear`** answers null for text that is not a year. It is a conversion at a boundary that can fail.
- **The `@Nullable` month and day of `FileDate.Parts`, and the private `numberOf` and `reason` of `FileDate`.** A file can state no month, and a date can have nothing to report.
- **`Attribution.place` stays a `String`**, with `normalizePlace` beside it. After item 13 it is the only string in the record, so nothing can be transposed with it, and it has no operation.
- **`MonthNames`, `LyricsSource` and `PersonYears`** stay as types.

## Questions for the user

### A. The source of the words and the connector of the music

**Decision:** The music has its own source, Composer or Other, on `MusicCredit`. Other gives a colon, such as "Music: Traditional". The source of the words changes the words only.

`Attribution.connectorFor` (`dom/Attribution.java:190`) gives the source of the *words* to the *music* credit too. With the source "Text" and the composer "Veda", the score shows "Music from Veda". The dialog has the source control in its words section only.

- **The music is always "by".** `WordsCredit` owns the source alone. When one person other than Sri Chinmoy has both credits and the source is not "Lyricist", the score shows two lines, such as "Words from Veda" and "Music by Veda", where it shows "Words and Music from" and "Veda" today.
- **The source applies to both, as today.** The heading is a function of the whole `Attribution`.

### B. The comma before the last role

**Decision:** No comma, as today.

`oxfordJoin` writes no comma before the last "and", although its name says that it does.

- **"Words, Music and Arrangement by", as today.**
- **"Words, Music, and Arrangement by".**
