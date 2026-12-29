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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;

import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.ValidationEvent;
import jakarta.xml.bind.ValidationEventHandler;
import org.audiveris.proxymusic.ScorePartwise;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.io.DamagedDocumentException;
import songscribe.io.HardenedXmlFactories;

/**
 * Parses MusicXML text into a {@link ScorePartwise} object graph, and refuses a document that is
 * not a {@code score-partwise} of a version this program reads, or that a SongScribe this program
 * reads did not write.
 *
 * <p>{@code parse} may be called from any thread, and from several at once: the startup warm-up
 * and an open can overlap. Each call makes its own stream reader factory and its own
 * unmarshaller, so a change that caches or shares either one between calls breaks this.
 */
final class MusicXmlParser {

    private static final Logger LOG = LoggerFactory.getLogger(MusicXmlParser.class);

    private static final MusicXmlVersion SUPPORTED_VERSION = MusicXmlVersion.parse(MusicXmlTags.VERSION_VALUE);

    /**
     * The rule name that the W3C XML Schema validator puts first in its message for a value that
     * is not on its type's list of words (XML Schema Part 1, appendix C).
     */
    private static final String ENUMERATION_RULE = "cvc-enumeration-valid";

    /** The schema that ProxyMusic's classes are generated from, bundled in its jar. */
    private static final String MUSICXML_SCHEMA = "/META-INF/jaxb/xsd/musicxml.xsd";

    private static final String XML_NAMESPACE_SCHEMA = "xml.xsd";

    private static final String XLINK_SCHEMA = "xlink.xsd";

    /** The children of {@code score-partwise} that the schema places before {@code identification}. */
    private static final Set<String> PRECEDING_IDENTIFICATION =
        Set.of(MusicXmlTags.WORK, MusicXmlTags.MOVEMENT_NUMBER, MusicXmlTags.MOVEMENT_TITLE);

    private static final String WARM_UP_DOCUMENT =
        '<' + MusicXmlTags.SCORE_PARTWISE + ' ' + MusicXmlTags.ATTR_VERSION + "=\"" + MusicXmlTags.VERSION_VALUE + "\">" +
        '<' + MusicXmlTags.IDENTIFICATION + "><" + MusicXmlTags.ENCODING + "><" + MusicXmlTags.SOFTWARE + '>' +
        SoftwareProvenance.SOFTWARE +
        "</" + MusicXmlTags.SOFTWARE + "></" + MusicXmlTags.ENCODING + "></" + MusicXmlTags.IDENTIFICATION + '>' +
        "</" + MusicXmlTags.SCORE_PARTWISE + '>';

    /** Compiled once because compiling it takes far longer than reading a song. */
    private static final Schema SCHEMA = newSchema();

    private MusicXmlParser() {}

    static void warmUp() {
        try {
            parse(WARM_UP_DOCUMENT.getBytes(StandardCharsets.UTF_8));
        } catch (SAXException e) {
            throw new IllegalStateException("The MusicXML warm-up document was refused", e);
        }
    }

    /**
     * Refuses a document that is not SongScribe's own or is damaged, rather than loading part of it.
     * A {@code version} newer than {@link MusicXmlTags#VERSION_VALUE} is accepted. Any departure
     * from the schema that no clause below names is tolerated, because older files of this program
     * are not known to be schema-valid.
     *
     * <p>Who wrote the document is judged from its {@code <software>} once the root and its
     * {@code version} pass, and before anything after {@code <identification>} is read: a document
     * of another program, or of a SongScribe version this program does not read, gets that refusal
     * whatever the rest of it holds.
     *
     * <p>A document with a {@code DOCTYPE} is accepted, and nothing that the {@code DOCTYPE} names
     * is fetched. Another program's export carries a {@code DOCTYPE} naming musicxml.org, and must
     * reach the judgment of who wrote it rather than be refused as damaged.
     *
     * @throws DamagedDocumentException if the document is not well-formed; its entities expand past
     *     the runtime's limit; its root is not
     *     {@code score-partwise}; its {@code version} is missing, unparseable or older than
     *     {@link MusicXmlTags#VERSION_VALUE}; it holds a word off its schema list; or it holds a
     *     number, integer or decimal, in an element or an attribute, that does not parse. The user is
     *     shown one result for all of these.
     * @throws ForeignSoftwareException if another program wrote the document
     * @throws UnsupportedVersionException if a SongScribe version that this program does not read
     *     wrote the document
     * @throws NewerMajorVersionException if a SongScribe of a newer major version than this program
     *     wrote the document
     */
    static ScorePartwise parse(byte[] document)
        throws DamagedDocumentException, ForeignSoftwareException, UnsupportedVersionException,
        NewerMajorVersionException {
        var factory = HardenedXmlFactories.newHardenedStaxFactory();

        try {
            var software = read(factory, document, MusicXmlParser::readSoftware);

            SoftwareProvenance.check(software.orElse(null));

            return read(factory, document, MusicXmlParser::unmarshal);
        } catch (XMLStreamException e) {
            throw new DamagedDocumentException(parseFailureMessage(null, e), e);
        }
    }

