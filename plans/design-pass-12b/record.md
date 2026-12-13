# Design Pass — Credits and dates

Run by `/design-pass 12b` — register row `12b`, *Credits and dates*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/dom/SongMetadata.java`
- `src/main/java/songscribe/dom/Attribution.java`
- `src/main/java/songscribe/dom/AttributionFormatter.java`
- `src/main/java/songscribe/dom/AttributionLine.java`
- `src/main/java/songscribe/dom/PartialDate.java`
- `src/main/java/songscribe/dom/PersonYears.java`
- `src/main/java/songscribe/dom/MonthNames.java`
- `src/main/java/songscribe/dom/LyricsSource.java`

Tests:

- `src/test/java/songscribe/dom/AttributionTest.java`
- `src/test/java/songscribe/dom/PartialDateTest.java`
- `src/test/java/songscribe/dom/PersonYearsTest.java`
- `src/test/java/songscribe/dom/SongMetadataTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 12 ran steps 1 and 2 as one pass before it was split. `plans/design-pass-12/findings-1-2.md` holds the **Decision:** lines of step 2 for all five rows, and `plans/design-pass-12/step-2-build.md` is its plan. The last of rows `12a` to `12e` to close deletes `plans/design-pass-12/`. |
| 2 Class design | ✅ | ✅ | [step-2-build.md](../design-pass-12/step-2-build.md) | `.idea/inspectionProfiles/Project_Default.xml` is changed and is not the pass's work: keep it out of every commit. |
| 3 Unrepresentable states and placement | 🔄 | 📝 | — | The advisor check of `findings-3.md` is in progress. Checked: item 10. Left: items 13, 14, 15 and 18, the defect, the guard that stays and the `@Nullable`s that stay. Each item that is left was corrected after an answer of the advisor, and the advisor did not see the corrected text. |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | Carry to the register, tagged `→ Pass 12e`: the decision of item 14 (item 16 puts `fromLyricWords` on `SongTitle`), and the decision of item 10 (item 17 decides what `SongBuild.build` answers). |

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

- `Attribution.getUserXOffsetSs` (`dom/Attribution.java`) always answers `0.0`, but
  the setter that it inherits from `LineElement` still stores a value. So `Attribution` is a
  `LineElement` that refuses part of what a `LineElement` promises. Pass 11 removed the same fault
  from the song's tempo mark: it deleted the element type, and `DecorationLayouts` holds the mark
  outside the table that user offsets shift.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 3.** The load reports an unreadable date on two routes. `SongIO.DocumentReader.parseLyricsDate`
  gives a `LoadWarning` of type `INVALID_LYRICS_DATE` for the words date, and item 13 of
  `findings-1-2.md` adds a `ChangeHeading` for the music date. One fact needs one route.
- **→ Step 7b.** The user checks the year range of the song settings dialog: the warning and the
  cleared date after a change of composer or lyricist, with Tab, Enter and a click on OK, and the
  list of days.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.
