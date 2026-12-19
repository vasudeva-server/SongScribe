# Design pass 16c, step 3: unrepresentable states and placement

Paths are under `src/main/java/songscribe/io/musicxml/` unless they say otherwise. Line numbers are
those of the tree step 2 left (`786c636c3`).

**Guards retired, `@Nullable` among them: 29.** Twenty by confirmations: 6 in confirmation 1, 3 in
confirmation 3, 1 in 4, 2 in 5, 4 in 9, and 1 each in 10, 11, 13 and 14. Nine more by the decisions
as leaned: 7 in decision 1, 1 in decision 3, 1 in decision 4.

**Types introduced to carry an invariant the code checks at runtime: 0.** Two existing types change
form to carry one: `BuildIndex` (confirmation 1) and `CreditType` (confirmation 8, where
`CreditStyle` dissolves). Two total queries are added to `dom` types: `Dottable.noteValue()`
(confirmation 4) and `Key.cancels` (confirmation 6).

## Decisions

### 1. An ending whose host barline is absent

**Decision:** B. The accessors throw `RuntimeError.exit`, not `IllegalStateException`, because
`guides/conventions/null-handling.md:20,40` names it for an impossible state and the writer's two existing
model-invariant throws use it (`NoteBuilder.java:311`, `LyricBuilder.java:92`). The same holds for
confirmation 1, confirmation 12 and the `positionOf` of confirmation 9.

`ElementOutput` holds four `@Nullable` fields (`MeasureBuilder.java:181-187`), and which are set
follows the element's kind: a note sets `content`; a `REPEAT_LEFT` sets `leftBarline`; a
`REPEAT_LEFT_RIGHT` sets both barlines; every other bar sets `rightBarline`, and `measureAfter`
unless it is the line's last element. The ending code picks a field by the element's type, and
every miss is silent: `attachBracket` returns on a null host or on a host that already holds an
`<ending>` (`:631`), `leftBarlineBeforeContent` and `rightBarlineAfterContent` return null when
`content` is null (`:566`, `:595`), and `ElementOutput.insertWedge` skips when `content` is null
(`:193`).

No caller produces any of these values, as long as the model holds only well-formed spans:

- The anchor of an ending is a note, a rest or a `SINGLE_BARLINE` (`dom/Ending.java`,
  `isAnchorType` and `opensOnItsOwn`), so its host is the left barline before a note's head or the
  right barline of an `appendBar` output.
- The end is a note, a rest, a barline or a `REPEAT_LEFT` (`isValidEnd`,
  `ElementType.isEndingTerminal`), which are the three branches of `attachEndingEnd` (`:526-532`).
- The split is a `REPEAT_RIGHT` (`Ending.illFormedReason`), so it has a right barline.
- The ranges of two endings on a line do not overlap (`dom/Ending.java:65`, `@invariant`), and the
  three hosts of one ending are different barlines, so no barline takes two brackets.
- A hairpin begins on a pitched note or a grace note and ends on a pitched note
  (`dom/Hairpin.java`, `canAnchorAt`, `canEndAt`), so both ends wrote a `<note>`.

The producer of a broken value is the span registry of `dom`, which this system cannot prevent.

