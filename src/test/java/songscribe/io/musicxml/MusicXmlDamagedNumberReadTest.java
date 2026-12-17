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

import java.util.concurrent.Callable;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.xml.sax.SAXException;

import songscribe.UnitTest;
import songscribe.dom.LineRest;
import songscribe.dom.SongFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_IDENTIFICATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * A file that states a number which the song cannot hold is refused, and no song is made from it.
 * The corpus is the damaged files below, each one with one number that is out of its range: a page
 * width that is not positive or not finite, a line rest below {@link LineRest#MIN_SS} or not
 * finite, a row height adjustment that is no number, and a position of a note that is outside the
 * range of a {@code double}.
 */
class MusicXmlDamagedNumberReadTest extends UnitTest {

    /** A decimal with more digits before the point than a {@code double} can hold. */
    private static final String OUT_OF_RANGE = "1E+400";

    private static final double VALID_PAGE_WIDTH_TENTHS = 1000.0;

    private static final String NOT_A_NUMBER = "NaN";
    private static final String INFINITY = "Infinity";
    private static final String ZERO = "0";
    private static final String NEGATIVE = "-1";

    private static final String BELOW_MINIMUM_LINE_REST = Double.toString(LineRest.MIN_SS / 2);

    /**
     * @param document the damaged file's text
     */
    private record DamagedFileCase(String description, Callable<String> document) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DamagedFileCase> damagedFileCases() {
        return Stream.of(
            new DamagedFileCase("a page width of zero", () -> withPageWidth(ZERO)),
            new DamagedFileCase("a negative page width", () -> withPageWidth(NEGATIVE)),
            new DamagedFileCase("a page width outside the range of a double", () -> withPageWidth(OUT_OF_RANGE)),
            new DamagedFileCase("a line rest below the minimum",
                () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, BELOW_MINIMUM_LINE_REST)),
            new DamagedFileCase("a line rest that is no number",
                () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, NOT_A_NUMBER)),
            new DamagedFileCase("a line rest that is not finite",
                () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, INFINITY)),
            new DamagedFileCase("a row height adjustment that is no number",
                () -> withField(MiscellaneousField.ROW_HEIGHT_ADJUSTMENT, NOT_A_NUMBER)),
            new DamagedFileCase("a position of a note outside the range of a double", () -> withNoteOffset(OUT_OF_RANGE))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("damagedFileCases")
    void testAFileThatStatesANumberTheSongCannotHoldIsRefused(DamagedFileCase testCase) {
        assertThatThrownBy(() -> parse(testCase.document().call())).isInstanceOf(SAXException.class);
    }

    @Test
    void testTheFixtureOfAPageWidthIsReadWhenTheWidthIsPositive() throws Exception {
        var song = parse(withPageWidth(Double.toString(VALID_PAGE_WIDTH_TENTHS)));

        assertThat(song.getLineWidthSs().value()).isEqualTo(VALID_PAGE_WIDTH_TENTHS / MusicXmlTags.TENTHS_PER_STAFF_SPACE);
    }

    private static String withPageWidth(String pageWidth) {
        var defaults = "<defaults><page-layout><page-width>" + pageWidth + "</page-width></page-layout></defaults>\n";

        return scoreWithMeasureBody(middleCEighth()).replace(SOFTWARE_IDENTIFICATION, SOFTWARE_IDENTIFICATION + defaults);
    }

    private static String withField(MiscellaneousField field, String text) {
        return scoreWithIdentification("", miscellaneousField(field, text));
    }

    /** The written file of a song with one note, whose stated offset is then replaced. */
    private static String withNoteOffset(String relativeX) throws Exception {
        var song = SongFactory.buildSong(line -> {
            var note = crotchet();
            note.setUserXOffsetSs(1.0);
            line.append(note);
        });
        var written = writeToString(song);
        var offsetAttribute = Pattern.compile(Pattern.quote(MusicXmlTags.ATTR_RELATIVE_X) + "=\"[^\"]*\"");
        var damaged = offsetAttribute.matcher(written).replaceFirst(attr(MusicXmlTags.ATTR_RELATIVE_X, relativeX));

        if (damaged.equals(written)) {
            throw new AssertionError("the fixture reaches the case only if the writer states the offset");
        }

        return damaged;
    }
}
