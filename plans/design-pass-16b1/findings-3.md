# Findings 3 — what the write side of `MusicXmlSerializer` can carry, and which type owns each operation

All line numbers are in `src/main/java/songscribe/io/musicxml/MusicXmlSerializer.java` unless a path is given.
"The JAXB bodies" are those of the runtime that the project binds, read with `jet_brains_find_symbol` and
`search_deps: true`: `XMLStreamWriterOutput` (whole class), `StAXPostInitAction` (whole class),
`MarshallerImpl/marshal`, `MarshallerImpl/write`, `MarshallerImpl/prewrite`, `MarshallerImpl/cleanUp` and
`NoEscapeHandler/escape`.

**Guards retired: 2.** The `@Nullable` of `NamespaceFreeWriter.getPrefix` (Confirmation 4), and the branch of
`IndentingWriter.attribute` that writes an attribute with no element pending (Decision 2: structure B retires
it from the formatter and from `ElementStream`; structure A turns it into a throw and retires nothing).

**Types introduced: 2**, `PendingElement` or `StartTag` (Confirmation 7, shaped by Decision 2) and `Recording`
(Confirmation 9). Neither replaces a runtime check: each replaces a pair of fields that the code keeps in step
by hand. `Attribute` (Confirmation 6) is the existing `PendingAttribute`, promoted.

## Decisions

### 1. What does `marshal` hand back: text written into the caller's `PrintWriter`, a `String`, or the bytes of the file?

`marshal(score, pw)` (`:89-103`) builds the whole document as a `String` and then calls `pw.write(document)`.
Its Javadoc (`:85-88`) promises that a failure leaves `pw` untouched and that `pw` is neither flushed nor
closed. Every caller hands it a `PrintWriter` over a `StringWriter` and reads the `String` back:

- production, the only path: `SongFileWriter.musicXml` (`SongFileWriter.java:81-91`) through
  `MusicXmlWriter.writeSong(song, pw)` (`MusicXmlWriter.java:34-43`), and `SongFileWriter.write` then calls
  `getBytes(StandardCharsets.UTF_8)` (`SongFileWriter.java:61`);
- `warmUp` (`:82`), into `Writer.nullWriter()`;
- tests: `MusicXmlRoundTripSupport.marshal` (`:362`), `XmlFixtures.musicXmlDocument` (`:156`),
  `VoltaAlignmentFixtureTest.writeVoltaAlignments` (`:181`).

Query: `ide_find_references` on `MusicXmlSerializer#marshal(ScorePartwise, PrintWriter)` answered `:82`,
`MusicXmlWriter.java:42` and `MusicXmlRoundTripSupport.java:362`; on `MusicXmlWriter#writeSong(Song,
PrintWriter)` it answered `SongFileWriter.java:85` alone; on `writeSong(Song, PrintWriter, Clock)` it answered
`MusicXmlWriter.java:35` and the two test sites.

The document's first line names its encoding (`XML_DECLARATION`, `:69`), and the bytes get their encoding in
another class of another package (`SongFileWriter.java:61`). Nothing ties the two.

- **A. `String marshal(ScorePartwise)`, and `String MusicXmlWriter.writeSong(Song)` /
  `writeSong(Song, Clock)`.** `SongFileWriter.musicXml` loses its `StringWriter`; `warmUp` drops the result.
  Pro: no caller holds a half-written sink, so both clauses of `:85-88` disappear. Con: the declaration at
  `:69` and the charset at `SongFileWriter.java:61` still have to agree, and a caller that encodes the
  `String` another way writes a file whose first line is false.
- **B. `byte[] marshal(ScorePartwise)`, and `writeSong` returns the same bytes.** The serializer holds one
  `Charset` constant, builds the declaration from its name, and encodes the text with it.
  `SongFileWriter.write` passes the bytes to `replace` and no longer names a charset. The three test helpers
  decode. Pro: as A, and the type that writes the encoding's name is the one that applies it. Con: no real
  downside found.
