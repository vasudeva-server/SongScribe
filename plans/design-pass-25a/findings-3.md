# Findings — Step 3, Unrepresentable states and placement

Pass 25a, *Text and numeric inputs*. Paths are under `src/main/java/songscribe/` unless they
start with `src/`.

**Guards retired: 2** (C3, C5), no `@Nullable` among them. **Types introduced to carry an
invariant that the code checks at run time: 0.**

## Decisions

### D1. The form of *`min` is not above `max`* on `NumericRange.Bounds`

**Decision:** B. No check on `Bounds`. Step 4 writes the precondition, `min` is not above `max`,
into its Javadoc.

`Bounds(int min, int max)` has no check (`ui/component/NumericRange.java:38`). Its four
constructions pass ordered constants or the two years of a `PersonYears` constant
(`ui/dialog/SongSettingsTitleTab.java:70`, `ui/dialog/SongSettingsDateInputRow.java:159`,
`ui/dialog/TempoSection.java:77`, `ui/dialog/fontchooser/panes/SizePane.java:48`).

- **A. A compact constructor throws `IllegalArgumentException` when `min > max`**, as
  `SongNumber.Numbered` does for its range.
  - Pro: a swapped pair fails where it is written. Today a text field with one refuses every
    number, because `parses` (`NumericRange.java:72`) is then false for each.
  - Con: no production caller can reach the throw, and `design.md`, *Guards*, says that such a
    guard does not go in.
- **B. No check. Step 4 writes the precondition into the Javadoc.**
  - Pro: no unreachable branch.
  - Con: a new construction that swaps the two compiles. In a `NumericTextField` every typed
    number is then refused, and the warning names the range backwards
    (`NumericRangeVerifier.java:76`). `NumericSpinner` alone would fail at construction,
    in `SpinnerNumberModel`.

I lean to B.

### D2. The two adjacent `int` sizes of the text area constructors

**Decision:** C, in full. Two records in `ui/component`, `Rows(int value)` and
`Columns(int value)`, and every constructor of the family takes them:

- `BaseTextArea(Rows rows, Columns columns)` and `NonBlankTextArea(Rows rows, Columns columns)`;
- `BaseTextField(Columns columns)`, `NonBlankTextField(Columns columns)`,
  `NumericTextField(Columns columns, NumericRange range)` and
  `NumericTextField(Columns columns, Supplier<NumericRange> range, int maxChars)`;
- the no-argument constructors delegate with zero of each;
- the value is unwrapped only at the `super(...)` call into `JTextArea` or `JTextField`. JDK
  setters (`setRows`, as in `AnnotationDialog.applyPlacement`) stay `int`;
- a call-site constant that is used only as a size is declared with the wrapper type (for
  example `TITLE_FIELD_COLUMNS`, `NUMBER_FIELD_COLUMNS`, `YEAR_FIELD_COLUMNS`, `TEXT_COLUMNS`,
  `LYRICIST_ROWS`, `LYRICIST_COLUMNS`, `PLACE_FIELD_COLUMNS`, `COMPOSER_FIELD_COLUMNS`). A
  constant that is also a domain count or goes to a JDK setter (`SongTitle.MAX_LINES`,
  `DOWN_ROWS`) is wrapped at the call.

This also stops the swap of `columns` and `maxChars` in
`new NumericTextField(YEAR_FIELD_COLUMNS, this::yearRange, MAX_YEAR_CHARS)`
(`ui/dialog/SongSettingsDateInputRow.java:98-99`), where both constants are 4. The calls to
change are in `AnnotationDialog`, `SongSettingsTitleTab`, `SongSettingsAttributionTab`,
`OtherValueDialog`, `SongSettingsDateInputRow`, the two subclass `super` calls of
`BaseTextField`, the `super` call of `NonBlankTextArea`, and any other that a reference search
of the constructors shows.

