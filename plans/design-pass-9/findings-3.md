# Design pass 9 — Lyrics: make illegal states unrepresentable

Target, as step 2 left it: `dom`: `Lyric`, `LyricChain`, `LyricPosition`, `LyricRun`, `DetachedRun`, `LyricWrite`. Some items reach the readers and the writer in `io`, and `LyricEditor`. All paths are under `src/main/java/songscribe/`.

## The yield

| Item | Guards retired | `@Nullable`s retired | Types introduced |
| --- | --- | --- | --- |
| 1. How a syllable joins the next (A / B) | 3 / 2 | 0   | 0 / 1 |
| 2. A melisma starts only on a word-final syllable | 0   | 0   | 0   |
| 3. A search returns what it found | 13  | 0   | 1   |
| 4. A stretch of the chain | 1   | 0   | 1   |
| 5. A lyric span as a value | 1   | 0   | 1   |
| 6. A grace pair names its two halves | 2   | 0   | 1   |
| 7. `mayCross` | 0   | 0   | 1   |
| 8. `isPaired` (A / B) | 0   | 0   | 0 / 1 |
| 9. `Extend` exists only at the file edge | 3   | 0   | 0   |
| 10. A lyric write states its kind | 2   | 0   | 0   |
| 11. Syllable text converted once | 1   | 0   | 1   |
| 12. The fallbacks in `SyllabicMapping` | 4   | 2   | 0   |
| 13. Guards that no caller reaches | 5   | 0   | 0   |
| **Total, first option of each item** | **35** | **2** | **6** |

A guard is counted once, under the item that the guard table names for it. Under item 1A, three of item 3's guards are deleted with their methods; they stay counted under item 3. Item 10 replaces the `LyricWrite` record with a sealed type, which is counted as no new type.

## What it found

### Closed by step 2

Step 2 split `Lyric` into `Syllable` and `Carrier`. That retired the nullable `syllabic`, the constructor checks 1–5 of `findings-1-2.md`, the three forms of the carrier test, the `case null` in `wordFinalSyllabic`, and the `@Nullable Syllabic` parameters of `syllabicContinues`, `storesSameLyric` and `wordFinalSyllabic`. It also retired the `@Nullable Integer` of `fixSuccessorSyllabic`: the parameter is now a `@Nullable LyricPosition`, and null means that no element follows (`dom/LyricChain.java:253`), which is honestly partial.

### How a syllable joins its neighbors

`Lyric.Syllable` (`dom/Lyric.java:74`) stores `syllabic` and `compound` as two fields. Of the eight combinations, six are legal, and the constructor rejects the other two at run time (`Lyric.java:84`). The six legal states are two facts that vary apart:

- **How the syllable joins the previous one**: it begins a word, or it continues one.
- **How it joins the next one**: it ends its word, it continues through a hyphen, or it continues through a compound join. `SyllableEnd` (`dom/SyllableEnd.java`) already names these three values, as `WORD_END`, `CONTINUES` and `CONTINUES_COMPOUND`.

Two times three is the six legal states.

**Only one production reader needs the backward half.** Every other reader asks only whether the syllable continues into the next one, through `Lyric.syllabicContinues(syllable.syllabic())`:

- `Song.getLyricsText` (`dom/Song.java:351`)
- `LyricRun.pairMelisma` (`dom/LyricRun.java:251`)
- `ElementColumnBuilder.buildColumnForBeam` (`layout/ElementColumnBuilder.java:123`)
- `LyricLayoutBuilder.build` (`:248`) and `opensExtender` (`:418`)
- `LyricEditor.commitInner` (`:952`), `handleHyphen` (`:1188`) and `neutralCommitSpec` (`:1078`)

The one reader of the backward half is the MusicXML writer: `LyricBuilder.addLyrics` writes `<syllabic>` (`io/musicxml/LyricBuilder.java:69`). The trace in `LyricChain.lyricRowDescription` (`:981`) prints it.

**The backward half is a copy of the previous syllable's forward half**, and these methods exist to keep the copy current:

- `LyricChain.deriveSyllabic` (`:711`), from two adjacent booleans that a call site can transpose.
- `fixSuccessorSyllabic` (`:253`), `reletterSyllable` (`:273`), `replaceSyllabicAndCompound` (`:289`) and `previousLyricContinues` (`:299`).
- `adjustSuccessorAfterMelismaCarrier` (`:519`), and the successor branch of `adjustNeighborsForLyricDeletion` (`:562`).
- The `fixSuccessorSyllabic` calls in `settleWordAcross` (`:96`), `endWordAt` (`:193`), `write` (`:245`) and `endDanglingChains` (`:739`).
- `backfillSyllabicAt` (`:137`), `LyricRun.backfillSyllabic` (`dom/LyricRun.java:171`), and its stage in `PlacedLoad.repair`.
- `LegacyLyricsImporter.deriveSyllabic` (`io/LegacyLyricsImporter.java:58`), again from two adjacent booleans.
- `wordFinalSyllabic` (`:954`).

