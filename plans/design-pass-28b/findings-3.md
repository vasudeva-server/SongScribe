# Design Pass 28b, step 3: unrepresentable states and placement

Paths are under `src/main/java/songscribe/` unless stated.

**Guards retired: 2**, none of them a `@Nullable`: the two empty-input guards of *The action
command of the three actions is a literal* and *The capital of the duration text belongs to the
status bar*.

**Types introduced to carry an invariant: 0.** *Balanced wrapping takes its width as `ViewPx`* gives
an invariant to a type that exists.

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### The action command of the three actions is a literal, and `toKebabCase` is deleted

`ui/action/AboutOpenAction.java:46`, `PreferencesOpenAction.java:38` and
`SongSettingsOpenAction.java:47` call `ActionPresentation.named(name).withCommand(…)` with `"about"`,
`"settings"` and `"song-settings"`, as every other action does. `namedWithKebabCommand`
(`ui/action/ActionPresentation.java:55-60`), `StringUtils.toKebabCase` (`util/StringUtils.java:56-63`),
`NOT_ALPHA_NUM_PATTERN` (`:35`) and `PLUS_MINUS_PATTERN` (`:39`) are deleted. With them go the guard
`input.isEmpty()` (`:57`), the second replacement, which matches nothing that the first left, and the
change of case in the default locale.

Evidence: `ide_find_references` on `StringUtils#toKebabCase` gives the one call in
`ActionPresentation.java:59`, and on `ActionPresentation#namedWithKebabCommand` the three actions
above. The command today is made from the localized name (`strings.properties:5,218,219`), so it is
not a fixed identifier, and each name that ends in `…` gives a command that ends in `-`. The tests read
a command through `getActionCommand()` (`src/test/java/songscribe/e2e/AppDriver.java:428,449`), and a
text search for the three derived strings finds no literal use.

Ruled out: a private derivation in `ActionPresentation`. Its command changes with the language of the
interface.

### The capital of the duration text belongs to the status bar

`capitalizeSentence` (`util/StringUtils.java:45-54`) becomes a private method of
`ui/component/StatusBar` that puts the first letter of the duration text in upper case and leaves the
rest. The guard `input.isEmpty()` (`:46`) and the `toLowerCase()` of the rest (`:52`) are deleted.
`toUpperCase()` stays in the default locale, because the result is text for display.

Evidence: the one caller is `StatusBar.getDurationText` (`ui/component/StatusBar.java:151-154`). Its
input always holds `ElementType.label()`, which starts with or contains the word of the category, so
it is never empty. Every word of those labels is lower case in `strings.properties:437-456,675-676`,
so the second change of case changes nothing, and in a language with capitalized nouns it would
damage the text.

Ruled out: a member of `ElementType`. The dots are the element's, not the type's, and the capital is a
property of the place where the text is shown.

### The suggested file name belongs to `SongMetadata`

`SongMetadata` gets `suggestedFileName()`: the title on one line, without diacritics, after the number
in three digits when the song has one. `ScoreView.getSuggestedFileName`
(`ui/component/ScoreView.java:658-668`) is deleted, and `ui/component/MainFrame.java:1046` calls the
record. `stripDiacritics` and `DIACRITICS_PATTERN` (`util/StringUtils.java:31-33,65-68`) become
private members of `SongMetadata`. `stripLinefeeds` and `LF_PATTERN` (`:41,70-72`) are deleted: the
record replaces the line feed of the title with a space itself, with `String.replace`. The invariant:
both inputs of the name, the number and the title, are components of this record.

A song with a number and an empty title gets the number alone. Today the format `"%03d %s"`
(`ScoreView.java:666`) leaves a space at the end, and the saved file is named `012 .musicxml`.

Evidence: `ide_find_references` on `stripLinefeeds`, `stripDiacritics` and `getSuggestedFileName` gives
one production caller each; on `DIACRITICS_PATTERN`, only `stripDiacritics`.

Ruled out: `util/FileUtils` (row `28c`), which would take a rule about a song's metadata into a bag of
path functions. A private method of `ScoreView`, because the result depends on no state of the view.

The question for the user below decides what this member does with a character that a file name cannot
hold. Its place is the same with every answer.

### `INDEX_NOT_FOUND` is deleted

`util/FileUtils.java:47,61` compare with `-1`, and `io/LineIO.java:86,165` do the same. `-1` needs no
named constant by the rules of this project, and the JDK gives none. The constant
(`util/StringUtils.java:28-29`) is deleted.

