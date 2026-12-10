# Design Pass — `dom` attachments

Run by `/design-pass 10` — register row `10`, *Attachments*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/dom/` — `Attachment`, `AttachmentRemoval`,
`Annotation`, `AnnotationAttachment`, `BeatChangeAttachment`, `DynamicAttachment`,
`FermataAttachment`, `MetronomeAttachment`, `TempoChangeAttachment`. Tests:
`src/test/java/songscribe/dom/` — `AttachmentCopyTest`, `FermataDurationTest`.

| Measure | Before | After |
|---|---|---|
| Commit | `b8e00fce` | |
| Production lines | 615 | |
| Test lines | 228 | |
| Passing tests | 35 | |

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Inventory | ✅ | with 2 | — | |
| 2 Class design | ✅ | ✅ | [plan-2.md](./plan-2.md) | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's findings document: ⏳ not written · 📖 open for
review · ✅ resolved · n/a the step has no findings document. A gated step whose
*Gate* is not ✅ has made no code change, so a resume that finds one 📖 reads the
marked-up document rather than the tree.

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

## Findings claimed

None. The register held no item tagged for pass 10.

## Findings raised

- **→ Step 3.** `FormatMigrator.buildDynamicSymbolMap` (`io/FormatMigrator.java:52`) skips a
  `DynamicType` whose glyph is null, and no constant has a null glyph. Dead guard.
- **→ Step 3.** `DynamicAttachment.getSymbol()` has no caller. Dead.
- **→ Step 3.** `AnnotationAttachment` and `MetronomeAttachment` import `Nullable` and do not
  use it.
- **→ Step 3.** The comment on `MetronomeAttachment.NOTE_SCALE` names a `FlatLaf.properties` key
  that does not exist. False comment.
- **→ Step 3.** `MetronomeAttachment.NOTE_SCALE` and `QUARTER_NOTE_HEIGHT_SS` are read only by
  `layout/MetronomeContent` and `ui/renderer/MetronomeRenderer`; no `dom` code reads them.
- **→ Step 3.** `DynamicAttachment`'s four glyph measurements are functions of its
  `DynamicType`'s glyph alone.
- **→ Step 3.** `FermataAttachment.heldDuration` reads no state of the fermata.
- **→ Step 3.** `AnnotationAttachment.computeContentWidthSs` and `computeContentHeightSs` measure
  text for `SystemStacker` alone, and the height does not read the annotation.
- **→ Step 3.** `FormatMigrator.buildDynamicSymbolMap` duplicates `DynamicType.fromSymbol`.
- **→ Step 3.** The map from attachment kind to `ElementField` is written in
  `ScoreViewController.deleteAttachment` (`:976`) and again in each action and controller.
- **→ Step 4.** `StaffElement.addAttachment` says no interior caller checks its precondition;
  `FermataAttachment.addFermata` and `FormatMigrator` do.
- **→ Step 5.** `FermataDurationTest.testCorpusCoversEveryNoteValueAndDotsCombination` asserts
  the table's size, not that it holds each `NoteValue` × `Dots` pair.
- **→ Pass 18 / 19.** `HitRegionBuilder.addAttachments` (`layout/HitRegionBuilder.java:177`) and
  `LineRenderer.renderAttachments` (`ui/component/score/LineRenderer.java:390`) list the
  attachment classes by hand, so a new kind is silently omitted.
- **→ Register.** The carry-forward item for pass 24 says `NoteOnlyAction.applyToElement` takes a
  bare `boolean selected`. `FermataAction` and `DynamicMarkingAction` now take a `Toggle`. Check
  the item against the code at step 9.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.
