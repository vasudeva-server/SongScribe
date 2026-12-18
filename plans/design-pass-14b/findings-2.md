# Design Pass 14b — Step 2 findings: class design

Paths with no directory are under `src/main/java/songscribe/message/notification/`. Other paths
are under `src/main/java/songscribe/` unless they start with `src/test/`. Each query is
`ide_find_references` on the named symbol, over project files.

## Decisions

### D1. Which type holds the song of a lint-inputs notification

`LintInputsDidChangeNotification` holds the song (`LintInputsDidChangeNotification.java:33`) and
every subtype passes one up. `LintInputsDidChangeNotification#getSong()` has two references:
`ui/component/ScoreViewController.java:581`, on a `SongDidChangeNotification`, and
`src/test/java/songscribe/ui/component/ReportPanelStatusTest.java:60`, on a
`SongWasEditedNotification`. The three handlers of the root type read nothing from the message
(`ui/component/ScoreView.java:953-955`, `ui/action/UIAction.java:749-751`,
`ui/component/score/LintCalloutController.java:103-105`), and no handler of
`DocumentDidLoadNotification` or `ActiveScriptDidChangeNotification` calls `getSong()`.

- **A. The song stays on `LintInputsDidChangeNotification`.**
  - Pro: the root type says whose lint inputs changed, which is what
    `guides/subsystems/lint.md:24` has it announce, and each of the three subtypes is an event of
    one song.
  - Con: `ui/component/ScoreView.java:711` and `:786` pass a song that nothing reads, so the song
    of a `DocumentDidLoadNotification` or an `ActiveScriptDidChangeNotification` is state with no
    reader.
- **B. The song moves to `SongDidChangeNotification`.** `LintInputsDidChangeNotification` holds
  nothing, and the constructors of `DocumentDidLoadNotification` and
  `ActiveScriptDidChangeNotification` lose the parameter.
  - Pro: every piece of state has a reader.
  - Con: `DocumentDidLoadNotification` announces that a document is installed
    (`DocumentDidLoadNotification.java:27-28`) and no longer says which song it holds, so its seven
    handlers (`ui/edit/EditModeManager.java:339`, `ui/component/ReportPanel.java:204`,
    `ui/component/ScoreViewController.java:442`, `ui/action/UndoRedoAction.java:64`,
    `ui/action/Actions.java:408`, `ui/component/MainFrame.java:882`,
    `ui/component/TupletPopupButton.java:84`) can reach the new song only through the view.

**Decision:** B. The song moves to `SongDidChangeNotification`, which posts it with its own
mutations (`dom/EditSession.java:208`, `:213`), so its one reader
(`ui/component/ScoreViewController.java:581`) pairs the two without a match that nothing enforces.
`LintInputsDidChangeNotification` holds nothing, and the constructors of
`DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` lose the parameter. B's con
breaks nothing: none of the seven handlers reads the song. The root's "EDT only, as the song is"
(`LintInputsDidChangeNotification.java:29`) goes with the song.

### D2. Which type owns "the mutations of one change are not empty"

`SongDidChangeNotification` promises its subscribers a list that is not empty
(`SongDidChangeNotification.java:35-36`) and holds a bare `List<Mutation>` (`:42`). The rule is a
`@param` clause on three constructors (`SongDidChangeNotification.java:50`,
`EditWasReplayedNotification.java:33`, and `SongWasEditedNotification.java:41-42` through
`edit.mutations()`). The one production poster cannot build an empty list: `dom/EditSession.java:191`
and `:200-202` return before `:205`. `DeliveredEdit` holds the same list with no such promise
(`dom/DeliveredEdit.java:36`, `:46`). `touchesLine` (`SongDidChangeNotification.java:91-99`) and
`hasMutationOf` (`:101-109`) read only the list.

- **A. `SongDidChangeNotification` owns the rule, and the list stays a `List<Mutation>`.**
  - Pro: no check is added that only a caller outside production can fail. Under *Guards* in
    `~/.claude/guides/design.md`, a guard that no caller can reach does not go in.
  - Con: the public constructors `SongWasEditedNotification.java:41` and
    `EditWasReplayedNotification.java:35` still accept an empty list, so the promise at
    `SongDidChangeNotification.java:35-36` rests on `dom/EditSession.java:200-202` and nothing in
    the type shows it.
