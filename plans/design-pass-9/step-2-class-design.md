# Design pass 9, step 2 — Lyrics class design

Carries out the class design that `plans/design-pass-9/findings-1-2.md` decided, items 1–7.
All paths are under `src/main/java/songscribe/` unless they start with `src/test`.

Every phase:

- Read `.claude/rules/serena.md` and follow it for all Java exploration and refactoring. Use
  `jet_brains_find_referencing_symbols` to find the users of a symbol before you change it.
- Read `guides/subsystems/lyrics.md` and `guides/concepts/lyrics.md`.
- Read `.claude/rules/java.md`, `guides/conventions/comments.md` and
  `guides/conventions/null-handling.md` before you write code. Read
  `guides/conventions/contracts.md` before you rewrite a Javadoc.
- Do not compile and do not run tests. Phase 11 is the only gate.
- Do not commit or stage.
- Do not write new contract text and do not add tests. Step 5 of the pass writes the contracts
  and step 6 proposes the tests. Correct or delete a Javadoc sentence or a comment that your change
  makes false, in the same edit.
- Do not merge `Lyric.Syllable.syllabic` with `Lyric.Syllable.compound`. Step 3 of the pass does
  that. Do not merge the duplicate chain operations that this plan moves into one class. Step 4 of
  the pass does that.
- Phases 2 to 10 write against the `Lyric` API that phase 1 leaves, because phase 1 deletes the old
  one:
  - A lyric is a `Lyric.Syllable` or a `Lyric.Carrier`. A carrier test is
    `lyric instanceof Lyric.Carrier`.
  - The text, the syllabic, the compound flag and the melisma are read through a pattern
    `lyric instanceof Lyric.Syllable syllable`. A carrier's end is read through
    `lyric instanceof Lyric.Carrier carrier`.
  - `lyric.extend()` gives the MusicXML `Lyric.Extend`, derived from the record.
  - A syllable's melisma changes with `syllable.withMelisma(melisma)`, and a carrier's end with
    `carrier.withEnd(end)`.
  - A syllable is built with `new Lyric.Syllable(script, text, syllabic, compound, melisma)` and a
    carrier with `new Lyric.Carrier(script, end)`. `Lyric.Syllable.Melisma.of(extend)` and
    `Lyric.Carrier.End.of(extend)` convert an `Extend` of the matching kind.
- `plans/design-pass-9/step-2-references.md` holds the call sites of the members that phases 1
  to 3 delete or move, found before they change. Phases 1 and 2 write it, and phase 8 reads it.
  A call to a member that no longer exists does not resolve, so a reference search after the
  change finds nothing.
- Never restore a file with git (`git checkout`, `git restore`, `git stash`). `/execute-plan`
  marks progress in this file, and a git restore loses it. Undo an unwanted change with `Edit`.

## Status Dashboard