- **C. It stays.** Con: the two clauses of `:85-88` stay promises that nothing enforces, and each of the six
  callers above builds and unwraps a sink to get a value.

Either change reaches `MusicXmlWriter` (row 16c) and `SongFileWriter`. I found no con to making it whole in
this pass: `MusicXmlWriter` only forwards the parameter (`MusicXmlWriter.java:42`).

I lean to B, because A leaves one fact in two classes. I am not certain that bytes are the right result for
`MusicXmlWriter.writeSong`, whose three test callers all want text, so this is a decision.

**Decision:** B, whole, in this pass. `byte[] MusicXmlSerializer.marshal(ScorePartwise)`, and
`byte[] MusicXmlWriter.writeSong(Song)` / `writeSong(Song, Clock)`. The serializer holds one `Charset`, builds
the declaration from its `name()`, and encodes. `SongFileWriter.musicXml` loses its `StringWriter` and
`write` no longer names a charset. The test helpers decode with `StandardCharsets.UTF_8`.
`VoltaAlignmentFixtureTest.writeVoltaAlignments` repeats the body of `XmlFixtures.musicXmlDocument` and calls
it instead. A's con is real: `XML_DECLARATION` and `getBytes(UTF_8)` state one fact in two packages. B has no
real downside: `MusicXmlWriter.java:42` only forwards.

### 2. Do an element's attributes arrive with its start, or as separate calls after it?

`ElementStream` (`:135-144`) has `startElement(localName)` and then any number of `attribute(localName,
value)`. An `attribute` after `characters` or after `endElement` is writable, and `IndentingWriter.attribute`
answers it by writing straight to the JDK writer (`:418-421`).

No caller produces that order. `NamespaceFreeWriter` forwards what JAXB sends, and `XMLStreamWriterOutput`
calls `writeAttribute` only from `attribute(int, String, String)`, which the `XmlOutput` protocol places
between `beginStartTag` and `endStartTag` (the JAXB bodies). `MetronomeReorderingWriter` forwards an
attribute at once while it is not recording (`:557-559`), replays a recorded child's calls in the order they
came (`:548-550`, `:589`), and forwards the attributes of `<metronome>` itself directly after its start
(`:510`, `:572-573`).

- **A. Four calls stay.** The branch at `:418-421` becomes `throw new IllegalStateException`, as
  `guides/conventions/null-handling.md` states for a bad object state. Con: the order "attributes only
  directly after a start" stays a convention of `ElementStream`. The reorderer's replay (`:548-550`) can
  break it, and only the last link of the chain finds out, at run time.
- **B. `ElementStream.startElement(StartTag)`, with `record StartTag(String localName, List<Attribute>
  attributes)`, and no `attribute` call.** `NamespaceFreeWriter` holds the start that JAXB opened in a
  `@Nullable StartTag`, adds each `writeAttribute` to it, and sends it on at the next `writeStartElement`,
  `writeCharacters` or `writeEndElement`. A `writeAttribute` with none held throws `IllegalStateException`
  there. `MetronomeReorderingWriter.attribute` (`:555-560`) is deleted, and `IndentingWriter` keeps the
  `StartTag` it was given as its pending element (Confirmation 7). Pro: below the adapter the order cannot be
  written, and the one check sits at the boundary where JAXB's untyped protocol is converted. Con: two links
  of one chain each hold a start tag back, the adapter to collect its attributes and the formatter to choose
  between `<a/>` and `<a>` (`:397-404`). In the adapter each of four methods must send the held start first,
  and one that does not writes its content before the element that contains it.

**Decision:** B, tightened. The adapter reaches `stream` only through one private method that sends the held
start first, so the con "a method that does not send it" cannot arise. `StartTag` is immutable (`List.copyOf`
in its constructor), because the reorderer captures it and the formatter keeps it. The adapter replaces its
held `@Nullable StartTag` through a `withAttribute` on the record. A's con names no case that breaks, but A
leaves the order a convention across three classes.

## Confirmations

