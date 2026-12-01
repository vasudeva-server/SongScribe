# Design pass 9, step 3 — Lyrics: make illegal states unrepresentable

Carries out what `plans/design-pass-9/findings-3.md` decided: the first option of items 1 and
3–13, with the answers recorded in `plans/design-pass-9/record.md`, row "3 Unrepresentable
states". All paths are under `src/main/java/songscribe/` unless they start with `src/test` or
`guides/`.

Every phase:

- Read `.claude/rules/serena.md` and follow it for all Java exploration and refactoring. Use
  `jet_brains_find_referencing_symbols` to find the users of a symbol before you change it.
- Read `guides/subsystems/lyrics.md` and `guides/concepts/lyrics.md`.
- Read `.claude/rules/java.md`, `guides/conventions/comments.md` and
  `guides/conventions/null-handling.md` before you write code.
- Do not compile and do not run tests. Phase 9 is the only gate.
- Do not commit or stage.
- Do not write new contract text and do not add tests. Step 5 of the pass writes the contracts
  and step 6 proposes the tests. A new type gets a one-sentence Javadoc that states its purpose.
  Correct or delete a Javadoc sentence or a comment that your change makes false, in the same
  edit.
- Do not move a member to another type for placement or merge duplicate operations beyond what a
  task says. Step 4 of the pass does that.
- `plans/design-pass-9/step-3-references.md` holds the call sites of the members that phases 1
  and 2 delete or change, found before they change. Phase 0 writes it. A call to a member that
  no longer exists does not resolve, so a reference search after the change finds nothing; read
  the file instead.
- Never restore a file with git (`git checkout`, `git restore`, `git stash`). `/execute-plan`
  marks progress in this file, and a git restore loses it. Undo an unwanted change with `Edit`.
- At the end of the phase, snapshot the tree with this one command:

  ```bash
  git add -A && git stash store -m "design pass 9: step 3, phase N" "$(git stash create)"
  ```

## The API after phases 1 and 2

Phases 3 to 7 write against this API. Phases 1 and 2 create it.

In `dom`:

- `SyllableText`: a final class with a private constructor. `static @Nullable SyllableText
  of(String raw)` applies `StringUtils.processText(raw, ShortA.STRIP)` and returns null when the
  result is blank. `String value()` returns the text. It has `equals`, `hashCode` and `toString`
  over the value.
- `SyllableEnd`: `WORD_END`, `MELISMA`, `CONTINUES`, `CONTINUES_COMPOUND`. `MELISMA` means that
  the word ends and a melisma starts on the syllable. `boolean continuesWord()` is true for
  `CONTINUES` and `CONTINUES_COMPOUND`. `boolean isCompound()` is true for `CONTINUES_COMPOUND`.
  `boolean startsMelisma()` is true for `MELISMA`. `Lyric.Syllabic syllabicAfter(@Nullable
  SyllableEnd previous)` gives the MusicXML syllabic of a syllable with this end whose previous
  syllable in the chain has the end `previous` (null when there is none): the syllable begins a
  word when `previous` is null or does not continue its word.
- `Lyric`: a sealed interface with `Song.Script script()` and `boolean sustainsMelisma()`.
  - `Lyric.Syllable(Song.Script script, SyllableText text, SyllableEnd end)`, with
    `withEnd(SyllableEnd end)`. `sustainsMelisma()` is `end == MELISMA`.
  - `Lyric.Carrier(Song.Script script, Lyric.Carrier.End end)`, with `withEnd(End end)`. `End`
    is `CONTINUES` or `STOPS`. `sustainsMelisma()` is `end == CONTINUES`.
  - `Lyric.Extend` and `Lyric.Syllabic` stay, for the file edge only. `Lyric.extend()`,
    `Lyric.isCarrier(Extend)`, `Lyric.syllabicContinues`, `Syllable.syllabic()`,
    `Syllable.compound()`, `Syllable.melisma()`, `Syllable.withMelisma`, `Syllable.Melisma`,
    `Melisma.of` and `End.of` do not exist.
  - `Lyric.stripCompoundMarker`, `Lyric.StrippedText`, `COMPOUND_WORD_MARKER`,
    `LEGACY_COMPOUND_WORD_MARKER` and `COMPOUND_WORD_MARKERS` stay.
- `LyricWrite`: a sealed interface. `LyricWrite.Erase()`; `LyricWrite.Carrier(Lyric.Carrier.End
  end)`; `LyricWrite.Syllable(SyllableText text, SyllableEnd end)`. `Carrier` and `Syllable`
  implement `LyricWrite.Stored`, which declares `Lyric lyric(Song.Script script)`.
  `static LyricWrite syllable(String rawText, SyllableEnd end)` returns `Erase` when
  `SyllableText.of(rawText)` is null.
