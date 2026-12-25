# Design Pass — Horizontal spacing

Run by `/design-pass 18j` — register row `18j`, *Horizontal spacing*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java`
- `src/main/java/songscribe/layout/Spring.java`
- `src/main/java/songscribe/layout/SpringSolveResult.java`
- `src/main/java/songscribe/layout/SpringSpacer.java`
- `src/main/java/songscribe/layout/OpticalSpacing.java`
- `src/main/java/songscribe/layout/LyricLift.java`
- `src/main/java/songscribe/layout/HorizontalPlacement.java`

Tests:

- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java`
- `src/test/java/songscribe/layout/SpringSpacerTest.java`
- `src/test/java/songscribe/layout/LyricLiftTest.java`

The other production types have no test class of their own. *Findings claimed* gives this pass the placing work of
`src/main/java/songscribe/layout/LayoutEngine.java`, and the cases of
`src/test/java/songscribe/layout/LayoutEngineTest.java` for a pinned bar.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | All 56 confirmed findings are fixed, and none is a workaround. The app acts differently in one place: after an unbeamed note with a flag, the next stem no longer changes the gap (the user's decision). The adjustment before an accidental stays (the user's decision). Advisor: `raiseYieldingRoom` gets a corrected contract and no guard (58). Declined, by the advisor: 57 (a tied and beamed note loses no link), 59 (no note has two stems), 60 (pass 18m removes the seven hit-testing methods). |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | The comparison shows only the new gaps after an unbeamed flagged note, on the first staff of the new fixture `spacing-marks`, and the user accepted them. |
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
each turned out to be. Deleted from that file when claimed. An item marked *shared* also stays in that file
for the other pass that it names, with the tag of this pass removed.

- One placing operation in Horizontal spacing writes a column's X: it runs the solve,
  pins at the staff end the terminal of the last line or the bar before a cautionary, and applies the
  notator's nudges. It answers the element that it pinned, which `HorizontalPlacement` records.
  `ElementColumn` holds the X that spacing solved and the nudge apart. `HorizontalPlacement.of`, the placing
  operation, writes the first with `setSpacedXSs`, and `HorizontalNudges.apply`, which it calls, writes the
  second with `setNudgeSs`. `HairpinEndpoints.footprint` compares the first with the sum, `getXSs()`,
  and `LayoutResult.spacedXSs` reads the first, so the two stay apart.
  `LineCrossingLimits.exitAnchor` (`LineEndAnchor`) says whether the
  exit of a line stands against the staff or after the music. `CautionaryKeySignature.placeIn` records it,
  and the offsets hold a note back to the right for its broken tie only where the exit stands against the
  staff.
  The nudges limit each beam member to at least `HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs`
  right of the member before it
  (`HorizontalNudges.keepApart`, `limitFacingPair`), because `BeamScoring.solve`
  requires stems strictly increasing in X and otherwise ends the app. They limit the two notes of a tie by the same rule, and a note of a tie that
  crosses a line break by the `LineCrossingLimits` of the line before the nudges, because a tie needs room
  (see *Settled promises → Marks moved by hand*). The placing operation keeps that limit in its nudge step, runs before
  `calculateBeams`, and keeps `HorizontalNudges.of` as the one computation that the load also calls
  through `LayoutEngine.horizontalNudges` and `OpeningNoteOffsetLimits`. `solveLine` stays the
  read-only solve. `MeasuredLine.solution` hands it out, and
  `InsertionSpacingCalculator` reads the cautionary, the X of the bar before it and the springs from
  that. Seven test classes write `setSpacedXSs` too (`CautionaryKeySignatureTest`, `EndingBracketGeometryTest`,
  `HairpinEndpointsTest`, `HorizontalSpacingCalculatorTest`, `LineCrossingLimitsTest`,
  `LyricLayoutBuilderTest`, `TieLayoutTest`).
- `HorizontalSpacingCalculator.solveLine` decides a line's cautionary once, and its
  `LineSolution` hands out the cautionary, the `StaffFit` and the pin of the last column. Do
  not derive any of the three again from a solved line.
