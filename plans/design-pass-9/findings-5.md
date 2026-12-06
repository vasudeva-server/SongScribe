# Design pass 9 — Lyrics: contracts

Paths are under `src/main/java/songscribe/`. Line numbers are from the tree at `8e8fe349`.

## What it found

### The classes

The register names `Lyric`, `LyricRun` and `DetachedLyricRun`. Steps 2 to 4 left fourteen types for this system. Each row below is one type, and a nested type folds into the row of its outer type:

- `Lyric` holds `Lyric.Syllable`, `Lyric.Carrier` and `Lyric.Carrier.End`.
- `LyricChain` holds `GapCrossing`, `Span`, `BackwardStretch` and `ForwardStretch`.
- `GracePairLyrics` holds `PairMelisma`.
- `LyricWrite` holds `Erase`, `Stored`, `Carrier` and `Syllable`.
- `StoredLyric` (`io/`) holds `SyllabicReader` and `Extend`.

`Line` implements the abstract members of `LyricRun` (`previousRun`, `nextRun`, `indexOf`, `lyricChain`, `modifyElement`). The interface Javadoc covers them, and `Line`'s own Javadoc belongs to the pass that takes `Line`.

### Counts

Counted in members. **Write** 23 · **update** 20 · **remove** 19.

| Class | Write / update / remove | What the class promises |
|---|---|---|
| `Lyric` | 1 / 1 / 1 | A lyric is a syllable or a text-less melisma carrier. `Carrier.End`'s two values have no statement of what each means. The class Javadoc's second sentence ("erasing a syllable removes its `Lyric` rather than storing one with blank text") is now carried by `SyllableText`. The first sentence of `opensLyricSpan` (`:38`) restates `SyllableEnd.opensLyricSpan`'s switch; the second states what a lyric span is, and stays. |
| `Syllabic` | 1 / 0 / 0 | No Javadoc. It is the MusicXML syllabic, which `dom` derives and never stores. The values follow the standard and need nothing. |
| `SyllableEnd` | 0 / 1 / 0 | The values state their meaning. `syllabicAfter` (`:66`) says "none" for a null `previous`, where null means that the syllable has no syllable before it in its chain. |
| `SyllabicSequence` | 0 / 1 / 0 | `MeasureBuilder.buildLine` (`io/musicxml/MeasureBuilder.java:191`) writes every `<syllabic>` from `advance`. `advance` is an algorithm with no full contract. Its one sentence ("called once for every element of every line, in order, repeats included") is the precondition of that contract. The rules it applies at a line break and at a repeat are in `guides/subsystems/lyrics.md`, so the contract is mechanical. |
| `SyllableText` | 1 / 0 / 0 | `of` (`:38`) returns null for blank text, and the Javadoc does not say so. `LyricWrite.syllable`, `StoredLyric.toLyric` and `LegacyLyricsImporter` branch on that null. |
| `AtRepeat` | 0 / 0 / 0 | Each value states what a walk does at a repeat. |
| `LyricAt` | 0 / 0 / 0 | A position and the lyric found there. The record says it. |
| `GracePairLyrics` | 2 / 0 / 0 | The components `grace` and `host` are `@Nullable` with no statement of what null means (no lyric for the script). `PairMelisma`'s two values have no statement of what each means. `LyricLayoutBuilder` (`layout/LyricLayoutBuilder.java:251`) and `HorizontalSpacingCalculator` branch on them. |
| `LyricWrite` | 0 / 1 / 0 | The class Javadoc names its reader, `LyricChain#write` (`:24`). `syllable`'s clause (whitespace-only text erases) is a promise that `LyricEditor.CommitSpec.Syllable.write` relies on, and stays. |
| `LyricPosition` | 4 / 4 / 1 | `atOrAfterGap`, `beforeGap`, `next` and `previous` return null with no statement of when; `atOrAfterGap` and `beforeGap` also have the unstated precondition `0 <= gapIndex <= run.elementCount()`. `nextSyllableSlot` and `previousSyllableSlot` are walks that the lyric editor relies on for Tab and the chain keys, and that `LyricPositionTest` and `LyricChainTest` derive from, so each gets a full contract; "when the steps run out first" does not name the repeat. `nextInChain` and `previousInChain` restate the guide's repeat rule beside their null meaning. `melismaStop`'s whole Javadoc restates the guide's paired-grace rule. |
| `LyricRun` | 4 / 3 / 7 | See below. |
| `DetachedRun` | 1 / 2 / 2 | The class Javadoc and `modifyElement` name the clipboard fragment and its clones. `previousRun` and `nextRun` restate the class Javadoc. `endDanglingChains` lands here with a full contract (item 2). |
| `LyricChain` | 8 / 6 / 7 | See below. |
| `StoredLyric` | 1 / 1 / 1 | `toLyric` is the decode that both readers share, and it has no full contract. The contract is mechanical: a round trip with `storedText`, and blank text gives null. `COMPOUND_WORD_MARKER` says "Shared by every serializer", which names its readers. `stripCompoundMarker` states its precondition as a fact about its callers. |

