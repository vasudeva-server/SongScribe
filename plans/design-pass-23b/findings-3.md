# Design Pass 23b — Step 3: Unrepresentable states and placement

Guards and `@Nullable`s retired: 0. Types introduced to carry an invariant that code checks or trusts
at runtime: 2 (`OtherValueComboBox.Row` in C1, `ConfList` in C3).

All paths are under `src/main/java/songscribe/ui/dialog/` unless a path says otherwise.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. Defect: a tempo description `Other…` opens the prompt. The rows of `OtherValueComboBox` are typed

**Decision:** `OtherValueComboBox` extends `JComboBox<Row>`, with a nested `sealed interface Row`,
`record Value(String text)` and `enum Command { OTHER }`. The `(none)` row is `Value("")`, the last row
is `Command.OTHER`, only `Command.OTHER` opens the prompt, and the combo offers `Property<String>
value()`, which `TempoSection` reads and `OtherValueController.commit` writes. `isValueInUse` stays. A
stored description `(none)` keeps its own row, which shows the text that the file holds:
`Value("")` and `Value("(none)")` are distinct values.

`OtherValueComboBox.setSelectedItem` finds the command row by text:
`comboModel.getIndexOf(text) == otherIndex()` (`OtherValueComboBox.java:132-134`).
`TempoSection.setTempo` writes the stored description through it (`TempoSection.java:164`). A file
whose tempo description is `Other…` (`label.other`) therefore opens the prompt when the dialog
populates, and the description is not selected, so OK can write `(none)` over it. This contradicts
"no text comparison decides whether the user picked a command or a value" (`:45-46`).

- Nested `sealed interface Row`, with `record Value(String text)` and `enum Command { OTHER }`. The
  class extends `JComboBox<Row>`. The `(none)` row is `Value("")`, and the last row is
  `Command.OTHER`. `setSelectedItem` opens the prompt only for `Command.OTHER`, so no stored text can
  equal it. `toString` of each row gives the displayed text, which the key selection of Swing reads.
- The combo offers its value as a `Property<String> value()`, a view on the combo itself. Writing a
  text adds a `Value` row when none is equal, and selects it. `TempoSection.java:107` takes this in
  place of `Controls.selectedItem`, and `OtherValueController.commit` writes through it. No caller
  clears the selection, so the getter requires a selected `Value` and throws otherwise.
- `isValueInUse` stays on the combo and still compares displayed text.
- Ruled out: `JComboBox<Object>` with strings and one enum constant for `Other…`. Its con:
  `Controls.selectedItem` (`ui/binding/Controls.java:107`) then answers `Property<Object>` at
  `TempoSection.java:107`, and each reader casts.
- Ruled out: `TempoMarking.DESCRIPTION_RULE` refuses the two labels. Its con: `songscribe.dom` then
  knows localized labels of the UI, and a file that holds such a description loses it.

### C2. `DialogOps` can only be made from one controller

`DialogOps` states "assembled by `DialogController.ops()` and nowhere else"
(`DialogOps.java:37-38`), but it is a public record (`:53`), so any code can build a bundle that
mixes controllers or routes `commit` past `validate`.

- `DialogOps` becomes a `public final class` with the same five accessors. Its one constructor is
  package-private and takes a `DialogController<I, O>`, from which it takes all five components,
  the copy of `read` and the one call of `removal()` included. `DialogController.readCopy` moves
  into it, and `ops()` is `return new DialogOps<>(this)`. Every instance that can be made is then
  whole and of one controller. It stays function references with no receiver that a dialog can reach
  (C8 of step 2).
- `ide_find_references` on `DialogOps`, `src/test`, answers one type use and no construction.
- Ruled out: the record. Its con: the canonical constructor of a public record is public, so the
  sentence of `:37-38` is kept by nothing.

### C3. `ConfValues` becomes a closed enum of the shipped lists

**Decision:** `enum ConfList { ANNOTATIONS, TEMPOS, TEMPO_CHANGES }`, each constant with its resource
name, and `List<String> read()`. The combo and the section take the values already read, not the
lists. `TempoDialog.Subject` holds `List<ConfList>` and answers the description values, the lists read
and concatenated in order. `TempoDialog` passes them to
`TempoSection(mainFrame, prompt, bindings, List<String> descriptions)`, which passes them to
`OtherValueComboBox(mainFrame, prompt, List<String> values)`. The constructor of the combo loses its
`@throws` and its `/conf` wording. `AnnotationDialog` reads `ConfList.ANNOTATIONS`.
`AnnotationDialog.ANNOTATION_FILE` and `ConfValues.java` are deleted. `OtherValueComboBoxTest` and
`TempoSectionTest` pass literal lists, and `src/test/resources/conf/test-choices` is deleted.

`ConfValues.read(String fileName)` exits the application for a name that the installation does not
hold (`ConfValues.java:46-52`). The names are a known finite set: `annotations`
(`AnnotationDialog.java:76`), `tempos` and `tempochanges` (`TempoDialog.java:49-50`).

- The throws for a missing and an unreadable resource stay, in `ConfList`: a damaged installation
  reaches them.
