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

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import org.audiveris.proxymusic.ScorePartwise;
import org.jspecify.annotations.Nullable;
import org.xml.sax.Attributes;
import org.xml.sax.ContentHandler;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;

/**
 * Writes a {@link ScorePartwise} object graph as MusicXML bytes. Everything above it works on
 * objects; everything below it is XML.
 *
 * <p>Every file it writes is UTF-8, has no {@code DOCTYPE} and no comments, and is indented by two
 * spaces. The first line is the XML declaration, {@link #XML_DECLARATION}, which names the encoding
 * {@link #CHARSET}. Every line ends with a line feed on every platform, and the file ends with
 * one. An element with no content is written as one empty tag. The same score is therefore
 * written as the same bytes as the files already saved. The reader's provenance gate and the
 * corpus fixtures assume files without a {@code DOCTYPE} or comments, which is why ProxyMusic's
 * own {@code Marshalling} helper is not used.
 *
 * <p>{@code marshal} may be called from any thread, and from several at once: the startup warm-up
 * and a save can overlap. Each call makes its own marshaller, its own stream writer factory and its
 * own stream writer, so a change that caches or shares any of them between calls breaks this.
 */
final class MusicXmlSerializer {

    private static final String LINE_SEPARATOR = "\n";

    /** The encoding of every file this class writes; the declaration names it, and the bytes use it. */
    private static final Charset CHARSET = StandardCharsets.UTF_8;

    private static final String XML_DECLARATION = "<?xml version=\"1.0\" encoding=\"" + CHARSET.name() + "\"?>";

    private MusicXmlSerializer() {}

    /**
     * Saving runs on the event dispatch thread, where the first save would otherwise stall while
     * the binding model is built.
     */
    static void warmUp() {
        marshal(new ScorePartwise());
    }

