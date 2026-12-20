# Design Pass 16d2 — Step 3 findings: unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/`. A line number is the line in the tree at
`7dca1c5da`.

**Guards retired: 17 items** — D1 and C1–C16 (D2 moves a partial conversion; it retires none). `@Nullable` is among them in eight: D1, C1, C2, C3, C4,
C5, C7, C16.

**Types introduced: 3** — `StemMapping` (C9), `RepeatMerge` (C16) and `WalkedChild.LeadingDirection` (D1,
option A). Each carries an invariant the code checks at runtime now.

## Decisions

### D1. What does a child that comes before the first line become?

`MeasureMapper.openLine` is null until the first `<print new-system="yes">` (`io/musicxml/MeasureMapper.java:107`,
`:219-223`). The null spreads as a `@Nullable Line` through `currentLine` (`:209`), `WalkedChild.line()`
(`io/musicxml/WalkedChild.java:41`) and its four records (`:74`, `:101`, `:106`), `Unbound.line`
(`Unbound.java:31`), `SpanPairing.OpenEnding.line` and `AwaitingNote.line` (`SpanPairing.java:69-76`),
`DroppedMarks.dropDamaged(…, @Nullable ChangeLines where)` and `DroppedMarks.on(@Nullable Line)`
(`DroppedMarks.java:51`, `:69`), and the guard `if (open == null) return` of `applyFifths` (`MeasureMapper.java:258-262`).

What the writer emits before the first `<print>`: exactly one child, the song's tempo `<direction>`
(`MeasureBuilder.build`: `buildTempoDirection` is added before `buildNewSystemPrint`, and `buildAttributes`
after it). Every other child comes after the print. A note and a barline with an element already refuse a
file that puts them earlier (`requireCurrentDraft`, `MeasureMapper.java:411-420`); an invisible barline, a
`<key>`, a direction and any other child do not.

- **A. Refuse every child but the leading tempo before the first line.** The walk refuses a `<key>`, an
  invisible barline or any other child with `DocumentValidation.corrupt` when `openLine` is null.
  A `<direction>` met there becomes `WalkedChild.LeadingDirection(measureIndex, Direction)`, which has no
  line. Only `DirectionMarks.bindMetronomes` reads it, as the song tempo; it refuses a leading direction
  that holds anything else (an annotation, a wedge, a second tempo, a beat change). `line()` is then total on
  every other child, and `Unbound.line`, `OpenEnding.line`, `AwaitingNote.line`, `DroppedMarks.where`,
  `DroppedMarks.on` and the `applyFifths` guard are deleted.
  - Pro: a mark the file puts where no line exists is a damaged file, as a note there already is, so the
    report never names "no line".
  - Con: a hand-damaged file with a `<key>`, an annotation, a wedge or an invisible barline before its first
    `<print>` is refused where it now opens (the `<key>` is ignored, the annotation is dropped and reported
    with no line). No file SongScribe wrote has one.
- **B. Keep the null.** Each of the places above stays `@Nullable`.
  - Pro: such a damaged file keeps opening.
  - Con: nine members carry a null that only a file the writer never produces can set, and
    `DroppedMarks.on` is a total-looking helper whose null branch only that file reaches.

