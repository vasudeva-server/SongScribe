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

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.LineRest;
import songscribe.dom.Ss;
import songscribe.dom.StoredLayout;
import songscribe.dom.UserOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.TEST_LINE_WIDTH;
import static songscribe.dom.SongFactory.atLayout;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * That a written position means to another program what it means in the song. A round trip cannot
 * show this, because a writer and a reader that are wrong in the same way agree.
 *
 * <p>Each expected value comes from the documentation of the attribute group {@code position} in
 * {@code reference/musicxml-4.0-schema/musicxml.xsd}: positive x is right, positive y is up, the
 * unit is a tenth of a staff space, and the origin of {@code default-y} is the top line of the
 * staff.
 */
class MusicXmlPositionStandardTest extends UnitTest {

    private static final String STEM = "stem";
    private static final String ATTR_DEFAULT_Y = "default-y";

    private static final double OFFSET_SS = 0.25;

    /** {@link #OFFSET_SS} in tenths, to the right and down. */
    private static final String RIGHT_IN_STANDARD = "2.50";
    private static final String DOWN_IN_STANDARD = "-2.50";

    private static final int MIDDLE_LINE = 0;

    /** The tip of a grace stem of 2.8 staff spaces that starts at the middle line, 2 staff spaces below the top line. */
    private static final String MIDDLE_LINE_STEM_TIP_IN_STANDARD = "8.00";

    static Stream<MovedMarkCase> marksWithAPosition() {
        return MovedMarkCase.cases().filter(testCase -> !testCase.writtenOn().isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("marksWithAPosition")
    void testAMarkMovedRightAndDownIsWrittenSoOnEachOfItsElements(MovedMarkCase testCase) throws Exception {
        var xml = writeToString(testCase.songWith().apply(new UserOffset(new Ss(OFFSET_SS), new Ss(OFFSET_SS))));

        testCase.writtenOn().forEach((element, count) -> {
            assertThat(writtenValues(xml, element, MusicXmlTags.ATTR_RELATIVE_X))
                .as("%s of <%s>", MusicXmlTags.ATTR_RELATIVE_X, element)
                .hasSize(count).containsOnly(RIGHT_IN_STANDARD);
            assertThat(writtenValues(xml, element, MusicXmlTags.ATTR_RELATIVE_Y))
                .as("%s of <%s>", MusicXmlTags.ATTR_RELATIVE_Y, element)
                .hasSize(count).containsOnly(DOWN_IN_STANDARD);
        });
    }

    static Stream<MovedElementCase> elementsWithAPosition() {
        return MovedElementCase.cases().filter(testCase -> testCase.writtenOn() != null);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("elementsWithAPosition")
    void testAStaffElementMovedRightIsWrittenSo(MovedElementCase testCase) throws Exception {
        var element = testCase.writtenOn();
        assertThat(element).isNotNull();

        var xml = writeToString(testCase.songWith(OFFSET_SS));

        assertThat(writtenValues(xml, element, MusicXmlTags.ATTR_RELATIVE_X)).containsExactly(RIGHT_IN_STANDARD);
    }

    @Test
    void testTheAttributionMovedDownIsWrittenSo() throws Exception {
        var layout = new StoredLayout(TEST_LINE_WIDTH, LineRest.DEFAULT, new Ss(OFFSET_SS));

        var xml = writeToString(atLayout(layout, () -> songOfLines(List.of(crotchet()))));

        assertThat(writtenValues(xml, MusicXmlTags.CREDIT_WORDS, MusicXmlTags.ATTR_RELATIVE_Y))
            .containsOnly(DOWN_IN_STANDARD);
    }

    @Test
    void testTheStemOfAGraceNoteIsMeasuredFromTheTopLine() throws Exception {
        var xml = writeToString(songOfLines(List.of(graceQuaver(MIDDLE_LINE), crotchet())));

        assertThat(writtenValues(xml, STEM, ATTR_DEFAULT_Y)).containsOnly(MIDDLE_LINE_STEM_TIP_IN_STANDARD);
    }

    private static List<String> writtenValues(String xml, String element, String attribute) {
        return Pattern.compile("<" + element + "\\s(?:[^>]*\\s)?" + attribute + "=\"([^\"]*)\"")
            .matcher(xml)
            .results()
            .map(match -> match.group(1))
            .toList();
    }
}
