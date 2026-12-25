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
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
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

Line numbers are those of the tree before step 2 is built. In that tree, the body of the loop of `build` is now
`LyricLayoutBuilder.placeColumn`, and the extender operations are members of `LyricLayoutBuilder`.

- **→ Step 3.** `Result.boxes` is `Map<StaffElement, List<LyricBoxLayout>>`
  (`layout/LyricLayoutBuilder.java:88`), and an element has at most one box: `build` visits each column once
  and adds one box there (`:207-208`), and `LayoutResult.getLyricBoxes` states "At most one"
  (`layout/LayoutResult.java:295`). Its readers take `getFirst()` or loop over the one
  (`LayoutResult.java:346-350`, `HitRegionBuilder.java:101`, `LyricTextRenderer.java:66,98`).
- **→ Step 3.** `firstBoxLeftXSsAfter` (`LyricLayoutBuilder.java:319-336`) returns `Double.NaN` for
  "none", a sentinel, and searches every box of the line for each extender. The clamp runs after the walk
  only because the next syllable is not known when a `MELISMA_END` closes the extender (`:285-286`); the
  walk reaches that syllable later (`:206-225`) and can clamp the extender there.
- **→ Step 3.** `ActiveExtender.syllableSpansGraceHostUnion` (`LyricLayoutBuilder.java:431`) is state that
  the host's column can derive. `closeGraceHostExtender` (`:482-497`) drops the extender when the flag is
  set and the extender started on the column before the host. That holds exactly when the pair's melisma is
  `PairMelisma.CARRIED` and the syllable spans the union, because a grace note's syllable that sustains a
  melisma closes every earlier extender and opens its own (`:225`, `:234-239`).
  `LyricPlace.GraceSyllable.rightInkSs` (`layout/LyricPlace.java:258-266`) already states the same
  condition, `pairMelisma == NONE || spansUnion()`, for "the pair draws no melisma". One operation on
  `GraceSyllable` can answer both.
- **→ Step 3.** `ActiveExtender.sourceColumnIndex` (`LyricLayoutBuilder.java:430`) and
  `LyricConnectorLayout.sourceElementIndex` (`layout/LyricConnectorLayout.java:40`) are `@Nullable Integer`:
  null is "a melisma that continues from the line before".
  `LineInvariants.getLyricConnectorColor` (`ui/renderer/LineInvariants.java:274-277`) branches on the null.
- **→ Step 3.** `build` reads the lyric of a column through `ElementColumn.getLyric()`, which is
  `@Nullable`, and then asks `instanceof` and `isLyricMissing` again (`LyricLayoutBuilder.java:149-150`,
  `:174`, `:181-182`, `:194`). The column holds the sealed `ElementColumn.LyricSlot`
  (`layout/ElementColumn.java:50,151-171`), which has no accessor, so no reader can switch over its four
  cases.
- **→ Step 3.** The branch for a rest in `build` (`LyricLayoutBuilder.java:161-167`) repeats what the
  rest of the loop does for a rest: a rest cannot bear a syllable (`StaffElement.canBearSyllable`,
  `ElementType.bearsSyllableText`), so no hyphen enters on it, it is never a missing lyric
  (`StaffElementRun.isSyllableMissingAt`), and a `MELISMA_END` carrier on it reaches the same call at
  `:195-197`.
- **→ Step 3.** `columnCanBearSyllable(columns, index)` and `emptySlotAfter(columns, columnIndex)`
  (`LyricLayoutBuilder.java:375-378`, `:400-410`) are questions about one place on the line that take the
  list and an index, as `LyricPlace.startingAt` and `LyricPlace.endingAt` do
  (`layout/LyricPlace.java:44-54`).
- **→ Step 4.** The comment at `LyricLayoutBuilder.java:203-204` states what another class did and why
  a call is cheap. The Javadoc of `LyricBoxLayout` (`layout/LyricBoxLayout.java:22-25`) says "after
  centering against its note column", which is not true of a paired grace note's syllable
  (`LyricPlace.GraceSyllable.leftOffsetSs`).

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
