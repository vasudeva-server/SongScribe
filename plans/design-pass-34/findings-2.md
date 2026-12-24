# Design Pass 34 — Step 2 findings: class design

Lines are of `src/test/java/songscribe/io/musicxml/VoltaAlignmentFixtureTest.java` unless a file is
named.

## Decisions

### 1. The golden file has no type

**Decision:** none of A, B and C. No type is created, because the test stops being a golden test. Its promise
is statable for each case: which barline of the written part hosts which `<ending>` number and type
(`MeasureBuilder.java:489-547`). It becomes a parameterized table in the test class, one row for each way an
ending opens and closes, and each row states the expected barlines. `testing-common.md` requires this form:
a table of inputs and expected outputs is inline Java, and a fixture file is only for a song that the reader
under test must read. A golden file takes its expectation from the current output, pins the notes and the
lyrics too, and passes without an assertion in update mode. Step 5 rewrites the test. In the same step it
removes what then has no user: the property `songscribe.updateFixtures` (`build.gradle.kts`), the flag
`--generate-fixtures` (`scripts/test.sh`) and *Golden-file fixtures* in `testing-unit.md`. Step 5 also decides
whether `volta-alignments.musicxml` stays as a song for the reader or is deleted.

The concept is *an approved output held in the source tree, which a test compares against or rewrites*.
Its parts are private members of the one test: the path into the source tree (`:79-80`), the name of the
property that selects rewriting (`:83`), and the compare-or-rewrite branch (`:127-140`).
`ide_search_text "updateFixtures"` answers one Java reader, `:83`; the other matches are
`build.gradle.kts:232-233`, `scripts/test.sh:20,330` and `guides/conventions/testing-unit.md:59`. No
sibling golden-file test exists.

What varies from one golden test to the next: the fixture's name, the text the test produced, and which
part of the text is compared (here `partOf`, `:144-150`). What does not vary: the directory, the
extension, the property, the rewrite, and the wording of the failure that names the regenerate command.

- **A. Stays in the test.** Pro: the only reader holds it. Con: `testing-unit.md:59` tells each new
  golden-file test to read the property and write the fixture itself, so the second test repeats `:79-83`
  and `:127-131`; and `:80` already repeats `"fixtures"` and `".musicxml"`, which
  `src/test/java/songscribe/Fixtures.java:44,48` hold.
- **B. A test type of its own beside `Fixtures`** (package `songscribe`, test tree), which owns the
  source-tree path of a named fixture, the property, and compare-or-rewrite. The test keeps `partOf` and
  the song. `Fixtures` shares its directory name and extension with it. `testing-unit.md:59` then names
  the type instead of the property. No real downside.
- **C. Members of `Fixtures`.** Pro: one type knows the directory. Con: `Fixtures` resolves a fixture on
  the class path and only reads (`Fixtures.java:129-137`); a member that writes into `src/test/resources`
  and asserts makes it two concepts, a loader of songs and an approver of writer output.

Lean: B, because the contract is statable with no caller named (`design.md`, *Extraction*), and A's con
is a rule that prescribes the copy. Not certain, because one caller exists today. The form of the type is
step 3's.

## Confirmations

**Decision:** confirmed as written, except 3, 4 and 5, which carry their own line.

### 1. `MeasureBuilder.attachEndingAnchor` and `attachEndingEnd` do not repeat a rule of `dom.Ending` — stay

`Ending.openingElementIndex` (`src/main/java/songscribe/dom/Ending.java:347-357`) and `endBarIndexOf`
(`Ending.java:378-386`) answer which *neighboring* element the bracket reaches: the single barline behind
a note anchor, the bar immediately after a note end. `attachEndingAnchor`
(`src/main/java/songscribe/io/musicxml/MeasureBuilder.java:515-521`) and `attachEndingEnd`
(`MeasureBuilder.java:523-535`) never look at a neighbor. Each takes the `ElementOutput` of the stored
anchor or end element itself (`MeasureBuilder.java:494-503`) and chooses which barline of *that* output
hosts the `<ending>`: a note or rest has no barline, so one is made beside its content
(`leftBarlineBeforeContent` `:550`, `rightBarlineAfterContent` `:569`); a left repeat has only a left
barline; any other bar has a right one. That is the parts table of `ElementOutput`
(`MeasureBuilder.java:149-155`), which `MeasureBuilder` owns. The one rule of `Ending` the writer needs,
whether the second bracket is closed, it asks of `Ending` (`isSecondBracketClosed`,
`MeasureBuilder.java:525`; `Ending.java:388`).