This is not a question for the user as I read `guides/subsystems/musicxml.md` (the provenance gate lets only
SongScribe's own files in, so a hand-damaged file is not a case the app is asked to serve); if the advisor
reads it as one, it goes to the user.

**Decision:** A, corrected. Not a question for the user: `guides/subsystems/musicxml.md` settles how the
reader treats what the writer never writes. The stated con is wrong in part: an annotation or a wedge before
the first `<print>` binds today to the first note, and is dropped only when no host follows. The walk refuses
only where a line is needed: a `<key>` and every barline, the invisible one included, go through
`requireCurrentDraft`. A `<direction>` before the first line becomes `WalkedChild.LeadingDirection(measureIndex,
Direction)`, which has no line; `bindMetronomes` reads it as the song tempo and requires its `<metronome>`,
and nothing else. Every other child before the first line is an `OtherChild`. `line()` leaves the
`WalkedChild` interface: each record that a pass reads a line from carries a non-null `Line`, and
`OtherChild` carries none. `Unbound.line`, `OpenEnding.line`, `AwaitingNote.line`, `DroppedMarks.where` and
`DroppedMarks.on` become non-null, and the `applyFifths` guard goes. The rule "the first tempo of the first
measure is the song's own" stays.

### D2. Where does the corrupt annotation go?

`DocumentValidation.statedAnnotation(@Nullable String, Alignment, Direction) : @Nullable Annotation`
(`io/DocumentValidation.java:77-86`) logs and returns null for a stated annotation with no text, "dropped,
not refused". It is the one member of `DocumentValidation` that neither refuses nor parses, under a class
Javadoc that says "The refusals of a damaged document" (`:36-39`). Its callers are `AnnotationIO.AnnotationReader.build`
(`io/AnnotationIO.java:153`, the legacy reader) and `DirectionMarks.annotationOf` (`DirectionMarks.java:141`)
(`ide_find_references`). The promise to drop is settled: the contract at the start commit states it, and a
blank annotation loses nothing the user sees, so it needs no report. What is open is the owner of the
conversion. `Annotation.hasText` and `Annotation.of` (which throws on blank text) already exist on the type
(`dom/Annotation.java`).

- **A. `Annotation.from(@Nullable String text, Alignment, Direction) : @Nullable Annotation`** on the type, as
  `SyllableText.from` and `TupletGrade.from` are partial factories on theirs. `statedAnnotation` is deleted;
  `DocumentValidation` holds only refusals and parses again. The log line goes: a blank annotation loses no
  information.
  - Pro: the operation is a function of the annotation's own text rule (`hasText`), so the rule and its
    conversion sit together; both readers call one member.
  - Con: `Annotation` gains a third entry for the same rule (`of` throws, `hasText` tests, `from` answers
    null); the "Corrupt document" diagnostic in the log is lost.
- **B. Keep it in `DocumentValidation`** and widen its Javadoc to "the refusals and conversions of a
  document".
  - Pro: the log stays; no change in `dom`.
  - Con: the class keeps one member that does not refuse, and the rule that a blank annotation is no
    annotation stays in `io` while `hasText` is in `dom`.

**Decision:** A, with the log kept. `Annotation.from(@Nullable String text, Alignment, Direction) : @Nullable
Annotation`, as `SyllableText.from`, `TupletGrade.from` and `BeatsPerMinute.from` are; a third entry for one
rule breaks nothing. `DocumentValidation.statedAnnotation` is deleted. Each reader logs its own drop when
`from` answers null, as `NoteMapper.mapLyric` does for a blank syllable.

## Confirmations

**Decision:** confirmed as written, except those that carry their own line.

### C1. `ProxyMusicAccess.firstPart` is refused, not null

`firstPart` (`io/musicxml/ProxyMusicAccess.java:114`) answers null for a score with no part and
`MeasureMapper.map` skips the body for it (`MeasureMapper.java:127-129`). `ScorePartwiseBuilder.build`
always writes `<part>` (`buildPart`), so no document the writer wrote is without one. The member becomes
`ScorePartwise.Part firstPart(ScorePartwise)` through `require(…, "<score-partwise> has no <part>")`, the
`if (part != null)` is deleted, and `bindMetronomes`' own `children.isEmpty()` stays (C20). I did not read the
schema copy that the parser compiles for the part's cardinality; either way no producer of the null remains.

### C2. `ProxyMusicAccess.encoding` is refused, not null

`supports` returns `List.of()` for a score without `<encoding>` (`ProxyMusicAccess.java:131-136`), and
`encoding` (`:123`) has that one caller (`ide_find_references`: `ProxyMusicAccess.java:132`). A document
without `<encoding>` has no `<software>`, and `SoftwareProvenance.check(null)` throws
`ForeignSoftwareException` (`SoftwareProvenance.java:78-82`, called at `MusicXmlParser.java:135`) before
`SongMapper` runs. So the null is unreachable. `encoding` becomes total through `require` and `supports`
loses its early return. A default list here would also read a missing declaration as "no feature", the
silent default `guides/subsystems/musicxml.md` forbids.

### C3. `keyFifths` is refused, not null

`keyFifths` answers `@Nullable Integer` and `mapAttributes` skips a `<key>` without it
(`ProxyMusicAccess.java:145`, `MeasureMapper.java:235-239`). `MeasureBuilder.buildKey` sets `<fifths>` on
every `<key>` it writes (`setFifths(BigInteger.valueOf(newKey.fifths()))`). Becomes `int keyFifths(Key)`
through `require(…, "<key> is missing its <fifths> element")`, and the `if (fifths != null)` is deleted.
`MeasureMapper` then reads a `<key>` that the writer always completes.

### C4. `noteTypeToken` is inlined

`ProxyMusicAccess.noteTypeToken` (`:195`) has one caller, `requireNoteTypeToken` (`:201`)
(`ide_find_references`), and `requireNoteTypeToken` one, `NoteMapper.elementTypeOf` (`NoteMapper.java:203`).
`requireNoteTypeToken` reads `note.getType()` and its value through `require`, with the message it has now;
`noteTypeToken` is deleted.

### C5. `ProxyMusicAccess.elementName` is total

`elementName` answers `@Nullable String` for `element.getName() == null` (`ProxyMusicAccess.java:84-87`), and
`NoteMapper.elementNames` skips a null (`NoteMapper.java:412-416`). `JAXBElement`'s constructors reject a
null name (Jakarta XML Binding API: "`IllegalArgumentException` if `name` or `declaredType` is null"), and the
graph builds every element through them, so no producer of the null exists. `elementName` returns
`String`, the two null branches are deleted.

### C6. `ProxyMusicAccess.integer` is deleted; an absent count is damage, not 0

`NoteMapper.tupletTime` reads `<actual-notes>` and `<normal-notes>` through `integer(value, 0)`
(`NoteMapper.java:532`, `:544`; the only two callers, `ide_find_references`), so an absent element and the
number 0 are one value, and the checks `normalNotes <= 0` and `TupletGrade.from(0) == null` then report it. The
writer writes both (`NoteBuilder.buildTimeModification`) next to every stated ratio. `tupletTime` reads the
`BigInteger` itself: absent, or not a positive `int`, is `UnreadableTupletTime(MarkDamage.NORMAL_NOTES)` /
`UnreadableTupletTime(MarkDamage.TUPLET_NUMBER)` as today. `integer` is deleted. The reports do not change.

### C7. `TupletStart.time` is total

**Decision:** as written; `tupletTime` is called only for a note that starts a tuplet.

`TupletStart.time` is `@Nullable TupletTime` for "no `<time-modification>`", and `SpanPairing.closeTuplet`
reports `case null` as `MarkDamage.TUPLET_NUMBER` (`NoteMapper.java:127`, `:516-519`; `SpanPairing.java:408`),
the same entry that `UnreadableTupletTime` gives for an unreadable grade. A note that starts a tuplet and has
no `<time-modification>` is the `UnreadableTupletTime(TUPLET_NUMBER)` the sealed type already has. `tupletMarker`
passes the result of `tupletTime(@Nullable TimeModification)` and `TupletStart.time` becomes non-null;
`case null` is deleted. A note that starts no tuplet has no `TupletStart`, so a note with none still reads.

### C8. `lyricNumber` refuses what it now defaults

`ProxyMusicAccess.lyricNumber` answers 1 (`DEFAULT_LYRIC_NUMBER`) for an absent `number` and for text that is
no integer (`ProxyMusicAccess.java:239-252`), so a damaged `<lyric number="x">` becomes the Latin verse. The
writer writes `number` on every `<lyric>` (`LyricBuilder.addLyrics`). Both become
`DamagedDocumentException`: absent through `require`, non-numeric through
`DocumentValidation.parseIntOrThrow`. `DEFAULT_LYRIC_NUMBER` and its "Lenient, matching StaffElementIO"
Javadoc go. A number that is an integer and names no script stays dropped and reported
(`LyricNumbers.toScript`, `UnknownLyricNumberReadTest`).

### C9. The stem is one value: `StemMapping` and `Stem`

**Decision:** as written, with `Direction` as the mapped type (`Stem` is sealed, and `Stem.AUTO` writes no
`<stem>`). `ProxyMusicAccess.stemValue(Note) : @Nullable StemValue`, beside `accidentalValue`, reads the
`<stem>` and requires its value; `NoteMapper` passes the value to `StemMapping.fromMusicXml`.

`ProxyMusicAccess.hasStem` and `stemIsUp` (`:229-237`) are two booleans for three states, and `stemIsUp` reads
`StemValue.NONE` and `DOUBLE` as down. The writer writes only `UP` and `DOWN`
(`NoteBuilder.buildStem`, `:335`, `:350`), the second by `forced.direction().isUp() ? UP : DOWN`. A mapping class
`StemMapping` in the form of `WedgeTypeMapping` (`io/musicxml/WedgeTypeMapping.java:35-57`) owns the pair:
`toMusicXml(Direction) : StemValue` (used at `NoteBuilder.java:335`, `:350`) and
`fromMusicXml(StemValue) : Direction` through `MusicXmlLookup`, which refuses `NONE` and `DOUBLE`.
`NoteMapper.noteWrites` (`:250-255`) reads `note.getStem()` once: absent, or a grace note, is `Stem.AUTO`;
otherwise `new Stem.Forced(StemMapping.fromMusicXml(value))`. `hasStem` and `stemIsUp` are deleted.
This is the rule of `guides/subsystems/musicxml.md` for a closed enum (lines 30-33).

### C10. The walk casts the backward half; it no longer skips it

`walkBarline` replaces the backward half only `if (walked.get(backwardHalfIndex) instanceof WalkedChild.BarlineChild …)`
(`MeasureMapper.java:386-388`). `pairMergedRepeats` sets `mergedBackwardHalfIndex` only on a forward half
that follows a `REPEAT_RIGHT` barline, and the walk gives every barline a `BarlineChild` (`:359`), so the
instanceof cannot fail, and if it did the merge would be lost silently. It becomes a cast of
`walked.get(backwardHalfIndex)` to `WalkedChild.BarlineChild`. A map from site to `BarlineChild` was ruled
out: it is a second structure kept in step with `walked`.

### C11. An annotation's `halign` is required

`annotationOf` reads an absent `halign` as `Annotation.DEFAULT_ALIGNMENT` (`io/musicxml/DirectionMarks.java:136-139`).
`DirectionBuilder.buildElementAnnotationDirection` always sets it. It becomes
`require(words.getHalign(), "<words> is missing its halign attribute")`, and the Javadoc-less comment above
it goes with the default. A direction without `placement` is not an annotation and is not reached.

### C12. An unknown dynamic is refused, not dropped

**Decision:** refused, through a mapping and not a hand `corrupt`. The writing switch of `NoteBuilder`
(`:384-389`) moves to `DynamicMapping.toMusicXml(DynamicType)`, and the reader reads the element's local name
through a `MusicXmlLookup` of `DynamicMapping.fromMusicXml`, whose refusal replaces the ignore.
`DynamicType.fromSymbol` stays for its other caller if it has one.

`NoteMapper.readNotations` ignores a `<dynamics>` child whose name `DynamicType.fromSymbol` does not know
(`NoteMapper.java:354-366`). The writer writes only a `DynamicType`'s own symbol. The song then changes with
no entry in the report, against `guides/subsystems/change-report.md` (Rules: the user learns what a
load changed only through the report). The reader throws `DocumentValidation.corrupt("unknown dynamic <{}>", name)`.
`DynamicType.fromSymbol` stays partial: `FormatMigrator.java:54` is a second caller and its null is a true
answer there.

### C13. The tempo speed converts through `convert`

`DirectionMarks.buildTempo` calls `BeatsPerMinute.from` and throws on null (`DirectionMarks.java:295-299`),
repeating the range of the type's constructor, which `guides/subsystems/musicxml.md` forbids (lines 15-18).
It becomes `DocumentValidation.convert(new TagName(MusicXmlTags.PER_MINUTE), visibleTempo, BeatsPerMinute::new)`.
`BeatsPerMinute.from` stays: `TempoIO.java:111` is its other caller and reads leniently.

### C14. `Key.ofFifths` converts through `convert`

`MeasureMapper.applyFifths` catches `IllegalArgumentException` and throws `corrupt` itself
(`MeasureMapper.java:269-277`). It becomes `DocumentValidation.convert(new TagName(MusicXmlTags.FIFTHS), fifths, Key::ofFifths)`,
which the same guide requires. The comment above it, which restates what `convert` states, goes.

### C15. `dotsOf` converts through `convert`

`NoteMapper.dotsOf(int, String)` catches `IllegalArgumentException` from `Dots.of` and throws a
`DamagedDocumentException` it builds (`NoteMapper.java:560-567`). It becomes
`DocumentValidation.convert(new TagName(element), count, Dots::of)`.

### C16. A barline site's merge role is one sealed value: `RepeatMerge`

**Decision:** as written, with case names apart from `WalkedChild.BarlineRole.ForwardHalf` and
`BackwardHalf`.

`ChildSite` holds `boolean mergedIntoLaterBarline` and `@Nullable Integer mergedBackwardHalfIndex`
(`MeasureMapper.java:79-83`). The two are exclusive: the first is set on a `REPEAT_RIGHT` site, the second on a
`REPEAT_LEFT` forward half (`pairMergedRepeats`, `:311-327`), so one site cannot hold both, yet the type
admits it, and `walkBarline` tests them in a fixed order (`:362`, `:376`). `RepeatMerge` is sealed with
`None`, `BackwardHalf` and `ForwardHalf(int backwardHalfIndex)`; `ChildSite` holds one, and `walkBarline`
switches on it.

### C17. What stays: the corrupt-input guards that report or refuse

Each is reached only by a file the writer does not write, and each states the damage; none gets a producer
fix.

- `requireKeyChangePosition` (`MeasureMapper.java:294-309`): a mid-measure `<key>` with no barline before it.
- `requireCurrentDraft` (`:411-420`) for a note or a barline element before any line (reached only by corrupt
  input, `FileWithNoLineReadTest` holds no child).
- `SpanPairing.closeEnding` with `end == null` (`SpanPairing.java:203-207`), the stop of an ending that no
  element precedes: the writer anchors every ending stop on an element (`MeasureBuilder.attachEndingEnd`).
- Each orphan stop and dangling start of `pairEndings`, `applyWedges`, `pair` (`:174-179`, `:289`, `:376-379`):
  `MusicXmlDroppedMarkReadTest` pins them; the Messages panel reports each.
- `DroppedMarks.dropPending(…, @Nullable Unbound<?>)` (`DroppedMarks.java:60-64`): a pending slot is
  honestly empty at the end of a pass, and the member is the one place that says "nothing pending, nothing to report".

### C18. What stays: honestly partial values

A `@Nullable` that names a thing a note or a barline legitimately lacks, so no invariant makes it total:
`WalkedChild.lastElement`, `annotationHost`, `endingHost` and `BarlineRole.placed`, `endingHost`,
`annotationHost` (`WalkedChild.java:46-57`, `:113-123`: an invisible barline, a backward half, a forward half
hold none); `MappedNote.breathMarkXOffsetSs` (`NoteMapper.java:139`: 0 is a legitimate offset, so it cannot
mean none); `NoteNotations.dynamic`, `slide`, `breathMarkXOffsetSs` (`:303-308`); `SpanMarker.start`
(`:115`); `TupletRatio.statedNormalTime` (`:152`, "unknown, not damaged"); `ProxyMusicAccess.firstJaxbValue`,
`repeatDirection`, `endingMarker`, `accidentalValue` (`:108`, `:164`, `:173`, `:224`); `MusicXmlUnits.statedSs`
(`MusicXmlUnits.java:81`, the header wraps it in `require`); `DirectionMarks.annotationOf` (null for a
direction that is no annotation, `:125`); `MeasureMapper.openLine` and `commitCurrentLine`'s null branch
(`:107`, `:225-231`: no line before the first `<print>`, the state the leading tempo needs; D1 keeps it).

### C19. What stays: the glissando, the tie and the attachment, no refusal

**Decision:** as written for the glissando and the attachment. For the tie: the legacy producer is
prevented, not tolerated. `LineIO`'s `pendingTieAnchors` becomes a `LinkedHashSet`, so no reader gives two
`PendingTie`s on one anchor. The return of `Line.addTie` for a tied anchor is then dead, once the build
confirms that `TieLoadPass.run` is its only production caller: it is deleted, and an untied anchor becomes
the precondition of `addTie`. The build found a second caller that reaches it:
`MusicEditOperations.toggleTieBetween` (`ui/MusicEditOperations.java:185-188`) adds a tie when the anchor
is not tied *to the end of the selection*, which an anchor tied to its next note can be. So the return
stays.

- `Line.addTie`'s `if (anchor.isTiedToNext()) return` (`dom/Line.java:725-737`) is not dead and stays. The
  MusicXML reader cannot reach it: `SpanPairing.readTies` adds one `PendingTie` for each note that starts a
  tie (`SpanPairing.java:346-352`), and `ide_find_references(PendingTie#PendingTie, production)` answers
  two producers, that and `LineIO.createTiesFromPendingAnchors` (`io/LineIO.java:206-214`). The second reads
  `pendingTieAnchors` from `parseTiePairs` (`:233-235`) with no deduplication, so a legacy file that lists an
  anchor twice gives two `PendingTie`s to `TieLoadPass.run` (`dom/TieLoadPass.java:55`). The return is a guard
  reached by corrupt file input. Its contract is a later step (→ Step 4).
- `DirectionMarks.put` writes with `Line.write` and refuses nothing (`DirectionMarks.java:266-268`): each
  host is new, each kind has one pending slot (`bindAnnotations`, `bindMetronomes`), so a second attachment of
  one kind cannot arrive. `DocumentValidation.uniqueAttachment` keeps its two legacy callers
  (`io/OriginalBodyReader.java:169`, `io/StaffElementIO.java:574`).
- A glissando is a property of the note (`NoteMapper.readNotations`, `:346-350`), per findings-2 D1: no guard.

### C20. What stays: the reader reads `relative-y` as positive upward for every version

`MusicXmlUnits.verticalOffset` (`MusicXmlUnits.java:97-104`) and `RelativeTenths` (`:26-33`) read it as the
document states it, with no `SupportedFeature`; `NOTE_RELATIVE_X` stays the only offset behind one
(`SupportedFeature.java:47-52`), because a 2.0.0 document holds the layout position there. The user confirmed
that no file holds a moved mark written the old way (`record.md`, *Findings claimed*). A value absent in
the file is the offset 0 (`offsetSs`, `:119-123`) because the writer omits an offset at its default
(`horizontalShiftTenths`, `verticalShiftTenths`); that is a stated default, not a sentinel.
`DirectionMarks.bindMetronomes`' `children.isEmpty()` return stays: a part with no child reaches it
(`FileWithNoLineReadTest`).

### C21. What stays: a blank lyric text is dropped

`NoteMapper.mapLyric` drops a text-bearing `<lyric>` whose text is blank, with a log and no entry
(`NoteMapper.java:648-659`). The Javadoc of `addLyricWrites` states it ("A blank text-bearing syllable is
dropped, not the document", `:597-598`), and it was written at `331c68884` (`git log -S`), so it is settled.
Nothing is lost that the user can see, so no report (`guides/subsystems/change-report.md`, Rules).

### C22. What stays: `closeHairpin(…, boolean hasStop)`

`hasStop` is data the note carries, not a mode: all three call sites of `closeHairpin`
(`SpanPairing.java:295`, `:299`, `:302`) need "keep what is open when the note stops nothing", and the member
is the one place that says it. An enum would name the same two cases the boolean does.

### C23. What stays: `PitchOutOfRangeException` and the other refusals

`NoteMapper.noteWrites` catches `PitchOutOfRangeException` to name the pitch as the document spells it
(`NoteMapper.java:233-239`): the exception is the engraving type's, and a pitch the file states is a
conversion at the boundary, which this is. `ProxyMusicAccess.require`, `barStyle`, `wedgeType`, `pitch`
and the `fromMusicXml` of each mapping already convert; no change.

## Questions for the user

None.
