# Design Pass 16b2 — Step 2 findings: class design

Line numbers are those of the tree at the start of the step. `MusicXmlSerializer.java` is
`src/main/java/songscribe/io/musicxml/MusicXmlSerializer.java`; the other paths are given in full
at first use.

## Decisions

### D1. Who checks the root element and the `version` attribute

**Decision:** A. The parser checks the root name and the version on the root tag, before it
unmarshals, and returns `ScorePartwise`; `ParsedDocument` and `SongMapper.checkFormat` are deleted, and
`SongMapper.map` takes `ScorePartwise`. Every refusal stays `DamagedDocumentException`, so every file
the user opens gets the same result: `SongLoadResult.InvalidFileFormat`, whose alert names only the file
(`SongLoadResult.java`, the Javadoc of `InvalidFileFormat`). Neither con of A names a breakage: the first
is a placement, and the second is pass ownership, which *The correct structure is proposed whole* in
`SKILL.md` rules out as a con.

`ParsedDocument` (`MusicXmlSerializer.java:526`) carries the graph and two raw strings, `rootElement`
and `version`, that the parser reads off the root tag (`:559-560`). Their only reader is
`SongMapper.checkFormat` (`src/main/java/songscribe/io/musicxml/SongMapper.java:64-93`), which refuses a
root other than `score-partwise`, an absent version, a version that does not parse, and a version below
`MusicXmlTags.VERSION_VALUE`. `ide_find_references` on `MusicXmlSerializer.ParsedDocument` answers: built
at `MusicXmlSerializer.java:592`, taken at `SongMapper.java:43` and `:65`, and nowhere else. The graph
cannot stand in for the strings: `ScorePartwise.getVersion()` returns `"1.0"` for an absent attribute
(`jet_brains_find_symbol` `ScorePartwise/getVersion`, `search_deps`), and the root name is not in the
graph at all.

Both structures show the user the same alert. `checkFormat` and the parser throw the same type,
`DamagedDocumentException` (`SongMapper.java:70-88`, `MusicXmlSerializer.java:544-603`), and
`ide_search_text` over `src/main/**` for `catch (…DamagedDocumentException` and
`instanceof DamagedDocumentException` answers nothing, so no production code tells one of these refusals
from another. The "unsupported version" alert of *Settled promises* is a different check:
`UnsupportedVersionException`, thrown at `SoftwareProvenance.java:78` and `:82` and caught at
`SongFileLoader.java:143`. It stays in the mapper in both structures, after the unmarshal.

- **A. The parser converts; `ParsedDocument` dissolves.** `parse` checks the root name and the version
  while the reader stands on the root tag, before it unmarshals, and returns `ScorePartwise`.
  `ParsedDocument` and `SongMapper.checkFormat` are deleted, and `SongMapper.map` takes `ScorePartwise`.
  - Pro: no raw string crosses the boundary, so step 3 has nothing to type here and the `@Nullable`
    on `version` goes.
  - Pro: a document with the wrong root is refused at its first tag, not after the whole of it is
    unmarshalled as a `ScorePartwise`.
  - Con: the two gates that decide "is this a file we read" stand together today
    (`SongMapper.java:45` and `:53`, with the comment at `:49-52`). A puts the format gate in the parser
    and leaves the provenance gate in the mapper.
  - Con: the item changes `SongMapper`, which is row 16d, and *One system per pass* gives an item that
    spans two systems to the later one. The record's *Findings claimed* gives the two strings to 16b2.
- **B. `ParsedDocument` stays**, as a top-level package-private record beside the parser, and
  `checkFormat` stays in `SongMapper`. Step 3 decides the type of the two components.
  - Pro: both gates stay in one place, and 16d decides `checkFormat` with the rest of `SongMapper`.
  - Con: the check stands one layer inside the boundary that read the values, which is the tell of
    *Boundaries convert, they do not check*: a record exists only to carry two values to their check.
  - Con: a document with the wrong root is unmarshalled in full before it is refused.

