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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which scroll bars the score shows for the size of its page.
 */
class ScoreScrollBarTest extends E2ETest {

    @Test
    void testASongTallerThanTheViewShowsOnlyTheVerticalScrollBar() {
        score.loadFixture(SongFixture.THREE_NOTES);
        assertThat(isVerticalScrollBarShowing()).as("the vertical scroll bar for a short song").isFalse();

        score.loadFixture(SongFixture.MANY_LINES);
        assertThat(isVerticalScrollBarShowing()).as("the vertical scroll bar for a tall song").isTrue();
        assertThat(pageWidthWithPaddingViewPx()).as("the page and its padding fit beside the vertical scroll bar")
            .isLessThanOrEqualTo(score.viewRect().width);
        assertThat(isHorizontalScrollBarShowing()).as("the horizontal scroll bar for a tall song").isFalse();
    }

    private boolean isVerticalScrollBarShowing() {
        return AppDriver.readOnEventThread(
            () -> ScoreDriver.scoreView().getScrollPane().getVerticalScrollBar().isShowing());
    }

    private boolean isHorizontalScrollBarShowing() {
        return AppDriver.readOnEventThread(
            () -> ScoreDriver.scoreView().getScrollPane().getHorizontalScrollBar().isShowing());
    }

    private int pageWidthWithPaddingViewPx() {
        return AppDriver.readOnEventThread(() -> score.viewport().getView().getPreferredSize().width);
    }
}
