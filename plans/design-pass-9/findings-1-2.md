# Design pass 9 — Lyrics: inventory and class design

Target: `dom`: `Lyric`, `LyricRun`, `DetachedLyricRun`. Tests: `LyricRunTest`.

All paths are under `src/main/java/songscribe/` unless they start with `src/test`.

## What it found

### The types and what each fails to carry

`Lyric` (`dom/Lyric.java:39`) is one record for two kinds of value. A _syllable_ (`Extend.NONE` or `Extend.START`) has text and a syllabic. A _carrier_ (`Extend.CONTINUE` or `Extend.STOP`) has no text, no syllabic and no compound flag. The record holds both kinds in one shape: `syllabic` is `@Nullable`, and it is null exactly on a carrier. The compact constructor (`:55–92`) rejects the illegal mixes at run time with six checks:

1. A carrier with text (`:62`).
2. A carrier with a syllabic (`:67`).
3. A compound carrier (`:72`).
4. A syllable with blank text (`:77`).
5. A syllable with no syllabic (`:82`).
6. A compound syllable whose syllabic does not continue (`:87`).

Checks 1–5 exist only because the two kinds share one shape. Check 6 exists because `syllabic` and `compound` are two fields for one value: of the eight combinations, only `SINGLE`, `BEGIN`, `BEGIN`+compound, `MIDDLE`, `MIDDLE`+compound and `END` are legal.

`Extend` (`:133`) also mixes the two kinds. `NONE` and `START` belong to a syllable, and `CONTINUE` and `STOP` belong to a carrier. `Lyric.isCarrier(Extend)` (`:109`) is the partition, written as a static method.

Code that asks "is this a carrier" asks it in three different ways:

- `lyric.isCarrier()` or `Lyric.isCarrier(extend)`: `LyricRun.java:91`, `:210`, `:239`, `:412`, `:758`, `:880`, `:890`, `:970`; `LyricWrite.java:30`; `LyricEditor.java:336`; `NoteMapper.java:516`, `:532`; `StaffElementIO.java:435`.
- `lyric.syllabic() == null` or `!= null`: `LyricRun.java:334`, `:522`, `:538`, `:648`; `LyricChainEditor.java:288`.
- An explicit `extend == STOP || extend == CONTINUE`: `LyricRun.java:298`; `LyricChainEditor.java:159`; `StaffElementIO.java:440–441` (`getSyllabic`).

The test "the melisma is open here" (`extend == START || extend == CONTINUE`) is written out at `LyricRun.java:89–90` and `:263`, and as `LyricChainEditor.sustainsMelisma` (`:255`).

`LyricRun` (`dom/LyricRun.java:59`) is an interface of default methods. It holds four things:

1. The syllabic-chain and melisma-chain repairs for edits.
2. The glissando repair for an insertion or a deletion: `removeGlissandoInto` (`:152`), and the glissando half of `repairNeighborsAfterInsertion` (`:175–183`). A glissando is a note's slide to its successor. It is not a lyric.
3. The load-time repairs: `backfillSyllabic` (`:275`) and `repairGraceHostMelismas` (`:847`).
4. The lyric queries that `layout`, `lint` and the renderer read: `lyricSpanEnd` (`:595`), `opensLyricSpan` (`:564`), `pairMelisma` (`:820`), and the types `LyricSpanEnd` and `PairMelisma`.

Through `EditableRun` (`dom/EditableRun.java:35`) the interface is mixed into `Line`. So `Line` gets 22 public default methods for lyrics and glissandos, and the two public nested types `LyricSpanEnd` and `PairMelisma`. The interface also declares the constant `LyricRun.LOG` (`:61`), which every interface field makes public. An interface cannot hold an instance field, so a run cannot hold anything that a chain walk would need, such as its neighboring runs.

The one abstract member is `modifyElement` (`:66`). It is the only thing that varies between the two implementors:

- `Line` (`Line.java`, `modifyElement[0]`) records an `ElementModification`.
- `DetachedLyricRun` (`DetachedLyricRun.java:65`) runs the mutator and records nothing.

Every chain walk takes `(index, script)` and walks one script. The guide rule "lay out, paint and edit exactly one script at a time" (`guides/subsystems/lyrics.md`) describes a per-script unit, but no type models one script's chain on a run.

