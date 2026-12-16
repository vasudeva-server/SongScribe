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

package songscribe.e2e;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pointer reaches every staff position of a line, also where the staves are as near to each
 * other as they can be, and it reaches the outer half of the highest and the lowest position.
 */
class PitchReachTest extends E2ETest {

    /** A point this far outside the center of a position is still nearer to it than to the next one. */
    private static final int INTO_OUTER_HALF_VIEW_PX = 1;

    @ParameterizedTest(name = "line {0}")
    @ValueSource(ints = {0, 1, 2})
    void testEveryPositionOfALineShowsThePreviewOnThatLine(int lineIndex) {
        score.loadFixture(SongFixture.THREE_EMPTY_LINES);

        for (var value = StaffPosition.MIN.value(); value <= StaffPosition.MAX.value(); value++) {
            assertPreviewAt(lineIndex, new StaffPosition(value), 0);
        }

        assertPreviewAt(lineIndex, StaffPosition.MIN, -INTO_OUTER_HALF_VIEW_PX);
        assertPreviewAt(lineIndex, StaffPosition.MAX, INTO_OUTER_HALF_VIEW_PX);
    }

    private void assertPreviewAt(int lineIndex, StaffPosition staffPosition, int offsetYViewPx) {
        var point = score.insertionPoint(lineIndex, staffPosition);
        point.translate(0, offsetYViewPx);
        app.robot().moveMouse(point);
        app.pause();

        var where = "%d px from the center of position %d".formatted(offsetYViewPx, staffPosition.value());
        var hover = score.previewHover();
        assertThat(hover).as("a line shows the preview " + where).isNotNull();
        assertThat(hover.line()).as("the line under the pointer shows the preview " + where)
            .isSameAs(score.lineComponentOf(lineIndex));
        assertThat(hover.staffPosition()).as("the preview has the position under the pointer " + where)
            .isEqualTo(staffPosition);
    }
}
