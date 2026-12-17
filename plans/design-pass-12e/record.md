# Design Pass — The document

Run by `/design-pass 12e` — register row `12e`, *The document*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/dom/Song.java`
- `src/main/java/songscribe/dom/IndexedList.java`
- `src/main/java/songscribe/dom/LineDraft.java`
- `src/main/java/songscribe/dom/Script.java`

Tests:

- `src/test/java/songscribe/dom/SongAccidentalWalkTest.java`

Tests of other rows that also test members of the target:

- `src/test/java/songscribe/dom/LineDeletionTest.java`
- `src/test/java/songscribe/dom/LineTest.java`
- `src/test/java/songscribe/dom/SongLoadTest.java`
- `src/test/java/songscribe/dom/TerminalMoveTest.java`
- `src/test/java/songscribe/dom/TerminalReplacementTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 12 ran steps 1 and 2 as one pass before it was split. `plans/design-pass-12/findings-1-2.md` holds the **Decision:** lines of step 2 for all five rows, and `plans/design-pass-12/step-2-build.md` is its plan. The last of rows `12a` to `12e` to close deletes `plans/design-pass-12/`. |
| 2 Class design | ✅ | ✅ | [step-2-build.md](../design-pass-12/step-2-build.md) | |
| 3 Unrepresentable states and placement | 🔄 | 📝 | — | The advisor check of `findings-3.md` is in progress. Checked: items 1, 2, 4, 6 and 7, the defect of item 2, and the table of guards that no caller can reach. Left: items 12a and 17, and the `@Nullable`s that stay. The structure of item 17 is new. Each item that is left was corrected after an answer of the advisor, and the advisor did not see the corrected text. |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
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

- `Line` holds a concrete `Song` (`dom/Line.java:73`) and calls ten of its
  members: `lineCount`, `applyChange`, `modifyElement`, `getLine`, `indexOfLine`,
  `keyInheritance`, `terminal`, `isReplaying`, `report` and `firstNonEmptyLineIndex`. The three policy checks and `isTerminal` are on
  the `TerminalMaintainer` that `terminal` answers. `LineSpans` and `Span` also call
  `isReplaying`, and `Span` calls `report`. `UnitTest.minimalSongMock()` therefore mocks the whole `Song` class. Row 12
  decides the narrow interface a line needs from its song. `Line.nextRun` and `previousRun`,
  which carry lyric chains across a line break, reach the neighboring lines through
  `indexOfLine`, `lineCount` and `getLine`, so the narrow interface must give a line its
  neighbors.
- `Song` builds and exposes the one `Linter` of the song
  (`dom/Song.java:209`, `:414`), so `dom` imports `lint` while every `lint` check walks a
  `Song` (`getLines`, `elementAt`, `locationOf`, `getActiveScript`). Row 12 decides who owns
  the linter. If `Song` keeps it, row 31 is reviewed against a `Song` that depends on it.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.
