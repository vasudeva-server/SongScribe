# Design Pass 23g — Step 3: Unrepresentable states and placement

Paths with no directory are in `src/main/java/songscribe/ui/dialog/`.

## Decisions

### D1. `SongSettingsDialog.shownFonts`, the carrier of the roles that no tab edits

**Decision:** Structure A. The field stays, seeded with `DocumentFonts.defaultFonts()` and set
in `populate`, and `gatherFonts` applies the three tabs' rows to it.

`SongSettingsDialog.shownFonts` starts as `DocumentFonts.defaultFonts()`
(`SongSettingsDialog.java:92`), gets the song's fonts in `populate` (`:115`), and is the base
that the three tabs apply their rows to in `gatherFonts` (`:135-136`). Its only work is to
carry `FontKey.BANGLA` and `FontKey.FOOTNOTE`, which no row edits, from the input to the
output. `StandardDialog.commitOnOk` calls `gather()` with no argument.

**Structure A — as today.** A field that `populate` sets, seeded with the default fonts.

- Pro: `SongSettings` stays the one type of the input and the output (step 2).
- Con: until the first `populate` the field holds a plausible wrong answer, the built-in
  Bangla and footnote fonts, that a `gather` would write over the song's. No caller reaches
  that state, because `StandardDialog.loadValues` runs before an OK is possible, but no type
  says so.

**Structure B — the output carries only the edited roles.** The dialog answers the metadata
and a font for each of the six edited roles, and `SongSettingsController.commit` applies them
to `song.getFonts()`. `shownFonts` is deleted.

- Pro: the dialog carries no font that it does not show, and no seed exists.
- Con: the input and the output are two types again, and `wouldChange` and `validate` must
  each apply the chosen fonts to the song's before they can compare or measure.

**Structure C — `StandardDialog` hands `gather` the values that it showed.** `gather(I shown)`.

- Pro: no dialog keeps its own copy of what it was shown.
- Con: `StandardDialog` must then hold the values in a field that is unset from construction
  to `loadValues`, so the deferred state moves into the base class of every dialog, most of
  which have no use for it.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

Yield: two guards retired (C4). No type is introduced to carry an invariant; C1 deletes the
record `LyricsFontChange`, and C5 and C7 put existing types where raw values are.

### C1. The lyrics-font rule moves to `LyricEditFitCalculator`

**Structure.** `public static boolean fontFits(Song song, Script script, Font candidate)` on
`songscribe.layout.LyricEditFitCalculator`, with the body of
`SongSettingsController.lyricsFit` (`SongSettingsController.java:106-132`). It reads the
current font as `song.getFonts().getFont(FontKey.LYRICS)`. The record `LyricsFontChange`
(`:45`) is deleted, and `validate` (`:70-84`) calls the new method with the lyrics font of
the values.

**Evidence.** The rule names no dialog: it is a function of a song, a script and a font. The
calculator's class Javadoc is this question, whether a widening edit still fits, and `judge`
states the same clause as `lyricsFit`: a line that overflows before the change never refuses
it. The record exists only so that two `Font` values cannot be swapped, and the current one
is always the song's.

**Ruled out.** *In the controller, as today*: the one clause about an overflowing line is
then stated in two classes. *On `Song`*: `songscribe.dom` would depend on the layout solver.

### C2. `SongSettingsController` overrides `wouldChange`

**Structure.** `wouldChange(SongSettings values)` answers `!values.equals(currentSettings())`,
where a private `currentSettings()` answers `new SongSettings(song.getMetadata(),
song.getFonts())` and `read` uses it too. The comment in `commit` (`:93-94`) is deleted.

**Evidence.** `guides/conventions/dialogs.md` puts the comparison in `wouldChange`. Today an
OK that changes nothing runs `validate`, which passes for an equal lyrics font, and then
`commit`, where `Song.change` records nothing for an equal value. The app acts the same.

**Ruled out.** *`SingleValueController`*: the input holds more than the value that is written.

### C3. `SongSettingsInput` holds an unmodifiable list

**Structure.** A compact constructor does `lyricWords = List.copyOf(lyricWords)`.

**Evidence.** `copy()` answers `this` (`SongSettingsInput.java:46-48`), which the `Copyable`
bound of `DialogController.read` relies on to keep the dialog off the document's objects.
`Song.lyricWords` answers a mutable `ArrayList`. `ide_find_references` on it answered one
production caller, `SongSettingsController.read`.

**Ruled out.** *A copy in `Song.lyricWords`*: the record would still accept a mutable list.

### C4. `ScoreTextPreview` sets itself up, and its two guards are deleted

