# Findings — Step 2, Class design

Pass 25a, *Text and numeric inputs*. Paths are under `src/main/java/songscribe/` unless they
start with `src/`. Items C5, C6 and C7 rename, create or dissolve a type, so this document
covers step 2 only.

## Decisions

### D1. How Tab leaves a text area

**Decision:** A. The `MyJTextArea` constructor calls
`setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null)` and the same for
`BACKWARD_TRAVERSAL_KEYS`. `TextFocusDelegate.processKeyEvent`, `ignoreTabKey` and `host` are
deleted, and so are `MyJTextArea.processKeyEvent` and its `delegate` field. The delegate needs no
component: its constructor takes no argument and does not register itself, and the area calls
`addFocusListener(new TextFocusDelegate())`.

`TextFocusDelegate.processKeyEvent` (`ui/component/TextFocusDelegate.java:60-83`) moves focus
on Tab for a `JTextArea` host. It does not read the event id, so it runs for both the press and
the release of the key. The field `ignoreTabKey` (line 41) exists to undo that: `focusGained`
sets it (line 51), so the release of the Tab that brought focus in is consumed and moves
nothing. One consequence today: after a click into the area, the first Tab moves focus on its
release, not its press, because the press is spent on clearing the flag (lines 72, 81).

Both structures take the Tab handling out of `TextFocusDelegate` (item C1), and under both Tab
and Shift+Tab still move focus forward and backward.

- **A. The area inherits the traversal keys of its parent.** `MyJTextArea` calls
  `setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null)` and the same for
  `BACKWARD_TRAVERSAL_KEYS` in its constructor. `processKeyEvent`, `ignoreTabKey` and the
  `host` field of the delegate are deleted, and so is `MyJTextArea.processKeyEvent`.
  - Pro: no key handler and no state. The focus manager consumes the press, the typed event
    and the release together.
  - Pro: the explicit call survives the look and feel. `JComponent.setFocusTraversalKeys` sets
    `FOCUS_TRAVERSAL_KEYS_FORWARD_SET` (query: `jet_brains_find_symbol`
    `JComponent/setFocusTraversalKeys`, `search_deps`), and
    `BasicTextUI.updateFocusTraversalKeys` writes its Tab-free set only through
    `LookAndFeel.installProperty`, which leaves a property the client set.
  - Con: the keys are those of the nearest ancestor that sets them. A container that set its
    own forward keys without Tab would stop Tab from leaving the area. No container of the four
    users does (`SongSettingsAttributionTab.java:85`, `SongSettingsTitleTab.java:82`,
    `AnnotationDialog.java:81`, `fontchooser/panes/PreviewPane.java:34`), but I did not run the
    app to see it.
- **B. The handler moves into `MyJTextArea` as it is.** `processKeyEvent` and `ignoreTabKey`
  become private members of `MyJTextArea`, which adds its own focus listener to set the flag.
  - Pro: the code that runs today keeps running.
  - Con: `MyJTextArea` then registers two focus listeners, one to post the notification and
    one to arm a flag, and the handler still acts on the release after a click
    (`TextFocusDelegate.java:72`).

I lean to A, because B keeps a flag whose one purpose is to cancel the handler's own second
run.

### D2. How `LyricEditor` varies what focus does

**Decision:** B. The `MyJTextField` constructor registers a private focus listener that calls
`protected void editingFocusGained(FocusEvent)` and `protected void editingFocusLost(FocusEvent)`,
whose bodies post `TextEditingDidChangeNotification` (`true` and `false`). `createFocusDelegate()`
and the field `focusDelegate` are deleted. `LyricEditor` overrides both methods: the gained one
sets `focused = true` and then calls `super`; the lost one keeps the guard
`!focused || getParent() == null` and calls `finish()`, with no `super` call.
`LyricFocusDelegate` and `LyricEditor.createFocusDelegate` are deleted. `TextFocusDelegate`
becomes `final`, in the no-argument form of D1, and serves `MyJTextArea` only.

`MyJTextField` builds its focus listener through `createFocusDelegate()`, which its
constructor calls (`ui/component/MyJTextField.java:48`). One class overrides it:
`LyricEditor.createFocusDelegate` (`ui/component/LyricEditor.java:475`) returns the inner
`LyricFocusDelegate` (lines 498-517), which sets `focused` before the post on focus gained, and
on focus lost posts nothing and calls `finish()`. `MyJTextArea.createDelegate` has no override
(item C3). `LyricEditor` belongs to row 25p, which no pass has taken.

