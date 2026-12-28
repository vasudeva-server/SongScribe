# Findings — steps 2 and 3, Lint marks and Messages panel

No item creates, splits, dissolves or renames a type, so this document holds both steps.
Paths are relative to `src/main/java/songscribe/`.

## Class design

### Decisions

None.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

**C1. `LintCallout` owns the invariant that a showing callout has its popup on screen and its
focus listener on the window.** Step 3 gives the form, in U1.

- Today two fields in two types carry the one fact *a callout shows*: `LintCallout.popup`
  (`ui/component/score/LintCallout.java:42`) and `LintCalloutController.calloutWindow`
  (`ui/component/score/LintCalloutController.java:68`). Both are documented *null while none
  shows*.
- Only the order of the statements in `showCallout` (`LintCalloutController.java:109-124`) and
  `hideCallout` (`:127-136`) keeps them in agreement. `dismissCallout` reads the one through
  `isShowing()` (`:139`), and `hideCallout` reads the other (`:132`).
- Ruled out: the controller owns the invariant, and `LintCallout` dissolves into it. The
  controller then holds the popup, the window and the listener of a shown callout as fields that
  must agree, which is the present con in one class instead of two. A nested record for the three
  is `LintCallout` again.

**C2. `ReportPanel` stays one type. No Swing-free model of the report is split from it.**

- What it holds past the component is one field, `changeReport`
  (`ui/component/ReportPanel.java:127`). Every other value is derived on each update:
  `ReportRows.from` and `ReportStatus.from` (`:224`, `:228`).
- Ruled out: a model type that subscribes itself, holds the last `ChangeReport`, and publishes
  the rows, with the panel as its observer. A load must show or hide the panel after the rows
  of that load are in place (`ReportPanel.java:200-208`, one handler, in sequence). With a
  model, the model and the panel each handle `DocumentDidLoadNotification`, and the result
  depends on the order of the two handlers.

**C3. The three notifications stay events on the bus:
`LintMarkSelectionDidChangeNotification`, `LintCalloutWasDismissedNotification` and
`LintMarkWasHoveredNotification`.**

- Each states what happened in its poster and names no receiver: `ReportPanel.showSelectedMark`
  (`ui/component/ReportPanel.java:218`), `LintCalloutController.dismissCallout`
  (`ui/component/score/LintCalloutController.java:144`) and `LineComponent.lookUpPointer`
  (`ui/component/score/LineComponent.java:755`). *Posting* in `guides/conventions/messages.md`
  makes such a thing a message, and a request to one known receiver a method call.
- Ruled out: one shared property for *the selected lint mark*, which the panel sets and the
  controller clears, in place of the first two notifications. The selection already has a store,
  the selection model of `ReportPanel.list` (`ReportPanel.java:123`, read at `:217` and `:223`).
  The property is a second store of the same fact, and each side must copy it into the other in
  both directions.
- Ruled out: a direct call from `LineComponent` or `ReportPanel` to the controller. `ScoreView`
  does not hold the controller (`ui/component/ScoreView.java:200-201`), and none of the three
  posts is a request.

**C4. The hover tooltip and the callout get no common type.** What varies between them is who
owns the popup: Swing's `ToolTipManager` for the hover, `LintCallout` for the callout. The hover
tooltip has no object in this codebase. What the two share is already one rule each: the place,
in `LintToolTipPlacement.place`, and the text, in `LineComponent.lintToolTipText`. Both reach
them through `LineComponent.placeLintToolTip` (`ui/component/score/LineComponent.java:796-799`),
from `getToolTipLocation` (`:738`) and `revealLintMark` (`:793`).

**C5. `LintToolTipPlacement`, `Placed` and `Request` each stay.** `Request` is what the rule
reads, with no component in it, and `Placed` is the tooltip with its place. `Placed.toolTip()`
is read by `LintCallout.show` (`LintCallout.java:54`), and `Placed.locationInViewPx` by
`LineComponent.getToolTipLocation` (`LineComponent.java:738`; `ide_find_references` on
`LintToolTipPlacement.Placed#locationInViewPx(java.awt.Component)` answers that one usage).

