/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.io.musicxml;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.XMLStreamWriter;
import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;

import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.ValidationEvent;
import org.audiveris.proxymusic.ScorePartwise;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import songscribe.io.DamagedDocumentException;
import songscribe.io.SafeXmlParser;

/**
 * Converts between a {@link ScorePartwise} object graph and MusicXML
 * text. Everything above it works on objects; everything below it is XML.
 *
 * <p>ProxyMusic's own {@code Marshalling} helper is not used: it writes a {@code DOCTYPE} and
 * comments, and the reader's provenance gate and the corpus fixtures assume files without them.
 */
public final class MusicXmlSerializer {

    private static final String LINE_SEPARATOR = "\n";

    /** The encoding of every file this class writes; the declaration names it, and the bytes use it. */
    private static final Charset CHARSET = StandardCharsets.UTF_8;

    private static final String XML_DECLARATION = "<?xml version=\"1.0\" encoding=\"" + CHARSET.name() + "\"?>";

    private static final XMLOutputFactory OUTPUT_FACTORY = XMLOutputFactory.newInstance();

    private MusicXmlSerializer() {}

    /**
     * Called ahead of time because saving runs on the event dispatch thread, where the first
     * save would otherwise build the binding model.
     */
    public static void warmUp() {
        marshal(new ScorePartwise());
    }

    /**
     * The bytes of the file, in {@link #CHARSET}.
     *
     * @throws IllegalStateException when the graph cannot be marshalled
     */
    public static byte[] marshal(ScorePartwise score) {
        try {
            return marshalToString(score).getBytes(CHARSET);
        } catch (JAXBException | XMLStreamException | RuntimeException e) {
            // Unchecked failures are caught alongside the declared ones because JAXB
            // does not confine itself to JAXBException — a graph it cannot serialize
            // surfaces as a ClassCastException from deep inside the runtime. Both are
            // the same event to a caller: nothing was produced, and this is why.
            throw new IllegalStateException("Failed to marshal the MusicXML document", e);
        }
    }

    private static String marshalToString(ScorePartwise score) throws JAXBException, XMLStreamException {
        var buffer = new StringWriter();

        // The declaration is ours, not JAXB's: JAXB_FRAGMENT suppresses the one it
        // would write, which is the only way to control its exact text.
        buffer.write(XML_DECLARATION);
        buffer.write(LINE_SEPARATOR);

        var streamWriter = OUTPUT_FACTORY.createXMLStreamWriter(buffer);

        // The marshaller writes into the namespace-free adapter, which feeds the reorderer,
        // which replays into the formatter, which writes the text.
        var formatter = new IndentingWriter(streamWriter);
        var reorderer = new MetronomeReorderingWriter(formatter);

        var marshaller = MusicXmlBinding.newMarshaller();
        marshaller.setProperty(Marshaller.JAXB_FRAGMENT, true);
        marshaller.marshal(score, new NamespaceFreeWriter(reorderer));

        // Closes the document's last element, which the JDK writer holds open while
        // it is still undecided between `/>` and `</name>`.
        streamWriter.writeEndDocument();
        streamWriter.flush();

        buffer.write(LINE_SEPARATOR);
        return buffer.toString();
    }

    private record Attribute(String localName, String value) {}

    /** The start of an element together with all of its attributes. */
    private record StartTag(String localName, List<Attribute> attributes) {

        StartTag {
            attributes = List.copyOf(attributes);
        }

        StartTag(String localName) {
            this(localName, List.of());
        }

        StartTag withAttribute(Attribute attribute) {
            var extended = new ArrayList<>(attributes);
            extended.add(attribute);
            return new StartTag(localName, extended);
        }
    }

    /** The calls that carry a MusicXML document's content, with no namespace in any of them. */
    private interface ElementStream {

        void startElement(StartTag tag) throws XMLStreamException;

        void characters(String text) throws XMLStreamException;

        void endElement() throws XMLStreamException;
    }

    /**
     * What the marshaller writes into. It drops every namespace declaration, because JAXB hoists
     * an unused {@code xlink} declaration onto the root, which no file this project writes
     * carries. It accepts only the calls that JAXB makes while it marshals a fragment and throws
     * on every other, so no call reaches an {@link ElementStream} in a form that it does not
     * handle. It holds each start tag back until the first call that follows its attributes.
     */
    private static final class NamespaceFreeWriter implements XMLStreamWriter {