I lean to A, because the root name and the version are facts of the XML text that only the parser can
see, and the class contract of the serializer already draws the line there ("everything below it is
XML", `MusicXmlSerializer.java:59`).

**Decision:**

### D2. What the read side's warm-up does

**Decision:** B, on both sides. The parser's warm-up parses a minimal document (an empty
`score-partwise` with the root and version that D1 checks), turns a failure into
`IllegalStateException`, and each parse makes its own hardened `XMLInputFactory`: no `INPUT_FACTORY`
field. The write side gets the same rule: `OUTPUT_FACTORY` (`MusicXmlSerializer.java:82`, `:104`) goes,
and each `marshal` makes its own factory, so the class Javadoc at `:69-71` no longer has to accept an
overlap with the warm-up. B is the one option where "no parser object is shared between threads" holds
by construction; neither A's con nor B's names a failure, and C's second con holds.

The record's *Findings claimed* fixes that the read side gets its own warm-up and that the schema still
compiles at start-up. Today nothing parses at start-up: loading the class compiles `SCHEMA` (`:512`) and
builds `INPUT_FACTORY` (`:518`), and `ide_find_references` on `unmarshal(InputSource)` answers one
caller, `MusicXmlReader.java:48`. So only the thread of a load calls
`INPUT_FACTORY.createXMLStreamReader` (`:534`).

- **A. The warm-up parses a minimal document** (an empty `score-partwise` with the written version),
  and `INPUT_FACTORY` stays one shared instance.
  - Pro: it also builds the first `Unmarshaller` and the validator that `setSchema` attaches, and it
    has the form of the write side's warm-up (`:90-92`).
  - Con: a file that opens while the warm-up thread runs has two threads in
    `INPUT_FACTORY.createXMLStreamReader` at once, and JAXP does not promise that an `XMLInputFactory`
    is safe for that. The write side accepts the same for `OUTPUT_FACTORY` (`:82`, `:104`, with the
    class Javadoc at `:69-71`).
- **B. The warm-up parses a minimal document, and each parse makes its own hardened factory.** No
  `INPUT_FACTORY` field.
  - Pro: as A, and no parser object is shared between threads, which is the rule the class Javadoc
    states for the marshaller.
  - Con: each open of a file pays the provider lookup of `XMLInputFactory.newInstance()` (`:685`). Not
    measured.
- **C. The warm-up only initializes the class.** Its body forces the static initializer and parses
  nothing.
  - Pro: start-up does exactly what it does today, and the parse path keeps one thread.
  - Con: the first open still builds the first `Unmarshaller` and validator on the event dispatch
    thread. Not measured.
  - Con: the effect of the method is the class's static initializer, which its body does not show.

**Decision:**

## Confirmations

**Decision:** confirmed as written, except C1 and C7, which carry their own lines. Under D2-B the
`INPUT_FACTORY` line of C6 goes.

### C1. The read side becomes `MusicXmlParser`

**Decision:** confirmed, except that `MusicXmlParser` is package-private: under C7 nothing outside
`songscribe.io.musicxml` calls it.

A `final` class with a private constructor in `songscribe.io.musicxml`, holding everything from `LOG`
(`MusicXmlSerializer.java:492`) to the end of the class, less what C2 moves out. `unmarshal(InputSource)`
becomes `parse(InputSource)`, package-private: `ide_find_references` on it answers one caller,
`MusicXmlReader.java:48`, in the same package. The private `unmarshal(XMLStreamReader)` keeps its role
under a name that fits `parse`. The class is public only because `SongScribe` calls its `warmUp()` (C7).
`jet_brains_find_symbol` `MusicXmlParser` answers no symbol, so the name is free.

`MusicXmlSerializer` keeps the write side and its name. The read block reads no member of the write
block: its references are `LOG`, `MusicXmlBinding`, `MusicXmlTags.ATTR_VERSION`, `SafeXmlParser` (in
two `{@link}`s) and its own members (`:492-803`).

