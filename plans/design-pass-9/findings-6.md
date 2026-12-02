# Design pass 9 — Lyrics: test triage

Paths are under `src/test/java/songscribe/` for tests and `src/main/java/songscribe/` for production. Line numbers are from the tree at `abac1ad8`.

## What it found

### The tests in scope

A test is in scope when it calls a member of one of the fourteen types in `findings-5.md`, or names one as its subject. That gives eleven classes and three helpers:

- `dom/`: `LyricRunTest`, `LyricChainTest`, `LyricPositionTest`, `PairedGraceMelismaLoadTest`, `StaffElementLyricsTest`, `LineDeletionTest` (`lyricCases`, `lineDeletionCases`), `LineTest` (`testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot` alone).
- `io/`: `LegacyLyricsImporterTest`, `musicxml/MusicXmlLyricChainTest`.
- `e2e/`: `LyricEditorAcrossLineBreakTest`.
- Helpers: `dom/LyricNotes`, `dom/SongPlace`, and the private `lyricsOf` and `pairedGrace` in `LineDeletionTest`.

The pass changed these other test classes too, and each belongs to another register row. This step does not triage them:

- `LyricScriptRoundTripTest` and `LegacyLyricScriptTest` test which script a lyric number names (`LyricNumbers`), which is the MusicXML row's.
- `LyricLayoutBuilderTest`, `HorizontalSpacingCalculatorTest`, `InsertionSpacingCalculatorTest`, `LayoutEngineTest` and `VoltaAlignmentFixtureTest` are row 18's.
- `MissingLyricCheckTest` and `LintSongs` are the lint row's.
- `StaffElementRunTest`, `StrandedKeyChangeTest`, `SongLoadTest`, `SaveBlockedByLintTest` and `E2ETest` changed only in names and helpers.

### What a chain-repair test derives from

Step 5 gave no chain repair and no walk a full contract: no caller acts on the rule a repair applies. A test of such a rule is a corpus test, and its Javadoc names the corpus. Three written corpora exist today:

1. **The rules in** `guides/subsystems/lyrics.md`**.** A word and a melisma continue across a line break and never across a repeat; the keys that continue a chain stop at a repeat, and Tab does not; a melisma never stops on a paired grace note, an edit runs it on to the host, and a load ends a stored one on the lyric before the grace note and reports it.
2. `ElementType.interruptsLyricChain`**'s Javadoc** (`dom/ElementType.java`). A rest, a barline, a breath mark or a key change is transparent; a note, a grace note and a repeat interrupt.
3. `examples/Jatra Pathe.mssw` as the pre-2.0 program spelled it, for the legacy importer.

The rules that step 5 removed from the Javadoc are in no corpus now: the grace-pair rules (`syncGraceHostMelisma`, `repairGraceHostMelismas`, `moveHostSyllableToGrace`), and the two stretch rules (`buildBackwardChain`, `markMelismaCarrierRun`). The text is in snapshot `5aa55661`, `dom/LyricRun.java:170–235`.

`EditableRun.deleteRange` is the exception. It still has a full contract, with three lyric `@invariant` clauses, so `LineDeletionTest.lyricCases` derives from a contract. Item 3 is about this.

### A defect: a line that ends in a paired grace note fails to load

`LyricRun`'s class Javadoc states that a paired grace note has its host directly after it. Two readers can make a line that breaks it:

- The legacy reader sets a glissando on any note it reads, a grace note included (`io/StaffElementIO.java:542`). A grace note with a glissando can be a line's last element.
- The MusicXML reader pairs a glissando start and stop over the whole part in document order (`io/musicxml/MeasureMapper.java:1045–1073`), <span id="rd-c2">so a glissando from a line's last element to the next line's first note loads</span>.

No load pass removes a glissando from a grace note with no element after it on its line. `NoteElement.isPairedGraceNote` answers from the note alone. The load then calls `repairGraceHostMelismas` (`dom/PlacedLoad.java:50`), which calls `moveHostSyllablesToGrace` (`dom/LyricRun.java:212`). That reads `getElement(graceIndex + 1)` with no check, so the load stops with an index error.

I did not run this. A legacy fixture with a grace glissando at a line's end confirms it. Whether a SongScribe-authored MusicXML file can hold one depends on whether an earlier version could write one; the editor today cannot make one (step 3).

### Other facts

