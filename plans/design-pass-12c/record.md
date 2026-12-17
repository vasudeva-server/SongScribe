# Design Pass — Edit and load recording

Run by `/design-pass 12c` — register row `12c`, *Edit and load recording*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/dom/ModificationSession.java`
- `src/main/java/songscribe/dom/EditSession.java`
- `src/main/java/songscribe/dom/LoadSession.java`
- `src/main/java/songscribe/dom/NestingCounter.java`
- `src/main/java/songscribe/dom/EditOutcome.java`
- `src/main/java/songscribe/dom/EditAnswer.java`
- `src/main/java/songscribe/dom/DeliveredEdit.java`
- `src/main/java/songscribe/dom/MutationReplayer.java`
- `src/main/java/songscribe/dom/ProvisionalInsertion.java`

Tests:

- `src/test/java/songscribe/dom/DeliveredEditTest.java`
- `src/test/java/songscribe/dom/EditRefusalTest.java`
- `src/test/java/songscribe/dom/ModificationSessionTest.java`
- `src/test/java/songscribe/dom/ProvisionalInsertionTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 12 ran steps 1 and 2 as one pass before it was split. `plans/design-pass-12/findings-1-2.md` holds the **Decision:** lines of step 2 for all five rows, and `plans/design-pass-12/step-2-build.md` is its plan. The last of rows `12a` to `12e` to close deletes `plans/design-pass-12/`. |
| 2 Class design | ✅ | ✅ | [step-2-build.md](../design-pass-12/step-2-build.md) | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | 🔄 | n/a | — | Left: the user looks at the one surface that the `**→ Step 7b.**` item names. No other surface is on the list, because the pass moved no measurement, geometry or drawing call, and e2e tests cover the steps of grace mode. |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and open for review · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- `ModificationSessionTest` (`dom`) holds the four tests of the gate that
  `EditSession.endModification` puts on every rule, through the tie rule. Row 12
  owns `ModificationSession` and may rewrite them.
- One of those four, `testOneUndoRestoresTheEditAndWhatARuleRemovedForIt`, is
  a promise of every rule: what a rule changes joins the edit's batch. Three tests pin the same
  promise again for one rule each: `EndingSectionRuleTest.testUndoRestoresTheEndingAndRedoRemovesItAgain`,
  `SongStartRuleTest.testDeletingTheFirstNoteBeforeABarlineRemovesTheBarlineMovesItsKeyAndUndoRestoresBoth`
  and `HairpinTest.testAnEditThatBringsAStructuralBarInsideAHairpinRemovesItReportedAndUndoRestoresIt`.
  Triage the undo half of each as a duplicate. Step 5 discarded the undo half of each (the redo half
  of the ending test went with it) and made the shared test in `ModificationSessionTest` pin undo and
  redo.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 7b.** `src/test/resources/fixtures/volta-alignments.musicxml` was regenerated, because `b9ec2b48` made the writer store every font of a song. Only font entries changed. `VoltaAlignmentFixtureTest` requires a look at the fixture in the application after each regeneration, so the checklist names it.
- **→ Pass 12d.** `SamePitchRuleTest.testAnEditThatBringsTwoNotesOntoOnePitchKeepsTheSamePitchRuleAndUndoRestoresTheLine` pins the undo promise that `ModificationSessionTest` pins for every rule. Triage its undo half as a duplicate.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

None. Every clause written or kept in step 4 rests on the type system, an existing rule (`SamePitchRule`, the undo guide) or the code's recording mechanics, and none asserts a fact about music.
