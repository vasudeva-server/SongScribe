# Findings — step 2, class design — `io`: song files

## Decisions

### D1. Which type owns the refusal of a file whose line is too wide

**Decision:** A. The refusal stays in `ScoreView.openFile`, with its alert, and `Success` means "the
file reads". The test of the limit moves onto `PageModel` as a predicate, `fits(Ss)` (the type that `Song.getLineWidthSs` answers), so
`ScoreView` no longer converts units and compares with a `layout` constant (`ScoreView.java:320-322`);
`MAX_LINE_WIDTH_INCHES` becomes private. `PageModel.MIN_LINE_WIDTH_INCHES` (`layout/PageModel.java:45`)
has no reference and is deleted. A page-level wrapper around the load result is rejected: only
`ScoreView.openFile` would read it, and it would dispatch the same nine cases again. A's con is a
statement about a test, not a con; B's con holds.

`ScoreView.openFile` refuses a file after the loader returned `Success`: it converts the loaded
song's line width to inches and, above `PageModel.MAX_LINE_WIDTH_INCHES`, shows
`Strings.ERROR_LINE_WIDTH_TOO_LARGE` and opens nothing (`ui/component/ScoreView.java:320-335`). It is
the one refusal of a file that is no `SongLoadResult`. The alert is its own, and stays in every
structure below; *Settled promises* states only that a width that is not positive or not finite is
refused as damaged, so a structure that showed the damaged alert for a wide line would change how the
app acts, and is not offered.

`ide_find_references` on `songscribe.layout.PageModel#MAX_LINE_WIDTH_INCHES`, `src/**`: two usages,
both in `ScoreView.openFile` (`:322`, `:332`).

- **A. The refusal stays in `ScoreView.openFile`.** `SongLoadResult` stays the outcome of reading the
  file, and the limit stays a rule of the page that the view applies.
  - Pro: `io` reads nothing of `layout`.
  - Con: `Success` does not mean that the file opens. The test this pass owns, which loads every
    fixture through `SongFileLoader.load` and states the result of each, states `Success` for a file
    that the app refuses.
- **B. `SongLoadResult` gains a variant for it, and `SongFileLoader.load` returns it.** The switch of
  `ScoreView.openFile` gets one more case with the same alert, and its `Success` case always opens.
  - Pro: every refusal of a file is one case of the sealed result, and `Success` means the song
    opens.
  - Con: the loader must know the limit, which is `PageModel.MAX_LINE_WIDTH_INCHES` in `layout`.
    `ide_search_text` for `import songscribe.layout` under `src/main/java/songscribe/io/**` answers
    no match, so either `io` takes its first dependency on `layout`, or `load` takes the limit as a
    second layout value beside `lineWidth`.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. Dead: the `file` component of every failure, and `Failure.file()`

Delete `File file` from `IoError`, `ParseError`, `NewerVersion`, `WrongSoftware`,
`UnsupportedFileFormat`, `InvalidFileFormat`, `StrandedKeyChange` and `UnsupportedVersion`, and the
`file()` method of `Failure` (`io/SongLoadResult.java:44-77`). The caller passed the file in and
reads its own variable in every case (`ScoreView.java:316-409`).

Evidence: `ide_find_references`, `paths: src/**`, on `songscribe.io.SongLoadResult.Failure#file`
and on the `file` component of each of the eight records: zero usages each, production and tests.

### C2. `Failure` dissolves into `SongLoadResult`

With C1 `Failure` declares nothing. `SongLoadResult` permits `Success` and the eight failure records
directly, and the `damaged` parameter of `SongFileLoader.read` (`io/SongFileLoader.java:109`) returns
`SongLoadResult`.

Evidence: `ide_find_references` on `songscribe.io.SongLoadResult.Failure`, `src/**` outside
`SongLoadResult.java`: one usage, the type argument at `SongFileLoader.java:109`. No `switch` and no
`instanceof` names it; `ScoreView.openFile` switches on the nine records.