- `HorizontalSpacingCalculator` holds the solve, the room for hairpins and the glissando
  floor together. A hairpin's room yields and is not a strut, and it never widens the gap of a paired grace
  note past its natural length. `LyricPlace` sizes the room for a pair's
  syllable over every distance from `calculateMinimumPairDistanceSs` to `naturalGraceHostDistanceSs`,
  which adds `OpticalSpacing.correctionSs` to the ideal distance and no hairpin. A change to how the solve
  spaces that gap changes this method with it, or a compressed or justified line cuts a melisma short.
- *Shared with 18k.* `LyricLayoutBuilder.LineEdges` holds the `LineCrossingLimits` of the line; define no
  second pair of entry and exit X. `LyricPlace.minDistanceToCautionaryBarLineSs` is the one statement of the
  room that a mark into the next line needs before a cautionary's barline: the solve and
  `CautionaryKeySignature.WithOwnBarLine` both read it.
- *Shared with 18k.* Pass 18h changed `HorizontalSpacingCalculatorTest`, `LayoutEngineTest` and
  `LyricLayoutBuilderTest` in `layout`; the changes are untriaged. The cases of `LayoutEngineTest` for a pinned
  bar (`testABarThatClosesALineIsPinnedOnlyWhenTheLineFits`, `testABarThatANoteFollowsIsNotPinned`) test the
  placing of columns (18j). Pass 18i2 added four cases to `HorizontalSpacingCalculatorTest` for the hairpin
  clause of `HorizontalSpacingCalculator.solveLine`, with the test helper `HairpinCase`; they are untriaged.
- *Shared with 18k.* `LyricPlace` (`layout/LyricPlace.java`) is the one answer to where a lyric stands:
  one column, or a paired grace note and its host. Its nested `GraceSyllable` holds the placement rules of
  a pair's syllable. Spacing asks it through `ColumnGap`, and `LyricLayoutBuilder` asks it. Never test
  `isGraceNote()` to place a lyric. The rules about glyphs (`GapKind`, `rightExtentFacingSs`, `leftInkSs`,
  `graceCompressionFloorSs`) keep asking `isGraceNote()`. `LyricWidths` owns the word gap, the gap after a
  syllable, the hyphen cell and `MIN_MELISMA_LENGTH_SS`; do not move these four to the solver or to lyric
  placement.
- *Shared with 18k.* `ElementColumn.LyricSlot` is the one value for what stands under a column in the lyric
  row: a measured syllable, a carrier, a missing lyric with the width of its "?", or nothing. Keep it one sealed
  type, and add no nullable field for one of them beside it. `ElementColumnBuilder` decides the slot; spacing and
  `LyricLayoutBuilder` read it and never ask again whether a lyric is missing.
- *Shared with 18o.* `LineColumns` is the columns of a committed line only. The projected columns of
  `MeasuredLine` stay a `List<ElementColumn>`: the column of a key change there holds a stand-in, so a lookup by
  element is not valid. Spacing and lyric code that reads columns by index takes the list of
  `LineColumns.columns()`.
- These take adjacent values of one type that a call can swap without a compile error. The
  methods that take a left and a right `ElementColumn` take a `ColumnGap` (`layout/ColumnGap.java`), which
  is that pair; add no second type for it. They are in `HorizontalSpacingCalculator`
  (`calculateMinimumPairDistanceSs`, `graceCompressionFloorSs`, `idealGraceHostDistanceSs`,
  `naturalGraceHostDistanceSs`, `whitespaceSs`, `appendCorrectionBreakdown`, `leftInkSs`, `restFactorFor`,
  `glissandoReservationFloorSs`), in `OpticalSpacing` (`correctionSs`, `verticalOverlapSs`,
  `oppositeStemCorrectionSs`, `sameDirectionCorrectionSs`, `downstemAfterBarlineCorrectionSs`). Also
  `OpticalSpacing.saturatedMagnitudeSs`.
  `HorizontalNudges.limitFacingPair` is not one of them: it takes a `Link`, two columns that a beam or a tie
  keeps in line order. Do not make it a `ColumnGap`, which is two neighboring columns with their lyric places.
  `HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs` is not one of them either, and neither is what
  it passes its two columns to (`rightExtentFacingSs`, `GapKind.from`, `isBeamInternalGap`, `isTightBeamGap`,
  `bothShorterThanEighth`): `HorizontalNudges.Link` calls it with two columns that need not be neighbors, and
  a `ColumnGap` is always two neighbors.