### A defect: a load and an edit disagree on the syllable after a hyphenated grace note

The edit path and the load path find "the previous syllable" by two different rules:

- The edit path, `previousLyricContinues` (`LyricChain.java:299`), skips melisma carriers. The `hasFollowingTextBearingLyric` Javadoc (`:410`) states that rule: "a word runs on past its own melisma".
- The load path, `backfillSyllabicAt` (`:145–150`), takes the nearest lyric of any kind, carriers included. Its comment states the opposite rule: "a melisma running into this syllable calls for 'does not continue'".

The two rules agree unless a syllable both continues its word and starts a melisma. The editor makes that state on every paired grace note with a hyphenated syllable. `LyricChain.syncGraceHostMelisma` (`:656–665`) marks the grace syllable `Melisma.STARTS` and gives the host a `STOPS` carrier, whatever the grace syllable's syllabic is. Then:

1. The user types "glo-" on a paired grace note, and "ri" on the note after its host. The edit path skips the host's carrier, finds "glo" continuing, and stores "ri" as `END`.
2. The song is saved and loaded. `backfillSyllabic` meets the host's carrier first, and rewrites "ri" as `SINGLE`, while "glo" stays `BEGIN`.

This was found by reading the code. It was not run. Item 2 decides which rule is right, and item 1 decides whether a second rule can exist at all.

### A melisma on a syllable that continues its word

A `Syllable` with `Melisma.STARTS` and a continuing syllabic is representable, and three sites treat it as a special case:

- `LyricLayoutBuilder.opensExtender` (`layout/LyricLayoutBuilder.java:418`): "a syllable that opens both draws only the hyphen".
- `LyricRun.pairMelisma` (`dom/LyricRun.java:248–253`): a grace pair carries its melisma only when the grace syllable does not continue.
- `LyricChain.buildBackwardChain` (`:879–884`): "a syllable that opens a hyphen cannot also open a melisma", so it makes the syllable word-final when it starts a melisma.

Two producers make the state:

- `LyricChain.syncGraceHostMelisma`, as in the defect above.
- `LegacyLyricsImporter.importLine`: a word with an extender run and then a hyphen (`word_-`) gets `Extend.START` (`:134–140`) and `BEGIN` (`:164–176`).

The MusicXML reader loads it from a file only if the editor wrote it, and the editor writes it only through the grace pair.

### What each search proves, and what its caller does with the proof

`LyricChain.find` (`:342`) returns a position whose lyric matches a `Sought`. The callers then read the lyric again with `lyricAt`, which returns `@Nullable Lyric`, and test again what the search proved:

| Site | Search | Test repeated |
|---|---|---|
| `settleMelismaAcross` (`:59–76`) | any lyric, twice | `before == null ? null : lyricAt(before)`, the same for `after`, then `before != null` and `after != null` again |
| `settleWordAcross` (`:91`) | syllable | `beforeLyric != null` |
| `closeMelismaAt` (`:129`) | any lyric, from both callers | `case null` |
| `endWordAt` (`:173`, `:178`) | syllable, or a continuing syllable, from all three callers | throws on null, and throws on a carrier |
| `fixSuccessorSyllabic` (`:261`) | syllable | `instanceof Lyric.Syllable` |
| `previousLyricContinues` (`:303`) | syllable | `instanceof Lyric.Syllable` |
| `adjustSuccessorAfterMelismaCarrier` (`:522`) | syllable | `instanceof Lyric.Syllable` |
| `adjustNeighborsForLyricDeletion` (`:545`) | any lyric | `backLyric == null` |
| `endDanglingWord` (`:571`) | any lyric, or a syllable | `lyric == null` |
| `terminatePrecedingContinueChain` (`:825`) | any lyric | `backLyric != null` |
| `buildBackwardChain` (`:867`) | any lyric, found by the editor in the same call (`LyricEditor.java:1308`) | `RuntimeError.exit` on null |

Each of these tests is dead. `endWordAt`'s callers are `settleWordAcross`, `endDanglingWord` and `breakHyphenChain`, and each one passes a syllable.

### Two positions a call site can transpose

