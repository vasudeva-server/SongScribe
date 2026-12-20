# Design Pass — Reader body

Run by `/design-pass 16d2` — register row `16d2`, *Reader body*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/io/musicxml/MusicXmlReader.java`,
`src/main/java/songscribe/io/musicxml/SongMapper.java`,
`src/main/java/songscribe/io/musicxml/MeasureMapper.java`,
`src/main/java/songscribe/io/musicxml/NoteMapper.java`,
`src/main/java/songscribe/io/musicxml/ProxyMusicAccess.java`,
`src/main/java/songscribe/io/ReadAnnotation.java`. Tests (all in
`src/test/java/songscribe/io/musicxml/`): `ReaderCase.java`, `FileWithNoLineReadTest.java`,
`GraceGlissandoReadTest.java`, `MusicXmlDamagedNumberReadTest.java`, `MusicXmlTempoReadTest.java`,
`UnknownLyricNumberReadTest.java`, `MusicXmlNoteBoundsTest.java`, `MusicXmlLyricChainTest.java`,
`MusicXmlDroppedMarkReadTest.java`, `MusicXmlUnwrittenMarkReadTest.java`,
`ProxyMusicAccessSupportsTest.java`, `MusicXmlAnnotationTest.java`, `MusicXmlTieTest.java`,
`MusicXmlOffsetRoundTripTest.java`, `UnstorableCharacterRoundTripTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the reader body (the six production types and fifteen tests of *Target*); after `HeaderMapper` (16d1), before `SongLoad`; no ownership question. Agent `aa213c468557db006`. |
| 2 Class design | ✅ | ✅ | [plan](plan-2.md) | |
| 3 Unrepresentable states and placement | ✅ | ✅ | [plan](plan-3.md) | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- The map of row 16d split the reader into the header (`16d1`, `HeaderMapper` alone) and the body (`16d2`). It settled that
  each item both halves share belongs to `16d2`: `ProxyMusicAccess` (the header calls `require` at eleven
  places and `firstJaxbValue` at two in `HeaderMapper.mapCredit`; it no longer calls `jaxbValues`; `SongMapper` calls `supports`, `:42`); `SongMapper`,
  whose one rule — the stored layout before the song, `applyTo` before the measures (`:37-42`) — names
  members of both halves; the `MusicXmlUnits` wrappers (below); and the two mixed tests,
  `MusicXmlDamagedNumberReadTest` (page width, line rest, row height, a note offset, and the font rows) and
  `UnstorableCharacterRoundTripTest` (title and Bengali lyrics, an annotation and two tempos). The map
  also settled that the span pairing of `MeasureMapper` (`resolve*` and the `Open*` records,
  `MeasureMapper.java:195`, which read its `pending*` and `changes` fields) is part of `16d2`, not a
  system of its own. Step 2 of `16d2` decides whether the pairing becomes its own type.
- `ReadAnnotation.fromText` returns null for a corrupt annotation, and its contract
  states this only in `@return`. Step 3 of `16d2` decides whether a type carries the corrupt case.
- `MusicXmlDroppedMarkReadTest` (added by pass 6), `MusicXmlAnnotationTest` (pass 12c,
  with an annotation on a bar, and pass 33, whose offset cases state both distances) and
  `MusicXmlOffsetRoundTripTest` (rewritten by pass 33) are untriaged. Their subject is what the reader
  takes from a file.
- `Line.addTie` (`dom/Line.java`) returns without a change when its anchor is
  already tied. In production, only `TieLoadPass.run` can reach that return, and only when the
  MusicXML reader gives two `PendingTie`s on one anchor. Row 16d2 decides whether the reader can
  give that. If it cannot, the return is dead, and the contract of `addTie` can require an untied
  anchor. If it can, the second tie is a duplicate in the file, and the reader states what it
  does with one.
- The reader reads `relative-y` as positive upward, as MusicXML defines it, for every
  file version and with no `SupportedFeature`. Versions before pass 33 wrote it positive downward,
  but the user confirmed that their files hold no moved mark. `relative-x` of a `<note>` stays behind
  `SupportedFeature.NOTE_RELATIVE_X`, because files of version 2.0.0 hold the layout position of the
  note there.
- Detached elements are written through `ElementWrite.writeDetached`, which checks
  and writes in place. The readers do: `io/musicxml/NoteMapper.java:185-192`,
  `io/musicxml/MeasureMapper.java:446`, `:596`, `io/StaffElementIO.java:487-620`,
  `io/DocumentValidation.java:65`. The MusicXML pass keeps a reader's element construction on that
  route. It never calls a setter, because none is public. A load that writes an element already on
  a line goes through `Line.write` under `LoadSession`, which records nothing
  (`io/musicxml/MeasureMapper.java:1047`, `io/FormatMigrator.java:63-65`,
  `io/LegacyLyricsImporter.java:339`, `io/DocumentValidation.java:67`).
