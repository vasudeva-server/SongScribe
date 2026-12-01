# Design pass 9 — Lyrics: extraction and placement

Paths are under `src/main/java/songscribe/`. Line numbers are from the tree that step 3 left.

## What it found

### The step 4 items in the record, read against the tree

| Raised item | Now |
|---|---|
| `Lyric.syllabicContinues`, `Lyric.isCarrier` | Gone. No symbol of either name exists. |
| `LyricRun.opensLyricSpan`, `LyricRun.pairMelisma` | `pairMelisma` is `GracePairLyrics.pairMelisma` (`dom/GracePairLyrics.java:30`), but the enum it returns is still `LyricRun.PairMelisma` (`dom/LyricRun.java:231`). `opensLyricSpan` is still a static on `LyricRun` (`:174`). Items 2 and 3. |
| `stripCompoundMarker`, `StrippedText`, the compound markers | Live. Items 14 and 15. |
| `LegacyLyricsImporter.deriveSyllabic` | Gone. No `deriveSyllabic` exists. `SyllableEnd.syllabicAfter` (`dom/SyllableEnd.java:63`) is the one syllabic table. |
| `isWordContinuingLyric` | Gone. |
| The three forms of the carrier test, and the "melisma open" test | The carrier test has one form, `instanceof Lyric.Carrier`. The melisma test has several forms. Item 4. |
| `ScoreViewController.handleDelete` removes a lyric by hand | Live, at `ui/component/ScoreViewController.java:807–810`. Item 11. |
| Walk bounds: `elementCount()` against `effectiveElementCount()` | One walk is left on `effectiveElementCount()`: `LyricRun.scripts` (`:307`). Item 13. |
| `LyricChain.endWordAt` and `removeLyric` are public | `endWordAt` is private (`dom/LyricChain.java:148`). `removeLyric` is public (`:477`). Item 12. |
| `GraceModeManager.enterGraceNotePaired` repeats the per-pair repair | Live, in a new form. Item 9. |
| `LyricEditor.commitInner` tests the stored lyric by hand | Live. Item 10. |
| `Lyric.Extend` is a file value that lives in `Lyric` | Live. Item 15. |

### Operations written on a type that does not own them

- `LyricChain.withMelismaClosed(Lyric)` (`dom/LyricChain.java:132`) is a private static. Its result is a function of one `Lyric` value.
- `LyricRun.opensLyricSpan(Lyric)` (`dom/LyricRun.java:174`) is a static. Its result is a function of one `Lyric` value. Its one caller is `LyricChain.lyricSpan` (`dom/LyricChain.java:322`).
- `LyricRun.PairMelisma` (`dom/LyricRun.java:231`). Only `GracePairLyrics.pairMelisma` makes one. `LyricLayoutBuilder` and `HorizontalSpacingCalculator` read it.
- `LyricRun.scriptsOf(StaffElement)` (`dom/LyricRun.java:184`) is a private static. Its result is a function of one `StaffElement`.
- `LyricChain.step`, `stepForward`, `stepBackward`, `inChain` and `carriesChain` (`dom/LyricChain.java:254–288`) are private statics. Each takes one `LyricPosition` and reads no chain state. `Span.covers` (`:411`) also calls `stepForward`.
- `LyricChain.melismaStopAt(LyricPosition)` (`:716`) is a private static. Its result is a function of one `LyricPosition`.
- The test `position.run().canBearSyllableAt(position.index())` occurs three times: `LyricChain.nextSyllableSlot` (`:311`), `LyricChain.markMelismaCarrierRun` (`:829`) and `LyricTargetResolver.canBearSyllable` (`ui/component/LyricTargetResolver.java`). The test `position.run().isPairedGraceNote(position.index())` occurs in `stopsOnPairedGrace` (`:559`). `melismaStopAt` (`:721`) does the same test on locals.
- `LyricTargetResolver` (`ui/component/LyricTargetResolver.java`) is a class of statics only. `findNextEligible` and `findPreviousEligible` are functions of one `LyricPosition`. `resolveLyricTarget(line, index)` is a function of a position on a run. Its callers are `LyricEditor`, `ScoreView`, `EditLyricAction` and `LineComponent`.

### Duplicated logic

