# Design Pass — `dom`: `Lyric`, `LyricRun`, `DetachedLyricRun`

Run by `/design-pass 9` — register row `9`, *Lyrics*.

**Status:** 🔄 in progress

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Inventory | ✅ | with 2 | — | |
| 2 Class design | ✅ | ✅ | [step-2-class-design.md](step-2-class-design.md) | |
| 3 Unrepresentable states | ✅ | ✅ | [step-3-unrepresentable-states.md](step-3-unrepresentable-states.md) | |
| 4 Extraction | ✅ | ✅ | [step-4-extraction-and-placement.md](step-4-extraction-and-placement.md) | |
| 5 Contracts | ✅ | ✅ | — | |
| 6 Test triage | 🔄 | ✅ | [step-6-test-triage.md](step-6-test-triage.md) | |
| 7 Test-only surface | ⏳ | ⏳ | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Coverage | ⏳ | n/a | — | |
| 10 Mutation | ⏳ | n/a | — | opportunistic |
| 11 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 12 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's findings document: ⏳ not written · 📖 open for
review · ✅ resolved. A step whose *Gate* is not ✅ has made no code change, so a
resume that finds one 📖 reads the marked-up document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds: a count a later gate compares against, or where a step with no
plan stands. It never records a decision, because the step's findings document
holds the decision and the tree holds the result. It never records progress
through a plan, because the plan's dashboard holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Before

| Measure | Before | After |
|---|---|---|
| Commit | `3e6dc905` | |
| Production lines | 1213 | |
| Test lines | 329 (`LyricRunTest`) | |
| Passing tests | 25 (`LyricRunTest`) | |

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

What each turned out to be, as read at step 1: the content-model item names a
`verse` parameter that is `script` today. The cross-line item's line references
are stale, and `setSyllableBoundary` does not exist; the corrected references are
in `findings-1-2.md` under *The claimed findings, read against the tree*. The
cross-line item is decided at step 2, item 5.

- **→ Pass 9.** `Lyric`'s constructor now carries the whole content model — it
  refuses text on a carrier and blank text with `Extend.START`, both by
  `IllegalArgumentException`, where `StaffElement.setLyricForVerse` used to
  check these in front of it and threw `IllegalStateException`.
  `Lyric.carrier(verse, extend)` and `Lyric.withExtend(extend)` are the two
  factories the chain repairs share. Row 9 judges whether the record's
  remaining surface still fits this content model.
- **→ Pass 9.** Hyphen chains and melismas must be able to cross a line break,
  and the lyric editor must be able to enter both. Today neither can be entered:
  `LyricTargetResolver.findNextEligibleIndex`/`findPreviousEligibleIndex` stop at
  the line's ends, so `-` and `_` on a line's last note find no target, and `_`
  on a line's first note finds no preceding syllable. Hyphens are not modeled
  across a break at all: `LyricLayoutBuilder.emitDanglingHyphen` looks for the
  next syllable only on its own line and logs an error when there is none, no
  pending hyphen is carried into the next line, and `LyricRun.endDanglingWord`
  ends a word whose next syllable is not in the run. Melismas are laid out
  across a break (`Result.hasTrailingContinuation` feeds the next line's
  leading stub).

  **Pass 6 checked the chain repairs, and they do not keep a crossing chain
  intact.** The user settled the rule: **a line break is a gap, and words and
  melismas both cross it.** An edit that interrupts a chain at a line edge
  settles it on both lines, exactly as it would mid-line. The dom lyric model
  cannot do that, because `LyricRun` has no reach past its own run. Every walk
  along a chain stops at the line edge:

  - `settleChainsAcross` (`LyricRun.java:114`), which all three edit repairs go
    through: the insertion repair (`:188`), the untracked insertion repair
    (`:282`) and the deletion repair (`:331`). At index 0, `fixSuccessorSyllabic`
    makes the line's first syllable begin a word while the previous line's last
    syllable still hyphenates into it. On an append, the last syllable's word
    ends or its melisma closes, and the next line's first syllable or carriers
    are left pointing back at a chain that is gone.
  - `setSyllableBoundary`'s successor propagation, the lyric-deletion
    adjustments, and `backfillSyllabic` (`:392`), which makes every line's first
    syllable begin a word on a legacy load.
  - The lyric editors, `LyricEditor` and `LyricChainEditor`, which never reach
    another line.

  The correct structure is a chain that runs the length of the song. `LyricRun`
  gets its neighboring runs: a `Line` reaches the lines before and after it
  through its song, and a detached run has none. Every walk along a chain then
  continues into the neighboring run when it reaches an edge. Making only the
  three edit repairs cross lines is not a fix, because lyric entry at a line
  edge would still stop there. Pass 12's `Line`-to-concrete-`Song` finding
  bears on how a line reaches its neighbors.

  `AcceptedInsertion.land` (`ui/component/score/AcceptedInsertion.java:70–82`)
  assembles `EditableRun.insertRun`'s repair sequence by hand and skips both
  repairs on an append. The skip keeps a crossing chain whole today, where
  `insertRun` would break one side of it. Once the repairs cross lines, `land`
  goes through `insertRun` unchanged and its skip is deleted. `appends()` has a
  second reader under the same rule: `GraceModeManager.enterGraceNote`
  (`ui/edit/GraceModeManager.java:539`) owes the deferred repairs only when the
  grace note was not an append, so that condition goes too, and with it
  `appends()`.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 12, before this file is deleted.

