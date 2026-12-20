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

import org.audiveris.proxymusic.BackwardForward;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.Ending;
import songscribe.dom.StaffElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.emptyTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * What the reader makes of the barlines a song writes: an ending whose marks sit on barlines that
 * show, a repeat sign that ends one line beside a repeat sign that opens the next, and a repeat
 * sign that ends the song.
 */
class MusicXmlBarlineReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;
    private static final int SECOND_LINE_INDEX = 1;

    private static final String NEW_SYSTEM =
        "      " + emptyTag(MusicXmlRoundTripSupport.PRINT, MusicXmlRoundTripSupport.ATTR_NEW_SYSTEM, MusicXmlRoundTripSupport.YES) + '\n';

    @Test
    void testAnEndingWhoseMarksSitOnBarlinesThatShowIsRead() throws Exception {
        var result = parseResult(scoreWithMeasureBody(
            middleCEighth()
                + plainBarline(BarStyle.REGULAR, endingMark(EndingNumber.FIRST, MusicXmlRoundTripSupport.TYPE_START))
                + middleCEighth()
                + shownBarline(RightLeftMiddle.RIGHT, BackwardForward.BACKWARD, "")
                + middleCEighth()
                + plainBarline(BarStyle.LIGHT_HEAVY, endingMark(EndingNumber.SECOND, MusicXmlRoundTripSupport.TYPE_STOP))));

        assertThat(result.report().changes()).isEmpty();
        assertThat(result.song().getLine(FIRST_LINE_INDEX).spanRegistry().getSpans())
            .singleElement()
            .isInstanceOf(Ending.class);
    }

    @Test
    void testARepeatEndedOnOneLineAndOpenedOnTheNextStaysTwoSigns() throws Exception {
        var result = parseResult(scoreWithMeasureBody(
            middleCEighth() + shownBarline(RightLeftMiddle.RIGHT, BackwardForward.BACKWARD, "")
                + NEW_SYSTEM
                + shownBarline(RightLeftMiddle.LEFT, BackwardForward.FORWARD, "") + middleCEighth()));
        var song = result.song();

        assertThat(typesOf(song.getLine(FIRST_LINE_INDEX).getElements())).contains(ElementType.REPEAT_RIGHT);
        assertThat(typesOf(song.getLine(SECOND_LINE_INDEX).getElements())).contains(ElementType.REPEAT_LEFT);
        assertThat(song.getLines())
            .flatExtracting(line -> typesOf(line.getElements()))
            .doesNotContain(ElementType.REPEAT_LEFT_RIGHT);
    }

    @Test
    void testARepeatThatEndsTheSongIsRead() throws Exception {
        var result = parseResult(scoreWithMeasureBody(
            middleCEighth() + shownBarline(RightLeftMiddle.RIGHT, BackwardForward.BACKWARD, "")));

        assertThat(typesOf(result.song().getLine(FIRST_LINE_INDEX).getElements())).contains(ElementType.REPEAT_RIGHT);
    }

    private static List<ElementType> typesOf(List<? extends StaffElement> elements) {
        return elements.stream().map(StaffElement::getType).toList();
    }

    /** A {@code <barline>} that shows, in the repeat style, holding {@code marks}. */
    private static String shownBarline(RightLeftMiddle location, BackwardForward repeatDirection, String marks) {
        return openTag(MusicXmlRoundTripSupport.BARLINE, MusicXmlRoundTripSupport.ATTR_LOCATION, location.value())
            + element(MusicXmlRoundTripSupport.BAR_STYLE, styleOf(repeatDirection).value())
            + marks
            + emptyTag("repeat", "direction", repeatDirection.value())
            + closeTag(MusicXmlRoundTripSupport.BARLINE) + '\n';
    }

    /** A right {@code <barline>} of {@code style}, with no repeat sign, holding {@code marks}. */
    private static String plainBarline(BarStyle style, String marks) {
        return openTag(MusicXmlRoundTripSupport.BARLINE, MusicXmlRoundTripSupport.ATTR_LOCATION, RightLeftMiddle.RIGHT.value())
            + element(MusicXmlRoundTripSupport.BAR_STYLE, style.value())
            + marks
            + closeTag(MusicXmlRoundTripSupport.BARLINE) + '\n';
    }

    private static BarStyle styleOf(BackwardForward repeatDirection) {
        return repeatDirection == BackwardForward.FORWARD ? BarStyle.HEAVY_LIGHT : BarStyle.LIGHT_HEAVY;
    }

    private static String endingMark(EndingNumber number, String type) {
        return '<' + MusicXmlRoundTripSupport.ENDING
            + ' ' + attr(MusicXmlRoundTripSupport.ATTR_NUMBER, number.token())
            + ' ' + attr(MusicXmlRoundTripSupport.ATTR_TYPE, type) + "/>";
    }
}