- `clearForwardCarriers(index)` **(**`:684`**) is** `removeCarriersFrom(stepForward(at(index)))` **(**`:101`**).** The two loops are the same: skip an element with no lyric, stop at a syllable, erase a carrier, and stop after a `STOPS` carrier. `stepForward` already returns a position that `inChain` accepts.
- `rewriteLyricExtend(found)` **(**`:850`**) is** `closeMelismaAt(found)` **(**`:123`**)** for its one caller. `closeMelismaAt` skips a write that changes nothing. `rewriteLyricExtend` does not skip. Its one caller, `terminatePrecedingContinueChain` (`:675`), calls it only when the lyric sustains a melisma, so the write always changes the lyric.
- **The carrier branch of** `adjustNeighborsForLyricDeletion` **(**`:445–449`**) is** `closeMelismaAt(back)`**.** It writes `withEnd(STOPS)` on a `CONTINUES` carrier, and it does nothing on a `STOPS` carrier.
- **The melisma tests have more than one written form.**
  
  - A syllable that starts a melisma: `syllable.sustainsMelisma()` (`dom/Lyric.java:66`); `end() == SyllableEnd.MELISMA` in `LyricChain.withMelismaClosed` (`:134`), `establishPairMelisma` (`:520`) and `GracePairLyrics.pairMelisma` (`:32`); and `end.startsMelisma()` in `LyricRun.opensLyricSpan` (`:180`), `Song.getLyricsText` (`dom/Song.java:346`) and `LyricBuilder.addLyrics` (`io/musicxml/LyricBuilder.java:93`).
  - A carrier that continues a melisma: `carrier.sustainsMelisma()` (`dom/Lyric.java:79`), and `end() == Lyric.Carrier.End.CONTINUES` in `withMelismaClosed` (`:136`), `lyricSpanEnd` (`:338`) and `adjustNeighborsForLyricDeletion` (`:445`).
- **The grace-pair repair is written twice.** `LyricRun.repairGraceHostMelismas` (`dom/LyricRun.java:254–255`) calls `moveHostSyllablesToGrace(index)` and then `syncGraceHostMelisma(index)`. `GraceModeManager.enterGraceNotePaired` (`ui/edit/GraceModeManager.java`) calls the same two, and calls the first one only on a drag-right connection. On a host-note insertion the host is the preview element, which holds no lyric, so `moveHostSyllablesToGrace` writes nothing there.
- `LyricEditor.commitInner` **(**`ui/component/LyricEditor.java:940–996`**) repeats checks that** `LyricChain.write` **makes.**
  
  - It returns early when the stored lyric equals the new one. `write` skips that write itself (`dom/LyricChain.java:179`).
  - It returns early on an erasure of an element with no lyric. `removeLyric` skips that erasure itself (`:480`).
  - Two rules of the chain are in the editor, not in `write`. A commit that stops an element sustaining a melisma clears the carriers that the melisma fed (`:980–985`). A commit on a paired grace note syncs the pair (`:992–994`). `LyricChain.breakChainAtCurrentElement` (`dom/LyricChain.java:670`) already applies the second rule inside `dom`.
  - `commitInner` is the one production caller of `write`.
- `ScoreViewController.handleDelete` **(**`:807–810`**) erases a lyric through** `modifyElement` **and** `removeLyricForScript` **by hand.** It then calls `adjustNeighborsForLyricDeletion`. `LyricChain.removeLyric` does the same erasure.
- `NoteMapper.mapLyric` **(**`io/musicxml/NoteMapper.java`**) and the lyric branch of** `StaffElementIO.StaffElementReader.endElement11` **(**`io/StaffElementIO.java`**) decode a lyric with the same rules.** The shared rules:
  
  1. `STOP` and `CONTINUE` give a carrier.
  2. A syllable that continues its word loses a trailing compound marker, and the marker makes the end `CONTINUES_COMPOUND`.
  3. Blank text gives no lyric.
  4. Otherwise the end is `CONTINUES`, then `MELISMA` for `START`, then `WORD_END`.
  
  The two readers are different in these places:
  
  - An unknown `<syllabic>` token: the MusicXML reader throws `InvalidFormatException` (`SyllabicMapping.continuesWord`). The legacy reader reads it as `single` (`syllableContinuesWord`).
  - Text on a carrier: the legacy reader logs a warning. The MusicXML reader ignores the text.
  - The warning for a blank syllable names the script in the MusicXML reader, and the lyric number in the legacy reader.
  - An absent `<extend>` is `NONE` in both. An `<extend>` with no type is `START` in both.

### Values that only `io` reads