- **Step 5 item 5, option B, added a check that no caller reaches.** `repairChainsAfterUntrackedInsertion` (`dom/LyricRun.java:100–101`) returns early for an element that does not interrupt lyric chains. Its one caller is `GraceModeManager.enterGraceNotePaired` (`ui/edit/GraceModeManager.java:585`), which inserts a grace note, and a grace note interrupts. Its second settle, for an inserted repeat, has no caller either.
- <span id="rd-c6">**Three ways to read a line's lyrics**</span>**.** `LyricNotes.notation`, `LineDeletionTest.lyricsOf`, and `LyricNotes.syllabicAt` with `LyricNotes.extendAt`. `extendAt` answers in `StoredLyric.Extend`, the MusicXML file value, for a `dom` state. `syllabicAt` runs `SyllabicSequence`, so every test that asserts through it also tests `SyllabicSequence`, which has no test of its own. `LineDeletionTest` also has its own `pairedGrace`, beside `LyricNotes.pairedGrace`.
- <span id="rd-c7">`LyricChainTest.writeCases` **does not test** `write`</span>**.** The successor stores no syllabic, so `write` leaves it as it was. Each row asserts what `SyllabicSequence` derives for the successor.
- **One promise in two classes.** `LyricChainTest.nextSyllableSlotCases` (`AtRepeat.STOP`) and `LyricPositionTest.nextCases` (`AtRepeat.CROSS`) test the same method and share their first row. `previousSyllableSlot(AtRepeat.STOP)` has no row.
- **The insertion tables list their elements by hand.** `LyricRunTest.transparentElements` and `interruptingElements` hold seven of the twenty-one `ElementType` values. `LyricRunTest.distantNeighborCases` and `LineTest.insertedRunCases` test the same rule through `insertRun`, with other arrangements.
- `StaffElement` **holds its lyrics in a** `List` (`dom/StaffElement.java:49`), and `putLyric` keeps one lyric per script by a lookup. No caller relies on the order: `PlacedLoad.lyricsOf` states that `getLyrics` promises none. A map keyed by script would carry the invariant that `StaffElementLyricsTest` checks.
- **Untested promises.** `Fragment.capture`'s Javadoc promises the lyric repair at the fragment's edges (`ui/clipboard/Fragment.java:82–86`), and `FragmentTest` holds no lyric case. `LyricRun.endChainsAtRepeats` is a load repair of file input (`dom/PlacedLoad.java:50`), and no test reaches it. `LyricChain.deleteLyric` changed in step 5 (item 1), and no test covers it. No test round-trips each lyric shape through MusicXML; `MusicXmlLyricChainTest` holds a word and a melisma across a line break only.

## The table

_Corpus_ names one of the three corpora above. A row whose corpus is "none written" waits on item 2.