- `buildBackwardChain(current, back)` (`:863`) and `markMelismaCarrierRun(current, next)` (`:904`) take two `LyricPosition`s. Both pass them to `forEachBetween(from, to)` (`:924`), whose precondition "`to` after `from`, with no repeat between" is unchecked except by a `RuntimeError.exit` when the walk runs off the end (`:928`). Both callers get the second position from a walk that stops at a repeat: `previousLyricBearing` (`LyricEditor.java:1308`) and `nextSyllableSlot` (`LyricEditor.java:1252`). The guard is dead.
- `lyricSpanCovers(opener, position)` (`:476`) takes two `LyricPosition`s. `lyricSpanEnd(opener)` (`:454`) has the unchecked precondition "`opener` holds a lyric that opens a span". `MissingLyricCheck.check` (`lint/MissingLyricCheck.java:76–77`) tests `opensLyricSpan` before it calls. `PlaybackController.linesReached` (`ui/playback/PlaybackController.java:228–233`) passes an opener from `coveringLyricSpanOpener`, or a playing note that opens a span. `lyricSpanCovers` itself tests the precondition and answers `false` when it fails (`:479`). `LineInvariants.isSpanOfOpenerPlaying` (`ui/renderer/LineInvariants.java:501`) passes any element, so that test is live.

### Two indexes or two lyrics of one grace pair

- `LyricRun.transferLyrics(int fromIndex, int toIndex)` (`dom/LyricRun.java:201`) and `LyricChain.transferLyric(int fromIndex, int toIndex)` (`:609`). Every call moves a host's syllable onto its grace note: `GraceModeManager.enterGraceNotePaired` (`ui/edit/GraceModeManager.java:598`) passes `(hostNoteIndex, graceNoteIndex)`, and `moveHostSyllableToGrace` (`:637`) passes `(hostIndex, graceIndex)`. The range guards (`:202`, `:612–614`) and the `fromIndex == toIndex` guard are dead. `moveHostSyllablesToGrace` (`LyricRun.java:286`) is the same operation keyed by the grace index alone, except that it leaves alone a script the grace already holds. The grace note that `enterGraceNotePaired` creates holds no lyric, so the two give the same result there.
- `LyricRun.pairMelisma(@Nullable Lyric graceLyric, @Nullable Lyric hostLyric)` (`:248`) takes two adjacent `Lyric`s. Its callers are `LyricLayoutBuilder.build` (`layout/LyricLayoutBuilder.java:230`) and `HorizontalSpacingCalculator` (`layout/HorizontalSpacingCalculator.java:786`).

### Mode-selecting booleans

- `LyricChain.settleMelismaAcross(int gapIndex, boolean mayCross)` (`:58`) and `settleWordAcross(int gapIndex, boolean mayCross)` (`:83`). `LyricRun.settleChainsAcross` (`dom/LyricRun.java:78`) computes the boolean from a `Predicate<Song.Script>`.
- `LyricChain.syncGraceHostMelisma(int graceIndex, boolean isPaired)` (`:644`). The two values run two separate bodies: the paired one establishes the pair's melisma (`:656–677`), and the unpaired one tears it down (`:679–689`). `LyricRun.syncGraceHostMelisma` (`dom/LyricRun.java:232`) computes the boolean.
- `predecessorContinues` in `fixSuccessorSyllabic` and `reletterSyllable`, and `compound` in `replaceSyllabicAndCompound`, carry a fact, not a mode. Item 1 decides whether they exist.

### `Extend` inside the model

`Lyric.Extend` is the MusicXML `<extend>` value. Step 2 gave each record its own enum (`Syllable.Melisma`, `Carrier.End`) and kept `extend()` on the interface for the file edge. The raw value still reaches the model and the editor:

- `Melisma.of(Extend)` (`Lyric.java:108`) and `End.of(Extend)` (`:134`) state a precondition in Javadoc and do not check it. Each returns an answer for an `Extend` its Javadoc forbids: `Melisma.of(STOP)` is `NONE`, and `End.of(START)` is `CONTINUES`.
- `Lyric.isCarrier(Extend)` (`:56`) chooses the record in `LyricWrite.isCarrier`, `NoteMapper.mapLyric` and `StaffElementIO`.
- `LyricChain.sustainsMelisma(Extend)` (`:950`) is called with `lyric.extend()` (`:62`, `:825`) and from `LyricEditor.commitInner` (`:974–976`).
- `lyricSpanEnd` (`:460`, `:465`), `LyricRun.opensLyricSpan` (`dom/LyricRun.java:185`) and `LyricLayoutBuilder.opensExtender` compare `extend()` with an `Extend` constant.
- `LyricEditor` holds `openingExtend` (`:269–272`), and its `CommitSpec` carries a raw `(SyllableEnd, Extend)` pair.
- `SyllabicMapping.forExtend` (`io/musicxml/SyllabicMapping.java:95`) throws on `NONE`. `LyricBuilder` never passes `NONE` (`LyricBuilder.java:58`, `:81`), so the throw is dead.