Ruled out: keeping `Failure` as a marker. It would be a type that no code reads.

### C3. A damaged document keeps two results, one for each format

**Decision:** two records stay. The reason that rules out one `Damaged(format)` is that its only
reader, `ScoreView.openFile`, would split it again into the two alerts (`ScoreView.java:351`, `:376`);
a nested switch on a format enum would also be exhaustive, so exhaustiveness is not the reason.

`ParseError` (`.mssw`) and `InvalidFileFormat` (MusicXML) hold the same components and stay two
records. The hierarchy has one record for each alert the user can see: *Files that cannot open* in
*Settled promises* gives a damaged MusicXML file "Invalid format" and a damaged `.mssw` file "Damaged",
and `ScoreView.openFile` shows them in two cases (`ScoreView.java:351-357`, `:376-383`). The same rule
gives `NewerVersion` one record for both formats (C5).

Ruled out: one `Damaged` record that carries the format. The case of `ScoreView.openFile` for it would
choose between two alerts by a value inside the arm, so the list of cases would no longer be the list
of alerts, which is what the sealed switch checks.

### C4. Three results are renamed

- `ParseError` → `DamagedLegacyDocument`. It is given for a speed out of range, a conflicting
  syllable and a failure of the reader itself (`SongFileLoader.java:116-117`, `:130`), none of which
  is a parse error, and the name does not say that it is the `.mssw` result, which its Javadoc has
  to (`SongLoadResult.java:49-52`).
- `InvalidFileFormat` → `InvalidMusicXmlDocument`, and `UnsupportedFileFormat` →
  `UnsupportedExtension`. "File format" means the content of a MusicXML document in the first and
  the extension of the file in the second (`SongLoadResult.java:59-69`).

### C5. `NewerVersion` stays one result for both formats, and its two causes get no common type

`loadLegacy` builds it from `SongIO.NewerVersionException` (`SongFileLoader.java:138-139`, thrown at
`io/LegacyVersion.java:64`) and `loadMusicXml` from `NewerMajorVersionException` (`:151-152`). *Files
that cannot open* gives both the same alert, and `ScoreView.java:344-349` shows it.

Not abstracted: a common supertype of the two exceptions. `ide_find_references` on
`songscribe.io.SongIO.NewerVersionException`, `src/**`: `SongFileLoader.java:138`,
`LegacyVersion.java:46` and `:64`. Each is caught by name in the loader method of its own format, and
nothing would catch the supertype.

### C6. Defect: the format a song was read from is decided twice; `Success` owns it

**Decision:** confirmed. Step 3 decides the form, with one format value that both chooses the route in
`load` (`SongFileLoader.java:88-94`) and rides on `Success`, not a second flag.

`SongFileLoader.load` chooses the legacy reader by `FileUtils.hasExtension(file,
FileExtensions.SONGWRITER)` (`SongFileLoader.java:88`). `ScoreView.openFile` makes the same test again
on the same file to decide that a legacy file is not the document's file
(`ScoreView.java:337-339`). If the two tests ever differ, a file that the legacy reader read becomes
the file of the document, and Save writes MusicXML over it.

Fix: `SongLoadResult.Success` states the format that the loader read the song as, and
`ScoreView.openFile` reads it there. Step 3 decides the form.

Evidence: `ide_find_references` on `songscribe.FileExtensions#SONGWRITER`, `src/**`:
`SongFileLoader.java:88`, `ScoreView.java:338`, and the two filters of the open dialog
(`MainFrame.java:953`, `:962`).

Ruled out: leaving the test in `ScoreView`. It keeps the two tests, with the failure above.

### C7. `load(File, LineWidth)` keeps the width as a parameter

The caller passes `PageModel.getDefaultLineWidth()` (`ScoreView.java:317`), as `SongDocument.blank`
passes it to `Song(LineWidth)` (`ui/component/SongDocument.java:74`): a song that states no width
gets it from whoever makes the song.

