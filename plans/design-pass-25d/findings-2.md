# Findings — Pass 25d, steps 2 and 3: Leaf widgets and title text

No item creates, splits, dissolves or renames a type, so this document holds both steps.

Paths are relative to `src/main/java/songscribe/`.

## Class design

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

**C1. `TitleKind` stays one type, with `songText` and `editorSection` on it.**
`TitleKind.songText(Song)` (`ui/component/score/TitleKind.java:78`) and
`TitleKind.editorSection()` (`:82`) are read only by `TitleComponent`:
`ide_find_references` on each answers one usage, `TitleComponent.java:64` and `:58`.
`TitlePreview` and `TitleText` read only `maxRenderedLines()` and `topGapViewPx()`. The
other structure is to move the two members into `TitleComponent`, as a `switch` on the
kind. What rules it out: each of the two is a function of the kind's value alone, and
`design.md`, *Extraction*, places such an operation on that type. The enum constructor
(`TitleKind.java:62`) also makes a new constant state all of them.

**C2. `TitlePreview.Content` and `TitleText.Block` stay two records.**
`Content(String text, Ss wrapWidthSs)` (`ui/component/score/TitlePreview.java:42`) is what
a dialog supplies. `Block(String text, Ss wrapWidthSs, Font font, ViewScale scale)`
(`ui/component/score/TitleText.java:53`) is what a block is drawn from. `TitlePreview.block()`
(`:58`) adds the Swing font and `ViewScale.NATURAL`, and `TitleComponent.block()`
(`TitleComponent.java:62`) builds a `Block` from the song with no `Content`. A `Block` that
holds a `Content` would make `TitleComponent` build a record of the preview to draw the
score.

**C3. `TitleText` stays a collaborator that `TitleComponent` and `TitlePreview` each hold,
not a shared superclass.** `TitleComponent` extends `ScoreComponent`
(`TitleComponent.java:35`) and `TitlePreview` extends `JComponent` (`TitlePreview.java:36`),
so the two have no common base that could hold the drawing.

**C4. `ChevronMenuButton` stays a menu of `String` labels, with no type parameter for the
item.** `ide_find_references` on `songscribe.ui.component.ChevronMenuButton` answers one
construction, `ui/dialog/AnnotationDialog.java:98`, which passes the `List<String>` of
`ConfValues.read` and a consumer of the chosen label. The label is the value there, so
nothing varies.

**C5. `ThemeAwareMatteBorder` stays one class with one color key and one line width.**
The five constructions (`ui/component/StatusBar.java:64`,
`ui/component/toolbar/MainToolbarPanel.java:52`, `:66` and `:87`,
`ui/dialog/BaseDialog.java:816`) vary only the set of sides and the key. The step 0 claims
of the record state why the constructor takes neither `Insets` nor a stock color name.

**C6. No dead member.** `ide_find_references` on each of the six types, on the four
methods of `TitleKind`, on `TickSlider.tickValue()`, on `TitlePreview.setContent` and on
`ThemeAwareMatteBorder.Side.LEFT` answers at least one production usage for each. Every
other member is private or package-private and is read in its own file.

**C7. The owners of the invariants that no type carries.**

- *The value of a `TickSlider` is a step of the enum that gave its labels.* Owner:
  `TickSlider`. Item C8 gives the form.
- *A `ThemeAwareMatteBorder` draws a line on a side or does not.* Owner:
  `ThemeAwareMatteBorder`, in its `Set<Side>`. Item C9 gives the form.
- *A title block draws at least one line.* Owner: `LineBudget` (`dom/LineBudget.java`),
  whose constructor refuses a count below 1. Item C10 gives the form.
- *A line of a title block has ink.* Decision D1.

## Unrepresentable states and placement

**Guards retired: 12**, the four `> 0` tests of item C9, and the eight of item D1: three
`@Nullable`, four `null` tests and one `isEmpty` test. **Types introduced: 0.** Item C8
gives `TickSlider` a type parameter, and item C10 uses the existing `LineBudget`.

### Decisions

