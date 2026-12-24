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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.semver4j.Semver;

import songscribe.UnitTest;
import songscribe.Version;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.replacingPresent;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.DURATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.GARBLED_STEP;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.OCTAVE;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.eighthOnStep;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.SoftwareLines.withSoftware;
import static songscribe.io.musicxml.SoftwareLines.writtenBySongScribe;

/**
 * What {@link MusicXmlParser#parse} accepts and refuses, each case a document that is a valid song
 * with one thing changed, and that who wrote a document is judged before a word in its body that
 * the schema refuses.
 */
class MusicXmlParserTest extends UnitTest {

    private static final String NOT_A_NUMBER = "xyz";
    private static final String ROOT_OF_ANOTHER_KIND = "score-timewise";
    private static final String OLDER_VERSION = "3.1";
    private static final String UNPARSEABLE_VERSION = "four";

    private static final String GARBLED_ACCIDENTAL = "shrap";

    private static final String MISPLACED_WORDS = "Allegro";

    private static final String OTHER_PROGRAM ="MuseScore 4.0";

    private static final String PARTWISE_PUBLIC_ID = "-//Recordare//DTD MusicXML 4.0 Partwise//EN";
    private static final String PARTWISE_SYSTEM_ID = "http://www.musicxml.org/dtds/partwise.dtd";

    /** Text that refuses to parse as a document-type definition, so a parse that reads it fails. */
    private static final String UNREADABLE_DEFINITION = "this is not a markup declaration";

    private static final String ENTITY_PREFIX = "laugh";
    private static final String ENTITY_TEXT = "ha";

    /** How many references to the level below each entity holds. */
    private static final int ENTITY_FAN_OUT = 10;

    /**
     * The top entity expands to {@link #ENTITY_FAN_OUT} to this power copies of its text, far past
     * any limit a runtime sets.
     */
    private static final int ENTITY_NESTING_DEPTH = 10;

    private static final String XML_DECLARATION_END = "?>\n";

    private static final String DOCUMENT = scoreWithMeasureBody(middleCEighth());

    /** A document that the schema refuses for a word in its body, whoever wrote it. */
    private static final String GARBLED_DOCUMENT = scoreWithMeasureBody(eighthOnStep(GARBLED_STEP));

    private record AcceptedDocumentCase(String description, String document) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * @param damaged the valid document with what the case names changed
     * @param refusal what the parser throws for it
     */
    private record RefusedDocumentCase(String description, String damaged, Class<? extends Exception> refusal) {


        @Override
        public String toString() {
            return description;
        }
    }

    private static String withVersion(String version) {
        return DOCUMENT.replace(
            attr(MusicXmlTags.ATTR_VERSION, MusicXmlTags.VERSION_VALUE),
            attr(MusicXmlTags.ATTR_VERSION, version)
        );
    }

    static Stream<RefusedDocumentCase> refusedDocumentCases() {
        var nextMajor = new Semver(Version.PUBLIC_VERSION).nextMajor().getVersion();
        var topReference = '&' + entityName(ENTITY_NESTING_DEPTH) + ';';

        return Stream.of(
            damaged("a document that is cut off", DOCUMENT.substring(0, DOCUMENT.length() / 2)),
            damaged("a document with no element", ""),
            damaged("a root that is not score-partwise",
                DOCUMENT.replace(MusicXmlTags.SCORE_PARTWISE, ROOT_OF_ANOTHER_KIND)),
            damaged("a root with no version",
                DOCUMENT.replace(attr(MusicXmlTags.ATTR_VERSION, MusicXmlTags.VERSION_VALUE), "")),
            damaged("a version that is no number", withVersion(UNPARSEABLE_VERSION)),
            damaged("a version older than this program reads", withVersion(OLDER_VERSION)),
            damaged("a number that does not parse",
                scoreWithMeasureBody(middleCEighth().replaceAll(
                    "<" + OCTAVE + ">[^<]*</" + OCTAVE + '>', element(OCTAVE, NOT_A_NUMBER)))),
            damaged("a decimal that does not parse",
                scoreWithMeasureBody(middleCEighth().replaceAll(
                    "<" + DURATION + ">[^<]*</" + DURATION + '>', element(DURATION, NOT_A_NUMBER)))),
            damaged("an accidental that is no MusicXML word",
                scoreWithMeasureBody(middleCEighth(element(MusicXmlTags.ACCIDENTAL, GARBLED_ACCIDENTAL)))),
            damaged("a decimal attribute that does not parse",
                scoreWithMeasureBody(middleCEighth().replaceFirst("<note", "<note " +
                    attr(MusicXmlTags.ATTR_RELATIVE_X, NOT_A_NUMBER)))),
            damaged("a document whose entities expand past the limit",
                withSoftware(withDoctype(DOCUMENT, nestedEntityDoctype()), topReference)),
            new RefusedDocumentCase("a document with the standard DOCTYPE of another program",
                withSoftware(withDoctype(DOCUMENT, standardDoctype()), OTHER_PROGRAM),
                ForeignSoftwareException.class),
            new RefusedDocumentCase("a garbled document of a newer SongScribe major version",
                writtenBySongScribe(GARBLED_DOCUMENT, nextMajor), NewerMajorVersionException.class),
            new RefusedDocumentCase("a garbled document of another program",
                withSoftware(GARBLED_DOCUMENT, OTHER_PROGRAM), ForeignSoftwareException.class)
        );
    }

