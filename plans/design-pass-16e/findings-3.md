# Findings — step 3, unrepresentable states and placement — `io`: song files

**Counts.** Guards the proposal retires: **5**, no `@Nullable` among them (C2 the second extension
test; C4 the blank-software test; C6 the two hand-built wraps; C9 the dead delete). Types it
introduces to carry an invariant the code checks at runtime: **1**, `SongFormat` (C1).

## Decisions

None. Every fork below has one structure without a real downside; each such fork is a confirmation
with the other structure ruled out.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. Type: `SongFormat`, a closed enum of the two formats that `load` routes by and `Success` carries

New `io/SongFormat`: `LEGACY` (extension `FileExtensions.SONGWRITER`) and `MUSICXML` (extensions
`FileExtensions.MUSICXML`, `FileExtensions.XML`), with `extensions()` and `@Nullable static SongFormat
of(File)`, which matches case-insensitively as `FileUtils.hasExtension` does and answers `null` for an
extension that is neither. `SongFileLoader.load` becomes `var format = SongFormat.of(file)`; `null` gives
`UnsupportedExtension`; otherwise an exhaustive `switch (format)` calls `read(...)` for each format
(`SongFileLoader.java:88-96`). `Success` becomes `Success(LoadedSong loaded, SongFormat format)`, built in
`loadLegacy` (`:137`) with `LEGACY` and in `loadMusicXml` (`:146`) with `MUSICXML`. This is the form
that C6 of `findings-2.md` left to this step.

Evidence: `ide_find_references` on `FileExtensions#SONGWRITER`, `src/**`: `SongFileLoader.java:88`,
`ScoreView.java:332` (the second test of the same file), `MainFrame.java:953`, `:962`. On `#MUSICXML`:
`SongFileLoader.java:92`, `MainFrame.java:951`, `:957`, `:1056`. On `#XML`: `SongFileLoader.java:92`,
`MainFrame.java:952`, `:958`. No type named `SongFormat` exists (`jet_brains_find_symbol`: no match).

`@Nullable` kept: `of(File)` is a lookup that misses for any unsupported extension, which is an outcome
that callers produce (`UnsupportedExtension`); it is honestly partial, and `null-handling.md` allows a
nullable return for it.

Ruled out: a `boolean legacy` on `Success` (a second flag the compiler cannot tie to the route, and a
boolean that selects a mode); a nullable `File documentFile` on `Success` (the loader would own a rule of
the document). If `SongFormat` is refused, the test stays a private helper of `io` that `ScoreView` cannot
see, which is the defect of C6 in `findings-2.md`.

### C2. Move: the rule "a save never writes the legacy format, so a file read as legacy is not the document's file" goes onto `SongFormat`

**Decision:** confirmed, with the method named `isSaveFormat()` (`MUSICXML` true, `LEGACY` false). The
ternary stays in `ScoreView.openFile`, because "the document's file" is a `SongDocument` concept that `io`
does not import.

`ScoreView.openFile` (`ScoreView.java:331-333`) holds
`isLegacyFile = FileUtils.hasExtension(file, FileExtensions.SONGWRITER)` and `isLegacyFile ? null : file`.
It moves to `SongFormat.isWritten()` (`LEGACY` false, `MUSICXML` true): the caller writes
`new SongDocument(song, loaded.report(), loaded.format().isWritten() ? file : null)`. `SongFormat` owns the
invariant, because it is the one type that knows which format the app writes (`SongFileWriter` writes only
MusicXML). Names C1: if `SongFormat` is refused, the rule stays in `ScoreView` as the extension test it is today.

Retires a guard: the second extension test (`ScoreView.java:332`). `SongDocument`'s `@Nullable File` is an
honestly partial value (an untitled document has no file) and stays.

### C3. Move: the extensions of the three open-dialog filters come from `SongFormat`

**Decision:** confirmed, corrected. `SongFormat` declares `MUSICXML` before `LEGACY`, so `values()` keeps
today's order of the "All supported" extensions (`MainFrame.java:951-953`). The per-format filters are built
from `values()`, with an exhaustive `switch` in `MainFrame` from format to label, so a new format is a
compile error there.

`MainFrame.showOpenDialog` (`MainFrame.java:947-966`) lists `MUSICXML, XML, SONGWRITER`, then `MUSICXML,
XML`, then `SONGWRITER`, which is the loader's mapping from extension to format written a second time. The
"All supported" filter takes the extensions of `SongFormat.values()`, the "MusicXML" filter those of
`SongFormat.MUSICXML`, and the "SongScribe" filter those of `SongFormat.LEGACY`. A format that the loader
reads then cannot be missing from the dialog. The labels stay in `MainFrame`, because they are what the user
reads. `FileExtensions.MUSICXML` stays for the save dialog (`MainFrame.java:1056`), which names what a save
appends, not what a load reads.

