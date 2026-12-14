# Design pass 12b — Credits and dates: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the tree that step 2 left.

Item numbers are those of the step 3 findings of row 12 before the row was split. An item that this document names and does not hold is in `plans/design-pass-<row>/findings-3.md`: item 9 in `12a`; items 10, 13, 14, 15 and 18 in `12b`; items 5 and 8 in `12c`; items 11, 12b and 12c in `12d`; items 1 to 4, 6, 7, 12a, 16 and 17 in `12e`. When that row is closed, the register's *Carry-forward findings* holds its decision. "Step 2" names `plans/design-pass-12/findings-1-2.md`.

## The yield

| | Count | What |
|---|---|---|
| Types introduced | 6 | `Person`, `MusicCredit`, `WordsCredit` (item 13), `SongNumber`, `SongTitle`, `SongSubtitle` (item 14) |
| Types deleted | 6 | `LoadWarning`, `ReaderBuild`, `LegacyBuild`, `SongMapper.Build`, `SongBuild.Built` (item 10), `AttributionFormatter` (item 15) |

## Decisions

### 15. `AttributionFormatter` dissolves

It is a class of static methods over an `Attribution` and one boolean (`dom/AttributionFormatter.java:43`).

The correct structure:

- `Attribution.lines(boolean hasTranslation)` answers the lines. With item 18, the attribution knows whether the translation is unofficial, so the rule for the translation credit is stated there once. Delete `SongMetadata.creditsTranslation`, with its two adjacent booleans, and `Song.showTranslation`. `TextBlock.forAttribution` and the attribution tab pass whether a translation exists.
- `Attribution.lines` gets a full contract and a table of test cases from it: which credits share a line, when a name stands on its own line, and how two dates combine. No unit test reaches this wording today, and the e2e tests check only that the preview changed.
- `PartialDate` answers the date as the score shows it. `formatDate` is a function of that value.
- The grouping of credits by person stays private to `Attribution`. `oxfordJoin` becomes private, because it has no other caller.
- The connectors " by ", " from " and ": " in `LyricsSource`, and " and " and ", " in `oxfordJoin`, are text that the user reads. They move to `strings.properties` as whole patterns, such as `{0} by {1}` and `{0} and {1}`, so that each string is one readable unit. The two patterns of `formatDate`, such as "May 4, 1975", move too. The grouping then compares the `LyricsSource`, not its text.

If you refuse item 18, `lines` takes whether the translation is credited, and `SongMetadata` keeps the rule.

**Two questions.** The first is about the credit. `Attribution.connectorFor` (`dom/Attribution.java:154`) gives the source of the *words* to the *music* credit too. With the words source "Text" and the composer "Veda", the score shows "Music from Veda". The dialog has the source control in its words section only. Which is right?

- **The music is always "by".** `WordsCredit` owns the connector. When one person other than Sri Chinmoy has both credits and the source is not "Lyricist", the score shows two lines, such as "Words from Veda" and "Music by Veda", where it shows "Words and Music from" and "Veda" today.
- **The source applies to both, as today.** The connector is a function of the whole `Attribution`.

The second is about a list of three or more roles. `oxfordJoin` writes no comma before the last "and", although its name says that it does. Which is right?

- **"Words, Music and Arrangement by", as today.** The method gets a name that does not say "oxford".
- **"Words, Music, and Arrangement by".**

## Confirmations

### 10. One route for a date that a file states and the song does not take

Each reader reports an unreadable date in the change report, except for one case: `SongIO.DocumentReader.parseLyricsDate` (`io/SongIO.java:791`) gives a `LoadWarning`, and `ScoreView.openFile` shows it in an alert. `guides/subsystems/change-report.md` forbids an alert for a change the song makes on its own.

The correct structure:

- `parseLyricsDate` reports through the change report, with the reason that `HeaderMapper` uses for the same fact. A blank text states no date, and reports nothing, as in `HeaderMapper`.
- Delete `LoadWarning`, the loop in `ScoreView.openFile`, the warnings of `SongLoadResult.Success`, and the strings `alert.lyrics.date.invalid` and `alert.title.lyrics.date`.
- A reader then hands back only its pending marks. `SongLoad.SongBuild.build` answers a `PendingMarks`, or the `SongBuild.Result` of item 17. Delete `SongBuild.Built`, `ReaderBuild`, `LegacyBuild`, `SongMapper.Build`, and the type parameter and the `built` component of `LoadedSong`.

