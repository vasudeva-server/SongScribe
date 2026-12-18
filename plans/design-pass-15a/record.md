# Design Pass — `lifecycle`

Run by `/design-pass 15a` — register row `15a`, *Lifecycle*. Split from row 15 at step 1.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/lifecycle/Disposable.java`,
`src/main/java/songscribe/lifecycle/Shutdown.java`, `src/main/java/songscribe/message/MessageSubscription.java`.
Tests: none (`src/test/java/songscribe/lifecycle/` does not exist).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 15 splits in two: `lifecycle` (this pass) and `undo` (row 15b). |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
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

- **→ Step 4.** `now()` has no Javadoc. With its EDT check deleted, its precondition (runs on the EDT)
  is a clause the caller must know, and `inProgress` relies on it.
- **→ Step 4.** `Shutdown`'s class Javadoc narrates the sequence. `MessageSubscription`'s class Javadoc
  states who holds it. `UIAction.dispose`'s Javadoc names its callers. `MessageSubscription.dispose`'s
  "Idempotent" is verified true: the bus's `unsubscribe` returns false for an already-removed listener.
- **→ Step 5.** `message/MessageSubscriptionTest.testSubscriptionDeliversUntilDisposedThenIgnoresRedisposal`
  (`:67`, `:73`) pins redisposal. It belongs to `message`, so triage it there.
- **→ Step 5.** `src/test/java/songscribe/e2e/AppDriver.java:196` calls `openMidiAsync` itself. With the
  tag check gone, a second call in one JVM registers `closeMidi` twice without error.
- **→ Pass 28.** `MessageSubscription` stores the listener but not the bus. After the test-only
  `MessageCenter.setBus` (callers in `MessageCenterTestHelper.java:82`, `:131`), `dispose` unsubscribes
  from a bus the listener never joined.
- **Not traced, no step owns it yet.** `registerJVMTask("midi")` runs on the `midi-init` daemon thread
  (`ui/playback/MidiController.java:166`). A quit that completes before MIDI init leaves `closeMidi`
  unregistered and never run.
- **→ Pass 20.** `SelectionCoordinator.dispose` has no production caller, only a test and a Javadoc link.
  Its owner `ScoreView` is a process listener (`ui/component/ScoreView.java:263`), so
  `SelectionCoordinator` and `ActionReflector` look like process-lifetime classes implementing
  `Disposable`.
- **→ Step 5.** No full contract was written in the target. The class invariant of `Shutdown` (an EDT
  or JVM task runs at most once) and `now()`'s return promise are clauses, not full contracts: the
  public API reaches them only through `System.exit` and the process-global hook, so no test can be
  written from them through that API. Step 5 decides whether that is a missing seam or no test.
- Not checked: the fatal-error exit (`RuntimeError.exit`), which is row 30's.

## Domain promises decided