- **→ Step 3.** `Lyric.syllabic` and `Lyric.compound` are two fields for one
  value with six legal states (`SINGLE`, `BEGIN`, `BEGIN`+compound, `MIDDLE`,
  `MIDDLE`+compound, `END`); the constructor check at `Lyric.java:87` exists
  because of it.
- **→ Step 3.** `LyricRun.deriveSyllabic(boolean prevContinues, boolean
  thisContinues)` (`LyricRun.java:936`) takes two adjacent booleans that a caller
  can transpose without the compiler catching it; `.claude/rules/java.md` requires
  a parameter object. Its result is the syllabic that step 3 makes one value with
  the compound flag. The step 2 plan moves it to `LyricChain` unchanged.
- **→ Step 3.** `LyricRun.fixSuccessorSyllabic` takes `@Nullable Integer index`,
  where null selects "start at the run's head" (`LyricRun.java:430`). The step 2 plan
  (phase 4, task 3) retires it: the method takes the position to start from.
- **→ Step 3.** `settleMelismaAcross` and `settleWordAcross` take a mode-selecting
  `boolean mayCross` (`LyricRun.java:84`, `:107`).
- **→ Step 4.** `Lyric.syllabicContinues(Syllabic)` and `Lyric.isCarrier(Extend)`
  are functions of one enum value, written as statics on `Lyric`.
- **→ Step 4.** `LyricRun.opensLyricSpan` and `LyricRun.pairMelisma` are
  functions of `Lyric` values, written as statics on `LyricRun`.
- **→ Step 4.** `Lyric.stripCompoundMarker`, `StrippedText`,
  `COMPOUND_WORD_MARKER` and the legacy marker serve only the two readers and the
  writer in `io`.
- **→ Step 4.** `LegacyLyricsImporter.deriveSyllabic` is `LyricRun.deriveSyllabic`
  again (`LyricRun.java:936`).
- **→ Step 4.** `isWordContinuingLyric` (`LyricRun.java:546`) equals
  `syllabicContinues(lyric.syllabic())` under the constructor's rules.
- **→ Step 4.** The carrier test has three written forms, and the "melisma open"
  test is written out three times; sites in `findings-1-2.md`.
- **→ Step 4.** `ScoreViewController.handleDelete` (`:794–797`) removes a lyric
  by hand where `LyricRun.removeLyricForScript` exists.
- **→ Step 4.** The walks bound themselves by `elementCount()` or by
  `effectiveElementCount()` with no stated rule; sites in `findings-1-2.md`. The step 2 plan
  (phase 2, task 4) retires it: `LyricPosition` steps by `elementCount()` alone.
- **→ Step 4.** `LyricChain.endWordAt` and `LyricChain.removeLyric` are public, and every
  caller is in `LyricChain`.
- **→ Step 4.** `GraceModeManager.enterGraceNotePaired` (`ui/edit/GraceModeManager.java:598–603`)
  calls `transferLyrics` and then `syncGraceHostMelisma`, which is the per-pair body of
  `LyricRun.repairGraceHostMelismas` (`moveHostSyllablesToGrace`, then the sync).
