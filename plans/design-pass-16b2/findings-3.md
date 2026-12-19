# Design Pass 16b2 — Step 3 findings: unrepresentable states and placement

Line numbers are those of the tree step 2 left (commit 35ac889a). Paths are relative to the
repository root; `MusicXmlParser` is `src/main/java/songscribe/io/musicxml/MusicXmlParser.java`,
`SafeXmlParser` is `src/main/java/songscribe/io/SafeXmlParser.java`, `MusicXmlBinding` is
`src/main/java/songscribe/io/musicxml/MusicXmlBinding.java`.

**Yield.**

- **Guards retired: 2, and 1 more leaves the parser.** C1 retires the `isEmpty()` test of
  `parseFailureMessage` together with the `""` sentinel of `describeLocation`. C2 retires the
  `catch (RuntimeException)` of `describeLocation`. C3 moves the `catch (JAXBException)` around
  `setEventHandler` out of the parser into `MusicXmlBinding`, where it is the same conversion that
  `newMarshaller` and `newUnmarshaller` already make, so it is not counted as retired. `@Nullable`
  retired: 0 (C1 adds one honest one in place of the sentinel).
- **Types introduced to carry an invariant that the code now checks at runtime: 0.** The one new
  type, in C1, is a placement of the location capture, not the carrier of an invariant. No type can
  carry what remains: see S2 for the version.

## Decisions

### D1. The type of the entity expansion limit

**Decision:** A, with no read-back step. The JDK provider (`com.sun.xml.internal.stream.XMLInputFactoryImpl`)
accepts an `Integer` for `jdk.xml.entityExpansionLimit` and enforces it: an `Integer` 5 makes a document
of ten references fail with JAXP00010001, as `"5"` does. A's con is therefore gone. B's con is concrete:
a non-number string throws `IllegalArgumentException`, which the tolerance catch swallows, and the parse
then runs with no cap of ours.

`SafeXmlParser.ENTITY_EXPANSION_LIMIT = "64000"` (`SafeXmlParser.java:~52`, read by `setProperty` in
`newHardenedStaxFactory`) is a number held as text. `ide_find_references` on
`SafeXmlParser#newHardenedStaxFactory` answers one caller, `MusicXmlParser.java:94`, and the constant
has no other reader (`ENTITY_EXPANSION_LIMIT` is private and used once, in `setProperty`).

- **A. An `int` constant, passed to `setProperty` as an `Integer`.**
  - Pro: a count is a number, and the "64000" has one reader that needs a number.
  - Con: I did not confirm that the JDK's StAX provider accepts an `Integer` for
    `jdk.xml.entityExpansionLimit`. If it does not, it throws `IllegalArgumentException`, which the
    catch directly below it swallows ("Not recognized here"), and the cap silently falls back to the
    runtime default with the parse still working. Nothing in the tree would show it.
- **B. The `String` stays.**
  - Pro: the form that the property is documented to take is the one in use today.
  - Con: a numeric limit lives as text, so nothing stops a later edit from writing a non-number.

I lean to A, built only after the build reads the value back with `factory.getProperty(...)` once and
sees it set. If it cannot be read back, B.

**Decision:**

## Confirmations

**Decision:** confirmed as written, except C1, which carries its own line.

### C1. Absence of a location has one representation: `null`

**Decision:** confirmed, with two corrections. `RefusingHandler` is a `private static final` nested
class. `refuses` moves into it; `describeLocation` stays a static of `MusicXmlParser`, because the
`NumberFormatException` catch of `parse(XMLStreamReader)` also calls it. The handler is built first and
passed to `MusicXmlBinding.newUnmarshaller(handler)` (C3).

`describeLocation` (`MusicXmlParser.java:237-263`) returns `""` for "the reader is not on a tag" and
for a failure while describing; `parse(XMLStreamReader)` keeps the text of the last refused event in
`new String[1]` (`:127`), written from the handler lambda (`:140-147`); and
`parseFailureMessage(@Nullable String location, Throwable cause)` (`:218`) tests both `null` and
`isEmpty()` (`:221`). Callers of `parseFailureMessage`: `:104` passes `null`, `:159` passes
`location[0]` (null when no event was refused, as with a malformed document), `:164` passes
`describeLocation(...)`. So "no location" is `null` at two callers and `""` at one, and the message
builder has to know both.