**D1. `TitleText.MeasuredLine.inkViewPx` is `@Nullable`
(`ui/component/score/TitleText.java:58`), for a blank line that no producer of a block can
make.**

**Decision:** structure B, widened. (a) `TitleText.java:198` measures with `TextMeasurement.requireVisualBounds`; `MeasuredLine.inkViewPx` is not `@Nullable`; the `null` tests at `TitleText.java:64` and `:73` and the Javadoc at `:55-57` go. (b) The returns at `TitleText.java:127` and `:145` test `block.text().isBlank()` (recorded on C11); the class Javadoc (`:40-41`) and the comment at `:126` say "text with no words". The Javadoc of `MeasuredText` (`:80-83`) states why `lines` is not empty, beside the `maxRenderedLines` reason: the returns test `isBlank()`, `BalancedWrap.wrap` is empty exactly for text with no words, and `String.isBlank`, `String.strip` and the terminators of `String.lines` all rest on `Character.isWhitespace`. (c) `TextMeasurement.extraInkAbove` and `extraInkBelow` (`font/TextMeasurement.java:222`, `:235`) take a non-null `lineBounds`: the two `@Nullable`, the two `null` tests and the two `@param lineBounds` clauses (`:220`, `:233`) go, and the rest of each Javadoc stays. In `src/test/java/songscribe/font/TextMeasurementTest.java`, the two `null` (blank) line cases go, and `OvershootCase` loses `@Nullable` on `lineBounds` and in its `BiFunction`. (d) `BalancedWrap.wrap` answers an empty list for text with no words: the `lines.isEmpty()` block (`ui/component/score/BalancedWrap.java:73-75`) goes, and the two `@invariant` clauses at `:49-51` become `@invariant the result is empty exactly when {@code text} holds no words` and `@invariant no line in the result is empty`. In `src/test/java/songscribe/ui/component/score/BalancedWrapTest.java`, the three cases that expect `List.of("")` expect `List.of()`, and each description says "yields no line".

`TextMeasurement.visualBounds` (`font/TextMeasurement.java:177`) returns `null`
only for empty text. `BalancedWrap.wrap` gives an empty line only for text with no words
(its `@invariant` clauses), and `TitleText` returns before it measures when the text is
empty (`:127`, `:145`). So the `null` needs text that is not empty and holds only white
space. The four producers of `Block.text`:

- `TitleComponent.java:64`, title: `SongMetadata.numberedTitle()`, from a `SongTitle`,
  whose constructor refuses text with no visible text (`dom/SongTitle.java`, compact
  constructor);
- `TitleComponent.java:64`, subtitle: `SongSubtitle.text()`, which is empty when the raw
  text has no visible text (`dom/SongSubtitle.java`, `@invariant`);
- `ui/dialog/SongSettingsTitleTab.java:166`: `numberedTitle(cleanedTitle())`, where
  `cleanedTitle()` is `SongTitle.cleanedText`, empty or with visible text on every line,
  and a number adds the words of the number;
- `SongSettingsTitleTab.java:170`: `getSongSubtitle().text()`, as the second.

`Block.text` and `TitlePreview.Content.text` are `String`, so the compiler does not hold
any of this.

- **A. Leave it.** `MeasuredLine` keeps the `@Nullable` and the two `null` tests
  (`TitleText.java:64`, `:73`), and `TextMeasurement.extraInkAbove` and `extraInkBelow`
  take the `null`. `TitleText` then draws any `String`. *Con:* three branches that no
  producer reaches, each of which returns 0, so a producer that begins to pass blank text
  gets a block with height and no ink, and nothing reports it.
- **B. Measure with `TextMeasurement.requireVisualBounds`** (`font/TextMeasurement.java:199`)
  at `TitleText.java:198`. `inkViewPx` is then not `@Nullable`, and the two `null` tests go.
  *Con:* `TitlePreview.Content` is a public record with a `String` (`TitlePreview.java:42`),
  so a dialog that passes `" "` compiles, and `requireVisualBounds` then ends the
  application with a fatal error, where the block draws nothing today.
  B also retires the two `null` branches of `TextMeasurement.extraInkAbove` and
  `extraInkBelow`, and the empty-line branch of `BalancedWrap.wrap`:
  `ide_find_references` on each of the two methods of `TextMeasurement` answers one
  production call (`TitleText.java:96`, `:100`), which passes `inkViewPx`, and on
  `BalancedWrap#wrap` one production call (`TitleText.java:193`).
