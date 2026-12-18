# Design Pass — `message/notification`: document and song-change notifications

Run by `/design-pass 14b` — register row `14b`, *Document and song-change notifications*.

**Status:** 🔄 in progress

**Target.** Production:
`src/main/java/songscribe/message/notification/LintInputsDidChangeNotification.java`,
`src/main/java/songscribe/message/notification/SongDidChangeNotification.java`,
`src/main/java/songscribe/message/notification/SongWasEditedNotification.java`,
`src/main/java/songscribe/message/notification/EditWasReplayedNotification.java`,
`src/main/java/songscribe/message/notification/EditWasRefusedNotification.java`,
`src/main/java/songscribe/message/notification/DocumentDidLoadNotification.java`,
`src/main/java/songscribe/message/notification/ActiveScriptDidChangeNotification.java`.
Tests: no test class has one of these types as its subject. These test files use one as a tool:
`src/test/java/songscribe/dom/BatchReplay.java`, `src/test/java/songscribe/dom/EditRefusalTest.java`,
`src/test/java/songscribe/undo/SongUndo.java`,
`src/test/java/songscribe/ui/component/ReportPanelStatusTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the notifications of lint inputs and edit outcomes; order: root `LintInputsDidChangeNotification`, then `SongDidChangeNotification`, then its two subtypes, the rest in any order after the root; no ownership question. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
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

- **From the register.** `Mutation` is a sealed partition, and a consumer reads it by type.
  `Mutation` permits `LineScopedMutation` (sealed; its method is `Line line()`), `LineInsertion`,
  `LineDeletion` and `DocumentMutation` (six records: `SongMetadataChange`, `TempoChange`,
  `FootnotesChange`, `RowHeightAdjustmentChange`, `LyricsChange`, `FontChange`).
  `SongDidChangeNotification` reads a mutation's line through `LineScopedMutation.line()`
  (`message/notification/SongDidChangeNotification.java:75`, `:93`). A change to the notification
  or to the bus keeps one reading of "which line does this mutation touch": the
  `LineScopedMutation` type.
- **From the register.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:54-63`).
  A pass that judges one of the 16 process listeners decides only whether it has an owner, not
  whether it stays reachable.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

Paths are under `src/main/java/songscribe/` unless a path starts with `src/test/`.

- **→ Step 3.** `message/notification/LintInputsDidChangeNotification.java` and
  `message/notification/SongDidChangeNotification.java` are abstract with a closed set of subtypes
  that nothing seals. `message/notification/SongWasEditedNotification.java:28-31` states the
  either/or in Javadoc only.
- **→ Step 3.** `ui/component/ScoreViewController.java` (`linesReached`, `hasLineLayoutMutation`,
  `invalidatesEveryLine`, `invalidateMetadataViews`, `invalidateLyricTextViews`) and
  `ui/selection/SelectionCoordinator.java` (`spliceElementRange`, `deletes`) each loop over
  `getBatch().list()` by hand.
- **→ Step 4.** `message/notification/LintInputsDidChangeNotification.java` says "lint inputs
  changed"; its Javadoc states which events the root covers.
- **→ Step 4.** `message/mutation/MutationBatch.java` is new; its class Javadoc and the `@return` of
  `of` were written at step 2 and are unchecked.
- **→ Step 5.** `src/test/java/songscribe/ui/component/ReportPanelStatusTest.java:60`, `:81` are
  the only callers of the two public notification constructors other than `dom/EditSession.java`
  `deliver`.
- **→ Step 5.** `MutationBatch.touchesLine`, `hasMutationOf` and `of` have no test whose subject
  they are.
- **→ Step 5.** `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` have no test.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.