        private final ElementStream stream;

        @Nullable
        private StartTag heldStart = null;

        NamespaceFreeWriter(ElementStream stream) {
            this.stream = stream;
        }

        @Override
        public void writeStartElement(String prefix, String localName, String namespaceURI)
            throws XMLStreamException {
            releaseStart();
            heldStart = new StartTag(localName);
        }

        @Override
        public void writeEndElement() throws XMLStreamException {
            releaseStart();
            stream.endElement();
        }

        @Override
        public void writeAttribute(String localName, String value) {
            addAttribute(new Attribute(localName, value));
        }

        @Override
        public void writeAttribute(String prefix, String namespaceURI, String localName, String value) {
            addAttribute(new Attribute(qualify(prefix, namespaceURI, localName), value));
        }

        /**
         * {@code xml:} needs no declaration and is the only legal spelling of
         * {@code xml:lang}; a bare {@code lang} fails schema validation.
         */
        private static String qualify(String prefix, String namespaceURI, String localName) {
            if (XMLConstants.XML_NS_URI.equals(namespaceURI)) {
                return XMLConstants.XML_NS_PREFIX + ':' + localName;
            }

            if (XMLConstants.XML_NS_PREFIX.equals(prefix)) {
                return prefix + ':' + localName;
            }

            return localName;
        }

        @Override
        public void writeCharacters(String text) throws XMLStreamException {
            releaseStart();
            stream.characters(text);
        }

        @Override
        public void writeCharacters(char[] text, int start, int len) throws XMLStreamException {
            writeCharacters(new String(text, start, len));
        }

        @Override
        public void writeNamespace(String prefix, String namespaceURI) {
            // Dropped: this is what the class exists to do.
        }

        /** JAXB tolerates {@code null} here, and the stream has no namespaces to report. */
        @Override
        public @Nullable NamespaceContext getNamespaceContext() {
            return null;
        }

        @Override
        public Object getProperty(String name) {
            throw new IllegalArgumentException("The MusicXML writer has no property " + name);
        }

        @Override
        public void writeStartElement(String localName) {
            throw unsupported();
        }

        @Override
        public void writeStartElement(String namespaceURI, String localName) {
            throw unsupported();
        }

        @Override
        public void writeEmptyElement(String namespaceURI, String localName) {
            throw unsupported();
        }

        @Override
        public void writeEmptyElement(String prefix, String localName, String namespaceURI) {
            throw unsupported();
        }

        @Override
        public void writeEmptyElement(String localName) {
            throw unsupported();
        }

        @Override
        public void writeAttribute(String namespaceURI, String localName, String value) {
            throw unsupported();
        }

        @Override
        public void writeDefaultNamespace(String namespaceURI) {
            throw unsupported();
        }

        @Override
        public void setPrefix(String prefix, String uri) {
            throw unsupported();
        }

        @Override
        public void setDefaultNamespace(String uri) {
            throw unsupported();
        }

        @Override
        public void setNamespaceContext(NamespaceContext context) {
            throw unsupported();
        }

        @Override
        public String getPrefix(String uri) {
            throw unsupported();
        }

        @Override
        public void flush() {
            throw unsupported();
        }

        @Override
        public void close() {
            throw unsupported();
        }

        @Override
        public void writeStartDocument() {
            throw unsupported();
        }

        @Override
        public void writeStartDocument(String version) {
            throw unsupported();
        }

        @Override
        public void writeStartDocument(String encoding, String version) {
            throw unsupported();
        }

        @Override
        public void writeEndDocument() {
            throw unsupported();
        }

        @Override
        public void writeComment(String data) {
            throw unsupported();
        }

        @Override
        public void writeProcessingInstruction(String target) {
            throw unsupported();
        }

        @Override
        public void writeProcessingInstruction(String target, String data) {
            throw unsupported();
        }

        @Override
        public void writeCData(String data) {
            throw unsupported();
        }

        @Override
        public void writeDTD(String dtd) {
            throw unsupported();
        }

        @Override
        public void writeEntityRef(String name) {
            throw unsupported();
        }

        private void addAttribute(Attribute attribute) {
            var start = heldStart;

            if (start == null) {
                throw new IllegalStateException("An attribute arrived with no start tag open");
            }

            heldStart = start.withAttribute(attribute);
        }

        private void releaseStart() throws XMLStreamException {
            var start = heldStart;

            if (start == null) {
                return;
            }

            heldStart = null;
            stream.startElement(start);
        }