### `LyricWrite` holds three kinds of write in one record

`LyricWrite(text, extend, syllableEnd)` (`dom/LyricWrite.java:29`) is a syllable write, a carrier write or an erasure, told apart at run time:

- `erases()` tests blank text on a non-carrier extend.
- `continuesIntoNext()` patches the mix: "a carrier continues nothing, whatever the caller asked for".
- A carrier extend with non-blank text is representable. `LyricChain.write` (`:227–228`) drops the text without a word.

`LyricEditor.ensureLyricFits` (`:785`) and `LyricChain.write` (`:222–233`) each build the `Lyric` from the same `LyricWrite`, the editor with its own syllabic rule `deriveProbeSyllabic` (`:839`).

### Blank text is tested before every syllable is built

The `Syllable` constructor normalizes the text and rejects blank text (`Lyric.java:78–82`). Every producer tests for blank text first, because otherwise the constructor throws:

- `NoteMapper.mapLyric` (`io/musicxml/NoteMapper.java`, before the `Syllable` it returns)
- `StaffElementIO` (`io/StaffElementIO.java:441`)
- `LegacyLyricsImporter.importLine` (`io/LegacyLyricsImporter.java:179`)
- `LyricWrite.erases()` (`dom/LyricWrite.java:38`), for the editor and `LyricChain.write`

The readers test the raw text and the constructor tests the normalized text. `processText` cannot make a non-blank text blank for any character an XML parser accepts, so the two agree.

### The fallbacks in `SyllabicMapping`

- `forSyllabic(@Nullable Syllabic)` (`io/musicxml/SyllabicMapping.java:68`) answers `SINGLE` for null (`:69`) and for a missing map entry (`:74`). `LyricBuilder` passes a non-null syllabic, and the map holds all four values, so both are dead. Each returns an arbitrary default.
- `forSyllabicToken(@Nullable String)` (`:81`) answers `SINGLE` for null (`:82`) and for an unknown token (`:87`). `NoteMapper.mapLyric` never passes null: it starts from `""` and takes `Syllabic.value()`. `MusicXmlWriter` writes one of the four tokens for every syllable, and the provenance gate rejects any file it did not write. The guide rule _Spend no effort on foreign input_ (`guides/subsystems/musicxml.md`) forbids a fallback for a construct the writer never emits.
- `StaffElementIO.getSyllabic` (`io/StaffElementIO.java:563–572`) answers `SINGLE` for an absent `<syllabic>` in a legacy file. That is legacy input, and it is live.

### Every guard on the current tree, with the callers that can produce what it rejects

| Guard | Producers | Item |
|---|---|---|
| `Syllable`: blank text (`Lyric.java:80`) | None. Every producer tests first (above). | 11 |
| `Syllable`: compound without a continuing syllabic (`:84`) | None. | 1 |
| `Melisma.of`, `End.of`: an `Extend` of the other kind (`:108`, `:134`) | None. Not checked; each returns an answer. | 9 |
| `LyricPosition`: an element the run does not hold (`LyricPosition.java:36`) | `LyricPosition.at` takes the element from the run. `LyricEditor.position()` (`:1122`) and `LineInvariants` (`:501`) pass a line and an element of it. None found. | — |
| `LyricRun.repairGraceHostMelismas`: a paired grace note with no host (`LyricRun.java:277`) | None found. `deleteRange` removes the glissando into a deleted host, and `Fragment.capture` trims an orphan. | 13 |
| `LyricRun.transferLyrics`: index out of range (`:202`) | None. | 6 |
| `LyricRun.syncGraceHostMelisma`: index out of range (`:228`) | None, as step 1 found. | 13 |
| `settleMelismaAcross`, `settleWordAcross`, `closeMelismaAt`, `endWordAt` ×2, `fixSuccessorSyllabic`, `previousLyricContinues`, `adjustSuccessorAfterMelismaCarrier`, `adjustNeighborsForLyricDeletion`, `endDanglingWord`, `terminatePrecedingContinueChain`, `buildBackwardChain` | None (table above). | 3 |
| `isWordContinuingLyric`: `\|\| syllable.compound()` (`:407`) | None: compound implies a continuing syllabic. | 1 |
| `backfillSyllabicAt`: a carrier (`:141`) | Live: an element can hold a carrier. | 1 (A deletes the method) |
| `removeCarriersFrom`: an element with no lyric (`:103`) | Live: a melisma passes an empty element. | — |
| `closeMelismaAt`: `default` (`:129`) | Live: `endDanglingChains` passes a lyric that may not sustain a melisma. | — |
| `removeLyric`: index out of range (`:589`) | None: `write`, `transferLyric` and `syncGraceHostMelisma` pass an index of the run. | 13 |
| `removeLyric`: no lyric (`:595`) | Live: whitespace typed on an element with no lyric erases nothing. | — |
| `transferLyric`: same index, out of range (`:612–614`) | None. | 6 |
| `transferLyric`: the source holds no syllable (`:618`) | Live: a host can hold a carrier. | — |
| `setMelisma`: no syllable (`:698`) | Live: the teardown branch reaches a grace note with no lyric. | — |
| `lyricSpanCovers`: the opener opens no span (`:479`) | Live: `LineInvariants` passes any element. | 5 |
| `forEachBetween`: the walk runs off the end (`:928`) | None. | 4 |
| `breakHyphenChain`: no predecessor (`:780`), predecessor does not continue (`:786`) | Not confirmed. Its comment says the chain "may have been broken from elsewhere while the editor was open". I found no edit that reaches the model while the lyric editor is open. | 13 |
| `LyricWrite.erases()`, `continuesIntoNext()`'s carrier rule (`LyricWrite.java:38`, `:47`) | Live, because the record admits the mixes. | 10 |
| `SyllabicMapping.forSyllabic` ×2, `forSyllabicToken` ×2, `forExtend` `NONE` | None (above). | 12, 9 |

