# Design pass 9, step 4: extraction and placement

Paths are under `src/main/java/songscribe/` unless they start with `src/`, `plans/` or `guides/`.
Use the Serena `jet_brains_*` tools for all Java exploration and refactoring, as
`.claude/rules/serena.md` states. Pass `rename_in_comments: false` to every `jet_brains_rename`, and
after each rename read the prose diff (`git status --porcelain | grep -v '\.java$'`) and restore any
plan or findings file that records history. Use `Edit` for code changes. Do not commit. Do not
compile or run tests before Phase 7.

Every phase ends with one snapshot, in one Bash call from the worktree root:

```bash
git add -A && git stash store -m "design pass 9: step 4, phase N" "$(git stash create)"
```

with `N` set to the phase number.

When you move a member, its Javadoc moves with it. Correct any sentence in it that the move makes
false, and write no new contract text: step 5 of the pass writes contracts.

## Status Dashboard

| Phase | Description | Status |
|-------|-------------|--------|
| 0 | [References](#-phase-0-references) | ✅ Complete |
| 1 | [Lyric value operations](#-phase-1-lyric-value-operations) | ✅ Complete |
| 2 | [The walks on LyricPosition](#-phase-2-the-walks-on-lyricposition) | ✅ Complete |
| 3 | [Chain repairs and their callers](#-phase-3-chain-repairs-and-their-callers) | ✅ Complete |
| 4 | [The stored lyric](#-phase-4-the-stored-lyric) | ✅ Complete |
| 5 | [The test tree](#-phase-5-the-test-tree) | ✅ Complete |
| 6 | [Guides](#-phase-6-guides) | ✅ Complete |
| 7 | [Gate](#-phase-7-gate) | ✅ Complete |
| 8 | [Manual verification](#-phase-8-manual-verification) | ✅ Complete |

## ✅ Phase 0: References

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — a mechanical reference sweep

### Tasks

1. Create `plans/design-pass-9/step-4-references.md`. For each member below, run
   `jet_brains_find_referencing_symbols` and write one line per reference in production and in
   tests: the file, the referencing symbol's name path, and the member referenced. Group the lines
   under one heading per member. Include Javadoc `{@link}` references. Leave out references in
   `plans/`.
   - `dom/Lyric.java`: `Lyric/Syllabic`, `Lyric/Extend`, `Lyric/stripCompoundMarker`,
     `Lyric/StrippedText`, `Lyric/COMPOUND_WORD_MARKER`, `Lyric/LEGACY_COMPOUND_WORD_MARKER`,
     `Lyric/COMPOUND_WORD_MARKERS`, `Lyric/Syllable/sustainsMelisma`,
     `Lyric/Carrier/sustainsMelisma`.
   - `dom/SyllableEnd.java`: `SyllableEnd/startsMelisma`.
   - `dom/LyricRun.java`: `LyricRun/opensLyricSpan`, `LyricRun/PairMelisma`,
     `LyricRun/moveHostSyllablesToGrace`, `LyricRun/syncGraceHostMelisma`, `LyricRun/scripts`.
   - `dom/LyricChain.java`: `LyricChain/removeLyric`, `LyricChain/adjustNeighborsForLyricDeletion`,
     `LyricChain/clearForwardCarriers`, `LyricChain/breakChainAtCurrentElement`,
     `LyricChain/hyphenChainPredecessor`, `LyricChain/breakMelismaChain`,
     `LyricChain/nextSyllableSlot`, `LyricChain/write`.
   - `ui/component/LyricTargetResolver.java`: `LyricTargetResolver` and each of its methods.
   - `io/musicxml/SyllabicMapping.java`: `SyllabicMapping/continuesWord`.
   - `io/StaffElementIO.java`: `StaffElementIO/StaffElementReader/syllableContinuesWord`,
     `StaffElementIO/parseExtendType`.
   - `io/musicxml/LyricBuilder.java`: `LyricBuilder/syllableText`.
2. Snapshot.

## ✅ Phase 1: Lyric value operations

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — moves and call-site updates whose shapes are
decided below

### Tasks

1. Move `Lyric.Syllabic` (`dom/Lyric.java`) to a top-level enum `songscribe.dom.Syllabic` in
   `dom/Syllabic.java`, with the constants `SINGLE`, `BEGIN`, `MIDDLE`, `END` in that order. Use
   `jet_brains_move`. Every reference `Lyric.Syllabic` becomes `Syllabic`. Add
   `public boolean continuesWord()`: true for `BEGIN` and `MIDDLE`, false for `SINGLE` and `END`,
   written as an exhaustive `switch` over `this` with no `default`, so that a new constant fails to
   compile.
2. In `dom/SyllableEnd.java`, add `public boolean opensLyricSpan()`: true for `MELISMA`,
   `CONTINUES` and `CONTINUES_COMPOUND`, false for `WORD_END`, as an exhaustive `switch` with no
   `default`.
3. In `dom/Lyric.java`, add to the sealed interface `Lyric`:
   - `Lyric withMelismaClosed()`. `Syllable` returns `withEnd(SyllableEnd.WORD_END)` when
     `sustainsMelisma()`, else `this`. `Carrier` returns `withEnd(Lyric.Carrier.End.STOPS)` when
     `sustainsMelisma()`, else `this`.
   - `boolean opensLyricSpan()`. `Syllable` returns `end.opensLyricSpan()`. `Carrier` returns
     false.
4. In `Lyric.Syllable`, make `sustainsMelisma()` return `end.startsMelisma()`. `Lyric.Carrier`'s
   `sustainsMelisma()` stays `end == End.CONTINUES`.
5. In `dom/LyricChain.java`, delete the private static `withMelismaClosed(Lyric)`. Each of its
   callers (`closeMelismaAt`, `moveHostSyllableToGrace`, `rewriteLyricExtend`) calls
   `lyric.withMelismaClosed()` on its own lyric.
6. Delete the static `LyricRun.opensLyricSpan(Lyric)` (`dom/LyricRun.java`). Its one caller,
   `LyricChain.lyricSpan`, tests `lyric.opensLyricSpan()`.
7. Move the enum `LyricRun.PairMelisma` into `dom/GracePairLyrics.java` as
   `GracePairLyrics.PairMelisma`, with `jet_brains_move`. Its readers are `GracePairLyrics`,
   `layout/LyricLayoutBuilder.java` and `layout/HorizontalSpacingCalculator.java`; fix their
   imports.
8. Write each test whether a lyric sustains a melisma as `sustainsMelisma()`:
   - In `GracePairLyrics.pairMelisma`, the test `syllable.end() == SyllableEnd.MELISMA` becomes
     `syllable.sustainsMelisma()`.
   - In `LyricChain.establishPairMelisma`, `syllable.end() != SyllableEnd.MELISMA` becomes
     `!syllable.sustainsMelisma()`.
   - In `LyricChain.lyricSpanEnd`, the case `Lyric.Carrier carrier when carrier.end() ==
     Lyric.Carrier.End.CONTINUES` becomes `when carrier.sustainsMelisma()`.
   - Leave every `end() == Lyric.Carrier.End.STOPS` test as it is: it asks whether a carrier closes
     a melisma.
   - Leave `SyllableEnd.startsMelisma()` and its readers `Song.getLyricsText` and
     `LyricBuilder.addLyrics` as they are: each holds a `SyllableEnd`, not a `Lyric`.
9. Add `public List<Song.Script> lyricScripts()` to `dom/StaffElement.java`: the script of each
   lyric that `getLyrics()` returns, in that order. Delete the private static
   `LyricRun.scriptsOf(StaffElement)`; its callers in `LyricRun` (`syncGraceHostMelisma`,
   `moveHostSyllablesToGrace`, `scripts`) call `element.lyricScripts()`.
10. Snapshot.

## ✅ Phase 2: The walks on LyricPosition

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — the target shape is decided below; the work is
moving statics to instance methods and redirecting callers

### Tasks

1. In `dom/LyricPosition.java`, add these instance methods. Each is a function of the position
   alone:
   - `public boolean carriesChain()`: `element.getType().bearsLyricChain()`.
   - `public @Nullable LyricPosition<R> nextInChain()`: null when this position does not carry a
     chain; otherwise `next()`, or null when that is null or does not carry a chain.
   - `public @Nullable LyricPosition<R> previousInChain()`: the same with `previous()`.
   - `public boolean canBearSyllable()`: `run.canBearSyllableAt(index())`.
   - `public boolean isPairedGraceNote()`: `run.isPairedGraceNote(index())`.
   - `public LyricPosition<R> melismaStop()`: the body of the private static
     `LyricChain.melismaStopAt(LyricPosition)`, with its Javadoc. Keep its
     `hostIndex < run.elementCount()` test as it is; step 5 judges it.
2. Add a public enum `AtRepeat` in `dom/AtRepeat.java` with the constants `STOP` and `CROSS`. Its
   type Javadoc: what a walk along the lyrics does when it reaches a repeat. `STOP`: the walk ends
   there, as a word or a melisma does. `CROSS`: the walk steps over it.
3. Add to `LyricPosition`:
   - `public @Nullable LyricPosition<R> nextSyllableSlot(AtRepeat atRepeat)`: the first position
     after this one, on whatever line it is, that `canBearSyllable()`. It steps with
     `nextInChain()` for `STOP` and with `next()` for `CROSS`, chosen by an exhaustive `switch`
     over `atRepeat`. It returns null when the steps run out first.
   - `public @Nullable LyricPosition<R> previousSyllableSlot(AtRepeat atRepeat)`: the same,
     stepping with `previousInChain()` and `previous()`.

   Write the step choice once, in one private method that takes the direction and `atRepeat`, so
   that the two walks share one loop body.
4. In `dom/LyricChain.java`:
   - Delete the private statics `stepForward`, `stepBackward`, `carriesChain` and `melismaStopAt`.
     Every caller, including `Span.covers`, calls `position.nextInChain()`,
     `position.previousInChain()`, `position.carriesChain()` or `position.melismaStop()`.
   - Keep the private `step(position, direction)` and `inChain(position)`, written on the new
     methods.
   - `stopsOnPairedGrace` calls `position.isPairedGraceNote()`. `markMelismaCarrierRun` calls
     `position.canBearSyllable()`.
   - Delete `LyricChain.nextSyllableSlot(LyricPosition)`. `forwardStretch` calls
     `current.nextSyllableSlot(AtRepeat.STOP)`.
5. In `ui/component/LyricEditor.java`:
   - The private `nextSyllableSlot()` returns `position().nextSyllableSlot(AtRepeat.STOP)`. It
     serves the `-`, `=` and `+` keys.
   - The private `findNextEligible()` returns `position().nextSyllableSlot(AtRepeat.CROSS)`, and
     `findPreviousEligible()` returns `position().previousSyllableSlot(AtRepeat.CROSS)`. They serve
     Space, advance, retreat and the move after `_`.
   - In `startMelismaOnNextElement`, `LyricTargetResolver.findNextEligible(next)` becomes
     `next.nextSyllableSlot(AtRepeat.CROSS)`.
6. Snapshot.

## ✅ Phase 3: Chain repairs and their callers

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — extractions, deletions and renames whose
shapes are decided below

### Tasks

1. In `dom/LyricChain.java`, replace the loop body of `clearForwardCarriers(index)` with
   `removeCarriersFrom(at(index).nextInChain())`. `removeCarriersFrom` takes a
   `@Nullable LyricPosition<R>` already and starts with `inChain`.
2. Delete `LyricChain.rewriteLyricExtend`. `terminatePrecedingContinueChain` calls
   `closeMelismaAt(back)`.
3. In `LyricChain.adjustNeighborsForLyricDeletion`, the two carrier cases become one:
   `case Lyric.Carrier _ -> closeMelismaAt(back);`. Delete the trace call of the old `CONTINUES`
   case.
4. Rename in `LyricChain`, with `jet_brains_rename`:
   - `breakChainAtCurrentElement` to `breakChainAt`.
   - `terminatePrecedingContinueChain` to `closeMelismaBefore`.
   - The parameter `currentIndex` to `index` in `breakChainAt`, `closeMelismaBefore`,
     `hyphenChainPredecessor`, `breakMelismaChain` and `clearForwardCarriers`.
5. Make `LyricChain.removeLyric` package-private.
6. Add `public void deleteLyric(int index)` to `LyricChain`. It calls `removeLyric(index)` and then
   `adjustNeighborsForLyricDeletion(index)`. Its Javadoc: "Must be called inside a modification
   bracket." In `ui/component/ScoreViewController.java`, `handleDelete`'s bracket body becomes
   `line.lyricChain(script).deleteLyric(index);`, in place of the `modifyElement` call and the
   `adjustNeighborsForLyricDeletion` call.
7. Move into `LyricChain.write(index, write)` the two rules that
   `LyricEditor.commitInner` (`ui/component/LyricEditor.java`) applies around its call:
   1. Before the write: when the element's lyric for the script sustains a melisma and the lyric
      the write stores does not (an `Erase`, or a `Stored` whose `lyric(script)` does not
      `sustainsMelisma()`), call `clearForwardCarriers(index)`.
   2. After the write: when `run.isPairedGraceNote(index)`, call `run.syncGraceHostMelisma(index)`.

   In `commitInner`, delete the two early returns (the stored lyric equals the new one; nothing
   typed on an element with no lyric), the `clearForwardCarriers` block and the
   `isPairedGraceNote` block. Delete the local `newLyric` when nothing reads it. The placeholder
   branch at the top of `commitInner` stays as it is. Move the trace message of each moved block
   into `write` with it.
8. Add to `dom/LyricRun.java` a default method `normalizeGracePair(int graceIndex)`: it calls
   `moveHostSyllablesToGrace(graceIndex)` and then `syncGraceHostMelisma(graceIndex)`. Its Javadoc:
   "Must be called inside a modification bracket." `repairGraceHostMelismas` calls it in its loop.
   In `ui/edit/GraceModeManager.java`, `enterGraceNotePaired` calls
   `line.normalizeGracePair(graceNoteIndex)` in place of the `if (connectNext)` block that calls
   `moveHostSyllablesToGrace` and the `syncGraceHostMelisma` call after it. Keep one comment above
   the call that states why it runs after the glissando is set: the pair must be established for
   the sync to converge.
9. In `LyricRun.scripts`, change the loop bound from `effectiveElementCount()` to
   `elementCount()`.
10. Add to `dom/StaffElementRun.java` a default method
    `default @Nullable Integer syllableHolderIndex(int index)` with the body of
    `LyricTargetResolver.resolveLyricTarget(line, index)`, written on `this`. Move its Javadoc with
    it. Redirect each caller of `resolveLyricTarget` (in `ui/component/LyricEditor.java`,
    `ui/component/ScoreView.java`, `ui/action/EditLyricAction.java` and
    `ui/component/score/LineComponent.java`) to `line.syllableHolderIndex(index)`.
11. Delete `ui/component/LyricTargetResolver.java`. Phase 2 removed the callers of its walks, and
    task 10 removed the callers of `resolveLyricTarget`; confirm with
    `jet_brains_find_referencing_symbols` that no production reference is left before you delete.
12. Snapshot.

## ✅ Phase 4: The stored lyric

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — a new type whose shape and rules are stated
below, and the two readers and the writer redirected to it

### Tasks

1. Create `io/StoredLyric.java`: `public final class StoredLyric` with a private constructor. Its
   type Javadoc: how both file formats store a lyric, and the decode of a stored lyric into a
   `Lyric`. Add the nested functional interface
   `public interface SyllabicReader<E extends Exception> { Syllabic read() throws E; }`, where
   `Syllabic` is `songscribe.dom.Syllabic`. Its Javadoc: reads the stored syllabic of a syllable;
   the decode calls it only for a syllable, because a stored carrier has no syllabic.
2. Move into `StoredLyric`, from `dom/Lyric.java`, with `jet_brains_move` where it can move a
   nested type, and by hand otherwise:
   - The enum `Extend` (`NONE`, `START`, `STOP`, `CONTINUE`) as `StoredLyric.Extend`, with its
     Javadoc.
   - `COMPOUND_WORD_MARKER`, `LEGACY_COMPOUND_WORD_MARKER` and `COMPOUND_WORD_MARKERS`, as
     `public static final` fields with their Javadoc.
   - `stripCompoundMarker(String)` and the record `StrippedText`, as private members: after task 3
     only `StoredLyric` calls them.

   `Lyric` then holds `script()`, `sustainsMelisma()`, the two methods from Phase 1, `Syllable` and
   `Carrier`. Delete its `java.util.List` import if nothing uses it.
3. Add to `StoredLyric`
   `public static <E extends Exception> @Nullable Lyric toLyric(Song.Script script, Extend extend,
   String text, SyllabicReader<E> syllabicReader) throws E`. It applies, in this order:
   1. `extend == STOP` gives `new Lyric.Carrier(script, Lyric.Carrier.End.STOPS)`, and
      `extend == CONTINUE` gives `new Lyric.Carrier(script, Lyric.Carrier.End.CONTINUES)`. The
      reader is not called.
   2. Otherwise call `syllabicReader.read()` once. When the result `continuesWord()`, strip a
      trailing compound marker from `text`; the marker makes the syllable compound.
   3. `SyllableText.of(text)` null gives null.
   4. The end is `CONTINUES_COMPOUND` for a compound syllable that continues its word,
      `CONTINUES` for any other syllable that continues its word, `MELISMA` when `extend ==
      START`, and `WORD_END` otherwise.

   Its Javadoc states that null means the stored text is blank, so the caller drops the syllable.
4. Add `public static String storedText(Lyric.Syllable syllable)` to `StoredLyric`: the body of
   `LyricBuilder.syllableText` (`io/musicxml/LyricBuilder.java`), which appends
   `COMPOUND_WORD_MARKER` to the text of a syllable whose `end().isCompound()`. Delete
   `LyricBuilder.syllableText`; its callers call `StoredLyric.storedText(syllable)`.
5. In `io/musicxml/SyllabicMapping.java`, replace `continuesWord(String token)` with
   `static Syllabic forToken(String token) throws MusicXmlReader.InvalidFormatException`: each of
   the four `SYLLABIC_*` tokens gives its `Syllabic`, and any other token throws
   `InvalidFormatException` with the message the old method used. Keep its Javadoc, corrected to
   the new return. `forExtendType` returns `StoredLyric.Extend`.
6. In `io/musicxml/NoteMapper.java`, `mapLyric` keeps its loop that collects the syllabic token and
   the text. Then:
   - The extend is `StoredLyric.Extend.NONE` when `pmLyric.getExtend()` is null, else
     `SyllabicMapping.forExtendType(pmExtend.getType())`.
   - It calls `StoredLyric.toLyric(script, extend, text, () ->
     SyllabicMapping.forToken(syllabicToken))`. When the result is null, it logs the warning it logs
     today ("Dropping blank lyric syllable for script {}") and returns null. Otherwise it returns
     the result.
   - Delete the code that the record replaces.
7. In `io/StaffElementIO.java`:
   - Replace `StaffElementReader.syllableContinuesWord()` with a private `Syllabic
     storedSyllabic()`: `"begin"` gives `BEGIN`, `"middle"` gives `MIDDLE`, `"end"` gives `END`,
     and any other value gives `SINGLE`. Keep the comment that an absent `<syllabic>` reads as
     single.
   - In the lyric branch of `endElement11`, keep the `script == null` branch and the warning for
     text on a carrier. Then call `StoredLyric.toLyric(script, lyricExtend, lyricText,
     this::storedSyllabic)`. When the result is null, log the warning it logs today ("Dropping blank
     lyric syllable for lyric number {}"); otherwise `element.putLyric(lyric)`. Delete the code
     that the record replaces.
   - The field `lyricExtend` and `parseExtendType` use `StoredLyric.Extend`.
8. Snapshot.

## ✅ Phase 5: The test tree

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — redirects existing tests to the moved members

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md` first. Write no
new test case: a case the moves leave with nothing to test is deleted and listed under task 4, and a
case that needs a new test is listed there too.

### Tasks

1. Redirect every test reference that Phases 1–4 moved or renamed. Use
   `plans/design-pass-9/step-4-references.md` for the test lines. The moves are:
   - `Lyric.Syllabic` to `Syllabic`, and `Lyric.Extend` to `StoredLyric.Extend` (in `LyricNotes`,
     `LyricRunTest`, `LyricChainTest`, `LineTest` and `e2e/LyricEditorAcrossLineBreakTest`).
   - `LyricRun.PairMelisma` to `GracePairLyrics.PairMelisma`.
   - `Lyric.stripCompoundMarker`, the compound-marker constants and `LyricBuilder.syllableText` to
     `StoredLyric`.
   - `SyllabicMapping.continuesWord` to `SyllabicMapping.forToken`.
   - `LyricChain.breakChainAtCurrentElement` to `breakChainAt`,
     `terminatePrecedingContinueChain` to `closeMelismaBefore`, and `LyricChain.nextSyllableSlot`
     to `LyricPosition.nextSyllableSlot(AtRepeat.STOP)`.
   - `LyricTargetResolver.resolveLyricTarget(line, index)` to `line.syllableHolderIndex(index)`.
2. Move `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` to
   `src/test/java/songscribe/dom/LyricPositionTest.java`, class `LyricPositionTest`. Its two
   parameterized tests call `from.nextSyllableSlot(AtRepeat.CROSS)` and
   `from.previousSyllableSlot(AtRepeat.CROSS)` in place of `findNextEligible` and
   `findPreviousEligible`. Keep its cases, its table and its helpers as they are.
3. A test that called `LyricChain.write` and asserted only on the written element keeps its
   assertions: `write` now also clears the carriers of a dropped melisma and syncs a paired grace
   note. When a case's expected state changes because of that, do not edit the expectation: list
   the case under task 4.
4. Add to the *Findings raised* list of `plans/design-pass-9/record.md` one `**→ Step 6.**` line
   per case that task 1 or task 3 left with nothing to test, with a changed expectation, or that
   wants a new test, each with its test class and method. Add one line that states that no test
   covers `nextSyllableSlot` and `previousSyllableSlot` with `AtRepeat.STOP`, and none covers
   `StoredLyric.toLyric` directly.
5. Snapshot.

## ✅ Phase 6: Guides

**Status:** Complete  <br>
**Recommended model/effort:** Haiku, low effort — one membership line

### Tasks

1. Read `guides/conventions/guides.md`. In `guides/subsystems/lyrics.md`, add `StoredLyric` to the
   `## Membership` list, after `LyricBuilder`. Change nothing else.
2. Snapshot.

## ✅ Phase 7: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — fix what the compile and the tests report

### Tasks

1. Run `./scripts/compile.sh --test` from the worktree root. It must report SUCCESS. Fix every
   error in the code that Phases 1–5 wrote, to the shape those phases state.
2. Run, from the worktree root:

   ```bash
   ./scripts/test.sh LyricChainTest LyricRunTest LyricPositionTest LineTest LineDeletionTest SongLoadTest PairedGraceMelismaLoadTest StaffElementRunTest HorizontalSpacingCalculatorTest LyricLayoutBuilderTest
   ```

   Then run the reader and writer tests for lyrics: find each test class that references
   `NoteMapper`, `LyricBuilder`, `SyllabicMapping` or `StaffElementIO` with
   `jet_brains_find_referencing_symbols`, and run them by name. Every test must pass. Read a failure
   from its output; do not rerun with flags. A failure that comes from the moved rules in
   `LyricChain.write` is a fact about the design: stop, and report the case, the expected state and
   the actual state to the user.
3. Ask the user before running `e2e` `LyricEditorAcrossLineBreakTest`. Run it only on their yes.
4. Record the results under the Phase 7 heading in this plan: each command and its passing count.
5. Snapshot.

### Results

- `./scripts/compile.sh --test`: SUCCESS. Three test errors fixed: `LyricNotes.extendAt` and
  `LyricRunTest.Probe` still named the type-annotated form `Lyric.@Nullable Extend`, now
  `StoredLyric.@Nullable Extend`; the third error, in `LyricEditorAcrossLineBreakTest.extendOn`,
  followed from `extendAt`.
- `./scripts/test.sh LyricChainTest LyricRunTest LyricPositionTest LineTest LineDeletionTest
  SongLoadTest PairedGraceMelismaLoadTest StaffElementRunTest HorizontalSpacingCalculatorTest
  LyricLayoutBuilderTest`: 253 passed.
- `./scripts/test.sh AnnotationIOTest TempoIOTest LegacyLyricScriptTest LegacyLyricsImporterTest
  LyricScriptRoundTripTest MusicXmlLyricChainTest StaffElementLyricsTest MissingLyricCheckTest`:
  52 passed. `jet_brains_find_referencing_symbols` on `NoteMapper`, `LyricBuilder`,
  `SyllabicMapping` and `StaffElementIO` finds only `AnnotationIOTest` and `TempoIOTest`; the
  other six classes are the lyric reader, writer and lyric-check tests found by name.
- `./scripts/test.sh e2e LyricEditorAcrossLineBreakTest`, run on the user's yes: 1 passed.

## ✅ Phase 8: Manual verification

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — the user runs the checks

### Tasks

1. Ask the user to run the app with `./scripts/run.sh` and check, in the lyric editor:
   1. Space and Tab move the editor to the next note that can take a syllable, across a line break
      and across a repeat. Shift-Tab moves back the same way.
   2. `-` and `=` on the last note before a repeat are rejected, and on a line's last note they
      continue into the next line's first note.
   3. `_` starts a melisma that runs to the next note and stops before a repeat.
   4. Deleting a selected lyric with the Delete key ends the word or the melisma that ran into it.
   5. Typing text over a melisma's start clears the carriers after it.
   6. A grace note paired with a note by drag-right takes the host's syllable, and a melisma runs
      across the host.
   7. A MusicXML file and a legacy `.mssw` file with hyphenated words, compound joins and melismas
      load as they did before.
2. Record the user's result under this heading.

### Results

- Checks 1–3 and 5–7 passed.
- Check 4 states the rule wrongly. Deleting a word's last syllable leaves the word open while a
  later syllable follows: the gap stays inside the word, and no `?` is drawn. The user confirmed
  this rule. What failed was the drawing across a line break. After deleting `na` from "je-na",
  where `je` ends one line and `na` starts the next (`spacing-test.musicxml`), the next line drew
  no hyphen in front of its first syllable. Fixed in `layout/`:
  - `LyricLayoutBuilder.LineEdges` carries an `EnteringMark` (`NONE`, `EXTENDER`, `HYPHEN`) in
    place of `hasLeadingContinuation`. `LayoutEngine.enteringMark` gives `HYPHEN` when
    `hyphenChainPredecessor` finds a word that runs through the line's first note that can bear a
    syllable. The builder then draws a hyphen from that note's notehead
    (`ElementColumn.getNoteheadLeftEdgeXSs`) to the next syllable.
  - The user also saw the first note move left when its syllable was deleted.
    `HorizontalSpacingCalculator.calculateAnchorXSs` now moves the first note right for its
    syllable only when the syllable reaches further left than the column, accidentals included.
- The user confirmed both fixes in the app.
  `LayoutEngineTest.testAWordContinuedOntoABareFirstNoteDrawsAHyphenFromItsNotehead` and
  `HorizontalSpacingCalculatorTest.testAFirstSyllableMovesItsNoteOnlyAsFarAsItReachesLeftOfTheColumn`
  cover them; the `LayoutEngine.layout` Javadoc states the entering hyphen.
