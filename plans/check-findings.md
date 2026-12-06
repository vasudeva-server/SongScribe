# Check Findings — branch `design-pass-9` against `develop`

Scope: the 10 commits on `design-pass-9` since `develop`. The lyric design pass is most
of it: lyric words and melismas now cross line breaks, illegal lyric states are
unrepresentable, and lyric operations live on `LyricChain`, `LyricPosition` and
`LyricRun`.

---

## Design findings

### Finding 6 — "No chain crosses a repeat" is guarded in four places, and the tests build a state the song never holds

**Where.** The rule is made true by the load pass (`endChainsAtRepeats`), the edit repairs and
paste. It is then checked again in `LyricChain` walks (`AtRepeat`), `SyllabicSequence` and
`MissingLyricCheck`. The tests for those checks: `SyllabicSequenceTest.java:102–105` and
`MissingLyricCheckTest.java:152–172`.

**What the code does now.** Each consumer stops its own walk at a repeat. Each test of that stop
builds a song where a word or melisma runs into a repeat, which the load and the edits never
produce.

**What is wrong.** Either the song holds the rule, and the consumer checks and their tests guard
against nothing; or some path can produce such a chain, and then the rule needs one statement in
one place that can be checked.

**What I found.** Every load goes through `SongLoad.run`, which runs `PlacedLoad.repair` and so
`endChainsAtRepeats`. Insertion, deletion, paste and line deletion settle the chains, and a
replacement in place ends the chains at a new repeat (`LyricRun.repairChainsAfterReplacement`). So
every path into the song holds the rule.

**Corrected design.** State the rule once as an invariant of the song's lyric chains,
remove the repeat checks from `SyllabicSequence` and `MissingLyricCheck`, and delete
the two tests (Finding 23). `LyricChain` keeps `AtRepeat`, because its walks must stop where a
chain ends.

**Decided (approved):** state the rule once.

Confidence: medium that no other path puts a chain across a repeat.

### Finding 7 — A `Lyric` holds its script, which the element also holds as the map key

**Where.** `dom/Lyric.java` (`script()` on the interface and both records),
`StaffElement.putLyric`, and `dom/LyricWrite.java`.

**What the code does now.** `StaffElement` stores its lyrics in a map from script to lyric, and
each `Lyric` also stores its own script. A separate type, `LyricWrite`, means "a lyric without
its script, or an erase". `LyricChain.write` turns it into a `Lyric` by adding the chain's
script.

**What is wrong.** The key and the field cannot disagree today, because only `putLyric` writes
the map. But the same concept has two shapes, and every writer must choose one. `LyricWrite`'s
`Syllable` and `Carrier` are `Lyric`'s `Syllable` and `Carrier` without one field.

**Corrected design.** Remove `script` from `Lyric`, and show an element's lyrics as a view keyed
by script. A write is then a `Lyric`, or an erase of a script. `LyricWrite.Syllable` and
`LyricWrite.Carrier` go away. The rule that blank text erases stays in `SyllableText.of`, which
already returns null for it.

**What the change touches.** `Lyric`, `LyricWrite`, `StaffElement`, `LyricChain`, and the
production readers of `Lyric.script()` outside the model: `LyricBuilder`,
`LyricEditFitCalculator`, `scriptsWithWordEndIn` and `SyllabicSequence`.

**Decided (approved):** remove `script` from `Lyric`. The script stays the key of each note's lyric
map, so each script keeps its own syllables and chains.

Confidence: medium-low.

---

## Contract findings

### Finding 8 — The lyrics guide states promises of single methods, and no Javadoc states them

This needs your confirmation for the musical clauses before any Javadoc is written.

**Where.** `guides/subsystems/lyrics.md`, the Rules list, against the methods that keep the rules.

**What the code does now.** The guide states behavior such as:

- "Close a word up around deleted elements: one that lost its end ends on the syllable before the
  gap, one that lost its beginning begins on the syllable after it…"
- "When deleted elements take a melisma's syllable, remove its carriers; when they take only
  notes under it, close it on the last note left."
- "Never stop a melisma on a paired grace note: an edit runs it on to the host, and a load ends
  a stored one on the lyric before the grace note and reports it."
- "When a grace note stops being paired, remove its melisma to the former host and end its
  syllable's word."

The methods that keep these promises say almost none of them:

- `EditableRun.deleteRange` states only the glissando result. Nothing in Javadoc says what a
  deletion does to a word or a melisma.
