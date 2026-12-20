# Findings 3 — Unrepresentable states and placement in the reader header

**Counts.**

- **Guards retired: 14, and 4 `@Nullable` declarations.** Of the 14 guards, three do not depend on a
  decision: `identification == null` (`HeaderMapper.java:164`, confirmation 6), the hand check
  `lineWidthSs.value() <= 0` (`:218`, confirmation 1) and the throw of `DocumentFonts.getFont`
  (confirmation 13). The other 11 retire under **Decision 1 = A**:
  `miscellaneous != null` (`:174`), `defaults == null` (`:189`), `pageLayout == null` (`:195`),
  `lineWidthSs != null` (`:198`), `wordFont != null` (`:205`), `!lyricFonts.isEmpty()` (`:211`),
  `creditTypes.isEmpty()` (`:242`), `creditWords == null` (`:255`), `creditWords != null` (`:257`,
  `:298`) and `family == null || sizeText == null` (`:376`). The four `@Nullable` declarations retire with
  the same decision: the return of `lastCreditWords` (`:289`), the parameter of `readAttributionOffset`
  (`:297`) and the two components of `FontAttributes` (`:367`).
- **Types introduced: 3.** `LineWidth` carries an invariant that the code checks by hand at runtime
  today (confirmation 1). `TextReader` carries one that nothing checks today: every constant of the
  three vocabulary enums is routed (confirmation 4). `FontSize` carries one that nothing checks today,
  and exists only under **Decision 2 = A**.

## Decisions

### 1. What the reader does with an element that SongScribe always writes and the file lacks

**Decision:** A, a decision of structure that `guides/subsystems/musicxml.md` (no fallback for a
construct the writer never emits) and *Marks SongScribe never writes* in the register settle. The
streaming writer between the two ends (`git show 215959c0b^:…/MusicXmlHeaderWriter.java`) also writes
`<miscellaneous>`, `<page-width>`, `<word-font>`, `<lyric-font>` with family and size, and every credit
with its `<credit-words>`, unconditionally. A file older than `843bd09a3` has no `<identification>`, so
`SoftwareProvenance.check` refuses it as foreign; `MIN_VERSION` is not what excludes it. Close-out adds
the header elements to the parenthesis of *Marks SongScribe never writes*.

The elements: `<miscellaneous>`, `<defaults>`, `<page-layout>`, `<page-width>`, `<word-font>`,
`<lyric-font>`, the `<credit-type>` and the `<credit-words>` of a `<credit>`, and the `font-family` and
`font-size` of a font element.

Evidence that every file of every SongScribe states them: the writer of today always writes
`<miscellaneous>` (the loop over `FontKey.values()`, `HeaderBuilder.java:200`), `<page-width>`
(`:245`), `<word-font>` (`:261`) and `<lyric-font>` (`:267`), and writes a `<credit>` only with both its
`<credit-type>` and its `<credit-words>`, which carry `font-family` and `font-size`
(`HeaderBuilder.addCredit`, `:329`). The first header writer, `843bd09a3`
(`git show 843bd09a3:src/main/java/songscribe/io/musicxml/MusicXmlWriter.java`), does the same:
`writeDefaults` wrote `<page-width>`, `<word-font>` and `<lyric-font>` unconditionally, `writeCredit`
wrote `<credit-type>` and `<credit-words>` together with the font attributes, and
`writeMiscellaneousFields` returned early only for an empty map, which never happens because it always
put the lyrics source and the sub-attribution font. `v1.0` is the first tag that holds that commit
(`git tag --contains 843bd09a3`), and `SoftwareProvenance.MIN_VERSION` is 2.0.0. The only producer of a
file without one of these elements is a hand edit.

- **A. The reader refuses the file as damaged**, through `ProxyMusicAccess.require` (which exists,
  `ProxyMusicAccess.java`, and throws `DamagedDocumentException`) and `firstJaxbValue`. The 11 guards
  and the 4 `@Nullable` of the **Counts** retire. `FontAttributes` becomes `(String family, …)` with no
  absent state, `mapCredit` reads one `<credit-type>` and one `<credit-words>` that exist, and the
  `lineWidth` parameter of `HeaderMapper.read` has no reader. The settled promise nearest to this one is
  *Marks SongScribe never writes* in `plans/design-pass-register.md`: "an absent value that SongScribe
  always writes … The app does not open it with the mark dropped." It names body values; this decision
  extends it to the header, so the contracts step lists it in *Domain promises decided*. Con: a
  hand-edited file that lacks one of these elements opens today, with the default or the caller's
  value, and would show the "Invalid format" alert. No file that SongScribe wrote does. The removal of
  the `lineWidth` parameter along its chain (`SongMapper.map` `:34`, `MusicXmlReader.read` `:53`
  and `:58`, `SongFileLoader.loadMusicXml` `:146`) belongs to `16d2` and `16e`, which take the later
  position in the map's order; this pass only stops using it.