**C6. The sealed hierarchy of `LintInputsDidChangeNotification` owns the invariant that every
change of a lint input gives the Messages panel new rows.** Step 3 gives the form, in U2.

- `jet_brains_type_hierarchy` on `LintInputsDidChangeNotification`, subtypes, answers four
  final leaves: `SongWasEditedNotification`, `EditWasReplayedNotification`,
  `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification`.
- `ReportPanel` has one handler for each leaf (`ReportPanel.java:182-209`), and nothing ties
  that set to the `permits` clauses.

**C7. Each of the two process listeners has one owner, and stays.**

- `LintCalloutController` is made once, in the constructor of `ScoreView`
  (`ui/component/ScoreView.java:201`). `ide_find_references` on the constructor of `ScoreView`,
  production scope, answers one usage, `ui/component/MainFrame.java:232`.
- `ReportPanel` is a field of `MainFrame` (`MainFrame.java:133`). `ide_find_references` on
  `ReportPanel`, production scope, answers that one construction.

**C8. No dead member.** `ide_find_references` on each of the seven types of the target, on
`ReportPanel#status()` and on `Placed#locationInViewPx` answers a production reader for each.
`status()` is read at `MainFrame.java:662`. The members that U1 leaves with no reader are
deleted there.

## Unrepresentable states and placement

**The proposal retires five runtime checks and introduces no type.** Two `@Nullable` fields and
their two guards go in U1, and one dead guard goes in U4. U1 adds one `@Nullable` field, which is
honestly partial, with one branch on it in `hideCallout`.

### Decisions

None.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

**U1. A `LintCallout` is one callout that shows. An instance exists from the moment its popup
is on screen until `hide()`.** This is the form of C1.

**Decision:** the structure below. `hideCallout` reads `callout` into a local, and only when it is
non-null sets the field to `null` and calls `hide()`. This branch stays, on the one field, in
place of the two guards that are deleted.

- `LintCallout` holds three final fields: the `Popup`, the `Window`, and the
  `WindowFocusListener` that it added to that window. Its constructor is private.
- `static LintCallout show(ScoreView scoreView, LintMark mark, Runnable onWindowLostFocus)`
  finds the line component and the window, reveals the mark, shows the popup, adds the listener,
  and returns the instance. The listener runs `onWindowLostFocus`.
- `void hide()` removes the listener and hides the popup. It has no guard.
- `LintCalloutController` holds `private @Nullable LintCallout callout = null`, which is `null`
  while no callout shows. `showCallout` hides the present one and the hover tooltip, then
  assigns `LintCallout.show(scoreView, mark, this::dismissCallout)`. `hideCallout` does nothing
  to a `null` field, and otherwise sets the field to `null` before it calls `hide()`.
  `dismissCallout` returns when the field is `null`.
- The field is assigned after `show` returns, so the viewport listener that the scroll inside
  `show` reaches (`LintCalloutController.java:74`) finds no callout and posts nothing, as today
  (`:119-121`).
- Deleted: `LintCallout.popup` as `@Nullable` (`LintCallout.java:42`) with the guard in `hide`
  (`:63-65`), `LintCallout.isShowing` (`:71`), `LintCallout.scoreView` (`:39`),
  `LintCalloutController.calloutWindow` (`LintCalloutController.java:68`) with the guard in
  `hideCallout` (`:132`), `LintCalloutController.windowListener` (`:60-65`), and the first of the
  two hides that `showCallout` makes today (`:116`, then `LintCallout.java:49`).
- Ruled out: the present form, a reusable holder with a nullable popup. Its con is the one C1
  states.

**U2. `ReportPanel` handles `LintInputsDidChangeNotification` once, with a `switch` over its
leaves that has no default.** This is the form of C6.

- One handler, `lintInputsDidChange(LintInputsDidChangeNotification)`, replaces `songWasEdited`,
  `editWasReplayed`, `activeScriptDidChange` and `documentDidLoad`
  (`ReportPanel.java:182-209`).
- `showRows` takes the `ChangeReport` to show and stores it. The cases: an edit shows
  `edit.getReport()`; a replay shows `ChangeReport.EMPTY`; a change of the script shows the
  stored report again; a load shows `load.getReport()`, then shows or hides the panel by the
  status.