`BaseTextArea(int rows, int columns)` and `NonBlankTextArea(int rows, int columns)` can be
called with the two swapped. The calls with arguments are `ui/dialog/AnnotationDialog.java:81`,
`ui/dialog/SongSettingsTitleTab.java:82` and `ui/dialog/SongSettingsAttributionTab.java:85`, and
each passes two named constants.

- **A. The two `int`s stay**, in the order of `JTextArea(int rows, int columns)`.
  - Pro: the signature is that of the Swing class that the types extend.
  - Con: `new NonBlankTextArea(TITLE_FIELD_COLUMNS, SongTitle.MAX_LINES)` compiles and shows a
    title box of 47 rows.
- **B. A record `TextAreaSize(int rows, int columns)`**, which `.claude/rules/java.md`,
  *Signature Rules*, names for adjacent parameters of one type.
  - Pro: meets that rule as written.
  - Con: the constructor of the record has the same adjacent pair, so the swap compiles at
    each of the three sites.
- **C. Two wrapper records, `Rows(int)` and `Columns(int)`.**
  - Pro: the swap does not compile.
  - Con: `NumericTextField`, `NonBlankTextField` and `BaseTextField` take `int columns`
    (`NumericTextField.java:30`, `NonBlankTextField.java:33`, `BaseTextField.java:39`), so one
    quantity has two types unless they change too.

I lean to A.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. A program write is what the non-blank component remembers

**Decision:** the structure below. The remembered text differs in one case, which the evidence
states.

- **Structure.** `NonBlankTextField` and `NonBlankTextArea` each override `setText` as
  `super.setText(text); guard.rememberCurrentText();`. Their public `rememberCurrentText()` is
  deleted, and so are the four calls (`OtherValueDialog.java:73`, `AnnotationDialog.java:203`,
  `SongSettingsTitleTab.java:418, 431`). `NonBlankGuard.rememberCurrentText()` becomes
  package-private. The clause of `ui/binding/BoundText.setText` that says an override *calls
  this and nothing else* is corrected to cover a subclass that calls `super.setText`.
- **Evidence.** Each of the four calls follows a property write to the same control
  (findings-2 C8), and `BoundText.write` calls `field.setText`. The guard's own two writes
  (`NonBlankGuard.java:85, 91`) write text that is already the remembered one or about to be,
  and a blank write is ignored (line 61). One case differs: `Controls.text(field, timing,
  normalizer)` writes the normalized text at focus lost, and the title area is bound with
  `SongTitle::cleanedText` (`SongSettingsTitleTab.java:84-85`). The guard now remembers the
  stripped text from before that cleaning, and with the override it remembers the cleaned text,
  which is the text that the area shows, as findings-2 C8 requires. Neither super
  constructor calls `setText` with its null text, so no write precedes the guard.
  `JTextArea.append`, `insert` and `replaceRange` do not pass through `setText`;
  no production code calls them on a non-blank component: `ide_find_references` on the two
  classes gives the fields of `OtherValueDialog`, `AnnotationDialog` and `SongSettingsTitleTab`,
  and no use of those fields calls one.
- **Ruled out: the guard remembers at focus gained.** `takeTitleFromLyrics`
  (`SongSettingsTitleTab.java:424`) writes a title into an area that never had focus, and
  clears nothing when the words give an empty title. The area is then blank at its first focus,
  and the populated title is not there to restore.

### C2. `NonBlankGuard` is package-private

- **Structure.** `final class NonBlankGuard`, with a package-private constructor.
- **Evidence.** `ide_find_references` (findings-2 C9): constructed at `NonBlankTextField.java:35`
  and `NonBlankTextArea.java:39` only. A guard installed directly would miss the `setText`
  override of C1.

### C3. The null guard of `SelectionHidingCaret` is deleted

