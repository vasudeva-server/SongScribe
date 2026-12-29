# Findings — pass 28e, step 3: unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with another root.

**Guards retired: 2**, no `@Nullable` among them (C2, C6). **Types introduced to carry an
invariant: 6**: the four key types (C1), `PollInterval` (C4) and `MusicXmlVersion` (C8). The key
types and `PollInterval` turn a wrong call, which nothing checks today, into a compile error.

## Decisions

### D1. Which type owns the rendering hints of a painter

**Decision:** B. A new `util/RenderingQuality.apply(Graphics2D)` sets all four hints, and the static
block of `TextMeasurement` calls it as every painter does. It sits in `util` beside `GraphicsState`
and `ClipScope`. The comment at `util/GraphicUtils.java:175-176` moves with the fractional-metrics
hint, and the `{@link}`s at `font/TextMeasurement.java:49` and
`ui/dialog/SongSettingsFontTab.java:120` point at the new method.

`GraphicUtils.setRenderingHints` (`util/GraphicUtils.java:160-181`) sets antialiasing, text
antialiasing, stroke control and fractional metrics. Its callers are the score painters, the
dialog previews, `SplashWindow` and `TextMeasurement` (`ide_find_references` on
`songscribe.util.GraphicUtils`). Text must be painted with the fractional metrics that it was
measured with (`:175-176`, `font/TextMeasurement.java:49`, `:86`).

- **A. `TextMeasurement.setRenderingHints(g2)`** in `font`.
  - Pro: the hint that measurement depends on is stated in the class that depends on it.
  - Con: painters that measure no text, such as
    `ui/component/score/LineOverlayComponent.java:239-240`, ask `TextMeasurement` for antialiasing
    and stroke control.
- **B. A new `util/RenderingQuality.apply(g2)`**, which `TextMeasurement` calls as every painter
  does.
  - Pro: the type is named for all four hints.
  - No real downside: `TextMeasurement` builds `SCREEN_FRC` from the graphics that it passed through
    the same method (`font/TextMeasurement.java:86-87`), so a change of the hints changes paint and
    measurement together.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. A key of `songscribe.Strings` has a type that states its arguments

**Decision:** the four key types, with the reading operation on the key. `PlainKey.get()` answers the
stored text; `UnaryKey<A>.format(A)`, `BinaryKey<A, B>.format(A, B)` and
`TernaryKey<A, B, C>.format(A, B, C)` format it. `Strings` has no `get`. A call with a computed key
is `key.get()` or `key.format(...)` (`ui/KeyDisplay.java:91-94`, `undo/OpNames.java:105`,
`ui/action/InsertLineAction.java:68`, `dom/MonthStyle.java:35`). `dom/OpName.of(String, Object...)`
(`dom/OpName.java:45`) becomes one typed overload for each arity that a caller uses; the callers at
`undo/OpNames.java:105` and `:353` pass one argument. Every message of `OptionDialogs` is already a
`LocalizedMessage` (`ui/OptionDialogs.java:78-94`, `:250-252`, `:289-291`), so its `titleKey` and
`labelKey` parameters are `PlainKey`, with no overload for each arity.

`scripts/templates/Strings.java.template` declares a sealed `Strings.Key` with four final
subclasses, each with a private constructor: `PlainKey`, `UnaryKey<A>`, `BinaryKey<A, B>` and
`TernaryKey<A, B, C>`. `ConstantClass.STRINGS.declarationWriter`
(`codegen/src/main/java/songscribe/codegen/ConstantClass.java:73-76`) reads the pattern of each
key and writes the constant of the matching type. The number of arguments is the highest
placeholder index plus one, choice sub-patterns included. A type argument is `Number` where the
pattern gives that index a `number` or `choice` format, and `Object` otherwise. The build fails
for more than three arguments or a gap in the indexes. Each key type reads itself: `PlainKey.get()`
answers the text as stored, and `format` of the others formats it. `get(String)` and
`get(String, Object...)` (`Strings.java.template:15-21`) are deleted.

Each `String` that holds a key takes its key type: the enum fields and accessors (`labelKey`,
`titleKey`, `headingKey`, `verbKey`, `nameKey`, `tooltipKey` and `key`, in `dom`, `lint`, `midi`,
`prefs/KeyedLabelStep`, `ui`), the parameters of `OptionDialogs` and its records,
`ValidationFailure`, `StartupError.Warning`, the template of `ui/KeyDisplay.java:94`, and the two
overloads of `dom/OpName.of` (`:40-47`). `CheckConstantUse` does not change.