**Structure.** The constructor of `ScoreTextPreview` sets the background, the foreground and
`setOpaque(true)`, which the loop at `SongSettingsFontTab.java:90-96` does now. The loop is
deleted, and so are `if (isOpaque())` (`:144`) and the `font == null` return of
`getPreferredSize` (`:167-169`).

**Evidence.** The class is private to the tab, which builds two instances and makes both
opaque. The tab's constructor binds the font of each (`:98-100`), and a binding writes when
it is registered. No layout can ask either preview its size before that: a preview gets a
parent only in `initContents`, which runs from `createTabbedContent`, after the tab's
constructor.

### C5. The width of a preview row is a `ViewPx`

**Decision:** the structure below, and `lineWidth` starts as the `ViewPx` of zero width, as the
`int` field starts at `0` today (`SongSettingsTitleTab.java:240`). It is a seed of the kind that
C11 keeps: the binding at `:195-196` writes it when it is registered, before any layout.

**Structure.** `FixedWidthPreviewRow` holds `private ViewPx lineWidth`, set by
`setLineWidth(ViewPx)`. `lineWidth(Ss)` of the tab answers
`ViewScale.NATURAL.toViewPx(lineWidthSs)`, the two bindings are `WritableValue<ViewPx>`, and
only `paddedWidthViewPx` takes `sizePx()`.

**Evidence.** `SongSettingsTitleTab.java:193-196`, `:225-227`, `:259-262`: a `ViewPx` is
unwrapped to an `int` and passed as `WritableValue<Integer>`.

**Ruled out.** *The `int`, as today*: the setter accepts any integer, a length in another
unit included.

### C6. The digits of a year have one name

**Structure.** `PartialDate.YEAR_DIGITS`, used by `parseYear`, by `Stated.yearText` and by
`SongSettingsDateInputRow` in place of `MAX_YEAR_CHARS`.

**Evidence.** The number four is stated at `PartialDate.parseYear` (`\d{4}`), at
`Stated.yearText` (`%04d`) and at `SongSettingsDateInputRow.java:59`.

### C7. The word-count spinner model has its own type

**Structure.** The field `takeFirstWordsSpinnerModel` is a `SpinnerNumberModel`, and
`takeTitleFromLyrics` reads `getNumber().intValue()`, with no cast.

**Evidence.** `SongSettingsTitleTab.java:101-102` and `:400`.

### C8. The date of a row is assembled in the row

**Structure.** `SongSettingsDateInputRow.shownDate` stays.

**Evidence.** It turns the text of one field and the choices of two combos into a
`PartialDate`. The one domain rule in it, a day that the month does not have, is already
`PartialDate.ofDayInMonth`. `ide_find_references` on that method answered one production
caller, this one.

**Ruled out.** *A factory on `PartialDate` from a year, a `@Nullable Month` and a `@Nullable
Integer`*: it admits a day with no month, which the factory would have to drop or refuse,
and it has one caller.

### C9. The `@Nullable`s that stay

- `MonthChoice.month` and `DayChoice.day` (`SongSettingsDateInputRow.java:66`, `:83`): the
  list entry that means "none" is a choice that the user makes. No other value means it.
- `PersonVerifier.clearDateOutOfRange` (`SongSettingsAttributionTab.java:480`): there is
  honestly nothing to tell.
- `SongSettingsController.validate`: the signature of `DialogController`.

### C10. The guards that stay

Each rejects a value that the user can produce.

- The equal-font return of the rule that C1 moves: an OK that changes only the title.
- `FontSettingRow.choose`, `!chosen.equals(seed)` (`FontSettingRow.java:165`): the user
  closes the chooser with no change.
- `SongSettingsDateInputRow`: the reset of month and day on an invalid year (`:143-148`), of
  the day on no month (`:150-155`), the null tests of `daysInChosenMonth` and `shownDate`, the
  `contains` test of `offerDays` and of `getDate`, and `isDateInRange` in
  `clearDateOutOfRange`: an empty, partial or out-of-range date.
- `SongSettingsAttributionTab.getWordsDate` and the `differentDate` test of
  `clearDateOutOfRange`: the box is unchecked.

### C11. What gets no type

- `FontSettingRow.Names`, `SongSettingsDateInputRow.Names` and `ColumnLabelKeys` keep their
  `String` components: each is the record that names the values at its one kind of call.
- The seeds that `populate` replaces, `wrapWidthSs` of zero and `hasTranslation` of false,
  stay: each is the start value of a property that a binding reads while the dialog is built,
  and no OK can read it.