Every walk stops at the ends of its run. A line break therefore ends every chain. This is the second claimed finding in the record.

The walks do not agree on the upper bound:

- `elementCount()`: `lyricBearingIndexAtOrAfter` (`:492`), `previousLyricBearingIndex`'s callers, `textBearingIndexAtOrAfter` (`:535`), `backfillSyllabic` (`:276`), `lyricSpanEnd` (`:596`), `adjustSuccessorAfterMelismaCarrier` (`:645`), `repairGraceHostMelismas` (`:848`).
- `effectiveElementCount()`: `removeCarriersFrom` (`:231`), `removeLyricForScript` (`:716`), `transferLyricForScript` (`:748`), `syncGraceHostMelisma` (`:800`), `endDanglingChainsForScript` (`:977`), `scripts` (`:999`).

A terminal barline holds no lyric, so the two bounds give the same answer today. No type or comment states that.

`DetachedLyricRun` (`dom/DetachedLyricRun.java:35`) is the one `StaffElementRun` that is backed by a bare list. It has two uses, and only one of them is about lyrics:

- `Fragment.capture` (`ui/clipboard/Fragment.java:131`) uses it to end the lyric chains that run off a copied fragment.
- `Fragment.run` (`Fragment.java:214–216`) returns it typed as a plain `StaffElementRun`, for three key queries: `keyAtEndUnder`, `redundantKeyChangeRanges` and `leadingBars`. `StaffElementRunTest` also builds it as a plain run.

### Chain-repair code outside `LyricRun`

`guides/subsystems/lyrics.md` states that a chain repair is written on `LyricRun`, never at a call site. These sites write chain state themselves:

- `LyricChainEditor` (`ui/component/LyricChainEditor.java`) binds one `Line` and one script.
  
  - `terminatePrecedingContinueChain` (`:122–144`) is `LyricRun.closeMelismaAt` (`:254–270`) again: `CONTINUE` becomes `STOP`, `START` becomes `NONE`.
  - `clearForwardCarriers(i)` (`:146–172`) is `LyricRun.removeCarriersFrom(i + 1)` (`:230–252`) again.
  - `rewriteLyricExtend` (`:249–253`) is `LyricRun.setExtendForScript` (`:923–934`) again.
  - `breakMelismaChain` (`:104–106`) removes a lyric through `modifyElement` by hand, which is `LyricRun.removeLyricForScript` (`:715–727`).
  - `buildBackwardChain` (`:177–220`) and `markMelismaCarrierRun` (`:225–247`) write the carriers of a melisma by hand.
  - `wordFinalSyllabic` (`:259–266`) is a syllabic rule with no other home.
- `ScoreViewController.handleDelete` (`ui/component/ScoreViewController.java:794–797`) removes a lyric through `modifyElement` by hand, and then calls `adjustNeighborsForLyricDeletion`.
- `LegacyLyricsImporter.deriveSyllabic` (`io/LegacyLyricsImporter.java`) is the same table as `LyricRun.deriveSyllabic` (`LyricRun.java:936–942`), with the arguments renamed (`inWord`, `hasDelimiter`).

All of these writes go through `Line.modifyElement`, so undo records them. The guide's stated reason for the rule does not apply to them, but the rule itself does.

### Two types for one commit intent

`LyricWrite` (`dom/LyricWrite.java`) derives `isCarrier`, `erases`, `continuesIntoNext` and `compound` from `(text, extend, syllableEnd)`. `LyricEditor.CommitIntent` (`ui/component/LyricEditor.java:325–341`) derives `wantsCarrier`, `wantsContinues` and `wantsCompound` from `(syllableEnd, extend)`, without the carrier rule that `LyricWrite` applies to `continuesIntoNext`. Two comments warn that the two can disagree: `LyricRun.java:368–371`, and the `CommitIntent` Javadoc (`LyricEditor.java:328–330`).

### Every `@Nullable`

