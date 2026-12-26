# Design Pass 26e — Findings of Step 2

## Class design

Three items below dissolve a type (C3, C5) or can create one (D1), so this document covers step 2
only, and step 3 runs on the tree that the build leaves.

Paths are under `src/main/java/songscribe/`.

### Decisions

#### D1. What a caller of `FitRefusals.accepts` gives for a full edited line

**Decision:** Structure B. `FitRefusals` holds a public nested record
`LineFullAlert(String titleKey, LocalizedMessage message)`.
`accepts(EditFitGate.Verdict verdict, @Nullable Component parent, LineFullAlert editedLineFull)`
shows it on `parent` with `OptionDialogs.showErrorMessage` for `EDITED_LINE_FULL`. The static factory
`FitRefusals.elementDoesNotFitAlert(ElementType.Kind)` gives `ALERT_TITLE_INSERT_ERROR` with
`elementDoesNotFit(kind)`. `tellElementDoesNotFit` is deleted, and `elementDoesNotFit(kind)` stays.
In `SelectionActionApplier`, `refuse` becomes a function that returns the `LineFullAlert` for the
toggle (C3), and its result is passed to `accepts`: `Toggle.APPLY` gives
`elementDoesNotFitAlert` of the kind of the first stand-in, and `Toggle.REMOVE` gives
`LineFullAlert(ALERT_TITLE_LINE_TOO_FULL, ERROR_LINE_FULL_REMOVAL)`.

`FitRefusals.accepts(verdict, parent, Runnable tellEditedLineFull)` (`ui/FitRefusals.java:56-69`)
shows the alert for `OTHER_LINE_FULL` itself, and runs the caller's callback for
`EDITED_LINE_FULL`. Each of its four callers passes a callback that does one thing: it shows an
error alert with a title key and a message, on the same parent that it gave to `accepts`.

| Caller | Parent | Title key | Message |
|---|---|---|---|
| `ui/component/score/PreviewElementInserter.java:316-318` | `null` | `ALERT_TITLE_INSERT_ERROR` | `elementDoesNotFit(kind)` |
| `ui/selection/SelectionActionApplier.java:95`, `:111-122`, insertion | `score` | `ALERT_TITLE_INSERT_ERROR` | `elementDoesNotFit(kind)` |
| the same, removal | `score` | `ALERT_TITLE_LINE_TOO_FULL` | `ERROR_LINE_FULL_REMOVAL` |
| `ui/component/ScoreViewController.java:845-848` | `null` | `ALERT_TITLE_INSERT_ERROR` | `ERROR_LINE_FULL_PASTE` |
| `ui/component/LyricEditor.java:815-816` | `null` | `ALERT_TITLE_LINE_TOO_FULL` | `ERROR_LINE_FULL_LYRIC` |

So what varies between the callers is a title and a message, and the parameter is a `Runnable`.

- **Structure A — the callback stays.** `accepts` keeps its signature, and
  `tellElementDoesNotFit(parent, kind)` stays as the callback that two callers share.
  - Pro: no caller changes.
  - Con: `accepts` takes `parent` and does not use it for `EDITED_LINE_FULL`, so each caller
    states the parent twice, and the two can differ: `SelectionActionApplier.java:95` gives
    `score` to `accepts`, and `:113-117` gives it again inside `refuse`.
  - Con: nothing makes the callback show an alert. A caller that passes `() -> {}` refuses the
    edit and tells the user nothing, and `accepts` still answers false.