Structure: `describeLocation` returns `@Nullable String` and returns `null` where it returns `""` now
(`:242`). `parseFailureMessage` keeps `@Nullable String location` — honestly partial: the failure may
come from a place that has no tag — and tests `location != null` only. The `String[1]` and the lambda
become one private nested `final class RefusingHandler implements ValidationEventHandler` in
`MusicXmlParser`: its constructor takes the `XMLStreamReader`, its `handleEvent` returns `true` unless
`refuses(event)`, and then stores `describeLocation(reader)` in a `private @Nullable String location`
and returns `false`; its accessor `@Nullable String location()` is read at `:159`. The class owns the
one fact the array carried: where the reader stood when a value was refused.

Why not `AtomicReference<String>` or the array: both are a cell that a lambda writes because a lambda
cannot assign a local. The array says nothing about what it holds, and `AtomicReference` suggests a
sharing between threads that is not there (the handler runs on the calling thread). The handler class
also puts `refuses` and `describeLocation` beside the only code that calls them.

Evidence: `ide_find_references` on `MusicXmlParser#refuses` answers `:141`; on `describeLocation`,
`:145`, `:164`. The record's *Findings raised* (two items tagged → Step 3) are this item.

### C2. Dead guard: `describeLocation` catches `RuntimeException`

`describeLocation` ends in `catch (RuntimeException e) { return ""; }` (`:258-262`). The only calls
in its try that can throw a `RuntimeException` by the StAX API contract are `getLocalName` (throws
`IllegalStateException` unless the event is a start tag, an end tag or an entity reference),
`getAttributeCount` (`IllegalStateException` unless a start tag) and `getAttributeLocalName(i)`
(index out of range). The first two are behind the `eventType` test at `:241`, and the loop bound at
`:250` keeps the index in range. No caller can make the reader raise it: the reader passed in is one
that `SafeXmlParser.newHardenedStaxFactory` made (one production caller, `MusicXmlParser.java:94`).
The catch is deleted. Source: the `javax.xml.stream.XMLStreamReader` Javadoc; I did not read the JDK
implementation. Con of keeping it: it is a guard that returns a plausible default for a case nobody
produces, and it is what put the `""` sentinel in C1.

### C3. `MusicXmlBinding` builds an unmarshaller that has its handler

`newUnmarshaller()` has one caller, `MusicXmlParser.java:120` (`ide_find_references` on
`MusicXmlBinding#newUnmarshaller` answers that line and a Markdown line of `findings-2.md`). The
caller then calls `setEventHandler`, whose `JAXBException` is caught and turned into
`IllegalStateException` (`:140-150`); no document can make it throw, because the handler is not null
and the unmarshaller is fresh. It is the program-fault conversion that C3 of step 2 already put in
`MusicXmlBinding`.

Structure: `MusicXmlBinding.newUnmarshaller(ValidationEventHandler handler)` replaces the no-argument
method, does `setEventHandler`, and throws `IllegalStateException` on a `JAXBException` as its sibling
methods do; `setSchema` stays in the parser, because the schema is the parser's (it declares no checked
exception). The `try`/`catch` at `:139-150` goes from the parser. Con of keeping the handler call in the
parser: a catch for an input that no file produces, in the class that is about files.

### What stays

Every guard and every `@Nullable` of the system that the items above do not retire, with its reason.

**S1. `parse(XMLStreamReader)`, no root element (`MusicXmlParser.java:110-116`).** Throws
`DamagedDocumentException`. Producer: an empty file, or one holding only whitespace or comments; the
file reaches the parser from `MusicXmlReader.read(File, Ss)` (`MusicXmlReader.java:54`) with no check
before it. Corrupt file input: stays.

**S2. `checkFormat` and its `@Nullable String version` (`:168-191`).** Four refusals — a root other
than `score-partwise`, an absent version, one that does not parse, one below `VERSION_VALUE`. Producers:
a foreign export (a `score-timewise` root), a hand-edited file, an old file. `getAttributeValue` returns
`null` for an absent attribute, so the parameter is honestly partial. No `MusicXmlVersion` type: the
version is compared once and dropped. `ide_find_references` on `MusicXmlTags#VERSION_VALUE` answers the
warm-up document (`:73`), `checkFormat` (`:180`, `:188`), `ScorePartwiseBuilder.java:88` (written
out) and a test fixture (`MusicXmlRoundTripSupport.java:176`); nothing reads a version back as a
value. A type would be built and discarded in one expression. The comparison is a function of the
text that only this check uses, so it has no other type to go on. The `NumberFormatException` catch
at `:181` is reached by `version="abc"`.