| Site | What it is | Answer |
|---|---|---|
| `Lyric.syllabic` (`Lyric.java:40`) | null exactly on a carrier | none of the three: the type holds two concepts |
| `LyricRun.firstLyricBearingIndex`, `lyricBearingIndexAtOrAfter`, `previousLyricBearingIndex`, `previousTextBearingIndex`, `textBearingIndexAtOrAfter` (`:487–544`) | no such element on the run | honestly partial |
| `LyricRun.fixSuccessorSyllabic(@Nullable Integer index, …)` (`:430`) | null selects "start from the run's head" | a mode carried by null |
| `LyricRun.storesSameLyric(@Nullable Lyric existing, …, @Nullable Syllabic, …)` (`:410`) | no stored lyric; carrier syllabic | `existing` honestly partial; `syllabic` follows `Lyric.syllabic` |
| `LyricRun.pairMelisma(@Nullable Lyric, @Nullable Lyric)` (`:820`) | a grace or a host with no lyric | honestly partial |
| `Lyric.syllabicContinues(@Nullable Syllabic)` (`:105`) | carrier syllabic | follows `Lyric.syllabic` |
| `LyricChainEditor.wordFinalSyllabic(@Nullable Syllabic)` (`:259`) | carrier syllabic | follows `Lyric.syllabic` |

### Every guard, with the callers that can produce what it rejects

| Guard | Callers that can produce the value |
|---|---|
| `Lyric` constructor, checks 1–6 (`Lyric.java:61–91`) | The legacy reader can build a carrier with text from a damaged `.mssw` file (`StaffElementIO.java:438–440`): it clears the syllabic of a carrier, but not the text. `NoteMapper.mapLyric` clears both, and drops blank text. `LyricEditor.ensureLyricFits` builds a probe `Lyric` from the field text, and skips the probe only for empty text. **This is a defect.** The field can hold whitespace-only text: the space key is consumed, but the document filter (`filterInsertion`) passes a one-character insertion through unchanged, so a pasted single space, or an ideographic space (U+3000) from an input method, goes into the field. Every commit path calls `ensureLyricFits` first: Enter, Space, the advance and melisma paths, a focus loss and an outside click. On a commit, `ensureLyricFits` then builds the probe with that text, and check 4 throws. `commitInner` does not throw, because `LyricWrite.erases()` tests `isBlank()`. Item 6 fixes it. No other site found. |
| `endWordAt`: no lyric, or a carrier (`LyricRun.java:329–337`, throws) | None. `settleWordAcross` passes a text-bearing index; `endDanglingWord` and `LyricChainEditor.breakHyphenChain` pass a continuing syllable. |
| `closeMelismaAt`: no lyric (`:257`) | None. |
| `closeMelismaAt`: melisma not open (`:263`) | `endDanglingChainsForScript` (`:982`). |
| `removeLyricForScript`: index out of range (`:716`) | None. |
| `removeLyricForScript`: no lyric (`:722`) | `writeLyricForScript`, on an erase where nothing is stored. |
| `transferLyricForScript`: same index, or out of range (`:750–754`) | None. |
| `transferLyrics`: out of range (`:774`) | None. |
| `syncGraceHostMelisma`: out of range (`:800`) | `repairGraceHostMelismas`, `LyricChainEditor`, `LyricEditor` and `GraceModeManager` guard first. `ScoreViewController.deleteSelectedTarget` (`:886`) and `SlideOperations.applySlides` (`:146`) test a flag taken before their edit. Their edit removes a slide only, and removes no element, so the host is present at the call: a paired grace note is created in front of its host (`GraceModeManager.enterGraceNotePaired`), `deleteRange` removes the glissando into a deleted host, and no untracked `removeElement` caller removes a host. None. |
| `syncGraceHostMelismaForScript`: `!graceLyric.text().isBlank()` (`:881`) | None: the constructor refuses blank text on a syllable. |
| `isWordContinuingLyric`: `\|\| lyric.compound()` (`:549`) | None: the constructor refuses a compound flag without a continuing syllabic. |
| `setExtendForScript`: no lyric (`:927`) | `syncGraceHostMelismaForScript` teardown (`:917`), when the grace has no lyric. |
| `adjustNeighborsForLyricDeletion`: no lyric at the found index (`:672`) | None. |
| `fixSuccessorSyllabic`: no lyric at the found index (`:440`) | None. |
| `previousLyricContinues`: no lyric at the found index (`:481`) | None. |
| `LyricChainEditor.buildBackwardChain`: no lyric (`:182`, exits) | None: the caller takes the index from `previousLyricBearingIndex` in the same call (`LyricEditor.java:1306`). |
| `LyricChainEditor.wordFinalSyllabic`: `case null` (`:264`, exits) | None: the caller has just excluded both carrier extends. |

