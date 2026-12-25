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

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import songscribe.UnitTest;
import songscribe.dom.RefusedSongException;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SongLoad;
import songscribe.io.musicxml.MusicXmlWriter;
import songscribe.layout.OpeningNoteOffsetLimits;

/**
 * Builds the XML text of test fixtures, and reads the text of a legacy one.
 *
 * <p>Fixtures that spell their tags out as literals drift silently: rename an
 * element in the codec's vocabulary and the fixture keeps its old spelling, the
 * reader stops recognising that element, and the test carries on passing while no
 * longer exercising what it names. Composing the tags from the same constants the
 * codec uses removes that gap.
 *
 * <p>Public so fixtures outside this package can use it too.
 */
public final class XmlFixtures {

    private XmlFixtures() {}

    public static String openTag(String name) {
        return '<' + name + '>';
    }

    public static String closeTag(String name) {
        return "</" + name + '>';
    }

    public static String element(String name, String content) {
        return openTag(name) + content + closeTag(name);
    }

    /** An {@code name="value"} attribute pair, for splicing into an opening tag. */
    public static String attr(String name, String value) {
        return name + "=\"" + value + '"';
    }

    public static String openTag(String name, String attrName, String attrValue) {
        return '<' + name + ' ' + attr(attrName, attrValue) + '>';
    }

    public static String emptyTag(String name, String attrName, String attrValue) {
        return '<' + name + ' ' + attr(attrName, attrValue) + "/>";
    }

    /**
     * {@code document} with its {@code target} replaced by {@code replacement}. The document must
     * hold {@code target}, so that a case built by replacement cannot pass for another reason.
     */
    public static String replacingPresent(String document, String target, String replacement) {
        if (!document.contains(target)) {
            throw new IllegalArgumentException("The document does not hold " + target);
        }

        return document.replace(target, replacement);
    }

    /**
     * A {@code .mssw} document of one line holding a crotchet and the final barline.
     *
     * @param headerTags as in {@link #legacyDocument}
     */
    public static String legacyOneNoteDocument(String headerTags) {
        return legacyDocument(
            headerTags, legacyLine("", legacyNote("CROTCHET"), legacyNote("FINAL_DOUBLE_BARLINE")));
    }

    /**
     * A {@code .mssw} document of {@code lines}, with no accidentals in its key.
     *
     * @param headerTags tags of the song, in front of its lines; a tag that the frame states too
     *                   replaces the value of the frame
     * @param lines      each from {@link #legacyLine}
     */
    public static String legacyDocument(String headerTags, String... lines) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <composition version="2.10">
              <keys>0</keys>
              <keytype>FLATS</keytype>
              <songtitle>Untitled</songtitle>
              %s
              <lines>%s</lines>
              <view/>
            </composition>
            """.formatted(headerTags, String.join("", lines));
    }

    /**
     * A version 1.0 document: one run of notes for the whole song, then its tempo changes, and
     * the key of no accidentals.
     *
     * @param headerTags   tags of the song, in front of its notes; a tag that the frame states too
     *                     replaces the value of the frame
     * @param notes        the run of notes, each from {@link #originalNote} or {@link #originalNewline}
     * @param tempoChanges each from {@link #originalTempoChange}
     */
    public static String originalDocument(String headerTags, String notes, String... tempoChanges) {
        var frame = element(LineIO.XML_KEYS, "0")
            + element(LineIO.XML_KEYTYPE, "FLATS")
            + element(SongIO.XML_TITLE, "Untitled");

        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
            + openTag("composition", "version", "1.0")
            + frame
            + headerTags
            + element("notes", notes)
            + element("tempochanges", String.join("", tempoChanges))
            + closeTag("composition");
    }

    /** A crotchet of a version 1.0 document, at {@code staffPosition}. */
    public static String originalNote(int staffPosition) {
        return openTag("note", "type", "CROTCHET")
            + element("staffposition", String.valueOf(staffPosition))
            + closeTag("note");
    }

    /** The element of a version 1.0 document that ends a line. */
    public static String originalNewline() {
        return emptyTag("note", "type", "NEWLINE");
    }

    /**
     * A tempo change of a version 1.0 document, in crotchets.
     *
     * @param position the number of elements in front of it in the run of notes; a line end counts
     * @param speed    in beats per minute
     */
    public static String originalTempoChange(int position, int speed) {
        return element(
            TempoIO.XML_TEMPO_CHANGE,
            element(TempoIO.XML_POS, String.valueOf(position))
                + element(TempoIO.XML_VISIBLE_TEMPO, String.valueOf(speed))
                + element(TempoIO.XML_TEMPO_TYPE, "CROTCHET")
                + element(TempoIO.XML_TEMPO_DESCRIPTION, ""));
    }

    /**
     * The document that the MusicXML writer makes of {@code song}, dated from
     * {@link UnitTest#FIXED_CLOCK}, so the documents of two equal songs are equal.
     */
    public static String musicXmlDocument(Song song) {
        return new String(MusicXmlWriter.toMusicXml(song, UnitTest.FIXED_CLOCK), StandardCharsets.UTF_8);
    }

    /**
     * One line of a {@code .mssw} document.
     *
     * @param marks the tags of the marks that the line states apart from its notes
     * @param notes each from {@link #legacyNote}
     */
    public static String legacyLine(String marks, String... notes) {
        return element("line", marks + element("notes", String.join("", notes)));
    }

    /**
     * One element of a line of a {@code .mssw} document, on the middle staff line.
     *
     * @param type    the name of its type in the format
     * @param content the tags after its staff position
     */
    public static String legacyNote(String type, String... content) {
        return legacyNote(type, 0, content);
    }

    /** {@link #legacyNote(String, String...)} at {@code staffPosition}. */
    public static String legacyNote(String type, int staffPosition, String... content) {
        return openTag("note", "type", type)
            + element("staffposition", Integer.toString(staffPosition))
            + String.join("", content)
            + closeTag("note");
    }

    /** What the legacy reader makes of the text of a {@code .mssw} document. */
    public static SongLoad.LoadedSong readLegacy(String document)
        throws IOException, SAXException, RefusedSongException {
        return LegacySongLoader.read(
            new InputSource(new StringReader(document)), SongFactory.TEST_LINE_WIDTH, new OpeningNoteOffsetLimits());
    }
}
