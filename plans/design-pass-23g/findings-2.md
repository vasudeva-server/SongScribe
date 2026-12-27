# Design Pass 23g — Step 2: Class design

Paths with no directory are in `src/main/java/songscribe/ui/dialog/`.

Items D1, D2, C2 and C3 create, dissolve or rename a type, so this document covers step 2
only, and step 3 has its own document.

## Decisions

### D1. The value types of the dialog: `SongSettingsInput`, `SongSettingsOutput`, `LyricsContext`

**Decision:** Structure C. Rename `SongSettingsOutput` to `SongSettings`: `record
SongSettings(SongMetadata metadata, DocumentFonts fonts)`. The input is `record
SongSettingsInput(SongSettings settings, Ss lineWidthSs, List<String> lyricWords, boolean
hasTranslation) implements Copyable<SongSettingsInput>`. Delete `LyricsContext`, and its line in
`guides/subsystems/lyrics.md:30`. `SongSettingsController extends
DialogController<SongSettingsInput, SongSettings>`, and `SongSettingsDialog extends
StandardDialog<SongSettingsInput, SongSettings>`.

`SongSettingsInput` (`SongSettingsInput.java:37`) is `(SongMetadata metadata, DocumentFonts
fonts, Ss lineWidthSs, LyricsContext lyrics)`. `SongSettingsOutput`
(`SongSettingsOutput.java:34`) is `(SongMetadata metadata, DocumentFonts fonts)`.
`LyricsContext` (`LyricsContext.java:30`) is `(List<String> words, boolean hasTranslation)`.

Facts that every structure below rests on:

- The pair `(SongMetadata, DocumentFonts)` is declared twice, as the first two components of
  the input and as the whole of the output. The Javadoc of each record calls the other its
  half.
- The two components of `LyricsContext` have no reader in common. `words` is read only at
  `SongSettingsTitleTab.populate` (`SongSettingsTitleTab.java:405`), and `hasTranslation` only
  at `SongSettingsAttributionTab.populate` (`SongSettingsAttributionTab.java:453`). The one
  place that builds it is `SongSettingsController.read` (`SongSettingsController.java:63`).
  `ide_find_references` on `songscribe.ui.dialog.LyricsContext` answered two Java usages:
  that line, and the component of `SongSettingsInput`.
- `guides/subsystems/lyrics.md:30` lists `LyricsContext` as a member type of the lyrics
  subsystem.

**Structure A — as today.**

- Pro: `SongSettingsInput` has four components, which the signature rule of
  `.claude/rules/java.md` (*More than four parameters*) permits.