### Every `@Nullable` in the target

| Site | Answer |
|---|---|
| `LyricPosition.atOrAfterGap`, `beforeGap`, `next`, `previous` | Honestly partial: the ends of the song. |
| `LyricRun.previousRun`, `nextRun` | Honestly partial. |
| `LyricRun.pairMelisma(@Nullable, @Nullable)` | Honestly partial: a grace or a host with no lyric for the script. Item 6 moves it into a parameter object. |
| `LyricChain.lyricAt`, `find` and its five wrappers, `previousLyricBearing`, `nextSyllableSlot`, `coveringLyricSpanOpener`, `stepForward`, `stepBackward`, `inChain` | Honestly partial. Item 3 changes what `find` returns, not whether it can miss. |
| `fixSuccessorSyllabic(@Nullable start)`, `previousLyricContinues(@Nullable start)` | Each takes a partial result. Item 1A deletes both. |
| `SyllabicMapping.forSyllabic(@Nullable Syllabic)`, `forSyllabicToken(@Nullable String)` | No caller passes null. Item 12. |

## What needs deciding

Each item can be decided alone. Where an item depends on another, it says so.

### Closed types

1. How a syllable joins the next

**Structure, option A.** A `Syllable` stores how it joins the next syllable, as a `SyllableEnd` (`WORD_END`, `CONTINUES`, `CONTINUES_COMPOUND`), in place of `syllabic` and `compound`. How it joins the previous syllable is not stored. `LyricChain` answers it with a query, `syllabicAt(position)`, which finds the previous syllable in the chain and reads its `SyllableEnd`. `LyricBuilder` writes `<syllabic>` from that query. The readers keep only the forward half of the token they read: `begin` and `middle` continue, and `single` and `end` end the word, with the compound marker as today. The legacy importer stores the delimiter it reads.

What goes: the constructor check at `Lyric.java:84`, the `|| compound()` in `isWordContinuingLyric`, `deriveSyllabic`, `fixSuccessorSyllabic`, `reletterSyllable`, `replaceSyllabicAndCompound`, `previousLyricContinues`, `adjustSuccessorAfterMelismaCarrier`, the successor branch of `adjustNeighborsForLyricDeletion`, `backfillSyllabicAt`, `LyricRun.backfillSyllabic` and its `PlacedLoad` stage, `LegacyLyricsImporter.deriveSyllabic`, and `wordFinalSyllabic`. The defect above cannot happen, because one rule answers the backward half. That rule is the one item 2 decides.

**Structure, option B.** `syllabic` and `compound` become one six-value enum: `SINGLE`, `BEGIN`, `BEGIN_COMPOUND`, `MIDDLE`, `MIDDLE_COMPOUND`, `END`. Each value answers `continues()`, `compound()` and the MusicXML token. The repairs stay, and `deriveSyllabic` takes a parameter object in place of two booleans. The defect is fixed by making `backfillSyllabicAt` and `previousLyricContinues` use one rule, the one item 2 decides.

