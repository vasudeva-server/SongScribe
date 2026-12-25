# Findings — step 2, class design — pass 26c

Paths are under `src/main/java/songscribe/`. A query is `ide_find_references` over the
project unless the entry says otherwise.

## Decisions

### D1. `Confirm` and `Choice`: two types, or one

**Decision:** structure B. One type, `Choice`, and one show method, `showChoiceDialog`;
`Confirm`, `ConfirmButtons`, `Answer` and `showConfirmDialog` are deleted. `Choice` states the
buttons and the answer that each gives, the default button, the answer of a dismissed window,
and the answer of a suppressed dialog; step 3 decides the form of the answer (C3).

The user decided that no dialog has Yes and No buttons: each button names what it does. The
save of a song with lint errors has the buttons Save and Cancel, and Revert to Saved has Revert
and Cancel. One factory on `Choice` builds every question that does one action or cancels it
(step 3 decides its form): it holds the buttons in the order action, Cancel, the action as the
default button, and Cancel as the dismissed answer. Its callers, `Output.confirm` and
`MainFrame.revertToSaved`, give the title, the message, the message type, the string key of the
action's button and the suppressed answer. No name of the factory, of a test helper or of a
comment says yes or no. The suppressed answers are those of today: the save goes on for
`Output`, Cancel for revert, and Cancel for each of the four prompts that name their buttons.
Those four also answer Cancel to a dismissed window.

`strings.properties` holds no `button.yes` and no `button.no`. Add `button.revert = Revert`, and
use the existing `button.save` and `button.cancel`. The user approved these values. The two
messages keep their texts. `DialogDriver.pressYes` and `pressNo` become helpers that name the
button that they press.

Both records in `ui/OptionDialogs.java` state the content of a modal question that the user
answers with one button. `Confirm` (`:296-302`) has the stock Yes and No buttons, answers an
`Answer`, and holds a `suppressedDefault`. `Choice` (`:305-316`) has buttons that the caller
names, and answers the index of the button as an `int`. Each has its own show method
(`showConfirmDialog` `:107`, `showChoiceDialog` `:169`).

`Confirm` has two production users: `ui/Output.java:97` and
`ui/component/MainFrame.java:982`. `Choice` has four: `ui/component/StartingMarkPrompt.java:62`,
`ui/component/SplitWordPrompt.java:66`, `ui/component/ScoreViewController.java:789` and
`ui/component/MainFrame.java:821`. C2 deletes `YES_NO_CANCEL` and `Answer.CANCEL` under either
structure, so `Confirm` is a yes-or-no question in the tree that this decision reads.

**Structure A — keep both types.** `Confirm` stays the yes-or-no question with the stock
buttons of the look and feel, and `Choice` stays the question with named buttons. C3 names
`Choice` as the owner of its answer.

- Pro: the two yes-or-no questions keep the buttons that `JOptionPane.YES_NO_OPTION` builds
  (`OptionDialogs.java:118`), so nothing on screen can change.
- Con: one concept has two types and two show methods, and each states the rule for a
  dismissed window by itself: `ConfirmButtons.dismissedAnswer` (`:329`, `:121`) and
  `JOptionPane.CLOSED_OPTION` (`:190`).
- Con: only `Confirm` can state what a suppressed dialog answers. A suppressed `Choice`
  always answers `CLOSED_OPTION` (`:170-172`), which each of the four callers reads as
  Cancel, so code that runs with dialogs suppressed can never take the Continue, Update,
  Remove, Save or Don't Save branch of those prompts.

**Structure B — dissolve `Confirm` into `Choice`.** One type states a question with named
buttons, the answer that each button gives, the default button, and the answer of a
suppressed dialog. One show method takes it. `Confirm`, `ConfirmButtons`, `Answer` and
`showConfirmDialog` are deleted. `Output.confirm` and `MainFrame.revertToSaved` build a
`Choice` with a Yes and a No button. Step 3 decides the form of the answer (C3), and the
generic form that it needs for the four callers of today is the form that carries a
yes-or-no answer too.

- Pro: one type and one show method, with one rule for a dismissed window and one for a
  suppressed dialog, and each of the six prompts can state its suppressed answer.
- No real downside. A listed Yes, No is laid out as the stock Yes, No:
  `BasicOptionPaneUI` gives `ButtonAreaLayout` the `OptionPane.isYesLast` flag (JDK 25,
  lines 717-726), whatever the source of the buttons. The button text comes from `Strings`
  and not from the look and feel (`BasicOptionPaneUI`, lines 870-887), so on a JVM whose
  locale is not English it is no longer translated, and off macOS the buttons have no Swing
  mnemonics. Both are what the four prompts with named buttons do today.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. Dead: both `showInputDialog` overloads

`OptionDialogs.showInputDialog(Component, String, LocalizedMessage)` (`:128`) has no
reference. `showInputDialog(Component, String, LocalizedMessage, String)` (`:136`) has one,
the first overload (`:133`). Queries: `songscribe.ui.OptionDialogs#showInputDialog(Component,
String, LocalizedMessage)` answered 0 usages; `...#showInputDialog(Component, String,
LocalizedMessage, String)` answered 1, at `OptionDialogs.java:133`.

Delete both. No input prompt then exists, so these sentences go with them: "or input prompt"
in the class Javadoc (`:61`), "or input prompt" in `guides/conventions/option-dialogs.md:3`,
the `input.*` rule in `guides/conventions/strings.md` under *Dialog prefixes*, and "or input
prompts" in the *Required Reading* line of `CLAUDE.md`. `strings.properties` has no `input.`
key (`grep '^input\.'` finds nothing).