Leaving both sides in one class is ruled out: its two halves share no member, so it is two concepts,
and the record's *Findings claimed* already owns the cut.

### C2. `SafeXmlParser` owns the hardening of every parser of a user-opened file

`newHardenedInputFactory` (`:684-735`), with `ENTITY_EXPANSION_LIMIT_PROPERTY` and
`ENTITY_EXPANSION_LIMIT` (`:494-496`), moves to `src/main/java/songscribe/io/SafeXmlParser.java` as
`newHardenedStaxFactory()`, and `newHardenedFactory()` (`:52`) is renamed `newHardenedSaxFactory()`.

Evidence: the class Javadoc of `SafeXmlParser` (`:33-34`) states its purpose as the one configuration
"shared by every reader that parses a user-opened file, so neither reader can be secured while the
other is forgotten". That is false today. `ide_find_references` on `SafeXmlParser` answers
`LegacySongLoader.java:46` and `SongIO.java:148` as its only code users; the MusicXML reader hardens
its own StAX factory, and names `SafeXmlParser` only in Javadoc (`MusicXmlSerializer.java:515`, `:680`).
`ide_search_text` for `XMLInputFactory` in code answers `MusicXmlSerializer.java` alone, so there is
one StAX factory to move. The comment at `:688-691` defines the StAX behavior by "the way the SAX path
behaves": the policy is one, and its two configurations belong side by side.

The two methods share no statement, because SAX and StAX have different configuration APIs, so nothing
is extracted between them.

Leaving the StAX factory in `MusicXmlParser` is ruled out: a change of the policy, such as refusing a
`DOCTYPE`, would have to find a second owner that the Javadoc of the first says does not exist.
`SafeXmlParser` is in no register row (`grep SafeXmlParser plans/design-pass-register.md` answers
nothing), so no later pass would make the move.

### C3. Defect: a failure to make an `Unmarshaller` is reported as a damaged file

`MusicXmlBinding.newUnmarshaller()` declares `JAXBException`
(`src/main/java/songscribe/io/musicxml/MusicXmlBinding.java:50`). `unmarshal(XMLStreamReader)` calls it
outside its own `try` (`MusicXmlSerializer.java:562`), so the exception reaches the catch at `:543-544`
and becomes `DamagedDocumentException`, "Failed to parse the MusicXML document". The user's file is
blamed for a fault of the program. The write side reports the same fault as `IllegalStateException`
(`:119-120`), and so does the static initializer of `MusicXmlBinding` (`:39-40`).

Fix: `MusicXmlBinding` owns the fault. `newMarshaller()` and `newUnmarshaller()` declare no checked
exception and throw `IllegalStateException`, as the static initializer does. In the parser, a
`JAXBException` then comes only from `unmarshal` (`:591`), which is a fault of the document, and the
outer catch (`:543`) holds `XMLStreamException` alone.

### C4. Dead guard: `streamSourceFor` handles sources no caller makes

`streamSourceFor` (`:771-793`) has a branch for a source with a system id and no stream (`:782-783`) and
a throw for a source with neither (`:784-786`). `ide_find_references` on
`MusicXmlReader.read(InputSource, Ss)` answers two callers: `MusicXmlReader.java:54`, which passes a
`FileInputSource` (a byte stream with a system id, `src/main/java/songscribe/io/FileInputSource.java`),
and the test helper `MusicXmlRoundTripSupport.java:338`, which passes a character stream. No caller makes
either of the other two.

The system-id branch is deleted. It also contradicts the class Javadoc of `FileInputSource`: it would
let the parser open the path itself.

The final throw stays, because `InputSource` can be empty and the method must return something, but it
reports a broken precondition and not a failed read: it becomes `IllegalArgumentException`, and
`parse` stops declaring `IOException`, which nothing else in it throws. Which type should make an empty
source unwritable is a fact of the signature of `MusicXmlReader.read`, which is row 16d.

### C5. Dead guard: the null `cause` of `parseFailureMessage`