- `Lyric.Extend` (`dom/Lyric.java:94`). Production readers: `NoteMapper.mapLyric`, `SyllabicMapping.forExtendType`, and `StaffElementIO` (`parseExtendType`, `lyricExtend`, `endElement11`). Test readers: `LyricNotes.extendAt`, `LyricRunTest.Probe`, `LyricRunTest`, `LyricChainTest` and `LyricEditorAcrossLineBreakTest`.
- `Lyric.stripCompoundMarker` and `Lyric.StrippedText` (`:53`, `:89`). Readers: `NoteMapper.mapLyric` and `StaffElementIO`.
- `Lyric.COMPOUND_WORD_MARKER` (`:38`). Reader: `LyricBuilder.syllableText` (`io/musicxml/LyricBuilder.java:117`). `LEGACY_COMPOUND_WORD_MARKER` and `COMPOUND_WORD_MARKERS` are read only by `stripCompoundMarker`.
- `Lyric.Syllabic` (`:96`). No member of `Lyric` uses it. `SyllableEnd.syllabicAfter` and `SyllabicSequence.advance` produce it in `dom`. `MeasureBuilder`, `LyricBuilder` and `SyllabicMapping.forSyllabic` read it, and so do `LyricNotes`, `LyricChainTest`, `LyricRunTest` and `LineTest`. `MeasureBuilder` is the one production class that makes a `SyllabicSequence`.

### Names that carry a caller's word or a file's word

- `LyricChain.breakChainAtCurrentElement(currentIndex)` (`:663`): "current element" is the editor's word for the element that it edits.
- `LyricChain.terminatePrecedingContinueChain` (`:675`) and `rewriteLyricExtend` (`:850`): "continue" and "extend" are the file's words. `dom` stores no extend value.
- The parameter `currentIndex` of `hyphenChainPredecessor`, `breakMelismaChain` and `clearForwardCarriers` is also the editor's word.

### Checked, and not a defect

`LyricEditor.applyDismissAdjustment` calls `adjustNeighborsForLyricDeletion`, which requires that the lyric at the index is already cleared. It calls it when the element holds no syllable. The element holds a carrier at that time only after `extendChainBackward` (`ui/component/LyricEditor.java:1313`), and that method sets `suppressDismissAdjustment`, so the call does not occur.

## What needs deciding

### 1. `withMelismaClosed` goes on `Lyric`

Move `LyricChain.withMelismaClosed(Lyric)` to an instance method `Lyric withMelismaClosed()` on `Lyric`. `Syllable` gives `WORD_END` for `MELISMA`, and `Carrier` gives `STOPS` for `CONTINUES`. Each gives itself otherwise. **Owner:** `Lyric` owns which end closes a melisma for each kind.

Then:

- Delete `rewriteLyricExtend`. `terminatePrecedingContinueChain` calls `closeMelismaAt`.
- The carrier branch of `adjustNeighborsForLyricDeletion` calls `closeMelismaAt(back)`.

### 2. `opensLyricSpan` goes on `Lyric`

Move `LyricRun.opensLyricSpan(Lyric)` to an instance method `boolean opensLyricSpan()` on `Lyric`. A carrier gives false. A syllable gives `end().opensLyricSpan()`, which is a new method on `SyllableEnd` that is true for every end except `WORD_END`. **Owner:** `SyllableEnd` owns which ends open a span, and `Lyric` owns that a carrier opens none.

### 3. `PairMelisma` goes in `GracePairLyrics`

Move `LyricRun.PairMelisma` to `GracePairLyrics.PairMelisma`. **Owner:** `GracePairLyrics` is the only type that makes one. The two layout readers change their import.

### 4. One written form for each melisma test

The test whether a lyric sustains a melisma is `Lyric.sustainsMelisma()`. Each comparison in _The melisma tests have more than one written form_ that asks that question uses it. That is the `CONTINUES` comparisons and the `MELISMA` comparisons in `withMelismaClosed`, `establishPairMelisma` and `GracePairLyrics.pairMelisma`. A test that asks a different question stays as written: `end() == STOPS` asks whether a carrier closes a melisma.

**The question:** `SyllableEnd.startsMelisma()` has three readers, and each one holds a `SyllableEnd`, not a `Lyric`. These are the answers:

- <span id="rd-c1">**Keep it.**</span> `Syllable.sustainsMelisma()` returns `end.startsMelisma()`, so the `MELISMA` test has one body. A reader that holds a `Lyric` calls `sustainsMelisma()`, and a reader that holds a `SyllableEnd` calls `startsMelisma()`.
- **Delete it.** The three readers write `end == SyllableEnd.MELISMA`, which is the test that `Syllable.sustainsMelisma` writes now. The test then has a written form in four places.

### 5. One loop that removes a melisma's carriers

`clearForwardCarriers(index)` calls `removeCarriersFrom(stepForward(at(index)))`, and its own loop is deleted. **Owner:** `LyricChain`. Both are chain repairs.

### 6. The chain steps go on `LyricPosition`