### Methods whose callers rely on a promise the design cannot enforce

| Method | Production callers |
|---|---|
| `repairNeighborsBeforeInsertion`, `repairNeighborsAfterInsertion` | `EditableRun.insertRun`; `AcceptedInsertion.land` (`ui/component/score/AcceptedInsertion.java:58–70`), which skips both on an append |
| `repairNeighborsAfterUntrackedInsertion` | `GraceModeManager.enterGraceNotePaired` (`ui/edit/GraceModeManager.java:589`) |
| `scriptsWithWordEndIn`, `repairChainsAfterDeletion`, `removeGlissandoInto` | `EditableRun.deleteRange` |
| `writeLyricForScript` | `LyricEditor.commitInner` (`:980`) |
| `endWordAt` | `LyricChainEditor.breakHyphenChain` (`:98`) |
| `adjustNeighborsForLyricDeletion` | `LyricEditor.applyDismissAdjustment` (`:1403`); `ScoreViewController.handleDelete` (`:797`) |
| `adjustSuccessorAfterMelismaCarrier` | `LyricChainEditor.buildBackwardChain` (`:218`), `markMelismaCarrierRun` (`:246`) |
| `transferLyrics` | `GraceModeManager.enterGraceNotePaired` (`:604`) |
| `syncGraceHostMelisma` | `GraceModeManager` (`:609`); `LyricChainEditor.breakChainAtCurrentElement` (`:117`); `LyricEditor.commitInner` (`:987`); `ScoreViewController.deleteSelectedTarget` (`:886`); `SlideOperations.applySlides` (`:146`) |
| `repairGraceHostMelismas`, `backfillSyllabic` | `PlacedLoad.repair` (`dom/PlacedLoad.java:40–41`) |
| `endDanglingChains` | `Fragment.capture` (`:131`) |
| `previousLyricBearingIndex` | `LyricEditor.handleHyphen` (`:1163`), `replaceLyricWithMelisma` (`:1262`), `extendChainBackward` (`:1306`); `LyricChainEditor` (`:66`, `:80`, `:122`) |
| `hasFollowingTextBearingLyric` | `LyricChainEditor.isInsideHyphenChain` (`:76`) |
| `lyricSpanEnd`, `opensLyricSpan` | `LineInvariants.isLyricSpanPlaying` (`ui/renderer/LineInvariants.java:491–496`); `MissingLyricCheck.check` (`lint/MissingLyricCheck.java:73–86`), which carries `openAtRunEnd` into the next line |
| `pairMelisma` | `LyricLayoutBuilder.build` (`layout/LyricLayoutBuilder.java:214`); `HorizontalSpacingCalculator.graceHostPairMelisma` (`layout/HorizontalSpacingCalculator.java:754`) |
| `Lyric.withExtend`, `Lyric.carrier` | `LyricRun`; `LyricChainEditor` |
| `Lyric.stripCompoundMarker` | `NoteMapper.mapLyric` (`:526`); `StaffElementIO` (`:426`). The two readers are its only callers. |
| `Lyric.COMPOUND_WORD_MARKER` | `LyricBuilder.syllableText` (`io/musicxml/LyricBuilder.java:98`), the writer |

### Methods a test derives from

- `LyricRunTest` derives from `EditableRun.insertRun` (four parameterized tests and `testAnInterruptingInsertionFindsAChainsNeighborPastAnElementHoldingNoLyric`) and from `lyricSpanEnd` (`testASpanEndsAtTheFirstOfItsFourEnds`).
- `LineDeletionTest.testDeleteRangeLeavesWholeWordsAndWholeMelismas` derives from `EditableRun.deleteRange`, so it reaches `repairChainsAfterDeletion`. It belongs to row 6, but it is the only test of the deletion repair.
- `SongLoadTest` has one case on the load repairs: "the syllabic backfill sees the grace-host melisma repair's result". It loads a paired grace note followed by a `BEGIN` and an `END` syllable through `SongFactory.loadSong`, and asserts that the syllable after the host becomes `SINGLE`. It derives from the stage order in `PlacedLoad.repair`, not from a contract of `repairGraceHostMelismas` or `backfillSyllabic`.
- `MissingLyricCheckTest` does not reach the load repairs. It builds its songs through `SongFactory.songOfLines`, which calls `buildSong`, and `buildSong` does not run `SongLoad.run`.
- Every test that loads through `SongLoad.run` (`SongFactory.loadSong`, `loadCompactSong`, `loadSongWithMarks`, and the MusicXML reader through `SongMapper.map`) runs both load repairs on the way to something else.
- No test derives from `writeLyricForScript`, `endWordAt`, `adjustNeighborsForLyricDeletion`, `adjustSuccessorAfterMelismaCarrier`, `syncGraceHostMelisma`, `repairGraceHostMelismas`, `backfillSyllabic`, `endDanglingChains`, `transferLyrics`, `pairMelisma` or any `Lyric` member.

