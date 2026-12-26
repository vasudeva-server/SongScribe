# Design Pass — `RangeQueries`, `TupletToggleInfo`, `MusicEditOperations`, `SlideOperations`, `EditResult`

Run by `/design-pass 20b` — register row `20b + 26f1`, *Range eligibility and edit operations*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/selection/RangeQueries.java`
- `src/main/java/songscribe/ui/selection/TupletToggleInfo.java`
- `src/main/java/songscribe/ui/MusicEditOperations.java`
- `src/main/java/songscribe/ui/EditResult.java`
- `src/main/java/songscribe/dom/StemGroup.java`
- `src/main/java/songscribe/dom/HairpinDynamicRule.java`

Tests:

- `src/test/java/songscribe/ui/selection/RangeQueriesTest.java`
- `src/test/java/songscribe/ui/MusicEditOperationsTest.java`

`TupletToggleInfo` and `EditResult` have no test class. Steps 4 to 6 also changed
`dom/HairpinDynamicRuleTest`, `dom/BeamTest`, `dom/TrillTest` and `dom/EditRefusalTest`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Passed: 36 findings fixed, 4 declined, no workaround, no production bug. The tuplet command is `makeTuplet`, and its menu answer is `TupletMenuState`, which the advisor moved from a field of `ScoreViewController` into the `SelectionCache` of `SelectionCoordinator`. The tuplet numbers cost one measurement, and `SamePitchRule` reads only the touched lines: the Messages panel then lists grace notes removed on several lines in the order of the edit, not from the top of the song. Declined, because the claim is wrong: a record for the two ends of a span, the order of `touchedLines`, one rule for "inside a hairpin", and the second question of an edit. The review ran no test: `AppDriver.fillMenu` is new, and `CommandUndoTest.testUndoAndRedoOfTheCommandMoveItsCheckMarkOnTheSameSelection` changed |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | no drawing package reached, no comparison |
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

- **Undo names.** The name of an undo step is an `OpName` (`dom/OpName.java`), made only from a `Strings` key.
  A key is turned into an `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes
  nothing else, so a pass that moves one of these keeps the type. The producers of this target are
  `MusicEditOperations.addHairpinToSelection` (`Applicable.nameKey()` holds a key until then) and
  `MusicEditOperations.applySlides`.
- **Untriaged tests.** The review of pass 20a rewrote or added the tuplet, tie, glissando, hairpin and stem
  tables of `ui/selection/RangeQueriesTest`. The other cases, which pass 14c changed, are untriaged. It also
  added `ui/MusicEditOperationsTest`, which covers only the stem edits.
- **The two selection queries.** (The register keeps this item for passes 24a and 24d.) Pass 20a gave the
  selection two queries for its elements, both on `SelectionCoordinator`. `getSelectedElementRange` counts a
  selected line as all of its elements; `getRangeInLine` answers null for a selected line. Both answer a
  `dom/ElementRangeInLine`, which is a run of elements on one line, selected or not. An operation takes the
  query that states whether it accepts a selected line. `RangeQueries.canChangeTempo` and `canChangeBeat` are
  there because a question about what a run may become belongs in `RangeQueries`, and not on
  `ElementRangeInLine` or on the coordinator. `NoteElement.acceptsStemDirection` is the one statement of which
  notes a stem command changes. `MusicEditOperations.modifyStemDirection` turns whole stem groups: a beam, or a
  note that no beam joins.
- **The range of a trill.** `RangeQueries.trillOver` (`ui/selection/RangeQueries.java:497`) narrows the
  selection to its first and last pitched note with two loops of its own, then calls `Trill.spanning`. Which
  selected elements a span covers is a rule of the span: `RangeQueries.firstSecondEnding` (`:485`) only
  delegates to `Ending.spanningContentOf` (`dom/Ending.java:150`), which narrows with
  `StaffElementRun.firstIndexFrom`. The correct structure is a factory of `Trill` that takes the selected
  range, to which `trillOver` delegates.
- **The silent return of `addTie`.** `Line.addTie` (`dom/Line.java:666`) returns without a change for an anchor
  that is already tied, and its Javadoc states that. No reader reaches the return: `SpanPairing` gives one
  `PendingTie` for each note that starts a tie, and `LineIO` holds its tie anchors in a set
  (`io/LineIO.java:124`). The one caller that can is `MusicEditOperations.toggleTieBetween`
  (in `ui/MusicEditOperations.java`), when `toggleTie` runs for a range that
  `RangeQueries.canToggleTie` would refuse. This pass, with the contract of `canToggleTie`, decides whether
  every route to `toggleTieBetween` is gated; if so, an untied anchor becomes the precondition of `addTie`, the
  return becomes a throw, and the Javadoc sentence goes.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

`RangeQueries.tupletToggleInfo`

  Proposing: when the selection holds a whole tuplet and at least one more note (for example a triplet
  and the eighth note after it), the tuplet menu offers no grade, and shows the grade of that tuplet as
  current. The same holds when the selection crosses one end of a tuplet.

  Today: the same, so the proposal is a description.

  Also defensible: the menu offers each grade that fits the whole selection, and the new tuplet
  replaces the one inside it.

  Not settled: no line in *Settled promises*. The Javadoc and the tests at the start commit say only
  that a selection that holds *part* of a tuplet offers none, and `git log -S'PartlyInside'` and
  `git log --grep=tuplet` show no commit that decided the case of a whole tuplet and more.

  **Answer of the user: rejected.** The user chose *Offer what fits*: "The menu offers each number that
  fits the whole selection, and the new tuplet replaces the one inside it." For a selection that crosses
  one end, the notes of the old tuplet outside the selection become ordinary notes. A selection of only
  some of the notes inside one tuplet still offers nothing. The replaced tuplet is reported with the
  existing `ChangeReason.General.REPLACED`. *Tuplets* in `settled-promises.md` holds the promise.
  The user then chose *Check nothing*: "A number has a check mark only when the selection is exactly that
  tuplet." So the menu shows no current number for any other selection, one inside a tuplet included.