- `SyllabicSequence`: walks a song's elements in song order and answers each syllable's MusicXML
  syllabic. `Map<Song.Script, Lyric.Syllabic> advance(StaffElement element)` is called once for
  every element of every line, in order, repeats included. It returns the syllabic of each
  syllable on the element, keyed by script.
- `GracePairLyrics(@Nullable Lyric grace, @Nullable Lyric host)`, with
  `LyricRun.PairMelisma pairMelisma()`: `CARRIED` when the grace holds a syllable whose end is
  `MELISMA` and the host holds a `STOPS` carrier, else `NONE`.
- `LyricAt<R extends LyricRun<R>, L extends Lyric>(LyricPosition<R> position, L lyric)`: a
  position and the lyric a search found there.
- `LyricChain<R>`:
  - `void write(int index, LyricWrite write)`.
  - `void removeLyric(int index)`.
  - `void adjustNeighborsForLyricDeletion(int index)`.
  - `@Nullable LyricAt<R, Lyric> previousLyricBearing(int fromIndex)`.
  - `@Nullable LyricPosition<R> nextSyllableSlot(LyricPosition<R> from)`.
  - `@Nullable LyricChain.Span<R> lyricSpan(LyricPosition<R> opener)`: null when the lyric at
    `opener` opens no span. `Span.opener()`, `Span.end()` (the last position the span covers, or
    the opener when it covers none) and `Span.covers(LyricPosition<R> position)`.
  - `@Nullable LyricChain.Span<R> coveringLyricSpan(LyricPosition<R> position)`.
  - `@Nullable LyricAt<R, Lyric.Syllable> hyphenChainPredecessor(int currentIndex)`: the
    continuing syllable before the element when the element holds no lyric and sits inside a
    hyphen chain, else null.
  - `void breakHyphenChain(LyricAt<R, Lyric.Syllable> predecessor)`.
  - `@Nullable LyricChain.BackwardStretch<R> backwardStretch(LyricPosition<R> current)` and
    `void buildBackwardChain(BackwardStretch<R> stretch)`.
  - `@Nullable LyricChain.ForwardStretch<R> forwardStretch(LyricPosition<R> current)`, with
    `ForwardStretch.next()`, and `void markMelismaCarrierRun(ForwardStretch<R> stretch)`.
  - `void breakMelismaChain(int currentIndex)`, `void breakChainAtCurrentElement(int
    currentIndex)`, `void clearForwardCarriers(int currentIndex)`, `boolean
    hasFollowingTextBearingLyric(LyricPosition<R> from)` and `String lyricRowDescription()` keep
    their signatures.
  - `endWordAt`, `isInsideHyphenChain`, `lyricSpanEnd`, `lyricSpanCovers`,
    `coveringLyricSpanOpener`, `adjustSuccessorAfterMelismaCarrier`, `sustainsMelisma` and
    `isWordContinuingLyric` are not public API.
- `LyricRun<R>`:
  - `void moveHostSyllablesToGrace(int graceIndex)` is public. `transferLyrics` and
    `backfillSyllabic` do not exist.
  - `static boolean opensLyricSpan(Lyric lyric)` stays.
  - `static PairMelisma pairMelisma(...)` does not exist; `GracePairLyrics.pairMelisma()`
    replaces it. `LyricRun.PairMelisma` stays.
  - `syncGraceHostMelisma(int graceIndex)`, `repairGraceHostMelismas()`, `endChainsAtRepeats()`,
    `endDanglingChains()`, `scripts()`, `scriptsWithWordEndIn`, `repairNeighborsBeforeInsertion`,
    `repairChainsAfterUntrackedInsertion` and `repairChainsAfterDeletion` keep their signatures.

## Status Dashboard