- **→ Step 4.** `LyricEditor.commitInner` (`:949–961`) tests by hand whether the stored lyric
  already matches the write, field by field; `LyricChain.write` tests the same with
  `lyric.equals` (`LyricChain.java:240`).
- **→ Step 4.** `Lyric.Extend` is a file-edge value that lives in `Lyric`; after step 3 only the
  readers, the writer and `SyllabicMapping` use it.
- **→ Step 6.** Phase 7 deleted `SongLoadTest.orderCases` "the syllabic backfill sees the
  grace-host melisma repair's result": it checked `LyricChain.backfillSyllabic`, which does not
  exist. Its `pairedGrace`, `withLyric` and `SYLLABLE` helpers went with it.
- **→ Step 6.** Phase 7 deleted five `LineDeletionTest.lyricCases` rows, each of which holds a
  syllable that continues its word and starts a melisma (a middle or begin syllabic with a
  melisma start), which `SyllableEnd` cannot hold: "a pair that goes whole counts as the note of
  its grace note's syllable", "a rest deleted after a melisma inside a word changes no lyric",
  "a melisma inside a word that loses a note under it stays inside the word", "a word that loses
  the syllable after its melisma ends on the melisma's syllable" and "a rest deleted after a pair
  inside a word changes no lyric". A word whose last syllable starts a melisma is not covered by
  any line-deletion row now.
- **→ Step 6.** Phase 7 rewrote `LineTest.testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot`
  because its fixture held a middle syllable with no syllable before it, a state the model cannot
  hold; it now holds two continuing syllables. `LyricChainTest.writeCases` now asserts the
  successor's derived syllabic (`SyllabicSequence`), since the successor stores no syllabic.
- **→ Step 6.** No test covers `LyricPosition.nextSyllableSlot` or `previousSyllableSlot` with
  `AtRepeat.STOP` except `LyricChainTest.testTheNextSyllableSlotCrossesALineBreakAndStopsAtARepeat`
  (next only); `previousSyllableSlot(AtRepeat.STOP)` has none. No test covers `StoredLyric.toLyric`
  directly.
- **→ Step 6.** `LyricChain.deleteLyric` erases through `write`, then repairs the neighbors
  (`findings-5.md`, item 1). No test covers it. The proposed row: deleting a syllable that starts
  a melisma removes its carriers, and deleting a paired grace note's syllable removes its host's
  carrier.
- **→ Step 6.** `LyricRun.repairChainsAfterUntrackedInsertion` breaks the chains only when the
  inserted element interrupts them (`findings-5.md`, item 5). No test calls it directly.
- **→ Step 6.** No chain repair has a full contract (`findings-5.md`, *Resolved*): the rules are
  relied on by the user, not by a caller. `LyricRunTest` derives from `insertRun`'s lyric half,
  `LyricChainTest.writeCases` from `write`, and `LineDeletionTest.lyricCases` from `deleteRange`'s
  lyric `@invariant` clauses; each is a corpus test or goes.
- **→ Step 6.** The rule text that step 5 removed is written nowhere now: the grace-pair rules
  (`syncGraceHostMelisma`, `repairGraceHostMelismas`, `moveHostSyllableToGrace`), the insertion
  rule (`repairNeighborsBeforeInsertion`), the two stretch rules (`buildBackwardChain`,
  `markMelismaCarrierRun`) and `endDanglingChains`'s promise. The source text is in snapshot
  `5aa55661`. `syncGraceHostMelisma`, `normalizeGracePair`, `breakChainAt` and
  `DetachedRun.endDanglingChains` have no test. Open question for the user: does the grace-pair
  rule belong in `guides/subsystems/lyrics.md`?
- **→ Step 12.** `EditableRun` extends `LyricRun` and still states the bracket obligation on
  `removeGlissandoInto`, `repairNeighborsAfterInsertion` and
  `repairNeighborsAfterUntrackedInsertion`. Step 5's item 3 stated it once on `LyricRun` and
  `LyricChain` only.
- **→ Step 6.** `LyricPosition.melismaStop` on a paired grace note with no host after it now
  throws, where it returned the grace note. The class invariant on `LyricRun` rests on step 3's
  search, which found no producer but did not name the file readers.