- **Structure B — the caller gives the alert as a value.** A record in `FitRefusals`, for example
  `LineFullAlert(String titleKey, LocalizedMessage message)`, replaces the `Runnable`:
  `accepts(Verdict verdict, @Nullable Component parent, LineFullAlert editedLineFull)`.
  `accepts` shows it on `parent` for `EDITED_LINE_FULL`. `tellElementDoesNotFit` is deleted, and a
  factory `FitRefusals.elementDoesNotFitAlert(ElementType.Kind)` gives the pair of
  `ALERT_TITLE_INSERT_ERROR` and `elementDoesNotFit(kind)` that `PreviewElementInserter` and
  `SelectionActionApplier` share. `elementDoesNotFit(kind)` stays, because
  `ui/dialog/KeyChangeDialogController.java:119` uses the message under another title.
  - Pro: every refusal shows an alert, on one parent, and `accepts` can promise it.
  - Con: the record has the same components as `ui/dialog/ValidationFailure`
    (`ValidationFailure(String titleKey, LocalizedMessage message)`), whose Javadoc makes it the
    reason a `DialogController` refused the values of a dialog. Two records then hold a title key
    and a message.
- **Structure C — as B, with `ValidationFailure` as the value.** No new record.
  - Con: `ValidationFailure` is in `ui/dialog` and its Javadoc states that the presenting dialog
    decides whether and where the user is told. `FitRefusals` in `ui` would import from
    `ui/dialog` for a refusal that no dialog presents, and three callers outside any dialog would
    build a value named for a dialog's validation.

I lean to B, because A's two cons are states that the signature allows and B's con is a second
record of two components with a different meaning. I am not certain that the second record is
not the same concept as `ValidationFailure`.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

#### C1. `SelectionActionApplier.apply` does not clear the selection caches and the reflection guard

**The structure.** Delete the follow-up at `ui/selection/SelectionActionApplier.java:104-107`, so
that the bracket holds only `plan.mutation().run()`. `ActionReflector.invalidateReflectionGuard`
(`ui/selection/ActionReflector.java:247-249`) then has one caller, the handler
`songDidChangeInvalidateReflectionGuard` (`:251-254`): delete the method, and the handler holds
`lastReflectedElementRange = null`. `SelectionCoordinator.invalidateSelectionCaches`
(`ui/selection/SelectionCoordinator.java:513`) then has one caller, `revalidate` (`:301`): make
it private, and delete its Javadoc, which tells a caller that edits the selected elements to call
it. `plans/design-pass-register/carry-forward.md:332` names the method and its line: correct that
entry in the same change.

**The evidence.**

- A follow-up of `Song.whenAccepted` runs after the outermost bracket closes and before the
  notification of the edit: `dom/EditSession.java`, `deliver` runs `edit.followUps` and then
  posts `SongWasEditedNotification`, and no statement between the two reads the selection or the
  actions. `SongWasEditedNotification` extends `SongDidChangeNotification`
  (`jet_brains_type_hierarchy`, `super`).
- The first handler of that notification is `ScoreViewController.songDidChange`, at
  `SELECTION_REVALIDATION_PRIORITY`, which is `HandlerPriority.ABOVE_HIGH`
  (`ui/component/ScoreViewController.java:116`). Its first statement is
  `selectionCoordinator.revalidate(message)`, whose first statement is
  `invalidateSelectionCaches()`. `ide_find_references` on `HandlerPriority#ABOVE_HIGH`, production
  scope, answers that one use.
- `ActionReflector.songDidChangeInvalidateReflectionGuard` runs at `HIGH`, and the one handler that
  reflects for a song change, `songDidChangeReflectSelection`, runs at `LOW`.
  `ide_find_references` on `ActionReflector#lastReflectedElementRange` answers six uses, all in
  `ActionReflector`: the two handlers of the selection notification, the guard method and
  `triggerReflection`.
- `revalidate` can post a `MusicSelectionDidChangeNotification` before the `HIGH` handler clears
  the guard, and only when the selection changed. The guard holds the range of the selection that
  was reflected last, so a changed selection does not equal it, and the `LOW` handler reflects
  again after the guard is cleared.
- When the plan's mutation records no change, `deliver` posts no notification, and the song holds
  what the caches were computed from.
- `ide_find_references` on `SelectionCoordinator#invalidateSelectionCaches()` answers two calls:
  `SelectionCoordinator.java:301` and `SelectionActionApplier.java:105`.
  `ide_find_references` on `ScoreView#getActionReflector()` answers one call of
  `invalidateReflectionGuard`, at `SelectionActionApplier.java:106`.