Names C1: if `SongFormat` is refused, the lists stay as they are.

### C4. `@Nullable` `WrongSoftware.software` stays; a blank `<software>` becomes `null` where the exception is built

`ForeignSoftwareException` is thrown for `<software>` missing, blank or not SongScribe
(`SoftwareProvenance.java:80-82`). `ScoreView` then tests `software != null && !software.isBlank()`
(`ScoreView.java:360-363`) to choose between the name and `ALERT_MUSICXML_FOREIGN_OTHER`. Fix: the constructor
of `ForeignSoftwareException` (`musicxml/ForeignSoftwareException.java:34`) stores `null` for a blank value
(its message keeps the raw text), and `ScoreView` tests `software != null` alone. The `@Nullable` stays: a
document with no `<software>` element has no name to give. Of the three answers of `design.md` it is
*honestly partial*. The fact "absent and blank are one case" lives where the value is born, not at the one
reader.

Retires a guard: `!software.isBlank()`. Evidence: `ide_find_references` on `ForeignSoftwareException#software`:
the field is read only by its own accessor, which `SongFileLoader.java:148` is the one caller of.

Ruled out: two results, `WrongSoftware` and an unnamed variant. Both show the same alert, so `ScoreView` would
carry two arms for one alert (the reason that C3 of `findings-2.md` keeps one record per alert).

### C5. `UnsupportedVersion.version` and `UnsupportedExtension.extension` stay `String`

Each is the only component of its record, so no call site can transpose it, and neither is an invariant:
`version` is any text that `Semver.parse` refuses or a number below `SoftwareProvenance.MIN_VERSION`
(`SoftwareProvenance.java:84-93`), so a type would hold no rule. The alert names neither; only the log reads
them (`ScoreView.java:396-399` and `:388-391`). No `@Nullable`, no guard.

### C6. The `cause` of the two damaged results is `Throwable`; both wraps go

**Decision:** confirmed, plus one deletion. With the cause passed unwrapped, the `LOG.error` of
`SongFileLoader.read` (`:129`) logs the same throwable that `ScoreView.openFile` logs (`:349`, `:375`); it is
deleted with the `LOG` field, and the comment at `:124-128` keeps only why a bug gives the damaged result.

`DamagedLegacyDocument(SAXException cause)` and `InvalidMusicXmlDocument(SAXException cause)` become
`(Throwable cause)`, and `read`'s `damaged` parameter becomes `Function<Throwable, SongLoadResult>`
(`SongFileLoader.java:109`). Then:

- `case ConflictingHostSyllableException _, SpeedOutOfRangeException _ -> damaged.apply(e)` replaces
  `damaged.apply(DocumentValidation.corrupt("{}", e.getMessage()))` (`:116-117`), a `SAXException` built by
  hand from the refusal's own message. The log keeps the refusal's type and stack.
- `damaged.apply(e)` replaces `damaged.apply(new SAXException("Unexpected reader failure", e))` (`:130`).

The switch stays sealed, so a new `RefusedSongException` subtype is a compile error here.

Evidence: `ide_find_references` on `DamagedLegacyDocument#cause`, `src/**`: `ScoreView.java:349`, a `LOG.error`
argument; on `InvalidMusicXmlDocument#cause`: `ScoreView.java:375`, the same. Nothing reads either to branch.
`ide_find_references` on `DocumentValidation#corrupt`, `src/main/**`: 29 usages, 28 of them `throw`s inside a
reader; `SongFileLoader.java:117` is the one that builds an exception to hand to a result.

`NewerVersion(SAXException)` stays: both of its constructions are already a `SAXException`
(`SongFileLoader.java:139`, `:152`), and no wrap is forced. Retires two guards (the two wraps).

Ruled out: no `cause` on the damaged results, with the loader logging. `ScoreView`'s two log lines are the
only place that records what in the file was damaged; moving them into `io` would put each alert's log line in the loader and leave the arm without its record.

### C7. Defect: `read` does not catch `LinkageError`; it catches it where `RuntimeException` is caught

`SongFileLoader.read` catches `RuntimeException` (`:123`) and not `LinkageError`, while
`SongFileWriter.musicXml` catches both (`:78`). Both paths use the one JAXB set-up (`MusicXmlBinding.java:35-40`,
used by `MusicXmlSerializer.java:86` and `MusicXmlParser.java:286`), so a failed set-up of the MusicXML
classes (`ExceptionInInitializerError` on the first open, `NoClassDefFoundError` on the next) escapes
`ScoreView.openFile` as an uncaught error. Fix: `catch (RuntimeException | LinkageError e)`; the result is
the damaged result of the format, as the contract of `load` already says for a defect in this program, and the
log keeps the stack. The legacy route shares the catch.

