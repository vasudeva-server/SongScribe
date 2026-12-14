/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.io.musicxml;

import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.LineRange;
import songscribe.dom.NoteElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ReportedChanges.linesReportedUnder;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.emptyTag;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.XmlFixtures.legacyLine;
import static songscribe.io.XmlFixtures.legacyNote;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.MIDDLE_C_PITCH;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.note;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * Each reader loads a document whose glissando runs from a grace note at a line's end to the next
 * line's first note, with no glissando on the grace note and one report entry for its line, as
 * {@code GraceGlissandoLoadPass.run} promises for every load.
 */
class GraceGlissandoReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;

    private static final int GRACE_INDEX = 1;

    /** A middle-C grace eighth that opens a glissando. */
    private static final String GRACE_WITH_GLISSANDO_START = note(
        element(MusicXmlRoundTripSupport.GRACE, ""),
        MIDDLE_C_PITCH,
        element(MusicXmlRoundTripSupport.NOTE_TYPE, NoteTypeMapping.TYPE_EIGHTH),
        element(MusicXmlRoundTripSupport.NOTATIONS, emptyTag(
            MusicXmlRoundTripSupport.SLIDE,
            MusicXmlRoundTripSupport.ATTR_TYPE,
            MusicXmlRoundTripSupport.TYPE_START)));

    private static final String GLISSANDO_STOP = element(MusicXmlRoundTripSupport.NOTATIONS, emptyTag(
        MusicXmlRoundTripSupport.SLIDE,
        MusicXmlRoundTripSupport.ATTR_TYPE,
        MusicXmlRoundTripSupport.TYPE_STOP));

    private static final String MUSICXML_DOCUMENT = scoreWithMeasureBody(
        middleCEighth()
            + GRACE_WITH_GLISSANDO_START
            + emptyTag(
                MusicXmlRoundTripSupport.PRINT,
                MusicXmlRoundTripSupport.ATTR_NEW_SYSTEM,
                MusicXmlRoundTripSupport.YES)
            + middleCEighth(GLISSANDO_STOP));

    private static final String LEGACY_DOCUMENT = legacyDocument(
        "",
        legacyLine("", legacyNote("CROTCHET"), legacyNote("GRACE_QUAVER", element("glissando", ""))),
        legacyLine("", legacyNote("CROTCHET"), legacyNote("FINAL_DOUBLE_BARLINE")));

    static Stream<ReaderCase> readerCases() {
        return ReaderCase.ofEachReader(MUSICXML_DOCUMENT, LEGACY_DOCUMENT);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("readerCases")
    void testAGlissandoFromAGraceNoteAtALinesEndToTheNextLineIsRemovedAndItsLineReported(
        ReaderCase testCase, @TempDir Path directory
    ) throws Exception {
        var result = testCase.read().from(directory);
        var grace = result.song().getLine(FIRST_LINE_INDEX).getElement(GRACE_INDEX);

        assertThat(grace).isInstanceOfSatisfying(NoteElement.class, note -> {
            assertThat(note.getType().isGraceNote()).as("the line's grace note").isTrue();
            assertThat(note.getSlide()).as("the grace note's slide").isNull();
        });
        assertThat(reasonsReportedUnder(result.report(), ChangeHeading.GLISSANDOS_REMOVED))
            .containsOnly(ChangeReason.General.GRACE_GLISSANDO_HOST);
        assertThat(linesReportedUnder(result.report(), ChangeHeading.GLISSANDOS_REMOVED))
            .containsExactly(new LineRange(FIRST_LINE_INDEX, FIRST_LINE_INDEX));
    }
}