**Decision:** Confirmed as written, in their Decision 2 B forms. For Confirmation 5, drop the sentence "The
build shows it": a green build is not evidence. For Confirmation 7 the pending field is the `@Nullable
StartTag`. In *What stays*, `relationIndex > lastNoteIndex` stays because it is the "move only when out of
order" condition of the algorithm, not a guard. The depth-0 pass-through goes for `attribute` and stays for
`characters`.

### 1. `NamespaceFreeWriter`: the six content forms that JAXB does not call throw, as findings 2 decided

Findings 2, Decision 1, settled that the adapter reduces "the forms that `XMLStreamWriterOutput` calls
(three-argument start, two- and four-argument attribute, both `writeCharacters`, end), and throws on every
other content form", and that "the empty-element form disappears". The tree reduces six more:
`writeStartElement(String)` (`:161-164`), `writeStartElement(String, String)` (`:166-169`), the three
`writeEmptyElement` forms (`:180-200`) and the three-argument `writeAttribute` (`:212-219`). Each becomes
`throw unsupported()`. `qualify` (`:235`) then has one caller, `:228`.

Evidence: the body of `XMLStreamWriterOutput` calls, on its writer, `writeStartElement(prefix, localName,
uri)`, `writeNamespace`, `writeAttribute(localName, value)`, `writeAttribute(prefix, uri, localName, value)`,
`writeEndElement`, `writeCharacters(String)` and `writeCharacters(char[], int, int)`, and
`writeStartDocument`, `writeEndDocument` and `flush` only when the output is not a fragment. `:121` sets
`JAXB_FRAGMENT`.

### 2. `NamespaceFreeWriter.flush` and `close` throw

`flush` (`:293-297`) and `close` (`:299-302`) do nothing, silently. JAXB calls neither on this path:
`XMLStreamWriterOutput.endDocument` calls `flush` only when the output is not a fragment;
`XmlStreamOutWriterAdapter.flush` and `close` run only if an escape handler calls them, and
`MarshallerImpl.marshal(Object, XMLStreamWriter)` passes its `escapeHandler` field, which `:120-122` never
sets, so `XMLStreamWriterOutput.create` takes `NoEscapeHandler`, whose `escape` calls `write` alone;
`MarshallerImpl.cleanUp` flushes and closes only `toBeFlushed` and `toBeClosed`, which the `XMLStreamWriter`
overload does not set. Each becomes `throw unsupported()`, which is the class's stated rule (`:149-151`).

Ruled out: leaving them empty. A `flush` that reaches the adapter means JAXB is no longer writing a fragment
or an escape handler is set, and an empty body hides that; `marshalToString` flushes the JDK writer itself
(`:128`).

### 3. `NamespaceFreeWriter`: of the namespace calls, only `writeNamespace` stays a silent drop

`XMLStreamWriterOutput` calls `writeNamespace` (`beginStartTag`) and none of `writeDefaultNamespace`
(`:262-265`), `setPrefix` (`:267-270`), `setDefaultNamespace` (`:272-275`) or `setNamespaceContext`
(`:277-280`). `StAXPostInitAction.run` calls `getNamespaceContext` alone. The four become `throw
unsupported()`; `writeNamespace` (`:257-260`) keeps dropping, which is the purpose the class Javadoc states
(`:147-149`).

Ruled out: keeping the four as drops. A `writeDefaultNamespace` would mean that JAXB put an element into a
namespace, and dropping it would write that element as if it were MusicXML's own.

### 4. `NamespaceFreeWriter.getPrefix` throws, and loses its `@Nullable`

`getPrefix` (`:288-291`) returns `null`. Nothing calls it: `XMLStreamWriterOutput` does not, and
`StAXPostInitAction.run` calls `getPrefix` on the `NamespaceContext` it got, never on the writer, and returns
before that when the context is `null`. It becomes `throw unsupported()` with a plain `String` return.

### 5. `ENCODING` and the `JAXB_ENCODING` property are deleted

`:122` sets `JAXB_ENCODING` from `ENCODING` (`:71`), whose only use that is (`ide_find_references` on
`MusicXmlSerializer#ENCODING` answered `:122` alone). On this path nothing reads the property:
`MarshallerImpl.marshal(Object, XMLStreamWriter)`, `write` and `prewrite` do not read it, `XMLStreamWriterOutput`
holds no encoding, and the JDK writer is made over a `Writer` (`:113`), so no bytes are made here. "UTF-8" is
then written once on the write side: in `XML_DECLARATION`, or in the `Charset` of Decision 1 B.

