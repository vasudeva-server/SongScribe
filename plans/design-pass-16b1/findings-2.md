# Findings 2 — class design of the write side of `MusicXmlSerializer`

All line numbers are in `src/main/java/songscribe/io/musicxml/MusicXmlSerializer.java` unless a path is given.

## Decisions

### 1. Where does the namespace-free form of the calls live, and how do the two filters share it?

JAXB writes through the three-argument, namespaced forms of `XMLStreamWriter`. Each filter reduces them to
the local-name forms by hand, and the reductions are the same lines in both: `writeStartElement` with two
and three arguments (`:387-399` and `:599-611`), `writeEmptyElement` with two and three arguments
(`:407-419` and `:621-633`), and `writeCharacters(char[], int, int)` (`:499-502` and `:697-700`).
`IndentingWriter` also holds a second concept, which its Javadoc names beside the first (`:336-340`): it
drops every namespace declaration (`:360-378`) and spells an attribute's name without a namespace
(`qualify`, `:477-487`). That has nothing to do with whitespace.

The only writer into `IndentingWriter` is `MetronomeReorderingWriter` (`:319-320`), and its bodies
(`:574-700`) reach the formatter only through `writeStartElement(String)`, `writeEndElement()`, the three
`writeAttribute` forms, `writeCharacters(String)`, and the calls it does not override. So in
`IndentingWriter` the two- and three-argument `writeStartElement`, all three `writeEmptyElement` forms and
`writeCharacters(char[], int, int)` are reached by no caller today.

- **A. One private abstract base, nested in `MusicXmlSerializer`, that both filters extend.** It extends
  `StreamWriterDelegate` and owns the namespace-free form: it drops the four namespace calls, sends each
  namespaced `writeStartElement` and `writeEmptyElement` to the local-name form, sends
  `writeCharacters(char[], int, int)` to `writeCharacters(String)`, and sends the three- and four-argument
  `writeAttribute` to `writeAttribute(String, String)` with the name that `qualify` gives. Each filter then
  overrides only `writeStartElement(String)`, `writeEmptyElement(String)`, `writeEndElement()`,
  `writeAttribute(String, String)` and `writeCharacters(String)`. `IndentingWriter` holds whitespace only.
  The reorderer's three `writeAttribute` overrides (`:660-688`) become one. Pro: each reduction is written
  once; each filter is one concept; each filter stays correct for every form, whatever feeds it. Con: no
  real downside found. The second filter in the chain receives calls that the first already reduced, so
  the base's reductions do nothing there.
- **B. A third filter at the head of the chain that reduces the calls, with the reorderer and the
  formatter overriding only the local-name forms.** Pro: the reduction is its own type and runs once. Con:
  the reorderer and the formatter are still `XMLStreamWriter`s through `StreamWriterDelegate`, so a
  namespaced `writeStartElement` that reaches one of them passes straight to its parent and skips the
  recording (`:591-596`) or the pending element (`:382-384`). They are correct only behind the head filter,
  and only `marshalToString` (`:319-320`) keeps that order.
- **C. A narrow internal interface (start element, end element, attribute, characters) for the reorderer
  and the formatter, with one adapter that implements `XMLStreamWriter` for JAXB.** Pro: a filter cannot
  receive a form it does not handle. Con: the adapter must still answer `getNamespaceContext`, `getPrefix`
  and `setNamespaceContext` for the JAXB runtime, which `StreamWriterDelegate` answers from the JDK writer;
  the JDK writer would then be held by the adapter at the head and by the formatter at the tail of one
  chain.

I lean to A, because it is the only one that leaves each filter correct on its own and has no con I could
verify. I am not certain that no form of B or C is better, so this is a decision.

**Decision:** C, restated by the advisor; A and B are rejected. C's con does not hold: JAXB asks the writer only
for `getNamespaceContext()` and tolerates null (`StAXPostInitAction.run`), and `XMLStreamWriterOutput` never
calls `getPrefix` or `setNamespaceContext`, so the adapter holds no JDK writer. A's pro "correct for every form"
is false: `writeCData`, `writeComment`, `writeEntityRef` and `writeProcessingInstruction` pass straight through
`StreamWriterDelegate` and skip the pending element and the recording. The structure:

- A private nested interface for the missing concept, the namespace-free element stream: start element,
  attribute, characters, end element.
