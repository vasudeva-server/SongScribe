# Design Pass 16d2 — Step 2 findings: class design

Paths are relative to `src/main/java/songscribe/`. A line number is the line in the tree at
`b2d9a9b44`.

## Decisions

### D1. Is a glissando a pair that the reader matches, or a property of its note?

The model holds a glissando on one note: `ElementWrite.SetSlide(Slide.GLISSANDO)`
(`io/musicxml/MeasureMapper.java:1047`), and `GlissandoLoadPass.run` judges whether a pitched note
follows it on its line (`dom/GlissandoLoadPass.java`). The writer derives the stop from the note:
`NoteSpanBuilder.applyGlissandos` puts `STOP` on the next note and `START` on the note itself. The
reader pairs the two again (`MeasureMapper.resolveSlides`, `:1028-1058`, with `OpenSlide`, `:191`,
and `markedNote`, `:1255`).

The pairing holds a defect that either option below removes. For two glissandos in a row, on
notes A and B, the writer gives B a `STOP` and then a `START` (`applyGlissandos` adds the `STOP`
of A's glissando in the turn of A and the `START` of B's in the turn of B;
`NoteBuilder.addNotation` keeps the order of members of equal rank). `NoteMapper.slideType`
(`io/musicxml/NoteMapper.java:457`) returns the type of the first `<slide>` only, and
`resolveSlides` reads `STOP` and `START` as alternatives (`else if`). So B's `START` is not read,
the `STOP` on the note after B finds nothing open, and the second glissando is removed and
reported as `GLISSANDOS_REMOVED` / `NO_START`. This is read from the code and was not run.
`jet_brains_find_symbol("*lissando*", src/test/java/songscribe/io/musicxml)` answers one test
method, `GraceGlissandoReadTest.testAGlissandoFromAGraceNoteAtALinesEndToTheNextLineIsRemovedAndItsLineReported`,
so no test reads two in a row.

- **A. A property of the note.** `NoteMapper` reads "this note starts a slide" as it reads the
  tie's start (`startsTie`, `:486`, "Only the start is read: the end note is derived from the
  anchor") and writes `SetSlide(GLISSANDO)` among the note's detached writes, beside the fall
  (`NoteMapper.noteWrites`, `hasFall`). `resolveSlides`, `OpenSlide`, `markedNote`, `slideType`
  and the on-line write at `MeasureMapper.java:1047` are deleted, and the reader then writes no
  note after it is on a line. `GlissandoLoadPass` stays the one judge.
  - Pro: one judge of a glissando; the reader's shape follows the model's; two in a row read
    correctly with no ordering rule.
  - Con: in a damaged file, three cases change what the Messages panel reports. A `STOP` with no
    `START` is no longer reported (nothing is removed from the song). A `START` with no `STOP` is
    no longer removed: the glissando is kept when a pitched note follows it, and otherwise
    `GlissandoLoadPass` reports it as `UNBOUND` and not `NO_END`. A `START` on a rest is dropped
    with no `WRONG_ELEMENT` entry, because a rest takes no note write.
- **B. A pair, kept in the pairing of C2.** The glissando becomes one more span kind of the one
  pairing loop, with the rule that a note that carries both ends closes the open one before it
  opens the next, and the reader of its ends returns both.
  - Pro: every damaged-file report stays as it is.
  - Con: two judges of one mark. The reader pairs a mark that the model does not hold as a pair,
    and `GlissandoLoadPass` then judges the same glissando by its neighbor; the on-line write at
    `:1047` stays the reader's only write to a note on a line.

I lean to A, because the tie is the settled precedent for a mark whose end is derived
(`NoteMapper.startsTie`, `MeasureMapper.resolveTies`, `:1094`), and because the three changed
reports concern only a damaged file. I am not certain that the three reports may change without
the user's word; if they may not, B is the answer.

