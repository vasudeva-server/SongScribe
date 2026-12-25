# Findings — step 3, unrepresentable states and placement — pass 26c

Paths are under `src/main/java/songscribe/`. A query is `ide_find_references` over the
project.

**Guards retired: 5** — `Objects.checkIndex` (C3), the two `HeadlessException` catches
(C6), the HTML arm of `padMessageLabels` (C11), and the `@Nullable` of `Output.consent()`
(C9).

**Types introduced to carry an invariant: 2** — `DefaultButton` (C3) and the private
`Alert` (C7).

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `Choice` keeps a generic answer, one answer for each button

`Choice<A>`, `Button<A>` and the record `ActionOrCancel` stand (`ui/OptionDialogs.java:239-293`).
Four callers answer a `Boolean`, `StartingMarkPrompt` an `Optional<StartingMark.Answer>`
and `MainFrame.showSaveDialog` its private enum, so `A` is what each caller switches on.
`Optional.empty()` for Cancel stays in `StartingMarkPrompt` (`ui/component/StartingMarkPrompt.java:59`):
it is an honest absence, and `StartingMark.Answer` holds only what `apply` can do.
`ActionOrCancel.suppressedAnswer` stays a `boolean`, because it is the answer itself and
selects no mode.

### C2. `Choice` holds Cancel apart from the actions

`Choice` states its actions and one `cancelAnswer`, and appends the Cancel button itself.
`dismissedAnswer` and the Cancel entry of each button list are deleted, so no question can
lack Cancel, or answer a closed window differently from Cancel. All six questions have a
Cancel button, and each gives the same value to it and to a dismissed window:
`ui/component/StartingMarkPrompt.java:67-73`, `ui/component/SplitWordPrompt.java:69-74`,
`ui/component/ScoreViewController.java:792-798`, `ui/component/MainFrame.java:825-832`, and
`ui/OptionDialogs.java:264-277` for the two callers of `actionOrCancel`. Keeping
`dismissedAnswer` beside a listed Cancel leaves two values that nothing holds equal.
`suppressedAnswer` stays a separate component: `Output` suppresses to "go on".

Where the appended button stands on screen follows the answer to Q1.

### C3. The default button is the first action or Cancel

The actions are `Button<A> firstAction` and `List<Button<A>> otherActions`, and
`int defaultButton` becomes an enum `DefaultButton { FIRST_ACTION, CANCEL }`. The list
cannot be empty and no index exists, so `Objects.checkIndex` (`ui/OptionDialogs.java:254`)
is deleted. Today five questions default to their first action and `StartingMarkPrompt`
to Cancel (`ui/component/StartingMarkPrompt.java:72`); no default changes.

Ruled out: the default named by its answer value, which needs a runtime check that some
button gives that value.

### C4. The split-word and paste questions use `Choice.actionOrCancel`

`SplitWordPrompt.confirm` (`ui/component/SplitWordPrompt.java:62-77`) and
`ScoreViewController.confirmRemoveLeadingBreathMark` (`ui/component/ScoreViewController.java:786-801`)
build by hand what the factory builds: one action as the default, Cancel, `false` for
Cancel, a dismissed window and a suppressed dialog. Both call the factory. The order of
their two buttons follows the answer to Q1.

### C5. `Button` takes a string key, and its answer is found by the button object

`Button` holds `labelKey`, and the dialog resolves it. Each of the call sites today calls
`Strings.get(...)` itself to fill `label` (the files of C2), while the title and
`ActionOrCancel.actionKey` are keys. No caller has a label that is not a key. The second
exception in the class Javadoc (`ui/OptionDialogs.java:52`) goes.

`showChoiceDialog` finds the pressed button by equal label text (`:129-133`), so two
buttons with one label would both give the first answer, and no type holds the labels
distinct. The pane gets one option object for each button, whose text is the resolved
label, and the pressed value is matched to that object by identity.

### C6. Dead: both `catch (HeadlessException e)` blocks

`ui/OptionDialogs.java:136-139` and `:163-165`. Each `try` is reached only past
`isSuppressed()` (`:111`, `:152`), which answers `true` whenever
`GraphicsEnvironment.isHeadless()` does (`:236`), and a headless environment is the one
condition on which `JOptionPane.createDialog` throws it. Delete both blocks and the
import.

### C7. The logger and the beep belong to the kind of alert

**Decision:** as stated below. The log call and the beep are two separate members of `Alert`:
the log call runs before the `isSuppressed()` return and the beep after it
(`ui/OptionDialogs.java:150-158`). Whether to beep is a field of the constant, not a
parameter of any method.

A private enum `Alert { INFORMATION, WARNING, ERROR }` holds the pane's icon value, the
log call and whether to beep, and `showMessageDialog` takes it in place of `messageType`,
`logger` and `boolean beep` (`ui/OptionDialogs.java:142-149`). The four callers
(`:78-100`) pass three fixed triples. The public `MessageType` becomes the icon of a
choice dialog alone, `{ QUESTION, WARNING }`: its query shows that `INFORMATION` and
`ERROR` are read only inside `OptionDialogs`, and the choice callers pass only the other
two.

Ruled out: the log call and the beep on `MessageType`, where `QUESTION` would hold both
and nothing would read them.

### C8. One spelling for a message with no argument

Delete the constructor `LocalizedMessage(String)` (`ui/LocalizedMessage.java:48-54`). Each
of its callers, in production and in `KeyChangeDialogControllerTest`, writes
`LocalizedMessage.of(key)`, which builds the same value. Query
`songscribe.ui.LocalizedMessage#LocalizedMessage(String)` lists them.