        private static UnsupportedOperationException unsupported() {
            return new UnsupportedOperationException("The MusicXML writer takes no call of this kind");
        }
    }

    /** Supplies all of the document's whitespace. */
    private static final class IndentingWriter implements ElementStream {

        /** Matches the two-space indentation of every existing file. */
        private static final String INDENT = "  ";

        private final XMLStreamWriter writer;

        @Nullable
        private StartTag pendingElement = null;

        private final List<Boolean> hasChildElements = new ArrayList<>();

        private boolean atStart = true;

        IndentingWriter(XMLStreamWriter writer) {
            this.writer = writer;
        }

        @Override
        public void startElement(StartTag tag) throws XMLStreamException {
            openPendingElement();
            pendingElement = tag;
        }

        @Override
        public void endElement() throws XMLStreamException {
            var pending = pendingElement;

            if (pending != null) {
                // Nothing was written into it, so it collapses to <foo/>.
                indentTo(hasChildElements.size());
                recordChildOfCurrentElement();
                writer.writeEmptyElement(pending.localName());
                writeAttributes(pending);
                pendingElement = null;
                return;
            }

            var hadChildElements = hasChildElements.removeLast();

            if (hadChildElements) {
                indentTo(hasChildElements.size());
            }

            writer.writeEndElement();
        }

        @Override
        public void characters(String text) throws XMLStreamException {
            if (text.isEmpty()) {
                return;
            }

            openPendingElement();
            writer.writeCharacters(text);
        }

        private void openPendingElement() throws XMLStreamException {
            var pending = pendingElement;

            if (pending == null) {
                return;
            }

            indentTo(hasChildElements.size());
            recordChildOfCurrentElement();
            writer.writeStartElement(pending.localName());
            writeAttributes(pending);
            pendingElement = null;
            hasChildElements.add(false);
        }

        private void writeAttributes(StartTag tag) throws XMLStreamException {
            for (var attribute : tag.attributes()) {
                writer.writeAttribute(attribute.localName(), attribute.value());
            }
        }

        private void recordChildOfCurrentElement() {
            if (!hasChildElements.isEmpty()) {
                hasChildElements.set(hasChildElements.size() - 1, true);
            }
        }

        private void indentTo(int level) throws XMLStreamException {
            if (atStart) {
                atStart = false;
                return;
            }

            writer.writeCharacters(LINE_SEPARATOR);
            writer.writeCharacters(INDENT.repeat(level));
        }
    }

    /**
     * Restores the schema order of {@code <metronome>}: the generated model marshals
     * {@code metronome-relation} after every {@code metronome-note}, which the schema rejects.
     * The relation is moved before the <em>last</em> note, the boundary for every modulation
     * this program writes ({@code DirectionBuilder} emits one note on each side); with several
     * notes per side no boundary is recorded and none is invented.
     */
    private static final class MetronomeReorderingWriter implements ElementStream {

        @FunctionalInterface
        private interface BufferedCall {
            void replay(ElementStream stream) throws XMLStreamException;
        }

        private record Child(String name, List<BufferedCall> calls) {}

        /** The children of one open {@code <metronome>}, recorded rather than written. */
        private static final class Recording {

            private final List<Child> children = new ArrayList<>();

            /** How many elements are open inside the current child; 0 between children. */
            private int depth = 0;

            boolean isInsideChild() {
                return depth > 0;
            }

            void open(StartTag tag) {
                if (depth == 0) {
                    children.add(new Child(tag.localName(), new ArrayList<>()));
                }

                depth++;
                add(stream -> stream.startElement(tag));
            }

            void add(BufferedCall call) {
                children.getLast().calls().add(call);
            }

            void close() {
                add(ElementStream::endElement);
                depth--;
            }

            List<BufferedCall> orderedCalls() {
                var relationIndex = indexOfChild(MusicXmlTags.METRONOME_RELATION);
                var lastNoteIndex = lastIndexOfChild(MusicXmlTags.METRONOME_NOTE);
                var reordered = new ArrayList<>(children);

                if (relationIndex != null && lastNoteIndex != null && relationIndex > lastNoteIndex) {
                    reordered.add(lastNoteIndex, reordered.remove((int) relationIndex));
                }

                return reordered.stream().flatMap(child -> child.calls().stream()).toList();
            }