### Guides for this subsystem

- `guides/subsystems/lyrics.md`: membership, and three rules.
- `guides/concepts/lyrics.md`: script, syllabic chain, melisma chain, bearing syllable text, carrying a chain onward.

### Test classes

| Class | Cases | What it covers |
|---|---|---|
| `LyricRunTest` | 25 | An insertion of each of 4 transparent and 3 interrupting element types, against a word and against a melisma (14). An interrupting insertion whose chain neighbor stands past an element with no lyric (3). Each end of `lyricSpanEnd` (8). |
| `LineDeletionTest` (lyric part) | one parameterized test over `lyricCases` | Row 6's test of `deleteRange` on words, melismas and grace pairs. |
| `StaffElementLyricsTest` | 1 | `StaffElement.putLyric` and `removeLyricForScript` keep at most one lyric per script. Row 5's type. |

### The claimed findings, read against the tree

- **The content-model finding.** It names `Lyric.carrier(verse, extend)`. The parameter is `script` today (`Lyric.java:94`), and the lyrics are indexed by `Song.Script`, not by verse.
- **The cross-line finding.** Its line references are stale. `settleChainsAcross` is at `LyricRun.java:75`, not `:114`. The three edit repairs are at `:135`, `:193` and `:226`, not `:188`, `:282` and `:331`. `backfillSyllabic` is at `:275`, not `:392`. No method named `setSyllableBoundary` exists in `src/main/java`; the successor propagation it describes is `fixSuccessorSyllabic` (`:430`) and `reletterSyllable` (`:452`). The rest of the finding matches the code: every walk stops at the run's ends; `AcceptedInsertion.land` skips both insertion repairs on an append (`AcceptedInsertion.java:59–67`); and `MissingLyricCheck` already carries a span across a line break with `LyricSpanEnd.openAtRunEnd`.

## What needs deciding

Each item can be decided alone. Where an item depends on another, it says so.

### 1. Split `Lyric` into a syllable type and a carrier type

**Decision: A.**

**Structure.** `Lyric` becomes a sealed interface with two records:

- `Syllable(script, text, syllabic, melisma)`. `syllabic` is never null. `melisma` says whether the syllable opens a melisma (today `Extend.START` against `Extend.NONE`).
- `Carrier(script, end)`. `end` says whether the carrier sustains or closes the melisma (today `Extend.CONTINUE` against `Extend.STOP`).

`extend()` stays as a query on the interface, because the MusicXML reader and writer map it one-to-one to `<extend type>`. Code that asks "is this a carrier" switches on the type, so the three ways of asking it in _What it found_ become one. Checks 1–5 in the constructor can no longer be written. How `syllabic` and `compound` become one value (check 6), and how `Extend` is partitioned, are step 3's.

| Option | Pros | Cons |
|---|---|---|
| A. Split into `Syllable` and `Carrier` | `syllabic` stops being nullable. Checks 1–5 go away. The carrier test has one form. The `@Nullable Syllabic` parameters of `syllabicContinues`, `storesSameLyric` and `wordFinalSyllabic`, and the dead `case null` in `wordFinalSyllabic`, go away. | No real downside. |
| B. Keep one record | — | `syllabic` stays nullable. Checks 1–5 stay as run-time checks. The three ways of asking "is this a carrier" stay. |

### 2. Move the glissando repair out of `LyricRun`

**Decision: A.**

**Structure.** `removeGlissandoInto` and the glissando half of `repairNeighborsAfterInsertion` move to `EditableRun`, which owns insertion and deletion and is their only caller (`insertRun`, `deleteRange`). `repairNeighborsAfterUntrackedInsertion` keeps calling both halves, so it moves to `EditableRun` too. `GraceModeManager` holds a `Line`, so that call does not change.