Ruled out: deleting `of` for the no-argument case only, which its varargs cannot express
without a second overload.

### C9. Each `Output` constant says how it treats a song with findings

**Decision:** `confirm` returns `true` for an empty report and otherwise calls a method on
the constant. Its body in the enum refuses with the warning and returns `false`, and `SAVE`
overrides it to ask. `Consent`, `consent()` and its `@Nullable` are deleted. The strings are:

- `alert.output.with.errors = This song has errors. You will not be able to {0} it until they are fixed.`,
  with no `{1}`;
- `alert.output.save.anyway = {0} Save anyway?`.

One private method of `Output` with no parameter builds the warning,
`LocalizedMessage.of(Strings.ALERT_OUTPUT_WITH_ERRORS, LocalizedMessage.of(blockedOutputKey))`.
The refusal shows it. `SAVE`'s override asks with
`LocalizedMessage.of(Strings.ALERT_OUTPUT_SAVE_ANYWAY, <that warning>)` and
`Strings.BUTTON_SAVE`, through `Choice.actionOrCancel`, with the suppressed answer `true`.
The text on screen does not change.

Evidence: null selects the refusal (`ui/Output.java:96-103`), the `""` passed for `{1}` is a
sentinel for "no question" (`:100`), and the question carries the space between the two
sentences as an escaped leading space (`src/main/resources/songscribe/strings.properties:263`).
`LocalizedMessage.resolve` resolves a nested message (`ui/LocalizedMessage.java:69-74`).

Ruled out: a `Consent` that stays nullable, whose null is not a value that is missing but
selects the other of two behaviors; and a method that takes the question part, which needs
`""` for a refusal, since a refusal that omits the argument shows a literal `{1}`.

### C10. `Output` passes nested messages, and its keys are constructor values

**Decision:** `titleKey` and `blockedOutputKey` become final fields that each constant's
constructor sets, in place of four overrides that each return a constant
(`ui/Output.java:36-66`). `Output` passes nested `LocalizedMessage` arguments, as C9 states,
in place of `Strings.get` results (`:95`, `:108`), as
`ui/component/StartingMarkPrompt.java:63` does. No `""` is passed.

### C11. Dead: the HTML arm of `padMessageLabels`

`ui/OptionDialogs.java:213` skips a label whose text starts with `<html`. No string that
reaches a message or a button is HTML: a search of `strings.properties` for `<html`
answers one line, `label.title.edited` (`:495`), which is a window title. Delete that
condition and its half of the comment. The `null` and empty tests stay, because the
pane's icon is a `JLabel` with no text.

### C12. What stays: a `null` parent

`@Nullable Component parent` on the show methods, and the `@Nullable` return of
`defaultParent` (`ui/OptionDialogs.java:168`). Both are honestly partial: a caller can have
no component, as with `SwingUtilities.getWindowAncestor`
(`ui/edit/GraceModeManager.java:327`), and no window can be on screen. Ruled out: a second
overload of each show method without a parent, which that caller could not choose between
without a branch of its own.

### C13. What stays: the other guards of the system

- `isSuppressed()` returns (`ui/OptionDialogs.java:111`, `:152`): reached by every test
  and by a headless start.
- `active != null` and `frame.isShowing()` in `defaultParent` (`:171`, `:176`): no window
  is active while the app is in the background.
- The dismissed answer after the loop: Escape or the close box leaves no pressed button.
- `args.isEmpty()` in `LocalizedMessage.resolve` (`ui/LocalizedMessage.java:65`): without
  it a message with no argument goes through `MessageFormat`, which reads `'` and `{`.
- `lintReport.isEmpty()` in `Output.confirm` (`ui/Output.java:90`): the domain's first
  case.
- `Mode` has no guard and no `@Nullable`.
- A key is a `String`, and the count of a message's arguments is not held to its pattern.
  Only the generator of `Strings` can hold either, in register row 28e.

## Questions for the user

### Q1. Where does the Cancel button stand in a question?

**Decision:** one order everywhere, the platform's usual one. `Choice` always places the
actions, in their stated order, before Cancel, and no question can state another place. The
split-word question lists Continue, Cancel, and the starting-tempo question lists Update,
Remove, Cancel. No default button changes.

The app's six questions do not agree. On the Mac, from left to right, as the code lays
them out (not seen in the running app):

| Question | Buttons today |
|---|---|
| Save changes to an edited song | Cancel, Don't Save, Save |
| Save a song that has errors | Cancel, Save |
| Revert to Saved | Cancel, Revert |
| Paste that starts with a breath mark | Cancel, Remove and Paste |
| Inserting or deleting a line splits a word | Continue, Cancel |
| Edit changes the song's starting tempo or beat | Remove, Update, Cancel |

On Windows and Linux each row is reversed. Which button Return presses does not change
with either answer.

- **One order everywhere, the platform's usual one.** On the Mac, Cancel is left of the
  buttons that go ahead; on Windows and Linux it is rightmost. The last two questions
  change to "Cancel, Continue" and "Cancel, Remove, Update" on the Mac.
  - Pro: Cancel is in the same place in every question.
  - Con: a user who knows the last two questions finds Cancel on the other side.
  - Structure: `Choice` always places the actions before Cancel.
- **Keep each question as it is.**
  - Pro: nothing moves.
  - Con: in two questions the rightmost button on the Mac is Cancel, and in four it is a
    button that goes ahead.
  - Structure: `Choice` also states, for each question, on which side Cancel stands.