### C2. Dead: `ConfirmButtons.YES_NO_CANCEL`, `Answer.CANCEL`, and what only they need

**Decision:** all of this is deleted with `Confirm` (D1), the Javadoc paragraph at
`ui/OptionDialogs.java:58-59` included. Reword the "confirm or input prompt" paragraph at
`:61-63` for the one type.

Query `songscribe.ui.OptionDialogs.ConfirmButtons#YES_NO_CANCEL` answered 0 usages. Query
`songscribe.ui.OptionDialogs.Answer#CANCEL` answered 3, all in `OptionDialogs.java`: the
class Javadoc (`:58`), the constructor argument of `YES_NO_CANCEL` (`:326`), and the case in
`answerOf` (`:340`) that only a pane with a Cancel button can reach.

Delete both constants. `ConfirmButtons` then has one constant and distinguishes nothing, so
delete the enum, the `buttons` component of `Confirm`, and the field `dismissedAnswer`: a
confirm has the Yes and No buttons, and a dismissed one answers `Answer.NO`. Delete the
Javadoc paragraph at `:58-59`. Under structure B of D1 the whole of this is deleted with
`Confirm`.

### C3. `Choice` owns the answer of a choice dialog

**Decision:** the owner is the one `Choice` of D1. Step 3 decides the form.

No type carries it today. `showChoiceDialog` returns an `int` (`:169`): the index of the
button, or the sentinel `JOptionPane.CLOSED_OPTION`. `Choice.defaultButton` is an `int` that a
guard checks (`:314`). Each caller holds its own `int` constants or locals for the indexes
and compares the result with them: `StartingMarkPrompt.java:74-79`,
`SplitWordPrompt.java:74`, `ScoreViewController.java:786,796`, `MainFrame.java:819-838`.

The owner is `Choice`, or the one type of D1 under structure B: it holds the buttons, so it
is the type that can pair each button with the answer it gives. This entry names the owner
only. Step 3 decides the form.

### C4. Defect: a nested message loses its arguments

`ui/LocalizedMessage.java:72` resolves a nested message with `Strings.get(nested.key())`,
which drops the arguments of the nested message and skips its `MessageFormat` processing.
The type accepts such a nested message: `args` is a `List<Object>` (`:42`). The class Javadoc
(`:35-36`) and the comment at `:69` state "a nested message takes no arguments of its own" as
a rule that nothing enforces. No production caller breaks it today: the three that nest pass
a message with no argument (`ui/action/LaunchAction.java:82`, `ui/FitRefusals.java:52`,
`ui/component/StartingMarkPrompt.java:64-65`; found with `ide_search_text`, regex
`LocalizedMessage\.of\([^;]*new LocalizedMessage\(`).

Fix: resolve a nested message with `nested.resolve()`. Delete the comment at `:69` and the
second sentence of the Javadoc paragraph at `:35-36`. The invariant then does not exist, so
no type has to own it.

The other structure, a second type for a message with no argument that alone may be nested,
is ruled out: it adds a type to enforce a limit that the recursion removes.

### C5. What stays: a `Strings` key is a `String`

The class Javadoc of `OptionDialogs` (`:50-53`) and the `@param key` of `LocalizedMessage`
(`:38`) state an invariant that no type carries: a title or a message key is a constant of
`songscribe.Strings`, not text. Every `titleKey` parameter and component (`:83`, `:89`,
`:101`, `:297`, `:306`) and `LocalizedMessage.key` are `String`.

The owner is the generated `songscribe.Strings` (`build.gradle.kts:131-133`), in register row
28e, which no pass has taken. Only its generator can make a key type that nothing else can
construct. This pass keeps `String`, and the fact goes to row 28e at step 9.

The other structure, a key type declared in `ui`, is ruled out: its constructor would accept
any `String`, so a call site could still wrap literal text, and the type would carry nothing.

### C6. What stays: `Mode`

`ui/Mode.java:23-26` is one concept with one type and two constants, and nothing in it
varies. Its state and its notification are in other rows: `ui/component/ScoreViewState.java:34`
(row 25v) and `message/notification/ModeDidChangeNotification.java:29`. Nothing changes.

### C7. What stays: `Output` is one type

`ui/Output.java:33` is one concept: a way the song leaves the editor, with the rule for a song
that has a lint finding. `confirm` (`:77`) is a function of the constant and the report, so it
is on the type that owns the rule. What varies between the constants is the strings and
whether a question is asked, and the constants carry that. No interface or second type is
added. Query `songscribe.ui.Output` in production files answered 3 uses of the constants
(`MainFrame.java:1008,1014`, `PrintAction.java:52`) and one parameter
(`ScoreView.java:638`).

### C8. What stays: `OptionDialogs` is a static class with one process-wide flag

`suppressDialogs` (`:75`) and `setSuppressDialogs` (`:79`) stay. Query
`songscribe.ui.OptionDialogs#setSuppressDialogs` answered 2 callers, both tests:
`src/test/java/songscribe/e2e/AppDriver.java:225` and
`src/test/java/songscribe/UnitTest.java:97`. `plans/design-pass-register/carry-forward.md:87-99`
gives this member to pass 30, with the question that pass 30 must settle first: how an entry
point without a display reports a fatal error. A change here would decide that question in
the wrong pass.

### C9. `isSuppressed` becomes private

`OptionDialogs.isSuppressed` (`:291`) is `public`, and its Javadoc (`:290`) says that windows
not built from `JOptionPane` read it. None does: query
`songscribe.ui.OptionDialogs#isSuppressed` answered 4 usages, all in `OptionDialogs.java`
(`:112`, `:146`, `:170`, `:207`). Make it `private` and delete the Javadoc.