Evidence: 678 keys, of which 620 have no placeholder, 38 one, 16 two and 4 three. No pattern
without a placeholder holds a straight apostrophe, so `PlainKey.get()` shows each as today.

Ruled out: one key type, with a check of the count at run time. A call with the wrong count of
arguments still compiles.

### C2. A `LocalizedMessage` holds exactly the arguments of its key

**Decision:** as written, with four records. The `resolve()` of each calls `key.get()` or
`key.format(...)` of C1. One private helper, `static <A> A resolved(A arg)`, replaces a nested
`LocalizedMessage` argument with its text by an unchecked cast. State at the suppression why the cast
is safe: the generator writes only `Number` and `Object` as type arguments, and a `LocalizedMessage`
is not a `Number`.

`ui/LocalizedMessage.java:39` becomes a sealed interface with one record for each key type of C1
(a plain, a unary, a binary and a ternary message), an `of` overload for each, `Strings.Key key()`
and `resolve()`. An argument that is itself a `LocalizedMessage` still resolves to its text, so
for a type argument `A` of `Object` the unary `of` takes it unchanged. The branch on
`args.isEmpty()` (`:50-52`) goes.
`src/test/java/songscribe/ui/dialog/MetronomeDialogControllerTest.java:111` is the one reader of
`key()` outside the type, and `args()` has none (`ide_find_references` on both).

Ruled out: the record with a `List<Object>` beside the typed key. Its canonical constructor is as
public as the record, so it takes any count.

### C3. A process listener stays an `Object`

`MessageCenter.addProcessListener(Object)` (`message/MessageCenter.java:62`) and
`MessageSubscription(MessageCenter, Object)` (`message/MessageSubscription.java:40`) do not
change. Every production caller passes `this`.

Ruled out: a marker interface `MessageListener`. A class that implements it with no `@Handler`
method still compiles, so it does not carry the invariant.

### C4. The times of a `Debounce` carry their unit, and cannot be transposed

**Decision:** `Debounce.rescheduling(Duration delay, Runnable action)` and
`Debounce.polling(Duration delay, PollInterval pollInterval, Runnable action)`, with
`record PollInterval(Duration length)` nested in `Debounce`. `PollTiming` is deleted: it exists only
to hold the transposable pair (`util/Debounce.java:47-48`), and its one construction is inline at
`ui/component/score/PreviewCursorHider.java:58-59`.

`rescheduling` and `polling` take these types (`util/Debounce.java:43`, `:48`). The named millisecond constants of
`ui/component/ScoreViewRefresh.java:87`, `ActivationGate.java:73` and
`score/PreviewCursorHider.java:59` become `Duration` constants.

Ruled out: two `Duration` components. A call can still transpose them.

### C5. Defect: the current year follows the calendar of the locale

`Utils.getCurrentYear` (`util/Utils.java:41-43`) reads `Calendar.getInstance()`, which answers a
Buddhist calendar in the `th_TH` locale, so the splash window shows the year plus 543. Its one
caller, `ui/component/SplashWindow.java:117`, uses `Year.now().getValue()`, and the method is
deleted.

### C6. Dead guard: the catch of `ModifierState.isMacAltPressed`

The `catch (Exception e)` that answers `false` (`util/ModifierState.java:57-60`) is deleted, with
`LOG`. `CGEventSourceKeyState` (`:39`) declares no exception, and a library that does not load
throws an `Error`, which the catch does not take. `0x8000` (`:72`) becomes a named constant for
the "key is down" bit of `GetAsyncKeyState`.

### C7. The text of an accelerator is a type of its own

A new `ui/AcceleratorText` with `static String of(KeyStroke)`, which answers the modifiers and
then the key. `getPlatformModifiersString`, `getPlatformKeyString`, `isCodeEqualToItsCharacter`
and `KEY_MASKS` (`util/Utils.java:32-37`, `:63-137`) move there, and the first two become
private. `KEY_MASKS` and the `switch` over it become a private enum of the four modifiers. Callers:
`ui/ToolTip.java:119-120`, `src/test/java/songscribe/ui/ToolTipTest.java:63`.

Ruled out: a method of `ToolTip.Section`. The text depends on the `KeyStroke` alone.

### C8. A MusicXML version is converted at the boundary