- **B. The reader skips the absent element, as it does today.** The 11 guards and 4 `@Nullable` stay,
  each with the sentence that says it is reached only by a hand-edited file. Con: a file without
  `<page-width>` takes the line width the caller passes (`ScoreView.java:317`, from
  `PageModel.getDefaultLineWidthSs`), and the next save writes that width as if the file had stated it;
  a `<credit>` without `<credit-words>` reads as an empty text, so a hand edit that removes the words
  of the subtitle drops the subtitle with no report. Both cases are a file that SongScribe never
  wrote, which the settled promise above refuses everywhere in the body.

### 2. Where "a font size is in range" lives

**Decision:** A, corrected. `DocumentFonts` owns "every font of a document has a size in
`FontSize.MIN`..`FontSize.MAX`": both `withFont` overloads and `defaultFonts` go through `FontSize`, and
the `withFont(FontKey, Font)` overload (`DocumentFonts.java:77`, six dialog call sites) converts
`font.getSize()`. The chooser's bounds move from `SizePane` to `FontSize`. `ViewIO` is the legacy `.mssw`
reader: an out-of-range size there takes its path for a malformed size (`ViewIO.java:83-87`, a warning
and the built-in default). The MusicXML reader refuses it as damaged; step 4 lists that promise in
*Domain promises decided*. The defaults are `src/main/resources/conf/system-defaults.json`, not
`conf/system-defaults.json`.

Today `font-size` is converted by `(int) Math.round(parseDoubleOrThrow(...))` (`HeaderMapper.java:381`)
and by `parseIntOrThrow` (`:393`), and reaches `DocumentFonts.withFont(FontKey, String, int)` with no
range check. The only range in the code is the font chooser's, `SizePane.MIN_FONT_SIZE` 6 and
`MAX_FONT_SIZE` 128 (private, `SizePane.java:47-48`, `FONT_SIZE_BOUNDS`). The built-in sizes are 14 to
32 (`conf/system-defaults.json`). A size of 0 or below gives a font whose line metrics are 0 or
negative: `new Font("Dialog", 0, 12).deriveFont(0f)` answers a line height of 0.0, and `deriveFont(-3f)`
answers -3.53 (measured with a one-file Java program, headless). `InstalledFonts.createFont` passes
the size on with `deriveFont((float) size)` and checks nothing.

- **A. A `FontSize` type in `songscribe.font`.** A record of the whole-point size whose constructor
  throws `IllegalArgumentException` outside `MIN`..`MAX`, with the two bounds moved from `SizePane`.
  `DocumentFonts.withFont(FontKey, String, FontSize)` replaces the `int` overload;
  `HeaderMapper` converts through confirmation 2 and refuses a damaged file as it does for `LineRest`.
  The other producers adopt it in the same change: `ViewIO.java:118` (`stringFont.size`, the view
  file, which has the same unchecked path today) and `SizePane`, which takes its bounds from the type.
  Con: none that breaks a call site; the three adopters are `HeaderMapper`, `ViewIO` and `SizePane`.
- **B. The walk checks the range and `DocumentFonts` is unchanged.** Con: the range then has a second
  home beside `SizePane`'s private one, and `ViewIO.java:118` passes any size to the same
  `withFont` overload, so a view file with size 0 reaches `deriveFont(0f)`.
- **C. No range** (today). Con: a file with a font size of 0 or a negative one opens, and the lyric or
  title box is measured at a height of 0 or below (the measurement above); SongScribe never writes
  such a size, because the chooser offers 6 to 128.

If A or B is taken, the promise "a file whose font size is outside 6 to 128 is refused as damaged"
is new, and the contracts step lists it in *Domain promises decided*. The nearest settled promises are
*Spacing* in the register (a line rest below one staff space and a non-positive line width are refused).