- **Structure.** `isSelectionActive` returns `getDot() != getMark()`, and is `private`.
- **Evidence.** `getDot` and `getMark` do not read the component. `paint` is called by the UI of
  the component that holds the caret, and `DefaultCaret.paint` reads `component` with no check.
  `DefaultCaret.damage` ends in `repaint`, which needs no guard from the subclass.
  `ide_find_references` on `isSelectionActive`: `paint` and `damage` only.

### C4. The blink rate is a named constant

- **Structure.** `private static final int BLINK_RATE_MS = 500;` in `SelectionHidingCaret`.
- **Evidence.** `SelectionHidingCaret.java:34` passes the literal.

### C5. Whether a typed year is valid has one rule

- **Structure.** `SongSettingsDateInputRow.isValidYear` parses with `PartialDate.parseYear` and
  asks `PersonYears.contains(new PartialDate.YearOnly(year))`, false for no year.
  `NumericRange.containsValue` is then deleted, and `acceptsInput` holds its parse: blank text
  gives the `Blank` policy, and other text is parsed and compared with the bounds. The
  `!stripped.isEmpty()` guard goes with it. `yearRange()` stays for the field's verifier.
  `NumericRangeTest` loses its `contained` column.
- **Evidence.** `ide_find_references` on `containsValue`: `acceptsInput`,
  `SongSettingsDateInputRow.java:165` and the test. The row checks the year's range twice:
  by `NumericRange` to enable the month and day, and by `PartialDate.parseYear` with
  `PersonYears.contains` in `getDate`. The two agree on every text that the field can hold,
  which is at most four ASCII digits or a stated year.
- **Ruled out: `NumericRange` returns the parsed value.** No caller would read it:
  `SongSettingsTitleTab.getSongNumber` converts with `SongNumber.from`, the domain boundary that
  file text uses too, and the date row needs a `Year`.

### C6. The spinner's bounds stay where they are set

- **Structure.** No change to `NumericSpinner`.
- **Evidence.** The model, the formatter and the verifier all take the one `bounds` argument of
  one constructor (`NumericSpinner.java:60, 73-76, 128-129`), so they cannot differ. Each needs
  it: the model stops the arrows, and the formatter keeps a typed number out of the model,
  whose `setValue` checks no bounds.
- **Ruled out: the formatter checks with `NumericRange` in a `stringToValue` override.** It
  replaces the two setters of `NumberFormatter` with a second implementation of them.

### C7. `DigitsFilter.NO_MAX_CHARS` stays

**Decision:** no change to the structure. The value is a true limit and not a sentinel, so step 4
rewords the Javadoc that calls it a "Sentinel" (`ui/component/DigitsFilter.java:31`).

- **Structure.** No change.
- **Evidence.** No code branches on the value. A document's length is an `int`, so
  `Integer.MAX_VALUE` is the true limit of it and `ProposedEdit.fitsIn` is total.
  `NumericTextField.java:31` and `NumericSpinner.java:123` pass it,
  `SongSettingsDateInputRow.java:100` passes 4.
- **Ruled out: an absent limit as `null` or `OptionalInt`.** `applyEdit` would then branch on
  it to reach the same answer.

### C8. An enum replaces the `boolean` of `TextEditingDidChangeNotification`

**Decision:** the structure below: a nested `enum TextEditing { STARTED, ENDED }`, with the
constructor and the accessor of that type.

- **Structure.** The message has a nested `enum TextEditing { STARTED, ENDED }`, a constructor
  that takes it, and an accessor that returns it in place of `isEditing()`.
- **Evidence.** Five posts pass a literal (`BaseTextField.java:57, 65`,
  `TextFocusDelegate.java:37, 42`, `LyricEditor.java:1145`). `isEditing()` has one reader,
  `ScoreViewController.java:281`. `UIAction.java:607` reads nothing from the message.
- **Ruled out: two message classes.** The one reader of the state
  (`ScoreViewController.java:280-282`) would become two handlers for one statement, and
  findings-2 C13 settled that the notification stays one type.