    @FunctionalInterface
    private interface StreamRead<T> {
        T read(XMLStreamReader streamReader) throws DamagedDocumentException, XMLStreamException;
    }

    /** Each call reads the document from its first byte, with a reader of its own. */
    private static <T> T read(XMLInputFactory factory, byte[] document, StreamRead<T> streamRead)
        throws DamagedDocumentException, XMLStreamException {
        var streamReader = factory.createXMLStreamReader(new StreamSource(new ByteArrayInputStream(document)));

        try {
            return streamRead.read(streamReader);
        } finally {
            closeQuietly(streamReader);
        }
    }

    /**
     * Reads no further than the end of {@code <identification>}, or the first child of the root that
     * the schema places after it, so that nothing past the header can stop the judgment of who wrote
     * the document.
     *
     * @return the text of the first {@code <software>} of the root's {@code <identification>}
     *     {@code <encoding>}, or empty when there is none
     */
    private static Optional<String> readSoftware(XMLStreamReader streamReader)
        throws DamagedDocumentException, XMLStreamException {
        moveToRoot(streamReader);
        checkFormat(streamReader.getLocalName(), streamReader.getAttributeValue(null, MusicXmlTags.ATTR_VERSION));

        while (nextChild(streamReader)) {
            var name = streamReader.getLocalName();

            if (MusicXmlTags.IDENTIFICATION.equals(name)) {
                return softwareOfIdentification(streamReader);
            }

            if (!PRECEDING_IDENTIFICATION.contains(name)) {
                break;
            }

            skipElement(streamReader);
        }

        return Optional.empty();
    }

    /**
     * @param streamReader at the start of {@code <identification>}; left at its end
     */
    private static Optional<String> softwareOfIdentification(XMLStreamReader streamReader) throws XMLStreamException {
        Optional<String> software = Optional.empty();

        while (nextChild(streamReader)) {
            if (software.isEmpty() && MusicXmlTags.ENCODING.equals(streamReader.getLocalName())) {
                software = softwareOfEncoding(streamReader);
            } else {
                skipElement(streamReader);
            }
        }

        return software;
    }

    /**
     * @param streamReader at the start of {@code <encoding>}; left at its end
     */
    private static Optional<String> softwareOfEncoding(XMLStreamReader streamReader) throws XMLStreamException {
        Optional<String> software = Optional.empty();

        while (nextChild(streamReader)) {
            if (software.isEmpty() && MusicXmlTags.SOFTWARE.equals(streamReader.getLocalName())) {
                software = Optional.of(textOf(streamReader));
            } else {
                skipElement(streamReader);
            }
        }

        return software;
    }

    /**
     * @param streamReader at the start of an element or at the end of one of its children
     * @return {@code true} at the start of its next child, or {@code false} at the element's end
     */
    private static boolean nextChild(XMLStreamReader streamReader) throws XMLStreamException {
        while (true) {
            var event = streamReader.next();

            if (event == XMLStreamConstants.START_ELEMENT) {
                return true;
            }

            if (event == XMLStreamConstants.END_ELEMENT) {
                return false;
            }
        }
    }

    /**
     * @param streamReader at the start of an element; left at its end
     */
    private static void skipElement(XMLStreamReader streamReader) throws XMLStreamException {
        while (nextChild(streamReader)) {
            skipElement(streamReader);
        }
    }

    /**
     * Unlike {@link XMLStreamReader#getElementText()}, keeps the text of nested elements rather than
     * refusing them, so that a departure from the schema here is tolerated as it is elsewhere.
     *
     * @param streamReader at the start of an element; left at its end
     */
    private static String textOf(XMLStreamReader streamReader) throws XMLStreamException {
        var text = new StringBuilder();
        var depth = 1;

        while (depth > 0) {
            switch (streamReader.next()) {
                case XMLStreamConstants.START_ELEMENT -> depth++;
                case XMLStreamConstants.END_ELEMENT -> depth--;
                case XMLStreamConstants.CHARACTERS, XMLStreamConstants.CDATA, XMLStreamConstants.SPACE ->
                    text.append(streamReader.getText());
                default -> {
                }
            }
        }

        return text.toString();
    }

    private static void moveToRoot(XMLStreamReader streamReader) throws XMLStreamException {
        while (streamReader.getEventType() != XMLStreamConstants.START_ELEMENT) {
            streamReader.next();
        }
    }