Ruled out: converting the `LinkageError` to an `IllegalStateException` inside `MusicXmlBinding`, so that
neither caller catches an `Error`. `ScorePartwiseBuilder.build(song, clock)` (before `marshal`) and
`MusicXmlParser.parse` touch ProxyMusic classes outside `MusicXmlBinding`, and a `NoClassDefFoundError` from
loading one of those never passes through it.

### C8. The catch of `RuntimeException | LinkageError` in `SongFileWriter.musicXml` stays, and its `IOException` stays

`MusicXmlSerializer.marshal` converts only `JAXBException` and `XMLStreamException`
(`MusicXmlSerializer.java`, `catch (JAXBException | XMLStreamException e)`), so a `ClassCastException` out of
JAXB for a graph it cannot serialize, and a `LinkageError` from the set-up, reach the writer. The producer
cannot be prevented: both come out of the JAXB runtime. The one failure that `MainFrame.writeSong` shows is
`ERROR_FILE_SAVE` (`MainFrame.java:1025-1035`), so a separate exception type has no reader (C10 of
`findings-2.md`). Guard kept, and a guard gets no test (`design.md`).

### C9. Defect: `SongFileWriter.replace` ends with a delete that has nothing to delete, and that can fail a save that succeeded

`Files.deleteIfExists(temporary)` after the `try` (`SongFileWriter.java:122`) runs only when `Files.move(temporary,
target, ATOMIC_MOVE)` returned, and a move leaves no source. The statement can only throw. When it does, the
song is on disk and `write` reports a failure, which breaks its own `@effects`: "when this throws, `file` holds
what it held before". Delete it.

The `deleteIfExists` in the `catch` (`:114`) stays: the temporary file is there after a failed write or move.
Its `addSuppressed` (`:116`) stays: a second failure that would hide the first reaches the log of
`MainFrame.writeSong` through the stack trace of the one thrown. Retires a guard.

### C10. The other guards of `SongFileWriter.write` and `replace` stay

Each tests a state that a caller produces:

- `Files.exists(path)` and `Files.isSymbolicLink(path)` (`:58`, `:67`): a file, a dangling link and no file
  are three results of Save As.
- `!Files.isWritable(target)` (`:62`): a read-only file the user chose; `write` promises `AccessDeniedException`
  in its Javadoc.
- `Files.getFileStore(...).getUsableSpace() < content.length` (`:96`): a full disk, which refuses the temporary
  file as well.
- `Files.exists(target)` inside `replace` (`:105`): true from the first branch of `write`, false from the other
  two (the target of a dangling link, a new file). Passing it down as a `boolean` mode would be worse than the
  query.

### C11. The loader's remaining `catch` clauses stay

`RefusedSongException`, `SAXException` and `IOException` convert a thrown refusal to its result at the one
boundary where a file enters, which is what `design.md` asks of a boundary. `RuntimeException | LinkageError`
(C7) is the guard against a null read off the generated ProxyMusic graph, which NullAway cannot check; its
comment (`:124-128`) holds that fact, and a caller can produce it with any file.

### C12. `MainFrame.writeSong` and `SongFileWriter.write` need no change

`writeSong` has one handler for the one failure `write` declares, and it calls `document.markSavedTo(file)`
only after a write that did not throw (`MainFrame.java:1025-1041`). The `Song` and `File` parameters are not
`@Nullable`, and both callers pass non-null values.

## Questions for the user

### Q1. Which alert does a file show that cannot be read?

**Decision:** B (the user's answer). `SongLoadResult` gains `FileNotFound(NoSuchFileException cause)`, built
in `SongFileLoader.read` from a `NoSuchFileException`; `ScoreView.openFile` shows `error.file.not.found` for
it. Every other `IOException` stays `IoError`, with the permission alert.

`ScoreView.openFile` shows "Could not open the file “…”. Check if you have the permission to open it." and logs
"permission error" for every `IoError` (`ScoreView.java:352-358`): a file with no read permission, but also a
file that was deleted or moved between the click and the read, a directory, or a disk that fails. A file in the
recent list that no longer exists is checked before it gets here and shows "The file “…” no longer exists"
(`OpenRecentAction.java:49`, `MainFrame.java:429-435`). No settled promise names the case
(`plans/design-pass-register.md`, *Settled promises*: nothing on a file that cannot be read; the only
`IoError` string is `error.file.open.no.permission`).

- **A. One alert for every unreadable file (today).** The user whose file vanished mid-open is told to check
  permission. Structure: `IoError` stays one record.
- **B. A missing file shows "The file “…” could not be opened because it no longer exists"** (the existing
  `error.file.not.found` string) and every other read failure keeps the permission alert. Structure:
  `SongLoadResult` gains a `FileNotFound` record, built from `NoSuchFileException` in `read`, with its own arm
  in `ScoreView.openFile`; `IoError` keeps the rest.