- One private nested adapter implements `XMLStreamWriter` for JAXB. It drops the namespace calls, applies
  `qualify`, reduces the forms that `XMLStreamWriterOutput` calls (three-argument start, two- and
  four-argument attribute, both `writeCharacters`, end), and throws on every other content form.
- `MetronomeReorderingWriter` and `IndentingWriter` implement the interface. Only the formatter holds the
  JDK `XMLStreamWriter`. `BufferedCall.replay` takes the interface. `marshalToString` calls `writeEndDocument`
  and `flush` on the JDK writer.
- The empty-element form disappears, so the reorderer's `writeEmptyElement` (`:614-619`) and the formatter's
  empty-element collapse are deleted, with the "reorderer must feed formatter" invariant. The duplicate
  `writeEmptyElement(String)` at `:402-405` and `:614-619` goes with them.
- Also deleted, as unreachable: the six formatter overrides of this decision, the formatter's three-argument
  `writeAttribute` (`:454-461`), and the reorderer's `:599-602`, `:613-633`, `:667-676`.

## Confirmations

**Decision:** Confirmed as written, except as follows. `MetronomeReorderingWriter.formatter` is superseded:
under Decision 1 the reorderer does not extend `StreamWriterDelegate`, so it keeps one downstream field and
there is no `getParent()`. "The filters stay private nested classes" stays, and its reason becomes "each has one
use site (`:319-320`)", because the collapse reason disappears. The owners list loses the chain-order item and
gains the adapter as owner of "only these forms arrive". `IndentingWriter` was two concepts (namespace removal
and whitespace); Decision 1 splits them.

### The holder of the JAXB binding is `MusicXmlBinding`

A package-private final class `songscribe.io.musicxml.MusicXmlBinding` with a private constructor. It holds
the `JAXBContext` for `ScorePartwise` as a private static final field, built in its static initializer with
the failure of `:86-92`. It has two static methods, `newMarshaller()` and `newUnmarshaller()`, each of which
returns a new, unconfigured instance and declares `JAXBException`. The context itself has no accessor.
`marshalToString` (`:322`) and the private `unmarshal` (`:190`) call them, and `CONTEXT` (`:80-92`) is
deleted from `MusicXmlSerializer`. The one-line change at `:190` is the only edit 16b1 makes to the read
side's code.

Evidence: findings 1, Decision 2. `ide_search_text` for the regex
`JAXBContext|XMLOutputFactory|StreamWriterDelegate|XMLStreamWriter` in `*.java`, context `code`, answered 15
matches, all in `MusicXmlSerializer.java`: no other class, and no test, builds or names a `JAXBContext`.

Ruled out: a holder that hands out a marshaller already set to `JAXB_FRAGMENT` and the encoding
(`:323-324`). Those two settings exist because the write side writes its own declaration (`:310-313`), so
they are the write side's rule about the text of a file, and a change to that rule would then edit the type
that the read side also depends on.

### 16b1 does not move either side out of `MusicXmlSerializer`; it makes each side one contiguous block

The write side keeps the name `MusicXmlSerializer`, and 16b2 lifts the read side out into its own type.
16b1 orders the file so that the cut is one line:

- **Write side, first:** `INDENT`, `LINE_SEPARATOR`, `XML_DECLARATION`, `ENCODING` (`:67-74`),
  `OUTPUT_FACTORY` (`:116`), the constructor, `warmUp` (`:124`), `marshal` (`:132`), `marshalToString`
  (`:307`), the base of Decision 1, `IndentingWriter` (`:341`) and `MetronomeReorderingWriter` (`:552`).
- **Read side, after it, unchanged except for `:190`:** `LOG` (`:65`, read only by `closeQuietly`, `:256`),
  `ENTITY_EXPANSION_LIMIT_PROPERTY`, `ENTITY_EXPANSION_LIMIT` (`:76-78`), `ENUMERATION_RULE`, the three
  schema names, `SCHEMA` (`:98-108`), `INPUT_FACTORY` (`:114`), `ParsedDocument` (`:154`), both `unmarshal`
  (`:160`, `:176`), `refuses`, `closeQuietly`, `parseFailureMessage`, `describeLocation` (`:239-305`),
  `newHardenedInputFactory`, `newSchema`, `schemaSource`, `streamSourceFor`, `causeOf` (`:751-870`).

