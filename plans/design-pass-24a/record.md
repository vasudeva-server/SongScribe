# Design Pass — `ui/action`: `UIAction`, `SelectableUIAction`, `StickyUIAction`, `ActionGroup`

Run by `/design-pass 24a` — register row `24a`, *Action base*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/ui/action/UIAction.java`
- `src/main/java/songscribe/ui/action/SelectableUIAction.java`
- `src/main/java/songscribe/ui/action/StickyUIAction.java`
- `src/main/java/songscribe/ui/action/ActionGroup.java`

Tests:

- `src/test/java/songscribe/ui/action/ReflectableTest.java`
- `src/test/java/songscribe/ui/action/StickyUIActionTest.java`
- `src/test/java/songscribe/ui/action/PreferenceToggleActionTest.java` (claimed below, kept)
- `src/test/java/songscribe/ui/action/ActionGroupTest.java`

`e2e/PlaybackTest.testTheButtonTogglesItsSelectedState`, claimed below, is deleted.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Review complete, 36 fixes made. `EntryState` (`ui/edit`) now owns what the next click enters, and the check marks only show it. The score view alone holds the mode. An action is built off, and its builder evaluates it. **Visible:** Deselect is on for a selected mark; Edit Lyric uses the menu key of the platform; after a grace note gets its host, the preview takes on at once what the toolbar shows; after a drag to a note with a fermata or a dynamic, that button does not stay lit with nothing selected. **Advisor:** the entry state gets its owner now and does not wait for 24b + 24c; the builder evaluates an action, because a constructor cannot run the rule of a subclass; the promise in the Javadoc of `enableFromOwnRule` stays (that finding was declined). The final check only compiled: every new and changed test is not run yet. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison. No e2e test sees the enabled state of the commands at launch. |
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
each turned out to be. Deleted from that file when claimed. An item that also carried the
tag of another pass stays in that file for the other pass.

- Pass 26f8 added `UIAction.Flag.ENABLED_DURING_PLACEMENT` (`ui/action/UIAction.java:122`), which
  keeps an action on while the app waits for the user to pick a spot. Only `ZoomAction` and `ZoomStopAction`
  carry it, because they change the view and not the song.
- The name of an undo step is an `OpName` (`dom/OpName.java`), made only from a `Strings` key. A key is turned into an
  `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that moves
  a producer keeps the type. The producer of this row is `UIAction.setUndoOpName(@Nullable OpName)`
  (`ui/action/UIAction.java:507`). It has 13 callers, and `TupletAction` and `ElementTypeAction` override
  `getUndoOpName`. (Also tagged for 24b to 24e, 25p, 25r and 25v.)
- An action never writes the live element. `UIAction.ElementModifiable.writeFor`
  (`ui/action/UIAction.java:226`) answers an `ElementWrite<? super E>` for an element; `plan`
  applies it to a stand-in clone through `ElementWrite.applied`, and `Plan.run` lands it
  through `Line.write`. The six implementers (`DotAction`, `NoteOnlyAction`, `ArticulationAction`,
  `DynamicMarkingAction`, `AccidentalAction`, `FermataAction`) hold no `ElementField` set. An
  action the actions pass adds answers a write: the element setters are package-private in `dom`,
  so a direct write does not compile outside `dom`. (Also tagged for 24c.)
- `ui/action/PreferenceToggleActionTest` and
  `e2e/PlaybackTest.testTheButtonTogglesItsSelectedState` are untriaged: their subject is an action bound to a preference.
- Pass 20a gave the selection two queries for its elements, both on
  `SelectionCoordinator`. `getSelectedElementRange` counts a selected line as all of its elements;
  `getRangeInLine` answers null for a selected line. Both answer a `dom/ElementRangeInLine`, which is a run of
  elements on one line, selected or not. An operation takes the query that states whether it accepts a selected
  line. `RangeQueries.canChangeTempo` and `canChangeBeat` are there because a question about what a run may
  become belongs in `RangeQueries`, and not on `ElementRangeInLine` or on the coordinator.
  `NoteElement.acceptsStemDirection` is the one statement of which notes a stem command changes.
  `MusicEditOperations.modifyStemDirection` (`ui/MusicEditOperations.java:434`) turns whole stem groups: a beam, or
  a note that no beam joins. `dom/StemGroup.groupsOf` (`dom/StemGroup.java:44`) states which notes turn together.
  (Also tagged for 24d.)