`parseFailureMessage(@Nullable String location, @Nullable Throwable cause)` (`:632`) tests
`cause == null` (`:639`). `ide_find_references` on it answers three callers, `:544`, `:598` and `:603`,
and each passes a caught exception or the result of `causeOf`, which never returns null (`:795-803`).
The parameter loses `@Nullable` and the test is deleted.

### C6. What stays

- **No interface and no hierarchy.** Nothing varies: one document type, one schema, one kind of input,
  one caller. `MusicXmlParser` is a static class, as `MusicXmlSerializer` and `MusicXmlBinding` are.
- **`MusicXmlBinding` stays one type for both directions.** It is one concept, the JAXB context, and a
  context for each direction would build the binding model twice.
- **The schema stays inside the parser** (`SCHEMA`, `newSchema`, `schemaSource`, the three path
  constants, `:505-512`, `:737-766`). `SCHEMA` has one reader, `:564`. `ide_search_text` for
  `musicxml.xsd` answers one other use in code, the test `MusicXmlSchemaTest.java:140`, which compiles
  the copy under `reference/`; that is row 16c's.
- **The hardening of the schema factory stays with the schema** (`:742-743`). It guards the schema
  documents that the app bundles, not a user-opened file, so it is not part of C2.
- **`xml.xsd` and `xlink.xsd` stay where they are.** `schemaSource` resolves them against the class
  (`:749-750`), and `MusicXmlParser` is in the same package.
- **The refusal rule stays in the parser** (`refuses` and `ENUMERATION_RULE`, `:502`, `:611-618`). No
  later layer can own it: JAXB stores null for a word off its list, and a mapper cannot tell that from
  an optional value the file omits. JAXP gives the rule name only as the start of a message, so the
  match on text has no typed form.
- **`LOG` and `closeQuietly` stay** (`:492`, `:624-630`). `LOG` has one use, `:628`, which reports a
  failed close without replacing the parse failure.
- **No dead member.** Each other member of the block has a reader inside it:
  `ENTITY_EXPANSION_LIMIT_PROPERTY` and `ENTITY_EXPANSION_LIMIT` at `:708`, `ENUMERATION_RULE` at
  `:617`, the schema paths at `:749-751`, `SCHEMA` at `:564`, `INPUT_FACTORY` at `:534`, `refuses` at
  `:582`, `describeLocation` at `:586` and `:603`, `causeOf` at `:597`.

### C7. `SongScribe` warms both sides

**Decision:** `MusicXmlReader` and `MusicXmlWriter` each get a public `warmUp()`, which delegates to a
package-private `warmUp()` on `MusicXmlParser` and on `MusicXmlSerializer`. `MusicXmlSerializer` becomes
package-private too: `ide_find_references` on it answers only `MusicXmlWriter.java:50`,
`MusicXmlReader.java:48`, `SongMapper.java:43`, `:65`, `SongScribe.java:128` (the warm-up) and the
same-package test `MusicXmlOutputFormatTest.java:86`. `SongScribe.warmMusicXmlSerializer` becomes
`warmMusicXml`; its one daemon thread calls `MusicXmlWriter.warmUp()` and `MusicXmlReader.warmUp()`, a
failure of the first does not skip the second, and each keeps the catch of `Throwable` and the warning.
No third type is needed, and neither low-level class is public only for start-up.

`SongScribe.warmMusicXmlSerializer` (`src/main/java/songscribe/SongScribe.java:125-136`) becomes
`warmMusicXml`. Its one daemon thread calls `MusicXmlSerializer.warmUp()` and `MusicXmlParser.warmUp()`,
and a failure of the first does not skip the second, because each is a separate one-time set-up. Each
keeps the catch of `Throwable` and the warning. `ide_find_references` on `MusicXmlSerializer.warmUp()`
answers one caller, `SongScribe.java:128`.

One warm-up method in the package that calls both is ruled out: it would need a third public type, or
would put the parser's warm-up on the serializer that C1 separates it from.