Not verified: `jet_brains_find_symbol` for `MarshallerImpl/*ncoding*` and `XMLSerializer/*ncoding*` failed
with a plugin error, so "no other body on the path reads the encoding" rests on the three bodies named. The
build shows it: the text of every round trip and corpus fixture stays the same.

### 6. `Attribute` replaces the two adjacent `String`s of an attribute

`ElementStream.attribute(String localName, String value)` (`:139`) takes two `String`s that a call site can
transpose, at `:209`, `:218`, `:228`, `:557-558` and `:423`. `IndentingWriter.PendingAttribute(localName,
value)` (`:367`) is already that pair. It moves out of `IndentingWriter` to sit beside `ElementStream` as
`private record Attribute(String localName, String value)`, and `NamespaceFreeWriter` is the one place that
builds it from two strings, at the two `writeAttribute` forms that JAXB calls. Under Decision 2 A the call is
`attribute(Attribute)`; under B it is the element type of `StartTag.attributes`.

`qualify` (`:235-245`) stays a private static method of `NamespaceFreeWriter`: the spelling of a name without
its namespace is that class's concept.

### 7. `IndentingWriter`: the pending element is one value

`pendingElement` (`:371-372`) and `pendingAttributes` (`:374`) are one state, "a start tag is held back": the
list holds something only while the name is not null. They become one field, `@Nullable`, of one type:
under Decision 2 A, `private record PendingElement(String localName, List<Attribute> attributes)` nested in
`IndentingWriter`; under B, the `StartTag` it was given. `writePendingAttributes` (`:452-458`) takes the
attributes as a parameter, and the two `pendingAttributes.clear()` (`:390`, `:457`) go, because the list
leaves with its element.

The `@Nullable` stays, as honestly partial: between an end tag and the next start no element is pending. The
null checks at `:397` and `:439` stay, because both states arrive at each (`:397`: `<a/>` against `</a>`;
`:439`: a start or text after a start, against one after an end).

### 8. `IndentingWriter.depth` is deleted

`depth` (`:376`) equals `hasChildElements.size()` at every read: both change together at `:448-449`, and
`:407-409` decrements one and removes that index from the other. The reads become `hasChildElements.size()`,
`:407-409` becomes `removeLast()`, and `:461-463` sets the last entry when the list is not empty. `INDENT`
(`:64-65`) moves into `IndentingWriter`, its only user (`ide_find_references` on `MusicXmlSerializer#INDENT`
answered `:473` alone); `LINE_SEPARATOR` stays on the outer class, because `marshalToString` uses it too
(`:111`, `:130`, `:472`).

### 9. `MetronomeReorderingWriter`: the open `<metronome>` is one value, `Recording`

`children` (`:495-497`) and `depth` (`:499`) are one state: `depth` means something only while `children` is
not null, and it is 0 whenever `children` is null (it starts at 0, `:541` undoes each `:526`, and `:546`
runs only at 0). They become `private static final class Recording`, nested in the reorderer, which holds the
`List<Child>` and the depth, and the field becomes `@Nullable Recording recording`. `Recording` takes the
three things that today read both fields: opening a child or a descendant (`:522-527`), closing one, with an
answer that says whether the `</metronome>` itself was reached (`:539-546`), and `record` (`:569-578`).
`depth = 0` at `:516` goes, with the second null check at `:570-572`.

The `@Nullable` stays, as honestly partial: most of a document is outside a `<metronome>`.

