# Design Pass — `lifecycle`

Run by `/design-pass 15a` — register row `15a`, *Lifecycle*. Split from row 15 at step 1.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/lifecycle/Disposable.java`,
`src/main/java/songscribe/lifecycle/Shutdown.java`, `src/main/java/songscribe/message/MessageSubscription.java`.
Tests: none (`src/test/java/songscribe/lifecycle/` does not exist).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 15 splits in two: `lifecycle` (this pass) and `undo` (row 15b). |
| 2 Class design | ⏳ | ⏳ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds.

## Findings claimed

- **→ Pass 15a.** `MessageSubscription` implements `lifecycle.Disposable`
  (`message/MessageSubscription.java:66-74`); pass 15a owns that contract and keeps it.

## Findings raised

## Domain promises decided