**Decision:** `MusicXmlVersion` as written. The supported version is one `MusicXmlVersion` constant,
parsed once from `MusicXmlTags.VERSION_VALUE`, not on each `checkFormat`, which tests
`fileVersion.compareTo(SUPPORTED) < 0`. Not `Semver.coerce`: it takes a version out of surrounding
text, so a damaged `version` attribute that is refused today (`io/musicxml/MusicXmlParser.java:319-320`)
would be read.

A new `io/musicxml/MusicXmlVersion`, a comparable value with `static parse(String)` that throws
`NumberFormatException`; missing trailing parts count as 0. `MusicXmlParser.checkFormat`
(`io/musicxml/MusicXmlParser.java:315-323`) parses the version of the file and compares it with
the supported version. `Utils.compareVersions` (`util/Utils.java:45-61`) is
deleted, and with C5, C7 and the deletion of `lineCount` that leaves `Utils` empty, so it is
deleted. The `catch` of `NumberFormatException` stays: a damaged file reaches it.

Ruled out: a private method of the parser that compares two `String`s. A call can transpose them.

### C9. The DPI of the main display goes to `ui/platform/MainDisplay`

`physicalDpi()`, `computePhysicalDpi` and `macPhysicalWidthMm` with the static block
(`util/GraphicUtils.java:71-130`, `:138-140`) move to a new `ui/platform/MainDisplay`.
`macPhysicalWidthMm` answers an `OptionalDouble`, empty where it answers `0` today or where the
measured width is not positive. Caller: `ui/ViewScale.java:138`.

Ruled out: `ViewScale`. It would put the CoreGraphics calls into the class that converts zoom.

### C10. The units of length go to `LengthUnit`

`CM_PER_INCH` and `MILLIMETERS_PER_INCH` (`util/GraphicUtils.java:67-69`) become constants of
`util/LengthUnit`, the first private. Readers: `util/LengthUnit.java:36`,
`dom/DocumentScale.java:47`, and `MainDisplay` of C9.

### C11. Bundled images and SVG icons get a type each

`readImageResource` (`util/GraphicUtils.java:142-158`) moves to a new `ui/BundledImages.read`,
for `ui/component/MainFrame.java:396` and `ui/component/SplashWindow.java:66`. It still answers
an image or throws. The SVG methods and `THEME_AWARE_SVG_ICON_FILTER` (`:57-65`, `:183-205`) move
to a new `ui/SvgIcons`, with `scaled(filename, size)` and `themed(filename, size)`;
`getScaledSVGIcon(FlatSVGIcon, int)` becomes private.

### C12. The round-capped strokes go to `ui/renderer/RoundStrokes`

`drawRoundedLine`, `drawPath` and `capInset` (`util/GraphicUtils.java:207-267`) move to a new
`ui/renderer/RoundStrokes`. Callers: `NoteRenderer`, `SlideRenderer`, `EndingRenderer`,
`TupletRenderer`, `ui/component/score/LineRenderer`, `InsertionMarkerOverlay`. With D1 and C9 to
C11, `GraphicUtils` is empty and is deleted.

### C13. What stays

- **`capInset`, `lengthSs == 0`** (`util/GraphicUtils.java:260`): `drawPath` allows coincident end
  points (`:230-231`), which would otherwise give `NaN` coordinates.
- **The headless test and `OptionalInt`** of `physicalDpi` (`:73-80`): a lookup that is honestly
  partial.
- **The `catch (Throwable)` of `macPhysicalWidthMm`** (`:126`): `MethodHandle.invoke` declares
  `Throwable`, and the system DPI is the answer when the measurement fails.
- **The two resource guards of `readImageResource`** (`:144`, `:150`): they turn a damaged
  install into a fatal error.
- **The null tests of the theme color filter** (`:60-63`): the filter gets no component from a
  paint with none, and `UIManager.getColor` can miss.
- **The deadline test of `PollingDebounce`** (`util/Debounce.java:121`): it is the algorithm.
- **The three null tests of `exitOnPublicationError`** (`message/MessageCenter.java:81-83`): the
  library can give none of the three.
- **The guards of `codegen`** (`ConstantClass.java:63`, `:109`) and the semver test of
  `generateVersion` (`build.gradle.kts:97`): each reads a file that a person edits.
- **`Copyable`, `LogUtils`, `ModifierState` and `songscribe.Version`** take no further type.