- `UIAction` observes `PLAY_WITH_REPEATS` through its own `Bindings`
  (`ui/action/UIAction.java:292`, `:316`), and disposes it when its subscription ends (`:327`).
- `UIAction.actionPerformed` (`ui/action/UIAction.java:521`) describes the selection again after every
  `Reflectable` action, so no action does that for itself. `Reflectable.admittedOf` (`:173`) is the one walk over the
  elements that an action acts on. `applyToSelectionIfActive` (`:781`) returns a `SelectionActionApplier.Outcome`,
  because an edit that the line has no room for is not an edit that was made. A lit `StickyUIAction` stays lit when it
  is chosen again.
- `GraceEntryDidChangeNotification` and `InsertionPointModeDidChangeNotification` carry no value, and
  stay two types. A supertype for the notifications that change the enabled state of an action is a question about
  `UIAction`, which pass 22 did not decide. A grace note entry keeps an action with
  `ENABLED_DURING_GRACE_ENTRY` on, and a pending placement keeps an action with
  `ENABLED_DURING_PLACEMENT` on.
- `UIAction` alone writes and reads the icon of an action, so it also shows itself on a button:
  `configureButton` (`ui/action/UIAction.java:422`), `configureButtonWithoutToolTip` (`:431`) for a button that has a
  tooltip of its own, and `showPropertyChange` (`:450`), which a button calls from `actionPropertyChanged`. `setIcon`
  (`:401`) keeps an action to one kind of icon, a `FontIcon` or a drawn one. Do not move these to a helper in
  `ui/component`: the keys would become public. (Also tagged for 25j.)
- `UIAction.bindKeystroke` (`ui/action/UIAction.java:475`) binds a keystroke on the root pane of the main
  window with the action itself as the key, because an action can have an accelerator and no command. Do not key it by
  the command. `getActionCommand` and `getAccelerator` are `@Nullable`, because some actions have none.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 9.** D2 of `findings-2.md` settles the entry of `plans/design-pass-register/carry-forward.md` tagged
  *Pass 24d, Pass 26f9* about the two places that give an action `DISABLE_WHEN_LINE_SELECTED`. Once D2 is built,
  remove that entry.
- **→ Step 9.** Two entries of `plans/design-pass-register/carry-forward.md` that stay for other passes name members
  that step 3 removed. The entry on `OpName` producers names `UIAction.setUndoOpName` and its callers: an action now
  overrides `UIAction.getUndoOpName`. The entry tagged *Pass 24f* names `Flag.REQUIRES_SINGLE_SELECTION`: the actions
  now state `SelectionRequirement.SINGLE` and `LineRule.DISABLES` in their `AvailabilityRules`.
- (For 24d + 24e.) `TupletAction` keeps a checked state with `putValue(SELECTED_KEY, …)`
  (`ui/action/TupletAction.java:116`) and is not a `SelectableUIAction`. It waits, because
  `PopupMenuButton.setCurrentAction` (`ui/component/PopupMenuButton.java:106`) checks every `Selectable` that is
  chosen, so the change alters what the tuplet button does.
- (For 24d + 24e.) `TrillAction.enableFromSelection` (`ui/action/TrillAction.java:65`) and
  `EditLyricAction.enableFromSelection` (`ui/action/EditLyricAction.java:64`) state the action's own rule in an
  override of a flag check, not in `enableFromOwnRule`. The second does not call `super`, so
  `DISABLE_WHEN_BAR_SELECTED` of `EditLyricAction.RULES` is not checked for a selection. It waits, because a move
  to `enableFromOwnRule` adds that check, and whether a selected syllable holder always passes it is a question of
  that row.
- **→ Step 9.** The entry of `plans/design-pass-register/carry-forward.md` tagged *Pass 24b, Pass 24c* about the two
  lists of `NoteEntrySelection` is settled: `EntryChoices` holds each choice once. Remove that entry. The entry tagged
  *Pass 24b, Pass 24j* about process listeners names `NonDurationActionGroup` and `DurationActionGroup` as callers, which
  no longer exist: remove the two names, and the tag *Pass 24b*.
- **→ Step 9.** Rows 24b + 24c, 25r and 26f11 of `plans/design-pass-register.md` name types that the review of this pass
  deleted: `DurationActionGroup`, `NonDurationActionGroup`, `ElementTypeWasSelectedNotification`,
  `BarWasSelectedNotification`, `DurationWasSelectedNotification`, `RestModeDidChangeNotification` and
  `SequencerAction`. Remove those names, and name `EntryState`, `EntryChoices` and `EntryStateDidChangeNotification`.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