**Decision:** A. A glissando is a property of its note. `NoteMapper` reads "this note starts a slide"
by a scan of every `<slide>` of the note for a `START` (not the first one only), and writes
`SetSlide(GLISSANDO)` among the note's detached writes, beside the fall. `resolveSlides`, `OpenSlide`,
`markedNote`, `slideType` and the on-line write at `MeasureMapper.java:1047` are deleted;
`GlissandoLoadPass` is the one judge. The three report changes need no user answer: a stop with no
start loses nothing from the song (`guides/subsystems/change-report.md`), and `startsTie` already
ignores a `<tied>` stop; a start with no stop is a construct the writer never emits
(`guides/subsystems/musicxml.md`), and `UNBOUND` is true of it; a slide on a rest is dropped with no
report, as a fall on a rest is today (`NoteMapper.map`, `case RestElement`).

### D2. Which type is "an attachment a reader has finished"?

Three things carry the same pair, an attachment and how far the user moved it, until the element
it binds to exists:

- `ReadAnnotation(Annotation annotation, UserOffset offset)` (`io/ReadAnnotation.java:39`).
  `ide_find_references(songscribe.io.ReadAnnotation, production)` answers ten usages; none reads
  `annotation()` or `offset()` outside `attachTo` (`:62-64`).
- `MovedMark<T>(T mark, UserOffset offset)` (`io/musicxml/MeasureMapper.java:230`), for a tempo
  change and a beat change, unpacked at `:826-843` into the three-argument
  `DocumentValidation.attachUnique`.
- the parameters of `DocumentValidation.attachUnique(StaffElement, Attachment, UserOffset)`
  (`io/DocumentValidation.java:75-80`), which sets the offset on the attachment and calls the
  two-argument overload.

`Attachment` already carries the offset (`Attachment extends OffsetMark`;
`OffsetMark.setUserOffset`), and `NoteMapper.putAt` (`io/musicxml/NoteMapper.java:436-439`)
builds a finished attachment that way. So in both options `MovedMark` and the three-argument
overload are deleted, and the offset is set where the attachment is built. What is open is
whether a reader-side type holds the finished attachment and owns the write that
`DocumentValidation.attachUnique(StaffElement, Attachment)` (`:52-69`) does today, the one member
of `DocumentValidation` that writes the model.

- **A. `ReadAttachment` in `songscribe.io`.** `ReadAnnotation` becomes it: a value that holds one
  `Attachment` with its offset set, built by a factory that takes the offset, with
  `ReadAnnotation.fromText` as its factory for an annotation and `attachTo(StaffElement)` as its
  one operation, which holds the body of `attachUnique`. The pending slots of the MusicXML reader
  (`MeasureMapper.java:688`, `:779-780`) and the result of `AnnotationIO.AnnotationReader.build`
  (`io/AnnotationIO.java:148`) hold it.
  - Pro: the write and the refusal of a second attachment of one kind have one owner beside the
    readers, and `DocumentValidation` holds only refusals and parses.
  - Con: the six legacy sites that attach at once (`io/StaffElementIO.java:398`, `:414`, `:452`,
    `:556`, `:568`, `io/OriginalBodyReader.java:168`) build the value and consume it in one
    expression.
- **B. No reader-side type.** A finished `Attachment` is the value; `ReadAnnotation` is deleted,
  `fromText` returns the `AnnotationAttachment`, and the pending slots hold an `Attachment`.
  - Pro: no wrapper around a type that already carries everything.
  - Con: `attachUnique` and `fromText` are then static methods with no owning type in
    `songscribe.io`: they stay in `DocumentValidation`, against the claimed finding that the write
    leaves it, or go to a new static holder.

I lean to A, because the value is held across calls at four places (the three pending slots and
`AnnotationReader.build`), so the type is not only built and consumed in one expression.

