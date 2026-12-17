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

package songscribe.dom;

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.dom.SongFactory.loadCompactSongWithEndings;

/**
 * A load keeps each ending of a file that is well formed against the endings before it, and
 * reports each one it drops, as {@link SpanLoadPass#runEndings} promises when a song holds more
 * than one.
 */
class EndingLoadPassTest extends UnitTest {

    private static final Key STARTING_KEY = Key.NO_ACCIDENTALS;

    /**
     * Two notes, a closing repeat, two notes, a closing repeat and two notes. An ending from index 1
     * to 4 and one from index 4 to 7 share the note at index 4.
     */
    private static final String SHARED_ELEMENT = "3 3 :| 3 3 :| 3 3";

    private static final ElementRange SHARED_FIRST = new ElementRange(1, 4);

    private static final ElementRange SHARED_SECOND = new ElementRange(4, 7);

    /**
     * Two notes, a closing repeat, two notes, a barline, two notes, a closing repeat and two notes.
     * The barline anchors the second ending, whose closing repeat has no opening repeat before it
     * that the first ending's closing repeat has not already closed.
     */
    private static final String BACK_TO_BACK = "3 3 :| 3 3 | 3 3 :| 3 3";

    private static final ElementRange BACK_TO_BACK_FIRST = new ElementRange(1, 4);

    private static final ElementRange BACK_TO_BACK_SECOND = new ElementRange(5, 10);

    /** {@link #BACK_TO_BACK} with an opening repeat between the two endings. */
    private static final String TWO_SECTIONS = "3 3 :| 3 3 |: 3 | 3 3 :| 3 3";

    private static final ElementRange TWO_SECTIONS_FIRST = new ElementRange(1, 4);

    private static final ElementRange TWO_SECTIONS_SECOND = new ElementRange(7, 12);

    @Test
    void testOfTwoEndingsThatShareAnElementTheSecondIsDroppedAndReported() throws RefusedSongException {
        var loaded = loadCompactSongWithEndings(
            List.of(SHARED_FIRST, SHARED_SECOND), STARTING_KEY, SHARED_ELEMENT);
        var line = loaded.song().getLine(0);

        assertThat(line.spanRegistry().findSpans(Ending.class)).singleElement()
            .extracting(Ending::getEndElement).isSameAs(line.getElement(SHARED_FIRST.end()));
        assertThat(reasonsReportedUnder(loaded.report(), ChangeHeading.ENDINGS_REMOVED))
            .containsExactly(ChangeReason.General.ENDING_OVERLAP);
    }

    @Test
    void testOfTwoBackToBackEndingsWithNoRepeatOpenedBetweenThemTheSecondIsDroppedAndReported()
        throws RefusedSongException {
        var loaded = loadCompactSongWithEndings(
            List.of(BACK_TO_BACK_FIRST, BACK_TO_BACK_SECOND), STARTING_KEY, BACK_TO_BACK);
        var line = loaded.song().getLine(0);

        assertThat(line.spanRegistry().findSpans(Ending.class)).singleElement()
            .extracting(Ending::getEndElement).isSameAs(line.getElement(BACK_TO_BACK_FIRST.end()));
        assertThat(reasonsReportedUnder(loaded.report(), ChangeHeading.ENDINGS_REMOVED))
            .containsExactly(ChangeReason.General.ENDING_NO_OPEN_SECTION);
    }

    @Test
    void testTwoEndingsInTwoRepeatedSectionsBothStayAndNothingIsReported() throws RefusedSongException {
        var loaded = loadCompactSongWithEndings(
            List.of(TWO_SECTIONS_FIRST, TWO_SECTIONS_SECOND), STARTING_KEY, TWO_SECTIONS);
        var line = loaded.song().getLine(0);

        assertThat(line.spanRegistry().findSpans(Ending.class)).extracting(Ending::getEndElement)
            .containsExactlyInAnyOrder(
                line.getElement(TWO_SECTIONS_FIRST.end()), line.getElement(TWO_SECTIONS_SECOND.end()));
        assertThat(loaded.report().isEmpty()).isTrue();
    }
}