- Con: `LyricsContext` is no concept. Its Javadoc defines it by its consumer ("the two things
  Song Settings needs to know"), and no code reads it as a whole: each tab takes one component
  out of it, at the two lines above.
- Con: the pair that the dialog edits has two declarations, so
  `SongSettingsController` cannot state "the values say what the song holds" as one
  comparison of two values of one type.

**Structure B — dissolve `LyricsContext` into the input.** `SongSettingsInput(SongMetadata
metadata, DocumentFonts fonts, Ss lineWidthSs, List<String> lyricWords, boolean
hasTranslation)`.

- Pro: no type that is defined by its consumer.
- Con: five components. The call `new SongSettingsInput(...)` at
  `SongSettingsController.java:59` then breaks the rule *More than four parameters: a `record`
  parameter object is required* of `.claude/rules/java.md`.
- Con: the pair is still declared twice.

**Structure C — one type for the pair, and the input holds it.** `SongSettingsOutput` is
renamed `SongSettings`: `record SongSettings(SongMetadata metadata, DocumentFonts fonts)`,
with the `@param fonts` clause it has. The input becomes `SongSettingsInput(SongSettings
settings, Ss lineWidthSs, List<String> lyricWords, boolean hasTranslation)`. `LyricsContext`
is deleted, and its line leaves `guides/subsystems/lyrics.md`. The controller is a
`DialogController<SongSettingsInput, SongSettings>`, the dialog a
`StandardDialog<SongSettingsInput, SongSettings>`, and `SongSettingsTitleTab` extends that
dialog's `ValidatingTab`.

- Pro: the pair has one declaration, four components hold the input, and no type is defined
  by its consumer.
- Pro: the three read-only facts (`lineWidthSs`, `lyricWords`, `hasTranslation`) are then
  exactly the components of the input that are not `settings`, which is what the Javadoc of
  `SongSettingsInput` says in prose today.
- No real downside. `SongSettings` is the value that the Song Settings dialog edits, and no
  type of that name exists under `src/main/java/songscribe`.

### D2. `SongSettingsLayout`, a static bag

**Decision:** Structure A. `SongSettingsPreviewPadding` is a final class that extends `JPanel`,
with constructor `(JComponent preview, Insets padding)`. `SongSettingsPreviewRow` is a
top-level class, not final, that extends `JPanel`. `SongSettingsPreviewSection` is a final class
that extends `TitledSection`, with constructor `(JComponent preview)`. `TitledSection` loses
`final`. `SongSettingsLayout` is deleted.

`SongSettingsLayout` (`SongSettingsLayout.java`) has a private constructor, two static
factories and one nested class:

- `createPreviewWrapper(JComponent preview, Insets border)` answers a `JPanel` that pads the
  preview in the preview's own background color. Callers:
  `SongSettingsFontTab.java:118` and `:140`, and `createPreviewSection`.
- `createPreviewSection(JComponent preview)` answers a `TitledSection` titled *Preview* that
  holds one such wrapper. Callers: `SongSettingsTitleTab.java:212` and
  `SongSettingsAttributionTab.java:241`.
- `PreviewRow`, a page-colored row that centers one preview. It is built at
  `SongSettingsAttributionTab.java:240`, and `SongSettingsTitleTab.FixedWidthPreviewRow`
  extends it.

The record's *Findings claimed* states what pass 23a settled for such parts: a labeled row is
a `LabeledField`, a gap is a `Gap`, and a titled block is a `TitledSection`. Each is a type
that is built, not a method of another class.

**Structure A — three component types, and no bag.**

- `SongSettingsPreviewPadding`, a final `JPanel` in its own file, whose constructor takes
  `(JComponent preview, Insets padding)` and does what `createPreviewWrapper` does.
- `SongSettingsPreviewRow`, the nested `PreviewRow` as a top-level class in its own file. It
  is not final, because `FixedWidthPreviewRow` extends it.
- `SongSettingsPreviewSection`, a final class that extends `TitledSection`, whose constructor
  takes `(JComponent preview)` and does what `createPreviewSection` does. `TitledSection`
  (`TitledSection.java:30`) loses `final` for it.
- `SongSettingsLayout` is deleted.

- Pro: each concept has a type with a name, as the parts that pass 23a settled have.
- No real downside. `TitledSection` and its constructors are package-private and it overrides
  nothing, so the loss of `final` exposes it only to `ui/dialog`.

**Structure B — as today.**

- Pro: `TitledSection` stays final.
- Con: `SongSettingsLayout` names no concept. Step 3 treats such a class as a finding, and
  its contents have no owner to move to: two of the three are a `JPanel` and a
  `TitledSection` with no type of their own.
- Con: the Javadoc of `PreviewRow` must name `SongSettingsTitleTab.FixedWidthPreviewRow` to
  say what it is, because the base class is nested in a bag and the subclass in a tab.

## Confirmations

**Decision:** confirmed as written.

### C1. `SongSettingsController` holds what it edits, not the `MainFrame`

**Structure.** The constructor becomes `SongSettingsController(Song song, Script
activeScript)`, and the fields are those two. `getScoreView` and `getSong` are deleted.
`SongSettingsOpenAction` (`ui/action/SongSettingsOpenAction.java:50`) reads the song and the
active script from the frame's score view in its factory, and passes them.

**Evidence.**

- The field is `MainFrame` (`SongSettingsController.java:49`). Every use of it is
  `mainFrame.getScoreView()`, for `getSong()` and `getActiveScript()` (`:56-63`, `:73-80`,
  `:106-112`).
- A controller serves one opening: the Javadoc of `DialogController` states it, and
  `DialogOpenAction.open` (`ui/action/DialogOpenAction.java`) calls the factory for each
  opening. The dialog is modal, so the song and the active script of the opening do not
  change under it.
- The sibling controllers hold what they edit: `SongTempoController(Song)`
  (`SongTempoController.java:32`) and `KeyChangeDialogController(KeyChangeSite,
  LyricMeasurement)` (`KeyChangeDialogController.java:48`).
- `SongSettingsControllerTest.controllerFor` (`src/test/java/songscribe/ui/dialog/SongSettingsControllerTest.java:201-208`)
  builds a mock environment only to make `frame.getScoreView().getSong()` answer the song.

**Ruled out.**

- *The `MainFrame`, as today.* The controller can then reach every part of the window, and
  `validate` and `commit` look the song up again on each call, although one opening has one
  song.
- *A `ScoreView`.* The controller reads two values of it. The unit test would still need a
  mock `ScoreView` to supply a `Song` and a `Script` that it already has.

### C2. `FontSettingRow` is the editor of one font role, and owns its font

**Structure.** `FontSettingRow` becomes a final class that extends `JPanel`.

- Constructor: `FontSettingRow(MainFrame mainFrame, Bindings bindings, Spec spec)`, with
  `record Spec(JLabel caption, FontKey fontKey, Names names)` and
  `record Names(String description, String choose, String reset)`. A static factory
  `Spec.captionedFont(FontKey, Names)` supplies the caption
  `Strings.DIALOG_SONG_SETTINGS_FONT`, which four of the six rows use.
- The row holds a private `ValueProperty<DocumentFont>`, seeded with `fontKey.builtInFont()`,
  and its own description label. It binds the label's text to the font on `bindings`, which
  is the one route that writes the label. Choose and Reset write the property as today.
- Its members for a tab: `ObservableValue<DocumentFont> font()`, which a preview binds to;
  `void show(DocumentFonts fonts)`, which sets the font of its role; and
  `DocumentFonts applyTo(DocumentFonts fonts)`, which answers `fonts` with the font of its
  role.
- Deleted: the static `create` overloads, `createFontDescriptionLabel`, the static `describe`
  as a member that a tab reads, the type `DescriptionLabel`, `ButtonNames`, and in each tab
  the label field, the `ValueProperty<DocumentFont>` field and the label binding of each role.
- `SongSettingsDialog` gets a name constant for the description label of each of the five
  roles that have none, beside `TITLE_FONT_LABEL`.
- Each tab holds its rows as fields. `SongSettingsAttributionTab` then builds the two caption
  labels of its font section (`columnLabels`, `:338-339`) as a field, before the rows.

**Evidence.** Each of the six roles states its `FontKey` in four places, and each tab repeats
the same five statements for each role:

| | seed | `Spec` | `populate` | `withChosenFonts` |
|---|---|---|---|---|
| `SongSettingsTitleTab` | `:150-151` | `:289`, `:320` | `:407-408` | `:337-341` |
| `SongSettingsAttributionTab` | `:157`, `:159` | `:348`, `:364` | `:454-455` | `:379-380` |
| `SongSettingsFontTab` | `:68`, `:70` | `:109`, `:131` | `:206-207` | `:212-213` |

Nothing connects the four. A tab can seed a property from one role, hand the row another for
Reset, fill it from a third and write it to a fourth, and the compiler accepts it. The label
binding `Widgets.labelText(label), font, FontSettingRow::describe` is written six times
(`SongSettingsTitleTab.java:191`, `:193`, `SongSettingsAttributionTab.java` in the
constructor, `SongSettingsFontTab.java` in the constructor).

**The invariant and its owner.** One role has one key, for the seed, for Reset, for the read
and for the write. The row owns it, because the row already holds the key for Reset.

**Ruled out.** *The factory, as today.* The tab owns the font and the label of each role, so
the key is stated four times with nothing to hold them equal, and three tabs repeat the same
statements. The Javadoc of `FontSettingRow` defends the split with "a second route would fire
only when the font is chosen through this row". That holds only while the tab owns the
property: a row that owns it has one route, the binding.

### C3. `SongSettingsDateInputRow` is the row, and nothing adds it to a container

**Structure.** `SongSettingsDateInputRow` extends `JPanel`, with a left-aligned `FlowLayout`
with no gaps. The constructor becomes `(Bindings bindings, Names names, Supplier<PersonYears>
years, JLabel yearLabel)`, and adds the three labeled fields. `addTo` is deleted, and so are
the two panels that the tab builds for it. `SongSettingsAttributionTab` builds the year
labels before the rows: the pair of `columnLabels` for *Year* and *Place* (`:317`) becomes a
field.

**Evidence.** `addTo(JComponent panel, JLabel yearLabel)` adds three fields to a panel of the
caller. `ide_find_references` on `SongSettingsDateInputRow#addTo` answered two callers,
`SongSettingsAttributionTab.java:277` and `:323`. Each builds the same panel for it first:
`new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0))` with `setAlignmentX(LEFT_ALIGNMENT)`
(`:275-276`, `:319-320`). The record's *Findings claimed* states what pass 23a settled: no
method takes a container to add a row to.

**Ruled out.** *A method that answers a new panel, `JPanel row(JLabel yearLabel)`.* A second
call moves the same three controls out of the first panel, and nothing in the signature says
that it may be called once.

### C4. `SongSettingsDialog.Section.FONT` is dead

**Structure.** Delete the constant `FONT` (`SongSettingsDialog.java:81`) and its case in
`show` (`:106`).

**Evidence.** `ide_find_references` on `songscribe.ui.dialog.SongSettingsDialog.Section#FONT`
answered one usage, the case in `show`. No caller opens the dialog at the Fonts tab. The same
query on `Section#ATTRIBUTION` answered a caller,
`ui/component/score/LineComponent.java:565`.

### C5. What stays

- **The three tabs share no interface for `populate` and the gathering.** Each `populate`
  takes the whole input, but what each tab answers differs: the title tab a number, a title
  and a subtitle, the attribution tab an `Attribution`, the fonts tab nothing but fonts.
  *Ruled out: an interface with `populate` and a gather method.* It has one caller,
  `SongSettingsDialog`, which must still name each tab to assemble the `SongMetadata`
  (`SongSettingsDialog.java:123-130`), and pass 23a refused an interface over `BaseDialog.Tab`
  for the same reason.
- **The three previews stay three classes**: `TitlePreview`, the private
  `AttributionPreviewWidget` and the private `ScoreTextPreview`. *Ruled out: one preview
  type.* Each typesets through the code that the score uses for that text, `TitlePreview`
  through the title layout, `AttributionPreviewWidget` through `TextBlock` and
  `AttributionRenderer`, and `ScoreTextPreview` through plain lines with the score's
  rendering hints. A common type would hold only the background color.
- **`SongSettingsDialog.Section` stays nested and names a part of the song, not a tab.**
  `TitleKind.editorSection` answers it, as the record's *Findings claimed* states, and
  `TITLE` and `SUBTITLE` land on two fields of one tab.
- **`PersonVerifier` stays an inner class of `SongSettingsAttributionTab`.** It reads both
  date rows and both names, which only the tab holds.
- **`SongSettingsController` extends `DialogController`, not `SingleValueController`.** Its
  input holds more than the value that it writes.
- **`SongSettingsInput` implements `Copyable` and answers itself.** The bound of
  `DialogController` requires it, and every component is immutable.
- **`FixedWidthPreviewRow` stays a nested class of `SongSettingsTitleTab`.** Only the title
  tab has a row that is one score line wide.
