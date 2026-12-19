# Pass 16 — Step 1: Map the row

## Decisions

### D1. The bidirectional tables are one system that the writer and the reader both take, not a copy in each

**Decision:** A. The tables, the tags and units, the tokens and the stamp-and-gate pairs are one
system, *Format vocabulary*, and every other system of the row is taken after it.

`AccidentalMapping`, `BarlineStyleMapping`, `BeatUnitMapping`, `NoteTypeMapping`,
`SyllabicMapping`, `WedgeTypeMapping`, `AnnotationXml` and `PitchSpelling` are each used by one
builder and one mapper: `AccidentalMapping` by `NoteBuilder` and `NoteMapper`, `WedgeTypeMapping`
by `DirectionBuilder` and `MeasureMapper`, `SyllabicMapping` by `LyricBuilder` and `NoteMapper`,
`PitchSpelling` by `NoteBuilder.java:316` and `NoteMapper.java:211`.

- **A.** One system, *Format vocabulary*, holds the tables, the tags and units, the tokens and the
  stamp-and-gate pairs, and the writer and the reader are each taken after it. Pro: each table is one
  lookup whose two directions are tested together (`BeatUnitMappingTest`), and `AnnotationXml`'s
  Javadoc states that it exists "so the writer and the reader cannot disagree". Con: none found.
- **B.** The tables go to the writer or the reader, and the other side calls across. Con: the side
  that does not own a table depends on its sibling, and `MusicXmlTags` (used by five reader classes and
  four builders) and `MusicXmlUnits` (three and five) then have no owner.

### D2. The read-failure exceptions belong to the vocabulary; `ProxyMusicAccess` belongs to the reader

**Decision:** The three exceptions nested in `MusicXmlReader` become top-level types of the
vocabulary, in pass 16a. `ProxyMusicAccess` belongs to the reader (row 16d). The one vocabulary call
into it, `SupportedFeature.declaredIn` (`SupportedFeature.java:70`, `:76`), takes what
`ProxyMusicAccess` extracts instead of calling it, as `SoftwareProvenance.check` already does
(`HeaderMapper.java:156`). Step 2 (C13) reopened where that change is made: pass 16a makes it, because
a change now has no real con.

`SoftwareProvenance.check` (`io/musicxml/SoftwareProvenance.java:71-87`) throws
`MusicXmlReader.ForeignSoftwareException` and `MusicXmlReader.UnsupportedVersionException`,
`SyllabicMapping` (`:60-66`) throws `MusicXmlReader.InvalidFormatException`, and
`ProxyMusicAccess.require` (`:64-66`, `:205`) throws `InvalidFormatException`. The vocabulary
therefore depends on the reader, which depends on the vocabulary. The three exceptions are nested in
`MusicXmlReader` only "because callers catch them by this class's name" (its Javadoc);
`SongFileLoader.java:122-126` is the one catcher.

- **Exceptions.** They sit below every table that throws them, so they are the vocabulary's. No real
  downside: the references that change are not a con.
- **`ProxyMusicAccess`.** Every production use but `SupportedFeature.declaredIn` is in a mapper. The
  reader extracts and the vocabulary judges, which is the form `SoftwareProvenance.check(
  ProxyMusicAccess.software(score))` already has. Putting `ProxyMusicAccess` in the vocabulary would
  give the vocabulary a type that only the reader uses.

### D3. `DocumentValidation` and `LyricNumbers` belong to the vocabulary; `ReadAnnotation` to the reader

**Decision:** `DocumentValidation` and `LyricNumbers` belong to the vocabulary (row 16a).
`ReadAnnotation` belongs to the reader (row 16d): its only user in row 16 is `MeasureMapper`
(`:685-733`), and no writer or vocabulary type takes it.

Each is used by `io/musicxml` and by a legacy class that row 17 skips: `DocumentValidation` by
`HeaderMapper`, `MeasureMapper`, `MusicXmlUnits` and by `LineIO`, `SongIO`, `StaffElementIO`, `TempoIO`;
`ReadAnnotation` by `MeasureMapper` and `AnnotationIO`; `LyricNumbers` by `LyricBuilder`, `NoteMapper`
and `StaffElementIO`.

- **A.** The vocabulary owns `DocumentValidation` (taken by `MusicXmlUnits`) and `LyricNumbers`
  (taken by `LyricBuilder`), and the legacy classes depend on it, the direction they already take.
  Con: none found.
- **B.** The song-file system owns them. Con: `LyricBuilder` (a writer class) takes `LyricNumbers`,
  so the writer would depend on the system that depends on the writer.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### Systems, in the order they are taken

**Decision:** five systems, not four: *Serialization* is its own system, and `io/SongFileWriter`
joins the last system, renamed *Song files*.