`LyricRun`**.**

- Write: `previousRun` and `nextRun` (null at the song's first and last line, and on a run that belongs to no line); `syncGraceHostMelisma` and `normalizeGracePair` (full contracts, items 10 and 11).
- Update: `indexOf` states its precondition as `@throws`, which `contracts.md` allows only in a full contract. `repairChainsAfterUntrackedInsertion` (item 5). `repairGraceHostMelismas` states the per-pair rules, which belong on `normalizeGracePair`.
- Remove: the class Javadoc lists what the type holds and restates the two chains from `guides/concepts/lyrics.md`. `modifyElement` ("Makes the change recoverable if the run requires it") describes the implementation. `settleChainsAcross` (`:68`) restates its parameter and the concepts guide's _Carrying a chain onward_. `settleLyricChainsBeforeInsertion` names another method's caller, and its `@param insertedRun must not be empty` is no precondition: an empty run breaks nothing. `interruptsLyricChains` has the same false `@param`. `endMelismasBeforePairedGraceNotes` restates the guide's paired-grace rule. `scripts` promises "first-seen order", and its one caller does not rely on the order.

`LyricChain`**.**

- Write: `write`, `deleteLyric`, `adjustNeighborsForLyricDeletion`, `breakChainAt` and `breakMelismaChain` (full contracts, items 8, 1, 7 and 9); `lyricSpan`, `backwardStretch` and `forwardStretch` (null meaning). `LineInvariants`, `PlaybackController`, `MissingLyricCheck` and `LyricEditor` branch on those nulls.
- Update: the class Javadoc says the chain is "on one `LyricRun`", where every walk follows the chain across a line break. `previousLyricBearing` says "null if there is none", where the walk also stops at a repeat. `hyphenChainPredecessor` names "the editor's dismiss adjustment". `moveHostSyllableToGrace` names `syncGraceHostMelisma`. `markMelismaCarrierRun` names "the editor's commit". `buildBackwardChain` states its bracket obligation as a fact about a detached run (item 3).
- Remove: `settleMelismaAcross` repeats `settleChainsAcross`'s paragraph. `endWordAt` describes the skip of an unchanged write. `syllableAtOrBefore` and `syllableAtOrAfter` repeat their name and `findSyllable`'s null clause. `hasFollowingTextBearingLyric` (`:281`) says that "a word runs on past its own melisma": step 3 made a syllable that continues its word unable to start a melisma, so the sentence is false. `endMelismaBeforeGrace` restates the guide's paired-grace rule. `endDanglingChains` repeats `LyricRun.endDanglingChains` word for word.

### Members whose promise lives on another member

- `LyricRun.repairChainsAfterDeletion` gets no full contract. Its two callers carry the outcome: `EditableRun.deleteRange` in its `@invariant` clauses, and `Song.deleteLine`, which states it relative to `deleteRange`.
- `LyricRun.settleLyricChainsBeforeInsertion` gets no full contract. `EditableRun.insertRun` is its one caller and the method that `LyricRunTest` derives from (item 12).

### The step 5 items in the record, read against the tree

| Raised item | Now |
|---|---|
| `melismaStopAt` tests `hostIndex < run.elementCount()` | The test is in `LyricPosition.melismaStop` (`dom/LyricPosition.java:120`). No caller reaches it on a paired grace note with no host. Item 4. |
| `storesSameLyric`'s Javadoc and blank carrier text | `storesSameLyric` does not exist. `LyricChain.write` compares with `equals` (`:178`). |
| The dead guards in `findings-1-2.md` | Step 3 deleted each one, or a type retired it. Two preconditions that a deleted guard protected are not stated: `syncGraceHostMelisma` reads `graceIndex + 1` (`dom/LyricRun.java:186`), item 10; `melismaStop` reads past the grace note, item 4. |

### A defect: the Delete key keeps the carriers of a deleted syllable

`ScoreViewController.handleDelete` (`ui/component/ScoreViewController.java:807–808`) deletes a selected lyric through `LyricChain.deleteLyric` (`dom/LyricChain.java:438`). `deleteLyric` calls `removeLyric` and then `adjustNeighborsForLyricDeletion`. Only a syllable can be selected, because a carrier gets no lyric box (`layout/LyricLayoutBuilder.java:230–236`).

- **A syllable that starts a melisma.** Its carriers stay, with no syllable before them. The lyric editor's erase of the same syllable goes through `write`, which removes them first (`:165–168`).
- **A syllable on a paired grace note.** The host keeps the `STOPS` carrier of the pair's melisma. `write` syncs the pair after an erase (`:187–189`); `removeLyric` does not.

The path at `3e6dc905` did the same, so the defect is older than this pass. Item 1 holds the fix.

## What needs deciding

### Structure

1. The Delete key erases a syllable as the editor does

`deleteLyric(index)` calls `write(index, new LyricWrite.Erase())` and then `adjustNeighborsForLyricDeletion(index)`. Then the two paths erase in one way, and the carriers and the pair's melisma go with the syllable.

`deleteLyric`'s full contract is the promise in item 7, preceded by the erase.

Test row, proposed for step 6: _deleting a syllable that starts a melisma removes its carriers, and deleting a paired grace note's syllable removes its host's carrier_ — invariants spanning several calls.

**Question:** is this the shape of the fix, or must the Delete key differ from the editor's erase in some case?

2. `endDanglingChains` goes on `DetachedRun`

`LyricChain.endDanglingChains` requires that "the run must belong to no line, so that its walks stop at its own ends" (`dom/LyricChain.java:569`). `LyricRun.endDanglingChains` (`dom/LyricRun.java:273`) states no such precondition, and `Line` inherits it. On a `Line`, its walks run on into the neighboring lines. Its one caller is `Fragment.capture`, on a `DetachedRun`.

Move `endDanglingChains` from `LyricRun` to `DetachedRun`. `LyricRun.scripts`, whose one caller it is, moves with it as a private member. `LyricChain.endDanglingChains` stays package-private, with its precondition.

Its full contract: every word that runs past an end of the run ends on its last syllable inside the run; a melisma that runs in at the head loses its carriers; a melisma that runs out at the tail closes on its last lyric inside the run. `Fragment.capture` relies on all three (`ui/clipboard/Fragment.java`, its class Javadoc). That is the existing promise, and it asks nothing.

3. Where the bracket obligation is stated

`LyricRun`'s class Javadoc states it once. Then `LyricRun` restates it on seven methods and `LyricChain` on eleven, in two wordings ("inside a modification bracket", "from inside a `Song#withModification` bracket"). The public writers `breakChainAt`, `breakHyphenChain`, `breakMelismaChain` and `markMelismaCarrierRun` do not state it.

State it once on each class: on `LyricRun`, that `modifyElement` on a run that records edits must be called inside a modification bracket; on `LyricChain`, that every method that writes a lyric has that obligation when its run records edits. Delete the eighteen per-method notes. The load-time methods keep "Must be called during a load", because that is a different obligation.

**Question:** confirm, or keep the notes per method.

4. `melismaStop`'s host test is dead

`LyricPosition.melismaStop` (`:117–122`) returns `this` when the paired grace note has no element after it. A `Line` never ends on a paired grace note (step 3 found no producer), and `Fragment.capture` trims one from the tail before it makes a `DetachedRun`. The fallback returns a plausible wrong answer.

Delete the `hostIndex < run.elementCount()` test. State on `LyricRun`'s class Javadoc the invariant that `melismaStop`, `syncGraceHostMelisma`, `normalizeGracePair`, `moveHostSyllablesToGrace`, `establishPairMelisma` and `tearDownPairMelisma` all read: _a paired grace note on the run has its host directly after it._

5. An untracked insertion always breaks the chains

`repairChainsAfterUntrackedInsertion` (`dom/LyricRun.java:123`) settles both gaps with `BREAKS`. The tracked path, `settleLyricChainsBeforeInsertion`, breaks only when an inserted element interrupts lyric chains. The one caller of the untracked path inserts a grace note (`EditableRun.repairNeighborsAfterUntrackedInsertion`, from `GraceModeManager.enterGraceNotePaired`), and a grace note interrupts (`ElementType.interruptsLyricChain`, `dom/ElementType.java:327`), so the two paths agree today.

- **A.** State the precondition: the inserted element interrupts lyric chains. No real downside.
- **B.** Judge the element with `interruptsLyricChain`, as the tracked path does, and break only when it interrupts. No real downside.

6. Rename `hasFollowingTextBearingLyric`

"Text-bearing lyric" is the word for a syllable from before step 3. The method answers whether a syllable follows the position in its chain. Rename it to `hasSyllableAfter`. Its Javadoc's one clause is the false one under _Remove_ above, so it has no Javadoc after the rename.

### Domain promises

`LyricChain`

**7.** `adjustNeighborsForLyricDeletion(index)` — `LyricEditor.applyDismissAdjustment` and `deleteLyric`.

- **Proposing:** the element at `index` holds no lyric for the script (precondition). Afterwards, the nearest lyric before `index`, across a line break and not past a repeat, no longer reaches the empty element in a way that leaves nothing at the end of it: a carrier closes its melisma; a syllable that continues its word, with no syllable after it before a repeat or the end of the song, ends its word. A syllable that continues its word and has a syllable after it keeps its word, which now runs across the empty element. A syllable that starts a melisma keeps its melisma, which now runs across the empty element to the next lyric.
- **Today:** the body does exactly this.
- **Also defensible:** the word or the melisma that ran into the deleted syllable ends on the syllable before, so that deleting a middle syllable splits its word in two, and deleting the syllable after a melisma's syllable does not lengthen the extender. **Question:** after the deletion of the syllable that follows a melisma's syllable, does the extender run on across the now-empty note, as today, or does the melisma end on its syllable?
- **Where from:** the body and its two callers.

**8.** `write(index, write)` — `LyricEditor.commitInner`.

- **Proposing:** afterwards the element holds exactly the lyric the write names for the script, or none for an erasure. If the element sustained a melisma before and does not after, every carrier that the melisma fed is gone, up to and including its closing carrier. If the element is a paired grace note, its host follows the text as `syncGraceHostMelisma` states (item 10). A write that leaves the element's lyric as it was records no change, which `commitInner` relies on ("Same-state and empty-on-empty commits emit no mutations").
- **Today:** the body does exactly this.
- **Also defensible:** a write that drops a melisma keeps its carriers, so that typing the melisma's syllable again restores it. I found no caller that wants that.
- **Where from:** the body and `commitInner`.

**9.** `breakChainAt(index)` **and** `breakMelismaChain(index)` — the lyric editor, when text replaces a carrier (`breakChainCommitAndAdvance`, `startMelismaOnNextElement`, `applyDismissAdjustment`) and when the user clears a melisma placeholder (`commitInner`).

- **Proposing:** after `breakChainAt`, no melisma runs through the element at `index`: a melisma that ran into it closes on the lyric before it, and the carriers after it that continued that melisma are gone. The element's own lyric is unchanged. A paired grace note's pair melisma then follows its text as item 10 states. `breakMelismaChain` first removes the carrier at `index`, then does the same.
- **Today:** the body does exactly this.
- **Also defensible:** the carriers after the element stay and carry the melisma on from the text typed over the carrier, so that the new syllable takes over the melisma. The editor starts a new melisma from the typed text only on `_`.
- **Where from:** the body and the editor's callers.

`LyricRun`

**10.** `syncGraceHostMelisma(graceIndex)` — `LyricChain.write`, `LyricChain.breakChainAt`, `normalizeGracePair`, `ScoreViewController.deleteSelectedTarget` (`:897`) and `SlideOperations.applySlides` (`:146`), the last two after they remove a slide.

- **Proposing:** the element at `graceIndex + 1` is in the run (precondition, from item 4). For each script that either element holds: when the grace note is paired and holds a syllable, a syllable that continues its word leaves the host with no lyric, and a word-final syllable starts a melisma that a `STOPS` carrier on the host closes, unless the host already holds a carrier, which carries a melisma on past it. Otherwise the pair's own melisma, a syllable on the grace note and a `STOPS` carrier on the host, is removed, and the syllable ends its word. A grace note that holds a carrier, and a host `STOPS` carrier reached by a melisma that began before the grace note, are left as they are. A second call changes nothing.
- **Today:** the body does exactly this.
- **Also defensible:** when a slide is removed, the grace note and its host become two plain notes, and the melisma between them is an ordinary two-note melisma that stays. Today it is removed. **Question:** when a grace note stops being paired, does its melisma to the former host go, as today, or stay as an ordinary melisma?
- **Where from:** the existing Javadoc, the body, and the two slide-removal callers.

**11.** `normalizeGracePair(graceIndex)` — `GraceModeManager.enterGraceNotePaired` (`ui/edit/GraceModeManager.java:594`) and `repairGraceHostMelismas`.

- **Proposing:** for each script in which the grace note holds no lyric and the host holds a syllable, the syllable moves to the grace note with its melisma closed. Then the pair is as `syncGraceHostMelisma` leaves it. When both hold a syllable, the grace note's stays and the host's goes. `repairGraceHostMelismas` then states only that every pair on the run is normalized, and that a second load changes nothing.
- **Today:** the body does exactly this. The rules are on `repairGraceHostMelismas` today; the move puts them on the method that both callers rely on.
- **Also defensible:** none found; the rules are the existing clauses.

`EditableRun` (row 6's file, a member of this subsystem by `guides/subsystems/lyrics.md`)

**12.** `insertRun`**'s lyric outcome.** Its `@effects` says "with the neighbor repairs applied", which names no outcome. `LyricRunTest` derives fourteen cases from the lyric half.

- **Proposing:** two `@invariant` clauses. In every script, a run that holds an element that interrupts lyric chains (a note, a grace note or a repeat) ends every word and every melisma that ran across the gap; a run of only rests, barlines, breath marks and key changes leaves every word and every melisma whole across it.
- **Today:** the body does exactly this.
- **Also defensible:** a note inserted inside a melisma joins it and takes a carrier, so that the melisma grows by one note. Today the melisma ends at the gap.
- **Where from:** `ElementType.interruptsLyricChain`'s Javadoc and `LyricRunTest`.

### Outside this step's axis

Each item is a design flaw, not a defect. Whether to fix it now or carry it forward is yours.

**13. One step along a chain is written twice.** `LyricChain` has a private `Direction` enum, a private static `step(position, direction)` and a private static `inChain` (`dom/LyricChain.java:260–279`). `LyricPosition` has the same three (`dom/LyricPosition.java:156–171`): its `step(direction, AtRepeat.STOP)` is `LyricChain.step`, and the two `inChain` bodies are the same. Correct structure: one package-private `Direction` in `dom`, and one package-private `LyricPosition.step(Direction, AtRepeat)` and `inChain` that `LyricChain` calls.

**14. Public members that no caller outside their type uses.** No test calls any of them.

- `LyricChain`: `clearForwardCarriers`, `hasFollowingTextBearingLyric`; the constructor, which only `Line.lyricChain` and `DetachedRun.lyricChain` call.
- `LyricRun`: `moveHostSyllablesToGrace`, and `scripts` (item 2).
- `LyricPosition`, used only in `dom`: `beforeGap`, `previous`, `nextInChain`, `previousInChain`, `carriesChain`, `canBearSyllable`, `isPairedGraceNote`, `melismaStop` and `modifyElement`.
- `StoredLyric`: `LEGACY_COMPOUND_WORD_MARKER` and `COMPOUND_WORD_MARKERS`.

Correct structure: private where the one caller is in the type; package-private where the callers are in `dom`.


## Resolved

- Items 7 to 12 are withdrawn. No caller acts on the rule that a chain repair applies, so none of `write`, `adjustNeighborsForLyricDeletion`, `deleteLyric`, `breakChainAt`, `breakMelismaChain`, `syncGraceHostMelisma`, `normalizeGracePair`, `endDanglingChains` or `insertRun`'s lyric half gets a full contract. The rule text that `syncGraceHostMelisma`, `repairGraceHostMelismas`, `settleLyricChainsBeforeInsertion`, `moveHostSyllableToGrace`, `buildBackwardChain` and `markMelismaCarrierRun` already state is removed. They keep their preconditions only.
- `nextSyllableSlot`, `previousSyllableSlot`, `SyllabicSequence.advance` and `StoredLyric.toLyric` get no full contract. Each keeps its precondition or its null clause.
- `Span.end()` keeps its Javadoc: `MissingLyricCheck` acts on what a span covers.
- Item 1: `deleteLyric` erases through `write`, then calls `adjustNeighborsForLyricDeletion`.
- Item 2: `endDanglingChains` and `scripts` move to `DetachedRun`, with no full contract.
- Item 3: the bracket obligation is stated once on `LyricRun` and once on `LyricChain`, and the per-method notes go.
- Item 4: as proposed.
- Item 5: option B. The untracked insertion breaks the chains only when the inserted element interrupts them.
- Item 6: as proposed.
- Items 13 and 14: fixed in this step.

---
roughdraft: "1.0"
comments:
  rd-c1:
    body: Did you read the contracts.md guide first? You're asking me lots of questions about contracts restating implementation in prose.
    by: user
    at: "2026-12-02T00:56:10.319Z"
    scope: document