## Confirmations

**Decision:** confirmed as written, except items 1, 2, 3, 4, 8 and 13, which the advisor check
corrected and which carry their own line.

### 1. `LineWidth`, a new value type beside `LineRest`, owns "the line width is positive"

**Decision:** as written. `PageModel` converts at the boundary: `getDefaultLineWidthSs` returns
`LineWidth` and is renamed `getDefaultLineWidth`.

**Type introduced.** `songscribe.dom.LineWidth`, `record LineWidth(Ss valueSs)`, whose constructor
throws `IllegalArgumentException` unless the value is finite and greater than 0 (the check is
`!(Double.isFinite(v) && v > 0)`, so NaN and infinity fail as `LineRest`'s `!(v >= MIN)` fails NaN).
It is the type of the `StoredLayout` component `lineWidth`, of `StoredLayout.ofNewSong`'s parameter,
and of the line width that the callers pass: `Song(Ss)` (one production caller, `SongDocument.java:74`),
`SongFileLoader.load` (one, `ScoreView.java:317`), `LegacySongLoader.read` and
`PageModel.getDefaultLineWidthSs`, the source of both (`ide_find_references`). `Song.getLineWidthSs()`
keeps returning `Ss`.

**Retires** `applyLineWidth`'s `lineWidthSs.value() <= 0` (`HeaderMapper.java:218`) and the comment in
`StoredLayout`'s Javadoc ("must be positive"), which the type now states. Findings 2, item 6 decided the
owner; this fixes the form.

**What rules out the other forms.** `Ss` stays the type of every other spatial value, so a subtype of it
is not possible (it is a record); a check inside `StoredLayout`'s constructor cannot tell a stated
width from the fallback, which findings 2, item 6 already ruled out. The one sound form is a record that
validates itself, as `LineRest` does.

**Evidence.** `ide_find_references` on `StoredLayout` answers two constructions in production:
`StoredLayout.java:32` and `HeaderMapper.java:132`.

### 2. `DocumentValidation` gains the conversion of a stated value that its domain type refuses

**Decision:** placement as written; the signature is
`static <V, T> T convert(TagName tag, V stated, Function<? super V, T> domainType)`, called with the
constructor (`LineRest::new`, `LineWidth::new`, `FontSize::new`), so the value is stated once.

**Move.** `HeaderMapper.applyLineRest` (`:227-235`) holds a `try { new LineRest(x) } catch
(IllegalArgumentException) { throw corrupt("<{}> out of range: {}", …) }`. `LineWidth` adds a second
copy of this shape, and `FontSize` (Decision 2 = A) a third, so the pattern becomes one member of
`DocumentValidation`: `static <T> T convert(TagName tag, Object stated, Supplier<T> domainValue)
throws DamagedDocumentException`. Its contract is domain-defined: a stated value that the type for it
refuses is a damaged document, which names the element and the value. `DocumentValidation` owns every
other refusal of a damaged value (`requireTrue`, `parseIntOrThrow`, `requireFinite`).

**What rules out the other placement.** A private method of `HeaderMapper`: the walk would then state a
rule about what a damaged document is, which `DocumentValidation` states for each other refusal, and
`MeasureMapper` and `NoteMapper` would copy it when a body type refuses a value.

### 3. `constantOrThrow` moves to `DocumentValidation`

**Decision:** refused. `LyricsSource` and `MusicSource` are written with `.name()`
(`HeaderBuilder.java:191-192`) and read with `Enum.valueOf`, against the mapping rule of
`guides/subsystems/musicxml.md`. Each gets a mapping read through `MusicXmlLookup`, with the tokens the
files hold today, and `constantOrThrow` is deleted.

**Move.** `HeaderMapper.constantOrThrow` (`:438-449`) is the conversion of a stated text to a constant
of a closed enum, refusing an unknown one. `Enum.valueOf(` has this one occurrence in the source
(`ide_search_text`). It becomes `DocumentValidation.constantOrThrow(Class<E>, TagName, String)`, beside
`parseIntOrThrow`, the conversion of a stated text to an `int`, and takes the `TagName` of the element.
No real downside: it keeps no state of the walk (it takes the field's `token()`).

### 4. `TextReader`: the exhaustiveness of the three routings is carried by a switch expression

**Decision:** the cause is the disabled check. `build.gradle.kts` turns on
`error("MissingCasesInEnumSwitch")` beside `error("NullAway")`; the three switches stay, no type is
introduced, and every enum switch statement in the codebase gets the check (a switch that is partial on
purpose says so with `default -> {}`). `TextReader` is the form only if Error Prone cannot turn the
check on.

**Type introduced.** `@FunctionalInterface interface TextReader { void read(String text) throws
SAXException; }`, package-private in `io.musicxml`. Each of the three routings becomes a method that
returns the reader of a constant through a switch **expression** with no `default`, which javac requires
to be exhaustive:

- `creatorReader(CreatorType)` for `applyCreator` (`:306-319`);
- `miscellaneousReader(MiscellaneousField)` for `applyMiscField` (`:321-364`), whose sixteen font
  constants return one reader, `text -> fontFieldTexts.put(field, text)`;
- `creditReader(CreditType)` for the `switch` of `mapCredit` (`:265-286`), whose eight display-only
  constants return a shared `TextReader.IGNORED`.

Findings 2, item 2 states the invariant that no type carries: javac does not check a `switch`
statement over an enum, and `build.gradle.kts:153` sets `disableAllChecks = true`, so a constant added
to the vocabulary for the writer compiles unrouted and its value is dropped on a load with no report.

**What rules out the other forms.**

- *Per-constant data on the vocabulary enums* (a `Reading` that each constant of `CreditType` and
  `MiscellaneousField` names, as each states `fontKey` and `style`). It moves the problem: the walk then
  switches over `Reading`, a statement, and a new `Reading` constant is unrouted in the same way. The
  24 constants of `MiscellaneousField` also name as many reading kinds as there are cases today.
- *An exhaustiveness test.* It is not a type, and the suite is dormant between changes
  (`~/.claude/guides/design.md`, *The testing floor*), so a constant added without a test run compiles
  and loses data.
- *Keyed lookups* are ruled out in findings 2, item 2.

### 5. One conversion for `font-size`, in one method (defect)

**Defect.** The same value is read two ways: `applyFont` accepts a decimal (`(int) Math.round`, `:381`)
and `applyFontFields` accepts only an integer (`parseIntOrThrow`, `:393`). A `font-size` of `12.5`
opens through `<defaults>` and a credit, and refuses through `<miscellaneous>`. Every writer writes an
integer (`String.valueOf(font.getSize())` in `HeaderBuilder.buildMiscellaneous`, `buildDefaults` and
`addCredit`; the writer of `843bd09a3` wrote `String.valueOf(font.getSize())` too), so a decimal is a
file that SongScribe never wrote.

**Fix.** One method of the walk reads a font size, with `parseIntOrThrow`. The three sites that read
`font-family` and `font-size` from `FormattedText`, `EmptyFont` and `LyricFont` (`:206`, `:213`, `:258`)
pass the two strings to one method that builds `FontAttributes`; with Decision 1 = A it requires both,
and with Decision 2 = A it converts to `FontSize`. A decimal size is then refused, which the contracts
step lists in *Domain promises decided*.

### 6. The guard `identification == null` (`HeaderMapper.java:164`) is dead and is deleted

`MusicXmlParser.parse` (`:133-135`) takes the `<software>` of the root's `<identification>` and passes
it to `SoftwareProvenance.check`, which throws `ForeignSoftwareException` for an absent value
(`SoftwareProvenance.check`, the `matcher == null` branch). `ide_find_references` on
`SoftwareProvenance#check` in production answers that one call. A document with no `<identification>`
never reaches `HeaderMapper`.

### 7. What stays: the lookups that answer `null` for an unknown token

`creatorType == null` (`:310`), `field == null` (`:325`) and `creditType == null` (`:250`) return
without reading the element, and `XmlToken.forToken` is `@Nullable` (`XmlToken.java`). They stay, as a
lookup that can miss: `SoftwareProvenance.check` admits a file of a newer minor or patch version
(`SoftwareProvenance.java`, Javadoc: "A newer minor or patch version passes"), and a SongScribe of a newer
minor version can write a `<creator>`, a `<miscellaneous-field>` or a `<credit-type>` that this one does
not define. Dropping an unknown one is the promise to that file.

### 8. What stays: `applyFontFields` writes a font only for a role that states both fields

**Decision:** corrected under Decision 1 = A. A role with neither of its two `FontFields` stays
optional (older writers). A role with exactly one of them is a file SongScribe never wrote, and the
reader refuses it as damaged.

`name != null && sizeText != null` (`:392`) stays. The role's two `FontFields` are optional in a file of
an older SongScribe (findings 2, item 5: the writer of `843bd09a3` wrote only the two sub-attribution
fields), and a role with no `FontFields` keeps the font that `<defaults>` or a credit gave it. A role
with only one of the two is a file that SongScribe never wrote; it is read as stating neither.

### 9. What stays: the `catch` of `LineRest`'s constructor

The conversion at `HeaderMapper.java:230-234` stays in the form of confirmation 2. The producer of a
line rest below `LineRest.MIN_SS` is a damaged file only (`ide_find_references` on `LineRest` answers
one construction outside `DEFAULT`, `HeaderMapper.java:231`), so the guard in `LineRest` is reached
only by corrupt file input and the test for it is allowed.

### 10. What stays: `musicSource` is `@Nullable` scratch state (`HeaderMapper.java:101`)

The field is storage; `musicSourceOrDefault` (`:426-432`) is the total query, and the field is read
nowhere else. A file of a SongScribe that gave the music no source of its own states none, which is a
partial input and not a lifecycle defect. The rule that derives the source from the source of the words
stays in the walk: its contract names the files of an older writer, so it is not a domain operation of
`MusicSource` or `LyricsSource` that a caller could ask for (`ide_search_text` on `LyricsSource.OTHER`
and `MusicSource.OTHER`: the rule appears only at `HeaderMapper.java:431`, in production).

### 11. What stays: `orEmpty(@Nullable String)` and the absent `relative-y`

`orEmpty` (`:451`) has five callers, all in this class (`ide_search_text` on `orEmpty(`). The writer writes
empty strings legally (`HeaderBuilder.buildMovementInfo` writes the title even when empty), so null and
empty are both the empty text. `readAttributionOffset` reads `MusicXmlUnits.verticalOffset(null)` as 0
because `HeaderBuilder.addCredit` omits `relative-y` at 0 (`verticalShiftTenths` answers `null` for a
zero shift).

### 12. What stays: `ScoreHeader`'s four texts are four `String` components

The four texts under the score (`underLyrics`, `banglaLyrics`, `translation`, `footnotes`) are built at
one call site, `HeaderMapper.header()` (`ide_find_references` on `ScoreHeader`: one construction).
A type for the group moves the transposition into its own constructor, which takes the same four
`String`s. The cluster that causes it is `Song` itself: four adjacent `String` fields and four setters
(`Song.java`, `underLyrics`, `banglaLyrics`, `translatedLyrics`, `footnotes`), which row *dom* decides,
and `LyricsField` (`UNDER`, `BANGLA`, `TRANSLATED`) already names three of the four. A type here before
`Song` has one would be a second representation of the same group. `ScoreHeader`'s compact constructor
keeps `List.copyOf(changes)` for the same reason a record holds an immutable value.

### 13. `DocumentFonts` stores its fonts in an array by role, which retires `getFont`'s throw

**Decision:** `Font[]` by `ordinal()`, filled by one private constructor
`DocumentFonts(Function<FontKey, Font> fontOf)` in a loop over `FontKey.values()`; `defaultFonts` and
`withFont` both use it, and the array never leaves the class. The constructor, not the array, makes
every slot filled; the reason below that an array states it is false (`new Font[n]` holds nulls).

**Type change.** `DocumentFonts.getFont` throws `IllegalStateException("Font not set for role")` when
`EnumMap.get` answers null (`DocumentFonts.java`). No caller reaches it: the only constructors are
`defaultFonts()`, which puts every `FontKey`, and `withFont`, which copies the map and replaces one
value (`jet_brains_find_symbol` on `DocumentFonts`, the private constructor has these two callers).
The map is storage that cannot state "every role is present"; a `Font[]` indexed by `key.ordinal()`
can, and an element read is non-null to NullAway, so the guard goes. `equals` and `hashCode` use
`Arrays`. This is the 14th guard of the **Counts**.

**What rules out the other forms.** `Objects.requireNonNull(fonts.get(key))` keeps the guard under another
name. A record of eight fonts needs a `switch` over `FontKey` in `getFont`, where a ninth role compiles
only because the `switch` expression is exhaustive: no better than the array, with eight components to
copy in each `withFont`.