    /**
     * @return the bytes of the file, in UTF-8
     */
    static byte[] marshal(ScorePartwise score) {
        try {
            var out = new ByteArrayOutputStream();

            // JAXB_FRAGMENT suppresses JAXB's own declaration, the only way to control its exact text.
            out.writeBytes((XML_DECLARATION + LINE_SEPARATOR).getBytes(CHARSET));

            var streamWriter = XMLOutputFactory.newInstance().createXMLStreamWriter(out, CHARSET.name());
            var formatter = new ElementFormatter(streamWriter);
            var reorderer = new MetronomeReorderer(formatter);

            var marshaller = MusicXmlBinding.newMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FRAGMENT, true);
            marshaller.marshal(score, new NamespaceFreeHandler(reorderer));

            // The JDK writer holds the document's last element open while it is undecided between
            // `/>` and `</name>`; this closes it.
            streamWriter.writeEndDocument();
            streamWriter.flush();

            out.writeBytes(LINE_SEPARATOR.getBytes(CHARSET));
            return out.toByteArray();
        } catch (JAXBException | XMLStreamException e) {
            throw new IllegalStateException("Failed to marshal the MusicXML document", e);
        }
    }

    /** @param name the name as it is written in the file, {@code xml:lang} included */
    private record Attribute(String name, String value) {}

    /** The start of an element together with all of its attributes. */
    private record StartTag(String localName, List<Attribute> attributes) {

        StartTag {
            attributes = List.copyOf(attributes);
        }
    }

    /** The calls that carry a MusicXML document's content, with no namespace in any of them. */
    private interface ElementStream {

        void startElement(StartTag tag) throws XMLStreamException;

        void characters(String text) throws XMLStreamException;

        void endElement() throws XMLStreamException;
    }

    /** One call on an {@link ElementStream}, made later or through a caller that cannot throw its exception. */
    @FunctionalInterface
    private interface StreamCall {
        void sendTo(ElementStream stream) throws XMLStreamException;
    }

    /**
     * What the marshaller writes into. It drops every namespace declaration, because JAXB hoists
     * an unused {@code xlink} declaration onto the root, which no file this project writes
     * carries. It accepts only the calls that JAXB makes while it marshals a fragment, and throws
     * on every other.
     */
    private static final class NamespaceFreeHandler implements ContentHandler {

        private final ElementStream stream;

        NamespaceFreeHandler(ElementStream stream) {
            this.stream = stream;
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes)
            throws SAXException {
            var count = attributes.getLength();
            var tagAttributes = new ArrayList<Attribute>(count);

            for (var i = 0; i < count; i++) {
                tagAttributes.add(new Attribute(attributeName(attributes, i), attributes.getValue(i)));
            }

            var tag = new StartTag(localName, tagAttributes);
            send(downstream -> downstream.startElement(tag));
        }

        /**
         * {@code xml:} needs no declaration and is the only legal spelling of
         * {@code xml:lang}; a bare {@code lang} fails schema validation.
         */
        private static String attributeName(Attributes attributes, int index) {
            var namespaceUri = attributes.getURI(index);

            if (namespaceUri.isEmpty()) {
                return attributes.getLocalName(index);
            }

            if (XMLConstants.XML_NS_URI.equals(namespaceUri)) {
                return attributes.getQName(index);
            }

            throw new IllegalStateException("The MusicXML writer takes no attribute in the namespace " + namespaceUri);
        }

        @Override
        public void endElement(String uri, String localName, String qName) throws SAXException {
            send(ElementStream::endElement);
        }

        /** JAXB reuses {@code text} for its next call, so the text is copied before this returns. */
        @Override
        public void characters(char[] text, int start, int length) throws SAXException {
            var copy = new String(text, start, length);
            send(downstream -> downstream.characters(copy));
        }

        @Override
        public void startPrefixMapping(String prefix, String uri) {
        }

        @Override
        public void endPrefixMapping(String prefix) {
        }

        @Override
        public void setDocumentLocator(Locator locator) {
        }

        @Override
        public void startDocument() {
            throw unsupported();
        }

        @Override
        public void endDocument() {
            throw unsupported();
        }

        @Override
        public void ignorableWhitespace(char[] text, int start, int length) {
            throw unsupported();
        }

        @Override
        public void processingInstruction(String target, String data) {
            throw unsupported();
        }

        @Override
        public void skippedEntity(String name) {
            throw unsupported();
        }

        private void send(StreamCall call) throws SAXException {
            try {
                call.sendTo(stream);
            } catch (XMLStreamException e) {
                throw new SAXException(e);
            }
        }

        private static UnsupportedOperationException unsupported() {
            return new UnsupportedOperationException("The MusicXML writer takes no call of this kind");
        }
    }

    /** Supplies all of the document's whitespace. */
    private static final class ElementFormatter implements ElementStream {

        /** Two spaces, as in every file already saved; a change re-indents every file written afterward. */
        private static final String INDENT = "  ";

        private final XMLStreamWriter writer;

        @Nullable
        private StartTag pendingElement = null;

        private final List<Boolean> hasChildElements = new ArrayList<>();

        private boolean atStart = true;

        ElementFormatter(XMLStreamWriter writer) {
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
                writer.writeAttribute(attribute.name(), attribute.value());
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
     * The relation is moved before the <em>last</em> note, so the result is correct only when
     * exactly one {@code metronome-note} follows the relation, which is what
     * {@code DirectionBuilder.buildMetricModulationDirection} writes. With several notes after
     * the relation the output is not valid.
     */
    private static final class MetronomeReorderer implements ElementStream {

        private record Child(String name, List<StreamCall> calls) {}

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

            void add(StreamCall call) {
                children.getLast().calls().add(call);
            }

            void close() {
                add(ElementStream::endElement);
                depth--;
            }

            List<StreamCall> orderedCalls() {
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

        MetronomeReorderer(ElementStream downstream) {
            this.downstream = downstream;
        }

        @Override
        public void startElement(StartTag tag) throws XMLStreamException {
            var current = recording;

            if (current == null) {
                downstream.startElement(tag);

                if (MusicXmlTags.METRONOME.equals(tag.localName())) {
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

            recording = null;

            for (var call : current.orderedCalls()) {
                call.sendTo(downstream);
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
}