| Option | Pros | Cons |
| --- | --- | --- |
| A. Store the forward join, derive the backward one | The two halves cannot disagree, so the repairs listed above have nothing to repair. The load-time backfill stage has nothing to do. The defect cannot recur. The two-boolean parameters go. | <span id="rd-c1">Writing `<syllabic>` walks back to the previous syllable for each syllable, on whatever line it is.</span> |
| B. One six-value enum | The constructor check goes. | The backward half stays a stored copy of the previous syllable's forward half, and the repairs that keep it current stay. A repair that misses a case leaves a wrong `<syllabic>` in the file, as the defect does today. |
| C. Keep two fields | —   | The constructor check stays. The two halves stay stored, and the defect needs its own fix. |

2. A melisma starts only on a word-final syllable

**The question, which is a domain call.** <span id="rd-c2">May a syllable both continue its word through a hyphen and start a melisma?</span> Today the layout draws only the hyphen for it, and the editor makes it on a paired grace note with a hyphenated syllable.

**If no**, the forward join and the melisma become one closed value. Under item 1A, `SyllableEnd` gains a fourth value, `MELISMA` (the word ends, and a melisma starts), and `Syllable.Melisma` goes, so a `Syllable` is `(script, text, end)`. Under item 1B, the six-value enum gains `SINGLE_MELISMA` and `END_MELISMA`, and `Syllable.Melisma` goes. Either way:

- `opensExtender`, the `!syllabicContinues` test in `pairMelisma`, and the comment and the word-final rewrite in `buildBackwardChain` go.
- `syncGraceHostMelisma` does not give a grace syllable that continues a melisma. The host then holds no lyric, as any note inside a hyphen chain does.
- The legacy importer reads `word_-` as a hyphen, which the layout draws today.
- The defect's two rules agree, so item 1B's fix needs no choice.

**If yes**, the state stays, and the three special cases stay. Item 1 must then choose which "previous syllable" rule is right when a melisma comes between: the one that skips carriers (the edit path today) or the one that stops at them (the load path today).

| Answer | Pros | Cons |
| --- | --- | --- |
| No: a melisma starts only on a word-final syllable | The state that three sites special-case cannot be built. The melisma and the join are one value. | A hyphenated syllable on a paired grace note loses the host's carrier. The layout already draws no extender for it. |
| Yes | —   | The three special cases stay. The two "previous syllable" rules stay a choice that item 1 must make. |

### Types for what a walk proved, and for values a call site can transpose

3. A search returns what it found

**Structure.** `find` returns a hit, `LyricAt<L extends Lyric>(LyricPosition<R> position, L lyric)`, or null when the search misses. A search for a syllable returns `LyricAt<Lyric.Syllable>`, and a search for any lyric returns `LyricAt<Lyric>`. The methods that take a found position (`endWordAt`, `closeMelismaAt`, `endDanglingWord`, `reletterSyllable`, `buildBackwardChain`) take the hit. The 13 tests in the table under _What each search proves_ go, `endWordAt`'s two throws among them.

A hit holds the lyric as it was when the search ran. No caller reads a hit after a write to the same element.

| Option | Pros | Cons |
| --- | --- | --- |
| A. Return a hit | The search's proof reaches the code that relies on it. 13 dead tests go, 3 of them throws. | No real downside. |
| B. Return a position | —   | Each caller reads the lyric again, as `@Nullable`, and tests again what the search proved. |

4. A stretch of the chain

**Structure.** `LyricChain` gives out a `ChainStretch(from, to)` only from a walk: `melismaStretchBack(current)` (from `previousLyricBearing`) and `melismaStretchForward(current)` (from `nextSyllableSlot`), each null when the walk finds nothing. The constructor is private to `LyricChain`. `buildBackwardChain(ChainStretch)`, `markMelismaCarrierRun(ChainStretch)` and `forEachBetween(ChainStretch, action)` take it, so "`to` after `from`, with no repeat between" is true by construction. The `RuntimeError.exit` in `forEachBetween` goes. `LyricEditor` asks the chain for the stretch where it asks today for `back` and `next`, and rejects the key on null as today.

Under item 3, the backward stretch also holds the hit at its start, which `buildBackwardChain` reads.

| Option | Pros | Cons |
| --- | --- | --- |
| A. A stretch built only by a walk | The two positions cannot be transposed, and the precondition holds by construction. | No real downside. |
| B. Two positions | —   | `buildBackwardChain(current, back)` and `markMelismaCarrierRun(current, next)` take their positions in opposite orders, and a transposed call compiles. The precondition stays a Javadoc line and a `RuntimeError.exit`. |

5. A lyric span as a value

**Structure.** `LyricChain.lyricSpan(opener)` returns a `LyricSpan(opener, end)`, or null when the lyric at `opener` opens no span. `LyricSpan.covers(position)` replaces `lyricSpanCovers(opener, position)`, and `span.end()` replaces `lyricSpanEnd(opener)`. `coveringLyricSpanOpener` returns the covering `LyricSpan`. The unchecked precondition of `lyricSpanEnd` and the `false` answer at `:479` become the null of `lyricSpan`, which `MissingLyricCheck` and `LineInvariants` test where they test `opensLyricSpan` today.