No member belongs to both sides once `CONTEXT` is in `MusicXmlBinding`; `MusicXmlTags` is the only other
type both use (`:188`, `:581`, `:714-715`).

Ruled out: moving the write side to a new type in 16b1. `warmUp` (`:124-126`) is the only thing that loads
`MusicXmlSerializer` at startup (`SongScribe.java:128`), and that load compiles `SCHEMA` (`:108`). A
write-side type with its own `warmUp` would no longer load the class that holds `SCHEMA`, so the schema
would be compiled by the first file the user opens, unless 16b1 also added a read-side warm-up. Findings 1,
Decision 3, gives that warm-up to 16b2 and requires the compile to stay at startup.

### `IndentingWriter` and `MetronomeReorderingWriter` stay private nested classes

Each is used at one site, `marshalToString` (`:319-320`). `PendingAttribute`, `BufferedCall` and `Child`
stay nested in their filters; each is used only there (`:451`, `:522`; `:596`, `:702`; `:592`, `:713`).

Ruled out: package-private top-level classes. The reorderer writes an empty element as a start and an end
(`:614-619`) and depends on the formatter behind it to collapse that to `<foo/>` (`:423-433`). As a
top-level class any of the package's classes could put it in front of a plain `XMLStreamWriter`, which
would write `<foo></foo>`.

### `MetronomeReorderingWriter.formatter` duplicates the delegate's parent and is deleted

The constructor passes the same writer to `super` and to the field (`:569-572`). `StreamWriterDelegate`
already holds it and returns it from `getParent()` (`jet_brains_find_symbol` on `StreamWriterDelegate` with
`search_deps: true`, `depth: 1`, lists `writer`, `getParent` and `setParent`; nothing in the project calls
`setParent`, by the `ide_search_text` query above, which shows the type named only at `:46`, `:341` and
`:552`). The replay at `:653-655` writes to `getParent()`.

### No write-side member is dead beyond those of Decision 1

`ide_find_references` on `songscribe.io.musicxml.MusicXmlSerializer`, scope `project_files`, answered these
uses of the write side: `marshal` from `MusicXmlWriter.java:42` and from the test helper
`MusicXmlRoundTripSupport.java:362`; `warmUp` from `SongScribe.java:128`. `marshalToString` is called at
`:136`, and each private member of the two filters is called inside its filter. The members of
`IndentingWriter` that nothing reaches are the six overrides named in Decision 1, and that decision settles
them.

### What stays

- **Nothing is abstracted over the output format.** There is one chain, one indentation and one line
  separator, and no caller chooses among them. `marshalToString` builds the chain directly (`:315-320`),
  with no factory, no list of filters and no interface of the project's own between them.
- **`BufferedCall` stays a functional interface of its own.** `java.util.function.Consumer` cannot declare
  the `XMLStreamException` that `replay` throws (`:556`).
- **`marshal` and `marshalToString` stay two methods.** `marshalToString` builds the text; `marshal` turns
  every failure into one `IllegalStateException` and writes `pw` only afterward (`:135-145`).
- **The XML declaration and the final line separator stay in `marshalToString` (`:312-313`, `:332`), not in
  `IndentingWriter`.** The marshaller runs as a fragment and makes no document-start call that a filter
  could turn into the declaration (`:310-311`, `:323`).

### Owners of the invariants that no type carries today

Step 3 decides the form of each.

- **`MusicXmlSerializer`, write side:** the exact text of a file apart from its element whitespace (the
  declaration, the encoding it names, the final line separator), and that `pw` is untouched when
  marshalling fails (`:128-131`).
- **`marshalToString`:** the order of the chain. The reorderer must feed the formatter (`:317-320`,
  `:614-619`).
- **`IndentingWriter`:** that `depth` equals the size of `hasChildElements` (`:435-437`, `:516-517`), and
  that `pendingAttributes` holds something only while `pendingElement` is not null (`:383-384`, `:430-431`,
  `:446-451`).
- **`MetronomeReorderingWriter`:** that `depth` means something only while `children` is not null
  (`:563-567`, `:584-585`, `:651`), and the schema order of a `<metronome>`'s children (`orderedCalls`,
  `:713-723`).
- **`MusicXmlBinding`:** that a `Marshaller` or an `Unmarshaller` is never shared between calls
  (`:80-83`).
