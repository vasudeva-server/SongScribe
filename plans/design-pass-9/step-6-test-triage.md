# Design pass 9, step 6: test triage

Paths are relative to the repository root. Production code is under `src/main/java/songscribe/`, and tests are under `src/test/java/songscribe/`.

Every phase follows these rules:

- Use the Serena `jet_brains_*` tools for Java exploration, per `.claude/rules/serena.md`. Use `Edit` for every change, so the user sees a diff.
- Do not compile and do not run tests, except in Phase 8.
- Do not commit, stage or stash.
- Before you write or change a Javadoc, read `guides/conventions/contracts.md`. Before you write or change a test, read `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`.
- **Before you write each test method, check whether it will sit beside a method of the same shape** (same method under test, same assertion shape). If it will, both are rows in one `record` case table with `@ParameterizedTest(name = "{0}")` and `@MethodSource`. A row may hold a lambda; only a different assertion shape makes a separate method.
- **Every lyric assertion reads the line through `LyricNotes.notation`** (`dom/LyricNotes.java`): a syllable is its text, followed by `-` when it continues its word, `--` when it continues a compound word, and `_` when it starts a melisma; `~` is a carrier that continues a melisma, `|` is a carrier that stops it, and `""` is no lyric. Never assert through `LyricNotes.syllabicAt`, `LyricNotes.extendAt` or `StoredLyric.Extend`.
- **A test of a lyric-chain rule is a corpus test.** Its class Javadoc names the rule it checks, by the heading or the first words of that rule in `guides/subsystems/lyrics.md` under *Rules*, or `ElementType#interruptsLyricChain`'s Javadoc. It does not restate the rule.
- Name each test for the case it asserts: the condition and the promised outcome.
- Every number in a test is a named constant, except 0, 1 and -1.
- Build songs with `SongFactory.songOfLines` and loaded songs with `SongFactory.loadSong` (`dom/SongFactory.java`). Build elements with `StaffElementFactory` and with `LyricNotes.syllable`, `LyricNotes.carrier` and `LyricNotes.pairedGrace`.

## Status Dashboard

