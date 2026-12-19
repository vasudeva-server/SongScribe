# Pass 16a — Step 2: Class design

## Decisions

### D1. Which pass makes the token tables speak the graph's own enum types

**Decision:** A, in this pass. The four tables map the domain type to the graph's enum in both
directions; the token extractors of `ProxyMusicAccess` that lose their callers, and `PitchValue`, are
deleted. `SyllabicMapping.forToken` becomes a total switch over proxymusic `Syllabic` and stops
throwing, and the refusal of a `<lyric>` with no `<syllabic>` moves into `NoteMapper.mapLyric`
(`NoteMapper.java:584-606`) in the same change. `forBarStyle` and the accidental reverse stay
`@Nullable`: `BarStyle` and `AccidentalValue` hold values that the writer never emits. A's con is not
real: the extractors only lose their callers, and row 16d has no structure to settle first.

Four tables state a MusicXML value as a `String` although the proxymusic graph holds it as a closed
enum, so each side converts through text around the table:

- `AccidentalMapping` (`:35-67`): the writer wraps the result in `AccidentalValue.fromValue(…)`
  (`NoteBuilder.java:341`), and the reader unwraps `AccidentalValue::value` in
  `ProxyMusicAccess.accidentalToken` before `forToken` (`NoteMapper.java:253-259`).
- `BarlineStyleMapping` (`:35-103`): `BarlineEntry` holds three `String`s that
  `MeasureBuilder.buildBarline` turns back into `RightLeftMiddle`, `BarStyle` and `BackwardForward`
  with `fromValue` (`MeasureBuilder.java:443-451`). The reader unwraps the same three enums in
  `ProxyMusicAccess.barStyleToken`, `repeatDirectionToken` and `barlineLocationToken`
  (`MeasureMapper.java:491`, `:547-553`).
- `SyllabicMapping.forSyllabic` and `forToken` (`:40-64`): the writer wraps in
  `Syllabic.fromValue(…)` (`LyricBuilder.java:97`), and the reader passes `syllabic.value()`
  (`NoteMapper.java:592`, `:606`).
- `PitchSpelling.staffPositionFor(char, int)` (`:48`): the reader reduces the graph's `Step` to a
  `char` (`ProxyMusicAccess.pitch`, `PitchValue(char step, int octave)`) and the table rebuilds a
  `PitchClass` with `valueOf(String.valueOf(step))`. The inverse is not in the table at all:
  `NoteBuilder.buildPitch` writes `Step.fromValue(spelling.pitchClass().name())`
  (`NoteBuilder.java:315-319`).

The structure itself has one sound form: each of these tables maps the domain type to the graph's
enum, in both directions, as `AnnotationXml`, `WedgeTypeMapping`, `SyllabicMapping.forCarrierKind`
and `SyllabicMapping.forExtendType` already do, and `PitchSpelling` holds both directions of
`PitchClass` and `Step`. The `String` form's con: the reverse lookups are partial over every string
where the enum is closed, and `SyllabicMapping.forToken` throws for a token that
`org.audiveris.proxymusic.Syllabic` cannot hold; its one reachable case is the `""` that
`NoteMapper.java:584` supplies when `<syllabic>` is absent, which is the reader's refusal and not the
table's. `NoteTypeMapping` and `BeatUnitMapping` keep `String`: `NoteType.getValue()` is a `String`
(`jet_brains_find_symbol NoteType/getValue, search_deps` → `public String getValue()`).
`AccidentalMapping`'s reverse stays `@Nullable`, because `AccidentalValue` has values the writer
never emits, and `NoteMapper.java:261-263` then asks `LegacyAccidentals.forLegacyToken(String)`.

The fork is which pass owns the change, because every call site is in the writer or the reader:

- **A. This pass.** The four tables change, with their call sites in `NoteBuilder`, `MeasureBuilder`,
  `LyricBuilder`, `NoteMapper` and `MeasureMapper`, and the `ProxyMusicAccess` token extractors and
  `PitchValue` that are left with no caller are deleted. Pro: the writer pass (16c) and the reader
  pass (16d) both read the tables in their final form. Con: this pass changes members of
  `ProxyMusicAccess`, which step 1 gave to row 16d, and step 1 sent the like change of
  `SupportedFeature.declaredIn` to 16d.