Query: `ide_find_references Ending#getOpeningElementIndex()` — `layout/EndingBracketGeometry.java:109`
and one test. `ide_find_references Ending#getEndBar()` — `Ending.java:389`,
`layout/EndingBracketGeometry.java:148` and one test. No reference in `io/musicxml` production code.

Other structure: the writer hosts the bracket on `Ending`'s opening element and end bar. Con: the file
then stores a bar where the song holds a note, so a song whose ending is anchored on a note behind a
single barline reads back anchored on the bar; the cases `open=SINGLE`, `open=REST` and
`close=NOTE_THEN_BAR` (`:194`, `:277`, `:318`) are that song.

### 2. `EndingNumber` and `MeasureBuilder.EndingBracket` — stay

One concept each: the volta's number (`FIRST`, `SECOND`), and one `<ending>` to write
(`MeasureBuilder.java`, record `EndingBracket`; built at `:518-520`, `:526`, `:540-547`, consumed only by
`attachBracket` `:601`). Nothing in the test or the fixture shows a second concept in either.

### 3. `NoteRun` — stays, in the test

**Decision:** `NoteRun` goes with the golden file. Its only purpose is that two lines look different on the
page, and no row of the table is looked at.

Query: `jet_brains_get_symbols_overview src/test/java/songscribe/dom/StaffElementFactory.java` — every
note factory returns one note at a given or default position; none hands out successive positions. The
same for `SongFactory` and `LyricNotes`. The figure (`:101`) exists so that two lines of this fixture
look different on the page, which names this caller, so it is not a `StaffElementFactory` member.

### 4. `VoltaCase`, `endingCase` and the case methods — stay; not `SongFactory`'s compact notation

**Decision:** `VoltaCase` stays in the test and becomes the row of the parameterized table, with the expected
barlines added. The last paragraph below is true only of the golden test. Each row builds its own song, so
the reason against `loadCompactSongWithEndings` that every ending is on line 0 no longer holds; step 5
chooses between that helper and `SpanFactory.endingOver`.

`SongFactory.loadCompactSongWithEndings` (`src/test/java/songscribe/dom/SongFactory.java`) is the only
shared helper that builds a song with endings. Con that rules it out: it places every ending on line 0
(`song.getLine(0)` in its body) and builds through a load, and the fixture needs one ending on each of
eleven lines; it also names an ending by two indices into a notation string, where `VoltaCase` names the
two elements themselves (`:167-168`). `SpanFactory.endingOver` (`:170`) is the shared helper, and the
test already uses it.

Not a `@ParameterizedTest` table: the cases are the lines of one song and one fixture file, and their
order is part of it (`:180-183`), so a row is not a test.

### 5. The label's lyric repeats `LyricNotes` — defect

**Decision:** step 5 deletes `labelFirstNote` with the golden file, and the repeat goes with it. The label is
the name of the row. `LyricNotes` does not change, because `syllable` is then the only place that builds the
value.

`labelFirstNote` (`:363-364`) builds `new Lyric.Syllable(text(label), SyllableEnd.WORD_END)` and puts it
on a detached note with `ElementWrite.writeDetached`. `LyricNotes.syllable(Script, String, SyllableEnd)`
(`src/test/java/songscribe/dom/LyricNotes.java`) builds the same `new Lyric.Syllable(text(text), end)`,
and `LyricNotes.withLyric(NoteElement, Script, Lyric)` is the shared way to put a lyric on a detached
test note. Query: `jet_brains_get_symbols_overview src/test/java/songscribe/dom/LyricNotes.java` — no
member returns the `Lyric` of a text; `syllable` returns a new crotchet, which cannot label a note that
`NoteRun` made.

Fix: `LyricNotes` owns the lyric value of a text and an end, `syllable` and `labelFirstNote` both take it
from there, and `labelFirstNote` puts it with `withLyric`. Other structure: leave the two expressions.
Con: the same construction in two test files.

### 6. Dead members — none

Every member of the test is private and read: `FIXTURE_PATH` `:128-133`, `UPDATE_FIXTURES_PROPERTY`
`:73,127`, `SONG_TITLE` `:174`, `PART_ELEMENTS` `:145`, `NoteRun` `:186`, `VoltaCase` `:155-168`, each
case method in `voltaCases` (`:188-211`). `XmlFixtures.musicXmlDocument` is a shared helper with other callers
(`ide_find_references XmlFixtures#musicXmlDocument(Song)` — 7 call sites in 5 files). The callers of
`SongMetadataFactory.withTitle` were not queried.
