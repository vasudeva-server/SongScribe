# Design Pass — Song-wide invariants

Run by `/design-pass 12d` — register row `12d`, *Song-wide invariants*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/dom/TerminalMaintainer.java`
- `src/main/java/songscribe/dom/TerminalType.java`
- `src/main/java/songscribe/dom/KeyInheritance.java`
- `src/main/java/songscribe/dom/SongStartRule.java`
- `src/main/java/songscribe/dom/SamePitchRule.java`
- `src/main/java/songscribe/dom/RepeatSections.java`
- `src/main/java/songscribe/dom/RedundantKeyRule.java`
- `src/main/java/songscribe/dom/KeyEdit.java`
- `src/main/java/songscribe/dom/ProjectedLine.java`
- `src/main/java/songscribe/dom/ProjectedSong.java`
- `src/main/java/songscribe/dom/KeyChangeSite.java`, which step 3 made a sealed type
- The members that step 3 moved to or added on other types: `Line.isSongStartAt`,
  `removeLeadingBars` and `adoptDroppedLeadingBars`, and `RecordedChange.leadingBarsRemoved`

Tests:

- `src/test/java/songscribe/dom/RepeatSectionsTest.java`
- `src/test/java/songscribe/dom/SamePitchRuleTest.java`
- `src/test/java/songscribe/dom/SongStartRuleTest.java`
- `src/test/java/songscribe/dom/KeyChangeSiteTest.java`
- `src/test/java/songscribe/dom/InheritanceChainTest.java`
- `src/test/java/songscribe/dom/InheritedKeyPropagationTest.java`
- `src/test/java/songscribe/dom/KeyEditTest.java`
- `src/test/java/songscribe/dom/KeyInheritanceLoadTest.java`
- `src/test/java/songscribe/dom/TerminalMoveTest.java`
- `src/test/java/songscribe/dom/StrandedKeyChangeRemovalTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 12 ran steps 1 and 2 as one pass before it was split. `plans/design-pass-12/findings-1-2.md` holds the **Decision:** lines of step 2 for all five rows, and `plans/design-pass-12/step-2-build.md` is its plan. The last of rows `12a` to `12e` to close deletes `plans/design-pass-12/`. |
| 2 Class design | ✅ | ✅ | [step-2-build.md](../design-pass-12/step-2-build.md) | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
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

- **→ Step 3.** A `RecordedChange` holds a `ChangeReason` and no text, and its constructor is
  package-private. `SongStart.removedEntry` is the one caller of it outside `RecordedChange`,
  `Span` and `Spanning`. The factory `leadingBarsRemoved` gives
  `ChangeReason.General.LEADING_BAR_KEY` when the `LeadingBars` moved a key, and `LEADING_BAR`
  otherwise. Then only the factories and the two span types build an entry. Items 11 and 22 of
  `findings-3.md` build it.
- **→ Step 5.** `KeyInheritanceLoadTest` was added by pass 12b and is untriaged: its subject is
  `KeyInheritance.settleAfterParsing`.
- **→ Step 5.** `TerminalMoveTest` and `StrandedKeyChangeRemovalTest` were added by pass 12c and
  are untriaged. The subject of the first is the terminal, which moves to a line that is added at
  the end of the song. The subject of the second is an edit or a paste that removes a key change
  which then restates the key, through `KeyInheritance` and `KeyEdit`.
- Items 5 and 8 of step 3 of row 12 are built, and nothing in them is this pass's work. The line
  in the register now names row 12e alone.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 5.** `KeyInheritance.rebuildAfterParsing` is package-private only for
  `SongFactory.buildSong`. Its one production caller is `KeyInheritance.settleAfterParsing`.
- **→ Pass 12e.** `KeyInheritance.settleFirstLine` asks `!song.repairsItself()` to tell an edit from
  a replay and a load. With item 4 of row 12e, the two edits `Song.insertEmptyLine` and
  `Song.removeLine` give the first line its key, and the check goes.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

**`KeyEdit`**

```
`KeyEdit` (class Javadoc)

  Proposing: a key edit that gives an existing key change the key in front of it
  deletes that key change, because it would draw nothing.

  Today: the same. `KeyEdit.of` builds a `Removal` when the key equals
  `line.keyBefore(index)`, and the sweep of its stranding deletes the key change.
  The Javadoc states what the code already does, and the code could violate it.

  Also defensible: keep the key change, and show it as a redundant cautionary
  key. I favor the deletion because a key that restates the key before it is a
  stranded key change by the rule of the song.

  Where it came from: the body of `KeyEdit.writeOver`, and the private Javadoc of
  `Removal` that this sentence replaces.
```