| Phase | Description | Status |
|-------|-------------|--------|
| 1 | [The Lyric types](#-phase-1-the-lyric-types) | ✅ Complete |
| 2 | [The run types and the position](#-phase-2-the-run-types-and-the-position) | ✅ Complete |
| 3 | [The LyricChain class](#-phase-3-the-lyricchain-class) | ✅ Complete |
| 4 | [The walks across a line break](#-phase-4-the-walks-across-a-line-break) | ✅ Complete |
| 5 | [The new chain operations](#-phase-5-the-new-chain-operations) | ✅ Complete |
| 6 | [Editor navigation across a line break](#-phase-6-editor-navigation-across-a-line-break) | ✅ Complete |
| 7 | [The score across a line break](#-phase-7-the-score-across-a-line-break) | ✅ Complete |
| 8 | [Call sites and the smaller moves](#-phase-8-call-sites-and-the-smaller-moves) | ✅ Complete |
| 9 | [The commit intent and the hyphen into the next line](#-phase-9-the-commit-intent-and-the-hyphen-into-the-next-line) | ✅ Complete |
| 10 | [Guides](#-phase-10-guides) | ✅ Complete |
| 11 | [Gate](#-phase-11-gate) | ✅ Complete |
| 12 | [Verification](#-phase-12-verification) | ✅ Complete |

## ✅ Phase 1: The Lyric types

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the new sealed type and its two records are the decision

### Tasks

1. Before you change `dom/Lyric.java`, run `jet_brains_find_referencing_symbols` on each member
   that this phase deletes or changes: the record's canonical constructor, `carrier`,
   `isCarrier()` (the instance method), `withExtend`, and the accessors `text`, `syllabic` and
   `compound`. Write every site to `plans/design-pass-9/step-2-references.md` under the heading
   `## Lyric`, one line per site: the file, the enclosing symbol's name path, and the member it
   calls. Create the file. Skip the sites in `dom/LyricRun.java` and
   `ui/component/LyricChainEditor.java`; phases 3 and 4 rewrite them.
2. Rewrite `dom/Lyric.java` as `public sealed interface Lyric permits Lyric.Syllable, Lyric.Carrier`.
   Today `Lyric` is one record for two kinds of value: a syllable (`Extend.NONE` or `START`) with
   text and a syllabic, and a carrier (`Extend.CONTINUE` or `STOP`) with no text, a null syllabic
   and no compound flag.
3. Declare on the interface only what both kinds have: `Song.Script script()` and
   `Extend extend()`. Do not declare `text()`, `syllabic()`, `compound()` or a `withExtend` on the
   interface. A carrier has no text and no syllabic, and an empty string or a null in their place
   is a sentinel.
4. Write `record Syllable(Song.Script script, String text, Syllabic syllabic, boolean compound,
   Melisma melisma) implements Lyric`, with the nested `enum Melisma { NONE, STARTS }`.
   - `syllabic` is not `@Nullable`.
   - `extend()` returns `Extend.START` for `STARTS` and `Extend.NONE` for `NONE`.
   - The compact constructor applies `StringUtils.processText(text, ShortA.STRIP)`, as the current
     constructor does. It throws `IllegalArgumentException` when the text is blank (check 4
     today), and when `compound` is true and the syllabic does not continue (check 6 today).
   - `Syllable withMelisma(Melisma melisma)` returns `this` when the melisma does not change.
   - `static Melisma Melisma.of(Extend extend)` returns `STARTS` for `START` and `NONE` otherwise.
     State in one sentence of its Javadoc that `extend` is not a carrier extend.
5. Write `record Carrier(Song.Script script, End end) implements Lyric`, with the nested
   `enum End { CONTINUES, STOPS }`.
   - `extend()` returns `Extend.STOP` for `STOPS` and `Extend.CONTINUE` for `CONTINUES`.
   - It has no compact constructor. Checks 1, 2, 3 and 5 of the current constructor have no
     counterpart: no record can hold the values they reject.
   - `Carrier withEnd(End end)` returns `this` when the end does not change.
   - `static End End.of(Extend extend)` returns `STOPS` for `STOP` and `CONTINUES` otherwise. State
     in one sentence of its Javadoc that `extend` is a carrier extend.
6. Delete the factory `Lyric.carrier(script, extend)`, the instance method `isCarrier()` and
   `withExtend`. A caller asks "is this a carrier" with `instanceof Lyric.Carrier`, or with a
   pattern `instanceof Lyric.Syllable syllable` when it then reads the text or the syllabic.
   Phase 8 changes the call sites.
7. Change `syllabicContinues(@Nullable Syllabic)` to take a non-null `Syllabic`. Keep the static
   `isCarrier(Extend)`, `stripCompoundMarker`, `StrippedText`, `COMPOUND_WORD_MARKER`, the legacy
   marker, `Extend` and `Syllabic` where they are. Step 4 of the pass places them.
8. Delete the sentence in the `Syllabic` Javadoc that says a carrier's syllabic is `null`. Write
   the `Lyric` type Javadoc to state the purpose of the type: a per-note lyric, either a syllable
   or a text-less carrier of a melisma. Do not describe the records' fields. Write the `Extend`
   Javadoc as the purpose of the type: the MusicXML `<extend>` value of a lyric.

## ✅ Phase 2: The run types and the position

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a self-typed run, its neighbor and index members, and the position type every chain walk will step

A line break is a gap, and words and melismas both cross it. This phase gives a run its
neighboring runs and writes the position that steps across a line edge. Phase 3 moves the chain
rules into `LyricChain`, and phase 4 rewrites the chain walks to step positions.

### Tasks

1. Before you change `dom/LyricRun.java` or `ui/component/LyricChainEditor.java`, run
   `jet_brains_find_referencing_symbols` on every member that phase 3, tasks 2 and 3, of this plan
   move, and on `LyricRun.lyricSpanEnd` and `LyricRun.LyricSpanEnd`. Write every site outside those
   two files and outside `ui/component/LyricEditor.java` to
   `plans/design-pass-9/step-2-references.md`, under the heading `## LyricRun`, one line per site:
   the file, the enclosing symbol's name path, and the member it calls. Phase 6 converts
   `LyricEditor` itself.
2. Make `LyricRun` self-typed: `public interface LyricRun<R extends LyricRun<R>> extends
   StaffElementRun`, and `public interface EditableRun<R extends EditableRun<R>> extends
   LyricRun<R>`. `Line` becomes `Line implements EditableRun<Line>`. `DetachedLyricRun` becomes
   `DetachedLyricRun implements LyricRun<DetachedLyricRun>`; phase 8 renames it.
3. Declare these abstract members on `LyricRun`, next to `modifyElement`:
   - `@Nullable R previousRun()` and `@Nullable R nextRun()`. `Line` implements them with
     `previousLine()` and `nextLine()` (`Line.java`), which return null at the ends of the song
     and for a line that is not in its song. `DetachedLyricRun` returns null from both: a run that
     belongs to no line (a clipboard fragment) has no neighbors.
   - `int indexOf(StaffElement element)`, which throws `IllegalArgumentException` when the run does
     not hold the element. `Line` implements it with `getElementIndex`. `DetachedLyricRun`
     implements it with an identity search of its list (`StaffElement` does not override
     `equals`).
4. Write `dom/LyricPosition.java`: `public record LyricPosition<R extends LyricRun<R>>(R run,
   StaffElement element)`. A position names an element of its run, so an insertion or a removal of
   another element on the run does not move it.
   - The compact constructor calls `run.indexOf(element)`, so it throws
     `IllegalArgumentException` when the run does not hold the element.
   - `static <R extends LyricRun<R>> LyricPosition<R> at(R run, int index)` builds the position of
     the element at `index`.
   - `int index()` returns `run.indexOf(element)`. A position whose element was removed throws on
     its next use.
   - `@Nullable LyricPosition<R> next()`: the next element on the same run, or else the first
     element of the first following run (through `nextRun()`) that has an element. Null when there
     is none. Skip a run with no elements.
   - `@Nullable LyricPosition<R> previous()`: the mirror of `next()`, through `previousRun()`.
   - `next()` and `previous()` step past a repeat. Editor navigation steps with them, and Tab
     moves past a repeat. The chain walks stop at a repeat (phase 4).
   - `static <R extends LyricRun<R>> @Nullable LyricPosition<R> atOrAfterGap(R run, int gapIndex)`
     and `beforeGap(R run, int gapIndex)`, for `0 <= gapIndex <= run.elementCount()`. A gap at
     `elementCount()` is an append, so `atOrAfterGap` continues into the next run, and a gap at 0
     makes `beforeGap` continue into the previous run.
   - `void modifyElement(ElementField field, Runnable mutator)`, which calls the position's own
     run's `modifyElement` at `index()`. A write to an element on another line is recorded by that
     line.
   - Equality is the record's: the same run and the same element. A loop from one position to
     another steps until the position equals the end.

   Every step bounds itself by `elementCount()`. The walks in `LyricRun` bound themselves by
   `elementCount()` in some places and by `effectiveElementCount()` in others; a terminal barline
   holds no lyric, so the two give the same answer, and the position states one bound.
5. Write `LyricPosition`'s type Javadoc as the purpose of the type only.

## ✅ Phase 3: The LyricChain class

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — moves whose shape and record conversions this phase states, into a class whose fields it states

`LyricRun<R extends LyricRun<R>>` and `EditableRun<R>` (`dom/LyricRun.java`,
`dom/EditableRun.java`) are self-typed, and `Line` is an `EditableRun<Line>`. `LyricRun` declares
`previousRun()`, `nextRun()` and `indexOf(StaffElement)`. `LyricPosition<R>`
(`dom/LyricPosition.java`) names an element of a run. This phase moves the per-script chain rules
into one class and keeps their walks as they are: an `int` loop on the chain's own run. Phase 4
rewrites the walks to step positions.

### Tasks

1. Write `dom/LyricChain.java`: `public final class LyricChain<R extends LyricRun<R>>` with
   `private final R run` and `private final Song.Script script`, and a constructor that takes both.
   Declare `LyricChain<R> lyricChain(Song.Script script)` on `LyricRun`, next to `modifyElement`.
   `Line` and `DetachedLyricRun` each implement it as `new LyricChain<>(this, script)`, so no
   default method needs a self reference. Move `LyricRun.LOG` and `trace` into `LyricChain` as
   private members. `LyricRun` declares no field after this phase. Write `LyricChain`'s type
   Javadoc as the purpose of the type only.
2. Move every per-script operation of `LyricRun` into `LyricChain`, with the script as the field
   rather than a parameter:
   `settleMelismaAcross`, `settleWordAcross`, `removeCarriersFrom`, `closeMelismaAt`,
   `backfillSyllabicAt`, `endWordAt`, `writeLyricForScript` (as `write`), `storesSameLyric`,
   `fixSuccessorSyllabic`, `reletterSyllable`, `replaceSyllabicAndCompound`,
   `previousLyricContinues`, `firstLyricBearingIndex`, `lyricBearingIndexAtOrAfter`,
   `previousLyricBearingIndex`, `previousTextBearingIndex`, `textBearingIndexAtOrAfter`,
   `isWordContinuingLyric`, `hasFollowingTextBearingLyric`, `lyricSpanEnd`,
   `adjustSuccessorAfterMelismaCarrier`, `adjustNeighborsForLyricDeletion`, `endDanglingWord`,
   `removeLyricForScript` (as `removeLyric`), `transferLyricForScript` (as `transferLyric`),
   `moveHostSyllablesToGrace`'s per-script body, `syncGraceHostMelismaForScript`,
   `setExtendForScript` (as `setMelisma`, task 3), `deriveSyllabic`, and
   `endDanglingChainsForScript`.
3. Move every model write of `ui/component/LyricChainEditor.java` into `LyricChain`, unchanged in
   what it writes: `isInsideHyphenChain`, `breakHyphenChain`, `breakMelismaChain`,
   `breakChainAtCurrentElement`, `terminatePrecedingContinueChain`, `clearForwardCarriers`,
   `buildBackwardChain`, `markMelismaCarrierRun`, `rewriteLyricExtend`, `sustainsMelisma`,
   `wordFinalSyllabic` and `lyricRowDescription`. These changes go with the move:
   - `buildBackwardChain` opens a bracket today (`line.getSong().withModification`). Delete the
     bracket from it. A `LyricChain` on a detached run has no song. The editor opens the bracket
     around the call (phase 6). It writes the chain root as
     `new Lyric.Syllable(script, text, wordFinalSyllabic(syllabic), false,
     Lyric.Syllable.Melisma.STARTS)`, and each carrier as a `Lyric.Carrier`.
   - `wordFinalSyllabic` takes a non-null `Syllabic`, and its `case null` goes.
   - `closeMelismaAt` and `rewriteLyricExtend` close a melisma on either kind: a carrier with
     `End.CONTINUES` becomes `carrier.withEnd(End.STOPS)`, and a syllable with `Melisma.STARTS`
     becomes `syllable.withMelisma(Melisma.NONE)`. A carrier keeps its kind.
   - `setExtendForScript` becomes `setMelisma(position, Melisma)`. Its callers are the grace-host
     sync, which sets the grace syllable's melisma, so it writes `syllable.withMelisma(melisma)` on
     a `Lyric.Syllable` and writes nothing when no syllable is there.
   - `adjustNeighborsForLyricDeletion` closes a preceding `CONTINUES` carrier with
     `carrier.withEnd(End.STOPS)`. `transferLyric` moves a syllable with
     `syllable.withMelisma(Melisma.NONE)`.
   - `write` builds `new Lyric.Carrier(script, Lyric.Carrier.End.of(write.extend()))` for a carrier
     and `new Lyric.Syllable(script, text, syllabic, compound,
     Lyric.Syllable.Melisma.of(write.extend()))` for a syllable.

   Delete `LyricChainEditor.java`. Its callers are all in `LyricEditor`, which phase 6 changes.
4. Keep on `LyricRun`, as default methods, the operations that act on every script. Each loops
   over the scripts and calls the chain: `scripts`, `scriptsWithWordEndIn`, `endDanglingChains`,
   `transferLyrics`, `syncGraceHostMelisma`, `repairGraceHostMelismas`, `backfillSyllabic`,
   `repairNeighborsBeforeInsertion`, `repairChainsAfterDeletion`, and the private
   `settleChainsAcross` and `scriptsOf`. `settleChainsAcross` iterates every `Song.Script`
   constant, not `scripts()`: a chain that crosses a gap at a line edge can belong to a script that
   no element of this run holds. Keep the statics `opensLyricSpan`, `pairMelisma` and
   `interruptsLyricChains`, and the type `PairMelisma`, on `LyricRun`.
5. Split `repairNeighborsAfterUntrackedInsertion` (`LyricRun.java`): its lyric half becomes a
   `LyricRun` default method `repairChainsAfterUntrackedInsertion(int insertedIndex)`. Phase 8
   moves the method itself to `EditableRun`, where it calls that lyric half and then the
   glissando half.

## ✅ Phase 4: The walks across a line break

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — every chain walk rewritten to step a position across a line edge and to stop at a repeat

The rule: **a line break is a gap, and words and melismas both cross it. A repeat ends every
chain.** An edit that interrupts a chain at a line edge settles it on both lines, exactly as it
does in the middle of a line. A chain walk stops at a repeat and at the ends of the song. A run
that belongs to no line (a clipboard fragment) has no neighbors.

`LyricChain<R>` (`dom/LyricChain.java`) holds the per-script chain operations, with `int` walks
on its own run. `LyricPosition<R>` (`dom/LyricPosition.java`) names an element of a run. Its
`next()` and `previous()` step to the neighboring run at a run's ends, through
`LyricRun.nextRun()` and `previousRun()`, and step past a repeat. `atOrAfterGap` and `beforeGap`
find the two sides of a gap, and `modifyElement` writes through the position's own run.

### Tasks

1. Write one private pair of stepping methods in `LyricChain` that every chain walk uses, in place
   of calling `next()` and `previous()` directly. It returns null when the element it reaches is
   one whose `ElementType.bearsLyricChain()` is false (a repeat), so a chain walk ends at a repeat
   in both directions. A walk that starts on a repeat ends there too. `lyricSpanEnd` already stops
   at a repeat; it uses the same pair, and its own test goes.
2. Rewrite every walk in `LyricChain` to step a `LyricPosition` with the pair from task 1, in place
   of an `int` loop bounded by the run. The five walks that return `@Nullable Integer`
   (`firstLyricBearingIndex`, `lyricBearingIndexAtOrAfter`, `previousLyricBearingIndex`,
   `previousTextBearingIndex`, `textBearingIndexAtOrAfter`) return `@Nullable LyricPosition<R>`. A
   method that reads or writes the result works on that position: it reads `position.element()`
   and writes through `position.modifyElement`, so a write lands on the line that holds the
   element. The loops that write carriers from one element to another (`buildBackwardChain`,
   `markMelismaCarrierRun`) step from position to position, so a melisma can run across a line
   break.

   Where an operation takes a gap (`settleMelismaAcross`, `settleWordAcross`, and the insertion
   and deletion repairs), find its two sides with `LyricPosition.beforeGap` and `atOrAfterGap`.

   A method that a caller enters with an index it holds takes an `int` on the chain's own run, and
   builds the position with `LyricPosition.at`. A method that a caller enters with a value from a
   walk takes the `LyricPosition<R>`. Read every caller of each method in
   `plans/design-pass-9/step-2-references.md`, in `LyricChain`, in `LyricRun` and in
   `ui/component/LyricEditor.java` before you choose.
3. Change `fixSuccessorSyllabic` to `fixSuccessorSyllabic(@Nullable LyricPosition<R> start,
    boolean predecessorContinues)`. The search for the successor includes `start`. Null means that
    no element follows, and the method writes nothing. Its callers pass:
    - `settleWordAcross`: `LyricPosition.atOrAfterGap(run, gapIndex)`.
    - `endWordAt` and `write`: the `next()` of the syllable's own position.
    - `adjustNeighborsForLyricDeletion`, when no predecessor exists: the cleared element's own
      position. Its elements before it hold no lyric in the script, and the element itself was
      cleared, so the search finds the same successor as a search from the head.
    - `endDanglingChains`: the position of the run's first element, or null when the run is empty.
4. Rewrite `lyricSpanEnd` as `LyricPosition<R> lyricSpanEnd(LyricPosition<R> opener)`, where the
    lyric at `opener` opens a span (`LyricRun.opensLyricSpan`). It walks forward from the position
    after `opener` with the pair from task 1. The span covers every element that holds no lyric in
    the script and every `CONTINUES` carrier. It ends at the first of:
    - a `STOPS` carrier, which is covered;
    - a syllable, which is not covered;
    - a repeat, which is not covered;
    - the end of the song, where the last element is covered.

    It returns the last position the span covers, or `opener` when the span covers none. Delete
    `LyricRun.LyricSpanEnd`. Phase 7 changes its two callers.
5. `endDanglingChains` ends the chains that run off the ends of a clipboard fragment's run. A
    detached run has no neighbors, so its positions step to null at both of its ends. It is
    called only on a detached run (`Fragment.capture`).
6. Rewrite the `LyricRun` and `EditableRun` type Javadoc so that it is true: `LyricRun` gives out
    one `LyricChain` per script, records each write through `modifyElement`, and gives its
    neighboring runs. Delete the sentences that say a chain stops at the run's ends, and the
    sentence that says the chain rules live on an interface because of the clipboard fragment.

## ✅ Phase 5: The new chain operations

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — three new model operations: a line deletion that settles chains, a load repair at a repeat, and the chain target

`LyricChain<R>` (`dom/LyricChain.java`) holds the per-script chain operations, and a run gives
one out with `run.lyricChain(script)`. `LyricPosition<R>` (`dom/LyricPosition.java`) names an
element of a run and steps to the neighboring line with `next()` and `previous()`. A chain walk
in `LyricChain` stops at a repeat. `LyricRun.repairChainsAfterDeletion(gapIndex,
scriptsWithWordEnd)` and `LyricRun.scriptsWithWordEndIn(range)` settle the chains across a gap.

### Tasks

1. **A line deletion settles the chains across the gap.** Write `Song.deleteLine(int lineIndex)`
   (`dom/Song.java`) as the edit that deletes a line. `removeLine` stays the structural primitive:
   `MutationReplayer` calls it for undo and redo, and a replay must repair nothing. `deleteLine`
   must be called inside a modification bracket. It:
   1. reads `scriptsWithWordEndIn` over the whole of the line it deletes, before the removal; a
      line with no elements has no scripts;
   2. calls `removeLine(lineIndex)`;
   3. when a line stands before the gap, calls `repairChainsAfterDeletion(elementCount(), scripts)`
      on it; otherwise, when a line stands after the gap, calls
      `repairChainsAfterDeletion(0, scripts)` on it.

   In `ScoreViewController.handleDelete` (`ui/component/ScoreViewController.java`), call
   `song.deleteLine(lineIndex)` in place of `song.removeLine(lineIndex)`. Write `deleteLine`'s
   Javadoc in the form of `EditableRun.deleteRange`'s: it leaves the key stranding sweep to its
   caller. Correct `removeLine`'s Javadoc to say it repairs nothing.
2. **A load repair ends every chain at a repeat.** A file saved before this pass can hold a word
   or a melisma across a repeat, which the chain walks no longer see. Write a `LyricRun` default
   method `endChainsAtRepeats()`. For each element whose type does not `bearsLyricChain()`, it
   settles the gap in front of the element and the gap after it, with no script allowed to cross
   (`settleChainsAcross(gapIndex, script -> false)`). Call it in `PlacedLoad.repair`
   (`dom/PlacedLoad.java`) for every line, after `repairGraceHostMelismas` and before
   `backfillSyllabic`, and correct the stage-order sentence of `repair`'s Javadoc.

   Report the change through the change report. Read `guides/subsystems/change-report.md` and
   `guides/conventions/strings.md` first. Add a `ChangeHeading` for lyric chains ended at a repeat,
   with its string, and report one `RecordedChange` through `Song.report` for each line where the
   repair wrote a lyric. A repair that writes nothing reports nothing.
3. **The chain target.** Write `@Nullable LyricPosition<R> nextSyllableSlot(LyricPosition<R> from)`
   on `LyricChain`: the first position after `from` where `position.run().canBearSyllableAt(
   position.index())` holds, stepping with the chain's stepping pair, so it crosses a line break
   and stops at a repeat. Null when there is none. Phase 6 uses it for the keys that continue a
   chain.

## ✅ Phase 6: Editor navigation across a line break

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the editor's targets change from an index on its line to a position in the song, and the chain keys get their own target

`LyricChainEditor` is gone. `LyricChain<R>` (`dom/LyricChain.java`) holds its operations, and
`LyricPosition<R>` (`dom/LyricPosition.java`) names an element of a run and steps to the
neighboring line with `next()` and `previous()`, past a repeat. On a `Line`, both are typed with
`Line`, so the editor gets a `LyricPosition<Line>` and opens on `position.run()` with no cast.
`LyricChain.nextSyllableSlot(from)` is the next element that can take a syllable with no repeat
between, across a line break. A chain walk in `LyricChain`, such as `previousLyricBearing`,
stops at a repeat.

The editor has two targets:

- **The navigation target**: Tab, Space, Shift-Tab, and the advance after a commit that continues
  no chain. It crosses a line break and a repeat.
- **The chain target**: `-`, `_` and the compound key. It crosses a line break and stops at a
  repeat. When no chain target exists, the key calls `reject`, as it does today at the end of a
  line.

### Tasks

1. Change `LyricTargetResolver.findNextEligibleIndex(Line, int)` and
   `findPreviousEligibleIndex(Line, int)` (`ui/component/LyricTargetResolver.java`) to take a
   `LyricPosition<Line>` and return `@Nullable LyricPosition<Line>`. They step with `next()` and
   `previous()`, and test `position.run().canBearSyllableAt(position.index())`. Rename them
   `findNextEligible` and `findPreviousEligible`. Null means there is no eligible element in the
   rest of the song. They are the navigation target.
2. In `LyricEditor` (`ui/component/LyricEditor.java`), replace the `chainEditor` field with a
   `LyricChain<Line>` field from `line.lyricChain(activeScript)`, and call the moved operations on
   it.
3. Change the editor's own `findNextEligibleIndex()` and `findPreviousEligibleIndex()` wrappers,
   `openIndexOrDismiss`, `advanceWithIndex`, `breakChainCommitAndAdvance` and
   `startMelismaOnNextElement` to carry a `@Nullable LyricPosition<Line>` in place of a
   `@Nullable Integer`. `openIndexOrDismiss` opens the next editor with
   `openOn(score, position.run(), position.element())`, so an advance past a line's last
   eligible element opens the editor on the next line.
4. Give the chain keys the chain target. `handleHyphen` (all three of its branches),
   `handleUnderscore` and `handleCompound` find the element they continue to with
   `LyricChain.nextSyllableSlot` from the editor's own position, in place of
   `findNextEligibleIndex()`. Keep the navigation target for Tab, Space, Shift-Tab and
   `advance()`.
5. Change `handleHyphen`, `handleUnderscore`, `extendChainBackward` (both overloads) and
   `replaceLyricWithMelisma` so that the element they hyphenate to, carry a melisma onto, or extend
   a chain back from may be on another line. `handleUnderscore` reads the next element's lyric
   from `position.element()`. `extendChainBackward` passes the current element's position and the
   preceding lyric's position to `LyricChain.buildBackwardChain`, and opens the modification
   bracket around that call with `line.getSong().withModification`, because `buildBackwardChain`
   opens none. `startMelismaOnNextElement` passes positions to `markMelismaCarrierRun`. A
   preceding-lyric walk that stops at a repeat returns null, and the key calls `reject`.
6. Read every other use of an element index in `LyricEditor` (`applyDismissAdjustment`,
   `commitInner`, `isInsideHyphenChain`'s caller, the placeholder derivation) and convert the
   ones that receive a value from a walk to a position. An index of the editor's own element on
   its own line stays an `int`.
7. Bring the editor into view when it opens on another line. Nothing scrolls the score today:
   `openOn` adds the editor as an overlay of the `ScoreView` and computes its bounds, and no
   caller in `src/main/java` calls `scrollRectToVisible`. Read `guides/subsystems/score-view.md`
   first, to see how the overlays, the score panel and `ScoreView`'s `scrollPane` relate. Then
   make `openOn` scroll the target line's `LineComponent` (the `lineComponent` the editor holds)
   into the viewport when it is not fully visible, before it computes the editor's bounds.

## ✅ Phase 7: The score across a line break

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the lint, the playback highlight and the redraw each read a chain that now reaches another line

`LyricChain<R>.lyricSpanEnd(LyricPosition<R> opener)` (`dom/LyricChain.java`) returns the last
position that the span opened at `opener` covers, across line breaks; it returns `opener` when
the span covers none. `LyricRun.LyricSpanEnd` and its `openAtRunEnd` are gone. A chain repair can
write on the line before or after the edited line.

### Tasks

1. **The lint.** Rewrite `MissingLyricCheck.check` (`lint/MissingLyricCheck.java`) to walk the
   song with `LyricPosition<Line>`, from the first element of the first line. Where a lyric opens a
   span, it continues from the `next()` of `lyricSpanEnd(position)`. Delete the `openIntoLine`
   carry. The violations it reports do not change.
2. **The playback highlight.** A syllable is highlighted while a note its span covers plays, on
   whatever line that note stands.
   - Give `LineInvariants.Playing` (`ui/renderer/LineInvariants.java`) the playing note's line, so
     that a `Playing` names a place in the song.
   - Rewrite `isLyricSpanPlaying` so that it answers whether stepping from the opener to
     `lyricSpanEnd(opener)` meets the playing note's position.
   - Change `PlaybackController.updatePlayingNote` (`ui/playback/PlaybackController.java`) so that
     it gives the `Playing` to every line that the span holding the playing note reaches, in any
     script: from the line of the span's opener to the line of `lyricSpanEnd(opener)`. The span
     holding a note is the one the note opens, or else the one that covers it. It clears the
     `Playing` from each line that it no longer reaches. A line whose `Playing` does not change
     does not repaint (`LineComponent.setPlaying` already compares).
   - A melisma that continues from the line before takes its color from its opener on that line:
     `LineInvariants.getLyricConnectorColor` finds it with `coveringLyricSpanOpener` on the line's
     first element.
3. **The redraw.** In `ScoreViewController.songDidChange` (`ui/component/ScoreViewController.java`),
   in the branch for a line-scoped change, build the set of lines that the notification's
   `LineScopedMutation`s touch, as `linesReached` builds the tie reach. Invalidate those lines, the
   tie reach and the key-move reach. When no mutation is line-scoped, invalidate every line, as
   the branch does today when `getLine()` is null. Correct the comment above the branches
   (`:463–466`), which says a line-scoped change reaches one line, or two for a tie, and the
   comment on the early `break`.

## ✅ Phase 8: Call sites and the smaller moves

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — call sites and moves whose shape phases 1 to 7 decided

Phases 1 to 7 decided the types: `Lyric` is a sealed interface with the records `Lyric.Syllable`
and `Lyric.Carrier`; `LyricRun<R>` and `EditableRun<R>` are self-typed; the per-script chain
operations are on `LyricChain<R>`, which `run.lyricChain(script)` gives out; a walk returns a
`LyricPosition<R>`. `plans/design-pass-9/step-2-references.md` lists the call sites of the members
that phases 1 to 3 deleted or moved.

### Tasks

1. **The `Lyric` call sites.** Convert every site under `## Lyric` in
   `plans/design-pass-9/step-2-references.md`. Then run `jet_brains_find_referencing_symbols` on
   `Lyric`, `Lyric.Syllable` and `Lyric.Carrier` for the sites the file does not list. At each
   site:
   - `lyric.isCarrier()`, `lyric.syllabic() == null`, and `extend == STOP || extend == CONTINUE`
     on a stored lyric become `lyric instanceof Lyric.Carrier`.
   - A read of `text()`, `syllabic()` or `compound()` becomes a pattern
     `lyric instanceof Lyric.Syllable syllable` and a read from `syllable`. Where the old code read
     a carrier's empty text or null syllabic as "no text" or "does not continue", the pattern's
     false branch gives that answer.
   - `new Lyric(script, text, extend, syllabic, compound)` becomes
     `new Lyric.Syllable(script, text, syllabic, compound, Lyric.Syllable.Melisma.of(extend))`, and
     `Lyric.carrier(script, extend)` becomes
     `new Lyric.Carrier(script, Lyric.Carrier.End.of(extend))`.
   - `lyric.withExtend(extend)` becomes `syllable.withMelisma(...)` or `carrier.withEnd(...)` on
     the matching pattern.
2. **The two readers.** `NoteMapper.mapLyric` (`io/musicxml/NoteMapper.java`) builds a
   `Lyric.Carrier` for a carrier extend and a `Lyric.Syllable` otherwise, and keeps its drop of a
   blank syllable. `StaffElementIO` (`io/StaffElementIO.java`, the `XML_LYRIC` branch) builds a
   `Lyric.Carrier` for a carrier extend, and does not pass the text it read. When that text is not
   blank, it logs a warning with `LOG.warn`, as the same branch does when it drops a blank
   syllable. A damaged legacy file whose carrier holds text then loads, with the carrier and
   without the text. Both readers choose the record with `Lyric.isCarrier(extend)` and convert
   with `Lyric.Carrier.End.of` and `Lyric.Syllable.Melisma.of`.
3. **The chain call sites.** Convert every site under `## LyricRun` in
   `plans/design-pass-9/step-2-references.md`. Change each call `line.x(i, script)` to
   `line.lyricChain(script).x(i)`, or to the position form that `LyricChain` declares. The sites
   include `ScoreViewController.handleDelete` (`ui/component/ScoreViewController.java`),
   `GraceModeManager`, `SlideOperations`, `Fragment`, `PlacedLoad` and the test tree.
4. **The glissando repair.** Move `removeGlissandoInto` and `repairNeighborsAfterInsertion` (both
   overloads) from `LyricRun` to `EditableRun`, unchanged. Move
   `repairNeighborsAfterUntrackedInsertion` to `EditableRun`: it calls the `LyricRun` default
   `repairChainsAfterUntrackedInsertion(insertedIndex)`, and then
   `repairNeighborsAfterInsertion(insertedIndex, insertedRun)`. `insertRun` and `deleteRange` call
   them as before. `LyricRun` no longer mentions a glissando; correct its Javadoc.

   Change `LyricRun.repairChainsAfterUntrackedInsertion` so that it settles the gap in front of
   the inserted element (`insertedIndex`) and the gap after it (`insertedIndex + 1`), each with
   `settleChainsAcross(gapIndex, script -> false)`. It runs after the element is on the run. A
   chain walk that starts on a repeat ends there, so the gap in front alone leaves open the chain
   after an inserted repeat. For an inserted element that is not a repeat, the second settle
   writes nothing.
5. **The append skips.** In `AcceptedInsertion.land`
   (`ui/component/score/AcceptedInsertion.java`), replace the hand-built sequence with
   `line.insertRun(index, List.of(element))`. Delete the `appends` field and `appends()`. In
   `GraceModeManager` (`ui/edit/GraceModeManager.java`), delete the `insertionRepairsOwed` field,
   its two assignments, and the `if` around `line.repairNeighborsAfterUntrackedInsertion`, so the
   deferred repairs always run. Correct the comment in `enterGraceNote` that says the repairs are
   owed only on an insertion that is not an append. `PreviewElementInserter.PreviewClick.appends()`
   is a different method; do not change it.
6. **The rename.** Rename `DetachedLyricRun` to `DetachedRun` with `jet_brains_rename`
   (`rename_in_comments: false`). Then run `git status --porcelain | grep -v '\.java$'` and restore
   every Markdown change under `plans/` with `Edit`, never with git. Rewrite its type Javadoc: a
   run over a bare list of elements that belongs to no line, which has no neighbors and records
   nothing.
7. **The declared types.** Run `jet_brains_find_referencing_symbols` on `LyricRun` and
   `EditableRun`. Give a type argument to every declared-type use that is not a static call or a
   nested-type reference (`LyricRun.pairMelisma`, `LyricRun.PairMelisma` need none). Do not
   write a raw type and do not suppress an unchecked warning.
8. **The test tree.** Change the test sources only so that they compile against the new types:
   `src/test/java/songscribe/dom/LyricRunTest.java`, `StaffElementRunTest.java`,
   `StrandedKeyChangeTest.java`, `LineDeletionTest.java`, `SongLoadTest.java`,
   `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java`, and every other test class that
   the references file and the searches in tasks 1, 3 and 6 name. Change no assertion and no
   expected value, with one exception: in `LyricRunTest`, delete
   `testASpanEndsAtTheFirstOfItsFourEnds`, `spanEndCases`, `SpanEndCase`, and the members that only
   they use. They test the per-run `LyricSpanEnd`, which phase 4 deleted. Step 6 of the pass
   proposes the cases for the new `lyricSpanEnd`.

## ✅ Phase 9: The commit intent and the hyphen into the next line

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a defect fix in the commit path and a new layout rule with a new layout width

`Lyric` is a sealed interface with the records `Lyric.Syllable` and `Lyric.Carrier`
(`dom/Lyric.java`). `LyricChain.write` (`dom/LyricChain.java`) writes a lyric from a
`LyricWrite`.

### Tasks

1. **One commit intent.** In `LyricEditor` (`ui/component/LyricEditor.java`), delete the nested
   record `CommitIntent`. `ensureLyricFits` and `commitInner` build a
   `LyricWrite(commitText(), extend, syllableEnd)` and read `isCarrier()`, `continuesIntoNext()`
   and `compound()` from it. `deriveProbeSyllabic` takes the `LyricWrite` and returns `BEGIN` when
   `continuesIntoNext()` and `SINGLE` otherwise; it is called only for a syllable.
   `ensureLyricFits` builds the probe as a `Lyric.Carrier` when `isCarrier()` and as a
   `Lyric.Syllable` otherwise. `ensureLyricFits` skips the probe when `write.erases()` is true, in
   place of its test `text.isEmpty() && !intent.wantsCarrier()`. This fixes a defect:
   whitespace-only text in the field (a pasted space, or U+3000 from an input method) made the
   probe constructor throw on every commit path. Delete the comments that warn that the two
   derivations can disagree: in `LyricChain.write` and in the `CommitIntent` Javadoc.
2. **A hyphen into the next line.** Read `guides/subsystems/line-layout.md` and
   `guides/concepts/line-layout.md` first. In `LyricLayoutBuilder.emitDanglingHyphen`
   (`layout/LyricLayoutBuilder.java`), when no column after the hyphen can bear a syllable, the
   hyphen's next syllable is on the next line. Add a `LyricConnectorLayout.Kind.HYPHEN` connector
   in place of the `LOG.error`, so the renderer draws it with `drawHyphens`, the same algorithm it
   uses between two syllables: one hyphen, or several when the space is wide.
   - It starts at the syllable's end (`hyphen.startXSs()`).
   - It ends at the line's exit limit. The exit limit is where a tie's half exiting the line
     stops: `LayoutEngine.lineExitLimitXSs`, the staff's right end or the left edge of a closing
     barline flush with it. `LayoutEngine.buildLyricLayout` passes it to `LyricLayoutBuilder.build`
     in `LyricLayoutBuilder.LineEdges`, with the leading continuation flag.
   - The score clips everything past the end of the staff, so spacing keeps room for the hyphen.
     In `HorizontalSpacingCalculator.trailingReservationSs`, the end of the staff acts as a
     neighbor with no lyric, as a barline does for the collision floor. The trailing reservation
     is the larger of the last column's glyph reservation and its syllable's right reach plus the
     gap it keeps to the next syllable, which is one hyphen width for a syllable that opens a
     hyphen. Share the gap selection with `lyricGapRequirementSs`. The lyric editor refuses a
     syllable that does not fit through `LyricEditFitCalculator`, which runs the same solve.

   Read every reader of `Kind.HYPHEN` and `Kind.DANGLING_HYPHEN` (`LyricConnectorRenderer`,
   `clampExtendersToFollowingSyllable`) and confirm none of them reads a `HYPHEN` as ending at a
   syllable box. The next line draws nothing in front of its first syllable. Rewrite the method's
   Javadoc: a hyphen with no syllable after it on the line continues onto the next line. Delete
   `LOG` if nothing else reads it.
3. **A melisma into the next line.** A melisma still open at the end of a line continues onto the
   next line, so `LyricLayoutBuilder.danglingExtender` ends it at the exit limit. Delete the walk
   that ended it at the last carrying column.
   - A syllable starts a melisma line when it opens a melisma and no hyphen. Write that test once,
     as `LyricLayoutBuilder.opensExtender`, and use it in layout and in spacing.
   - In `HorizontalSpacingCalculator.trailingReservationSs`, the gap after a last syllable that
     starts a melisma line is at least `LyricLayoutBuilder.MIN_MELISMA_LENGTH_SS`.
   - `LyricLayoutBuilder.LineEdges` carries `entryXSs`, the staff header's right edge
     (`HorizontalSpacingCalculator.calculateHeaderRightEdgeSs`). A melisma continued from the line
     before starts `LyricLayoutBuilder.MELISMA_CONTINUATION_GAP_SS` past it. That constant has the
     value of the tie's `LayoutEngine.NOTE_HEAD_GAP_SS` and is kept separate from it.

## ✅ Phase 10: Guides

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — membership and two rules, from types that now exist

### Tasks

1. Read `guides/conventions/guides.md` before you change a guide.
2. In `guides/subsystems/lyrics.md`, update the membership: add `LyricChain` and `LyricPosition`,
   rename `DetachedLyricRun` to `DetachedRun`, and remove `LyricChainEditor`. Change the entry
   point line to read `LyricChain` first. Change the third rule to say that a repair of a syllabic
   or a melisma chain is written on `LyricChain`, never at a call site. Add a rule: a word and a
   melisma cross a line break and never cross a repeat, so the keys that continue a chain stop at
   a repeat, and Tab does not.
3. In `guides/concepts/lyrics.md`, read each concept against the code. "Modeled by
   `Lyric.Syllabic`" stays true. Where the melisma chain is "Modeled by `Lyric.Extend`", it is now
   modeled by `Lyric.Syllable.Melisma` and `Lyric.Carrier.End`; correct it. Change nothing that is
   still true.

## ✅ Phase 11: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — runs the project's commands, fixes the errors whose fix the earlier phases already decided, and reports the rest

### Tasks

1. Run `./scripts/compile.sh --test`. It must report SUCCESS. Fix an error when its fix follows
   from the types phases 1 to 9 wrote: a call site still on an old signature, a missing type
   argument, a missing pattern. Report an error, with file and line, and do not fix it, when its
   fix needs a cast, a raw type, an `@SuppressWarnings`, a `@Nullable` the design did not give,
   or a new member on any type. Compile again after each round of fixes.
2. List the test classes that reference `Lyric`, `LyricRun`, `LyricChain`, `LyricPosition`,
   `DetachedRun`, `EditableRun`, `Song.deleteLine`, `Song.removeLine`, `LyricLayoutBuilder`,
   `MissingLyricCheck` and `LyricTargetResolver`, with `jet_brains_find_referencing_symbols`
   restricted to `src/test/java`. Run `./scripts/test.sh <those classes>`. It must be green.
3. A failing assertion that encodes the old rule (a chain that ends at a line edge, or a chain
   that crosses a repeat) is reported to the user with the test name and the assertion. Do not
   rewrite it. The user decides at step 6 of the pass.

## ✅ Phase 12: Verification

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — runs named tests, and the user does the manual checks

### Tasks

1. Run `./scripts/test.sh LyricChainTest LyricTargetResolverTest LyricRunTest LineDeletionTest
   LyricLayoutBuilderTest MusicXmlLyricChainTest`. It must be green.
2. Ask the user for approval, then run `./scripts/test.sh e2e LyricEditorAcrossLineBreakTest`. It
   must be green.
3. Ask the user to run `./scripts/run.sh` and to do checks 1 to 5 in
   `src/test/manual/songscribe/ui/component/LyricEditor.md`. Record here the date, the build, and
   Pass or Fail for each check number. For a failure, record the gesture, what was expected and
   what was seen.
4. A test or a check that fails goes back to the phase whose code it is in.

### Results

2026-11-30, branch `design-pass-9`, uncommitted working tree:

- Tasks 1 and 2: Pass.
- Checks 1 to 5: Pass.