#### C2. `ActionReflector` is a process listener, and not a `Disposable`

**The structure.** `ActionReflector` no longer implements `Disposable`. Delete `dispose()`
(`ui/selection/ActionReflector.java:93-97`) and the field `subscription` (`:85`, `:90`). The
constructor ends with `MessageSubscription.addProcessListener(this)`. It has no owner: `ScoreView`
constructs it and holds it in a final field (`ui/component/ScoreView.java:152`, `:181`), and
`GraceModeManager` holds the same instance (`ui/edit/GraceModeManager.java:75`), so it stays
reachable for the process.

**The evidence.**

- `ide_find_references` on `ActionReflector#dispose()` answers no use.
- `ScoreView` lives for the process: `ui/component/ScoreView.java:136-137` states it, and its
  constructor ends with `MessageSubscription.addProcessListener(this)` (`:227`).
- `lifecycle/Disposable.java:26-27`: a class that lives for the process does not implement
  `Disposable`.
- The process listeners that `ScoreView` constructs or holds register the same way:
  `ScoreViewController.java:140`, `LintCalloutController.java:75`, `EditModeManager.java:110`.

**The structure that this rules out.** Keep the field `subscription`, and drop only
`implements Disposable` and `dispose()`. Its con: the class then holds a `MessageSubscription`,
which is a registration "ended by disposing it" (`message/MessageSubscription.java:25`), that
nothing can dispose, and the bus holds the reflector weakly (`:27-29`), so a later holder that
drops the instance ends the reflection with no error.

#### C3. `SelectionActionApplier.Refusal` dissolves into `UIAction.Toggle`

**The structure.** Delete the enum `Refusal` (`ui/selection/SelectionActionApplier.java:49-52`) and
the component `Plan.refusal` (`:63`). `apply` already takes the `Toggle` (`:82`), and `refuse`
switches on it: `Toggle.APPLY` shows what `INSERTION` shows now, and `Toggle.REMOVE` what
`REMOVAL` shows.

**The evidence.** Both producers of a `Plan` derive the refusal from the toggle that `apply`
passes to them (`:84`):

- `ui/action/UIAction.java:203-205`, `ElementModifiable.plan`: `APPLY` gives `INSERTION`, and
  otherwise `REMOVAL`;
- `ui/action/UIAction.java:236-238` and `:259`, `ElementReplaceable.plan`: `REMOVE` gives no plan,
  and `APPLY` gives `INSERTION`.

`ide_find_references` on `SelectionActionApplier` answers these two constructions of a `Plan` and
no other.

**The structure that this rules out.** `Refusal` stays as the plan's own statement. Its con: a
`Plan` with `REMOVAL` for an `APPLY` toggle is representable, and `UIAction.java:203-205` is a
hand-written mapping between two enums of the same two values.

#### C4. `Plan.widensColumn` goes, and `apply` asks the action

**The structure.** Delete the component `Plan.widensColumn`
(`ui/selection/SelectionActionApplier.java:62`). `apply` tests `action.widensColumn()` at `:92`.

**The evidence.** `apply` holds the action (`:81`), and both producers copy the action's own
answer into the plan: `ui/action/UIAction.java:208` and `:258` pass `widensColumn()`, which is
`SelectionApplicable.widensColumn()` (`:174-176`, overridden at `:219-221`).

**The structure that this rules out.** The plan keeps the flag. Its con: a plan whose flag differs
from the answer of its action is representable, and each new implementation of `plan` must copy
the flag by hand at its construction of the `Plan`.

#### C5. `SelectionActionApplier.PendingChange` dissolves into a sorted map of stand-ins