| Option | Pros | Cons |
| --- | --- | --- |
| A. `LyricSpan` | A span's end cannot be asked of an element that opens none. The opener and the position cannot be transposed. | No real downside. |
| B. Keep the three queries | —   | `lyricSpanEnd`'s precondition stays unchecked. `lyricSpanCovers` keeps two transposable positions. |

6. A grace pair names its two halves

**Structure.** `LyricRun.transferLyrics(fromIndex, toIndex)` goes. `GraceModeManager` calls `moveHostSyllablesToGrace(graceNoteIndex)`, made public, which keys the pair by its grace index alone. `LyricChain.transferLyric(fromIndex, toIndex)` becomes the body of `moveHostSyllableToGrace(graceIndex)`. `pairMelisma(graceLyric, hostLyric)` becomes a method of a parameter object, `GracePairLyrics(@Nullable Lyric grace, @Nullable Lyric host)`, which the two `layout` callers build from their columns.

| Option | Pros | Cons |
| --- | --- | --- |
| A. Key the pair by the grace | A host index and a grace index cannot be transposed, and the two dead guards on them go. `pairMelisma`'s two lyrics are named at the call site. | No real downside. |
| B. Keep the index pairs | —   | `transferLyrics(host, grace)` and `pairMelisma(grace, host)` take the two halves in opposite orders, and a transposed call compiles. |

### Enums over booleans

7. `mayCross`

**Structure.** `settleMelismaAcross` and `settleWordAcross` take a `GapCrossing` enum, `CROSSES` or `BREAKS`, in place of `boolean mayCross`. `LyricRun.settleChainsAcross` takes a `Function<Song.Script, GapCrossing>`.

| Option | Pros | Cons |
|---|---|---|
| A. `GapCrossing` | The call site says which mode it asks for. `.claude/rules/java.md` requires it. | No real downside. |
| B. Keep the boolean | — | A call reads `settleWordAcross(i, false)`. |

8. `isPaired`

**Structure, option A.** `LyricChain.syncGraceHostMelisma(graceIndex, isPaired)` splits into `establishPairMelisma(graceIndex)` and `tearDownPairMelisma(graceIndex)`, the two bodies it holds today. `LyricRun.syncGraceHostMelisma` chooses one per script.

**Structure, option B.** The boolean becomes an enum, `Pairing`, `PAIRED` or `UNPAIRED`.

| Option | Pros | Cons |
| --- | --- | --- |
| A. Two methods | Each method holds one body, and its name says what it does. | No real downside. |
| B. An enum | The call site says which mode it asks for. | One method keeps two bodies that share nothing. |
| C. Keep the boolean | —   | A call reads `syncGraceHostMelisma(i, true)`. |

### Boundary conversions

9. `Extend` exists only at the file edge

**Structure.** `Lyric.extend()` and `Lyric.isCarrier(Extend)` go. The two readers map a read `Extend` with one total switch to a `Carrier.End`, or to a `Syllable.Melisma` for a syllable. `Melisma.of` and `End.of` move into that switch, and so stop answering for an `Extend` they do not accept. The writer maps `Carrier.End` and `Syllable.Melisma` to `<extend type>`, so `forExtend` has no `NONE` case. Inside the model, `sustainsMelisma(Lyric)` switches on the record: a syllable that starts a melisma, or a carrier that continues one. `lyricSpanEnd`, `opensLyricSpan` and `opensExtender` switch on the record. `LyricEditor` holds the opening lyric, not its `Extend`.

This item is independent of items 1 and 2. If item 2 is "no", `Syllable.Melisma` is gone and the readers map `START` to `SyllableEnd.MELISMA` instead.

| Option | Pros | Cons |
|---|---|---|
| A. `Extend` only at the file edge | The model asks about a melisma in one form. The two unchecked preconditions and the dead `NONE` throw go. | No real downside. |
| B. Keep `extend()` | — | The model asks about a melisma in two forms, an `Extend` and a record. `Melisma.of` and `End.of` keep answering for input they forbid. |

10. A lyric write states its kind

**Structure.** `LyricWrite` becomes a sealed interface:

- `Erase()`.
- `Carrier(Lyric.Carrier.End end)`.
- `Syllable(String text, SyllableEnd end, Lyric.Syllable.Melisma melisma)`, with non-blank text.