- **A. The factory stays.** `TextFocusDelegate` stays a class that a subclass extends, and
  `MyJTextField.createFocusDelegate()` stays the one place that varies it.
  - Pro: one listener type serves the field and the area, and `LyricEditor` changes nothing.
  - Con: the constructor of `MyJTextField` calls a method that a subclass overrides, so
    `LyricEditor.createFocusDelegate` runs before any field initializer of `LyricEditor`. A
    delegate constructor that read a field of `LyricEditor` would read its default value.
    `LyricFocusDelegate` reads `focused` only when an event arrives, so nothing breaks today.
- **B. Two protected methods on the field.** `MyJTextField` registers a private listener that
  calls `protected void editingFocusGained(FocusEvent)` and
  `protected void editingFocusLost(FocusEvent)`, whose bodies post the notification.
  `LyricEditor` overrides the two and `LyricFocusDelegate` is deleted. `createFocusDelegate()`
  is deleted. `TextFocusDelegate` becomes `final` and serves `MyJTextArea` only.
  - Pro: nothing overridable runs in a constructor.
  - Con: the two posts are then written in two places, the method bodies of `MyJTextField` and
    `TextFocusDelegate` (`ui/component/TextFocusDelegate.java:52, 57`), unless the delegate
    takes the two actions as arguments, which makes it a listener that holds nothing.

I lean to A, because the one variation is `LyricEditor`, and pass 25p decides whether that
class keeps extending this field at all.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `TextFocusDelegate` is two concepts, and the Tab handling leaves it

**Decision:** As below. `MyJTextField.processKeyEvent` and `focusDelegate` are deleted, and
`MyJTextField` constructs no `TextFocusDelegate`: it registers the private listener of D2.

- **Structure.** `TextFocusDelegate` keeps one concept: the focus listener that posts
  `TextEditingDidChangeNotification`. `processKeyEvent`, `ignoreTabKey` and `host` leave it, to
  where D1 says. `MyJTextField.processKeyEvent` (`ui/component/MyJTextField.java:62-68`) is
  deleted, and so is the field `focusDelegate` (line 32): the constructor registers the private
  listener of D2.
- **Evidence.** `TextFocusDelegate.java:61-64` branches on `host instanceof JTextField` and
  returns `false`, so the call from `MyJTextField.java:64` never handles a key.
  `LyricFocusDelegate` does not override `processKeyEvent` (`LyricEditor.java:498-517`).
  `ide_find_references` on `TextFocusDelegate#processKeyEvent(KeyEvent)`: two callers,
  `MyJTextArea.java:65` and `MyJTextField.java:64`. `ide_find_references` on
  `MyJTextField#focusDelegate`: lines 48 and 64 of its own file, no subclass.
- **Ruled out: the delegate keeps both.** It then asks which kind of component holds it
  (`TextFocusDelegate.java:61`), and `MyJTextField` overrides `processKeyEvent` to call code
  that does nothing for it.

### C2. `MyJTextField(String)` is dead

- **Structure.** Delete `MyJTextField(String text)` (`MyJTextField.java:38-40`). The protected
  `MyJTextField(@Nullable String text, int columns)` then gets `null` from every caller, so it
  goes too: `MyJTextField(int columns)` calls `super(columns)` and holds the body, and
  `MyJTextField()` calls `this(0)`.
- **Evidence.** `ide_find_references` on `MyJTextField#MyJTextField(String)`, `src/**`: no
  usage. On `MyJTextField#MyJTextField(String, int)`: the three `this(...)` calls at lines 35,
  39 and 43, and no subclass.

### C3. `MyJTextArea(String)`, `createDelegate()` and `init()` go

- **Structure.** Delete `MyJTextArea(String text)` (`MyJTextArea.java:38-41`) and
  `createDelegate()` (lines 53-55). `MyJTextArea()` calls `this(0, 0)`, and
  `MyJTextArea(int rows, int columns)` holds the body of `init()`, which is deleted. The field
  `delegate` (line 32), which no constructor assigns directly and which is not `final`, is
  deleted under D1 A, and is `final` under D1 B.
- **Evidence.** `ide_find_references` on `MyJTextArea#MyJTextArea(String)`, `src/**`: no usage.
  `jet_brains_type_hierarchy` on `MyJTextArea`, `sub`: `NonBlankTextArea` only, which declares
  no `createDelegate` (`NonBlankTextArea.java:33-46`). `JTextArea()` is
  `this(null, null, 0, 0)`, so `this(0, 0)` builds the same area.

### C4. The decimal filter is dead

**Decision:** As below, and correct `specs/184b-page-setup.md:86`, which names
`InputUtils.addDecimalFilter` for a dialog that is not built yet, so that it names no member that
is gone.

