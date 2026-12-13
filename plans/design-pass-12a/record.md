# Design Pass — Change report entries

Run by `/design-pass 12a` — register row `12a`, *Change report entries*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/dom/ChangeHeading.java`
- `src/main/java/songscribe/dom/RecordedChange.java`
- `src/main/java/songscribe/dom/ChangeLines.java`
- `src/main/java/songscribe/dom/LineRange.java`

Tests:

- `src/test/java/songscribe/dom/ChangeReasonTest.java` (added by step 5)

Tests of other rows that also test members of the target:

- `src/test/java/songscribe/dom/ChangeReportResolutionTest.java`
- `src/test/java/songscribe/dom/ChangeReportDeliveryTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 12 ran steps 1 and 2 as one pass before it was split. `plans/design-pass-12/findings-1-2.md` holds the **Decision:** lines of step 2 for all five rows, and `plans/design-pass-12/step-2-build.md` is its plan. The last of rows `12a` to `12e` to close deletes `plans/design-pass-12/`. |
| 2 Class design | ✅ | ✅ | [step-2-build.md](../design-pass-12/step-2-build.md) | `.idea/inspectionProfiles/Project_Default.xml` is changed and is not the pass's work: keep it out of every commit. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | 🔄 | n/a | — | The only visible surface is the rows of the Messages panel. Left: the user's look at four cases. (1) Open `build/design-pass-12a-visual/report-entries.musicxml`, an untracked file: a date out of range, a removed tuplet, an updated tuplet. (2) Replace a beamed eighth note with a quarter note. (3) Delete the first note of a trill. (4) Paste a note inside a tuplet. |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | Carry the decision of item 9 to the register, tagged `→ Pass 12d` (item 11 builds `RecordedChange.leadingBarsRemoved` on it) and `→ Pass 12b` (items 10 and 13 report through it). |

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

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Pass 12e.** **The user decided: a file with no line is corrupt, and each reader refuses it.** This replaces the structure of item 3 of `plans/design-pass-12e/findings-3.md`, which adds an empty line and rules the refusal out. The refusal comes before `ReaderChanges.reportTo`, so the null line of `RecordedChange.hiddenTempoShown` (`:118` of that document keeps it) and the null place in `ReaderChanges.reportHiddenTempos` (`io/ReaderChanges.java:117`) go too. **One exception, also the user's decision:** a v1.0 file with no notes is not corrupt, and it opens with one empty line, because that format has no line of its own and its reader makes the first line at the first note. The reader makes that line before `ReaderChanges.reportTo`, so the null still goes. The question to the user also named the MusicXML file that this program saved from such a song (one measure, no new system, no note), and the answer is read to cover it: that file opens with one empty line too, made by its reader. Confirm that reading at the gate of pass 12e, because only v1.0 was named on the button that the user chose.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

None. Every clause written is mechanical: a file fact stated by the report's own text (`MarkDamage`), the report's index resolution (`ChangeReport.Builder.build`), or a precondition on a parameter.