    private static RefusedDocumentCase damaged(String description, String document) {
        return new RefusedDocumentCase(description, document, DamagedDocumentException.class);
    }

    static Stream<AcceptedDocumentCase> acceptedDocumentCases() {
        var newerVersion = Semver.coerce(MusicXmlTags.VERSION_VALUE);
        assertThat(newerVersion).isNotNull();

        return Stream.of(
            new AcceptedDocumentCase("the valid document that the refusals are made from", DOCUMENT),
            new AcceptedDocumentCase("a version newer than this program writes",
                withVersion(newerVersion.nextMinor().getVersion())),
            new AcceptedDocumentCase("the valid document with the standard MusicXML partwise DOCTYPE",
                withDoctype(DOCUMENT, standardDoctype())),
            new AcceptedDocumentCase("a words element in a note, where the schema does not allow one",
                scoreWithMeasureBody(middleCEighth(element(MusicXmlRoundTripSupport.WORDS, MISPLACED_WORDS))))
        );
    }

    /**
     * @param document a document that opens with an XML declaration
     * @param doctype a whole {@code DOCTYPE} declaration
     */
    private static String withDoctype(String document, String doctype) {
        return replacingPresent(document, XML_DECLARATION_END, XML_DECLARATION_END + doctype + '\n');
    }

    private static String standardDoctype() {
        return externalDoctype(PARTWISE_SYSTEM_ID);
    }

    private static String externalDoctype(String systemId) {
        return "<!DOCTYPE " + MusicXmlTags.SCORE_PARTWISE + " PUBLIC \"" + PARTWISE_PUBLIC_ID + "\" \"" +
            systemId + "\">";
    }

    private static String entityName(int level) {
        return ENTITY_PREFIX + level;
    }

    /**
     * @return a {@code DOCTYPE} whose internal subset declares {@link #ENTITY_NESTING_DEPTH} levels
     *     of entities above a text entity, each referring {@link #ENTITY_FAN_OUT} times to the level
     *     below
     */
    private static String nestedEntityDoctype() {
        var doctype = new StringBuilder("<!DOCTYPE ").append(MusicXmlTags.SCORE_PARTWISE).append(" [\n");
        doctype.append("<!ENTITY ").append(entityName(0)).append(" \"").append(ENTITY_TEXT).append("\">\n");

        for (var level = 1; level <= ENTITY_NESTING_DEPTH; level++) {
            var reference = '&' + entityName(level - 1) + ';';
            doctype.append("<!ENTITY ").append(entityName(level)).append(" \"")
                .repeat(reference, ENTITY_FAN_OUT).append("\">\n");
        }

        return doctype.append("]>").toString();
    }

    @Test
    void testNothingTheDoctypeNamesIsFetched(@TempDir Path directory) throws IOException {
        var definition = Files.writeString(directory.resolve("partwise.dtd"), UNREADABLE_DEFINITION);
        var document = withDoctype(DOCUMENT, externalDoctype(definition.toUri().toString()));

        assertThatCode(() -> MusicXmlParser.parse(bytesOf(document))).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedDocumentCases")
    void testADocumentIsAccepted(AcceptedDocumentCase testCase) {
        assertThatCode(() -> MusicXmlParser.parse(bytesOf(testCase.document()))).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedDocumentCases")
    void testADocumentIsRefusedForWhatIsWrongWithIt(RefusedDocumentCase testCase) {
        assertThatExceptionOfType(testCase.refusal())
            .isThrownBy(() -> MusicXmlParser.parse(bytesOf(testCase.damaged())));
    }

    private static byte[] bytesOf(String document) {
        return document.getBytes(StandardCharsets.UTF_8);
    }
}