- **Structure.** Delete `InputUtils.addDecimalFilter(JTextField)`,
  `InputUtils.addDecimalFilter(JTextField, int)` and `InputUtils.DecimalDocumentFilter`
  (`ui/component/InputUtils.java:62-75, 148-169`).
- **Evidence.** `ide_find_references` on `InputUtils`, `src/**` without its own file: six
  usages, which are `NO_MAX_CHARS`, `integerFilter`, `addIntegerFilter`, and
  `addMaxLinesFilter` twice, with one import. None is `addDecimalFilter`. Inside the file the
  one-argument method calls the two-argument one (line 66), which is the only place that
  constructs the filter (line 74).

### C5. `CustomDocumentFilter` is the digits filter

- **Structure.** Rename `InputUtils.CustomDocumentFilter` to `DigitsFilter`. Its constructor
  takes no pattern: the class holds the pattern `\d+` as its own constant, and
  `InputUtils.INTEGER_REGEX` goes.
- **Evidence.** The private constructor (`InputUtils.java:176`) has two callers, lines 54 and
  59, and both pass `INTEGER_REGEX`.
- **Ruled out: the name and the pattern parameter stay.** The type then promises a filter for
  any pattern, which no caller builds, and its name states nothing about what it accepts.

### C6. `InputUtils` dissolves into the filters it holds

**Decision:** As below, and `EditFilter` also gets a package-private
`final void installOn(JTextComponent component)`, which holds the one cast to `AbstractDocument`
and the `setDocumentFilter(this)` call, with the precondition Javadoc *its document is an
`AbstractDocument`*. `NumericTextField` calls `new DigitsFilter(maxChars).installOn(this)`, and
`MaxLinesFilter.install(field, budget)` is `new MaxLinesFilter(budget).installOn(field)`.

- **Structure.** `InputUtils` is deleted. In `songscribe.ui.component`:
  - `EditFilter` becomes a top-level, package-private abstract class, and `ProposedEdit`
    becomes its nested record. Nothing outside the file names either
    (`ide_find_references` on `InputUtils.EditFilter` and on `InputUtils.ProposedEdit`,
    `src/**` without the file: no usage).
  - `DigitsFilter` (item C5) becomes a top-level, package-private final class. `NumericTextField`
    sets one on its own document, in place of `InputUtils.addIntegerFilter`
    (`NumericTextField.java:39`), and `NumericSpinner.RangeFormatter` constructs one, in place
    of `InputUtils.integerFilter()` (`NumericSpinner.java:123`). `NO_MAX_CHARS` moves to it.
  - `MaxLinesDocumentFilter` becomes the top-level public final class `MaxLinesFilter`, with
    `public static void install(JTextComponent field, LineBudget budget)` in place of
    `InputUtils.addMaxLinesFilter`. Its callers are `SongSettingsTitleTab.java:144` and
    `src/test/java/songscribe/ui/component/InputUtilsTest.java:139`. The test class takes the
    name `MaxLinesFilterTest`, because the max-lines filter is all that it covers.
- **Evidence.** `InputUtils` has a private constructor and only static members
  (`InputUtils.java:40-82`). Each of its three live methods has one production caller, listed
  above.
- **Ruled out: the bag stays.** The digits filter and the max-lines filter share only
  `EditFilter`. A reader who looks for what holds a title to two lines finds it under a name
  that says "input utilities", and the three `add…Filter` methods repeat one cast and one
  `setDocumentFilter` call (lines 53, 73, 81).

### C7. `MyJTextField` and `MyJTextArea` take the names `BaseTextField` and `BaseTextArea`

- **Structure.** Rename the two classes, with `relatedRenamingStrategy: "none"`, and restore
  the prose that the rename rewrites, as `.claude/rules/ide.md` states.
- **Evidence.** "My" states nothing. Each class is the text control that every text input of
  the app builds on: it hides the caret over a selection, routes `setText` to `BoundText`, and
  posts the editing notification. The package names such a class `Base…`: `BaseLabel`
  (`ui/component/BaseLabel.java`), `BasePopupButton`, and `BaseDialog` in `ui/dialog`.
- **Ruled out: the names stay.** A reader cannot tell from `MyJTextField` that a plain
  `JTextField` in a dialog leaves the score's key bindings on while the user types, which is
  the one fact that a caller who chooses between the two must know
  (`ScoreViewController.java:280-282`).

### C8. The non-blank component owns the text that its guard restores

- **Structure.** `NonBlankTextField` and `NonBlankTextArea` own the invariant *the remembered
  text is the last non-blank text that the program wrote or that the guard accepted*. No caller
  owns it. Step 3 decides the form, and `rememberCurrentText()` leaves the public surface of
  both classes there.