- **Ruled out: a type for the text of a block**, which holds "empty, or visible text on
  every line". It does not retire the check. The step from that invariant to "no line is
  empty" passes through `TextRule.hasVisibleText`, `String.strip` in
  `BalancedWrap.wrapSegment`, and the `isEmpty` test of `visualBounds`, and
  `visualBounds` still returns a `@Nullable` that `TitleText` must settle with A or B.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

**C8. `TickSlider` takes the enum of its steps, and its property holds a step.**

**Decision:** as below, with the constants held in one field, `private final E[] steps`,
taken once from `stepType.getEnumConstants()` (which copies the array at each call). The
view reads `steps[getValue()]`, and the labels and the maximum of the slider come from the
same array. The class Javadoc (`ui/component/TickSlider.java:34`), "whose value is the
index of a stop", states the step.
`TickSlider(@Nullable String[] labels)` (`ui/component/TickSlider.java:54`) and
`Property<Integer> tickValue()` (`:85`) become:

```java
public class TickSlider<E extends Enum<E> & SliderStep> extends JSlider {
    public TickSlider(Class<E> stepType)
    public Property<E> step()
}
```

The view reads `stepType.getEnumConstants()[getValue()]` and writes
`setValue(step.ordinal())`, and the constructor reads each label from `SliderStep.label()`.
`ui/dialog/PreferencesDialog.java:319-321` becomes `new TickSlider<>(PlaybackVolume.class)`
and its two siblings, and `:350-368` becomes three calls of
`bindBidirectional(Prefs.property(key), slider.step())` with no `Transform`, the form of
`:340-343`. `SliderStep.labels` and `SliderStep.atPosition` (`prefs/SliderStep.java:37`,
`:51`) then have no caller and are deleted: `ide_find_references` on `SliderStep` answers
`PreferencesDialog.java:319-321`, `:355`, `:361` and `:367` as their only usages.

*Evidence.* All three constructions pass `SliderStep.labels(X.class)`, and all three
bindings pass `new Transform<>(X::ordinal, position -> SliderStep.atPosition(X.class,
position))`. *What rules out the index:* the three `Transform` expressions are one
expression written three times, and a call site that pairs `volumeSlider` with
`PlaybackTempo.class` compiles. `atPosition` then throws
`ArrayIndexOutOfBoundsException`, or answers a wrong constant when the two enums have the
same count. *What rules out a `Function<E, @Nullable String>` for the labels, with no
bound on `SliderStep`:* each call site then passes `SliderStep::label`, the same argument
three times, and `SliderStep` (`prefs/SliderStep.java:31`) is by its own Javadoc the notch
of a slider.

**C9. `ThemeAwareMatteBorder` holds the set of sides, not four widths.** The fields
`top`, `left`, `bottom` and `right` (`ui/component/ThemeAwareMatteBorder.java:42-45`)
become one field `Set<Side> sides`, set with `Set.copyOf(sides)`. `paintBorder` fills one
rectangle of `LINE_WIDTH_VIEW_PX` for each side in the set, by a `switch` on the side.
`getBorderInsets` passes `widthViewPx(side)` for each of the four sides to `insets.set`,
where `widthViewPx` (`:56`) is an instance method that reads the field. The four tests
`top > 0`, `left > 0`, `bottom > 0` and `right > 0` (`:64`, `:68`, `:72`, `:76`) go.
*What rules out the four `int`s:* each holds only 0 or `LINE_WIDTH_VIEW_PX` (`:49-52`,
`:57`), so each is a yes or no in an `int`, and `top > 0` reads back the membership that
the constructor had in `sides`. `design.md`, *Types replace tests*, asks for an enum over a
bare `int` that selects a mode.