### 10. `orderedCalls`, `indexOfChild` and `lastIndexOfChild` move onto `Recording`

They are functions of the recorded children alone (`:580-610`), and `Recording` of Confirmation 9 owns that
list, so `orderedCalls` becomes its instance method and the two lookups its private methods. If `Recording` is
refused, they stay where they are, static on `MetronomeReorderingWriter`.

### What stays

- **`indexOfChild` and `lastIndexOfChild` return `@Nullable Integer` (`:592`, `:602`).** Honestly partial: a
  `<metronome>` with a beat unit and a number has no `metronome-relation` and no `metronome-note`, so the miss
  is the ordinary case. Ruled out: `List.indexOf` over the names, because its -1 makes `relationIndex >
  lastNoteIndex` true for a relation with no note; and `OptionalInt`, by `guides/conventions/null-handling.md`.
- **`relationIndex > lastNoteIndex` at `:585`.** The generated model writes the relation after every note
  (`org.audiveris.proxymusic.Metronome` declares `metronomeArrows`, `metronomeNote`, `metronomeRelation` in
  that order), so today it is always true when both exist. It stays, because the producer is a third-party
  model, and without it a release of that model which fixed the order would have its relation moved back.
- **`getNamespaceContext` returns `@Nullable` (`:282-286`).** `StAXPostInitAction.run` calls it and returns
  on `null`. The adapter has no namespaces to report, so `null` is the interface's honest answer.
- **`getProperty` throws `IllegalArgumentException` (`:304-307`).** Nothing calls it (the JAXB bodies hold no
  `getProperty`; `XMLStreamWriterOutput.create` reads `out.getClass()` alone). It stays as it is and does not
  become `unsupported()`, because `XMLStreamWriter` states this exception for a property that the writer does
  not have, and the adapter has none.
- **The ten `throw unsupported()` at `:309-357`.** No caller reaches them (Confirmation 1's evidence, and
  `JAXB_FRAGMENT` at `:121` for the document calls). The interface forces each method to exist, and findings
  2, Decision 1, settled that each throws.
- **Both branches of `qualify` (`:236-242`).** Its values come from JAXB's namespace table, which nothing
  here constrains.
- **`characters` returns on empty text (`:428-430`).** `XMLStreamWriterOutput.text` sends the value on
  whatever its length, so JAXB makes the call for an empty value, and the return is what writes such an
  element as `<a/>`. Whether a builder writes an empty value is row 16c's to answer.
- **`depth > 0` in `recordChildOfCurrentElement` (`:461`).** The root element has no parent.
- **`atStart` (`:380`, `:467-470`).** It is a state of the formatter, "nothing written yet", not a mode a
  caller selects. Ruled out: `marshalToString` writing the declaration without its line separator (`:111`) so
  that the formatter always writes one first. The formatter's first output would then be right only after a
  line that another method wrote, and findings 2 confirmed that the declaration stays in `marshalToString`.
- **`List<Boolean> hasChildElements` (`:378`).** Each entry is a fact about one open element, not a mode.
- **The pass-through of `record` at depth 0 (`:557-559`, `:572-573`).** It carries the attributes of
  `<metronome>` itself, which arrive after its start has gone downstream. Under Decision 2 B it goes with
  `attribute`.
- **The catch of `RuntimeException` in `marshal` (`:94-100`).** The producer is the JAXB runtime (`:95-98`),
  and `SongFileWriter.musicXml` relies on one exception type (`SongFileWriter.java:86-88`).
- **`MusicXmlBinding`, unchanged.** It has no `@Nullable`. Its one guard, the catch of `JAXBException` in the
  static initializer (`MusicXmlBinding.java:37-41`), stays because `JAXBContext.newInstance` declares it.
  "Never shared between calls" is carried already: `newMarshaller` and `newUnmarshaller` each return a new
  instance (`MusicXmlBinding.java:46-52`), and the context has no accessor.
- **`BufferedCall` and `Child` (`:486-491`), and `OUTPUT_FACTORY` (`:73`), unchanged.**