- **B. Row 16d.** The tables keep `String` until the reader pass. Con: the writer pass 16c runs
  first and designs `NoteBuilder.buildAccidental`, `MeasureBuilder.buildBarline` and
  `LyricBuilder` against signatures that 16d then changes under it.

### D2. Where a corrupt document is logged, and whether `DocumentValidation` takes a `Logger`

**Decision:** none of A, B or C, in this pass. `corrupt` builds the exception and logs nothing, and
no log site is added: `ui/component/ScoreView.java:355` already logs every `ParseError` with its cause
and stack trace, so a corrupt document is logged twice today. The `Logger` parameter leaves all eight
members of `DocumentValidation`; `SongLoadResult.refused` (`SongLoadResult.java:84-90`) loses `log`,
with its call at `SongFileLoader.java:90`; `MusicXmlUnits.LOG` goes, and so does the use of `LOG` in
`ReadAnnotation` for `attachUnique`.

Every member of `DocumentValidation` takes a `Logger` as its first parameter
(`io/DocumentValidation.java:44-124`) so that `corrupt` can log before it returns the `SAXException`.
`MusicXmlUnits.parseIntOrThrow`, `parseDoubleOrThrow` and `statedSs` pass `MusicXmlUnits`'s own
logger (`MusicXmlUnits.java:98`, `:142`, `:146`), so for the MusicXML number refusals the logger
already names a class that is not the one that read the value. The one catcher,
`SongFileLoader.load`, turns every `SAXException` into `ParseError` and logs nothing
(`SongFileLoader.java:92-93`).

- **A. Keep the parameter.** Con: the parameter exists on eight members and at every call site
  (`ide_search_text \bDocumentValidation\b[.:]` → production calls in eleven files of `io` and
  `io/musicxml`) only to choose a logger name, and through `MusicXmlUnits` the name is wrong.
- **B. `corrupt` builds the exception and logs nothing; `SongFileLoader.load` logs the
  `SAXException` once where it makes the `ParseError`.** The `Logger` parameter leaves all eight
  members, and `SongLoadResult.refused` loses its `log` parameter. Pro: one log site, with the stack
  trace that names the thrower. Con: a parser's own not-well-formed `SAXException` is logged there
  too, which it is not today; and the log site is in `SongFileLoader`, a type of row 16e, so by
  *One system per pass* the change is 16e's and this pass leaves `DocumentValidation` as it is.
- **C. As B, with a `CorruptDocumentException extends SAXException` beside the three read-failure
  exceptions.** Con: no caller branches on it — `SongFileLoader.java:92` gives a corrupt document
  and a not-well-formed one the same `ParseError` — so the type has no reader.

### D3. Whether the values that only the writer uses stay in the vocabulary

**Decision:** B, executed in this pass. Each constant becomes a constant of the one builder that uses
it. Re-run the "one production user each" query before each move: a constant with a second user stays.

Step 1 defined the vocabulary as "what both directions share". These members have one production
user each, a writer class, and no reader reads them (`ide_search_text \bMusicXmlTags\.\w+` and
`\bMusicXmlUnits\b[.:]`, production matches):

- `MusicXmlTags.COPYRIGHT`, `SCALING_MILLIMETERS`, `SCALING_TENTHS`, `PAGE_HEIGHT_TENTHS`,
  `MUSIC_FONT_FAMILY`, `MUSIC_FONT_SIZE`, `LYRIC_LANGUAGE_DEFAULT`, `CREDIT_LANGUAGE_BANGLA` —
  `HeaderBuilder.java:71-297` only;
- `MusicXmlTags.MODE_MAJOR` — `MeasureBuilder.java:347`; `RELATION_EQUALS` —
  `DirectionBuilder.java:174`; `PART_ID` — `ScorePartwiseBuilder.java:108`;
- `MusicXmlUnits.FIRST_MEASURE_NUMBER` — `MeasureBuilder.java:81`, `:90`; `STAFF_DISTANCE_TENTHS` —
  `HeaderBuilder.java:236`; `TENTHS_PER_STAFF_POSITION`, `GRACE_STEM_EXTENSION_TENTHS`,
  `MIDDLE_LINE_TO_TOP_LINE_TENTHS` — `NoteBuilder.java:356-358`.