**Decision:** neither A nor B as written. A `ReadAttachment` carries no invariant, because
`Attachment` already holds the offset. The value is the finished `Attachment`: `ReadAnnotation`,
`MovedMark` and the three-argument `attachUnique` are deleted, and the offset is set where the
attachment is built, as `NoteMapper.putAt` does. `DocumentValidation` keeps only the refusal of a second
attachment of one kind, and does no write; each caller writes by the branch it knows statically
(`ElementWrite.writeDetached` for a detached element, `Line.write` for one on a line,
`DocumentValidation.java:62-68`). The MusicXML binding calls no refusal, because it cannot reach one
(one pending slot for each kind, `MeasureMapper.java:688`, `:779-780`), and writes with `Line.write`.
`fromText` becomes a member of `DocumentValidation` beside `convert`:
`(@Nullable String text, Annotation.Alignment, Direction) : @Nullable Annotation`, which holds the null
check, the `Annotation.hasText` test, the "Corrupt document" log and `Annotation.of`, and takes no
offset. Each caller wraps the result in an `AnnotationAttachment` and sets the offset there. Step 3
decides whether a type carries the corrupt case.

## Confirmations

**Decision:** confirmed as written, except C1, C3 and C5, which carry their own line.

### C1. `MeasureMapper` splits into the walk, the pairing and the binding of direction marks

**Decision:** as written, with the order of the passes kept as today: endings, annotations, tempos and
beat changes, hairpins, then the note spans (`MeasureMapper.java:324-332`). `ChangeReport.Builder.build`
(`dom/ChangeReport.java:67-76`) keeps the order of record, so the diagram's order would change the order
of the Messages panel.

`MeasureMapper` (`io/musicxml/MeasureMapper.java:119-1258`) is three concepts. Its members divide
with no overlap but the damage report:

- the walk: `currentDraft` (`:240`), `lineStartMeasureIndex` (`:247`), `features` (`:274`),
  `flatten` through `walkNote` (`:335-604`);
- the pairing: the six `pending*` lists (`:255-271`), `OpenMark` and its five records
  (`:184-197`), `OpenEnding` and its two (`:199-221`), `WedgeStart`, `SpanEnds`, `resolveEndings`
  (`:606`), `resolveHairpins` (`:918`), and `resolveSlides` through `endsOnOneLine` (`:1028-1205`). None of
  these is read by `resolveAnnotations` or `resolveMetronomes`;
- the binding of marks that a `<direction>` states for the next element: `DirectionContent`
  (`:176`), `BuiltTempo`, `resolveAnnotations` (`:687`), `annotationOf`, `readDirection`, `textOf`,
  `resolveMetronomes` (`:771`), `buildTempo`, `buildBeatChange`, `beatUnitOf`. These write the
  song at once (`song.setTempo`, an attachment on a placed element) where the pairing defers to
  `PendingMarks`.

```
SongMapper.map
  └─ MeasureMapper.map(score, song, features) : PendingMarks
        │  the walk: line split, keys, barlines, notes (NoteMapper)
        │  gives List<WalkedChild>, immutable
        ├─ DirectionMarks.bind(children)      annotations, tempos, beat changes
        ├─ SpanPairing.pair(children)         : PendingMarks
        └─ DroppedMarks (one, built with the song; both hold it)
```

- **`MeasureMapper`** keeps `map` and the walk, and holds `ReaderChanges` as now.
- **`WalkedChild`** is what the walk gives for one child of a measure: the measure index, the
  child, the line, the last element, the ending host, the annotation host and the `NoteSite`. It
  is an immutable record. `ChildSite` (`:141-174`) stays private to `MeasureMapper` as the walk's
  working state, with `mergedIntoLaterBarline` and `mergedBackwardHalf`, which only the walk reads
  (`:472-547`). Today `ChildSite` is both: the passes receive a type whose every field the walk
  can still write.
- **`SpanPairing`** holds the pending lists and returns the `PendingMarks`.
- **`DirectionMarks`** holds the binding. It records a shown hidden tempo through the
  `ReaderChanges` that `MeasureMapper` passes.