- **B. A batch type in `songscribe.message.mutation` owns the rule.** `EditSession.deliver` builds
  it at `dom/EditSession.java:205`; `DeliveredEdit`, `SongDidChangeNotification` and
  `EditWasReplayedNotification` take it in place of the list; the queries that read only the list
  have one owner.
  - Pro: a notification with no mutation cannot be built, by a test or by a later poster, and the
    `@param` clauses go.
  - Con: the type's factory must reject an empty list at runtime, and its one production caller
    (`dom/EditSession.java:205`) has already returned for an empty batch (`:200-202`), so the
    check moves into a branch that production cannot reach instead of being retired.

**Decision:** B's owner, with no runtime rejection. A batch type in `songscribe.message.mutation`
holds a mutation list that is not empty and does not change. Its one factory is a partial
conversion that answers `@Nullable` for an empty list and the batch otherwise; it replaces the
emptiness test at `dom/EditSession.java:191`, and `:194` and `:200` branch on its result. No guard
is added and nothing throws. `DeliveredEdit`, `SongDidChangeNotification` and
`EditWasReplayedNotification` take the batch; `touchesLine` and `hasMutationOf` move onto it. The
`@param` clauses at `SongDidChangeNotification.java:50`, `EditWasReplayedNotification.java:33` and
`DeliveredEdit.java:39` go, and the first-mutation promise at `SongDidChangeNotification.java:35-36`
moves to the batch type.

## Confirmations

**Decision:** confirmed as written, except C3, which carries its own line.

### C1. Dead member: `SongDidChangeNotification.getLine()` and its cache are deleted

- **Structure.** Delete `getLine()` (`SongDidChangeNotification.java:66-89`), `lineIsCached` and
  `cachedLine` with their comment (`:44-47`), and the class Javadoc sentence about the cache
  (`:38`). The comment at `ui/selection/ActionReflector.java:236-240` names `getLine()` as the
  alternative it avoids, and is rewritten to state only why the handler asks for the selected line.
  `touchesLine` is then the one member that reads a line-scoped mutation, through
  `LineScopedMutation.line()`.
- **Evidence.** `SongDidChangeNotification#getLine()` → two references: the Javadoc link at
  `SongDidChangeNotification.java:38` and `plans/design-pass-14b/record.md:82`. No production or
  test caller.
- **Rules out.** Computing the line once in the constructor keeps a member with no caller, and a
  `@Nullable` result that stands for two cases, no line-scoped mutation and several lines.

### C2. `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` become `final`

- **Structure.** Both are declared `final` (`DocumentDidLoadNotification.java:30`,
  `ActiveScriptDidChangeNotification.java:28`), as `SongWasEditedNotification`,
  `EditWasReplayedNotification` and `EditWasRefusedNotification` are.
- **Evidence.** `DocumentDidLoadNotification` → 20 references, none an `extends` clause.
  `ActiveScriptDidChangeNotification` → 8 references, none an `extends` clause.
- **Rules out.** Left open, a subclass reaches every handler of the parent type, and no handler
  subscribes below these two.

### C3. The hierarchy stays: what varies is the set of handlers at each level

**Decision:** confirmed. `SongDidChangeNotification` has eight production handlers:
`TrillAction:93`, `PreviewElementManager:163`, `ActionReflector:229`, `EditModeManager:328`,
`ScoreViewController:468`, `TupletAction:108`, `TupletPopupButton:79`, `SelectionCoordinator:592`.
`SelectionCoordinator.java:338` is not a handler; `ScoreViewController.java:474` calls it.

- **Structure.** `LintInputsDidChangeNotification` (abstract) → `SongDidChangeNotification`
  (abstract) → `SongWasEditedNotification`, `EditWasReplayedNotification`; and
  `LintInputsDidChangeNotification` → `DocumentDidLoadNotification`,
  `ActiveScriptDidChangeNotification`. No level is merged or added.