- `LyricChain.syncGraceHostMelisma`, `dissolvePair`, `establishPairMelisma`,
  `endMelismaBeforeGrace` and `LyricPosition.melismaStop` have no Javadoc. `melismaStop` keeps
  the rule "never stop a melisma on a paired grace note".

**What is wrong.** A caller of `deleteRange` cannot learn what happens to a hyphenated word whose
middle is deleted without the guide. Nothing links the guide to the code, so a change to a method
leaves the guide sentence wrong with no warning. The project rules say a guide states no
behavior of one member.

**What to do.**

1. Write a full contract for `EditableRun.deleteRange`.
2. Write a domain clause for `melismaStop`, `LyricChain.syncGraceHostMelisma`, `repairGraceHostMelismas`
   and `dissolvePair`.
3. Delete each moved rule from the guide. The guide keeps only the rules that no single type can
   keep: one script at a time, chains cross lines but not repeats, the repairs live on
   `LyricChain`, and every edit of a single lyric goes through `LyricChain.commit`.

I will write each clause from the guide's current words and show you the musical ones before they
go in. The clauses describe word carriers.

Confidence: high that the promises have no Javadoc. Medium on which methods carry a full contract.

### Finding 9 — `closeMelismaAt` decides "nothing changed" by object identity

**Where.** `dom/LyricChain.java`, `closeMelismaAt`, against `Lyric.withMelismaClosed` and
`Lyric.Syllable.withEnd`.

**What the code does now.** `closeMelismaAt` asks the lyric for its closed form, and writes it
only when `closed != lyric`. That works because `withMelismaClosed` returns the same object when
nothing changes. `LyricChain.write` makes the same test with `equals`.

**What is wrong.** Nothing tells a person who edits `Lyric` that the same object must come back.
If `withMelismaClosed` built a new record every time, every melisma close would write the element,
which costs two element copies and an undo entry. The two sibling checks in one class also
disagree in form.

**What to do.** Compare with `equals` in `closeMelismaAt`, as `write` does. Records already have
`equals`, so `Lyric` then needs no promise about returning the same object.

Confidence: high.

### Finding 11 — `EditableRun.insertRun` and `deleteRange` hold clauses of the wrong kind

**Where.** `dom/EditableRun.java`, the Javadoc of `insertRun` and `deleteRange`.

**What the code does now and what is wrong.**

- `insertRun` has `@invariant index satisfies canInsertElementAt…`. That is a requirement on the
  argument, not a property that stays true. It belongs in `@param index` as a precondition.
- `insertRun` has a bold paragraph that says the method "is the whole of a multi-element
  insertion, and it exists so that no caller assembles one out of parts". Half of it is a reason
  for the design. The part a caller needs is what breaks if a caller builds an insertion from
  parts.
- `deleteRange` says the range is the one `effectiveRange` widened. That describes how another
  method makes the argument. The caller already has the range.
- `deleteRange` points at `deleteRanges` for several ranges. That is a precondition of order that
  a caller must meet, so it must say so as a precondition, or go.
- `deleteRange` does not state its lyric repair. Finding 8 covers that.

**What to do.** Move the `@invariant` into `@param index`. Cut the paragraph to the fact a caller
needs. Delete the `effectiveRange` sentence. State the order rule as a precondition.

Confidence: high on the `@invariant`. Medium on the others.

### Finding 12 — `repairNeighborsAfterInsertion` names a lyric repair that it does not do

**Where.** `dom/EditableRun.java`, `repairNeighborsAfterInsertion`, beside
`LyricRun.repairNeighborsBeforeInsertion`.

**What the code does now.** `repairNeighborsAfterInsertion` removes the glissando into the first
inserted element, and nothing else. `repairNeighborsBeforeInsertion` does only the lyric repair.

**What is wrong.** A reader sees "before insertion" and "after insertion" and expects a symmetric
pair. One repairs only lyrics and the other only glissandos. A person who adds a repair does not
know which method to extend.

**What to do.** Rename `repairNeighborsAfterInsertion` to `removeGlissandoIntoInserted`, and
`repairNeighborsBeforeInsertion` to `settleLyricChainsBeforeInsertion`. The rename tool updates the
call sites.

Confidence: high that the names mislead. The new names are a proposal.

### Finding 13 — `LyricPosition` states no precondition and no lifetime