- **`DroppedMarks`** holds `dropDamaged`, `drop`, `dropPending`, `on`, `through` and `Unbound`
  (`:228`, `:1210-1250`), which both the pairing (`:946`, `:1201`) and the binding (`:695`, `:710`,
  `:795`, `:811`, `:847-848`) use.

Structures ruled out:

- One class, as now: the three sets of fields and nested types above share one scope, so nothing
  stops a binding method from reading a pending list.
- Two classes, the walk and every pass: the pass class still holds two outputs, the deferred
  `PendingMarks` and the writes to the song.
- The damage report inside `ReaderChanges`: `ReaderChanges` collects one fact for each line and
  reports each once at the end in a fixed order (`io/ReaderChanges.java`, `reportTo`); a damaged
  mark is reported once for each mark, as it is met (`MeasureMapper.java:1236-1239`).

### C2. One pairing loop, shaped around the span kind

What varies between the spans that a `<note>` bounds is the kind: its heading, how a note states
its ends, what its start carries, and what a closed pair becomes. `resolveBeams` (`:1060-1081`),
`resolveTuplets` (`:1109-1134`) and `resolveTrills` (`:1158-1183`) are the same loop three times:
a start drops what is open as dangling and opens; a stop with nothing open is an orphan; a stop
closes; what is open at the end dangles. `OpenBeam`, `OpenTuplet`, `OpenTrill`, `OpenSlide` and
`OpenHairpin` (`:189-197`) differ only in what the start carried, and the sealed `OpenMark`
exists so that `dropDangling` (`:1219`) can take any of them.

The structure: one generic record for an open span, the opener with what its start stated; one
value for what a note says of a span, its ends as `Set<NoteMapper.SpanEnd>` with what the start
states, which `NoteMapper.TupletMarker` (`NoteMapper.java:133`) and `TrillMarker` (`:154`) become
and which `primaryBeamType` (`:471`) returns in place of a `BeamValue`; and one loop in
`SpanPairing` that takes the kind. The hairpin's open span is the same generic record. Keeping
three loops is ruled out by the repeated state machine, which let the fourth copy,
`resolveSlides`, read its two ends as alternatives (D1).

### C3. What the pairing does not abstract

**Decision:** as written, except `WalkedChild`: it is a sealed type with one record for each kind of child
(note, barline, direction, other), built at the walk's one dispatch (`MeasureMapper.java:352-361`). The
note record carries the `NoteSite`, and the barline record carries the ending host, so the passes do not
test `instanceof` again (`:617`, `:691`, `:783`, `:923`).

- **The ending** (`resolveEndings`, `:606-660`) keeps its own loop and `OpenEnding`: its start
  sits on a barline and either anchors there or awaits the next note, and its stop ends on the
  barline's element or the last element before it. No note states either end.
- **The hairpin** (`resolveHairpins`, `applyWedges`, `closeHairpin`) keeps its own loop: its ends
  are `<direction>`s that bind to the next note first, several may bind to one note, and the
  order of start and stop on a shared note depends on whether one is open (`applyWedges`
  Javadoc).
- **The tie** (`resolveTies`, `:1094-1100`) is no span kind: it has one end in the file.
- **`WalkedChild.child` stays an `Object`** told apart by `instanceof`: the graph's
  `getNoteOrBackupOrForward()` is a `List<Object>` with no common supertype.

### C4. The current line is one value

`currentDraft` (`:240`) and `lineStartMeasureIndex` (`:247`) are null together before the first
line and are set together only in `startNewLine` (`:378-383`), but they are two `@Nullable`
fields, and `applyFifths` checks each on its own (`:416-420`, `:437-439`). `MeasureMapper` owns one
`@Nullable` value for the open line, the draft with the measure index it started at.

### C5. The `MusicXmlUnits` parse wrappers are deleted