| Phase | Description | Status |
|-------|-------------|--------|
| 1 | [Lyrics keyed by script, and the untracked insertion precondition](#-phase-1-lyrics-keyed-by-script-and-the-untracked-insertion-precondition) | ✅ Complete |
| 2 | [The grace-note glissando load pass](#-phase-2-the-grace-note-glissando-load-pass) | ✅ Complete |
| 3 | [The lyric repair rules in the guide](#-phase-3-the-lyric-repair-rules-in-the-guide) | ✅ Complete |
| 4 | [The insertion table](#-phase-4-the-insertion-table) | ✅ Complete |
| 5 | [The walk and stretch tables](#-phase-5-the-walk-and-stretch-tables) | ✅ Complete |
| 6 | [Deletion, load, round-trip and fragment tests](#-phase-6-deletion-load-round-trip-and-fragment-tests) | ✅ Complete |
| 7 | [Tests of the rules in the guide](#-phase-7-tests-of-the-rules-in-the-guide) | ✅ Complete |
| 8 | [Gate](#-phase-8-gate) | ✅ Complete |

## ✅ Phase 1: Lyrics keyed by script, and the untracked insertion precondition

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — mechanical type change and a Javadoc whose text this phase gives

### Tasks

1. In `dom/StaffElement.java`, change the field `lyrics` (`private final List<Lyric> lyrics = new ArrayList<>()`) to `private final EnumMap<Song.Script, Lyric> lyrics = new EnumMap<>(Song.Script.class)`. Then one lyric per script is a fact of the type.
   - `putLyric(lyric)` becomes `lyrics.put(lyric.script(), lyric)`. Delete the `@invariant` clause from its Javadoc, because the type now carries it. Delete the private lookup `indexOfLyricForScript` when nothing reads it.
   - `getLyricForScript`, `removeLyricForScript`, `getLyrics` and `lyricScripts` read the map. Keep each public signature. Where one returns a `List`, return an unmodifiable list of the map's values, in script order.
   - Find every other member of `StaffElement` that reads or copies `lyrics` (a copy constructor, `clone`, `equals`, `hashCode`) with `jet_brains_find_referencing_symbols` on the field, and update each one.
2. Delete `dom/StaffElementLyricsTest.java`. The type now carries the invariant it checked.
3. In `dom/LyricRun.java`, `repairChainsAfterUntrackedInsertion(int insertedIndex)`:
   - Delete the early return (`if (!interruptsLyricChains(List.of(getElement(insertedIndex)))) { return; }`).
   - Delete the second statement, `settleChainsAcross(insertedIndex + 1, ...)`. Keep `settleChainsAcross(insertedIndex, script -> LyricChain.GapCrossing.BREAKS)`.
   - Replace its Javadoc with: `The element at {@code insertedIndex} is on the run, and it interrupts lyric chains ({@link ElementType#interruptsLyricChain()}).` Its one caller, `EditableRun.repairNeighborsAfterUntrackedInsertion`, which `ui/edit/GraceModeManager.java` calls after it inserts a grace note, meets this.
   - Keep the private helper `interruptsLyricChains`: `repairNeighborsBeforeInsertion` still calls it.
4. Read `EditableRun.repairNeighborsAfterUntrackedInsertion`'s Javadoc. Where it states what happens for an element that does not interrupt, or for a repeat, correct it so it states the same precondition as task 3.

## ✅ Phase 2: The grace-note glissando load pass

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a new load boundary conversion and its contract

### Tasks

1. Read `guides/subsystems/change-report.md` and `guides/conventions/strings.md`.
2. The defect: a loaded line can end in a grace note with a glissando. The legacy reader sets a glissando on any note (`io/StaffElementIO.java:542`). The MusicXML reader pairs a glissando start and stop over the whole part (`io/musicxml/MeasureMapper.java`, `resolveSlides`), so a glissando from a line's last grace note to the next line's first note loads. `NoteElement.isPairedGraceNote` answers from the note alone. `LyricRun`'s class Javadoc states that a paired grace note has its host directly after it, and `LyricRun.moveHostSyllablesToGrace` reads `getElement(graceIndex + 1)` with no check, so `PlacedLoad.repair` fails with an index error on such a line.
3. Write a new package-private load pass, `dom/GraceGlissandoLoadPass.java`, with the shape of `dom/BreathMarkLoadPass.java`: a `final` class, a private constructor, and `static void run(Song song)`. Write its contract first:
   - Class Javadoc: its purpose, one sentence.
   - `run`'s full contract: `@invariant` afterwards every grace note in `song` that has a glissando has an element after it on its line; `@effects` removes the glissando (`NoteElement.removeSlide`) from every grace note that is its line's last element; `@effects` records to the load's report one entry per line it changed, naming that line, in line order, under `ChangeHeading.GLISSANDOS_REMOVED`.
4. Add a factory to `dom/RecordedChange.java`, `public static RecordedChange glissandoRemoved(Line line)`, with the Javadoc "Each line that lost a glissando gets one entry, however many it lost.", with heading `ChangeHeading.GLISSANDOS_REMOVED`, a new string key `report.reason.grace.glissando.host`, and `ChangeLines.on(line)`. Add the key to `src/main/resources/songscribe/strings.properties` beside `report.reason.breath.mark.host`, with the text `A grace note's glissando must lead to a note after it on its line.` Follow `guides/conventions/strings.md` for where the constant comes from; `Strings` is generated into `build/generated-sources/`, which you never edit.
5. Implement `run`. A grace note is `NoteElement` with `getType().isGraceNote()` and `hasGlissando()`. Remove the slide with `removeSlide()` directly: a load runs with mutation tracking suspended, as `BreathMarkLoadPass` does.
6. In `dom/PlacedLoad.java`, `repair()`, call `GraceGlissandoLoadPass.run(song)` as the first statement, before `TerminalLoadPass.run(song)`. Then the terminal stage, which can add a barline after the last line's last element, never gives such a grace note a host. Add one sentence to `repair`'s Javadoc that states this order and its reason: the grace-note repairs after it read the host of every paired grace note.

## ✅ Phase 3: The lyric repair rules in the guide

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — states music-notation rules that the tests derive from

### Tasks

1. Read `guides/conventions/guides.md`, then `guides/subsystems/lyrics.md` and `guides/concepts/lyrics.md`.
2. Add rules to `guides/subsystems/lyrics.md` under *Rules*, in the form the existing rules use. Each rule states what the song does, for the user, not which method does it. The sources are below; read each one in full, and state the rule each one holds. Do not copy a method name into the guide.
   - **Grace-note pairs.** `git show 5aa55661:src/main/java/songscribe/dom/LyricRun.java`, the Javadoc of `syncGraceHostMelisma` and `repairGraceHostMelismas` (lines 170–227). `git show 5aa55661:src/main/java/songscribe/dom/LyricChain.java`, the Javadoc of `moveHostSyllableToGrace`. The rules: a paired grace note and its host hold one syllable, the grace note's; a word-final syllable on the grace note sustains a melisma that stops on the host; a syllable that continues its word leaves the host empty; a melisma that only passes through the pair is left as it is; when a grace note stops being paired, its melisma to the former host goes, and its syllable ends its word; a load moves a host's syllable onto an empty grace note, and when both hold one, the grace note's stays.
   - **Extending a melisma.** In the same `LyricChain.java` snapshot, the Javadoc of `buildBackwardChain` and `markMelismaCarrierRun`. The rules: extending a melisma back onto the lyric before it ends that syllable's word and starts the melisma there, or continues a melisma whose carrier stopped there; running a melisma on stops at the next note that can take a syllable.
   - **Deleting.** The three lyric `@invariant` clauses of `EditableRun.deleteRange` (`dom/EditableRun.java`), and the outcome sentences of `Song.deleteLine` (`dom/Song.java`): a word that lost syllables closes up around the gap; a melisma that lost its syllable loses its carriers, and one that lost only notes under it closes on the last note left under it, or becomes an ordinary syllable when none is left; a deleted element with no lyric changes no lyric; a deleted line is a gap like any other.
   - **Deleting a lyric.** Deleting a syllable that starts a melisma removes its carriers. Deleting a paired grace note's syllable removes the carrier on its host.
3. In `dom/EditableRun.java`, `deleteRange`: delete the three lyric `@invariant` clauses and every sentence of the description that states a lyric outcome. Keep the glissando `@invariant`, the preconditions, and the paragraphs about the widened range, the order of several ranges and the key sweep. Change the `@effects` clause so it names only the elements removed and the glissando repair.
4. In `dom/Song.java`, `deleteLine`: delete the paragraph that states the outcome for words and melismas. Keep the key-sweep paragraph and the bracket obligation.

## ✅ Phase 4: The insertion table

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — test rewrite whose cases this phase states

### Tasks

1. Rewrite `dom/LyricRunTest.java` as one insertion table. Its class Javadoc names the corpus: `ElementType#interruptsLyricChain`'s Javadoc, and the rule on line breaks in `guides/subsystems/lyrics.md`.
2. The table, `insertionCases`: each row is a description, the line's elements, an insert step (a lambda that takes the song and its one line, and inserts), and the line's expected `notation`. Every row builds a one-line song with `songOfLines(elements)`, because the untracked row needs a song for its brackets.
   - **One row for each `ElementType` value.** The line holds `syllable("hal", SyllableEnd.CONTINUES)` and `syllable("le", SyllableEnd.WORD_END)`, and the step inserts one element of that type between them with `line.insertRun(1, List.of(element))`. The expected notation is written by hand in each row, never derived from `interruptsLyricChain`: a transparent type (a rest, a barline, a breath mark, a key change) gives `"hal-", "", "le"`; a note, a grace note or a repeat gives `"hal", "", "le"`.
   - Add a test that asserts the `ElementType` rows cover `ElementType.values()` exactly. Where `insertRun` cannot take a type between two notes, the row holds the context that makes it legal, such as a barline before a key change. A type that no context makes legal is excluded by a named constant set, and the coverage test's Javadoc states why each is excluded.
   - **Melisma rows:** a rest inserted between `syllable("hal", SyllableEnd.MELISMA)` and `carrier(Lyric.Carrier.End.STOPS)` gives `"hal_", "", "|"`; a note gives `"hal", "", ""`.
   - **The rows of `distantNeighborCases`**, with their expected `notation`: the word ends on a syllable that stands past a barline before the insertion; a new word starts on a syllable that stands past a rest after the insertion; the melisma breaks past a rest on either side of the insertion.
   - **The two rows of `LineTest.insertedRunCases`** (`dom/LineTest.java`): a run that mixes a barline with a note breaks the word; a run of a barline and a key change leaves it whole. The line holds `syllable(SYLLABLE, SyllableEnd.CONTINUES)` twice.
   - **The untracked insertion row**, from `LyricChainTest.testAPairedGraceNoteInsertedBeforeAMelismasStopLeavesNoStopOnTheGraceNote` (`dom/LyricChainTest.java`): the line holds `syllable("la", MELISMA)`, `carrier(STOPS)`, `crotchet()`, inside a song from `songOfLines`; the step adds `pairedGrace(null)` at 1 under `song.withoutMutationTracking`, then calls `line.repairNeighborsAfterUntrackedInsertion(1)` under `song.withModification`. Expected: `"la", "", "", ""`. This path is called only with a paired grace note, so it has no row with another element.
3. Keep `testAnInsertionAtALineBreakBreaksAWordCrossingItAsWithinALineAndUndoRestoresTheWord` and its `LineBreakGap` enum, and assert each line through `notation` in place of `syllabicAt`: after an interrupting element the first line's syllable reads `"hal"`, after a transparent one `"hal-"`; after undo, `"hal-"` on the first line and `"le"` on the second.
4. Delete from `LyricRunTest` the four methods `testAnElementThatCanTakeNoSyllable…` and `testAnInterruptingElementBreaks…`, `testAnInterruptingInsertionFindsAChainsNeighborPastAnElementHoldingNoLyric`, and every record, constant and source method that nothing reads afterwards.
5. Delete from `LineTest` the method `testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot`, `insertedRunCases`, `InsertedRunCase`, and each constant and import that nothing reads afterwards.
6. Delete from `LyricChainTest` the method `testAPairedGraceNoteInsertedBeforeAMelismasStopLeavesNoStopOnTheGraceNote`.

## ✅ Phase 5: The walk and stretch tables

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — test merge whose cases this phase states

### Tasks

1. In `dom/LyricPositionTest.java`, make one table for `LyricPosition.nextSyllableSlot` and `previousSyllableSlot`. Add a test-local enum, `Direction { NEXT, PREVIOUS }`, whose constants call the two methods. Each row holds a description, the lines, the start (`SongPlace`), the `Direction`, the `AtRepeat`, and the expected place or `null`. Add a test that asserts the rows hold every pair of `Direction.values()` × `AtRepeat.values()`.
   - The rows: the existing `nextCases` and `previousCases` (both `AtRepeat.CROSS`); the rows of `LyricChainTest.nextSyllableSlotCases` (`AtRepeat.STOP`): it crosses the line break past a rest, a repeat that opens the next line ends it, a repeat that closes the line ends it, the end of the song ends it.
   - **Add the `PREVIOUS` × `STOP` rows**: it crosses the line break past a rest; a repeat that closes the line before ends it; a repeat that opens its own line ends it; the start of the song ends it.
   - The class Javadoc names the corpus: the rule in `guides/subsystems/lyrics.md` that the keys that continue a chain stop at a repeat, and Tab does not.
2. In `dom/LyricChainTest.java`:
   - Delete `nextSyllableSlotCases`, `testTheNextSyllableSlotCrossesALineBreakAndStopsAtARepeat`, `writeCases`, `WriteCase`, and `testAWrittenSyllableSetsTheNextSyllableOnTheNextLineToContinueOrBeginAWord`. `writeCases` asserted what `SyllabicSequence` derives, not what `write` stores; Phase 6 adds `SyllabicSequenceTest`.
   - **One forward table.** Merge `testAMelismaFromALinesLastNoteClosesOnTheNextLine` into `forwardStretchCases` and `testAMelismaRunOnNeverStopsOnAPairedGraceNote`. Each row holds the lines, the start, and the expected `notation(song)` (every line). The row from the merged test: lines `[syllable("la", MELISMA)]`, `[crotchet()]`, start at the first note, expected `["la_"]`, `["|"]`. Drop its `stretch.next()` assertion.
   - **One backward table.** Merge `testAMelismaExtendedBackOntoAPairedGraceNoteStopsOnItsHost` into `backwardCases` and `testAMelismaExtendedBackFromALinesFirstNoteRunsFromTheLyricOnTheLineBefore`. Each row holds the lines, the place the melisma extends back from, and the expected `notation(song)`. The existing rows give: `["la_"]`, `["|"]` for a syllable that continued its word; `["la_", "~"]`, `["|"]` for a carrier that closed a melisma; `["la_", "~", "|"]` for the paired grace note row.
   - Keep `coveringOpenerCases` and `testAMelismaRunOnReachesTheSyllableOfAPairedGraceNoteItWouldReplace` unchanged.
   - Rewrite the class Javadoc: name the corpus, the rules in `guides/subsystems/lyrics.md` on line breaks, repeats, paired grace notes and extending a melisma. Delete the helpers and records that nothing reads afterwards.

## ✅ Phase 6: Deletion, load, round-trip and fragment tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — tests whose cases this phase states

### Tasks

1. **`dom/LineDeletionTest.java`.**
   - Change `lyricCases` and `lineDeletionCases` to expect `notation` strings, and assert through `LyricNotes.notation(line)` and `LyricNotes.notation(song)`. Delete the private `lyricsOf`, `lyricsOfEveryLine` and `pairedGrace`, and use `LyricNotes.pairedGrace`.
   - Add two rows to `lyricCases`, for a word whose last syllable starts a melisma: `syllable("hel", CONTINUES)`, `syllable("lo", MELISMA)`, `carrier(STOPS)`. Deleting element 1 gives `"hel", ""`. Deleting element 2 gives `"hel-", "lo"`.
   - The class Javadoc of the lyric tests names the corpus: the rule on deleting in `guides/subsystems/lyrics.md`.
2. **`dom/SyllabicSequenceTest.java`** (new). `SyllabicSequence.advance` derives each syllable's MusicXML syllabic (`begin`, `middle`, `end`, `single`) from the stored `SyllableEnd` values in song order. Each row holds the lines and the expected `Syllabic` of each element (`null` where the element holds no syllable), read by calling `advance` once for every element of every line in order. Rows:
   - a word-final syllable alone is `SINGLE`;
   - two syllables of one word are `BEGIN`, `END`; three are `BEGIN`, `MIDDLE`, `END`;
   - a compound word (`CONTINUES_COMPOUND`) reads as one word: `BEGIN`, `END`;
   - a melisma's syllable is `SINGLE`, and its carriers have no syllabic;
   - a word across a line break is `BEGIN` on the first line and `END` on the next;
   - a syllable after a repeat is `SINGLE` when it ends its word;
   - a rest, a barline or a breath mark inside a word leaves it one word;
   - two scripts on the same notes are derived each on its own: a `LATIN` word and a `BENGALI` single syllable on the same two notes.
   Its class Javadoc names the corpus: the MusicXML `<syllabic>` values, and the line-break and repeat rule in `guides/subsystems/lyrics.md`.
3. **`dom/LyricNotes.java`.** Delete `syllabicAt` (both overloads and the private one), `extendAt` and `endAt` when nothing reads them. Add `notation(List<? extends StaffElement> elements)` when task 6 needs it, and make `notation(Line)` call it.
4. **`io/musicxml/MusicXmlLyricChainTest.java`.** One table: each row is lines, and the test asserts that `notation(read)` equals `notation(song)` after `MusicXmlRoundTripSupport.roundTrip(song)`. Rows: the existing word and melisma across a line break; one row for each `SyllableEnd` value on a syllable (`MELISMA` followed by a `STOPS` carrier, `CONTINUES` and `CONTINUES_COMPOUND` followed by a word-final syllable); one row for each `Lyric.Carrier.End` value (`CONTINUES` followed by `STOPS`, after a melisma's syllable). Add a test that asserts the rows cover `SyllableEnd.values()` and `Lyric.Carrier.End.values()`.
5. **A repaired song loads clean after a save.** Add a test where `MusicXmlRoundTripSupport` is reachable (in `io/musicxml/`): load a song whose stored melisma stops on a paired grace note (the first row of `dom/PairedGraceMelismaLoadTest.loadCases`), write it with `writeToString`, read it with `parseResult`, and assert that the second report holds no `ChangeHeading.MELISMAS_SHORTENED` entry. Then delete the second half of `PairedGraceMelismaLoadTest.testEachChangedLineIsReportedOnceAndASecondRepairChangesNothing` (the direct call to `endMelismasBeforePairedGraceNotes`), and rename the method for the case that stays: each changed line is reported once.
6. **`ui/clipboard/FragmentTest.java`.** Add one table for the lyric repair that `Fragment.capture`'s Javadoc promises: a word hyphenated across the boundary ends at the boundary, and a melisma that crosses it is closed or dropped. Rows, each a line, a range, and the fragment's expected `notation`:
   - a word hyphenated across the tail: the last captured syllable ends its word;
   - a word hyphenated across the head: the first captured syllable reads as a word of its own;
   - a melisma that runs out at the tail closes on the last captured lyric;
   - a melisma that runs in at the head loses its carriers.
   Read `FragmentTest` first for how it builds a line and reads a fragment's elements.
7. **A load ends a word and a melisma that cross a repeat.** Add a new class, `dom/RepeatLyricLoadTest.java`, with the shape of `dom/PairedGraceMelismaLoadTest.java`: rows of one loaded line and its expected `notation`, and a test that each changed line is reported once under `ChangeHeading.LYRIC_CHAINS_ENDED`. Rows: `syllable("a", CONTINUES)`, `repeatRight()`, `syllable("b", WORD_END)` gives `"a"`, `""`, `"b"`; `syllable("a", MELISMA)`, `repeatRight()`, `carrier(STOPS)` gives `"a"`, `""`, `""`. Each loaded line ends in the song's terminal barline, which adds `""` at the end. Corpus: the repeat rule in `guides/subsystems/lyrics.md`.
8. **`io/LegacyLyricsImporterTest.java`.** Give `testEachTokenTakesTheNextNote` a Javadoc that names its corpus: the pre-2.0 program's spelling of a `<lyrics>` blob, the same corpus `testJatraPatheSyllablesLandWhereThePreTwoProgramPutThem` names.
9. **`e2e/LyricEditorAcrossLineBreakTest.java`.** Replace `extendOn` and each `StoredLyric.Extend` assertion with an assertion on `LyricNotes.notation` of the line: `_` on the first line's last syllable, `|` on the third line's first note. In the class Javadoc, the sentence that names where each key's chain is unit-tested names `LyricChainTest` and `LyricPositionTest`; keep it true to the tree.

## ✅ Phase 7: Tests of the rules in the guide

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the expected values derive from music-notation rules

### Tasks

1. Read *Rules* in `guides/subsystems/lyrics.md`. Each test below derives its expected `notation` from the rule it names, not from the method body. Where the rule does not settle a case, stop and report it; do not write the case.
2. **Deleting a lyric**, in `dom/LyricChainTest.java`: one table over `LyricChain.deleteLyric(index)`, called under `song.withModification`. Rows: deleting a syllable that starts a melisma removes its carriers; deleting a paired grace note's word-final syllable removes the carrier on its host; deleting a syllable in the middle of a word leaves the word whole across the empty note, as the rule on deleting states.
3. **Grace-note pairs**, in a new `dom/GracePairLyricsTest.java`, from the rule on grace-note pairs:
   - Writing a word-final syllable on a paired grace note (`LyricChain.write` with `LyricWrite.syllable`) sustains a melisma that stops on the host; writing one that continues its word leaves the host empty.
   - Removing the slide from a paired grace note (`NoteElement.removeSlide` under `modifyElement`, then `LyricRun.syncGraceHostMelisma(graceIndex)`) removes its melisma to the former host, and its syllable ends its word.
   - A load moves a host's syllable onto an empty paired grace note, and keeps the grace note's when both hold one (`SongFactory.loadSong`).
   Use one table where rows share an assertion shape.
4. **A loaded line that ends in a grace note with a glissando**, from `GraceGlissandoLoadPass.run`'s contract (`dom/GraceGlissandoLoadPass.java`):
   - Through the dom load (`SongFactory.loadSong`): a line whose last element is `pairedGrace(...)` loads with no glissando on it, and the report holds one `ChangeHeading.GLISSANDOS_REMOVED` entry for that line. A grace note with an element after it keeps its glissando.
   - Through each reader: a MusicXML document whose glissando runs from a grace note at a line's end to the next line's first note (build it with `MusicXmlRoundTripSupport.scoreWithMeasureBody` and a `<print new-system="yes"/>`, as `io/musicxml/LyricScriptRoundTripTest.java` does), and a legacy `.mssw` document whose line ends in a `GRACE_QUAVER` note with a `<glissando>` child (built as `io/LegacyLyricScriptTest.java` builds its document). Each loads, and the report holds the entry.

## ✅ Phase 8: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — runs the project's commands and reports

### Tasks

1. Run `./scripts/compile.sh --test`. It must report SUCCESS. Fix each error in the file that holds it.
2. Run `./scripts/test.sh LyricRunTest LyricChainTest LyricPositionTest LineTest LineDeletionTest PairedGraceMelismaLoadTest RepeatLyricLoadTest SyllabicSequenceTest GracePairLyricsTest GraceGlissandoLoadPassTest GraceGlissandoReadTest MusicXmlLyricChainTest LegacyLyricsImporterTest FragmentTest SongLoadTest LyricScriptRoundTripTest LegacyLyricScriptTest`, plus each test class that names `GraceGlissandoLoadPass`, `StaffElement.putLyric` or `EditableRun.deleteRange` (find them with `jet_brains_find_referencing_symbols`). It must report every test green. Read each failure, and fix the cause; never assume a failure is older than this plan.
3. Ask the user before you run `./scripts/test.sh e2e LyricEditorAcrossLineBreakTest`. Run it only on the user's yes.