- **A. They stay.** `MusicXmlTags` and `MusicXmlUnits` remain the one catalog of every literal the
  format code names. Con: `MusicXmlTags` then holds a `double`, a format string and font values
  beside the element and attribute names, and `MusicXmlUnits` holds a measure number and a stem
  length beside the tenths conversion; neither is one concept, and each value is declared away from
  its only user.
- **B. Each goes to the writer class that is its only user, in row 16c.** `MusicXmlTags` is then the
  names and the values that both directions use, and `MusicXmlUnits` is the conversion between staff
  spaces and tenths. Con: none found in the code; the move is 16c's, because the receiving classes
  are, so this pass changes nothing for it.

### D4. Whether `attachUnique` stays in `DocumentValidation`

**Decision:** B, carried to row 16d. A change now has a real con: the destination is a reader type
that does not exist, and the branch of its body (`line == null → ElementWrite.writeDetached`, else
`line.write`, `DocumentValidation.java:56-62`) is the structure that the 16d carry-forward on detached
elements has 16d settle. Its `Logger` parameter leaves now, by D2.

`DocumentValidation.attachUnique` (both overloads, `io/DocumentValidation.java:56-84`) writes the
model: it puts an attachment on an element through `ElementWrite.PutAttachment`, on the line or
detached. Every other member refuses or parses a value and returns it. Its callers are the two
readers only: `MeasureMapper.java:837`, `:849`, `ReadAnnotation.java:63`, `OriginalBodyReader.java:172`
and `StaffElementIO.java:398-568`. `MusicXmlUnits` depends on `DocumentValidation`, so through it
the writer's builders depend on a type that imports `ElementWrite`, `Attachment`, `StaffElement` and
`UserOffset`.

- **A. It stays.** Con: `DocumentValidation` is two concepts — refusing a damaged value, and
  attaching what a reader read — and the second couples the vocabulary to the model's write API.
- **B. The two overloads leave for a type of the reader (row 16d), beside `ReadAnnotation`, which
  step 1 gave to the reader on the same ground (used by a mapper and by a legacy class, by no writer
  and no vocabulary type).** Con: none found; 16d owns the move, and its register note on
  `io/DocumentValidation.java:62-64` already reads these lines.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. The three read-failure exceptions become top-level, with no common supertype of their own

`ForeignSoftwareException`, `UnsupportedVersionException` and `InvalidFormatException` become three
public top-level classes of `songscribe.io.musicxml`, each still `extends SAXException` with its
package-private constructor and its one accessor (step 1, D2). `MusicXmlReader` keeps no nested type.
No supertype is added: the one catcher takes each by name to build a different result
(`SongFileLoader.java:122-127`), and nothing handles the three as one except as `SAXException`.

### C2. `SyllabicMapping.forExtendType` loses its null branch

**Decision:** confirmed, with one addition: the refusal of an `<extend>` with no `type` is written in
`NoteMapper.java:602-604` in the same change. Without it, a damaged file reaches the `switch` as a
`NullPointerException` and is reported as an unexpected reader failure (`SongFileLoader.java:94-103`).

The parameter stops being `@Nullable` and the `type == null → START` branch
(`SyllabicMapping.java:86-89`) is deleted. No SongScribe writer wrote `<extend>` without `type`:
the first MusicXML writer wrote `XML.writeEmptyTag(pw, MusicXmlTags.EXTEND, MusicXmlTags.ATTR_TYPE, …)`
(commit `018682cd`, moved by `633fbffe`), the proxymusic writer wrote `pmExtend.setType(…)`
(`215959c0`, `74862310`), and `LyricBuilder.buildExtend` does today. The caller
(`NoteMapper.java:602-604`) passes `pmExtend.getType()`, which the graph leaves nullable; refusing an
`<extend>` with no type is the reader's guard for a damaged file.

### C3. `BeatUnitMapping.BeatUnitKey` dissolves into `BeatUnitEntry`

The two records have the same components, `(String token, int dotCount)`
(`BeatUnitMapping.java:79-81`), and `buildReverseMap` copies one into the other field by field
(`:48`). `REVERSE_MAP` is keyed by `BeatUnitEntry`, and `BeatUnitKey` is deleted.

### C4. The tick resolution has one owner, `MusicXmlUnits`