**The structure.** Delete the record `PendingChange`
(`ui/selection/SelectionActionApplier.java:46-47`). With C3 and C4, the plan is
`Plan(SortedMap<Integer, StaffElement> standIns, Runnable mutation)`: each changed index of the
line, mapped to the detached element that stands in for it. `apply` passes `plan.standIns()` to
`ProjectedEdit.substituting`, and the private method `projectedEdit` (`:124-133`) is deleted.
`refuse` names the kind of the stand-in at the first key. `ElementModifiable.plan` collects into a
`TreeMap` in place of the list (`ui/action/UIAction.java:190-195`), and `ElementReplaceable.plan`
passes `newElements` and no longer builds the list (`:251-253`). Step 3 decides how the plan
holds the "at least one" rule and the copy.

**The evidence.**

- `ProjectedEdit.substituting(Line, SortedMap<Integer, ? extends StaffElement>)`
  (`dom/ProjectedEdit.java:124`) is the one reader of the indices, and `projectedEdit` builds its
  map from the list.
- `UIAction.java:240-253` builds a `TreeMap` of index to replacement, gives it to
  `ElementChange.Replacement`, and converts it to a list of `PendingChange`, which
  `SelectionActionApplier.java:126-130` converts back to a `TreeMap`.
- `ide_find_references` on `Plan#changes` answers three reads outside the constructor: `:93`
  (`projectedEdit`), `:114` (`getFirst()`), and the Javadoc `@param changes in index order`.

**The structure that this rules out.** The list of `PendingChange` stays. Its con: "in index
order" and distinct indices are a convention of the list (`:57`, `:124`) that a caller can break,
and a list with one index twice loses a stand-in at `:129` with no error. The sorted map carries
both.

#### C6. `ActionReflector.restoreActionStates` is private

**The structure.** `restoreActionStates()` (`ui/selection/ActionReflector.java:152`) becomes
private.

**The evidence.** `ide_find_references` on `ActionReflector#restoreActionStates()` answers one
call, at `ActionReflector.java:233`.

#### C7. `ActionReflector` stays one type

**Decision:** `ActionReflector` stays one type, for the reason that one rule spans the saved states
and the reflection.

**What stays.** The saved states of the actions (`savedActionStates`, `saveActionStates` and the
three restores) and the reflection (`Effect`, `triggerReflection`, `reflectRun`,
`reflectElement`) stay in one class. The concept is one: while something else decides what the
actions show, the user's choices are kept, and they come back afterwards. Both users go through
the whole of it. The selection saves, reflects and restores in the handlers (`:223-241`). Grace
mode saves (`ui/edit/GraceModeManager.java:479`), reflects the host note (`:630`) and restores
(`:653`).

**The structure that this rules out.** A type for the saved states, apart from the reflector. Its
con: one rule spans both halves (the states are saved before the actions are made to describe
something else, and restored after), and both users drive the whole of it: the handlers
(`ActionReflector.java:223-241`) and grace mode (`ui/edit/GraceModeManager.java:479`, `:630`,
`:653`). A separate type for the saved states gives `GraceModeManager` two objects to sequence, or
leaves the reflector with three restores that only pass through.

**What also stays.** The reflector holds the `ScoreView` for one query, `isInSelectMode()`
(`:361`). `ScoreView` is the type that answers it (`ui/component/ScoreView.java`,
`isInSelectMode`), and it constructs the reflector with itself.

#### C8. `FitRefusals` and `SelectionActionApplier` stay static holders

**What stays.** `FitRefusals` stays a class of static methods in `ui`, and `accepts` does not move
onto `EditFitGate.Verdict`. `SelectionActionApplier` stays a class with one static entry, `apply`,
and holds no state.

**The structures that this rules out.**

- `accepts` as a method of `EditFitGate.Verdict`: `Verdict` is in `layout`
  (`layout/EditFitGate.java`), and `accepts` shows a Swing alert through `OptionDialogs`, so
  `layout` would import `ui`.
- `apply` as a method of `UIAction.SelectionApplicable`: the interface is implemented by the
  actions, and `apply` shows alerts and opens the modification bracket, so each implementor would
  inherit an entry that `UIAction.applyToSelectionIfActive` (`ui/action/UIAction.java:706`) is the
  one caller of.