Evidence: `ide_find_references` on `StringUtils#INDEX_NOT_FOUND` gives those four uses.

Ruled out: a constant in each of the two classes, which is two copies of one JDK value.

### `StringUtils` is deleted

After the four items above it holds no member. `record.md` and row `28c` of the register, which names
`StringUtils.INDEX_NOT_FOUND`, hold the only other mentions. `util/StringUtilsTest` is in *Target*;
`src/test/java/songscribe/util` holds no such file now.

### `FileUtils.getPathWithoutExtension(File)` is dead

`util/FileUtils.java:54-56` is deleted. Evidence: `ide_find_references` on
`songscribe.util.FileUtils#getPathWithoutExtension(File)` gives no reference. The `String` overload
stays for `ui/component/MainFrame.java:895`.

### Balanced wrapping moves to `ui/component/score`

`util/BalancedWrap.java` moves to `ui/component/score`, and the class and `wrap` become
package-private. The invariant that its owner holds: how a title and a subtitle are set, which is
`TitleText`'s subject.

Evidence: `ide_find_references` on `BalancedWrap#wrap` gives `ui/component/score/TitleText.java:200`
and `BalancedWrapTest`, which moves with it.

Ruled out: `util`, which names no domain. `layout` and `font`, where the class would be public for one
caller in another package.

### Balanced wrapping takes its width as `ViewPx`

**Decision:** `wrap` takes `ViewPx maxWidth`, but `MeasureKey` keeps the rounded `int
lineWidthViewPx`. `measure` runs from `draw` (`TitleText.java:157`), and a key over the `double` of a
`ViewPx` misses the memo for widths that round to the same pixel. `TitleText` passes the `ViewPx` only
at the miss (`:200`).

`wrap(String text, FontMetrics metrics, ViewPx maxWidth)`. It rounds with `sizePx()` once, on entry,
as `TitleText.java:191` does now, and `WordWidths` holds `int maxWidthViewPx`. `TitleText` passes
`scale.toViewPx(block.wrapWidthSs())` on as it is, and `MeasureKey` (`:110`) holds the `ViewPx`.
The behavior does not change.

The paint-path rule of `guides/conventions/spatial-units.md` does not forbid it: `toViewPx` already
makes the record at `:191`, and the call passes that instance on.

Ruled out: `PixelDistance`, which would admit a document-pixel width beside metrics of a zoomed font.

### The line feed has one constant

**Decision:** as written, and `dom/CreditedName.java:47` uses the constant too. `BalancedWrap` cannot
reach a package-private constant of `dom`: its `LINE_FEED_PATTERN` (`util/BalancedWrap.java:45`) is
deleted, and it splits with `text.lines()`, which gives the same result because a blank segment gives
no line (`:95-97`).

`TextRule.LINE_FEED` (`dom/TextRule.java:58`) becomes package-private. `LineBudget`
(`dom/LineBudget.java:38`, a second copy), `Annotation.LINE_SEPARATOR` (`dom/Annotation.java:53`, a
third), `SongTitle` (`dom/SongTitle.java:63`) and `SongSubtitle` (`dom/SongSubtitle.java:44`) use it.
The type that owns the line break (step 2, decision 3) owns the character that a cleaned text holds for
it.

### `removeUnstorableCharacters` becomes private

`dom/TextRule.java:171` is private. The Javadoc links to it in `TextRule` (`:37,133,146`),
`dom/Annotation.java:33` and `dom/TempoMarking.java:27` say instead what is removed: the characters
that an XML 1.0 document cannot hold. `TextRuleTest` checks the same characters through
`PLAIN.clean`. `"\r"` is then expected as a line feed, which is what every text of a song holds.

Evidence: `ide_find_references` on `TextRule#removeUnstorableCharacters` gives three calls inside
`TextRule`, the Javadoc links and `TextRuleTest.java:64,66`. The package access serves the test only.

It stays on `TextRule`: each of its three callers is there.

### `LineBudget` keeps its validating constructor

**Decision:** it stays. The value is a count and selects no mode, so no closed type applies.

The guard `lines < 1` (`dom/LineBudget.java:41-43`) stays. Step 2 decided that `SongTitle` and
`SongSubtitle` each declare a value of the type, and a record over a count cannot exclude 0.

Ruled out: an enum of the two budgets. It moves the limit of the title and of the subtitle out of the
types that state them, into the type that folds lines.