- **Evidence.** Each level has a handler of its own. Root: `ui/component/ScoreView.java:953`,
  `ui/action/UIAction.java:749`, `ui/component/score/LintCalloutController.java:103`.
  `SongDidChangeNotification`: nine production handlers, among them
  `ui/component/ScoreViewController.java:468` and `ui/selection/SelectionCoordinator.java:338`.
  `SongWasEditedNotification`: `undo/UndoHistory.java:146`, `ui/component/ReportPanel.java:187`.
  `EditWasReplayedNotification`: `ui/component/ReportPanel.java:193`. The two leaves differ in
  state: only a kept edit has a `DeliveredEdit`, a `ChangeReport` and a label
  (`dom/EditSession.java:207-213`).
- **Rules out.** One concrete `SongDidChangeNotification` with a kind and nullable `edit` and
  `report` lets `undo/UndoHistory.java:147` receive a replay and read an edit that is not there.

### C4. Not abstracted: `EditWasRefusedNotification` stays a direct `Message` with no state

- **Structure.** It keeps `extends Message` (`EditWasRefusedNotification.java:29`), joins no
  supertype with `SongWasEditedNotification` and `EditWasReplayedNotification`, and carries no
  reason.
- **Evidence.** `EditWasRefusedNotification` → one production handler,
  `ui/component/ScoreViewController.java:667`, which reads nothing from the message. No handler
  takes a type that covers the three outcomes. `dom/EditOutcome.java:29-33` gives `REFUSED` one
  cause, a speed out of range, so there is nothing for a reason to select.
- **Rules out.** Under `LintInputsDidChangeNotification`, a refusal runs the three root handlers
  for a song that is as it was, and `ui/component/score/LintCalloutController.java:103-105` then
  hides an open callout on a refused edit. An interface over the three outcomes has no subscriber,
  and `dom/EditOutcome` already is the type of that set.

### C5. Not abstracted: `EditWasReplayedNotification` does not say undo or redo

- **Structure.** One type for both directions, with no direction value.
- **Evidence.** `EditWasReplayedNotification` → one production handler,
  `ui/component/ReportPanel.java:193-196`, which does the same for both. The one poster is
  `dom/EditSession.java:208`.
- **Rules out.** A direction enum or two subtypes is state with no reader.

### C6. Stays: `@Nullable` `SongWasEditedNotification.opName`

- **Structure.** `opName` (`SongWasEditedNotification.java:36`, `:57`) stays nullable.
- **Evidence.** It is honestly partial: a bracket may be opened with no label
  (`dom/EditSession.java:213` passes `edit.label`), and `undo/UndoHistory.java:168-176` owns what
  a missing label becomes. `SongWasEditedNotification#getOpName()` → one reference,
  `undo/UndoHistory.java:169`.
- **Rules out.** A total label on the notification moves the fallback of
  `undo/UndoHistory.java:175`, which reads `pendingOpName`, state of `UndoHistory`, into the song.

### C7. Stays: `ActiveScriptDidChangeNotification`, which nothing reachable posts

- **Structure.** The type stays, with its handler at `ui/component/ReportPanel.java:199`.
- **Evidence.** `ActiveScriptDidChangeNotification` → one poster, `ui/component/ScoreView.java:711`,
  in `ScoreView.setActiveScript`. `plans/design-pass-register.md:366-368` records that this method
  has no caller, that it is not dead because a control that changes the script is planned, and
  that pass 25 owns it.

### C8. No other dead member

- **Evidence.** Each remaining public member has a production caller:
  `LintInputsDidChangeNotification#getSong()` → `ui/component/ScoreViewController.java:581`;
  `SongDidChangeNotification#getMutations()` → eight production callers outside the type, among
  them `undo/UndoHistory.java:175`; `#touchesLine(Line)` → `ui/selection/ActionReflector.java:241`;
  `#hasMutationOf(Class)` → `ui/component/ScoreViewController.java:481`, `:495`;
  `SongWasEditedNotification#getEdit()` → `undo/UndoHistory.java:147`; `#getReport()` →
  `ui/component/ReportPanel.java:188`; `DocumentDidLoadNotification#getReport()` →
  `ui/component/ReportPanel.java:205`.
