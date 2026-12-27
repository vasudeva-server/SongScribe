# Design Pass 23b — Step 2: Class design

All paths are under `src/main/java/songscribe/ui/dialog/` unless a path says otherwise. "No reference"
means the answer of `ide_find_references` on the named symbol, with the scope stated.

Items C1 and C2 dissolve a type, and D1 offers a structure that does. So this document covers step 2
only, and step 3 has its own document.

## Decisions

### D1. What `DialogController.validate` answers

**Decision:** structure B. `ValidationResult.java` is deleted. `DialogController.validate` returns
`@Nullable ValidationFailure`, null meaning that the values may be committed, and its default body
returns null. `DialogOps.validate` is `Function<O, @Nullable ValidationFailure>`.
`StandardDialog.commitOnOk` shows the failure when it is not null and returns false. Delete "The user
is shown the **first** failure only" (`StandardDialog.java:50`), rewrite the `@return` of
`DialogController.validate` (`DialogController.java:61-62`), and have the test reader
(`AttachmentDialogControllerTest.java:245`) assert the failure itself. No `Optional` and no sealed
type of two cases, which only restates what the nullable carries. The con of B below names no
breakage.

`ValidationResult` (`ValidationResult.java:37`) holds a `List<ValidationFailure>` "in presentation
order". No code makes a result with more than one failure, and no code reads past the first:

- `ide_find_references` on the constructor `ValidationResult#ValidationResult(java.util.List)`, over
  `src/main` and `src/test`, answers two calls: `valid()` (`:44`, `List.of()`) and `invalid(failure)`
  (`:48`, `List.of(failure)`).
- `ide_find_references` on `ValidationResult#invalid`, production, answers four producers, each with
  one failure: `MetronomeDialogController.java:91`, `KeyChangeDialogController.java:112`,
  `OtherValueController.java:60`, `SongSettingsController.java:86`.
- `ide_find_references` on `ValidationResult#failures` answers one production reader,
  `StandardDialog.java:202`, `result.failures().getFirst()`, and one test reader,
  `AttachmentDialogControllerTest.java:245`, which asserts `singleElement()`.
- `ide_find_references` on `ValidationResult#isValid`, production, answers one reader,
  `StandardDialog.java:201`.

The structures:

- **A. Keep `ValidationResult(List<ValidationFailure>)`.**
  - Pro: `ValidationResult.valid()` and `ValidationResult.invalid(failure)` name the two answers at
    the four producers.
  - Con: the list and its order are state that no producer fills and no reader uses. The Javadoc
    of `DialogController.validate` (`DialogController.java:61-62`, "every reason they may not, most
    important first") and of `StandardDialog` (`StandardDialog.java:49-50`, "the first failure only")
    promise a selection among failures that never happens. The public canonical constructor accepts
    a list of several failures, of which `StandardDialog.java:202` silently drops all but one.
- **B. Dissolve `ValidationResult`.** `DialogController.validate` returns
  `@Nullable ValidationFailure`, where null means that the values may be committed.
  `DialogOps.validate` becomes `Function<O, @Nullable ValidationFailure>`, and
  `StandardDialog.commitOnOk` shows the failure when it is not null. `ValidationResult.java` is
  deleted.
  - Pro: one failure or none is the whole of what a controller can say, and NullAway makes the one
    reader test for it.
  - Con: a null return stands for the good answer, so each of the four producers ends with
    `return null` where it has `ValidationResult.valid()` today, and the default body of
    `DialogController.validate` (`DialogController.java:64-66`) is `return null`.
    `guides/conventions/null-handling.md:45` rules out `Optional` as the return here.
- **C. Keep the type, with one failure.** `record ValidationResult(@Nullable ValidationFailure
  failure)`, with `valid()`, `invalid(failure)` and `isValid()`.
  - Pro: the producers keep their two named answers.
  - Con: `failure()` is null exactly when `isValid()` is true, and no type carries that, so
    `StandardDialog.commitOnOk` tests `isValid()` and then must test `failure()` for null again, or
    the record needs a second accessor that throws. The record wraps one nullable value and adds
    nothing to it.

I lean to B: the con of A is unreachable state with two Javadoc promises on it, the con of C is a
second check of one fact, and the con of B is a null whose meaning one `@return` clause states.

### D2. Who opens the prompt of the `Other…` row

**Decision:** structure B. The constructor is
`OtherValueComboBox(MainFrame mainFrame, OtherValuePrompt prompt, List<String> fileNames)`, and the
combo opens its own `OtherValueDialog`. `TempoSection` takes `MainFrame` and the `OtherValuePrompt`
in place of the consumer, and `TempoDialog.descriptionPromptOpener` becomes the construction of the
prompt alone. Delete the clause at `OtherValueComboBox.java:92-93` and `@param promptOpener`. Add no
test-only opener, hook or overload. In the tests:

- Delete `OtherValueComboBoxTest.testSelectingTheOtherRowOpensThePromptAndCommitsNoValue` whole, with
  the `prompted` list, `clearPrompted` and the imports that they alone use. No unit test selects the
  `Other…` row.
- The other cases of `OtherValueComboBoxTest`, and `TempoSectionTest`, construct with
  `mock(MainFrame.class)`, which is never dereferenced.
- In
  `SongTempoDialogTest.testTheOtherRowOpensThePromptWhichRefusesInvisibleTextAndOkSelectsTheEnteredDescription`,
  after `dialogs.awaitDialog(OtherValueDialog.class)`, require that `descriptions` still shows the
  selection that it had before the `Other…` row was chosen. The method is then *changed*, and the
  main session runs it.

`OtherValueComboBox` takes a `Consumer<OtherValueComboBox> promptOpener` (`OtherValueComboBox.java:83`,
`:101-103`) and calls it with itself (`:164`). Its Javadoc requires of the consumer that it "opens the
prompt … for the combo it is given, and selects the value the user enters in that combo" (`:92-93`).
`ide_find_references` on `OtherValueComboBox`, production, answers one construction,
`TempoSection.java:103`, which passes on the consumer that `TempoDialog.descriptionPromptOpener`
(`TempoDialog.java:73-82`) builds:
`combo -> new OtherValueDialog(mainFrame, prompt, new OtherValueController(combo).ops()).show()`.
What varies between owners of such a combo is the `OtherValuePrompt` (title, label, normalizer) and
nothing else. The one other producer of a consumer is `OtherValueComboBoxTest.java:52`,
`prompted::add`.

- **A. Keep the consumer.**
  - Pro: `OtherValueComboBox` names neither `MainFrame` nor `OtherValueDialog`.
  - Con: the promise of `:92-93` is one that the combo cannot keep and the type cannot carry: a
    consumer that opens nothing, or that writes another combo, compiles. Each owner must write the
    line of `TempoDialog.java:80` again, and that line is the one place that joins
    `OtherValueDialog` to `OtherValueController`, outside both.
- **B. The combo opens its own prompt.** The constructor is
  `OtherValueComboBox(MainFrame mainFrame, OtherValuePrompt prompt, List<String> fileNames)`, with
  the `EmptyChoice` parameter as C2 settles it. The combo holds the two, and `setSelectedItem`
  queues `new OtherValueDialog(mainFrame, prompt, new OtherValueController(this).ops()).show()`.
  `TempoSection` takes `MainFrame` and the `OtherValuePrompt` in place of the consumer, and
  `TempoDialog.descriptionPromptOpener` becomes the construction of the prompt alone. The
  constructor of `OtherValueDialog` and `OtherValueController` have one caller, in the combo.
  - Pro: no owner can join the prompt to the wrong combo or leave it out, and the clause of
    `:92-93` is deleted because the code keeps it.
  - No real downside. A unit test cannot select the `Other…` row under B: the queued opening reaches
    `BaseDialog.java:114`, where a plain mock of `MainFrame` throws on the event dispatch thread, and
    a mock stubbed past that line leads to a modal dialog that nothing closes, or to
    `HeadlessException`. The promise rests on the e2e test `SongTempoDialogTest.java:111-129`, where
    `guides/conventions/dialogs.md:9-10` puts dialog wiring.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `DocumentDialogController` dissolves into `SongSettingsController`

**Decision:** `DocumentDialogController.java` is deleted. `SongSettingsController` extends
`DialogController`, holds the `MainFrame`, and has `getSong()` and `getScoreView()` as private
members. It gets no `edit(OpName, Runnable)`: `commit` writes `AfterCommit.from(song.edit(label,
mutator))` inline, as its three siblings do. Rewrite without the type the three Javadoc places that
name it: `DialogController.java:32-33` and `:94-95`, and the sentence on `BaseDialog.getMainFrame`
(`BaseDialog.java:357`). In `plans/design-pass-register.md`, row 23g says that the controller extends
`DialogController`, and the type list of row 23b loses `DocumentDialogController`. The judgment of the
members that land belongs to pass 23g.

`jet_brains_type_hierarchy` on `DialogController`, subtypes, answers one subclass of
`DocumentDialogController` (`DocumentDialogController.java:38`): `SongSettingsController`. The five
other concrete families (`AttachmentDialogController`, `FontDialogController`, `OtherValueController`,
`SongTempoController`, `KeyChangeDialogController`) extend `DialogController`. Nothing varies under
the class, so it is one controller's own state in a second type.

- `SongSettingsController` extends `DialogController<SongSettingsInput, SongSettingsOutput>`, holds
  the `MainFrame`, and has `getScoreView()` and `getSong()` as private members.
  `DocumentDialogController.java` is deleted.
- `edit` has one caller (`SongSettingsController.java:100`). A private wrapper for it would make that
  `commit` differ from the other three (`KeyChangeDialogController.java:133`,
  `SongTempoController.java:57`, `AttachmentDialogController.java:83`).
- The Javadoc of `DialogController` loses its sentence on `DocumentDialogController`
  (`DialogController.java:32-33`), and that of `commit` loses "One that writes the document does so
  through `DocumentDialogController#edit`" (`:94-95`). That sentence is false today:
  `ide_find_references` on `AfterCommit#from`, production, answers three writers that do not extend
  the class and convert the outcome themselves (`KeyChangeDialogController.java:133`,
  `SongTempoController.java:57`, `AttachmentDialogController.java:83`), and
  `ide_find_references` on `DocumentDialogController#edit` answers one caller,
  `SongSettingsController.java:100`.
- The other structure keeps the class. Its con: an abstract class with one subclass, whose `edit` is
  named as the route for every writer and can be reached by one of four.
- Pass 23g owns `SongSettingsController`. The move does not wait for it: whether this row's type
  `DocumentDialogController` exists is a question of this pass, and a deferral would have step 4 write
  the contract of that class and keep two sentences of `DialogController` that name it, one of them
  false (`:94-95`).

### C2. `OtherValueComboBox.EmptyChoice` is deleted, and the `(none)` row is always there

`ide_find_references` on `OtherValueComboBox`, all files, answers one production construction,
`TempoSection.java:103-106`, with `EmptyChoice.OFFERED`. `WITHHELD` is named only in
`OtherValueComboBoxTest.java` (`:57`, `:122`, and through `@EnumSource` at `:81` and `:158`). The
mode has one value in production, so the branch for the other is reached by tests alone.

- Delete the enum (`OtherValueComboBox.java:75-78`), the constructor parameter, the field
  `offersEmptyChoice` (`:85`) and its two reads (`:107`, `:230`). `isEmptyChoiceBarred()` is
  `!emptyChoiceSelectable`. The class Javadoc and that of `setEmptyChoiceSelectable` lose each
  clause on `WITHHELD` (`:44-45`, `:69-73`, `:220-221`).
- The test cases for `WITHHELD` are deleted with it, and the cases that used `WITHHELD` only to get a
  combo use the one constructor.
- The other structure keeps the enum. Its con: `OtherValueComboBox.java:107` and `:230` branch on a
  state that no production caller can make.

### C3. `StandardDialog.showFailure` is private

**Decision:** `showFailure` becomes `private`, its Javadoc is deleted, and
`guides/conventions/dialogs.md:26` is deleted.

`ide_find_references` on `StandardDialog#showFailure`, over `src/main` and `src/test`, answers one
call, `StandardDialog.java:202`, inside the class. Its Javadoc (`:209-215`) and
`guides/conventions/dialogs.md:26` describe a second route, a refusal that a control reports before
OK through this member, and no control takes it. Controls that report before OK call `OptionDialogs`
directly (`ui/component/NonBlankGuard.java:84`, `SongSettingsAttributionTab.java:491`), so nothing
keeps the promise of `:210-211`.

- One other structure keeps it `protected final`. Its con: a member and a guide rule for a caller
  that does not exist.
- The other routes those reports through `showFailure`. Its con: `NonBlankGuard` is in
  `ui/component` and cannot reach a protected member of a dialog, neither message is a
  `ValidationFailure` that a `validate` produces, and `guides/conventions/dialogs.md:19` sends a rule
  on one control's value to `requireValid`.

### C4. `StandardDialog.cancelButton` is a local variable

`ide_find_references` on `StandardDialog#cancelButton`, all files but `StandardDialog.java`, answers
no reference. Each read is in the constructor (`StandardDialog.java:103-108`). The `protected final`
field (`:80`) becomes a local of the constructor.

### C5. `DocumentDialogController.getMainFrame` is deleted

`ide_find_references` on `DocumentDialogController#getMainFrame`, `src/main`, answers no reference
(`DocumentDialogController.java:50`). It is deleted. With C1, `SongSettingsController` gets no such
member.

### C6. `OtherValue` stays

**Decision:** `OtherValue` stays, and `read` puts the text that the prompt opens on.

`OtherValue` (`OtherValue.java:28`) is the input type of `OtherValueDialog`, and
`OtherValueController.read` (`OtherValueController.java:47-49`) always answers `new OtherValue("")`.
The prompt has no input: its wording comes through the constructor as an `OtherValuePrompt`, and the
values in use reach it through `validate`.

- `StandardDialog<I extends @Nullable Copyable<I>, O>` needs an input type, and `String` cannot be
  one.
- The other structure replaces it with a unit type that has no component, and `populate` writes
  `""`. Neither has a real downside, so the one that fits the surrounding code stays:
  `guides/conventions/dialogs.md:16` takes a dialog's input from `read` on each opening, and a unit
  type would move the text that the dialog opens on into `OtherValueDialog.populate`
  (`OtherValueDialog.java:67-69`).

### C7. `AfterCommit` stays beside `EditOutcome`

`AfterCommit.from` (`AfterCommit.java:42-47`) maps `EditOutcome` one to one, and
`ide_find_references` on `AfterCommit#STAY_OPEN`, production, answers no producer but that method.

- It stays. Two controllers answer `CLOSE` with no song edit behind it
  (`OtherValueController.java:75`, `FontDialogController.java:47`), and
  `StandardDialog` reads the answer as what the window does (`StandardDialog.java:118`, `:206`).
- The other structure has `commit` and `removal` answer `EditOutcome`. Its con: those two
  controllers would answer `EditOutcome.ACCEPTED` for an edit of no song, and `StandardDialog` would
  import a type of `songscribe.dom` to decide whether a window closes.

### C8. `DialogOps` stays a record of function references

Not abstracted into an interface that `DialogController` implements. The con of the interface: a
dialog would hold its controller as an object, and `guides/conventions/dialogs.md:7` forbids a
controller in a dialog field, so that every member that a controller adds would be in reach of the
dialog. `ide_find_references` on `DialogOps`, over `src/main` and `src/test`, answers no
construction outside `DialogController.ops()` (`DialogController.java:123-126`).

### C9. `ValidationFailure`, `OtherValuePrompt`, `OtherValueController`, `OtherValueDialog` and `ConfValues` stay as they are

Each is one concept with one type:

- `ValidationFailure` (`ValidationFailure.java:34`) is one refusal, with four producers (D1).
- `OtherValuePrompt` (`OtherValuePrompt.java:31`) is what varies between owners of a combo (D2).
- `OtherValueController` and `OtherValueDialog` are the controller and the dialog of one prompt, in
  the form that `guides/conventions/dialogs.md` requires of every dialog.
- `ConfValues` (`ConfValues.java:34`) has one operation and two callers
  (`OtherValueComboBox.java:112`, `AnnotationDialog.java:97`), by `ide_find_references` on the class.