- Ruled out: `OtherValueComboBox` and `TempoSection` take `List<ConfList>`. Its con: a test can build
  them only from a shipped list, so an edit of that list changes what the test checks
  (`OtherValueComboBoxTest.java:43`, `TempoSectionTest.java:50`), and the combo, a fixed list of
  values plus `Other…`, is coupled to where the values come from.
- Ruled out: the `String`. Its con: a misspelled name compiles and exits the application when the
  dialog opens.

### C4. `requireValid` exists only where an OK button reads it

`requireValid` and `valid` are on `BaseDialog` (`BaseDialog.java:82`, `:100`), and
`BaseDialog.Tab.requireValid` (`:458-460`) offers them to every tab. `ide_find_references` on `valid`,
production, answers one reader, `StandardDialog.java:100`. A rule stated in `PreferencesDialog`, or
in one of its three tabs, compiles and does nothing.

- `validityConditions`, `valid` (now private) and `requireValid` move to `StandardDialog`.
  `BaseDialog.Tab.requireValid` is deleted. `StandardDialog` gets
  `protected abstract class ValidatingTab extends Tab` with `requireValid`, and
  `SongSettingsTitleTab`, the one tab that states a rule (`SongSettingsTitleTab.java:157`), extends
  it. Its constructor already takes the `SongSettingsDialog` (`:131`).
- `guides/conventions/dialogs.md:31` names `ValidatingTab` as the tab that has `requireValid`.
- Ruled out: the tab offers its condition and `SongSettingsDialog` requires it. Its con: a dialog
  that adds the tab and leaves out the call compiles, and OK stays enabled on a blank title.
- Ruled out: leave it on `BaseDialog`. Its con: the silent drop above.

### C5. `okButton` is private, and the OK label is a hook

`okButton` is `protected final` (`StandardDialog.java:79`). Its one reader outside the class is
`MarkDialog.java:57`, which sets the text. A subclass can also set its enablement, which the binding
to `valid` owns (`StandardDialog.java:100`).

- `okButton` becomes private. `StandardDialog` gets `protected String okButtonLabel(I values)`, which
  answers the OK text, and `loadValues` reads `values` once, sets the label from the hook and calls
  `populate`. `MarkDialog` overrides the hook as `final`, with Add or Modify.
  `MarkDialog.populate` and `populateControls` are then one method: its subclasses implement
  `populate`. "and decides what the buttons say" (`StandardDialog.java:169`) is deleted.
- Ruled out: a `protected final` setter of the text. Its con: each subclass of `MarkDialog` can call
  it and replace the label that `MarkDialog` owns for the family.

### C6. `getDefaultButton` and `hasButtons` of `StandardDialog` are `final`

`ide_search_text` for `(getDefaultButton|hasButtons)\(\)` answers overrides in `StandardDialog` only
(`StandardDialog.java:131`, `:150`). A subclass that overrides one gets an OK button that Enter does
not press, or the padding of a dialog without buttons.

### C7. The value of the prompt stays a `String`

`OtherValueController.validate` and `commit` take the text as "already known to be non-blank"
(`OtherValueController.java:57`, `:72`). `gather` has one caller, `commitOnOk`
(`StandardDialog.java:192`), which runs only from the OK button, and OK is disabled while the
normalized text is empty (`OtherValueDialog.java:59`).

- `String` stays, and so does the condition of `OtherValueDialog`. The `""` of
  `OtherValuePrompt.normalizer` stays: it is the empty text that `TextRule.clean` answers, not a
  stand-in for a missing value.
- Ruled out: a `record` that refuses empty text in its constructor. Its con: `gather` would make it
  under the same condition, so it adds a throwing check that no caller reaches.

### C8. `OtherValuePrompt` and `ValidationFailure` stay

**Decision:** `OtherValuePrompt` and `ValidationFailure` stay as they are.

- `OtherValuePrompt(String title, String label, UnaryOperator<String> normalizer)` is the parameter
  record, with one construction (`TempoDialog.java:73-77`). Ruled out: a wrapper type each for title
  and label. Its con: each crosses the next boundary as a `String` (`OtherValueDialog.java:54`, `:58`),
  so a wrapper is unwrapped at once and carries no invariant.
- `ValidationFailure(String titleKey, LocalizedMessage message)` has two components that cannot be
  transposed.

### C9. The other guards and `@Nullable`s stay

- `DialogOps.remove` and `DialogController.removal()` (`DialogOps.java:58`,
  `DialogController.java:105`): a dialog with no Remove, tested at `StandardDialog.java:114`.
- The `null` of `DialogController.validate` (`:60`) and of the `validate` component
  (`DialogOps.java:56`): no failure (D1 of step 2).
- The `@Nullable Copyable` bounds of `I`, and `values == null` in the copy of `read`
  (`DialogController.java:133`): the input of an Add.
- `@Nullable Object` of `OtherValueComboBox.setSelectedItem` (`:130`): the signature of `JComboBox`.
- The barred tests of `OtherValueComboBox` (`:166`, `:235`, `:270`): the user reaches each one.
- `verifier != null` with its `instanceof JComponent` (`StandardDialog.java:138-141`): the focus
  owner can be any component, with or without a verifier.