Move these to `LyricPosition` as instance methods. Each is a function of one position and reads no chain state:

- `carriesChain()`, from `LyricChain.carriesChain`.
- `nextInChain()` and `previousInChain()`, from `stepForward` and `stepBackward`. Each is null at a repeat, from a repeat, and past an end of the song. `inChain` and `step` stay private in `LyricChain`, written on the new methods.
- `melismaStop()`, from `melismaStopAt`.
- `canBearSyllable()`, from the three `position.run().canBearSyllableAt(position.index())` sites.
- `isPairedGraceNote()`, from `stopsOnPairedGrace` and `melismaStopAt`.

`next()` and `previous()` stay as they are, because `LyricTargetResolver` and `MissingLyricCheck` step across a repeat on purpose. **Owner:** `LyricPosition` is "a place a walk along the lyrics stands on and steps from" (its type Javadoc). Whether a repeat stops a step is a fact about the element that the position names.

### 7. `LyricTargetResolver` is redistributed

`LyricTargetResolver` is a class of statics. Its methods go to the types that own their invariants, and the class is deleted:

- `findNextEligible(from)` and `findPreviousEligible(from)` go to `LyricPosition` as `nextSyllableSlot()` and `previousSyllableSlot()`. A repeat does not stop them. **Owner:** `LyricPosition`, for the reason in item 6.
- `resolveLyricTarget(line, index)` goes to `StaffElementRun`, next to `canBearSyllableAt` and `isPairedGraceNoteTarget`, which it reads. **Owner:** `StaffElementRun` owns which element of a grace-host pair holds the pair's syllable.

**The questions:**

- <span id="rd-c2">`LyricChain.nextSyllableSlot(from)` (`dom/LyricChain.java:309`) stops at a repeat, and the resolver's walk does not. With the move, one name means two walks. </span>These are the answers:
  
  - The chain's walk becomes `LyricChain.nextSyllableSlotInChain(from)`, and `LyricPosition.nextSyllableSlot()` is the walk that crosses a repeat.
  - The position's walk is named for what it is for, for example `LyricPosition.nextEditableSlot()`, and the chain's name stays.
- The name of `resolveLyricTarget` on `StaffElementRun`. Its contract is "the element that holds the syllable for the element at `index`, or null when that element can bear none". A name that is a verb on its argument is, for example, `syllableHolderIndex(index)`.

### 8. `scriptsOf` goes on `StaffElement`

Move `LyricRun.scriptsOf(StaffElement)` to `StaffElement.lyricScripts()`. **Owner:** `StaffElement` holds the lyrics, and the result is a function of them only.

### 9. One grace-pair repair

Extract the per-pair body of `LyricRun.repairGraceHostMelismas` into a `LyricRun` default method that takes the grace index. It calls `moveHostSyllablesToGrace(graceIndex)` and then `syncGraceHostMelisma(graceIndex)`. `repairGraceHostMelismas` calls it for each paired grace note. `GraceModeManager.enterGraceNotePaired` calls it in place of its two calls and its `connectNext` test, because `moveHostSyllablesToGrace` writes nothing when the host holds no lyric. **Owner:** `LyricRun`, where both calls are.

**The question:** <span id="rd-c3">the name</span>. Its contract is "makes a paired grace note hold the pair's syllable, and the melisma across its host that the pairing calls for". Candidates: `settleGracePair(graceIndex)` or `pairGraceLyrics(graceIndex)`.

### 10. `LyricChain.write` applies the chain's rules for a commit

Move into `LyricChain.write` the two rules that `LyricEditor.commitInner` applies around its call:

- When the element sustained a melisma before the write and does not sustain one after it, `write` first clears the carriers that the melisma fed.
- When the element is a paired grace note, `write` syncs the pair after the write.

Then delete the two early returns in `commitInner`, because `write` skips the same writes itself. `commitInner` calls `lyricChain.write(index, write)` alone. **Owner:** `LyricChain` owns the chain's repairs, as `guides/subsystems/lyrics.md` states. A rule that stays at a call site is the case that rule exists to prevent.

The sync then runs on a commit that changes nothing. `syncGraceHostMelisma` is idempotent by its Javadoc, so it writes nothing then.

### 11. `handleDelete` erases a lyric through `LyricChain`

Add a public `LyricChain.deleteLyric(index)`. It calls `removeLyric(index)` and then `adjustNeighborsForLyricDeletion(index)`. `ScoreViewController.handleDelete` calls it in place of its two lines. **Owner:** `LyricChain`, for the reason in item 10. The lyric editor keeps its two separate calls, because it erases at a commit and repairs at the dismiss after it.