| Option | Pros | Cons |
|---|---|---|
| A. Move them to `EditableRun` | `LyricRun` holds lyric concerns only. A `DetachedLyricRun` stops carrying a glissando repair that nothing calls on it. | No real downside. |
| B. Leave them on `LyricRun` | — | The lyric type keeps a note-slide repair. `DetachedLyricRun` keeps `removeGlissandoInto`, which no caller uses on it. |

### 3. The chain rules: a mixed-in interface, or a type the run holds

**Decision: B.** The operations that act on all scripts (`scripts`, `endDanglingChains`, `transferLyrics`, `syncGraceHostMelisma`, and the insertion and deletion repairs) stay on the run, and loop over the chains.

**Structure, option B.** The chain rules move into a final class, `LyricChain`, that the run gives out (`line.lyricChain(script)`, `run.lyricChain(script)`). The class holds what an interface cannot: the script, and the run its positions start from (item 5). The run keeps what varies between runs: how a write is recorded (`modifyElement`), and its neighbors (item 8.3). `Line` stops exposing 22 lyric default methods, and the public `LOG` constant leaves the interface. This item interacts with item 4 (the per-script type) and item 5 (the cross-line chain).

| Option | Pros | Cons |
|---|---|---|
| A. Keep `LyricRun` as a mixed-in interface | Call sites stay `line.endWordAt(i, script)`. | `Line`'s public surface keeps 22 lyric default methods and 2 nested types, and `LyricRun.LOG` stays public. An interface cannot hold a field, so neighboring runs (item 5) must become abstract methods on each implementor, and the script stays a parameter of every walk. |
| B. A `LyricChain` class that the run gives out | The chain can hold its script and its neighbors. `Line`'s surface loses the lyric default methods, and `LOG` becomes private to the class. | Every caller in *What it found* changes from `line.x(i, script)` to `line.lyricChain(script).x(i)`. That is a change, not a defect. No real downside. |

### 4. One type for one script's chain

**Decision: A.** The type is the `LyricChain` of item 3. Melisma building is a model rule, so `buildBackwardChain` and `markMelismaCarrierRun` move into `LyricChain` with the other model writes of `LyricChainEditor`.

**Structure.** The per-script operations have no type today. `LyricChainEditor` is one in `ui`, bound to `(line, script)`, and it repeats four `LyricRun` operations (see _Chain-repair code outside_ `LyricRun`). The per-script chain is one `dom` type, the `LyricChain` of item 3, and `LyricChainEditor`'s model writes (`terminatePrecedingContinueChain`, `clearForwardCarriers`, `rewriteLyricExtend`, `breakMelismaChain`, `buildBackwardChain`, `markMelismaCarrierRun`, `wordFinalSyllabic`) dissolve into it. What stays in `ui` is the mapping from a keystroke to an operation. Which method goes where is step 4's.

| Option | Pros | Cons |
|---|---|---|
| A. One `dom` type per script; `LyricChainEditor`'s model writes dissolve into it | The four duplicated operations exist once. The guide rule "write a repair on `LyricRun`, never at a call site" holds without exceptions. The script stops being a parameter of every walk. | No real downside. |
| B. Keep `LyricChainEditor` as it is | — | `closeMelismaAt`, `removeCarriersFrom` and `setExtendForScript` keep a second copy in `ui`. Carriers keep being written in `ui`, against the guide rule. |

### 5. Chains that cross a line break

**Decision: C. This pass carries it out.** The pass reaches past the target into `ui/component/LyricTargetResolver` (entry at a line edge), `layout/LyricLayoutBuilder` (`emitDanglingHyphen`, a hyphen carried into the next line), `AcceptedInsertion.land` and `GraceModeManager.enterGraceNote` (the append skips). A `Line` reaches its song through `getSong()`. The narrow interface that `Line` holds in place of the concrete `Song` is pass 12's decision in the register, and option C does not wait on it.

The claimed finding states the rule the user settled: a line break is a gap, and words and melismas both cross it. It also states the correct structure: a chain that runs the length of the song. Three class designs can give that.

