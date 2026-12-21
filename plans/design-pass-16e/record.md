# Design Pass — `io`: `SongFileLoader`, `SongLoadResult`, `SongFileWriter`

Run by `/design-pass 16e` — register row `16e`, *Song files*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/io/SongFileLoader.java`,
`src/main/java/songscribe/io/SongLoadResult.java`, `src/main/java/songscribe/io/SongFileWriter.java`.
Tests: `src/test/java/songscribe/io/SongFileLoaderTest.java`,
`src/test/java/songscribe/io/SongFileWriterTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Song files*: `SongLoadResult`, `SongFileLoader`, `SongFileWriter` (tests `SongFileLoaderTest`, `SongFileWriterTest`), in that order; no state without an owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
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

- `SongFileLoader.load(File, LineWidth)` takes the width for a `.mssw` song alone,
  because a `.mssw` document states none; the MusicXML route, `loadMusicXml(File)`, takes no width.
  `LineWidth` (`dom/LineWidth.java`, reviewed by pass 16d1) is the type of the width everywhere
  (`SongDocument`, `ScoreView`, `PageModel.getDefaultLineWidth`, `Song(LineWidth)`) and refuses a width
  that is not finite or not positive. Row 16e decides whether `load` keeps the width of a legacy file as
  a parameter, or the legacy loader asks the page model for it.
- One refusal type serves both formats for a damaged document:
  `io/DamagedDocumentException`. Who wrote a `.musicxml` file has three refusals,
  `ForeignSoftwareException`, `UnsupportedVersionException` and `NewerMajorVersionException`, with no
  common supertype but `SAXException`, because `SongFileLoader.loadMusicXml` takes each by name to build
  a different result (`SongFileLoader.java:147-152`). Pass 16b2 settled that a `.musicxml` document is
  judged by who wrote it before its body is read, so `SongFileLoader.load` returns `WrongSoftware`,
  `UnsupportedVersion` or `NewerVersion` whatever the file holds after its header (stated in its
  `@return`). `SongLoadResult.NewerVersion` carries a `SAXException`, the supertype of both formats'
  causes (`SongIO.NewerVersionException` for `.mssw` at `:138`, `NewerMajorVersionException` for
  `.musicxml` at `:151`); keep one `NewerVersion` result for both formats. The loader runs each format
  through one private `read` (`:108`) that is told which result means "damaged": `ParseError` for
  `.mssw`, `InvalidFileFormat` for MusicXML (`:89`, `:93`); `InvalidFileFormat` carries the exception.
  Row 16e decides nothing about which alert a refusal shows: the user settled it (see *Files that
  cannot open* in *Settled promises*).
- `io/SongFileLoader`, `io/SongLoadResult` and `io/SongFileWriter` are not legacy code:
  they open and save a file of either format, and are the one entry that the UI calls for each
  direction (`MainFrame.java:1026`, `ScoreView.java:317`). Row 17 skips `io`, so row 16e reviews them.
  A load failure reaches the UI as a sealed `SongLoadResult`, while a save failure reaches it as a bare
  `IOException` (`io/SongFileWriter.java:54`). Step 2 of row 16e decides whether that difference is
  right. The class promise of `SongFileLoader`, that opening a file never writes to it
  (`io/SongFileLoader.java:38-39`), is a rule about the pair.
- The save path owns what a failed conversion means. `MusicXmlSerializer.marshal`
  converts only `JAXBException` and `XMLStreamException` to `IllegalStateException`;
  `SongFileWriter.musicXml` (`:75-86`) catches `RuntimeException | LinkageError` and throws
  `IOException("The song cannot be written as MusicXML")`, because JAXB surfaces a graph it cannot
  serialize as a `ClassCastException`, and a failed one-time set-up of the MusicXML classes arrives
  as a `LinkageError`; that failure shows the ordinary save-failure message on every save, reachable
  only in a damaged installation. `SongFileWriter.replace` (`:88-123`) attaches a failed deletion of
  the temporary file to the first failure with `addSuppressed`, and throws it alone only after a
  successful move (`:122`). 16b1 wrote no test for either path; 16e decides.
