# Design Pass — Lyric placement

Run by `/design-pass 18k` — register row `18k`, *Lyric placement*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/layout/LyricLayoutBuilder.java`,
`src/main/java/songscribe/layout/LyricBoxLayout.java`,
`src/main/java/songscribe/layout/LyricConnectorLayout.java`. Tests:
`src/test/java/songscribe/layout/LyricLayoutBuilderTest.java`, and the cases of
`src/test/java/songscribe/layout/LayoutEngineTest.java` that test lyric placement.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | 🔄 | n/a | — | Review done, all fixes made, compiled and not run. Changed: a syllable on a rest is erased at load with its word and melisma settled (`LyricChain.commit`); `HorizontalNudges` limits a sideways offset that leaves a melisma line no room, with a load report; the barline that follows the music on a line that is too full keeps clear of the syllable whose mark leaves the line; hyphens run along a line of rests; `LyricPlace` answers the spacing questions; one field holds the open mark. Decisions of the user (all in *Settled promises*): no sideways position leaves a melisma line no room, hyphens along a line of rests, and the new message text. Advisor: the box type of `LayoutResult` (`Plain`, `Sloped`) stays with pass 18m; more records for pairs of numbers were declined |
| 8a Suite gate | ⏳ | n/a | — | `e2e/LyricEditorTest.testAMelismaExtendedBackAcrossALineBreakRedrawsTheLineBefore` changed (its helper), and `e2e/LyricEditorTest.testAWordTypedAcrossTheBreakDrawsItsHyphenToTheLineEndAndInFrontOfTheNextSyllable` changed (`getLyricBox`), neither run |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- `LyricLayoutBuilder.LineEdges` holds the `LineCrossingLimits` of the line; define no
  second pair of entry and exit X. `LyricPlace.minDistanceToCautionaryBarLineSs` is the one statement of the
  room that a mark into the next line needs before a cautionary's barline: the solve and
  `CautionaryKeySignature.WithOwnBarLine` both read it.
- Pass 18h changed `LayoutEngineTest` and `LyricLayoutBuilderTest` in `layout`; the changes are
  untriaged. The cases of `LayoutEngineTest` for a pinned bar
  (`testABarThatClosesALineIsPinnedOnlyWhenTheLineFits`, `testABarThatANoteFollowsIsNotPinned`) are about the
  placing of columns, and stay. `HorizontalSpacingCalculatorTest` was triaged by pass 18j: its subject is the
  spacing, also where a case reads the lyric boxes and connectors of a layout.
- `ColumnGap.lyricRequirementSs` is the one answer to the room that the lyrics beside a gap need. The
  strut of the gap and the lyric lift both read it, and `ColumnGap` hands out no lyric place.
  `HorizontalSpacingCalculator.solveLine` promises two facts that lyric placement builds on, also for a line that
  is too full: neighboring lyrics keep the usual gap, and a melisma that ends on the host of a paired grace
  note has its minimum length. `LyricPlace.widestPairReachSs` asks `ColumnGap.isolated` for the distances of a pair.
  The fixture `src/test/resources/fixtures/spacing-marks.musicxml` shows `scripts/compare-rendering.sh` such a
  pair with a melisma, and a line that is too full because of its syllables.
- `LyricPlace` (`layout/LyricPlace.java`) is the one answer to where a lyric stands:
  one column, or a paired grace note and its host. Its nested `GraceSyllable` holds the placement rules of
  a pair's syllable. Spacing asks it through `ColumnGap`, and `LyricLayoutBuilder` asks it. Never test
  `isGraceNote()` to place a lyric. The rules about glyphs (`GapKind`, `rightExtentTowardSs`, `leftInkSs`,
  `graceCompressionFloorSs`) keep asking `isGraceNote()`. `LyricWidths` owns the word gap, the gap after a
  syllable, the hyphen cell and `MIN_MELISMA_LENGTH_SS`; do not move these four to the solver or to lyric
  placement.
- `ElementColumn.LyricSlot` is the one value for what stands under a column in the lyric
  row: a measured syllable, a carrier, a missing lyric with the width of its "?", or nothing. Keep it one sealed
  type, and add no nullable field for one of them beside it. `ElementColumnBuilder` decides the slot; spacing and
  `LyricLayoutBuilder` read it and never ask again whether a lyric is missing.
- The three cases of `LayoutEngineTest` for a hyphen that enters a line test lyric placement. Pass 9
  added them, and they are untriaged. Pass 18d changed `layout/LyricLayoutBuilderTest` (the "?" is placed from the
  slot of its column). Pass 18e added cases to both, for a paired and an unpaired grace note and for the end of a
  melisma. They are untriaged too.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

`LyricLayoutBuilder.build`

```
  Proposing: a melisma line that continues from the line before is not drawn when the first
  syllable of the line leaves no room for it.

  Corrected by the user: "Extend the melisma into the header". The line is always drawn, and ends one
  word space in front of the syllable. When it would be shorter than the minimum melisma length, its
  start moves left into the staff header until it has that length.
```

```
  Proposing: when a word continues from the line before and the first note that can bear a syllable
  holds no lyric ("?" or no lyric text), one hyphen cell is drawn in front of the next syllable on
  the line. With no syllable on the line, a dangling hyphen one cell wide ends at the left edge of
  that empty note.

  Rejected by the user: "No hyphen yet". No hyphen of that word is drawn on the line, with or without
  a later syllable, as at the start commit `3d467e13c`.
```
