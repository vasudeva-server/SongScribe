# Dialogs

Rules for a `BaseDialog` or `StandardDialog` and for the `DialogController` behind it.

## Rules

- Give a dialog's constructor only `MainFrame`, a `DialogOps` and presentation constants, and name no `Song`, `Line`, `StaffElement`, `ScoreView` or controller in a dialog field, because a dialog is a widget shell over `I` to `O` with no collaborator it can query.
- Import `songscribe.dom` knowledge (enums, value types, constants, pure functions) into a dialog freely, and never the document's state.
- Put unit tests on the controller, not on a dialog's populate, gather and ops wiring; that wiring
  is proved by e2e tests of its behaviors (see [E2E Test Guide](./testing-e2e.md)).
- Give every control that a test drives a component name, because an e2e test finds a control by
  its name.
- Name a control with a public `String` constant on its dialog class whose value is lower-case
  words joined by hyphens, such as `key-combo`, and unique within that dialog only.
- Have whoever opens the dialog construct the controller and pass `controller.ops()`.
- Take a dialog's input from `read` on each opening, never at construction; a dialog that seems to need no input is smuggling it in through the constructor.
- Take all spacing from FlatLaf props and the framework's spacer struts; never write a pixel gap in a dialog. See [flatlaf-props](flatlaf-props.md).
- Build an action that opens a `BaseDialog` with `DialogOpenAction`, or put `UIAction.Flag.OPENS_DIALOG` in its `AvailabilityRules`, because the flag is what disables the action while another dialog is visible.
- State a rule on one control's own value, which the user can break while typing and whose breach the user can see in the control, such as an empty field, as `requireValid` and not in `validate`, because OK is then unavailable the moment the rule breaks.
- Give a number field that has a limit an `EntryRule`, not a `requireValid`, because its alert names the limit, which a dimmed OK does not show.
- Put in `validate` only a rule on the gathered values as a whole, such as one spanning tabs or needing the document to answer.
- Do not disable OK because nothing changed; override `wouldChange` so that OK closes and writes nothing, because "commit" and "dismiss" would otherwise be two questions for one button.
- Have `wouldChange` state only the comparison, never the skip and never the order, and put the comparison in the controller, because whether two values say the same thing is a question about the document's types.
- Extend `SingleValueController` for a dialog that edits one value that always exists, because it holds the comparison, and a controller that forgets the comparison adds an undo step for an OK on an untouched dialog.
- Ask a question that does an action or cancels it (`OptionDialogs.Choice.actionOrCancel`) from `commit` before its modification bracket opens, never inside it, and make a cancelled answer a no-op; the dialog still closes as for an ordinary OK.
- Leave repainting to the `SongDidChangeNotification` of the modification bracket that the commit opens. See [undo](../subsystems/undo.md).

### Tabs

- Apply constraints through the tab's own `add`, never a `GridBagConstraints`.
- Add a component that can be higher than the screen with the tab's `addYielding`, one for each tab, because the window is never higher than the screen and every other control keeps its height.
- Reach the dialog from a tab only through `bindings()`, `getMainFrame()` for parenting, the re-pack, and, in a `StandardDialog.ValidatingTab`, `requireValid`; a tab does not hold its dialog.
- Set enablement that depends on the song once in `populate`, and put enablement that must follow main-window state in the dialog's bindings.
- Hand a tab the same named function the controller's `validate` calls, as a function reference, when a live-typed check must match it, and express the check as a binding on `bindings()`.
- Give a field that must never be left blank a `NonBlankTextField` or `NonBlankTextArea` in addition to the `requireValid` condition, because the condition speaks while the user types and the guard once they move on.
- Give a dialog its own typed entry point over the protected `showTab`, with one exhaustive switch that maps each section to a tab and a field, as `SongSettingsDialog.show(Section)` does.