            private @Nullable Integer indexOfChild(String name) {
                for (var i = 0; i < children.size(); i++) {
                    if (children.get(i).name().equals(name)) {
                        return i;
                    }
                }

                return null;
            }

            private @Nullable Integer lastIndexOfChild(String name) {
                for (var i = children.size() - 1; i >= 0; i--) {
                    if (children.get(i).name().equals(name)) {
                        return i;
                    }
                }

                return null;
            }
        }

        private final ElementStream downstream;

        /** {@code null} when no {@code <metronome>} is open. */
        @Nullable
        private Recording recording = null;

        MetronomeReorderingWriter(ElementStream downstream) {
            this.downstream = downstream;
        }

        @Override
        public void startElement(StartTag tag) throws XMLStreamException {
            var current = recording;

            if (current == null) {
                downstream.startElement(tag);

                if (MusicXmlTags.METRONOME.equals(tag.localName())) {
                    // Its own start tag is through; from here to the matching end tag the
                    // children are recorded rather than written.
                    recording = new Recording();
                }

                return;
            }

            current.open(tag);
        }

        @Override
        public void endElement() throws XMLStreamException {
            var current = recording;

            if (current == null) {
                downstream.endElement();
                return;
            }

            if (current.isInsideChild()) {
                current.close();
                return;
            }

            // The </metronome> itself: replay the children in schema order, then close.
            recording = null;

            for (var call : current.orderedCalls()) {
                call.replay(downstream);
            }

            downstream.endElement();
        }

        @Override
        public void characters(String text) throws XMLStreamException {
            var current = recording;

            if (current != null && current.isInsideChild()) {
                current.add(stream -> stream.characters(text));
                return;
            }

            downstream.characters(text);
        }
    }

    private static final Logger LOG = LoggerFactory.getLogger(MusicXmlSerializer.class);

    private static final String ENTITY_EXPANSION_LIMIT_PROPERTY = "jdk.xml.entityExpansionLimit";

    private static final String ENTITY_EXPANSION_LIMIT = "64000";

    /**
     * The rule name that the W3C XML Schema validator puts first in its message for a value that
     * is not on its type's list of words (XML Schema Part 1, appendix C).
     */
    private static final String ENUMERATION_RULE = "cvc-enumeration-valid";

    /** The schema that ProxyMusic's classes are generated from, bundled in its jar. */
    private static final String MUSICXML_SCHEMA = "/META-INF/jaxb/xsd/musicxml.xsd";

    private static final String XML_NAMESPACE_SCHEMA = "xml.xsd";

    private static final String XLINK_SCHEMA = "xlink.xsd";

    /** Compiled once because compiling it takes far longer than reading a song. */
    private static final Schema SCHEMA = newSchema();

    /**
     * Reads nothing outside the document it is given, as {@link SafeXmlParser#newHardenedFactory()}
     * does for SAX.
     */
    private static final XMLInputFactory INPUT_FACTORY = newHardenedInputFactory();

    /**
     * A parsed document, together with the root element name and {@code version} attribute that
     * the object graph cannot report.
     *
     * @param version {@code null} if the document omits the root {@code version} attribute
     */
    public record ParsedDocument(ScorePartwise score, String rootElement, @Nullable String version) {}

    /**
     * Takes an {@link InputSource} so that {@code MusicXmlReader}'s two {@code read} overloads
     * share one parse path.
     */
    public static ParsedDocument unmarshal(InputSource source) throws IOException, DamagedDocumentException {
        try {
            var streamReader = INPUT_FACTORY.createXMLStreamReader(streamSourceFor(source));

            try {
                return unmarshal(streamReader);
            } finally {
                // Frees the parser's own buffers. Per the StAX contract this does not
                // touch the underlying stream, which belongs to whoever opened it.
                closeQuietly(streamReader);
            }
        } catch (JAXBException | XMLStreamException e) {
            throw new DamagedDocumentException(parseFailureMessage(null, e), e);
        }
    }

