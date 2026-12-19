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

import java.io.FilterInputStream;
import java.io.FilterReader;
import java.io.StringReader;
import java.util.ArrayList;
import javax.xml.XMLConstants;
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
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import songscribe.io.DamagedDocumentException;
import songscribe.io.SafeXmlParser;
import songscribe.util.Utils;

/**
 * Parses MusicXML text into a {@link ScorePartwise} object graph, and refuses a document that is
 * not a {@code score-partwise} of a version this program reads.
 *
 * <p>{@code parse} may be called from any thread, and from several at once: the startup warm-up
 * and an open can overlap. Each call makes its own stream reader factory and its own
 * unmarshaller, so a change that caches or shares either one between calls breaks this.
 */
final class MusicXmlParser {

    private static final Logger LOG = LoggerFactory.getLogger(MusicXmlParser.class);

    /**
     * The rule name that the W3C XML Schema validator puts first in its message for a value that
     * is not on its type's list of words (XML Schema Part 1, appendix C).
     */
    private static final String ENUMERATION_RULE = "cvc-enumeration-valid";

    /** The schema that ProxyMusic's classes are generated from, bundled in its jar. */
    private static final String MUSICXML_SCHEMA = "/META-INF/jaxb/xsd/musicxml.xsd";

    private static final String XML_NAMESPACE_SCHEMA = "xml.xsd";

    private static final String XLINK_SCHEMA = "xlink.xsd";

    private static final String WARM_UP_DOCUMENT =
        "<" + MusicXmlTags.SCORE_PARTWISE + ' ' + MusicXmlTags.ATTR_VERSION + "=\"" +
        MusicXmlTags.VERSION_VALUE + "\"/>";

    /** Compiled once because compiling it takes far longer than reading a song. */
    private static final Schema SCHEMA = newSchema();

    private MusicXmlParser() {}

    /**
     * Opening a file runs on the event dispatch thread, where the first open would otherwise stall
     * while the binding model is built.
     */
    static void warmUp() {
        try {
            parse(new InputSource(new StringReader(WARM_UP_DOCUMENT)));
        } catch (DamagedDocumentException e) {
            throw new IllegalStateException("The MusicXML warm-up document was refused", e);
        }
    }

    /**
     * Refuses a document that is not SongScribe's own or is damaged, rather than loading part of it.
     * Refused: a document that is not well-formed, whose root is not {@code score-partwise}, whose
     * {@code version} is missing, unparseable or older than {@link MusicXmlTags#VERSION_VALUE}, that
     * holds a word off its schema list, or that holds a number that does not parse. Any other
     * departure from the schema is tolerated, because older files of this program are not known to
     * be schema-valid.
     *
     * @param source carries a character or byte stream, which the caller opened and closes: this
     *     method never closes it
     * @throws DamagedDocumentException for each refusal above, whatever its cause; the user is shown
     *     one result for all of them
     * @throws IllegalArgumentException if {@code source} carries no stream
     */
    static ScorePartwise parse(InputSource source) throws DamagedDocumentException {
        try {
            var streamReader = SafeXmlParser.newHardenedStaxFactory().createXMLStreamReader(streamSourceFor(source));

            try {
                return parse(streamReader);
            } finally {
                // Frees the parser's own buffers. Per the StAX contract this does not
                // touch the underlying stream, which belongs to whoever opened it.
                closeQuietly(streamReader);
            }
        } catch (XMLStreamException e) {
            throw new DamagedDocumentException(parseFailureMessage(null, e), e);
        }
    }

    private static ScorePartwise parse(XMLStreamReader streamReader)
        throws DamagedDocumentException, XMLStreamException {
        while (streamReader.getEventType() != XMLStreamConstants.START_ELEMENT) {
            if (!streamReader.hasNext()) {
                throw new DamagedDocumentException("The MusicXML document has no root element");
            }

            streamReader.next();
        }

        checkFormat(streamReader.getLocalName(), streamReader.getAttributeValue(null, MusicXmlTags.ATTR_VERSION));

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
            // unwrapped, which would escape read()'s declared exceptions entirely.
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

        int comparison;

        try {
            comparison = Utils.compareVersions(version, MusicXmlTags.VERSION_VALUE);
        } catch (NumberFormatException e) {
            throw new DamagedDocumentException("unparseable version '" + version + '\'');
        }

        if (comparison < 0) {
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
     * of its own, for a word that is not on its schema list, so a misspelled {@code <bar-style>}
     * would load as a song with no barline there. Only the schema validator reports that word.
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

    /**
     * A stream the caller supplied belongs to the caller: this class never closes it. The JDK's
     * parser closes the stream it reads when it reaches the end of the document, so the stream
     * reaches it behind a wrapper that ignores {@code close}.
     */
    private static StreamSource streamSourceFor(InputSource source) {
        var characterStream = source.getCharacterStream();
        var byteStream = source.getByteStream();

        StreamSource streamSource;

        if (characterStream != null) {
            streamSource = new StreamSource(new FilterReader(characterStream) {
                @Override
                public void close() {}
            });
        } else if (byteStream != null) {
            streamSource = new StreamSource(new FilterInputStream(byteStream) {
                @Override
                public void close() {}
            });
        } else {
            throw new IllegalArgumentException("MusicXML input source carries no stream");
        }

        var systemId = source.getSystemId();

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