- **A. Each walk continues into the neighbor run.** A run gives its previous and next run (null at the ends of the song, and always null for a detached run). Each walk tests for the edge itself and continues into the neighbor.
- **B. A song-wide sequence.** One type presents all the lines of a song as one sequence of elements, with one `int` index, and the chain walks that sequence. A write maps the index back to its `Line`, which records it. A detached run is a sequence of one run.
- **C. A position that steps across the edge.** A position type, for example `LyricPosition(run, index)`, has `next()` and `previous()`. A step past the last element of a line goes to index 0 of `Line.nextLine()`. A step before index 0 goes to the last element of `Line.previousLine()`. At the ends of the song, and on a detached run, a step returns null. The five walks that return `@Nullable Integer` step a position and return one. A write goes to the `modifyElement` of the position's own run.

`Line.nextLine()` and `Line.previousLine()` exist, and reach the neighbor through the line's `Song`. Ties already cross a line break through them: `Tie.endAfter` (`Tie.java:214`) and `TieReach.reach` (`TieReach.java:74`).

| Option | Pros | Cons |
| --- | --- | --- |
| A. Each walk continues into the neighbor | Each line keeps its own walk. | Each of the five walks, and every chain walk built on them, holds its own copy of the edge step. |
| B. Song-wide sequence | No walk has an edge case. | A song-wide index changes on an insertion in any line, so an index into a later line is stale after an edit in an earlier line. A write must map the index back to a `Line`. |
| C. Position that steps across the edge | No walk has an edge case: the edge step is written once, in the position type. A position names its own run, so a write needs no mapping, and an insertion in one line does not change a position in another line. Lyric chains cross a line break through `nextLine()` and `previousLine()`, as ties do. | No real downside. |

An insertion changes the indexes after it in its own line, so a repair must not keep a position across an insertion in the same line.

### 6. One type for a lyric commit's intent

**Decision: A.**

**Structure.** `LyricEditor.CommitIntent` dissolves into `LyricWrite`. `ensureLyricFits` and `commitInner` build a `LyricWrite` and read `isCarrier`, `continuesIntoNext` and `compound` from it. The probe syllabic (`deriveProbeSyllabic`, `LyricEditor.java`) then reads `continuesIntoNext()`, which already applies the carrier rule. `ensureLyricFits` skips the probe when `erases()` is true, in place of its test for empty text. This fixes the defect in the guard table: whitespace-only text erases, and does not reach the `Lyric` constructor.

| Option | Pros | Cons |
|---|---|---|
| A. Dissolve `CommitIntent` into `LyricWrite` | The commit intent is derived once. The warning comments at `LyricRun.java:368–371` and `LyricEditor.java:328–330` have nothing left to warn about. | No real downside. |
| B. Keep both | — | The two derivations can disagree on a continuing request with blank text, which the comments warn about. |

### 7. `DetachedLyricRun` is a plain run that also carries lyrics

**Decision: A.** The name is `DetachedRun`. It gives out a `LyricChain`, as a `Line` does.

**Structure.** The type is one concept: a run over a bare list that belongs to no line. Its name says lyrics, but `Fragment.run` and `StaffElementRunTest` use it for key queries only. It is renamed `DetachedRun`, and it gives out a `LyricChain` like a `Line` does. Its positions step to null at both ends (item 5).

| Option | Pros | Cons |
| --- | --- | --- |
| A. Rename it `DetachedRun` | The name matches both of its uses. | No real downside. |
| B. Keep the name | —   | A key query on a fragment reads as a lyric type. |

### 8. What is deliberately not abstracted

These are absences. Each one is stated so that it can be approved or rejected.

1. **Decision: keep per-element storage.** **The chains are stored on the syllables, not as spans.** A melisma is a start, carriers and a stop on separate elements. A word is a run of syllabics. Neither is a `Span` (pass 7's framework, which owns beams, hairpins, endings, trills and tuplets). MusicXML stores both chains per note (`<syllabic>`, `<extend>`), and the readers and writer map them one-to-one. The storage does not change, and the melisma is not a `Span` kind.
2. **Decision: the script is a field of `LyricChain`, not a type parameter.** `Song.Script` is an enum, and every element holds at most one lyric per script. Because item 4 is A, the script is a field of the per-script chain type, not an argument of each walk.
3. **Two things vary between runs: the recording policy and the neighbors.** Nothing else is abstracted over `Line` and the detached run. A `Line` reaches its neighbors through `nextLine()` and `previousLine()`. A detached run has no neighbors.