**C10. `TitleKind` takes a `LineBudget`, not an `int`.** The constructor parameter
`int maxRenderedLines` (`ui/component/score/TitleKind.java:62`) becomes `LineBudget`, the
constants pass `SongTitle.LINE_BUDGET` (`dom/SongTitle.java:40`) and
`SongSubtitle.LINE_BUDGET` (`dom/SongSubtitle.java:32`), which becomes public as the other
is, and `maxRenderedLines()` (`:71`) returns the `lines()` of the budget. *Evidence.*
`TitleText.MeasuredText.topInkPaddingViewPx` and `bottomInkPaddingViewPx`
(`ui/component/score/TitleText.java:96`, `:100`) call `lines.getFirst()` and
`lines.getLast()` with no test, and `:194` cuts the list to `maxRenderedLines()`. *What
rules out the `int`:* `TitleKind(0, …)` compiles, and `getFirst()` then throws
`NoSuchElementException` for every text that is not empty. Two Javadocs state the limit in
place of a type (`TitleKind.java:69`, `TitleText.java:82-83`). `LineBudget` refuses a
count below 1 in its constructor, and both constants already pass the `MAX_LINES` that
each budget is made of.

**C11. What stays: the empty-text returns of `TitleText`**
(`ui/component/score/TitleText.java:127`, `:145`).

**Decision:** the two returns stay, and each tests `block.text().isBlank()`.

Producers reach them: a song with no
subtitle gives `""` at `TitleComponent.java:64`, and a `TitlePreview` holds
`new Content("", new Ss(0))` (`TitlePreview.java:46`) until the first `setContent`.

**C12. What stays: `TitlePreview` starts with empty content, and `setContent` replaces
it.** Empty text is the value of "no subtitle" (`dom/SongSubtitle.java`, `@param text`),
not a mark of absence, and C11 shows that the wrap width of an empty block is not read.
A constructor that takes the first `Content` is the other structure. What rules it out:
`SongSettingsTitleTab` builds each preview in a field initializer (`:97`, `:103`), before
the properties that the content is computed from have a value (`:166-173`), so the first
content would be the same empty one, written at the call site.

**C13. What stays: `@Nullable Memo memo`** (`ui/component/score/TitleText.java:114`), with
its test at `:188`. It is honestly partial: a cache holds nothing before the first
measurement.

**C14. What stays: the test of `lastReportedValue`**
(`ui/component/TickSlider.java:78`). Its producer is Swing, which reports the end of a drag
with an unchanged value, as the comment at `:77` states, and `TickSlider` cannot prevent
that.

**C15. What stays: the `null` label of a step** (`ui/component/TickSlider.java:66`). It
is honestly partial: `SliderStep.label()` (`prefs/SliderStep.java`) is `@Nullable` for a
notch that is left unmarked. After C8 the test reads the label of the constant, and the
`@Nullable String[]` parameter is gone.

**C16. What stays: `@Nullable Component c`** in `paintBorder` and `getBorderInsets`
(`ui/component/ThemeAwareMatteBorder.java:61`, `:82`). The signature is that of
`javax.swing.border.AbstractBorder`, and neither method reads the parameter.

**C17. What stays: `topGapViewPx` as a `switch` on the kind**
(`ui/component/score/TitleKind.java:87-92`), not a value of the constructor.

**Decision:** the `switch` stays. A constructor argument that is a function of the scale,
the form of `songText`, is also sound, and neither has a real downside: the `switch`
expression is exhaustive by the compiler, as a constructor argument is, so the code has no
flaw.

The 0 of `TITLE` is a gap of no size, not a mark of absence.

**C18. What stays: `sideViewPx` of `ChevronMenuButton` is not final and has no
initializer** (`ui/component/ChevronMenuButton.java:58`). `updateUI` (`:83`) sets it at
each change of the look and feel, and the comment at `:56-57` states why an initializer
breaks it.

**C19. No operation moves.** The target has no `*Utils` or `*Helper` type. The two static
helpers that are named for their caller, `SliderStep.labels` and `SliderStep.atPosition`,
are deleted by C8.