- `DocumentValidation.attachUnique` (both overloads, `io/DocumentValidation.java:52`, `:75`)
  writes the model: it puts an attachment on an element, on the line (`line.write`, `:67`) or detached
  (`ElementWrite.writeDetached`, `:65`). Every other member of `DocumentValidation` refuses or parses a
  value. It leaves for a type of the reader, beside `ReadAnnotation`, and row 16d2 decides it together with
  how a reader writes an element, detached or on a line. Callers: `musicxml/MeasureMapper.java:829`,
  `:841`, `ReadAnnotation.java:63`, `OriginalBodyReader.java:168`, `StaffElementIO.java:398-568`.
  `DocumentValidationTest` does not test its two paths — the refusal of a second attachment of one kind,
  and the write to a detached element — so 16d2 tests them where they land.
- `MusicXmlUnits.parseIntOrThrow` and `parseDoubleOrThrow` are not unit conversions: each
  trims the text and calls the `DocumentValidation` member of the same name. `parseIntOrThrow` has one
  caller, `musicxml/MeasureMapper.java:875`. `parseDoubleOrThrow` has three, all in the header:
  `HeaderMapper.applyLineRest`, the `ROW_HEIGHT_ADJUSTMENT` case of `HeaderMapper.applyMiscField`, and
  `HeaderMapper.fontSize`.
  `NoteMapper.java:203` trims the note type token in the same way
  (`ProxyMusicAccess.requireNoteTypeToken(pmNote).trim()`). Row 16d2 decides whether a SongScribe-written
  file ever needs the `trim()`, then deletes the wrappers or makes them a reader member. The header's
  three calls of `parseDoubleOrThrow` change with them.
- The tables hand the reader the graph's own enums: `AccidentalMapping`,
  `BarlineStyleMapping`, `SyllabicMapping`, `WedgeTypeMapping`, `PitchSpelling` and (as `String`, because
  `NoteType.getValue()` is a `String`) `NoteTypeMapping` and `BeatUnitMapping`. Each `fromMusicXml`
  refuses a value the writer never writes with `DamagedDocumentException`, naming the element; do not add
  a lookup that skips one. `ProxyMusicAccess.pitch`, `barStyle`, `endingMarker` and `wedgeType` throw for an
  absent value that the writer always writes; the accidental and the repeat stay optional.
  `SupportedFeature.declaredIn` takes `ProxyMusicAccess.supports(score)` (`SongMapper.java:42`), so the
  vocabulary never calls `ProxyMusicAccess`. `RelativeTenths` carries a document offset as one value.
- `MusicXmlParser.parse` (`io/musicxml/MusicXmlParser.java:127`) has a full contract
  of its refusals: `DamagedDocumentException` for a damaged document, and
  `ForeignSoftwareException`, `UnsupportedVersionException` and `NewerMajorVersionException`
  (all `SAXException`s) for who wrote it, judged before the body is read. `MusicXmlReader.read(File)`
  (`MusicXmlReader.java:48`) declares `IOException`, `SAXException` and `RefusedSongException` and has no
  Javadoc contract of its refusals, so its
  callers (`SongFileLoader`, which tells the four apart) cannot learn the refusals from it. Row 16d2
  writes the contract of `read` so that it carries them. `MusicXmlParserTest` already covers each
  refusal at the parser.
- Pass 16d1 made the header refuse a file that lacks a value that every SongScribe
  since `SoftwareProvenance.MIN_VERSION` writes, through `ProxyMusicAccess.require`, and the body follows the same rule
  (`guides/subsystems/musicxml.md`). The header reads `<page-width>` with `MusicXmlUnits.statedSs`
  (`HeaderMapper.java:148`), which answers null for an absent value and is wrapped in `require`;
  `offsetSs` (`MusicXmlUnits.java:119`) reads that null as 0, because the writer omits an offset at its
  default. `HeaderMapper.read(ScorePartwise)`, `SongMapper.map` and `MusicXmlReader.read(File)` take no
  line width: the stored layout of a MusicXML file is always the file's. 16d2 does not add one back.

## Findings raised

- **→ Step 2.** `MeasureMapper.java:119-307` holds three jobs in one class: the line split and key walk,
  the span pairing (the `pending*` fields and the `Open*` records), and the reading of directions and
  tempos. `MeasureMapper` is 1258 lines.