### `MAX_LINES` stays beside each budget

**Decision:** it stays. The con of the budget alone is not `{@value}`: `SongSubtitle.LINE_BUDGET`
(`dom/SongSubtitle.java:32`, private) would become public for `TitleKind.java:52`, which publishes a
`foldWhileEditing` that no subtitle field calls.

`SongTitle.MAX_LINES` and `SongSubtitle.MAX_LINES` stay, and each budget is built from its constant, so
the number is stated once. `ui/component/score/TitleKind.java:42,52` and
`ui/dialog/SongSettingsTitleTab.java:83` need a count of rows, not a fold.

Ruled out: the budget alone, read as `LINE_BUDGET.lines()`. The Javadocs that quote the number
(`SongTitle.java:51`, `TitleKind.java:40,48`) could then not use `{@value}`.

### The check-then-convert pairs stay

- `ui/dialog/AnnotationDialog.java:121` asks `Annotation.hasText` to enable the button while the user
  types, and `gather` calls `Annotation.of` when the dialog is accepted. These are two moments, and the
  constructor enforces the rule at the second.
- `TempoMarking.TextOnly.accepts` (`dom/TempoMarking.java:70`) stays: `ide_find_references` gives the
  constructor, `io/MetronomePrint.java:44` and `ui/dialog/TempoSection.java:148`, and the last needs a
  predicate with no value.

Ruled out: a factory that returns `null` for no text. It does not replace either predicate.

### The six bare cleaned strings stay as they are

The four texts of `dom/Song.java` (setters at `:324-346`), `Attribution.place` and the description of a
`TempoMarking` each have one writer or a compact constructor, and each names its `TextRule` there.
"Cleaned" is enforced by the holder (step 2, decision 1, option A). "A line holds no line break" in
`Attribution.Lines` and `Annotation` is met by `TextRule.visibleLines`, which each uses to make its
lines.

### What else stays

- **`@Nullable`:** `TextRule`, `LineBudget`, `BalancedWrap` and `StringUtils` hold none. Among the
  holders, `SyllableText.from` (`dom/SyllableText.java:38`) and `Annotation.from`
  (`dom/Annotation.java:108`) are honestly partial: a raw text can have nothing to show.
- **`TextRule.clean`** (`dom/TextRule.java:118`): the early `""` is the result for a text of invisible
  characters that `strip()` leaves, such as a zero-width joiner. It is not a guard.
- **`BalancedWrap`** (`:95-97,105-107`): the empty result for a blank segment is part of the wrap of
  any string, and `BalancedWrapTest` derives from it.
- **Patterns:** every pattern of the text rule is private. No caller applies a rule itself.
  `TextRule.withLineFeeds` stays public for `ui/component/InputUtils.java:220`.
- **`SongTitle`** holds no filter for an empty line any more. `LineBudget.fold` gives only lines with
  visible text, and each cleans to a text that is not empty.
- **`Annotation.holdsLineBreak` and `hasText`** stay as the annotation's questions, answered by
  `TextRule` (step 2).

## Questions for the user

### What name does Save suggest for a title that holds a slash or another such character?

**Decision:** a space (the user). `SongMetadata.suggestedFileName()` puts one space in place of each
run of white space and of the characters `/ \ : * ? " < > |`, and strips the result, so the name has
no space at an end and no run of spaces.

For a song that was never saved, the save window suggests the title as the file name, after the song
number. A line break in the title becomes a space. A slash is not changed, and the window reads it as a
folder boundary: for the title "AC/DC" the name field shows "DC", and the window is pointed at a folder
"AC". The same question covers the other characters that a file name cannot hold on Windows or macOS
(`\ : * ? " < > |`).

(Evidence for the slash: `ui/dialog/PlatformFileDialog.showSaveDialog` passes `new File(name)` to
FlatLaf's `SystemFileChooser`, whose macOS provider takes `getName()` as the name and `getParent()` as
the folder.)

- **A space**, as for a line break: "AC DC". Pro: one rule with the line break. Con: "and/or" reads
  "and or".
- **A hyphen:** "AC-DC". Pro: the two parts stay visibly joined. Con: a title that ends in "?" gets a
  hyphen at the end of its name.
- **Removed:** "ACDC". Pro: nothing is added to the title. Con: words joined by a slash run together.

Every answer is built in `SongMetadata.suggestedFileName()` of *The suggested file name belongs to
`SongMetadata`*.