The editor converts: its `CommitSpec` holds the shape of the commit without the text, and `CommitSpec.write(fieldText)` returns `Erase` when a syllable's text is blank. `LyricChain.write` switches on the write. `ensureLyricFits` allows an `Erase`, and probes the `Lyric` that a `LyricWrite.Syllable` or `LyricWrite.Carrier` builds, so the probe and the write build the same lyric. `erases()`, `isCarrier()`, `continuesIntoNext()` and `compound()` go.

Under item 11, `text` is a `SyllableText`. Under item 1A, the probe needs no syllabic, so `deriveProbeSyllabic` goes.

| Option | Pros | Cons |
| --- | --- | --- |
| A. A sealed write | A carrier write cannot hold text, and a syllable write cannot be blank. The editor and the chain build one lyric from one write. | No real downside. |
| B. Keep the record | —   | `continuesIntoNext()` keeps patching the carrier mix, and a carrier write keeps dropping text without a word. The probe keeps its own syllabic rule. |

11. Syllable text converted once

**Structure.** A record `SyllableText(String value)` holds normalized, non-blank text. `SyllableText.of(String raw)` normalizes with `processText` and returns null when the result is blank. `Lyric.Syllable` takes a `SyllableText`, so its constructor holds no check. The three readers and the editor call `of` and branch on null, where each tests `isBlank()` today.

| Option | Pros | Cons |
|---|---|---|
| A. `SyllableText` | The blank rule and the normalization are one conversion, applied to the normalized text. A `Syllable` cannot be built with blank text. | Each producer still branches, on null in place of `isBlank()`. |
| B. Keep the constructor check | The constructor stays the one place that rejects blank text. | Each producer repeats the blank test before it builds a syllable, on the raw text where the constructor tests the normalized text. |

12. The fallbacks in `SyllabicMapping`

**Structure.** `forSyllabic` takes a non-null `Syllabic` and switches on it, with no default. `forSyllabicToken` takes a non-null token and throws on an unknown one, which the reader reports as a damaged file. Under item 1A, `forSyllabic` takes what `syllabicAt` answers, and `forSyllabicToken` answers only whether the syllable continues.

**The question.** A SongScribe file whose `<syllabic>` token is not one of the four is damaged. Should the load fail, or should the reader log a warning and read the syllable as word-final? The musicxml guide rules out effort for foreign input, but not for a damaged SongScribe file.

| Option | Pros | Cons |
| --- | --- | --- |
| A. No default for a value the code cannot receive, and the question above for the unknown token | Two dead `@Nullable`s and two dead arbitrary defaults go. | No real downside. |
| B. Keep the defaults | —   | `forSyllabic` returns an arbitrary default for input it cannot receive. |

### Guards that no caller reaches, and no type retires

13. Delete them

Each row can be decided alone.

| Guard | Change |
|---|---|
| `LyricRun.repairGraceHostMelismas`, `index + 1 >= elementCount()` (`LyricRun.java:277`) | Delete. |
| `LyricRun.syncGraceHostMelisma`, the range test (`:228`) | Delete. |
| `LyricChain.removeLyric`, the range test (`:589`) | Delete. The `lyric == null` test stays. |
| `LyricChain.breakHyphenChain`, both early returns (`:780`, `:786`) | **Question:** can the song change while the lyric editor is open, so that the predecessor's word is already ended? If no, delete both. If yes, which edit does it, so that the Javadoc can name it? |

### What this step does not propose

- **A gap index type.** A gap index and an element index are both `int` (`LyricRun.settleChainsAcross`, `LyricPosition.atOrAfterGap`, `LyricChain.previousLyricBearing`). Gap `i` is the gap in front of element `i`, so the two have the same value for the same place, and no call site converts between them except `repairChainsAfterUntrackedInsertion` and `endChainsAtRepeats`, which settle `i` and `i + 1`. No guard depends on the difference.
- **The** `LyricPosition` **constructor check.** It is constructor validation on a record whose components are not a closed set.
- `StaffElementIO.getSyllabic`**'s** `SINGLE` **for an absent** `<syllabic>`**.** Legacy input can omit the element.
- `SyllabicMapping.forExtendType(null)` **as** `START`**.** It reads a self-closed `<extend/>`. I did not confirm whether a SongScribe writer ever wrote one.

---
roughdraft: "1.0"
comments:
  rd-c1:
    body: Not if you maintain the end state of the previous syllable when writing
    by: user
    at: "2026-11-30T22:03:47.945Z"
  rd-c2:
    body: I don't see how. They are both continuations, but hyphens join syllables whereas melismas cannot.
    by: user
    at: "2026-11-30T22:06:49.688Z"
  rd-c3:
    body: Unless commented, I accept the option with no downside (usually option A)
    by: user
    at: "2026-11-30T22:14:29.607Z"
    scope: document