- **→ Step 3.** `Line.addTie` early return is dead for the reader: `resolveTies`
  (`MeasureMapper.java:1094-1100`) gives at most one `PendingTie` per note.
- **→ Step 3.** The refusal of `attachUnique` is unreachable from `MeasureMapper.java:705`, `:829`, `:841`
  (one pending slot per kind, one site per host). Every caller knows statically which branch it takes,
  detached or on the line (`DocumentValidation.java:62-68`).
- **→ Step 3.** Absent values read as defaults or skipped: `ProxyMusicAccess.lyricNumber` (`:238-252`),
  `integer(…, 0)` (`NoteMapper.java:529`, `:541`), `keyFifths` null (`MeasureMapper.java:393-397`),
  the null return of the `applyFifths` draft (`:416-420`), `part != null` (`:294`), an unknown dynamic
  ignored and a blank lyric dropped with no report (`NoteMapper.readNotations`, `mapLyric`).
- **→ Step 3.** `Key.ofFifths` in a try/catch instead of `DocumentValidation.convert`
  (`MeasureMapper.java:~430`); `hasStem`/`stemIsUp`, two booleans for three states;
  `closeHairpin(…, boolean hasStop)` (`:997`); `noteTypeToken`, a nullable read with one caller.
- **→ Step 4.** Stale comment in `walkBarline` ("unknown style/repeat combination", `~:522`), though
  `BarlineStyleMapping.fromMusicXml` refuses; the class Javadoc of `MeasureMapper` after the split;
  `lyricNumber` "Lenient, matching StaffElementIO".
- **→ Step 5.** No test reads two glissandos in a row; `MusicXmlDamagedNumberReadTest` may pin the
  `trim()`; the two paths of `attachUnique` are untested (claimed). After step 2, the refusal is
  `DocumentValidation.uniqueAttachment`, and only the legacy readers call it (`StaffElementIO.attach`,
  `OriginalBodyReader.placeTempo`); the MusicXML binding (`DirectionMarks.put`) writes with `Line.write`
  and no refusal.
- **→ Step 3.** `MeasureMapper.walkBarline` guards the replacement of the backward half with
  `instanceof WalkedChild.BarlineChild`, which no input can fail: `pairMergedRepeats` pairs a forward half
  only with an earlier barline.
- **→ Step 3.** `DocumentValidation.statedAnnotation` drops and logs, where every other member of
  `DocumentValidation` refuses or parses; the class Javadoc says "The refusals of a damaged document".
  The corrupt-annotation item of *Findings claimed* decides it.
- **→ Step 4.** `Line.java:725`: the Javadoc of `addTie` states that an anchor already tied is left as
  it is (a legacy file can reach it, `LineIO.java:206-214`, `:234`). `MeasureMapper.walkBarline`: the
  comment "unknown style/repeat combination" is stale. `NoteMapper.java:125`: `@param time` goes stale
  after C7 of step 3. `DocumentValidation.java:36-39`: the class Javadoc after D2 of step 3.
  `DroppedMarks.java:49`: `@param where` if D1 A of step 3 is built. `ProxyMusicAccess.java:239`:
  "Lenient, matching StaffElementIO" goes with C8 of step 3.
- **→ Step 4.** The return of `Line.addTie` for a tied anchor stays: `MusicEditOperations.toggleTieBetween`
  (`ui/MusicEditOperations.java:185-188`) reaches it for an anchor tied to its next note and not to the end
  of the selection. The contract of `addTie` states it. Step 4 also judges whether that toggle's no-op is
  what the user expects; if it is not clear, it goes to *Domain promises decided*.
- **→ Step 5.** Step 3 deleted `ProxyMusicAccessSupportsTest` (it pinned the retired empty answer for a
  score with no `<encoding>`), and changed two fixtures to what the writer writes: `FileWithNoLineReadTest`
  states no `<key>`, and the annotation of `MusicXmlDroppedMarkReadTest` states `halign`. The refusals
  that step 3 added (a `<key>`, a barline or a second leading `<direction>` before the first line; an
  absent `halign`, lyric number, `<fifths>`, `<part>` or `<encoding>`; an unknown dynamic or stem value)
  have no test yet.
- **→ Step 5.** Triage the tests that can pin an unknown dynamic ignored, a `<key>` before the first
  `<print>`, or a lyric number that defaults to 1. A `StemMapping` round-trip test only if it meets the
  testing floor.

## Domain promises decided