- **A. Stay silent.**
  - Con: a broken ending or hairpin writes a file with one bracket end or one wedge missing, and
    the save reports nothing. `guides/conventions/null-handling.md` forbids this ("Do not degrade
    silently when something is unexpectedly null").
- **B. The fields stay `@Nullable`, and `ElementOutput` gets total accessors that throw.**
  `content()`, `leftBarline()`, `rightBarline()` and `measureAfter()` each throw
  `IllegalStateException` that names the absent part. `attachBracket` takes a non-null `Barline`
  and throws when it already holds an `<ending>`. `leftBarlineBeforeContent` and
  `rightBarlineAfterContent` return `Barline`. `ElementOutput.insertWedge` calls `content()`. The
  two methods that create a barline on demand still read the field, because there null means "not
  created yet".
  - Con: which accessor is legal for which element is still a runtime fact. It is the form
    `design.md` calls insufficient for a lifecycle field, though this field is partial by kind and
    never filled later by an `init`.
- **C. A sealed `ElementOutput`: `NoteOutput`, `BarOutput` and an empty one.** `content` and
  `measureAfter` become non-null components.
  - Con: `leftBarlineBeforeContent` (`:579`) and `rightBarlineAfterContent` (`:616`) add a barline
    to a note's output, and `attachEndingSplit` (`:547`) adds a left barline to a bar's output, so
    both variants keep mutable `@Nullable` barline fields. The ending code would then cast by the
    element's type, which is the same runtime fact as B in a second place.

Lean: B, because the invariant belongs to `Ending` and `Hairpin`, and the writer can only refuse
loudly what breaks it.

### 2. Where the song tempo is emitted

**Decision:** A.

`ScorePartwiseBuilder.addSongTempoDirection` (`ScorePartwiseBuilder.java:114-118`) inserts the tempo
`<direction>` at index 0 of the first measure after every line is built. Step 2 settled that
`DirectionBuilder` builds a direction and the code that holds the measure places it; this item asks
only which holder.

- **A. `MeasureBuilder.build` emits it in the block that already writes what only the first
  measure holds** (`MeasureBuilder.java:221-224`): the tempo, then `<print>`, then `<attributes>`.
  The output is the same, because nothing else inserts at index 0 of measure 1:
  `openForwardRepeat` (`:454`) and `attachEndingSplit` (`:546`) insert at index 0 of a measure
  that a bar opened, and the other inserts go to the position of a note's own node.
  `addSongTempoDirection` is deleted.
  - No real downside found. It is here because the **Decision:** of confirmation 9 in
    `findings-2.md` says "song tempo placement stays", and I read that as "stays with a caller of
    `DirectionBuilder`", which A keeps.
- **B. It stays in `ScorePartwiseBuilder`.**
  - Con: the head of measure 1 has two writers in two classes, and `MeasureBuilder.buildLine`
    needs a sentence that says what it does not emit (`MeasureBuilder.java:213-214`).

Lean: A.

### 3. The syllabic of a syllable

**Decision:** B. `ElementType.bearsSyllableText()` is `isNote()`, so no syllable sits on an element that
writes no `<note>`.

`MeasureBuilder.appendElement` calls `state.syllabics.advance(element)` for every element (`:255`)
and passes the map to `LyricBuilder.addLyrics`, which looks each syllable's script up in it and
exits when the entry is absent (`LyricBuilder.java:89-93`). `SyllabicSequence.advance` puts an
entry for every `Lyric.Syllable` of the element it is given (`dom/SyllabicSequence.java`), and the
one production caller passes the map of the same element (`ide_find_references` on
`songscribe.dom.SyllabicSequence#advance`: `MeasureBuilder.java:255`, and `SyllabicSequenceTest`).
So no caller produces the rejected value, but nothing in the signature of `addLyrics` ties the map
to the element.

- **A. The map and the guard stay.**
  - Con: `addLyrics(context, element, pmNote, syllabics)` accepts the map of another element, and
    the only thing that catches it is a throw the one caller cannot reach.
- **B. `SyllabicSequence.advance(Script, Lyric.Syllable)` returns the `Syllabic` of that
  syllable**, and `LyricBuilder.addLyrics` takes the `SyllabicSequence` and calls it in its
  syllable branch. The map, the fourth parameter of `appendNote` (`MeasureBuilder.java:326`) and
  the guard go.
  - Con: `advance` then runs only for an element that wrote a `<note>`. A syllable on an element
    that writes none would not advance the sequence. I found no such syllable: only a note or a
    grace note takes one (`ElementType.bearsSyllableText`, `guides/concepts/lyrics.md:29`), and
    both write a `<note>`. If the advisor finds one, A is right.

Lean: B.

### 4. A tuplet that begins or ends on an element with no `<note>`

**Decision:** The user settled the behavior: a tuplet is never offered on a selection that holds anything
but notes, so a tuplet never begins or ends on a bar or a breath mark. Neither A, B nor C stands. The
model carries the invariant: `TupletValidator` counts a bar or a breath mark at the end of the span as a
placement fault too (`isBarOrBreathMarkBeforeEnd`, `dom/TupletValidator.java:384-386`, loses its
`index != span.end()` test), which makes the tuplet control refuse such a selection and
`Tuplet.spanningFor` refuse the range. The writer then looks the two ends up with the throwing lookup of
confirmation 1, and the `addTupletBracket` guard goes. The change in `dom` is part of this pass; the tests
of `TupletValidator` and of the selection that pin the old behavior change with it. Left unsettled, as
the user did not mention them: grace notes and rests keep the behavior they have.

`applyTuplets` writes the two brackets on `line.getElement(range.begin())` and
`line.getElement(range.end())` (`NoteSpanBuilder.java:200-201`), and `addTupletBracket` returns
when that element wrote no note (`:210-212`). The value is produced: `TupletValidator` accepts a
bar or a breath mark as the last element of a span (`dom/TupletValidator.java:380-386`),
`RangeQueries.tupletSite` makes the site from the first to the last element that is not a grace
note (`ui/selection/RangeQueries.java`, `tupletSite`), and `Tuplet.spanningFor` builds the tuplet
on those two elements unchanged (`dom/Tuplet.java`). For such a tuplet the file gets
`<tuplet type="start">` and no stop. I did not run this, and I did not read what the reader does
with a start that has no stop.

- **A. The writer puts each bracket on the nearest element inside the range that wrote a
  `<note>`**: the first for the start, the last for the stop, found through
  `LineOutput.elements()`. The guard goes.
  - Con: a tuplet that ends on a barline reads back as one that ends on its last note, so the
    range differs after a save and a reopen. Whether the drawn bracket differs is not checked; if
    it does, this is a question for the user.
- **B. `Tuplet` never ends on such an element**: `dom` trims the range when it builds the tuplet,
  and the writer looks the two ends up with the throwing lookup of confirmation 1.
  - Con: the tuplet's range is then narrower than the selection that made it.
    `MusicEditOperations.toggleTuplet` (`ui/MusicEditOperations.java:246-250`) compares the
    selection's site with the tuplets on the line through `RangeQueries.tupletOverlap`, and I did
    not check whether a selection that sweeps in the trailing barline still counts as covering
    the trimmed tuplet. If it does not, the same selection stops toggling its own tuplet.
- **C. Nothing changes.**
  - Con: the file holds half a tuplet.

Lean: A now, and B recorded for the pass that owns `Tuplet`.

## Confirmations

**Decision:** Confirmed as written, with these corrections of the advisor: the throws named in 1, 12 and 9
use `RuntimeError.exit`; confirmation 3 keeps a named throw for a breath mark at index 0 (an unnamed
`IndexOutOfBoundsException` is not enough); confirmation 6 needs `Key.accidentalsFrom` to call `cancels`
for its sign test, so the policy has one copy, and the Javadoc sentence about the writer changes with
it; confirmation 8 gets the attribution offset as an enum on `CreditType`, not a boolean, and reverses
`findings-2.md` where it says `CreditEntry` and `CreditStyle` stay; confirmation 1 keeps a non-throwing
"wrote a note" query where a caller needs one (`LineOutput.emitted`).

### Types and total queries

1. **`BuildIndex` becomes a final class that owns its `IdentityHashMap`**, with
   `void record(StaffElement element, Note note)` and `Note noteOf(StaffElement element)`, which
   throws `IllegalStateException` when the element wrote no note. `ScorePartwiseBuilder.build`
   calls `new BuildIndex()`, and the comment at `ScorePartwiseBuilder.java:51` goes. Retires the
   constructor check (`BuildIndex.java:40`) and five null checks in `NoteSpanBuilder`, none of
   which a caller can produce:
   - `:99`, `addBeams`: the element is `Beam.Member.note()`, a `NoteElement` (`dom/Beam.java`).
   - `:159`, `applyTies`: the element passed `instanceof NoteElement` at `:153`.
   - `:233` and `:238`, `applyTrills`: both ends of a trill are pitched notes
     (`dom/Trill.java`, `illFormedReason`).
   - `:315`, `addSlide`: both callers pass a member of `LineOutput.emitted()` (`:303`, `:307`),
     which holds only elements that wrote a note (`MeasureBuilder.java:344-345`). This is the
     advisor lead of step 2.

   Every `NoteElement` and `RestElement` writes a `<note>`: `ElementType.noteValue()` is null only
   for a bar, a breath mark and a key change (`dom/ElementType.java`, `noteValue`).
   A `@Nullable noteOf` is ruled out: the five callers would each keep a branch that nothing
   reaches. `ide_find_references` on `songscribe.io.musicxml.BuildIndex#notes` answered ten
   usages: these five reads, `addTupletBracket` (`:208`, decision 4), the write at
   `NoteBuilder.java:177`, the read at `NoteBuilder.java:308` (confirmation 3), and two in
   `BuildIndex` itself.
2. **`MeasureBuilder` owns the loop over lines.** `static List<LineOutput> buildLines(BuildContext)`
   makes the `ScoreState` and builds each line; `ScorePartwiseBuilder.buildLines` adds the measures
   to the part and calls `NoteSpanBuilder.attach`. `ScoreState`, `newScoreState`,
   `isAtFirstMeasure` and `buildLine` become private. The only users outside `MeasureBuilder` are
   `ScorePartwiseBuilder.java:96` and `:101`. The invariant this closes: one `ScoreState` serves
   one score, in line order.
3. **`MeasureBuilder.appendElement` dispatches with an exhaustive `switch` over
   `ElementType.Kind`, and a breath mark gets its own branch.** `BARLINE` and `REPEAT` keep the
   three bar branches, `KEY_CHANGE` and `BREATH_MARK` one each, and `NOTE`, `GRACE_NOTE` and `REST`
   go to `appendNote`. The breath-mark branch calls
   `NoteBuilder.foldBreathMark(context, precedingNote, breathMark)` with the note of
   `outputs.get(elementIndex - 1)`. `NoteBuilder.buildNote` returns `Note`. Retires the `@Nullable`
   return (`NoteBuilder.java:94`), the check in `appendNote` (`MeasureBuilder.java:329`), and the
   exit in `foldBreathMark` (`NoteBuilder.java:310`): a breath mark stands only immediately after
   a note or a rest (`dom/StaffElementRun.java:390`, `dom/BreathMarkLoadPass.java:42`,
   `@invariant`), and that element wrote a note. The preceding note comes from the accessor of
   decision 1; if B is refused there, the branch keeps one null check that throws.
4. **`Dottable.noteValue()` is a total query in `dom`.** `ElementType.noteValue()` is nullable
   storage, and the two classes `Dottable` permits, `NoteElement` and `RestElement`, always have a
   value (`dom/ElementType.java`, class Javadoc: a constant carries a `NoteValue` exactly when its
   kind is a note, a grace note or a rest). `buildNote` reads it through the cast it already makes
   (`NoteBuilder.java:137`). Retires `value == null` (`NoteBuilder.java:105`). This is the "always
   derivable" answer of `design.md`.
5. **`KeyTransition.previous` is non-null.** `buildKey(context, Key)` writes fifths and mode, for
   measure 1; `buildKeyChange(context, KeyTransition)` calls it and adds the `<cancel>`. Retires
   the `@Nullable` (`MeasureBuilder.java:509`) and the check (`:403`). The record stays, because
   two adjacent `Key` parameters can be transposed.
6. **Move: "a change into this key from `sourceKey` draws cancellation naturals" goes to `Key`**,
   as `boolean cancels(Key sourceKey)` in `dom/Key.java`. It is a function of two `Key` values, and
   `Key` owns the cancellation policy (`Key.accidentalsFrom`). The writer's expression
   (`MeasureBuilder.java:404-406`) reads the list's first glyph to recover a fact `Key` already
   decided.
7. **`HeaderText.encodingDate` is a `LocalDate`.** `HeaderText.from` formats it to a string
   (`HeaderBuilder.java:95`) and `toEncodingDate` parses the string (`:168-170`).
   `toEncodingDate(LocalDate)` calls `newXMLGregorianCalendarDate` with the three fields and
   `DatatypeConstants.FIELD_UNDEFINED` for the time zone, which marshals as the same `YYYY-MM-DD`;
   `MusicXmlOutputFormatTest` pins the bytes.
8. **`CreditType` carries the style of its words; `CreditStyle` and `CreditEntry.attribution`
   dissolve.** The enum gets `@Nullable LeftCenterRight justify` (`CENTER` for `TITLE`),
   `@Nullable String xmlLang` (`"bn"` for `BANGLA_LYRICS`) and whether the credit takes the song's
   attribution offset (the seven from `COMPOSER` to `PLACE`). `CreditEntry` is
   `(CreditType, String text)`, and `addCredit` reads the style from the type. Today the pair is
   chosen at each of thirteen lines (`HeaderBuilder.java:296-322`), so `TITLE` with
   `CreditStyle.plain()` compiles. The two `@Nullable` components (`:339`, `:341`) move with the
   values and stay: each means the attribute is absent. `CREDIT_LANGUAGE_BANGLA` moves to
   `CreditType`. Deriving the offset from `fontKey == FontKey.ATTRIBUTION` is ruled out: a font
   change would move a credit.
9. **`positionOf` is total: it returns `int` and throws `IllegalStateException` when the node is
   absent.** Retires `@Nullable Integer` (`MeasureBuilder.java:649`) and three null branches
   (`:167`, `:573`, `:602`). Each caller passes a node that `NoteContent` took from the same list
   (`:344`), and no builder removes an item from a measure: the four builders that hold a measure
   list call only `add`.
10. **`LyricBuilder.addLyrics` switches over the sealed `Lyric`** (`Lyric.Syllable`,
    `Lyric.Carrier`; `dom/Lyric.java`) in place of `if` / `else if` (`LyricBuilder.java:71`,
    `:80`), so a third kind does not compile. The redundant early return on an empty map
    (`:59-61`) is deleted: the loop does nothing for one.

### Dead guards and defects

11. **The condition in `attachEndingSplit` (`MeasureBuilder.java:544`) is always true, and goes.**
    The split is a `REPEAT_RIGHT` that stands before the end (`Ending.illFormedReason`,
    `splitIndexOf`), so `appendBar` set `measureAfter` (`:302`), and the left barline of a
    `REPEAT_RIGHT` output is written only at `:547`.
12. **Defect: `NoteBuilder.notationOrder` returns `ORDER_OTHER` for an unknown member**
    (`NoteBuilder.java:226`), an arbitrary default. No caller passes one: `addNotation` receives a
    `Tied`, a `Tuplet`, an `Ornaments`, a `Slide`, an `Articulations`, a `Dynamics` or a `Fermata`
    (`NoteSpanBuilder.java:190`, `:221`, `:276`, `:323`; `NoteBuilder.java:241`, `:286`, `:298`).
    The arm throws `IllegalStateException`, and `ORDER_OTHER` is deleted. The arm itself stays,
    because the members of `<notations>` share no supertype.
13. **`style != null` in `isInvisibleRightBarline` (`MeasureBuilder.java:622`) is dead.** Every
    `Barline` in a measure comes from `buildBarline`, which always sets the style (`:474-476`).
14. **`applyHairpins` becomes two loops over the line's hairpins: every stop, then every start.**
    The two maps, the `starting.isEmpty()` return (`NoteSpanBuilder.java:345`) and the walk over
    every element go. The order on one note is unchanged: each wedge is inserted directly before
    the annotation or the note, so wedges land in insertion order, and stops are inserted first.
15. **Defect: four lambdas are indented at the wrong depth** (`NoteBuilder.java:258-262`,
    `:280-284`, `:293-297`; `DirectionBuilder.java:175-179`, `:263-267`).

### What stays

16. **The `relative -> { setRelativeX; setRelativeY }` lambda stays at its eleven
    `MusicXmlUnits.writeOffset` call sites.** The generated classes share no supertype
    (`jet_brains_find_symbol` on `Wedge` with `search_deps`: `public class Wedge`, no `extends` or
    `implements`), so nothing can name "has `relative-x` and `relative-y`". Two method references,
    `writeOffset(offset, x::setRelativeX, x::setRelativeY)`, are ruled out: two adjacent
    `Consumer<BigDecimal>` parameters can be transposed, and the compiler accepts it.
17. **`ElementOutput`'s four `@Nullable` fields** (`MeasureBuilder.java:181-187`) stay as storage,
    as decision 1 settles. **`NoteContent.annotation`** (`:153`) stays: a note can have none.
18. **Honestly partial, each a value the model can lack**: the two direction builders' returns
    (`DirectionBuilder.java:94`, `:246`) with `addIfPresent` (`MeasureBuilder.java:443`);
    `repeatDirection` (`MeasureBuilder.java:469`); the tie (`NoteSpanBuilder.java:175`); the beam
    run at a level and the level after the last (`:114`, `:117`); the glissando with no next note
    (`:299`); the accidental and the stem (`NoteBuilder.java:347`, `:363`); the tuplet of a note
    (`Ticks.java:86`, `NoteBuilder.java:120`); the zero shift that keeps an attribute out of the
    file (`MusicXmlUnits.java:61`, `:70`, and `RelativeTenths`).
19. **`SyllabicMapping.forCarrierKind` returning null, and the `continue`**
    (`LyricBuilder.java:74`): a `HYPHEN` or `COMPOUND` carrier is in every song with a word of two
    notes, and the file does not store one.
20. **The optional texts of the header**: an empty number (`HeaderBuilder.java:105`), an empty
    place (`:192`), a blank credit (`:372`) and an empty tempo description
    (`DirectionBuilder.java:80`) each leave an element out, and songs hold all four.
21. **Throws that the compiler or a checked exception forces**: `hookValue`'s `NONE` arm
    (`NoteSpanBuilder.java:131`), `toEncodingDate`'s catch (`HeaderBuilder.java:171`), and
    `Ticks.performed`'s rethrow (`Ticks.java:95`), which step 2 settled.
22. **`ElementFormatter.characters` returning on empty text** (`MusicXmlSerializer.java:286`) is
    live: `ScorePartwiseBuilder.java:81` sets an empty `<part-name>`, `MeasureBuilder.java:367` an
    empty `<senza-misura>`, and `HeaderBuilder.java:109` an empty `<movement-title>` for a song
    with no title. `<a/>` is the file's form for them.
23. **`NamespaceFreeHandler.attributeName` throwing** (`MusicXmlSerializer.java:172`): only
    `HeaderBuilder.java:280` and `:389` set a namespaced attribute, both `xml:lang`. A builder that
    sets another cannot be stopped by a type, because the setters are generated. The five
    `unsupported()` methods are forced by `ContentHandler`.
24. **`MetronomeReorderer`'s precondition holds**: `buildMetricModulationDirection` adds one note,
    the relation and one note (`DirectionBuilder.java:181-183`). Its two `@Nullable Integer`
    lookups (`MusicXmlSerializer.java:386`, `:396`) miss for a tempo `<metronome>`, which has
    neither child. `pendingElement` (`:246`) and `recording` (`:411`) are states of the stream.
25. **`MusicXmlWriter` holds no guard and no `@Nullable`.** `byte[]` and the single
    `MusicXmlSerializer.CHARSET` already keep a caller from naming a charset.
26. **The two unguarded casts stay**: `(KeyChangeElement)` (`MeasureBuilder.java:315`) and
    `(Dottable)` (`NoteBuilder.java:137`). After confirmation 3 each follows a `Kind` that admits
    one class (`ElementType.newInstance`).