**Where.** `dom/LyricPosition.java`, the record and `at`.

**What the code does now.** The constructor calls `run.indexOf(element)` and ignores the result, so
that an element that is not on the run throws. The class Javadoc says that edits to other elements
do not move a position.

**What is wrong.**

- Nothing states that the element must be on the run. `LyricRun.indexOf` only promises a result when
  the element is on the run, so the check in the constructor relies on behavior that `indexOf` does
  not promise.
- Nothing says what happens to a position when its own element leaves the run. `index()` then
  throws.
- `at` does not state its index range, `0 <= index < run.elementCount()`.

**What to do.** State on the record that the element is on the run, and that a position is valid
until its element leaves the run. State the range on `at`. Then delete the ignored `indexOf` call:
the project rule is that interior code does not guard a stated precondition.

Confidence: medium-high.

### Finding 14 — `SyllableText.of` does not say what it does to the text

**Where.** `dom/SyllableText.java`, `of`.

**What the code does now.** It runs the text through `StringUtils.processText(raw, ShortA.STRIP)`,
and returns null when the result is blank. The Javadoc says "cleaned, non-blank text".

**What is wrong.** `value()` can differ from the text the user typed, and the caller cannot tell
how: trimmed, inner spaces joined, a short-a mark removed. The lyric editor compares stored text with
typed text, so the difference matters.

**What to do.** State in one sentence what the cleaning changes.

Confidence: medium.

### Finding 15 — `SyllabicSequence` does not say that one instance walks one song once

**Where.** `dom/SyllabicSequence.java`, the class Javadoc.

**What the code does now.** The object remembers the end of the last syllable for each script, and
takes one element at a time. `advance` says it must be called once for every element of every line,
in order.

**What is wrong.** The class does not say that one instance is one walk through one song, and that it
cannot be reset. A caller that reuses an instance for a second song, or skips elements without
lyrics, gets wrong `begin` and `end` values, and nothing fails.

**What to do.** Add that fact to the class Javadoc.

Confidence: medium.

### Finding 16 — Three private Javadocs describe the code and not a reason

**Where.** `LyricRun.settleChainsAcross` ("Every script is settled, not only those…"),
`LyricChain.removeLyric` ("Stronger than closing a lyric's melisma…") and `LyricChain.trace` (why it
is gated).

**What is wrong.** Each describes other code or the route the method takes. A reader of the code
loses no fact without it.

**What to do.** Delete each, or cut it to the reason that stops a reader from a wrong "fix".

Confidence: medium.

---

## Correctness & Efficiency

### Finding 17 — The legacy tokenizer no longer splits on `=` or a tab

**Where.** `io/LegacyLyricsImporter.java`, `importLine`.

**What the code does now.** A token ends only at a space, a hyphen, an underscore or a line end. The
importer before this branch also treated `=` as a compound-word join and a tab as a space.

**Resolved: not a defect.** The pre-2.0 program splits a lyric line in
`SongScribe-old/.../ui/MusicSheet.java` (about line 1307). It ends a token only at a line end, a
space, a hyphen or an underscore. It does not split on `=` or a tab. The new tokenizer matches it.
No change.

### Finding 19 — Small costs that the cross-line walks add

- `StaffElement.getLyrics()` and `lyricScripts()` build a new copy of the map on each call. The load
  repairs call them once per element per line, four times per load.
- `LyricPosition.next()` and `previous()` call `Song.indexOfLine`, a linear scan of the lines, at each
  line boundary. A walk through the whole song, as in `MissingLyricCheck`, costs a number of steps
  near the square of the line count.

Nothing breaks. The costs are small at today's song sizes.

**What to do.** Return a read-only view from `getLyrics()` and `lyricScripts()`. Give `LyricPosition`
the line index when it crosses a line, so that it does not scan.

Confidence: high on the facts. Low on their effect.

---

## Test Conformance

### Tests that pass while the code could be broken

#### Finding 20 — The line-break insertion test samples 7 of the 19 element types

**Where.** `LyricRunTest.java:288–358`, the test that inserts an element at a line break that a word
crosses, then undoes it.

**What the test does now.** It builds its rows from two hand-written lists: three element types that
interrupt a chain and four that do not.

**What is wrong.** The rule is "an insertion at a line break acts as it does inside a line", for every
element type. The test beside it, inside a line, checks its table against `ElementType.values()`. This
one does not. If a new type is added, or `interruptsLyricChain` changes for one of the 12 types it
skips, this test stays green.

