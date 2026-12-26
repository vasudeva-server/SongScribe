# Design Pass — `FitRefusals`, `ActionReflector`, `SelectionActionApplier`

Run by `/design-pass 26e` — register row `26e + 20c`, *Fit refusals and actions on a selection*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/ui/FitRefusals.java`,
`src/main/java/songscribe/ui/action/ActionReflector.java`,
`src/main/java/songscribe/ui/action/SelectionActionApplier.java`. Tests:
`src/test/java/songscribe/ui/action/ActionReflectorTest.java` tests `ActionReflector`.
`src/test/java/songscribe/e2e/SelectionActionStatesTest.java` reaches the target through the app.
`src/test/java/songscribe/ui/action/ReflectableTest.java` tests `UIAction.Reflectable.appliesTo`
and `describes`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: it dissolves types. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | Mutation is opportunistic. |
| 7 Review | ✅ | n/a | — | Review done: 16 findings, all fixed, plus 3 found by the fixes. No advisor decision, none declined. `ActionReflector` saves only which buttons are lit; `apply` reports its outcome; one walk in `Reflectable`; one place describes the selection again after an action. Visible changes: after a refused edit the buttons show what the notes have; a note selected after a rest has its accidentals and marks enabled; a lit note length, barline, repeat or breath mark chosen again in the menu stays lit; a note length chosen while a tie or another mark is selected is kept. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison. No test checks that a refused accidental plays no note. |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `SelectionActionApplier.apply` clears the selection caches
  (`SelectionCoordinator.invalidateSelectionCaches`) and the guard of the reflection
  (`ActionReflector.invalidateReflectionGuard`) inside its bracket. The `SongDidChangeNotification` of the same
  edit clears both again. Pass 20a kept the calls so that no behavior changed, and nobody showed that a
  reader needs them before the notification. Decide whether they go; the two methods are package-private.
- `ActionReflector` looks like a process-lifetime class implementing `Disposable`
  (`lifecycle/Disposable.java:26-27` bars that): `ScoreView`, which constructs and holds it, is a
  process listener (`MessageSubscription.addProcessListener` in its constructor). Decide whether
  `ActionReflector` has an owner, and whether it stays reachable.

## Findings raised

- **→ Step 3.** The compact constructor of `SelectionActionApplier.Plan` throws for an empty plan. Both
  producers return `null` before they construct one (`ui/action/UIAction.java:199-201`, `:240-242`).
- **→ Step 3.** `ActionReflector.reflectElement` and `reflectRun` apply one rule: an action is selected when
  every element that it admits matches. `reflectElement(element)` is the rule over a run of one element.
  `reflectRun` also computes `hasGraceNote` again for each action.
- **→ Step 3.** `ActionReflector.reflectableActions` and `managedActions` are `@Nullable` and filled at
  first use from `Actions.allActions()`.
- **→ Step 3.** `FitRefusals` takes `@Nullable Component parent`. Three callers pass `null`, and
  `SelectionActionApplier` passes the `ScoreView`.
- **→ Step 3.** `ui/action` and `ui/selection` import each other: `UIAction.SelectionApplicable.plan`
  returns `SelectionActionApplier.Plan`, and `SelectionActionApplier.apply` takes
  `UIAction.SelectionApplicable`. It is a question of placement.
- **→ Step 4.** The class Javadoc of `ActionReflector` names only the selection. Grace mode saves, reflects
  and restores through it too (`ui/edit/GraceModeManager.java:479`, `:630`, `:653`).
- **→ Step 4.** The Javadoc of `ActionReflector.musicSelectionDidChangeReflectSelection` promises that it
  runs after all `UIAction` handlers. `UIAction.musicSelectionDidChange` runs at `MEDIUM`
  (`ui/action/UIAction.java:501`). The levels of the handlers in `TrillAction` (`:74`) and
  `ScoreFocusedEditAction` (`:45`) were not read.

## Domain promises decided