### 12. `removeLyric` is package-private

Every caller of `LyricChain.removeLyric` is in `dom`: `write`, `tearDownPairMelisma` and `LyricRun.syncGraceHostMelisma`. With item 11, no caller outside `dom` is added.

### 13. `LyricRun.scripts` walks by `elementCount()`

Change the bound in `LyricRun.scripts` (`dom/LyricRun.java:307`) from `effectiveElementCount()` to `elementCount()`. Every other lyric walk, and `LyricPosition`, uses `elementCount()`. The terminal barline that `effectiveElementCount()` leaves out holds no lyric, so the result does not change.

### 14. One decode of a stored lyric for both readers

Make one type in `songscribe.io` that decodes a lyric as it is stored. Both readers can reach `songscribe.io`. It holds the stored syllabic, the stored extend and the raw text. Its method `@Nullable Lyric toLyric(Song.Script script)` applies the four shared rules, and gives null for blank text. Each reader builds one, and logs its own warning when the result is null. The legacy reader keeps its warning for text on a carrier.

The stored syllabic is a `Lyric.Syllabic`, not a `boolean continuesWord`. Each reader maps its token to the enum by its own rule: the MusicXML reader throws on an unknown token, and the legacy reader reads an unknown or absent token as `SINGLE`. `Syllabic` gets `continuesWord()`. This replaces `SyllabicMapping.continuesWord(token)` and `StaffElementReader.syllableContinuesWord()`.

**Owner:** the stored form of a lyric is a fact about the file formats, not about `Lyric`. No type owns it today, so this is a new type. **The question:** its name. Candidates: `StoredLyric` or `LyricEncoding`.

### 15. The file values leave `Lyric`

Move these out of `Lyric` into the type from item 14:

- `Extend`.
- `COMPOUND_WORD_MARKER`, `LEGACY_COMPOUND_WORD_MARKER` and `COMPOUND_WORD_MARKERS`.
- `stripCompoundMarker` and `StrippedText`.

The writer's half of the compound marker goes there too: `LyricBuilder.syllableText(syllable)` appends the marker to a compound syllable's text, and it becomes a method of that type. Then one type owns the stored text of a syllable in both directions. **Owner:** the type from item 14.

The type is public, because `io.musicxml` reads it. The tests that read `Lyric.Extend` change their import, and step 6 judges whether a test in `dom` reads an `io` value.

### 16. Where `Syllabic` lives

`Lyric.Syllabic` is a word position — single, begin, middle or end. No member of `Lyric` uses it. `dom` produces it, through `SyllableEnd.syllabicAfter` and `SyllabicSequence`, and the MusicXML writer reads it. With item 14, both readers read it too. These are the places it can go:

| Place | Pros | Cons |
|---|---|---|
| A top-level `dom.Syllabic` | `SyllableEnd.syllabicAfter`, `SyllabicSequence` and the `io` readers and writer all reach it. A word position is a fact about lyrics, as `guides/concepts/lyrics.md` describes the syllabic chain. | No real downside. |
| `io.musicxml`, with `SyllabicSequence` and `syllabicAfter` | The MusicXML writer is the one production class that makes a `SyllabicSequence`. | The legacy reader in `songscribe.io` reads `Syllabic` under item 14, and `songscribe.io` does not depend on `io.musicxml`. `SyllableEnd.syllabicAfter` is a function of a `SyllableEnd`, so it moves away from the type it is a function of. The `dom` tests `LyricChainTest`, `LyricRunTest` and `LineTest` assert on it through `LyricNotes`. |
| Stay nested in `Lyric` | — | `Lyric` holds a value that no member of `Lyric` uses. |

### 17. Names in `LyricChain`

Rename:

- `breakChainAtCurrentElement(currentIndex)` to `breakChainAt(index)`.
- `terminatePrecedingContinueChain(currentIndex)` to `closeMelismaBefore(index)`.
- The parameter `currentIndex` to `index` in `hyphenChainPredecessor`, `breakMelismaChain` and `clearForwardCarriers`.

`rewriteLyricExtend` is deleted by item 1.

---
roughdraft: "1.0"
comments:
  rd-c1:
    body: this
    by: user
    at: "2026-12-01T18:36:26.891Z"
  rd-c2:
    body: I need more context on what these walks are for
    by: user
    at: "2026-12-01T18:38:33.383Z"
  rd-c3:
    body: normalizeGracePair
    by: user
    at: "2026-12-01T19:03:55.994Z"
  rd-c4:
    body: Unless noted otherwise, proposed changes are accepted
    by: user
    at: "2026-12-01T19:04:34.077Z"
    scope: document