**What to do.** Reuse the rows of `elementTypeRows()`, run each at both sides of the line break, and
keep the check that ties the table to the enum.

Confidence: high.

#### Finding 22 — "A commit that changes nothing records no undo step" uses one example and can pass with no recording at all

**Where.** `LyricChainTest.testAWriteOfTheLyricAlreadyStoredRecordsNoChange`.

**What the test does now.** It commits one word-final syllable with the same content, and checks that
every recorded batch is empty.

**What is wrong.** The check is "all batches are empty". It also passes if the recorder records nothing
at all, for example if it is not attached. The rule also covers an erase on an empty note and an
unchanged carrier, melisma start or hyphenated syllable, and the test has only one case.

**What to do.** Make a small table of writes that change nothing (a syllable, a carrier, an erase on an
empty note). Add one first row with a write that does change the lyric, and check that it records a
batch.

Confidence: high.

### Tests that assert nothing the contract promises

#### Finding 23 — Two tests check a chain that runs into a repeat, which the song never holds

**Where.** `SyllabicSequenceTest.java:102–105` ("a syllable after a repeat is single"),
`MissingLyricCheckTest.java:152–172` (a word and a melisma that stop at a repeat).

**What is wrong.** Each builds a word or melisma that runs into a repeat. The load, the edits and paste
never produce that. `SyllabicSequence`'s contract says nothing about repeats. Nothing breaks today, but
each test keeps a check alive that guards against nothing.

**Decided: follows the approved Finding 6.** Delete the two tests with the checks.

Confidence: medium.

#### Finding 24 — A spacing test copies the centering arithmetic, and its rows depend on a font

**Where.** `HorizontalSpacingCalculatorTest.java`, about line 196.

**What the test does now.** It computes the left edge of a syllable as
`anchor + noteheadWidth/2 - syllableWidth/2`.

**What is wrong.** That is the implementation's arithmetic. The contract of `calculateAnchorXSs`
promises that a first syllable stays `FIRST_SYLLABLE_CLEARANCE_SS` clear of the header, and that the
first-note gap ends at the leftmost ink. It does not promise that a syllable is centered. A legitimate
change in alignment that keeps the clearance would fail this test. Also, whether the syllable decides
the gap in each row depends on the real width of "na" in the AWT sans-serif font. Only a comment
records that.

**What to do.** Read the position of the syllable from the layout result. Choose syllable widths that
are clearly wider or narrower than the accidental, so that the font does not decide the row.

Confidence: medium.

#### Finding 25 — The legacy importer test checks the output of a load pass

**Where.** `LegacyLyricsImporterTest.java:141–163`.

**What the test does now.** It runs the importer through a full load and checks the lyrics `a_ | c ""`.

**What is wrong.** The `a_ |` comes from the grace-note load pass, not from the importer. The
importer's contract about this case says only that it reports a dropped syllable on the line of
the syllable. A comment in the test says the same.

**What to do.** Check only the report entry here. The lyric result belongs in the load tests, where
`PairedGraceMelismaLoadTest` already covers it.

Confidence: medium.

#### Finding 26 — The Jatra Pathe fixture is a second copy of an example file

**Where.** `src/test/resources/fixtures/jatra-pathe.mssw`.

**What is wrong.** It is byte-for-byte the same as `examples/Jatra Pathe.mssw`, and the test Javadoc
names the example file as the corpus. The two copies can drift. The expected tokens come from the
pre-2.0 program, so the test is a valid corpus test.

**What to do.** Load the example file, or keep only the fixture and name it in the Javadoc.

Confidence: high.

#### Finding 27 — The e2e test repeats the unit cases of where each key lands

**Where.** `LyricEditorAcrossLineBreakTest.java:70–114`.

**What the test does now.** It checks where Tab, Shift-Tab, `_` and `-` land across a line break. Its own
Javadoc says each landing is unit-tested in `LyricChainTest` and `LyricPositionTest`.

**What is wrong.** The testing guide says an e2e test proves one wiring path, not each case. The wiring
only this test proves is the real key event, the editor opening on the right element, and the new layout
of the line. The name `testTheEditorsKeysCrossALineBreak` names no result.

**What to do.** Keep one key path that crosses a line break and checks that the editor opens on the
element in the next line. Name it for that result.

Confidence: medium.

### Promised cases with no test