    private static ParsedDocument unmarshal(XMLStreamReader streamReader)
        throws JAXBException, DamagedDocumentException, XMLStreamException {
        while (streamReader.getEventType() != XMLStreamConstants.START_ELEMENT) {
            if (!streamReader.hasNext()) {
                throw new DamagedDocumentException("The MusicXML document has no root element");
            }

            streamReader.next();
        }

        // Read before unmarshalling, while the reader is still on the root tag.
        var rootElement = streamReader.getLocalName();
        var version = streamReader.getAttributeValue(null, MusicXmlTags.ATTR_VERSION);

        var unmarshaller = MusicXmlBinding.newUnmarshaller();

        unmarshaller.setSchema(SCHEMA);

        // Where the reader stood when a value was rejected. JAXB's own message names
        // the value but not the element it came from ("Not a number: xyz"), and the
        // load path's diagnostics are worth more than that.
        var location = new String[1];

        // JAXB swallows a value it cannot convert and leaves the field at its default, so
        // a non-numeric <octave> would load as a valid song. It also stores null, with no
        // event of its own, for a word that is not on its schema list, so a misspelled
        // <bar-style> would load as a song with no barline there. Only the schema
        // validator reports that word.
        //
        // Every other validation event stays tolerated, chiefly an element the schema does
        // not allow in its place: files from older versions of this program are not known
        // to be schema-valid, and refusing one over a construct this program ignores is
        // worse than ignoring it.
        unmarshaller.setEventHandler(event -> {
            if (!refuses(event)) {
                return true;
            }

            location[0] = describeLocation(streamReader);
            return false;
        });

        try {
            var score = unmarshaller.unmarshal(streamReader, ScorePartwise.class).getValue();
            return new ParsedDocument(score, rootElement, version);
        } catch (JAXBException e) {
            // JAXB wraps the real parse error — an XMLStreamException carrying the
            // line and column — in its linked exception. Dropping it would turn
            // every load-path diagnostic into "unmarshal failed".
            var cause = causeOf(e);
            throw new DamagedDocumentException(parseFailureMessage(location[0], cause), cause);
        } catch (NumberFormatException e) {
            // Not every conversion reaches the event handler: a malformed decimal goes
            // straight to BigDecimal's constructor and leaves the unmarshaller
            // unwrapped, which would escape read()'s declared exceptions entirely.
            throw new DamagedDocumentException(parseFailureMessage(describeLocation(streamReader), e), e);
        }
    }

    /**
     * A number that would silently become a default, or a listed word that would silently
     * become absent.
     */
    private static boolean refuses(ValidationEvent event) {
        if (event.getLinkedException() instanceof NumberFormatException) {
            return true;
        }

        var message = event.getMessage();
        return message != null && message.startsWith(ENUMERATION_RULE);
    }

    /**
     * Never throws: it runs in a {@code finally}, where a throw would replace the parse
     * diagnostic.
     */
    private static void closeQuietly(XMLStreamReader streamReader) {
        try {
            streamReader.close();
        } catch (XMLStreamException e) {
            LOG.warn("Failed to close the MusicXML stream reader", e);
        }
    }

    private static String parseFailureMessage(@Nullable String location, @Nullable Throwable cause) {
        var message = new StringBuilder("Failed to parse the MusicXML document");

        if (location != null && !location.isEmpty()) {
            message.append(", at ").append(location);
        }

        var detail = cause == null ? null : cause.getMessage();

        if (detail != null && !detail.isBlank()) {
            message.append(": ").append(detail);
        }

        return message.toString();
    }

    /**
     * Diagnostic only: it changes what a failure says, never what is accepted.
     */
    private static String describeLocation(XMLStreamReader reader) {
        try {
            var eventType = reader.getEventType();

            if (eventType != XMLStreamConstants.START_ELEMENT && eventType != XMLStreamConstants.END_ELEMENT) {
                return "";
            }

            var description = new StringBuilder("<").append(reader.getLocalName()).append('>');

            if (eventType == XMLStreamConstants.START_ELEMENT && reader.getAttributeCount() > 0) {
                var names = new ArrayList<String>();

                for (var i = 0; i < reader.getAttributeCount(); i++) {
                    names.add(reader.getAttributeLocalName(i));
                }

                description.append(" (attributes: ").append(String.join(", ", names)).append(')');
            }

            return description.toString();
        } catch (RuntimeException e) {
            // The reader is in no position to describe; an unlocated message still reports
            // the failure, which matters more than where it happened.
            return "";
        }
    }