    private static ScorePartwise unmarshal(XMLStreamReader streamReader)
        throws DamagedDocumentException, XMLStreamException {
        moveToRoot(streamReader);

        var handler = new RefusingHandler(streamReader);
        var unmarshaller = MusicXmlBinding.newUnmarshaller(handler);

        unmarshaller.setSchema(SCHEMA);

        try {
            return unmarshaller.unmarshal(streamReader, ScorePartwise.class).getValue();
        } catch (JAXBException e) {
            // JAXB wraps the real parse error — an XMLStreamException carrying the
            // line and column — in its linked exception. Dropping it would turn
            // every load-path diagnostic into "unmarshal failed".
            var cause = causeOf(e);
            throw new DamagedDocumentException(parseFailureMessage(handler.location(), cause), cause);
        } catch (NumberFormatException e) {
            // Not every conversion reaches the event handler: a malformed decimal goes
            // straight to BigDecimal's constructor and leaves the unmarshaller
            // unwrapped, which would escape parse()'s declared exceptions entirely.
            throw new DamagedDocumentException(parseFailureMessage(describeLocation(streamReader), e), e);
        }
    }

    private static void checkFormat(String rootElement, @Nullable String version) throws DamagedDocumentException {
        if (!MusicXmlTags.SCORE_PARTWISE.equals(rootElement)) {
            throw new DamagedDocumentException("root <" + rootElement + '>');
        }

        if (version == null) {
            throw new DamagedDocumentException("missing version attribute");
        }

        MusicXmlVersion fileVersion;

        try {
            fileVersion = MusicXmlVersion.parse(version);
        } catch (NumberFormatException e) {
            throw new DamagedDocumentException("unparseable version '" + version + '\'');
        }

        if (fileVersion.compareTo(SUPPORTED_VERSION) < 0) {
            throw new DamagedDocumentException(
                "unsupported MusicXML version '" + version +
                "'; requires " + MusicXmlTags.VERSION_VALUE + " or later"
            );
        }
    }

    /**
     * Refuses a value that JAXB would otherwise take silently. JAXB's own message names the value
     * but not the element it came from ("Not a number: xyz"), so the handler keeps where the reader
     * stood.
     *
     * <p>JAXB swallows a value it cannot convert and leaves the field at its default, so a
     * non-numeric {@code <octave>} would load as a valid song. It also stores null, with no event
     * of its own, for a word that is not on its schema list, so a misspelled {@code <accidental>}
     * would load with the accidental silently gone. Only the schema validator reports that word.
     *
     * <p>Every other validation event stays tolerated, chiefly an element the schema does not
     * allow in its place: files from older versions of this program are not known to be
     * schema-valid, and refusing one over a construct this program ignores is worse than
     * ignoring it.
     */
    private static final class RefusingHandler implements ValidationEventHandler {

        private final XMLStreamReader reader;

        private @Nullable String location = null;

        RefusingHandler(XMLStreamReader reader) {
            this.reader = reader;
        }

        @Override
        public boolean handleEvent(ValidationEvent event) {
            if (!refuses(event)) {
                return true;
            }

            location = describeLocation(reader);
            return false;
        }

        /** @return {@code null} if no value was refused, or the reader stood on no tag then */
        @Nullable String location() {
            return location;
        }

        private static boolean refuses(ValidationEvent event) {
            if (event.getLinkedException() instanceof NumberFormatException) {
                return true;
            }

            var message = event.getMessage();
            return message != null && message.startsWith(ENUMERATION_RULE);
        }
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

    private static String parseFailureMessage(@Nullable String location, Throwable cause) {
        var message = new StringBuilder("Failed to parse the MusicXML document");

        if (location != null) {
            message.append(", at ").append(location);
        }

        var detail = cause.getMessage();

        if (detail != null && !detail.isBlank()) {
            message.append(": ").append(detail);
        }

        return message.toString();
    }

    /**
     * Diagnostic only: it changes what a failure says, never what is accepted.
     *
     * @return {@code null} if the reader stands on no tag
     */
    private static @Nullable String describeLocation(XMLStreamReader reader) {
        var eventType = reader.getEventType();

        if (eventType != XMLStreamConstants.START_ELEMENT && eventType != XMLStreamConstants.END_ELEMENT) {
            return null;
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
                schemaSource(MusicXmlParser.class, XML_NAMESPACE_SCHEMA),
                schemaSource(MusicXmlParser.class, XLINK_SCHEMA),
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

    private static Exception causeOf(JAXBException e) {
        var linked = e.getLinkedException();

        if (linked instanceof Exception exception) {
            return exception;
        }

        return e;
    }
}