### C9. `TextFocusDelegate` is package-private

- **Structure.** `final class TextFocusDelegate`.
- **Evidence.** `ide_find_references` on `TextFocusDelegate`, `src/**`: one use,
  `BaseTextArea.java:43`, in the same package.

### C10. `TextFocusDelegate` is renamed `TextEditingFocusListener`

- **Structure.** Rename, with `relatedRenamingStrategy: "none"`.
- **Evidence.** Nothing delegates to it: it is a `FocusListener` that the area adds
  (`BaseTextArea.java:43`).

### C11. `SelectionHidingCaret` is package-private

- **Structure.** `final class SelectionHidingCaret`, with a package-private constructor.
- **Evidence.** `ide_find_references`: `BaseTextField.java:53` and `BaseTextArea.java:44` only.

### C12. Pressing the default button is one method

- **Structure.** `UIUtils.pressDefaultButton(JComponent component)` clicks the default button of
  the component's root pane, and does nothing when there is none. `NumericSpinner` and
  `AnnotationDialog.AcceptAction` call it, and `NumericSpinner.pressDefaultButton` is deleted.
  The `null` guard stays in it: a root pane can have no default button, and a component does not
  choose its window.
- **Evidence.** The same statements are at `NumericSpinner.java:109-115` and
  `AnnotationDialog.java:229-233`.
- **Ruled out: a public static method on `NumericSpinner`.** The annotation dialog's text area
  would call a spinner to accept its dialog.

### C13. The `@Nullable`s stay

- **Structure.** No change.
- **Evidence.** `BaseTextField.setText` and `BaseTextArea.setText` override JDK methods that
  accept null. In `EditFilter`, `attrs` is null for a programmatic write, the `insertString`
  and `replace` texts are what `DocumentFilter` declares, and
  `JTextComponent.replaceInputMethodText` passes a null text (`EditFilter.java:80-87`).
  `MaxLinesFilter.replaceDifference` passes `attrs` on.

### C14. The other guards stay

- **Structure.** No change.
- **Evidence.** Each has a producer. `EditFilter.java:84`: the input method, as above.
  `NonBlankGuard.java:61`: a write of an empty draft or title. `NonBlankGuard.java:84`: typed
  text that is already stripped, which must fire nothing. `DigitsFilter.java:46`
  `text.isEmpty()`: `setText("")`. `MaxLinesFilter.java:105` and `:149`: an empty replacement.
  The `NumberFormatException` catch of `NumericRange`: ten or more typed digits.

## Questions for the user

### Q1. Does the annotation text beep when it cuts a paste to its first line?

**Decision:** silent, as now (the user). No change to `SingleLineWhileUpFilter`. It stays apart
from `EditFilter`.

In the annotation dialog, while the placement allows one line only, pasting text of several lines
puts in only the first line, and the app makes no sound. The title field of Song Settings beeps
whenever it changes or refuses what was typed or pasted, and the number fields beep at a refused
character. Should the annotation text also beep when it cuts a paste to its first line?

- **Beep.** The user hears the same signal as in the title field that part of the paste did not
  go in. Structure: `AnnotationDialog.SingleLineWhileUpFilter extends EditFilter`, its
  `applyEdit` accepts `edit.withText(<first line>)` and beeps when it cut, it is installed with
  `installOn`, and `EditFilter` with `ProposedEdit`, `applyEdit` and `accept` becomes reachable
  from `ui/dialog`.
- **Silent, as now.** A cut paste gives no signal, and the other lines are simply absent.
  Structure: no change to `SingleLineWhileUpFilter`. It stays apart from `EditFilter`, whose
  `applyEdit` promises a beep when a filter alters an edit (`EditFilter.java:92`).

Not settled: *Settled promises* states the beeps of the title only, the Javadoc of the filter
states the cut and nothing about sound, and `git log -S'SingleLineWhileUpFilter'` gives no
decision about a sound.