- `MusicXmlReader.read(File)` (`io/musicxml/MusicXmlReader.java:89`) has a full contract and
  declares each refusal by name: `IOException`, `DamagedDocumentException`, `ForeignSoftwareException`,
  `UnsupportedVersionException`, `NewerMajorVersionException` and `RefusedSongException`; it declares no
  bare `SAXException`. Its contract states what the reader drops and reports, what it refuses, and that a
  song `MusicXmlWriter` wrote reads back with the same marks and an empty report; do not restate these in
  the loader. `SongFileLoader.loadMusicXml` (`io/SongFileLoader.java:143-154`) still declares
  `SAXException` and leaves a damaged document to the `SAXException` catch of the shared `read` (`:119`),
  which also serves `loadLegacy` (`:134`), whose readers throw `SAXException`. Row 16e decides whether the
  two formats keep one `SongRead` (`:101`) typed by `SAXException`, or each names its refusals. The
  `RuntimeException` catch (`:123-131`) stays as the answer to a null off the ProxyMusic graph.
- No unit test loads the files of `src/test/resources/fixtures/`, the songs the e2e tests
  open, so a change to what either reader refuses is checked against them only by an e2e run. Pass 16d2
  made `MusicXmlReader` refuse more (an unknown dynamic, a `<stem>` that is not up or down, a `<lyric>`
  whose `number` is absent or no integer, a `<fifths>` that is absent or does not fit an `int`, an
  annotation without `halign`, and anything before the first line but the song's tempo). The test needs no
  access to the package-private `e2e/SongFixture`: `songscribe.Fixtures` (`src/test/java/songscribe/Fixtures.java:41`)
  resolves a fixture by name from any test package, and the directory can be listed. Row 16e writes one
  unit test that loads every file of the directory through `SongFileLoader.load` and states the
  `SongLoadResult` each gives; `damaged.mssw` and `newer-version.mssw` are fixtures of a refusal.

## Findings raised

- **→ Step 3.** `SongLoadResult.WrongSoftware.software` (`io/SongLoadResult.java:57`) is `@Nullable`,
  and `UnsupportedVersion.version` (`:77`) is a bare `String`: loosely typed provenance values.
- **→ Step 3.** `SongFileLoader.java:116-117` turns two `RefusedSongException` cases into a damaged
  file through `DocumentValidation.corrupt("{}", ...)`, a hand-built `SAXException` in place of a typed
  result.
- **→ Step 3.** The `cause` of the damaged and newer-version results is typed `SAXException`, which
  forces the wraps at `SongFileLoader.java:117` and `:130`; only logs read it (`ScoreView.java:348`,
  `:355`, `:381`).
- **→ Step 3.** `SongFileLoader.read` catches `RuntimeException` but not `LinkageError` (`:123`), while
  `SongFileWriter.musicXml` catches both (`:78`): a failed set-up of the MusicXML classes on open
  escapes uncaught.
- **→ Step 3.** The form in which `Success` carries the format of the file it read (confirmation C6 of
  `findings-2.md`).
- **→ Step 4.** The class Javadoc of `SongFileWriter` (`:35`) names `ScoreView`, which does not call
  it. The class Javadoc of `SongFileLoader` (`:43`) is a summary, and `:45-46` is a rule about the pair.
  `SongLoadResult` has no type Javadoc. `UnsupportedVersion` (`:74-75`) names a mechanism, and
  `InvalidFileFormat` (`:66`) describes the caller's alert.
- **→ Step 5.** `Fixtures.load` (`src/test/java/songscribe/Fixtures.java:88`) picks the reader by
  extension itself, a third copy of the format test.
- **→ Step 3.** `ScoreView.java:358-363` shows the "no permission" alert and logs "permission error"
  for every `IoError`, a missing file included. Not verified as intended; a question for the user if
  the alert must differ.
- **→ Step 4.** After C4 of `findings-3.md`, the Javadoc of `ForeignSoftwareException.software()` states
  that a blank and an absent `<software>` both give null. After C6, the `@return` of
  `SongFileLoader.load` names the `Throwable` cause. The `@effects` of `SongFileWriter.write` is false
  until C9 is built (`SongFileWriter.java:122`).
- **→ Step 5.** `Fixtures.load` (`src/test/java/songscribe/Fixtures.java:88`) uses `SongFormat.of` in
  place of its own extension test. The loader tests that assert `Success` read its `format`
  component. The `LinkageError` catch of C7 is a guard and gets no test.
- **→ Step 4.** The first sentence of the Javadoc of `SongFileWriter.write` (`:41-53`) reads as a
  stray clause. `SongLoadResult` has no Javadoc on `Success`, `IoError`, `NewerVersion`,
  `WrongSoftware` or `StrandedKeyChange`.

## Domain promises decided