| Phase | Description | Status |
|-------|-------------|--------|
| 0 | [References](#-phase-0-references) | ✅ Complete |
| 1 | [The lyric value types](#-phase-1-the-lyric-value-types) | ✅ Complete |
| 2 | [The chain and the run](#-phase-2-the-chain-and-the-run) | ✅ Complete |
| 3 | [The readers and the writer](#-phase-3-the-readers-and-the-writer) | ✅ Complete |
| 4 | [Production call sites](#-phase-4-production-call-sites) | ✅ Complete |
| 5 | [The lyric editor](#-phase-5-the-lyric-editor) | ✅ Complete |
| 6 | [Undo and Redo close the lyric editor](#-phase-6-undo-and-redo-close-the-lyric-editor) | ✅ Complete |
| 7 | [The test tree](#-phase-7-the-test-tree) | ✅ Complete |
| 8 | [Guides](#-phase-8-guides) | ✅ Complete |
| 9 | [Gate](#-phase-9-gate) | ✅ Complete |
| 10 | [Manual verification](#-phase-10-manual-verification) | ✅ Complete |

## ✅ Phase 0: References

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — a mechanical reference sweep

### Tasks

1. Create `plans/design-pass-9/step-3-references.md`. For each member below, run
   `jet_brains_find_referencing_symbols` and write one line per reference, in production and in
   tests: the file, the referencing symbol's name path, and the member referenced. Group the lines
   under one heading per member. Include Javadoc `{@link}` references.
   - `dom/Lyric.java`: `Lyric/extend`, `Lyric/isCarrier`, `Lyric/syllabicContinues`,
     `Lyric/Syllable` (the record, so that every construction is found), `Lyric/Syllable/syllabic`,
     `Lyric/Syllable/compound`, `Lyric/Syllable/melisma`, `Lyric/Syllable/withMelisma`,
     `Lyric/Syllable/Melisma`, `Lyric/Syllable/Melisma/of`, `Lyric/Carrier/End/of`,
     `Lyric/Syllabic`, `Lyric/Extend`.
   - `dom/LyricWrite.java`: `LyricWrite` and each of its methods.
   - `dom/SyllableEnd.java`: `SyllableEnd`.
   - `dom/LyricChain.java`: `endWordAt`, `write`, `removeLyric`, `previousLyricBearing`,
     `isInsideHyphenChain`, `breakHyphenChain`, `buildBackwardChain`, `markMelismaCarrierRun`,
     `lyricSpanEnd`, `lyricSpanCovers`, `coveringLyricSpanOpener`,
     `adjustSuccessorAfterMelismaCarrier`, `adjustNeighborsForLyricDeletion`, `sustainsMelisma`,
     `isWordContinuingLyric`, `nextSyllableSlot`, `hasFollowingTextBearingLyric`,
     `lyricRowDescription`.
   - `dom/LyricRun.java`: `transferLyrics`, `backfillSyllabic`, `pairMelisma`, `opensLyricSpan`,
     `syncGraceHostMelisma`, `repairGraceHostMelismas`.
   - `io/musicxml/SyllabicMapping.java`: `forSyllabic`, `forSyllabicToken`, `forExtend`,
     `forExtendType`.
   - `io/musicxml/LyricBuilder.java`: `addLyrics`.
2. If a reference search returns more than the tool can show, read the archived result in full;
   do not drop references.

## ✅ Phase 1: The lyric value types

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — new types that carry the content model's
invariants

### Tasks

1. Create `dom/SyllableText.java` exactly as *The API after phases 1 and 2* states. It is a final
   class, not a record, so that `of` is the only way to make one and no instance holds blank
   text.
2. Rewrite `dom/SyllableEnd.java` to the four values and four methods that *The API after phases
   1 and 2* states. `syllabicAfter` is the one rule for the backward half of a syllabic:
   `SINGLE` when the syllable begins a word and does not continue it, `BEGIN` when it begins and
   continues, `MIDDLE` when it continues from the previous and continues on, `END` when it
   continues from the previous and does not continue on. `MELISMA` and `WORD_END` do not continue
   a word. Write each switch over `SyllableEnd` with no `default`, so that a new constant fails to
   compile.
3. Rewrite `dom/Lyric.java` to the `Lyric` that *The API after phases 1 and 2* states:
   - `Syllable(Song.Script script, SyllableText text, SyllableEnd end)` with no constructor
     checks. `withEnd` returns `this` when the end is unchanged.
   - `Carrier(Song.Script script, End end)`; `End` loses `of`.
   - `sustainsMelisma()` on the interface, implemented in each record.
   - Delete `extend()`, `isCarrier(Extend)`, `syllabicContinues`, `Syllable.Melisma`,
     `withMelisma` and `End.of`.
   - Keep `Extend`, `Syllabic`, the compound markers, `stripCompoundMarker` and `StrippedText`.
     The `stripCompoundMarker` Javadoc names `syllabicContinues`; rewrite that sentence to say the
     caller applies it only to a syllable that continues its word.
4. Rewrite `dom/LyricWrite.java` to the sealed `LyricWrite` that *The API after phases 1 and 2*
   states, with the nested records `Erase`, `Carrier` and `Syllable`, the nested sealed interface
   `Stored`, and the static factory `syllable(String rawText, SyllableEnd end)`.
   `Carrier.lyric(script)` builds a `Lyric.Carrier`, and `Syllable.lyric(script)` builds a
   `Lyric.Syllable`.
5. Create `dom/SyllabicSequence.java`. It holds an `EnumMap<Song.Script, SyllableEnd>` of the last
   syllable's end per script. `advance(element)`:
   - When `element.getType().bearsLyricChain()` is false (a repeat), clear the map and return an
     empty map. A word does not run across a repeat.
   - Otherwise, for each `Lyric.Syllable` on the element, answer
     `syllable.end().syllabicAfter(lastEnd.get(script))` and then store `syllable.end()` for the
     script. A `Lyric.Carrier` changes nothing: a carrier follows a `MELISMA` syllable, which
     already ended the word.
6. Create `dom/GracePairLyrics.java` exactly as *The API after phases 1 and 2* states.
7. Create `dom/LyricAt.java` exactly as *The API after phases 1 and 2* states.

## ✅ Phase 2: The chain and the run

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — a rewrite of the chain repairs around the new
types, with interacting walks and repair order

### Tasks

The rule this phase applies: a `Lyric.Syllable` stores only how it joins the next syllable
(`SyllableEnd`). How it joins the previous syllable is not stored, so no repair keeps it current.
A melisma starts only on a word-final syllable, whose end is `MELISMA`.

1. In `dom/LyricChain.java`, make every search return what it found. `find` returns
   `@Nullable LyricAt<R, Lyric>` for `Sought.ANY_LYRIC`, and a separate search returns
   `@Nullable LyricAt<R, Lyric.Syllable>` for a syllable; write the syllable search so that it
   needs no cast the compiler cannot check (switch on the lyric with a type pattern). Make every
   method that receives a found position take the `LyricAt` instead, and delete the tests that
   only repeat what the search proved: the `before == null ? null : lyricAt(before)` pairs and
   `before != null`, `after != null` in `settleMelismaAcross`; `beforeLyric != null` in
   `settleWordAcross`; `case null` in `closeMelismaAt` (keep `default`); both throws in
   `endWordAt`; `backLyric == null` in `adjustNeighborsForLyricDeletion`; `lyric == null` in
   `endDanglingWord`; `backLyric != null` in `terminatePrecedingContinueChain`; and the
   `RuntimeError.exit` in `buildBackwardChain`. `previousLyricBearing(int fromIndex)` returns
   `@Nullable LyricAt<R, Lyric>`.
2. Delete the backward half of the syllabic from `LyricChain`: `deriveSyllabic`,
   `fixSuccessorSyllabic`, `reletterSyllable`, `replaceSyllabicAndCompound`,
   `previousLyricContinues`, `adjustSuccessorAfterMelismaCarrier`, `backfillSyllabicAt`,
   `wordFinalSyllabic` and `isWordContinuingLyric`, and every call to them:
   - `settleWordAcross` ends the word before the gap unless it crosses, and does nothing after
     the gap.
   - `endWordAt(LyricAt<R, Lyric.Syllable>)` sets the syllable's end to `WORD_END` when it
     continues its word, and writes nothing otherwise.
   - `adjustNeighborsForLyricDeletion(int index)` keeps only its predecessor branch: close a
     `CONTINUES` carrier, or end a dangling word. With no predecessor it writes nothing.
   - `endDanglingChains` keeps its carrier removal at the head and its melisma close and dangling
     word end at the tail, and drops the `fixSuccessorSyllabic` call at the head.
   - The word-continuing test becomes `syllable.end().continuesWord()`.
3. Rewrite `LyricChain.write(int index, LyricWrite write)` as a switch on the write: `Erase`
   removes the script's lyric; a `LyricWrite.Stored` stores `stored.lyric(script)` unless it
   equals the stored lyric. Nothing else is written: the next syllable's syllabic is derived.
4. Replace `lyricSpanEnd`, `lyricSpanCovers` and `coveringLyricSpanOpener` with the nested final
   class `LyricChain.Span<R>` and the queries `lyricSpan(opener)` and
   `coveringLyricSpan(position)` that *The API after phases 1 and 2* states. `Span` has a private
   constructor, so that only `lyricSpan` makes one, and only for an opener that opens a span (the
   test `LyricRun.opensLyricSpan`). `end()` holds what `lyricSpanEnd` answers today, with the
   carrier tests written against `Lyric.Carrier.End`, not `Lyric.Extend`. `covers(position)`
   answers what `lyricSpanCovers` answers today for an opener that opens a span.
5. Replace the two-position melisma builders with the nested final classes
   `LyricChain.BackwardStretch<R>` and `LyricChain.ForwardStretch<R>`, each with a private
   constructor:
   - `backwardStretch(current)` returns null when `previousLyricBearing` finds nothing; otherwise
     it holds the found `LyricAt<R, Lyric> back` and `current`.
   - `forwardStretch(current)` returns null when `nextSyllableSlot(current)` is null; otherwise it
     holds `current` and `next`, and `next()` returns `next`.
   - `buildBackwardChain(BackwardStretch<R>)`: a carrier at `back` that stops becomes one that
     continues; a syllable at `back` gets the end `MELISMA`. Every element between holds a
     `CONTINUES` carrier, and `current` holds a `STOPS` carrier.
   - `markMelismaCarrierRun(ForwardStretch<R>)`: every element between that holds a lyric holds
     a `CONTINUES` carrier, and `next` holds a `STOPS` carrier.
   - `forEachBetween` takes the two positions of a stretch and has no `RuntimeError.exit`: both
     stretches come from a walk that stops at a repeat.
6. Replace `isInsideHyphenChain(int)` with `hyphenChainPredecessor(int currentIndex)`, which
   returns the continuing syllable it finds, or null. `breakHyphenChain` takes that
   `LyricAt<R, Lyric.Syllable>` and ends the word at it. Delete both early returns: the lyric
   editor closes before any Undo or Redo, so the song cannot change while the editor is open.
7. Delete `LyricChain.sustainsMelisma(Lyric.Extend)`; use `Lyric.sustainsMelisma()`.
   `rewriteLyricExtend` and `closeMelismaAt` switch on the record: a `MELISMA` syllable becomes
   `WORD_END`, and a `CONTINUES` carrier becomes `STOPS`.
8. Replace `settleMelismaAcross(int, boolean mayCross)` and `settleWordAcross(int, boolean
   mayCross)` with `GapCrossing` parameters. `GapCrossing` is a package-private enum nested in
   `LyricChain`, with `CROSSES` and `BREAKS`. In `dom/LyricRun.java`, `settleChainsAcross` takes a
   `Function<Song.Script, LyricChain.GapCrossing>`; its three callers pass `script ->
   GapCrossing.BREAKS`, and `repairChainsAfterDeletion` passes `script ->
   scriptsWithWordEnd.contains(script) ? GapCrossing.BREAKS : GapCrossing.CROSSES`.
9. Replace `LyricChain.syncGraceHostMelisma(int graceIndex, boolean isPaired)` with
   `establishPairMelisma(int graceIndex)` and `tearDownPairMelisma(int graceIndex)`, the two
   bodies it holds today. `establishPairMelisma` gives the grace syllable the end `MELISMA`.
   `LyricRun.syncGraceHostMelisma` chooses per script: when the grace is paired and holds a
   syllable that does not continue its word, establish; otherwise tear down. A paired grace whose
   syllable continues its word through a hyphen therefore holds no melisma, and its host's
   `STOPS` carrier is removed. Delete the range test at the top of `LyricRun.syncGraceHostMelisma`:
   no caller passes an index without a host.
10. Replace `LyricChain.transferLyric(int fromIndex, int toIndex)` with
    `moveHostSyllableToGrace(int graceIndex)`, which reads the host at `graceIndex + 1` and keeps
    today's rule that a script the grace already holds is left alone. Delete its range and
    same-index tests. In `LyricRun`, delete `transferLyrics` and make `moveHostSyllablesToGrace`
    public. Delete the `index + 1 >= elementCount()` test in `repairGraceHostMelismas`.
11. In `LyricChain.removeLyric`, delete the range test and keep the `lyric == null` test.
12. In `dom/LyricRun.java`: delete `backfillSyllabic`; delete `pairMelisma` (its callers move to
    `GracePairLyrics.pairMelisma()` in phase 4); rewrite `opensLyricSpan(Lyric)` as "a syllable
    whose end starts a melisma or continues its word"; rewrite `scriptsWithWordEndIn` with
    `syllable.end().continuesWord()`. Rewrite the type Javadoc's sentence that names
    `Lyric.Syllabic`, `Lyric.Syllable#compound()` and `Lyric.Extend` so that it names
    `SyllableEnd` and `Lyric.Carrier.End`.
13. `LyricChain.lyricRowDescription` prints each syllable's text and end, and `~` and the end for
    a carrier.
14. Read every comment and Javadoc in `LyricChain` and `LyricRun` after the edit, and correct or
    delete each one that names a deleted member or a rule that no longer holds.

## ✅ Phase 3: The readers and the writer

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — mappings whose rules this task list states

### Tasks

The model after phases 1 and 2: a `Lyric.Syllable(script, SyllableText text, SyllableEnd end)`
stores only how it joins the next syllable; `SyllableEnd` is `WORD_END`, `MELISMA`, `CONTINUES`
or `CONTINUES_COMPOUND`. A `Lyric.Carrier(script, Lyric.Carrier.End end)` has `CONTINUES` or
`STOPS`. `SyllableText.of(String)` returns null for blank text. `SyllabicSequence.advance(element)`
answers the MusicXML syllabic of each syllable on an element. `Lyric.extend()`,
`Lyric.isCarrier`, `Melisma.of` and `End.of` do not exist.

1. In `io/musicxml/SyllabicMapping.java`:
   - `forSyllabic(Lyric.Syllabic syllabic)` takes a non-null value and switches on it with no
     default.
   - Replace `forSyllabicToken` with `static boolean continuesWord(String token)`: `begin` and
     `middle` are true, `single` and `end` are false, and any other token, the empty string
     included, throws `MusicXmlReader.InvalidFormatException` with a message that names the token.
     The writer writes `<syllabic>` for every syllable, so an absent one means a damaged file.
   - Replace `forExtend(Lyric.Extend)` with a mapping from what the model holds:
     `StartStopContinue forCarrierEnd(Lyric.Carrier.End end)` (`CONTINUES` → `CONTINUE`, `STOPS`
     → `STOP`). A `MELISMA` syllable writes `StartStopContinue.START`.
   - Keep `forExtendType`.
2. In `io/musicxml/NoteMapper.java`, `mapLyric`: a `STOP` or `CONTINUE` extend makes a
   `Lyric.Carrier` with the matching `End`. Otherwise read `continuesWord` from the syllabic
   token; when it continues, strip the compound marker as today. Make the text with
   `SyllableText.of`, and drop a blank syllable with the existing warning. The end is
   `CONTINUES_COMPOUND` or `CONTINUES` when the syllable continues its word, whatever the extend
   (a hyphen wins over a melisma start); else `MELISMA` for a `START` extend; else `WORD_END`.
3. In `io/StaffElementIO.java`, the lyric branch of `endElement11` (`where == Where.LYRIC`, at
   `XML_LYRIC`): apply the same mapping as task 2. `getSyllabic` keeps reading an absent
   `<syllabic>` as `single`, because a legacy file can omit it; change it to answer whether the
   syllable continues its word. The carrier branch keeps its warning for dropped text.
4. In `io/LegacyLyricsImporter.java`, `importLine`: delete `deriveSyllabic`. A word followed by
   `=` or by the compound marker gets `CONTINUES_COMPOUND`; followed by `-`, `CONTINUES`; else
   `MELISMA` when an extender run follows it, else `WORD_END`. A word that has a delimiter and an
   extender run (`word_-`) gets the delimiter's end. Make the text with `SyllableText.of`, and
   drop a blank word with the existing warning. `inWord` is no longer needed for the syllabic;
   delete it if nothing else reads it.
5. In `io/musicxml/MeasureBuilder.java`: give `ScoreState` a `SyllabicSequence` field. In
   `buildLine`, call `state.syllabics.advance(element)` once at the top of the element loop, for
   every element, before the branch on the element's type, and pass the result to
   `appendElementContent`, which passes it to `LyricBuilder.addLyrics`.
6. In `io/musicxml/LyricBuilder.java`, `addLyrics` takes the `Map<Song.Script, Lyric.Syllabic>`
   that `SyllabicSequence.advance` returned for the element. For a carrier it writes the extend
   from `forCarrierEnd`. For a syllable it writes `<syllabic>` from the map entry of its script,
   the text with the compound marker when `end().isCompound()`, and a `START` extend when
   `end().startsMelisma()`. Keep the comment about the order of the choice list.
7. Read every comment and Javadoc in the files of this phase after the edit, and correct or delete
   each one that names a deleted member or the post-load syllabic backfill.

## ✅ Phase 4: Production call sites

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — call-site updates to an API this task list
states

### Tasks

The API to write against is in *The API after phases 1 and 2* at the top of this plan. The call
sites are in `plans/design-pass-9/step-3-references.md`. Update every production reference listed
there that phases 1 to 3 did not already change, outside `ui/component/LyricEditor.java` (phase
5) and the Undo actions (phase 6). These are the known ones:

1. `dom/PlacedLoad.java`, `repair`: delete the `backfillSyllabic` stage. Correct any comment that
   names it.
2. `dom/Song.java`, `getLyricsText`: read `syllable.end().isCompound()` and
   `syllable.end().continuesWord()`, and `syllable.text().value()`.
3. `layout/LyricLayoutBuilder.java`: `opensExtender(syllable)` is `syllable.end() ==
   SyllableEnd.MELISMA`; the hyphen test is `syllable.end().continuesWord()`; the
   `pairMelisma` call becomes `new GracePairLyrics(lyric, hostLyric).pairMelisma()`. Delete the
   `opensExtender` Javadoc's sentence about a syllable that opens both: that syllable cannot be
   built. Every `syllable.text()` read becomes `syllable.text().value()`.
4. `layout/ElementColumnBuilder.java`, `buildColumnForBeam`: the hyphen test is
   `syllable.end().continuesWord()`.
5. `layout/HorizontalSpacingCalculator.java`: the `pairMelisma` call becomes
   `new GracePairLyrics(grace.getLyric(), host.getLyric()).pairMelisma()`.
6. `lint/MissingLyricCheck.java`, `check`: where it tests `LyricRun.opensLyricSpan(lyric)` and
   then calls `lyricSpanEnd(position).next()`, ask
   `position.run().lyricChain(script).lyricSpan(position)` and, when it is not null, continue at
   `span.end().next()`.
7. `ui/renderer/LineInvariants.java`: `isSpanOfOpenerPlaying` uses `lyricSpan(opener)` and
   `Span.covers`; `leadingContinuationColor` uses `coveringLyricSpan(...)` and its `opener()`.
8. `ui/playback/PlaybackController.java`, `linesReached`: `coveringLyricSpan` and `lyricSpan`,
   with `opener()` and `end()`.
9. `ui/edit/GraceModeManager.java`, `enterGraceNotePaired`: `line.transferLyrics(hostNoteIndex,
   graceNoteIndex)` becomes `line.moveHostSyllablesToGrace(graceNoteIndex)`.
10. Every other production reference in the references file: `Lyric.extend()` becomes a switch on
    the record or `sustainsMelisma()`; `syllable.text()` becomes `syllable.text().value()` where a
    `String` is needed; a construction of `Lyric.Syllable` takes a `SyllableText` and a
    `SyllableEnd`.
11. Read every comment and Javadoc next to each change, and correct or delete each one that is no
    longer true.

## ✅ Phase 5: The lyric editor

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — the editor's commit model changes shape, with
interacting placeholder, melisma and fit-check paths

### Tasks

The API to write against is in *The API after phases 1 and 2* at the top of this plan. The file is
`ui/component/LyricEditor.java`.

1. `CommitSpec` becomes the shape of a commit without its text: a sealed interface with
   `CommitSpec.Carrier(Lyric.Carrier.End end)` and `CommitSpec.Syllable(SyllableEnd end)`, and a
   method `LyricWrite write(String text)`. A carrier shape writes `LyricWrite.Carrier`; a syllable
   shape writes `LyricWrite.syllable(text, end)`, which is `Erase` for blank text. Every place
   that passes `(SyllableEnd, Lyric.Extend)` passes a `CommitSpec`: `commit`, `ensureLyricFits`,
   `commitInner`, `advanceTo`, `neutralCommitSpec`, `plainWordFinal` and the melisma paths. The
   `START` commit of `startMelismaOnNextElement` is `CommitSpec.Syllable(SyllableEnd.MELISMA)`.
2. `ensureLyricFits(CommitSpec)` builds the write once from `commitText()`. An `Erase` is
   allowed; otherwise the probe is `stored.lyric(activeScript)`. Delete `deriveProbeSyllabic`.
3. `commitInner(CommitSpec)` builds the write once. The no-op test compares
   `stored.lyric(activeScript)` with the stored lyric by `equals`, and an `Erase` with no stored
   lyric is a no-op. The melisma-dropped test is `existingLyric != null &&
   existingLyric.sustainsMelisma()` and the new lyric does not sustain one.
4. `neutralCommitSpec` reads a stored syllable's `end()` directly, and keeps a carrier's shape as
   `CommitSpec.Carrier(carrier.end())`.
5. The constructor holds the opening lyric, not its `Extend`: `openedAsExtender` is
   `openingLyric instanceof Lyric.Carrier`.
6. `handleHyphen` reads `previousLyricBearing` as a `LyricAt` and tests
   `end().continuesWord()` on its syllable.
7. `extendChainBackward` asks `lyricChain.backwardStretch(position())`, rejects the key when it is
   null, and passes the stretch to `buildBackwardChain`. `handleUnderscore` asks
   `lyricChain.forwardStretch(position())`, rejects when it is null or when
   `lyricAt(stretch.next())` is a syllable, and `startMelismaOnNextElement` takes the stretch and
   passes it to `markMelismaCarrierRun`.
8. The `HYPHEN` placeholder holds its predecessor. The `Placeholder` enum becomes a sealed
   interface with `Placeholder.Hyphen(LyricAt<Line, Lyric.Syllable> predecessor)` and
   `Placeholder.Melisma()`, each with `String text()` (`HYPHEN_TEXT` and `UNDERSCORE_TEXT`). Where
   `derivePlaceholder` asks `isInsideHyphenChain`, it asks `hyphenChainPredecessor` and makes a
   `Placeholder.Hyphen` from the `LyricAt` it returns. The switch in `commitInner` calls
   `lyricChain.breakHyphenChain(hyphen.predecessor())` for a `Hyphen`, and
   `lyricChain.breakMelismaChain(currentIndex)` for a `Melisma`.
9. Add `public void cancel()`: closes the editor with `dismiss(true)` and writes nothing to the
   song.
10. Every `syllable.text()` read becomes `syllable.text().value()`.
11. Read every comment and Javadoc in the file after the edit, and correct or delete each one that
    names a deleted member, `Lyric.Extend`, or the syllabic derivation.

## ✅ Phase 6: Undo and Redo close the lyric editor

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — a small hook whose behavior this task states

### Tasks

1. In `ui/action/UndoRedoAction.java`, add a method `cancelLyricEditing()` that cancels the open
   lyric editor, if one is open: `getScoreView().getActiveLyricEditor()`, and when it is not
   null, `LyricEditor.cancel()`. `LyricEditor.cancel()` exists after phase 5; it closes the
   editor and writes nothing to the song.
2. In `ui/action/UndoAction.java` and `ui/action/RedoAction.java`, `performAction` calls
   `cancelLyricEditing()` before it calls `UndoController`. The text typed in the open editor is
   discarded, and the song cannot change while a lyric editor is open.
3. Find every other production caller of `UndoController.undo()` and `UndoController.redo()` with
   `jet_brains_find_referencing_symbols`. If one runs while a lyric editor can be open and does
   not go through these actions, report it in the phase summary; do not change it.

## ✅ Phase 7: The test tree

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — moving tests and helpers to the new API
without changing what they check

### Tasks

The API to write against is in *The API after phases 1 and 2* at the top of this plan. The test
references are in `plans/design-pass-9/step-3-references.md`. Read
`guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md` first.

1. Update every test reference in the references file to the new API. Keep what each test checks.
   The test helpers first: `src/test/java/songscribe/dom/LyricNotes.java` (`syllable`, `carrier`,
   `extendAt`), `src/test/java/songscribe/lint/LintSongs.java` (`sung`, `carrier`), and the
   column helpers in `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java`. A helper that
   took `(text, Lyric.Syllabic, Lyric.Extend)` takes `(text, SyllableEnd)`; one that took a
   carrier `Lyric.Extend` takes a `Lyric.Carrier.End`.
2. A case table whose rows carry a syllabic and an extend carries a `SyllableEnd` instead. Before
   you change a row, check whether it describes a state the model can no longer hold: a syllable
   that continues its word and starts a melisma, a syllabic whose backward half disagrees with its
   predecessor, or a blank syllable. Delete such a row, and list it in the phase summary with the
   reason.
3. Delete a test that checks a deleted member or a deleted behavior, and list it in the phase
   summary with the member it checked. The known one: the `SongLoadTest.orderCases` case "the
   syllabic backfill sees the grace-host melisma repair's result", because the backfill does not
   exist. An assertion that a syllable's syllabic is `SINGLE`, `BEGIN`, `MIDDLE` or `END` after an
   edit becomes an assertion on its `SyllableEnd`, or, for a MusicXML test, on the `<syllabic>`
   written.
4. Do not add a test and do not add a case.
5. Append each deletion from tasks 2 and 3 to `plans/design-pass-9/record.md`, *Findings raised*,
   as one bullet tagged **→ Step 6.**, so that step 6's triage sees it.

## ✅ Phase 8: Guides

**Status:** Complete  <br>
**Recommended model/effort:** Haiku, low effort — two sentence edits

### Tasks

1. In `guides/concepts/lyrics.md`, *Syllabic chain*: "Modeled by `SyllableEnd`." *Melisma chain*:
   "Modeled by `SyllableEnd.MELISMA` and `Lyric.Carrier.End`." Read `guides/conventions/guides.md`
   first.
2. Read `guides/subsystems/lyrics.md` and `guides/subsystems/musicxml.md`, and correct any
   sentence that names a member this plan deleted: `Lyric.Syllabic` as stored state,
   `Lyric.Extend` inside the model, `backfillSyllabic`, `transferLyrics`, `lyricSpanEnd`,
   `isInsideHyphenChain`.

## ✅ Phase 9: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — runs the project's compile and test commands

### Tasks

1. Run `./scripts/compile.sh --test`. It must report SUCCESS. Fix each error at its cause, in the
   API that *The API after phases 1 and 2* states; do not add an overload, an adapter or a cast to
   make a call site compile.
2. Run `./scripts/test.sh LyricChainTest LyricRunTest LineDeletionTest SongLoadTest
   StaffElementLyricsTest LyricLayoutBuilderTest HorizontalSpacingCalculatorTest
   MissingLyricCheckTest LyricTargetResolverTest MusicXmlLyricChainTest LyricScriptRoundTripTest`,
   and the MusicXML schema-validation test classes that cover lyrics. It must be green. Read each
   failure; fix it at its cause, never by changing what a test checks.
3. Ask the user before running the e2e test `LyricEditorAcrossLineBreakTest`, and run it only on
   their yes.
4. Write the result in the *Results* list below.

### Results

- `./scripts/compile.sh --test`: SUCCESS. One error fixed: `LyricBuilder` passed a nullable
  `syllabics.get(...)` to `SyllabicMapping.forSyllabic`; it now throws `RuntimeError.exit` on a
  missing syllabic.
- `./scripts/test.sh` with the 11 named classes plus `LineTest` and `LegacyLyricScriptTest`: 177 passed.
- MusicXML schema-validation test classes: none exist. `MusicXmlSchemaValidator` was deleted
  from the test tree in `aca3e1be`; the `LyricBuilder.addLyrics` comment that named it now names
  the schema.
- `LyricEditorAcrossLineBreakTest` (e2e): 1 passed.

## ✅ Phase 10: Manual verification

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — the user runs the checks

### Tasks

The user runs these checks in the app (`./scripts/run.sh`) and reports each one:

1. Type a hyphenated syllable ("glo-") on a paired grace note, and a syllable on the note after
   its host. The grace syllable shows a hyphen to the next syllable and no extender. Save, close
   and reopen the song: the lyrics look the same.
2. Type `_` after a word-final syllable and continue a melisma across a line break. The extender
   is drawn as before.
3. Open the lyric editor, type text, and press the Undo shortcut. The editor closes, the typed
   text is discarded, and the last committed edit is undone. Do the same with Redo.
4. Open a song saved before this change that has hyphens, compound words and melismas. It loads,
   and it looks as it did.