**S3. `warmUp` catch of `DamagedDocumentException` (`:87-89`).** Converts to `IllegalStateException`.
The document is `WARM_UP_DOCUMENT`, built from the same two constants that `checkFormat` tests, so it
cannot be refused unless a constant is edited into disagreement; the catch exists because the exception
is checked. Stays as the conversion.

**S4. `parse(InputSource)` catch of `XMLStreamException` (`:103-105`).** Reached by a document that is
not well-formed. Stays.

**S5. `catch (JAXBException)` and `catch (NumberFormatException)` after `unmarshal` (`:154-165`).**
Reached by a refused value (`refuses`) and by a malformed decimal that JAXB passes to `BigDecimal`
unwrapped. Both are corrupt file input. Stays.

**S6. `refuses`, `event.getMessage()` null test (`:197-204`).** `ValidationEvent.getMessage` is
nullable by its API, and a `NumberFormatException` event has a linked exception and may have no
message. Honestly partial. Stays.

**S7. `closeQuietly` catch of `XMLStreamException` (`:210-216`).** A reader can fail to close. It
logs and returns because it runs in a `finally`. Stays.

**S8. `parseFailureMessage` null and blank `detail` (`:225-229`).** `Throwable.getMessage` is nullable
and a JDK exception may carry a blank one. Honestly partial. Stays. (`cause` is non-null: step 2 C5.)

**S9. `newSchema` and `schemaSource` throw `IllegalStateException` (`:265-294`).** A missing schema
resource, or a schema that does not compile, is a defect of the build. Producer: a damaged jar.
Stays.

**S10. `streamSourceFor` (`:299-320`).** The `IllegalArgumentException` for a source with no stream
stays as step 2 C4 decided (no caller makes it; the method must return a stream). The two local
`@Nullable` values `characterStream` and `byteStream` are the nullable returns of `InputSource`, an
API of the JDK. `systemId != null` (`:315`) is reachable: `MusicXmlRoundTripSupport.java:338` passes
`new InputSource(new StringReader(xml))` with no system id, and `FileInputSource` always has one. Stays.
The `InputSource` parameter itself belongs to 16d (record, *Findings raised*).

**S11. `causeOf` (`:322-330`).** `JAXBException.getLinkedException` returns `Throwable`, possibly
null. Honestly partial. Stays.

**S12. `SafeXmlParser.newHardenedStaxFactory`.** The first `IllegalArgumentException` → ISE catch
(`SUPPORT_DTD`, `IS_SUPPORTING_EXTERNAL_ENTITIES`, `IS_VALIDATING`) converts a provider that rejects a
standard property into a fault of the program: `build.gradle*` declares no StAX provider
(`rg -i "woodstox|aalto|stax" build.gradle*` answers nothing), so the producer is a provider that
arrives transitively; I did not check the dependency tree. The second catch (the expansion limit) is a
documented tolerance of a non-standard property; D1 decides the type of the value it carries. The
`newHardenedSaxFactory` catches (`SafeXmlParser.java:~63`) are forced by checked exceptions and share
no constant with the StAX factory. All stay.

**S13. Warm-up (`MusicXmlReader.warmUp`, `SongScribe.warmMusicXml`, `SongScribe.runWarmUp`).**
`MusicXmlReader.warmUp` is a one-line delegate with no guard. `runWarmUp` catches `Throwable` because a
one-time set-up fails as an `ExceptionInInitializerError`; a failed writer warm-up must not skip the
reader's. Both stay (as step 2 C7).

**S14. `MusicXmlBinding`.** The static initializer's and `newMarshaller`'s / `newUnmarshaller`'s
`IllegalStateException` conversions are program faults. Stay (C3 changes only the signature of
`newUnmarshaller`).

### What was not abstracted

- **No `MusicXmlVersion`** (S2).
- **No `Location` record** for the text of C1: it is a message fragment used once, and `String` is
  the right type for it.
- **No `Utils`-style helper holds an operation of the system.** `Utils.compareVersions` is called
  from `checkFormat` (`:180`) and lives in `songscribe.util`, outside this target; whether it belongs
  on a version type is S2's answer, and that type is not warranted by this system.
