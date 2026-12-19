# Pass 16a — Step 3: Unrepresentable states and placement

**Yield.** The proposal retires **8 guards**: six `@Nullable` returns (`AccidentalMapping.forValue`,
`AccidentalMapping.forRetiredValue`, `BarlineStyleMapping.forBarStyle`,
`BarlineStyleMapping.forElementType`, `BeatUnitMapping.beatUnitFor`,
`NoteTypeMapping.noteValueForTypeToken`) and two call-site null checks (`MeasureBuilder.java:229`,
`:435`), from D1, D2, C1 and C5. Refusals take the place of the silent skips. It introduces **1 type**
that carries an invariant the code now checks at runtime: `EndingNumber` (C4).

## Decisions

### D1. An `<accidental>` glyph that no SongScribe writer wrote: refuse it, or skip it

**Decision:** A. One total `forValue` that refuses with `InvalidFormatException`, `isRetired` for the
note fact, and `forRetiredValue` deleted. `musicxml.md` ("no fallback for a construct the writer never
emits") and the refusal at `NoteMapper.java:192-196` settle the behavior; git history shows no writer
wrote another glyph. Which alert a refusal shows stays the open question of row 16d.

`NoteMapper.readAccidental` (`NoteMapper.java:262-281`) calls `AccidentalMapping.forValue`
(`AccidentalMapping.java:69`) and, on `null`, `AccidentalMapping.forRetiredValue` (`:76`). Both are
`@Nullable`; a glyph that neither knows leaves the note with no accidental and no message. Every glyph
SongScribe wrote is in one of the two maps (the five live ones, and `natural-flat` and `natural-sharp`,
`findings-2.md` C14), so only a hand-edited document reaches the `null`. The same reader refuses an
unrecognised `<type>` token (`NoteMapper.java:192-196`, `InvalidFormatException`), and `musicxml.md`
says to add no fallback for a construct the writer never emits.

- **A. One total lookup that refuses.** `forValue(AccidentalValue)` consults both maps and returns an
  `Accidental`; a glyph in neither throws `InvalidFormatException`. `isRetired(AccidentalValue)` tells
  the caller whether to add `NoteFact.USED_RETIRED_ACCIDENTAL`. `forRetiredValue` is deleted, and
  `readAccidental` stays `@Nullable` only for "the note has no `<accidental>`". Con: a hand-edited
  document that carries, for example, `quarter-sharp` is refused at load, where today it opens with
  that note shown without a glyph.
- **B. Both lookups stay `@Nullable`.** Con: the note's glyph is dropped silently, which is the
  fallback for an unwritten construct that the guide forbids, and the two lookups are one question
  asked in two calls.

### D2. A `<bar-style>` that no SongScribe writer wrote: refuse it, or skip it

**Decision:** A, built as the exact inverse of `FORWARD_MAP`, keyed by (style, repeat direction), which
replaces the two reverse maps (`BarlineStyleMapping.java:58-67`). A pair outside the five written throws
`InvalidFormatException`; this also refuses `heavy-light` with no repeat and `light-light` with a repeat,
which load today (`:84-94`). Git history shows no writer emitted another style (only the five of
`212db703`). `barlineElementType` stays `@Nullable` for the invisible barline only.

`BarlineStyleMapping.forBarStyle` (`:84`) is `@Nullable`. Its one caller, `MeasureMapper.barlineElementType`
(`MeasureMapper.java:547-555`), already returns `null` for an absent or `none` style, which is the
invisible barline the writer emits (`MeasureBuilder.buildInvisibleBarline`). `barlineElementType`'s three
callers (`:471`, `:491`, `:515`) cannot tell that `null` from "a style this reader does not know". The
writer emits `regular`, `light-light`, `light-heavy` (with or without `backward`) and `heavy-light`
(with `forward`) only (`FORWARD_MAP`, `BarlineStyleMapping.java:41-52`).

- **A. `forBarStyle` returns an `ElementType` and refuses.** A style or repeat combination outside the
  five written throws `InvalidFormatException`; `barlineElementType` stays `@Nullable` for the invisible
  barline only. Con: a hand-edited document with `dashed` or `heavy-heavy` is refused, where today the
  barline is dropped and the measure boundary vanishes without a message.
- **B. `forBarStyle` stays `@Nullable`.** Con: "invisible" and "unknown" are one `null` at three call
  sites, and the second is the fallback for an unwritten construct.

### D3. A `<wedge type>` that is neither a start nor a stop: refuse it, or skip it

**Decision:** Neither A nor B. A's "not `STOP`" precondition is a throwing guard no caller reaches.
`wedgeKind` returns `null` for `STOP` only (a stop starts no wedge) and throws `InvalidFormatException`
for `CONTINUE`. The caller at `MeasureMapper.java:1009-1018` drops its own `STOP` test and reads `null`
as the stop. The `@Nullable` stays, with that one meaning.

`WedgeTypeMapping.wedgeKind` (`:44`) is `@Nullable`, for `STOP` and `CONTINUE`. Its one caller
(`MeasureMapper.java:1004-1016`) handles `STOP` first, so the `null` is reachable only through
`CONTINUE`, which the writer never emits (`WedgeTypeMapping.wedgeType` has two constants), or through a
`null` `type`, which the caller tests before the call.

- **A. `wedgeKind` returns a `Kind`.** `CONTINUE` throws `InvalidFormatException`, and the caller's
  `STOP` branch stays ahead of the call; the Javadoc states that precondition. Con: a hand-edited
  document with `continue` is refused, where today the wedge is skipped.
- **B. It stays `@Nullable`**, as a lookup that can miss (`findings-2.md` C13). Con: the only
  producer of the `null` is a construct no writer emits, so the guard is the fallback the guide
  forbids.

## Questions for the user

### Q1. A file with a mark SongScribe never writes: refuse it, or open it with the mark dropped and reported

The build found that `MeasureMapper.resolveMetronomes` drops a tempo change or a beat change whose
beat unit is unknown and reports it (`MarkDamage.UNREADABLE`), and that
`MusicXmlCrossLineSpanTest.droppedMarkCases` pins it. D1–D3, C4 and C5 refuse instead.

**Decision:** The user chose to refuse the file, for every such mark. The two `UNREADABLE` cases
of `droppedMarkCases` for an unknown beat unit go. The register's *Settled promises* holds the
promise.

## Confirmations

**Decision:** Confirmed as written, except C1, C4 and the first entry of C5, which carry their own line.

### C1. `BarlineStyleMapping.forElementType` returns a `BarlineEntry`, and its two null checks are deleted

**Decision:** Confirmed, with two corrections. `buildBarlineFor`'s callers pass `REPEAT_RIGHT`
(`MeasureBuilder.java:218`) and `REPEAT_LEFT` (`:423`). Lines `:227-234` duplicate `:433-439`, so `:227`
calls `buildBarlineFor(context, type)`.

`forElementType` (`:74`) is `@Nullable` for one input, `REPEAT_LEFT_RIGHT`. Its callers cannot produce
it. `MeasureBuilder.java:204-228` tests `REPEAT_LEFT` and `REPEAT_LEFT_RIGHT` first; the `type.isBar()`
branch that calls it at `:227` then holds only `SINGLE_BARLINE`, `DOUBLE_BARLINE`,
`FINAL_DOUBLE_BARLINE` and `REPEAT_RIGHT` (`ElementType.isBar` = `isBarLine() || isRepeat()`; the six
constants), each in `FORWARD_MAP`, so `if (entry == null) continue` (`:229`) is dead. `buildBarlineFor`
(`:430-437`) throws for the same `null`; its callers pass `REPEAT_RIGHT`. Both checks are deleted, and the
mapping throws `IllegalArgumentException` for a type that is no single barline (the precondition, in its
Javadoc). A closed enum of the five does not help: the conversion from `ElementType` to it is partial
for `REPEAT_LEFT_RIGHT` in the same way.

### C2. `MusicXmlUnits` speaks `Ss` on every member

`horizontalOffset` returns `Ss` and `horizontalShiftTenths` takes `Ss`, while `verticalOffsetSs`,
`verticalShiftTenths`, `ssAsTenths` and `statedSs` use `double`/`Double`, and `writeOffset`/`readOffset`
(`:109`, `:115`) wrap and unwrap inside one expression. After: `verticalOffset` returns `Ss`,
`verticalShiftTenths(Ss)`, `ssAsTenths(Ss)`, `statedSs` returns `@Nullable Ss` (`null` stays: the
document may state nothing, `HeaderMapper.java:207`), and `UserOffset`'s two doubles are unwrapped and
wrapped once each, at the edge of `readOffset` and `writeOffset`. The other direction, bare `double`,
would unwrap the `Ss` that `ElementWrite.SetUserXOffset` and `getUserXOffset()` carry at five sites
(`NoteMapper.java:155`, `:327`, `MeasureMapper.java:441`, `NoteBuilder.java:128`, `:313`,
`MeasureBuilder.java:255`). Call sites that change: `HeaderBuilder.java:254` (drops `.value()`), `:387`
(`style.relativeYSs()` is a `double` of row 16c's record), `HeaderMapper.java:207`, `:308` (the
`attributionUserYOffsetSs` field is row 16d's). The `0 - x` of `verticalOffsetSs` stays, inside the new
`Ss`, with its `-0.0` comment.

### C3. `FontFields` cannot be built from any two `MiscellaneousField`s

The canonical constructor of the record (`FontFields.java:25`) accepts any pair; `from(FontKey)` is the
only source of a valid one, and its eight constructor calls (`:29-44`) are the only constructor uses
(`ide_find_references` on the constructor: no use outside `FontFields.java`). A record's canonical
constructor cannot be less accessible than the record, so `FontFields` becomes a final class with a
private constructor, `from(FontKey)`, `name()` and `size()`. Users (`HeaderBuilder`, `HeaderMapper.java:395-405`,
`HeaderRoundTripTest.java:138`) call only those. Folding the pair into `MiscellaneousField` as two
`FontKey` switches was rejected: it spreads one pairing over two sixteen-case switches.

### C4. `MusicXmlTags.NUMBER_1` and `NUMBER_2` become the closed enum `EndingNumber`

**Decision:** The type is confirmed. The reader refuses an `<ending number>` that `forToken` does not
know, with `InvalidFormatException` (`MeasureMapper.java:623`, `:633`): to keep "carries no state" for
it is the fallback that D1–D3 remove. The pairs (1, stop) and (2, start) stay ignored, as today.

Introduces the type of the yield. They are the two `<ending number>` values: written by
`MeasureBuilder.java:489`, `:495`, `:510`, `:522` (`EndingBracket(String number, …)` accepts any
`String`), and compared by `MeasureMapper.java:623`, `:633` against `marker.number()`. `EndingNumber` is
`FIRST("1")`, `SECOND("2")`, an `XmlToken` in the vocabulary like `CreatorType`; `EndingBracket.number`
becomes an `EndingNumber`; the reader reads `XmlToken.forToken(EndingNumber.class, marker.number())`,
whose `null` for any other number keeps today's "carries no state" outcome. If the type is refused, the
constants stay in `MusicXmlTags`, and the `String` field stays. The wedge `@number` comment on
`MusicXmlTags.java:64` (no use) is step 4's.

### C5. What stays

**Decision:** The first entry is reversed. `BeatUnitMapping.beatUnitFor` and
`NoteTypeMapping.noteValueForTypeToken` become total and refuse an unknown token or dot count with
`InvalidFormatException`. The skips at `MeasureMapper.java:887-892`, `:938-945` and `:1226` are the
fallback that D1–D3 remove, and they go; an absent `<normal-type>` stays the caller's `null`
(`statedNoteValue`), and the refusal at `NoteMapper.java:192-196` folds into the lookup. Git history
shows that the beat-unit table holds the same seven (token, dot count) pairs since it was made
(`91163d4b`, `c9ff9a2d`), so no past writer wrote a pair outside it. The other entries stand.

- **`BeatUnitMapping.beatUnitFor` (`@Nullable`) and `NoteTypeMapping.noteValueForTypeToken`
  (`@Nullable`).** Honestly partial. `MeasureMapper.java:1226` and `:887`, `:938` skip an unknown token
  on purpose ("neither is damage", `e1cbb8cd`, pass 7), while `NoteMapper.java:192` refuses; the two
  outcomes belong to the callers, so the lookup cannot decide.
- **`BeatUnitEntry.dotCount` (`int`).** The reader counts the `<beat-unit-dot/>` children of any
  document, so the key holds an arbitrary count; `BeatUnit.dotted()` is the boolean of the domain and
  `? 1 : 0` states it. The note token stays a `String`: proxymusic types `NoteType.value`,
  `metronome-type` and `normal-type` as `String`.
- **`SyllabicMapping.forCarrierKind` (`@Nullable`), `LyricNumbers.toScript` (`@Nullable`),
  `XmlToken.forToken` (`@Nullable`), `SupportedFeature.attribute` (`@Nullable`), `MusicXmlUnits`
  `@Nullable BigDecimal` returns, `statedSs`.** Honestly partial: a word carrier is not stored, a lyric
  number may name no script (dropped with a report, `NoteMapper.java:143`), a token may name no
  constant, a feature may be a whole element, an attribute may be absent from the document.
- **`SoftwareProvenance.check(@Nullable String)` and its `Semver.parse` null.** The document may
  carry no `<software>`; both lead to the refusal that the gate exists for.
- **`AccidentalMapping.forAccidental`, `NoteTypeMapping.typeToken`, `PitchSpelling.stepFor`,
  `WedgeTypeMapping.wedgeType`, `AnnotationXml`.** Exhaustive switches over closed enums, total.
- **`DocumentValidation.requireIndexInRange`, `requireTrue`, `requireFinite`, `parseIntOrThrow`,
  `parseDoubleOrThrow`.** Guards of a damaged file, which a caller genuinely produces. The `tag` and
  `raw` `String` pair is not wrapped: `tag` is message text, and a transposed call parses the tag name
  and refuses the first document it reads. `requireIndexInRange`'s callers (`LineIO.java:198`, `:213`)
  are legacy read-only.
- **`PitchSpelling.soundingAlterFor`, `staffPositionFor`.** One caller each; they are where the
  format's `<alter>` and `<step>`/`<octave>` are defined in terms of the domain, and the domain types
  they call own the operations. Nothing moves.
- **No `*Utils` or `*Helper` bag in the target.** `MusicXmlUnits` is the one conversion between staff
  spaces and tenths; `DocumentValidation` is the refusals (`attachUnique` leaves in row 16d, step 1 D4).
