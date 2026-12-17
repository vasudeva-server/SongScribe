# Bindings Outside Dialogs

Makes `songscribe.binding` the state layer for the modified state of the shown
document, `ScoreView` and the action constants, replacing the mirror of the mode, the
derived-value caches of the selection and the notification fan-in that keeps action
enablement current.

Each phase compiles only at its end. Snapshot with
`git add -A && git stash store -m "Finished phase N" "$(git stash create)"` at each
phase boundary.

## Open decisions

Three answers are still needed. Each phase below is written to the recommendation;
when an answer differs, rewrite that phase to state it and delete the entry here.

1. **Storage form.** Recommendation: `ValueProperty` — the field is deleted and the
   property *is* the storage, giving one store and transition-only notification.
   The alternative, `ViewProperty` over the retained field, needs a manual
   `notifyObservers` on every write path, which is the mirror-and-forget defect this
   change exists to remove. `ViewProperty` stays correct only where the storage
   genuinely lives elsewhere: `Prefs`'s JSON store, a Swing control.
2. **Whether the mode, zoom and selection notifications survive.** Recommendation:
   they do. Their remaining subscribers are effects, and converting them means giving
   four more classes an owner and a `Bindings` for no gain. `Prefs` already runs a
   property channel and a notification channel side by side.
3. **Whether Phase 5 lands in this pass.** It is the largest item and deletes the most
   code. Phases 1–4 stand on their own if it waits.

## Phase 1 — Owners

`Bindings` gains owners other than dialogs. Its code is unchanged; what changes is
who holds one and what the contract says. Both owners already have the lifetime
they need:

| Owner | Disposal point | Carries |
|---|---|---|
| `Actions` | none — `initialize()` runs once per process | per-action enabled state, mode, rest mode |
| `ScoreView` | none — every instance is process-lifetime | mode, zoom, selection |

1. `Actions` — add a static `Bindings`, created in `initialize`.
2. `ScoreView` holds its `Bindings` already. Add **no** `dispose()`. The `MainFrame`
   constructor is the only site that builds a `ScoreView`, and the instance it builds
   lives for the process, so a `dispose()` would be unreachable. Add a `Lifecycle`
   clause to `ScoreView`'s Javadoc stating that.
3. Rewrite the ownership clause in `Bindings`'s class Javadoc, `WriteGuard`'s Javadoc,
   `guides/conventions/bindings.md` and `guides/conventions/lifecycle.md` to read *one owner with a
   disposal point* rather than *one dialog*. State in `Bindings`'s Javadoc why an
   owner's field rather than a global registry: a registry entry is a key, not an
   owner, so nothing ties an entry's lifetime to the object's, a class-keyed entry
   collapses two live instances onto one binding set, and the registry holds every
   binding set — and everything its transforms and effects captured — for the run.
   What needs to be globally reachable is the value, not the binding set.

## Phase 2 — The modified state

`UndoHistory.isModified()` derives the modified state from its undo stack and its clean
position. Each `SongDocument` has its own `UndoHistory`, and `ScoreView` replaces the
document.

1. Publish the modified state of the shown document as one `ObservableValue<Boolean>`
   that notifies when the document is replaced and when its history changes. Store no
   second copy of the flag.
2. `MainFrame.updateTitle` becomes one binding on the display name plus that value.
   Delete `documentDidLoad`, `documentWasSaved` and `undoStateDidChange` from
   `MainFrame`. The `updateUI` override still repaints the title from `UIManager`
   colors, which no property carries; keep that call.
3. `Song.metadata`, `tempo` and `fonts` stay plain fields. `Song` holds no `Bindings`.

## Phase 3 — Delete the mode mirror

Mode has two stores today: the `SELECT`/`EDIT` `ModeAction` pair's selected state, and
`ScoreViewState.mode`, written by `ScoreViewController.modeDidChange`.

1. `ScoreView` gains `ValueProperty<Mode>`; publish `Property<Mode> mode()`.
2. Delete `ScoreViewState`. `ScoreView.getMode`/`setMode` delegate to the property.
3. Delete the mirror write in `ScoreViewController.modeDidChange`.
4. Bind `SELECT_MODE_ACTION` and `EDIT_MODE_ACTION`'s selected state to the property in
   `Actions.initialize`, so the toggle and the view state cannot disagree.
5. `ModeDidChangeNotification` stays. Its remaining subscribers — `PreviewElementManager`,
   `EditModeManager`, `ModeCycleButton` — are effects, not values.
6. `Actions.REST_ACTION.isSelected()`, read as state by `UIAction.enableInRestMode`, gets
   the same treatment: a `ValueProperty<Boolean>` on `Actions` that the action's selected
   state binds to.

## Phase 4 — Derived values

`SelectionCoordinator`'s `contentCache` and `applicabilityCache` become `computed`s over
a `ValueProperty<@Nullable Selection>`. `Selection` is a sealed interface of two records.

## Phase 5 — Action enablement

`UIAction.updateEnabledState` is a conjunction of fourteen predicates over ten state
sources, recomputed by twelve `@Handler` methods that each call it with no argument.
Every predicate short-circuits on `hasFlag(...)` before reading state, so under the
dependency tracker each action subscribes to exactly the state its own flags consult —
which no notification handler can express.

1. Add `Widgets.enabled(Action)` returning `WritableValue<Boolean>` over `setEnabled`.
   Its contract names `Action.setEnabled` as the write route and states that it reports
   nothing back, so the view is write-only.
2. Rename `updateEnabledState()` to `computeEnabled()` returning the conjunction without
   calling `setEnabled`. Subclasses that override it keep chaining `super`.
3. In `UIAction`'s constructor, bind `Widgets.enabled(this)` to
   `Actions.bindings().computed(this::computeEnabled)`.
4. Fold the post-hoc writes in `TempoChangeAction:62`, `StemDirectionAction:107` and
   `ToggleNotationAction:206` into their `computeEnabled` bodies. A `setEnabled` written
   after the computation is overwritten by the binding's next evaluation.
5. Delete the twelve `@Handler` methods in `UIAction` that exist only to recompute, and
   the `@Handler` overrides in subclasses that do the same.
6. `enableFromMidiState` reads `MidiController.isAvailable()`, which is not observable.
   Give `MidiController` a `ValueProperty<Boolean>` for it, or state in `computeEnabled`'s
   contract that MIDI availability is read once at binding time.

## Phase 6 — Tests

One test, pending the user's veto; it is not written until that is given.

| Test | Kind | What would make it unnecessary |
|---|---|---|
| An action whose flags exclude playback acquires no dependency on playback state | invariant spanning several calls | nothing — per-action dependency sets are the point of Phase 5 and no type carries them |

Two further tests are deliberately absent, and the design is why. Do not add them:

- **Mode written through the property is what `getMode()` answers.** Phase 3 leaves one
  store, so there is no disagreement to catch.
- **The title string for a modified and an unmodified document.** Phase 2 leaves one
  binding, and a test over it pins the binding's own plumbing rather than a promise.
