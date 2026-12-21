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
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | mutation not run: no case worth investigating |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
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

- **→ Step 8.** `Line.addTie` states that a tied anchor is left as it is. Production reaches that return
  only through `MusicEditOperations.toggleTieBetween` when `toggleTie` is called without the
  `canToggleTie` gate; no reader gives two `PendingTie`s on one anchor. No user sees the no-op, so no
  domain promise is listed. Step 8 may judge whether the return should be a precondition.

- **→ Step 8.** `NoteMapper.map`'s `case StaffElement other` is reached by no input: `elementTypeOf` yields only
  note, grace and rest types. No form types it without a runtime check, because `ElementType` is one enum for every
  element and `NoteValue.note()`/`rest()` return an untyped `ElementType`; `NoteElement(ElementType)` and
  `RestElement(ElementType)` (`dom/NoteElement.java:61`, `dom/RestElement.java:38`) accept any of them. A typed fix
  means splitting `ElementType` or typing `NoteValue.note()`/`rest()`, which reaches every user of both.
- **→ Step 8.** Regions left alone because the contract promises nothing about them (a hand-edited file or a
  schema-impossible value): `MeasureMapper` `print` without `new-system` and a child other than print, attributes, barline,
  note or direction (`:183`, `:196`); a repeat partner scan with a non-left barline or a `print` without
  `new-system` (`:305`, `:313`); several `<notations>` on one note (`NoteMapper.notationChildren`); `<wavy-line type="continue">`;
  an absent `<actual-notes>` (the schema requires it); `WalkedChild.ForwardHalf/BackwardHalf.endingHost` (a merged repeat cannot
  anchor an ending); `DirectionMarks.bindMetronomes` with no children; `ProxyMusicAccess.isYes` and `jaxbValues` partial
  branches; `MusicXmlReader.read(File)` (the file path is tested through `SongFileLoader`).

- **→ Step 8.** No unit test loads the files of `e2e/SongFixture`, so a change to the reader can be checked
  against them only by an e2e run that loads each one. A unit test that loads every `SongFixture` would carry
  that check, but `SongFixture` is package-private in `songscribe.e2e`, and `scripts/test.sh` runs every class
  of that package as e2e.

## Domain promises decided

- A tuplet whose number is not one of the tuplet grades (a tuplet of 8, for example) does not refuse the
  file: the reader drops the tuplet, keeps its notes, and reports the drop in the Messages panel.