| Test | Kind | Disposition | Why |
|---|---|---|---|
| `LyricRunTest`: an element that cannot take a syllable leaves a word whole, and leaves a melisma running (two methods) | corpus: `interruptsLyricChain` | rewrite | One table with the two interrupting methods below, and with `distantNeighborCases` and `LineTest.insertedRunCases`: each row is elements, insertion index, inserted run, expected `notation`. Item 5. |
| `LyricRunTest`: an interrupting element breaks the word, and breaks the melisma (two methods) | corpus: `interruptsLyricChain` | rewrite | Into the same table. |
| `LyricRunTest.distantNeighborCases`: an interrupting insertion finds the chain's neighbor past an element with no lyric | corpus: `interruptsLyricChain` | rewrite | Into the same table. |
| `LineTest`: a run that holds one interrupting element breaks the word; a run of only transparent elements leaves it whole | corpus: `interruptsLyricChain` | rewrite | Two rows of the same table. The method goes from `LineTest`. |
| `LyricChainTest`: a paired grace note inserted before a melisma's stop leaves no stop on the grace note | corpus: `interruptsLyricChain`, guide rule on paired grace notes | rewrite | A row of the same table, with the untracked insertion as its insert step. Item 6. |
| `LyricRunTest`: an insertion at a line break breaks a word that crosses it as within a line, and undo restores the word | corpus: guide rule on line breaks | keep | Asserts through `notation` in place of `syllabicAt` (item 4). The undo half checks that the repair on the other line is recorded. |
| `LyricPositionTest.nextCases`, `previousCases`; `LyricChainTest.nextSyllableSlotCases` | corpus: guide rule on the keys and Tab | rewrite | One table in `LyricPositionTest`: direction × `AtRepeat`, with a coverage assertion over both. The `LyricChainTest` method goes. |
| `previousSyllableSlot(AtRepeat.STOP)` crosses a line break and stops at a repeat | corpus: guide rule on the keys and Tab | add | Rows of the table above. |
| `LyricChainTest.coveringOpenerCases`: a span opened on an earlier line covers the notes it reaches, and no note past a repeat | corpus: guide rule on line breaks | keep | `LineInvariants.leadingContinuationColor` and `PlaybackController.linesReached` read the span. |
| `LyricChainTest.writeCases` | — | discard | It tests `SyllabicSequence`, not `write`. The cases go to the row below. |
| `SyllabicSequence` derives each syllable's MusicXML syllabic across a line break, and restarts at a repeat | real algorithm | add | New `SyllabicSequenceTest`. Each row is lines of stored lyrics and the expected syllabic of each syllable. It is the oracle of every test that asserts through `syllabicAt` today. Item 4. |
| `LyricChainTest`: a melisma run on from a line's last note closes on the next line; one from or over a paired grace note stops on the host | corpus: guide rules on line breaks and paired grace notes | rewrite | One table: lines, start, expected `notation` of each line. The `stretch.next()` assertion goes: the e2e test checks where the editor moves. |
| `LyricChainTest`: a melisma extended back from a line's first note runs from the lyric on the line before; one extended back onto a paired grace note stops on its host | corpus: guide rules; none written for what happens to the lyric it extends from | rewrite | One table, as above. Its first row, "a syllable that continued its word ends the word and opens the melisma", has no written corpus. Item 2. |
| `LyricChainTest`: a melisma run on reaches the syllable of a paired grace note that it would replace | corpus: guide rule on paired grace notes | keep | `LyricEditor` reads `ForwardStretch.reached` to find a syllable that blocks the melisma. |
| `PairedGraceMelismaLoadTest.loadCases`: a load ends a melisma that stops on a paired grace note on the lyric before it | corpus: guide rule on paired grace notes | keep | |
| `PairedGraceMelismaLoadTest`: each changed line is reported once | corpus: guide rule on paired grace notes | keep | |
| `PairedGraceMelismaLoadTest`: a second repair changes nothing | — | discard | It calls `endMelismasBeforePairedGraceNotes` a second time, which no caller does. Item 7. |
| `StaffElementLyricsTest`: at most one lyric per script survives `putLyric` and `removeLyricForScript` | invariant spanning several calls | keep, or discard | Discard when a map keyed by script carries the invariant. Item 8. |
| `LineDeletionTest.lyricCases` (13 rows) | real algorithm (`deleteRange`'s full contract) | keep | Asserts through `notation` (item 4). Item 3 decides the Kind. |
| `deleteRange` on a word whose last syllable starts a melisma: deleting the syllable ends the word on the syllable before and takes the carriers; deleting the carriers leaves the word whole | real algorithm (`deleteRange`'s full contract) | add | Two rows of `lyricCases`. Phase 7 of step 4 deleted the only rows that held such a word. |
| `LineDeletionTest.lineDeletionCases`: deleting a line leaves whole words across the gap, and undo restores the line | real algorithm (`Song.deleteLine`, stated through `deleteRange`) | keep | Asserts through `notation`. |
| `LyricChain.deleteLyric`: deleting a syllable that starts a melisma removes its carriers; deleting a paired grace note's syllable removes its host's carrier | none written | add, or none | Agreed in step 5, item 1. Item 2 decides whether a corpus exists for it. |
| The grace-pair rules: an edit of a grace syllable, a removed slide, a load's move of the host's syllable to the grace note | none written | add, or none | `syncGraceHostMelisma`, `normalizeGracePair` and `breakChainAt` have no test. Item 2. |
| `Fragment.capture` ends a word and a melisma that cross the fragment's edge | promise in `Fragment.capture`'s Javadoc | add | Rows in `FragmentTest`. Item 9. |
| A load ends a word and a melisma that run across a repeat, and reports each line | corpus: guide rule on repeats | add | `endChainsAtRepeats` converts file input; a check that file input reaches gets a test. |
| A load of a line that ends in a paired grace note | invariant at the load boundary | add | Item 1. |
| `MusicXmlLyricChainTest`: a word and a melisma across a line break are read back across it | invariant spanning several calls (write, then read) | rewrite | One table with the row below; each row asserts that `notation` of every line is the same after the round trip. |
| Every lyric shape survives a MusicXML write and read: each `SyllableEnd` on a syllable, each `Lyric.Carrier.End` on a carrier | invariant spanning several calls (write, then read) | add | Rows driven from both enums. Item 10. |
| `LegacyLyricsImporterTest`: the Jatra Pathe syllables land where the pre-2.0 program put them | corpus: Jatra Pathe | keep | |
| `LegacyLyricsImporterTest.slotCases`: each token takes the next note | corpus: the pre-2.0 program | keep | Its Javadoc states the corpus, as the Jatra Pathe test's does. |
| `LegacyLyricsImporterTest`: a syllable on the note after a paired grace note is dropped and reported | corpus: the pre-2.0 program, guide rule on paired grace notes | keep | |
| `LyricEditorAcrossLineBreakTest`: the editor's keys cross a line break, with real key events and a real repaint | integration | keep | Its Javadoc names the unit tests where each key's chain lands; it follows the moves above. Asserts through `notation`. |
| `LyricNotes.syllabicAt`, `LyricNotes.extendAt`, `LineDeletionTest.lyricsOf`, `LineDeletionTest.pairedGrace` | — | discard | Item 4. |

## What needs deciding

1. **The load converts a grace note with no host.**
  
  A load pass, before `repairGraceHostMelismas`, removes the glissando from a grace note that is its line's last element, and reports the line under `ChangeHeading.GLISSANDOS_REMOVED`. Then the invariant on `LyricRun` holds after every load, and no lyric code checks for it. The test: a legacy line and a MusicXML line, each ending in a grace note with a glissando, load with the glissando removed and one report entry. A guard in `moveHostSyllablesToGrace` is not the fix: it would check, below the boundary, a condition that the boundary can convert.
  
  **Question:** <span id="rd-c1">remove the glissando, as above</span>, or keep it and drop the grace note's pairing some other way? A glissando to the next line's first note has a meaning in MusicXML, and SongScribe cannot show it.
2. **Where the grace-pair and stretch rules are written.**
  
  The step 5 open question. Five rows depend on it: the backward-stretch row "a syllable that continued its word ends the word and opens the melisma", the `deleteLyric` row, and the grace-pair rows.
  
  - <span id="rd-c3">**A.**</span> Write the rules in `guides/subsystems/lyrics.md`, under _Rules_, from the snapshot text. Each becomes a corpus, and the five rows are corpus tests. A rule in a guide is not a promise on a member: no caller acts on it, the user relies on it.
  - **B.** Write them nowhere. The five rows have no corpus, so they go, and `deleteLyric`, `syncGraceHostMelisma`, `normalizeGracePair` and `breakChainAt` stay untested.
3. <span id="rd-c4">`deleteRange` **and** `insertRun` **disagree**</span>**.**
  
  Step 5 removed `insertRun`'s lyric half because no caller acts on the rule. `deleteRange` keeps three lyric `@invariant` clauses with the same kind of rule. `Song.deleteLine` states its outcome through them.
  
  - **A.** `deleteRange`'s clauses stay. Then a caller relies on them; name it. `LineDeletionTest` derives from a full contract.
  - **B.** They go, as `insertRun`'s did, and `Song.deleteLine`'s outcome sentences go with them. `LineDeletionTest` becomes a corpus test, and its corpus needs a place, as in item 2.
  
  `EditableRun` is row 6's file. Either answer can be done now or carried to row 6.
4. **One reader of a line's lyrics in the tests.**
  
  Every lyric test asserts through `LyricNotes.notation`. `syllabicAt`, `extendAt`, `lyricsOf` and `LineDeletionTest.pairedGrace` go. Then no `dom` test states a `dom` state in a MusicXML file value, and `SyllabicSequence` is tested once, by its own test, not as a side effect of every test that reads a syllabic. No real downside: `notation` shows the stored `SyllableEnd`, and the syllabic is derived from it.
5. **The insertion table covers every** `ElementType`**.**
  
  One row for each value, with the expected `notation` stated by hand, and an assertion that the rows cover `ElementType.values()`. Then a new element type fails the test until someone states whether it interrupts. A hand list of seven values claims the rule for twenty-one.
  
  **Question:** <span id="rd-c8">one row per value</span>, or one row per value for each chain (word and melisma), which doubles it?
6. <span id="rd-c9">**Step 5 item 5, option B, put a check where no caller reaches it.**</span>
  
  - **A.** Keep option B. The table's untracked rows hold only the paired grace note, which is the input the one caller gives; a row with a transparent element tests input that no caller supplies.
  - **B.** Return to option A: the method states the precondition that the inserted element interrupts lyric chains, and the early return goes. The repeat-case settle after the element goes too, because no caller inserts a repeat on this path. No real downside.
7. **A second load of a repaired song.**
  
  The discarded half checked that `endMelismasBeforePairedGraceNotes` changes nothing the second time. The promise behind it is that a song saved after a repair loads with no report. That is a round trip: save, then load, then check that the report holds no `MELISMAS_SHORTENED` entry.
  
  **Question:** <span id="rd-c10">add that round trip to `PairedGraceMelismaLoadTest`, or does no one rely on it?</span>
8. `StaffElement` **holds its lyrics in an** `EnumMap` **keyed by script.**
  
  Then one lyric per script is the type's, `putLyric` has no lookup, and `StaffElementLyricsTest` goes. This is step 3's axis on a type outside this row, so it goes to the record's _Findings raised_ if you do not take it now.
  
  **Question:** <span id="rd-c11">now</span>, or carry it to the row that owns `StaffElement`?
9. <span id="rd-c12">`Fragment.capture`**'s lyric rows**</span>**.**
  
  `Fragment.capture`'s Javadoc states the promise. Rows: a word hyphenated across the head, a word hyphenated across the tail, a melisma that runs in at the head, and a melisma that runs out at the tail, each captured, with the fragment's `notation` asserted.

10. **The lyric round trip is driven from the enums.**

    `MusicXmlLyricChainTest` takes one row per `SyllableEnd` value and one per `Lyric.Carrier.End` value, each with the context it needs to be legal (a carrier after a melisma's syllable), and asserts coverage of both enums. The two line-break rows stay beside them.

## Resolved

- Item 1: a load pass, before `repairGraceHostMelismas`, removes the glissando from a grace note that is its line's last element, and reports the line under `GLISSANDOS_REMOVED`. Tested with a legacy line and a MusicXML line.
- Item 2: A. The grace-pair and stretch rules go in `guides/subsystems/lyrics.md` under *Rules*, from the snapshot text, and the five rows are corpus tests.
- Item 3: B. No production caller of `deleteRange` (`Song`, `Line`, `FragmentPaste`, `PreviewElementInserter`, `ScoreViewController`) reads a lyric after the call. The three lyric `@invariant` clauses and `Song.deleteLine`'s outcome sentences move to the guide's *Rules*, and `LineDeletionTest` names that rule as its corpus. Done now, in row 6's file.
- Item 4: as proposed. `LyricNotes.notation` is the one reader.
- `writeCases`: discarded; `SyllabicSequenceTest` is added.
- Item 5: one row per `ElementType` value, with a coverage assertion.
- Item 6: B. `repairChainsAfterUntrackedInsertion` states the precondition that the inserted element interrupts lyric chains; the early return and the settle after the element go. The untracked rows hold only the paired grace note.
- Item 7: the load report shows in the Messages panel, so the user relies on a repaired song loading clean after a save. A load, save, load round trip replaces the second direct call.
- Item 8: now. `StaffElement` holds its lyrics in an `EnumMap` keyed by script, and `StaffElementLyricsTest` goes.
- Item 9: as proposed.
- Item 10: as proposed.

---
roughdraft: "1.0"
comments:
  rd-c1:
    body: do this
    by: user
    at: "2026-12-02T01:36:44.429Z"
  rd-c2:
    body: remove the glissando and report it
    by: user
    at: "2026-12-02T01:38:59.931Z"
  rd-c3:
    body: this
    by: user
    at: "2026-12-02T02:24:06.597Z"
  rd-c4:
    body: recommend a solution
    by: user
    at: "2026-12-02T02:24:49.933Z"
  rd-c6:
    body: can this be refactored into one way?
    by: user
    at: "2026-12-02T02:30:25.192Z"
  rd-c7:
    body: fix
    by: user
    at: "2026-12-02T02:30:44.995Z"
  rd-c8:
    body: this
    by: user
    at: "2026-12-02T02:32:01.418Z"
  rd-c9:
    body: you decide
    by: user
    at: "2026-12-02T02:32:22.188Z"
  rd-c10:
    body: check yourself
    by: user
    at: "2026-12-02T02:33:18.376Z"
  rd-c11:
    body: now
    by: user
    at: "2026-12-02T02:33:37.646Z"
  rd-c12:
    body: yes
    by: user
    at: "2026-12-02T02:33:56.952Z"