- *Shared with 19g.* `src/test/resources/fixtures/hairpins.musicxml` is the only fixture with a
  hairpin, so `scripts/compare-rendering.sh` sees a hairpin only there. It is written by hand. Its last two
  lines show a wedge shorter than the minimum only while their notes fill a line of the fixture's page
  width; a change of spacing that gives those lines room makes them show a full wedge, and nothing reports
  it.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 3.** `SpringSolveResult` holds `double @Nullable [] gapLengthsSs` behind `isInfeasible()`, and
  each reader tests the null: `HorizontalSpacingCalculator.solveLine`, `LineSolution.gapLengthsSs`, and
  `raiseYieldingRoom` (*the gaps of a hairpin do not fit…*), which solves against a span that is at least
  the sum of the floors. The form of `LineSolution.gapLengthsSs` and of `SpringSolveResult` is open.
- **→ Step 3.** `SpringSpacer.compress` ends in a throw that its own comment calls unreachable, and
  `HorizontalNudges.nudgeOf` throws for a column that `of` always puts in the map.
- **→ Step 3.** `SolvedChain.clearingTheLastStrutSs` raises the terminal's X to the floor of the last gap. It
  runs only on a line that fits, where the solve keeps the terminal's right edge inside the line width
  (`glyphTrailingReservationSs`) and `ElementType.flushRightXSs` is the line width less the right bound.
- **→ Step 3.** Whether `LastColumnPin.Unpinned` stays a third case of the pin or becomes a null is open.
- **→ Step 3.** The `@Nullable` of the system: `LineSolution.cautionary`, `HorizontalPlacement.pinnedElement`
  and `cautionaryPlacement`, the `cautionary` parameters of `buildSprings`,
  `buildLiftedSprings`, `buildIdealSprings`, `trailingReservationSs` and `glyphTrailingReservationSs`,
  `HorizontalNudges.Nudge.heldBackBy`, `SpringSpacer.worstViolator`, and the null of
  `HairpinEndpoints.requiredRoom` that `withHairpinRoom` skips.
- **→ Step 3.** `Spring` has five `double` components that a call can swap, and the boolean `liftExempt`,
  which `SpringSpacer` never reads: only `LyricLift`, `widenedLengthsSs` and the log read it.
  `Spring.of` takes them in a different order than the canonical constructor.
- **→ Step 3.** `LyricLift.applyLyricLift` and `OpticalSpacing.applyCorrections` take `springs` and
  `columns` as two lists whose sizes must differ by one; nothing carries that.
- **→ Step 3.** `HorizontalSpacingCalculator` is a class of static methods. `lyricGapRequirementSs` and
  `strutLengthSs` are functions of a `ColumnGap`, and `LyricLift` calls back into the calculator for the
  first. `calculateMinimumPairDistanceSs` builds its gap with `ColumnGap.at(List.of(prev, curr), 0)`, and
  `ColumnGap.isInsidePair` builds a list the same way.
- **→ Step 4.** `guides/subsystems/horizontal-spacing.md` does not list `LyricLift` as a member.
- **→ Step 5.** `HorizontalSpacingCalculatorTest.placedColumnsIfFits` places columns itself from
  `solution.result().gapLengthsSs()`, and adds each gap to `getXSs()` where the layout adds it to
  `getSpacedXSs()`.
- **→ Step 5.** `OpticalSpacing.oppositeStemCorrectionSs`, `sameDirectionCorrectionSs`,
  `downstemAfterBarlineCorrectionSs` and `verticalOverlapSs` are package-private for the log of
  `HorizontalSpacingCalculator.logLineSolve` only.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