1. **Format vocabulary** (row 16a) — what both directions share, and the failures a read states.
   - Production: `AccidentalMapping`, `AnnotationXml`, `BarlineStyleMapping`, `BeatUnitMapping`,
     `NoteTypeMapping`, `PitchSpelling`, `SyllabicMapping`, `WedgeTypeMapping`, `MusicXmlTags`,
     `MusicXmlUnits`, `XmlToken`, `CreatorType`, `CreditType`, `MiscellaneousField`, `FontFields`,
     `SoftwareProvenance`, `SupportedFeature`, the three exceptions of `MusicXmlReader` (D2), and
     `io/DocumentValidation`, `io/LyricNumbers` (D3).
   - Tests: `BeatUnitMappingTest`, `SoftwareProvenanceTest`, `SupportedFeatureTest`,
     `LyricScriptRoundTripTest` (its subject is which script a lyric number names, which is `LyricNumbers`).
   - Position: first. It takes only `dom`, `font`, `Version` and the proxymusic graph, and no other
     system of the row.
2. **Serialization** (row 16b) — the `ScorePartwise` graph becomes XML text, and XML text becomes the
   graph.
   - Production: `MusicXmlSerializer`. Its invariant is that everything above it works on objects
     and everything below it is XML; it holds the hardened parse and `MetronomeReorderingWriter`.
   - Tests: none of its own.
   - Position: second. It takes only `MusicXmlTags` (`MusicXmlSerializer.java:167`, `:544`, `:677`,
     `:678`).
3. **Writer** (row 16c) — a song becomes a `ScorePartwise` graph and then text.
   - Production: `MusicXmlWriter`, `ScorePartwiseBuilder`, `HeaderBuilder`, `MeasureBuilder`,
     `NoteBuilder`, `DirectionBuilder`, `LyricBuilder`, `BuildContext`, `BuildIndex`.
   - Tests: `MusicXmlSchemaTest`, `MusicXmlBeamTest`, `MusicXmlPositionStandardTest`, `MovedMarkCase`,
     `MovedElementCase`, `MusicXmlRoundTripSupport` (helper).
   - Position: third. It takes the vocabulary and the serializer, and nothing of the reader.
4. **Reader** (row 16d) — a `ScorePartwise` graph becomes a `LoadedSong`.
   - Production: `MusicXmlReader`, `SongMapper`, `HeaderMapper`, `MeasureMapper`, `NoteMapper`,
     `ProxyMusicAccess` (D2), `io/ReadAnnotation` (D3).
   - Tests: `ReaderCase`, `FileWithNoLineReadTest`, `GraceGlissandoReadTest`, `MusicSourceReadTest`,
     `MusicXmlDamagedNumberReadTest`, `MusicXmlDateReadTest`, `MusicXmlTempoReadTest`,
     `UnknownLyricNumberReadTest`, `MusicXmlNoteBoundsTest`, `MusicXmlLyricChainTest`,
     `MusicXmlCrossLineSpanTest`, `MusicXmlAnnotationTest`, `MusicXmlTieTest`, `io/SongNumberReadTest`,
     `HeaderRoundTripTest`, `MusicXmlOffsetRoundTripTest`, `UnstorableCharacterRoundTripTest`.
   - Position: fourth. It takes nothing from the writer. It follows the writer because the writer is
     the only producer of what a reader guard rejects (`guides/subsystems/musicxml.md`, first rule).
5. **Song files** (row 16e) — the disk boundary: an open request becomes the result that the user
   sees, and a save keeps the old file when it fails.
   - Production: `io/SongFileLoader`, `io/SongLoadResult`, `io/SongFileWriter`.
   - Tests: `io/SongFileLoaderTest`, `io/SongFileWriterTest`.
   - Position: last. It takes `MusicXmlReader`, `MusicXmlWriter` (`SongFileWriter.java:85`) and the
     legacy reader (`SongFileLoader.java:112-114`). Each class is the one entry the UI calls for its
     direction (`MainFrame.java:1026`, `ScoreView.java:317`), and the class promise of
     `SongFileLoader` (`:38-39`) is a rule about the pair.

### Tests whose subject is a write followed by a read

**Decision:** each goes to the later system it covers, by *One system per pass*:
`HeaderRoundTripTest`, `MusicXmlOffsetRoundTripTest` and `UnstorableCharacterRoundTripTest` to the
reader; `MusicXmlPositionStandardTest` (its methods state what is written, `:74`, `:93`) and the two
`*Case` tables it uses to the writer, as `MusicXmlRoundTripSupport` goes with its earliest user.
"No system" would leave them to no record after the split.

### No state or operation without an owner

Each pair that spans systems has one owner: the stamp and the gate in `SoftwareProvenance`, the
emitted and honored features in `SupportedFeature`, the font and its two `<miscellaneous-field>`s in
`FontFields`, a position's sign in `MusicXmlUnits`. `HeaderBuilder` and `HeaderMapper` each hold the one
direction of the header, over the vocabulary's `MiscellaneousField`, `CreatorType` and `CreditType`.
The one boundary that spans the vocabulary and the reader, `SupportedFeature.declaredIn` and
`ProxyMusicAccess`, is settled by D2.