- The `switch` names the four leaves, never the sealed abstract `SongDidChangeNotification`,
  which permits `SongWasEditedNotification` and `EditWasReplayedNotification`
  (`message/notification/SongDidChangeNotification.java:30-31`). A new leaf under either sealed
  type then does not compile until the panel handles it.
- `Handlers` in `guides/conventions/messages.md` asks for one handler of the supertype where
  messages share a reaction. `LintCalloutController.lintInputsDidChange`
  (`LintCalloutController.java:100`) is that form.
- Ruled out: the four handlers. A new leaf compiles with no handler in the panel, and the panel
  lists the lint rows of before that change until the next edit.

**U3. `arrange` moves onto `LintToolTipPlacement.Request`, as an instance method with no
parameter.**

- `arrange(Request)` (`ui/component/score/LintToolTipPlacement.java:99-110`) reads only the
  three components of its one argument. *Placement* in `~/.claude/guides/design.md` puts an
  operation whose contract is a function of one type's value on that type.
- `Request` owns the three values that the rule reads, so it owns the rule. The callers are
  `LintToolTipPlacement.place` (`:78`) and `LintToolTipPlacementTest` (`:120`).
- `place` stays static on `LintToolTipPlacement`: it reads a component, an item and a text, and
  no value of one type. `Placed.locationInViewPx` stays on `Placed`.
- Ruled out: `arrange` stays a static method that takes its own type's nested record. It has no
  con past that rule.

**U4. The guard `toolTipManager.isEnabled()` in `hideHoverToolTip`
(`LintCalloutController.java:155`) is dead, and is deleted.** The two `setEnabled` calls stay.
`ide_search_text` for `ToolTipManager`, context code, under `src/main/java`, answers seven
matches in three files. The only calls of `setEnabled` among them are the two in this method
(`:156-157`), which leave the manager enabled.

**U5. `LintMarkSelectionDidChangeNotification.mark` stays `@Nullable`**
(`message/notification/LintMarkSelectionDidChangeNotification.java:33`, `:36`, `:41`), with the
branch on it in `LintCalloutController.lintMarkSelectionDidChange`
(`LintCalloutController.java:82`). It is honestly partial: the selection can hold a change row
or no row, and `ReportPanel.showSelectedMark` (`ReportPanel.java:217`) posts `null` for both.

**U6. The parameter of `WrappingText.setText` stays `@Nullable`** (`ReportPanel.java:270`). The
method overrides `JTextComponent.setText`, whose contract takes `null` as no text, and
`CellRenderer` passes the `null` of `ReportRow.location()` (`:424`).

**U7. The throw for a score view in no window stays** (`LintCalloutController.java:112-114`),
and moves into `LintCallout.show` with U1. `SwingUtilities.getWindowAncestor` answers `null` for
a component in no window, and *Reacting to null* in `guides/conventions/null-handling.md` asks
for `RuntimeError.exit` on an impossible state. No type can make the answer total, because the
score view is added to its window after it is built.

**U8. These branches stay, because a caller produces each value:**

- `dismissCallout` returns when no callout shows (`LintCalloutController.java:139`). A hover, a
  scroll and a zoom each reach it with none.
- `hideCallout` does nothing when `callout` is `null`, as U1 states. A first callout reaches it
  from `showCallout`, and a `null` mark with no callout reaches it from
  `lintMarkSelectionDidChange` (`LintCalloutController.java:82-83`): `ReportPanel.showSelectedMark`
  posts `null` for a change row and for a cleared selection (`ReportPanel.java:217-218`),
  including the clear that `lintCalloutWasDismissed` makes (`:212`).
- `!e.getValueIsAdjusting()` (`ReportPanel.java:136`). A drag in the list posts adjusting
  events.
- `index >= 0` in `showRows` (`:235`). An edit that removes the selected change reaches it, as
  the record states.
- `width != lastWidth` in `ReportList` (`:314`). A resize of the height alone reaches it.
- `Math.max(0, …)` for the text width in `CellRenderer` (`:449`). The list measures a cell
  before it has a width.
