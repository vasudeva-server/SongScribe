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
package songscribe.io;

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.stream.XMLInputFactory;

import org.xml.sax.InputSource;
import org.xml.sax.SAXNotRecognizedException;
import org.xml.sax.SAXNotSupportedException;

/**
 * Builds the parser configuration, SAX and StAX, shared by every reader that parses a user-opened
 * file, so no reader can be secured while another is forgotten.
 *
 * <p>A {@code DOCTYPE} is let through with nothing it names acted upon, not rejected: the checks
 * that tell a foreign file from a damaged one run after the parser has passed it, which a
 * rejection would preempt. The parser acts on everything above the root element first, so only
 * the configuration here defends against external-entity attacks.
 *
 * <p>Each factory method returns a new factory, which no other caller holds, so a factory is never
 * shared between threads.
 *
 * <p>SAX callers should also refuse to resolve entities at the handler level; see
 * {@link #emptyEntitySource()}.
 */
public final class SafeXmlParser {

    private static final String ENTITY_EXPANSION_LIMIT_PROPERTY = "jdk.xml.entityExpansionLimit";

    private static final int ENTITY_EXPANSION_LIMIT = 64000;

    private SafeXmlParser() {}

    /**
     * Resolves nothing outside the document it is given. Namespace handling is left to the
     * caller: that is document policy, not hardening.
     */
    public static SAXParserFactory newHardenedSaxFactory() {
        var factory = SAXParserFactory.newInstance();

        // Validating would send the parser after the document-type definition, which
        // is exactly what the settings below are here to prevent.
        factory.setValidating(false);

        try {
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
        } catch (SAXNotRecognizedException | SAXNotSupportedException | ParserConfigurationException e) {
            throw new IllegalStateException("XML parser refused the security settings", e);
        }

        return factory;
    }

    /**
     * The StAX equivalent of {@link #newHardenedSaxFactory()}: a {@code DOCTYPE} is read but
     * nothing it names is fetched. Rejecting it would report a foreign export as damaged. Entity
     * expansion is bounded: a document that expands past the bound fails to parse rather than
     * exhausting memory.
     */
    public static XMLInputFactory newHardenedStaxFactory() {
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

    /**
     * A handler's {@code resolveEntity} returns this so that "resolve nothing" does not rest on the
     * {@link #newHardenedSaxFactory()} flags alone. Fresh per call because the parser consumes the
     * reader it is handed.
     */
    public static InputSource emptyEntitySource() {
        return new InputSource(new StringReader(""));
    }
}