Ruled out: the legacy route asks the page model. `PageModel.getDefaultLineWidth` reads the page-size
preference (`layout/PageModel.java:101`, through `getSize()` and `Prefs.getChoice`), so every test that
loads a `.mssw` document through `SongFileLoader.load` (`SongFileLoaderTest.java:171`, `:178`) would
take its width from the process-wide preferences in place of `SongFactory.TEST_LINE_WIDTH`, and `io`
would import `layout`, which it does not today (`ide_search_text` for `import songscribe.layout` under
`src/main/java/songscribe/io/**`: no match).

### C8. Defect: `loadMusicXml` declares `SAXException`; it declares `DamagedDocumentException`. `SongRead` stays typed by `SAXException`

`MusicXmlReader.read(File)` declares `IOException`, `DamagedDocumentException`,
`ForeignSoftwareException`, `UnsupportedVersionException`, `NewerMajorVersionException` and
`RefusedSongException`, and no bare `SAXException` (`io/musicxml/MusicXmlReader.java:89`). The three
refusals of who wrote the file all extend `SAXException`
(`ForeignSoftwareException.java:29`, `UnsupportedVersionException.java:28`,
`NewerMajorVersionException.java:28`). Because `loadMusicXml` declares `throws SAXException`
(`SongFileLoader.java:143-144`), deleting one of its three catches compiles, and that refusal then
reaches the `SAXException` catch of `read` (`:119-120`) and shows "Invalid format".

Fix: `loadMusicXml` declares `throws IOException, DamagedDocumentException, RefusedSongException`. A
missing catch is then a compile error.

Stays: one `SongRead` that throws `SAXException` (`:100-102`), and one `SAXException` catch in `read`.
The legacy reader throws a bare `SAXException`: `LegacySongLoader.read` declares it
(`io/LegacySongLoader.java:46-47`), and a document that is not well formed comes out of the JDK parser
as one.

Not abstracted: a sealed supertype for the three refusals of who wrote the file. With the fix the
`throws` clause already makes each of them a compile error when it is not caught, and no code would
catch the supertype.

### C9. Not abstracted: a reader interface over the two formats

What varies by format is the reader, the result of a damaged document, and the refusals of who wrote
the file, which only MusicXML has. It stays as `loadLegacy`, `loadMusicXml` and the `damaged` argument
of `read` (`SongFileLoader.java:88-94`, `:134-154`).

Ruled out: an interface with one implementation for each format. `LegacySongLoader.read` takes a
`LineWidth` and `MusicXmlReader.read(File)` takes none, so one signature would hand the MusicXML
implementation a width that it must ignore.

### C10. A failed save stays an `IOException`; no result type for the save

`MainFrame.writeSong` has one handler, which logs and shows `Strings.ERROR_FILE_SAVE`
(`ui/component/MainFrame.java:1025-1035`). `SongFileWriter.write` promises one failure for a song that
cannot be written as MusicXML, a read-only file and a failed write (`io/SongFileWriter.java:47-48`), so
the caller has nothing to branch on. A load has nine outcomes, and eight of them have their own alert,
which is what its sealed result is shaped around.

Ruled out:

- a sealed result for the save. A caller that ignores the returned value compiles, and
  `MainFrame.writeSong` would then go on to `document.markSavedTo(file)` (`:1038`) after a failed
  save; the checked exception cannot be ignored.
- a separate exception type for a song that cannot be serialized (`SongFileWriter.java:78-85`).
  `MainFrame.writeSong` would catch it to show the same alert.

### C11. `SongFileLoader` and `SongFileWriter` stay two classes

Each is one direction with one public method, as `LegacySongLoader`, `MusicXmlReader` and
`MusicXmlWriter` are. One class for both directions has no real downside either; two fit the code
around them.

Evidence: `ide_find_references` on `SongFileLoader#load`: one production caller,
`ScoreView.java:317`. On `SongFileWriter#write`: one production caller, `MainFrame.java:1026`.