#### Finding 28 — The syllabic of a syllable is sampled, not enumerated

**Where.** `SyllabicSequenceTest.java:75–120`, against `SyllableEnd.syllabicAfter(previous)`.

**What the test does now.** It checks 9 of the 4 × 5 pairs of "this syllable's end" and "the previous
syllable's end".

**What is wrong.** Missing pairs include a melisma syllable that ends a word ("hel-" then "lo_"), which
must be `end`, and a compound join in the middle of a word. If `syllabicAfter` got a word-ending melisma
wrong, the MusicXML file would hold the wrong `<syllabic>`, and `MusicXmlLyricChainTest` has no such row
either. The row name "a melisma's syllable is single" can make a reader think a melisma syllable is
always single.

**What to do.** Derive the rows from `SyllableEnd.values()` × (no previous plus `SyllableEnd.values()`),
and check the property: the syllable begins its word unless the previous one continued, and it ends or
continues by `continuesWord`.

Confidence: high.

#### Finding 31 — `RepeatLyricLoadTest` uses one of the three repeat types

**Where.** `RepeatLyricLoadTest`.

**What is wrong.** Both rows use a right repeat. The load rule covers left, right and left-right repeats.
`LyricRunTest` enumerates all three; this test does not.

**What to do.** Drive the rows from the three repeat types.

Confidence: medium.

#### Finding 32 — `GraceGlissandoLoadPass.run` promises one report entry per line in line order, and every test has one line

**Where.** `GraceGlissandoLoadPassTest.java:76–87` and `GraceGlissandoReadTest`.

**What is wrong.** If the pass reported two lines in reverse order, no test would fail.

**What to do.** Add a row with two lines that each end with a grace note.

Confidence: high.

#### Finding 33 — The MusicXML round trip never carries a word or melisma through a rest, barline or breath mark, and the "loads clean after save" test covers one repair

**Where.** `MusicXmlLyricChainTest`, including the test at lines 131–141.

**What is wrong.** No row puts a non-syllable element inside a word or melisma, so the write-and-read of a
melisma through a rest is not checked. The "a repaired song loads clean after a save" test covers only the
melisma-on-grace repair. If the repeat repair or the glissando repair were reported again after a save,
nothing would show it.

**What to do.** Add a row with a rest inside a melisma and a barline inside a word. Make the "loads clean"
test cover each load repair.

Confidence: medium.

#### Finding 34 — `MissingLyricCheckTest` has no paired grace note without a syllable

**Where.** `MissingLyricCheckTest`.

**What is wrong.** A paired grace note takes the syllable, and its host does not. The test checks a paired
grace note with a syllable and an unpaired grace note, but not a paired grace note with no syllable. A wrong
answer there would mark the wrong note as missing a lyric.

**What to do.** Add that row.

Confidence: low to medium. I did not read `MissingLyricCheck` closely.

### Other test findings

#### Finding 35 — `LintSongs` repeats the lyric note builders in `LyricNotes`

**Where.** `src/test/java/songscribe/lint/LintSongs.java`: `pairedGraceNote`, `sung` and `carrier`.

**What is wrong.** `LyricNotes.pairedGrace`, `withLyric`, `syllable` and `carrier` build the same notes.
The only difference is that the `LintSongs` versions take a script.

**What to do.** Give the `LyricNotes` builders a script argument, and delete the `LintSongs` copies.

Confidence: high.

#### Finding 36 — `LyricNotes.lyricAt` is public and only `LyricNotes` reads it

**Where.** `src/test/java/songscribe/dom/LyricNotes.java`, `lyricAt`.

**What to do.** Make it private.

Confidence: high. I confirmed the only reference.

#### Finding 37 — `LyricChainTest` has an interface layer for one three-row table

**Where.** `LyricChainTest`: `WalkCase`, `Walk` and `assertLandsWhereExpected`.

**What is wrong.** The indirection serves only the `coveringLyricSpan` table, which has three rows. A reader
must follow three types to read three cases.

**What to do.** Write the table as direct rows of input and expected position.

Confidence: medium.

#### Finding 38 — Four test names state the setup and not the result

**Where.** `testEachTokenTakesTheNextNote`, `testEachSyllableIsGivenItsPlaceInItsWord`,
`testALyricChainIsReadBackAsWritten` and `testTheEditorsKeysCrossALineBreak`.

**What to do.** Rename each to state the condition and the promised result.

Confidence: medium.