**Decision:** as written. The write of `<type>` is `NoteTypeMapping.toMusicXml(value)`
(`NoteBuilder.java:95`, `:138-139`), with no white space, so the `trim()` at `NoteMapper.java:203` goes
too, and the `@param typeToken` of `NoteTypeMapping.fromMusicXml` no longer says "trimmed". The
`number.trim()` at `ProxyMusicAccess.java:248` goes on the same ground once the build reads the write
of the lyric number and finds no white space.

`MusicXmlUnits.parseIntOrThrow` and `parseDoubleOrThrow` (`io/musicxml/MusicXmlUnits.java:125-131`)
are no unit conversion and add only `trim()`. The writer writes each value they read with no
white space: `Integer.toString` for `<per-minute>` (`DirectionBuilder.java:137`), and
`String.valueOf` of a `double` for the row height, the line rest and a font size
(`HeaderBuilder.java:211`, `:217`, `:358`). `guides/subsystems/musicxml.md` forbids a
normalization for a construct the writer never emits. The four callers
(`MeasureMapper.java:875`, `HeaderMapper.java:227`, `:326`, `:392`) call the `DocumentValidation`
member of the same name. Making the wrappers a member of a reader type is ruled out by that rule:
the `trim()` would stay.

The `trim()` of a token goes on the same ground: `MeasureMapper.java:874` and `:910`
(`BeatUnit.token()`, `DirectionBuilder.java:133`, `:196`) and `NoteMapper.java:528`
(`NoteTypeMapping.toMusicXml`, `NoteBuilder.java:364`). `NoteMapper.java:203` goes with them; the
write of `<type>` was not read, so the build reads it first.

### C6. What stays

- **`NoteMapper` keeps the readers of a note's span ends** (`primaryBeamType`, `startsTie`,
  `tupletMarker`, `trillMarker`, `:471-590`) beside `map`: both read the same `<notations>`
  through `notationChildren`, so every read of a `<note>` is in one class.
- **`ProxyMusicAccess` stays one static type**, not one for each element: the guide names it as
  the one boundary to the graph that a mapping class never calls.
- **`SongMapper` stays apart from `MusicXmlReader`**, though `map` has one caller
  (`ide_find_references(SongMapper#map)`: `MusicXmlReader.java:54`). Dissolved, the public entry
  would hold the order rule of the mapping (`SongMapper.java:37-42`) and name `HeaderMapper`,
  `SongLoad`, `SupportedFeature` and `ProxyMusicAccess`.
- **`SpanEnds` stays beside `MarkEnds`**: `SpanEnds` is the two ends as the file states them, on
  any lines, and `through` reports both lines; `MarkEnds.of` answers null for two lines.
- **`NoteSite`, `EndingMarker`, `MappedNote`, `NoteFact`, `TupletTime` and its two records** each
  are one concept with one type.

### C7. No dead member

`ide_find_references`, each with a production caller: `ProxyMusicAccess#noteTypeToken`
(`ProxyMusicAccess.java:201`), `#encoding` (`:132`), `#isYes` (`:151`), `#integer`
(`NoteMapper.java:529`, `:541`), `#jaxbValues` (`ProxyMusicAccess.java:109`, `:138`,
`NoteMapper.java:411`), `#elementName` (`ProxyMusicAccess.java:99`, `NoteMapper.java:400`),
`#firstPart` (`MeasureMapper.java:292`), `#firstJaxbValue` (`NoteMapper.java:320`, `:369`,
`HeaderMapper.java:235`, `:238`), `#keyFifths` (`MeasureMapper.java:393`);
`MusicXmlReader#read(byte[])` (`MusicXmlReader.java:50`); `ReadAnnotation#fromText`
(`AnnotationIO.java:154`, `MeasureMapper.java:736`); `ReadAnnotation#attachTo`
(`StaffElementIO.java:464`, `MeasureMapper.java:705`). Every other member of the target is
private and is read in the bodies read for this step.