The user sees an entry in the Messages panel, and no alert.

### 13. A person, and one credit for the music and one for the words

`Attribution` (`dom/Attribution.java:36`) has seven components. `composer` and `lyricist` are adjacent strings, and `date` and `wordsDate` have one type. The rule "a blank name is Sri Chinmoy" runs in the constructor, and `PersonYears.of` runs it again on a name that is normalized already (`dom/PersonYears.java:41`). "Is it Sri Chinmoy" is a comparison of strings in two types.

The correct structure:

- `Person`, a record over a normalized name. Its constructor runs `normalizePerson`. It answers `isSriChinmoy()` and its `PersonYears`. `Person.SRI_CHINMOY` is a value of it. `Person.lyricist(String text, Person composer)` states that a blank lyricist is the composer.
- `MusicCredit(Person composer, PartialDate date, boolean arrangement)`.
- `WordsCredit(Person lyricist, LyricsSource source, PartialDate date)`.
- `Attribution(String place, MusicCredit music, WordsCredit words)`. Its constructor keeps the rule that spans both credits: a words date equal to the music date is absent.
- A static factory on `MusicCredit` and one on `WordsCredit`, each with a name that says that it drops a date out of range, which `ofFile` does not say, each take the values of their credit and a `Consumer<RecordedChange>`. Each one drops a date that is out of the range of its person, and reports the loss. The two readers build their credits with them. `Attribution.ofFile`, with its eight parameters, and `Attribution.dateInRange` go. Both dates are then judged before the constructor of `Attribution` compares them, because it takes finished credits.

The composer cannot then stand where the lyricist belongs, and no name that is not normalized passes the constructor of `Person`.

The constructor of each credit refuses a date that is out of the range of its person. `SongSettingsDateInputRow.getDate` answers no date for such a year, so the preview of the song settings dialog never builds a credit that the constructor refuses.

### 14. A type for the number, the title and the subtitle

`SongMetadata` (`dom/SongMetadata.java:35`) starts with three adjacent strings, so a call site can transpose them. Each one has its own normal form, and `normalizeTitle` and `normalizeSubtitle` are public statics because the dialog needs the normal form before a record exists.

The correct structure: the records `SongNumber`, `SongTitle` and `SongSubtitle`, each over its text. Each constructor normalizes, so "a title of three lines" does not exist outside `SongMetadata` either. The title tab builds the value and shows its text. `MAX_TITLE_LINES` and `MAX_SUBTITLE_LINES` move with their types. `SongTitle.numbered(SongNumber)` replaces both `numberedTitle` methods of `SongMetadata`. `SongMetadataTest.testConstructorNormalizesTheTitleAndTheSubtitleDifferently` is deleted, because the types prevent the swap that it guards against.

### 18. `unofficialTranslation` moves to `Attribution`

This changes item 14 of step 2, which put it on `SongMetadata`. The flag states whose translation it is: with it, the translation has no credit line. The attribution tab edits it. Its readers are the credit lines, `HeaderBuilder`, and `TranslationComponent.headerText`, which picks the header of the translation.

The correct structure: `unofficialTranslation` is a component of `Attribution`. `SongMetadata` then holds the number, the title, the subtitle and the attribution.

On `SongMetadata`, the rule for the translation credit needs two booleans from each caller, because the preview of the attribution tab has an `Attribution` and no `SongMetadata`.

### What stays, and the defects

- **A defect.** **The connector of the words may be wrong on the music credit.** This needs your answer: item 15.
- **A guard that stays.** `requireFourDigitYear` in the members of `PartialDate`. `java.time.Year` has a wider range, so the constructor is the one place that keeps the four digits.
- **`@Nullable`s that stay.** `PartialDate.parseIsoDate` and `parseYear`. Each is honestly partial.