    /**
     * The StAX equivalent of {@link SafeXmlParser#newHardenedFactory()}: a {@code DOCTYPE} is
     * read but nothing it names is fetched. Rejecting it would report a foreign export as
     * damaged.
     */
    private static XMLInputFactory newHardenedInputFactory() {
        var factory = XMLInputFactory.newInstance();

        try {
            // Read the declaration rather than skip it. Skipping leaves the entities it
            // declares undeclared, so a document referring to one fails as malformed
            // instead of behaving the way the SAX path behaves — an internal entity is
            // expanded, an external one is dropped and leaves its element empty.
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, true);
            // Declare it, never fetch it. This is what empties an external entity's
            // element rather than filling it with whatever the reference points at.
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            factory.setProperty(XMLInputFactory.IS_VALIDATING, false);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("XML parser refused the security settings", e);
        }

        // Caps entity expansion, which bounds the one thing a tolerated DOCTYPE can still
        // do: declare a shortcut referring to ten more, nested deeply enough to expand a
        // small file into gigabytes. Asked for explicitly rather than left to the runtime's
        // default, but not required — StAX has no standard name for it, so an
        // implementation that does not recognize this one still parses, under whatever
        // default it applies.
        try {
            factory.setProperty(ENTITY_EXPANSION_LIMIT_PROPERTY, ENTITY_EXPANSION_LIMIT);
        } catch (IllegalArgumentException e) {
            // Not recognized here; the runtime's own cap is what bounds expansion.
        }

        // Every external reference resolves to nothing at all: the declaration is read,
        // and whatever it names is never opened.
        //
        // Deliberately not ACCESS_EXTERNAL_DTD="": with DTD support on, an emptied
        // protocol allow-list makes an external declaration a fatal parse error, which
        // would report a foreign export — they all carry a DOCTYPE naming musicxml.org —
        // as damaged rather than as foreign. Returning nothing refuses the fetch just as
        // completely without failing the parse.
        //
        // An empty stream, not an empty Reader. XMLResolver is specified to return an
        // InputStream, XMLStreamReader or Source; anything else is discarded silently and
        // the parser then resolves the system id ITSELF — which means a real HTTP request
        // to whatever the document names, from whatever machine opened the file. A Reader
        // here fetches http://www.musicxml.org/dtds/partwise.dtd for any export carrying
        // the standard MusicXML DOCTYPE. The visible symptom is a parse failure reading
        // "The markup declarations contained or pointed to by the document type declaration
        // must be well-formed" — that message means content came back, so treat it as
        // evidence of a fetch, not as a malformed fixture.
        factory.setXMLResolver(
            (publicID, systemID, baseURI, namespace) -> new ByteArrayInputStream(new byte[0]));

        return factory;
    }

    private static Schema newSchema() {
        var factory = SchemaFactory.newDefaultInstance();

        try {
            // Nothing a schema document names is fetched: every document is listed below.
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");

            // The jar's musicxml.xsd imports xml.xsd and xlink.xsd from beside itself, and
            // the jar does not hold them. The factory skips the import of a namespace that
            // an earlier source already defines, so these two must come first.
            return factory.newSchema(new Source[] {
                schemaSource(MusicXmlSerializer.class, XML_NAMESPACE_SCHEMA),
                schemaSource(MusicXmlSerializer.class, XLINK_SCHEMA),
                schemaSource(ScorePartwise.class, MUSICXML_SCHEMA)
            });
        } catch (SAXException e) {
            throw new IllegalStateException("Failed to compile the MusicXML schema", e);
        }
    }

    private static Source schemaSource(Class<?> owner, String resource) {
        var url = owner.getResource(resource);

        if (url == null) {
            throw new IllegalStateException("Missing schema resource " + resource);
        }

        return new StreamSource(url.toExternalForm());
    }

    /**
     * A stream the caller supplied belongs to the caller: this class never closes it.
     */
    private static StreamSource streamSourceFor(InputSource source) throws IOException {
        var characterStream = source.getCharacterStream();
        var byteStream = source.getByteStream();
        var systemId = source.getSystemId();

        StreamSource streamSource;

        if (characterStream != null) {
            streamSource = new StreamSource(characterStream);
        } else if (byteStream != null) {
            streamSource = new StreamSource(byteStream);
        } else if (systemId != null) {
            streamSource = new StreamSource(systemId);
        } else {
            throw new IOException("MusicXML input source carries no stream and no system id");
        }

        if (systemId != null) {
            streamSource.setSystemId(systemId);
        }

        return streamSource;
    }

    private static Exception causeOf(JAXBException e) {
        var linked = e.getLinkedException();

        if (linked instanceof Exception exception) {
            return exception;
        }

        return e;
    }
}