**Decision:** the tick resolution gets a type of its own, created in this pass, not `MusicXmlUnits`.
Its users are writer classes only (`MeasureBuilder.java:284`, `NoteBuilder.java:418`, `:429`), and
`MusicXmlUnits` is the conversion between staff spaces and tenths (D3), so a time unit there makes it
two concepts. The new type holds `DIVISIONS`, its derivation comment, the six `*_TICKS` constants and
`baseTicks`. `NoteTypeMapping` is the token table only, and `MusicXmlUnits.DIVISIONS` is deleted. Row
16c owns the new type, and decides whether `NoteBuilder.performedTicks` (`:417-432`) joins it.

`NoteTypeMapping` is two concepts by its own Javadoc ("…`<type>` token, plus tick-duration
computation"), and `DIVISIONS` has two names: `NoteTypeMapping.DIVISIONS` and the alias
`MusicXmlUnits.DIVISIONS` (`MusicXmlUnits.java:39`). `DIVISIONS`, its derivation comment, the six
`*_TICKS` constants and `baseTicks` move to `MusicXmlUnits`, and `NoteTypeMapping` is the token
table only. Users: `MeasureBuilder.java:284` and two test files (`MusicXmlNoteBoundsTest`, `MusicXmlRoundTripSupport`) name `MusicXmlUnits.DIVISIONS`;
`NoteBuilder.java:418`, `:429` name `NoteTypeMapping`. Leaving the ticks in `NoteTypeMapping` and
deleting the alias keeps the token table two concepts.

### C5. `TENTHS_PER_STAFF_SPACE` moves from `MusicXmlTags` to `MusicXmlUnits`

It is a unit ratio, not a name or a fixed text value, and every production use is in
`MusicXmlUnits` (`:49`, `:54`, `:66`, `:98`); the other use is `MusicXmlDamagedNumberReadTest.java:128`,
`:140`.

### C6. `NoteTypeMapping.hasDuration` is deleted

It returns `type.isDuration()` and nothing else (`NoteTypeMapping.java:152-154`); its one caller,
`NoteBuilder.java:144`, calls `ElementType.isDuration()`.

### C7. `NoteTypeMapping.forTypeToken` is the reader's, not the table's

**Decision:** confirmed as to structure, and executed in this pass: the member becomes `NoteMapper`'s.
No structure of row 16d decides it.

`forTypeToken(String, boolean isRest, boolean isGrace)` (`:126-138`) is not a lookup: it ignores the
token for a grace note and picks `rest()` or `note()` from two adjacent booleans. Its one caller is
`NoteMapper.java:149`. The table owns token ↔ `NoteValue` (`typeToken`, `noteValueForTypeToken`); which
element a `<note>` is belongs to `NoteMapper`. The member spans the vocabulary and the reader, so row
16d removes it and this pass leaves it.

### C8. The number parsers leave `MusicXmlUnits`

**Decision:** carried to row 16d. A change now has a real con: whether the wrappers are deleted or
become a reader member depends on whether any caller needs `trim()`, and inlining now would copy
`.trim()` to five call sites. They lose `LOG` now, by D2.

`MusicXmlUnits.parseIntOrThrow` and `parseDoubleOrThrow` (`:141-147`) are not units: each trims and
calls the `DocumentValidation` member of the same name. Their callers (`HeaderMapper.java:242`,
`:355`, `:394`, `:406`, `MeasureMapper.java:893`) call `DocumentValidation` directly, in the form D2
settles. Whether the `trim()` is a guard any SongScribe-written file needs is the reader's question
(16d).

### C9. Four tables stop being `public`

`AccidentalMapping`, `BarlineStyleMapping`, `NoteTypeMapping` and `PitchSpelling`, and their members,
become package-private like the other tables. `ide_search_text` for each name followed by `.` or `:`
over `src/**` finds uses only in `songscribe.io.musicxml`, production and test.
`DocumentValidation` and `LyricNumbers` stay `public`: `songscribe.io.musicxml` and `songscribe.io`
both call them.

### C10. `SUPPORTS_ACCIDENTAL`, `SUPPORTS_BEAM`, `SUPPORTS_STEM` are named as the element names they are

They are the element names `accidental`, `beam` and `stem`, passed as `SupportedFeature.element`
exactly as `MusicXmlTags.NOTE` is (`SupportedFeature.java:39-52`), and the prefix names the caller.
They become `ACCIDENTAL`, `BEAM` and `STEM`. Their only other use is `SupportedFeatureTest.java:65`.

### C11. `WedgeTypeMapping.wedgeType` takes the `Kind`, not the `Hairpin`

It reads only `hairpin.getKind()` (`WedgeTypeMapping.java:39-44`), and its inverse returns a `Kind`.
The one caller is `DirectionBuilder.java:205`.

### C12. No member without a production caller

Besides C2, C3 and C6, every member of the Target has a production caller. The queries:
`ide_search_text`, regex, context `code`, over `src/**`, for `\bMusicXmlTags\.\w+` (every constant of
the class appears in a production file), for the fifteen other type names followed by `.` or `:`,
and for `CreatorType|CreditType|MiscellaneousField` constants, `.fontKey`, `.software()`,
`.detail()`, `.version()`. The `MiscellaneousField` font constants are reached through
`FontFields.from` (`HeaderBuilder.java:184`, `HeaderMapper.java:400`). The string constants of
`AccidentalMapping` and `SyllabicMapping` have no use outside their class.

### C13. What stays

**Decision:** confirmed, except `SupportedFeature.declaredIn`, which changes in this pass: it takes
the `Supports` entries that a new extractor of `ProxyMusicAccess` gives, in the form of
`SoftwareProvenance.check(ProxyMusicAccess.software(score))`. Its one production caller is
`SongMapper.java:59`. This reopens step 1, D2, whose deferral to row 16d has no real con by the same
test as D1, D3 and C7; the register item for 16d on `declaredIn` is deleted.

- **`XmlToken` with `CreatorType`, `CreditType`, `MiscellaneousField`.** One interface for a closed
  set that SongScribe defines, with one reverse lookup. `CreatorType` and `CreditType` share three
  tokens and stay two enums: they are the values of two different MusicXML places, and `CreditType`
  carries a font. `XmlToken.forToken` stays `@Nullable`: a lookup that can miss.
- **`FontFields`.** The pair of fields of one font role has its one owner.
- **`SoftwareProvenance`.** The stamp and the gate are built from one `PRODUCT_NAME`.
- **`SupportedFeature`.** `attribute` stays `@Nullable`: a feature that is a whole element has none.
  `declaredIn` is row 16d's by step 1, D2.
- **`AnnotationXml`.** Two small tables, alignment and placement, with one user pair
  (`DirectionBuilder.java:246`, `:260`; `MeasureMapper.java:731`, `:733`). The placement table is not
  made general: the only other `AboveBelow` in the package is the constant at `NoteBuilder.java:271`.
- **`WedgeTypeMapping.wedgeKind`, `SyllabicMapping.forCarrierKind`, `LyricNumbers.toScript`,
  `BeatUnitMapping.beatUnitFor`, `NoteTypeMapping.noteValueForTypeToken`.** Each `@Nullable` is a
  lookup that can miss: a `stop` wedge, a word carrier that a file does not store, a lyric number of
  no script (dropped, `NoteMapper.java:143`), a token and dot count of no unit.
- **`LyricNumbers`.** The number stays an `int` inside `songscribe.io` and off `Script`, because it
  is a fact of the file formats and the model does not know it.
- **`DocumentValidation.requireIndexInRange`.** Its callers are legacy only (`LineIO.java:198`,
  `:213`); it stays with the other refusals.
- **No interface over the tables.** Each maps a different pair of types, and no caller takes a table
  as a value.

### C14. The MusicXML tokens of `io/LegacyAccidentals` join `AccidentalMapping`

**Decision:** added by the advisor check. `io/LegacyAccidentals` is two concepts. Its MusicXML half —
`LEGACY_TOKEN_MAP`, `forLegacyToken` and the two token constants (`io/LegacyAccidentals.java:33-39`,
`:52-54`) — has one user, `NoteMapper.java:263`, and joins `AccidentalMapping` in this pass, keyed by
`AccidentalValue.NATURAL_FLAT` and `NATURAL_SHARP` under D1. Step 3 decides the form of a lookup that
also says "retired". The fallback is reachable: the writer wrote `natural-flat` and `natural-sharp`
from commit `c9cb62a9` until `1723cc4b`, and the provenance gate admits those files. Its `.mssw` half,
`LEGACY_NAME_MAP` and `legacyNames()` (one user, `StaffElementIO.java:167`), stays in
`io/LegacyAccidentals`, legacy read-only code. Then `io/musicxml` depends on no legacy class for a
MusicXML token.
