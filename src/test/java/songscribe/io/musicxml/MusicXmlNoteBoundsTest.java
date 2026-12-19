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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.FileExtensions;
import songscribe.UnitTest;
import songscribe.dom.Dots;
import songscribe.dom.NoteValue;
import songscribe.dom.SongFactory;
import songscribe.io.SongFileLoader;
import songscribe.io.SongLoadResult;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.note;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * A {@code <note>} in a form that a SongScribe song cannot hold is refused as an invalid document,
 * and the refusal names the value or the element, as {@link SongFileLoader#load} promises.
 */
class MusicXmlNoteBoundsTest extends UnitTest {

    /**
     * @param named the part of the refusal that names the value or the element, so that the reader of
     *              the message can find the note. The wording around it is not pinned
     */
    private record BoundsCase(String description, String noteBody, String named) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static final int VALID_OCTAVE = 4;

    private static final String VALID_PITCH = pitch(VALID_OCTAVE);

    private static final int OFF_GRID_OCTAVE = 20;

    private static final int TOO_MANY_DOTS = Dots.values().length;

    private static final String UNKNOWN_NAME = "unknown-name";

    @ParameterizedTest(name = "{0}")
    @MethodSource("boundsCases")
    void testANoteThatASongCannotHoldIsInvalidFileFormatNamingTheCause(BoundsCase testCase, @TempDir Path tempDir)
            throws IOException {
        var file = tempDir.resolve("bounds." + FileExtensions.MUSICXML);
        Files.writeString(
            file, scoreWithMeasureBody(testCase.noteBody()), StandardCharsets.UTF_8);

        var result = SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH);

        assertThat(result).isInstanceOfSatisfying(SongLoadResult.InvalidFileFormat.class,
            invalidFileFormat -> assertThat(invalidFileFormat.detail())
                .as("the refusal names what the document was refused for")
                .contains(testCase.named()));
    }

    static Stream<BoundsCase> boundsCases() {
        return Stream.of(
            new BoundsCase(
                "more dots than a note can have",
                note(VALID_PITCH, DURATION, QUARTER, "<dot/>".repeat(TOO_MANY_DOTS)),
                "count " + TOO_MANY_DOTS + ' '),
            new BoundsCase(
                "a pitch off the staff grid",
                note(pitch(OFF_GRID_OCTAVE), DURATION, QUARTER),
                "C" + OFF_GRID_OCTAVE),
            new BoundsCase(
                "no note type",
                note(VALID_PITCH, DURATION),
                openTag(MusicXmlRoundTripSupport.NOTE_TYPE)),
            new BoundsCase(
                "an unknown note type",
                note(VALID_PITCH, DURATION, element(MusicXmlRoundTripSupport.NOTE_TYPE, UNKNOWN_NAME)),
                UNKNOWN_NAME),
            new BoundsCase(
                "an unknown kind of syllable",
                note(VALID_PITCH, DURATION, QUARTER, element(
                    MusicXmlRoundTripSupport.LYRIC,
                    element(MusicXmlRoundTripSupport.SYLLABIC, UNKNOWN_NAME)
                        + element(MusicXmlRoundTripSupport.LYRIC_TEXT, MusicXmlRoundTripSupport.SYLLABLE))),
                openTag(MusicXmlRoundTripSupport.SYLLABIC))
        );
    }

    private static final String DURATION =
        element(MusicXmlRoundTripSupport.DURATION, Integer.toString(Ticks.DIVISIONS));

    private static final String QUARTER =
        element(MusicXmlRoundTripSupport.NOTE_TYPE, NoteTypeMapping.typeToken(NoteValue.QUARTER));

    private static String pitch(int octave) {
        return element(
            MusicXmlRoundTripSupport.PITCH,
            element(MusicXmlRoundTripSupport.STEP, "C")
                + element(MusicXmlRoundTripSupport.OCTAVE, Integer.toString(octave)));
    }
}
