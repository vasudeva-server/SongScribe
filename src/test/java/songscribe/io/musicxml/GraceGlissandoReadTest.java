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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.LineRange;
import songscribe.dom.NoteElement;
import songscribe.dom.ReportedChange;
import songscribe.dom.SongFactory;
import songscribe.io.SongLoadResult;
import songscribe.io.SongLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ReportedChanges.linesReportedUnder;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.emptyTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.MIDDLE_C_PITCH;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.note;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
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

    private static final String LEGACY_DOCUMENT = """
        <?xml version="1.0" encoding="UTF-8"?>
        <composition version="2.10">
          <keys>0</keys>
          <keytype>FLATS</keytype>
          <songtitle>Untitled</songtitle>
          <composer>Sri Chinmoy</composer>
          <lyricist>Sri Chinmoy</lyricist>
          <lyricssource>LYRICIST</lyricssource>
          <linewidth>94.5</linewidth>
          <dynamicLayout>true</dynamicLayout>
          <lines>
            <line>
              <lyricsypos>5.0</lyricsypos>
              <notes>
                <note type="CROTCHET">
                  <staffposition>0</staffposition>
                </note>
                <note type="GRACE_QUAVER">
                  <staffposition>0</staffposition>
                  <glissando/>
                </note>
              </notes>
            </line>
            <line>
              <lyricsypos>5.0</lyricsypos>
              <notes>
                <note type="CROTCHET">
                  <staffposition>0</staffposition>
                </note>
                <note type="FINAL_DOUBLE_BARLINE">
                  <staffposition>0</staffposition>
                </note>
              </notes>
            </line>
          </lines>
          <view/>
        </composition>
        """;

    /** Reads one document, writing it under {@code directory} where the reader needs a file. */
    @FunctionalInterface
    private interface Read {
        SongLoadResult.Success from(Path directory) throws Exception;
    }

    /**
     * A reader and the document it reads.
     *
     * @param description the case, as the test's display name
     * @param read        reads the document
     */
    private record ReaderCase(String description, Read read) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ReaderCase> readerCases() {
        return Stream.of(
            new ReaderCase("the MusicXML reader", directory -> parseResult(MUSICXML_DOCUMENT)),
            new ReaderCase("the legacy reader", GraceGlissandoReadTest::readLegacy)
        );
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
            .allMatch(Strings.get(Strings.REPORT_REASON_GRACE_GLISSANDO_HOST)::equals);
        assertThat(linesReportedUnder(result.report(), ChangeHeading.GLISSANDOS_REMOVED))
            .containsExactly(new LineRange(FIRST_LINE_INDEX, FIRST_LINE_INDEX));
    }

    private static SongLoadResult.Success readLegacy(Path directory) throws Exception {
        var file = directory.resolve("grace-glissando-at-line-end.mssw");
        Files.writeString(file, LEGACY_DOCUMENT);

        var result = SongLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH);

        assertThat(result).isInstanceOf(SongLoadResult.Success.class);

        return (SongLoadResult.Success) result;
    }
}