- **Evidence.** `ide_find_references` on `NonBlankTextArea#rememberCurrentText()` and on
  `NonBlankTextField#rememberCurrentText()`, `src/**`: four calls, and each is the statement
  after a write to the same control through its property — `OtherValueDialog.java:72-73`,
  `AnnotationDialog.java:202-203`, `SongSettingsTitleTab.java:417-418` and `430-431`. Every
  program write reaches the control's `setText` override: `BoundText.write` calls
  `field.setText` (`ui/binding/BoundText.java`, `write`), and the override is in
  `MyJTextField.java:58` and `MyJTextArea.java:59`. Typing does not reach it.
- **Ruled out: `NonBlankGuard` owns it alone.** The guard sees the document, where a program
  write and typing are the same two events, so it cannot tell which text to remember. Its
  Javadoc states that (`NonBlankGuard.java:54-56`).

### C9. `NonBlankGuard`, `NonBlankTextField` and `NonBlankTextArea` stay three types

- **Structure.** No change to the type set. The guard holds the rule, and each component is
  the place where one kind of Swing control installs it.
- **Evidence.** `ide_find_references` on `NonBlankGuard`, `src/**`: constructed at
  `NonBlankTextField.java:35` and `NonBlankTextArea.java:39` only.
- **Ruled out: one component.** `JTextField` and `JTextArea` share no superclass below
  `JTextComponent`, so one class cannot extend both `MyJTextField` and `MyJTextArea`.
- **Ruled out: no components, and each dialog installs the guard.** The owner that C8 names
  would then be each dialog again.

### C10. `NumericRange.Blank` stays on the range

- **Structure.** `NumericRange(Bounds bounds, Blank blank)` stays, and the caller of
  `NumericTextField` keeps the choice.
- **Evidence.** Whether a number may be absent is a fact about the value: a song number and a
  year are optional (`SongSettingsTitleTab.java:68-70`, `SongSettingsDateInputRow.java:158-160`),
  and the dialog that knows the value states it. `NumericSpinner` takes `Bounds` and fixes
  `REJECTED` itself, because a spinner always holds a value (`NumericSpinner.java:59, 73`).
- **Ruled out: the policy moves to the control**, so that `NumericTextField` always accepts
  blank and the range is two integers. Both production ranges for a text field are
  `Blank.ACCEPTED` today, so nothing would change now, but the control would then decide a
  fact that belongs to the value it shows.

### C11. What the field and the area do not share

**Decision:** As below, where each class's own creation of the focus listener is: the field has its
private listener and the two methods of D2, and the area registers a `TextFocusDelegate`.

- **Structure.** `MyJTextField` and `MyJTextArea` each keep their own `setText` override, their
  own `setCaret(new SelectionHidingCaret())` and their own creation of the focus listener. No
  helper type takes the three. `NumericTextField` and `NumericSpinner` stay two controls.
- **Evidence.** The `setText` override passes `super::setText`, which only the class itself can
  name (`MyJTextField.java:59`, `MyJTextArea.java:60`). What is left is two statements with no
  logic. The two numeric controls differ in what varies: the spinner always holds a value and
  commits through a `JFormattedTextField` formatter (`NumericSpinner.java:121-145`), and the
  field may be blank and takes a range that changes (`NumericTextField.java:37`).
- **Ruled out: an `install(JTextComponent)` helper for the caret and the listener.** It would
  name where it is called from and hold no rule.

### C12. `Bounds` owns *min is not above max*

- **Structure.** `NumericRange.Bounds` is the owner. Step 3 decides the form.
- **Evidence.** `Bounds(int min, int max)` has no check and two adjacent `int` components
  (`NumericRange.java:38`). The four places that build one are
  `SongSettingsTitleTab.java:70`, `SongSettingsDateInputRow.java:159`, `TempoSection.java:77`
  and `fontchooser/panes/SizePane.java:48`.

### C13. `TextEditingDidChangeNotification` stays one type, and `LyricEditor` keeps its own post

- **Structure.** No change. `LyricEditor.dismiss` posts the notification itself
  (`LyricEditor.java:1156`), because its delegate posts nothing on focus lost. That stays for
  pass 25p, which owns `LyricEditor` and reads the tree that D2 leaves.
- **Evidence.** `ide_find_references` on `TextEditingDidChangeNotification`, `src/**`: posted
  at `TextFocusDelegate.java:52, 57` and `LyricEditor.java:1156`, and handled at
  `ScoreViewController.java:280` and `ui/action/UIAction.java:607`.
