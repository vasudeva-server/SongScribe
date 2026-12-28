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

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.e2e.SongFixture.Place;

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

    @Test
    void testPageDownAndPageUpScrollTheScoreByTheHeightOfTheView() {
        var fixture = SongFixture.MANY_LINES;
        score.loadFixture(fixture);
        score.selectNote(fixture.at(Place.SECOND_NOTE_OF_THIRD_LINE));
        var start = score.viewRect();
        var lowest = AppDriver.readOnEventThread(() -> score.viewport().getView().getHeight()) - start.height;

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, 0));
        assertThat(score.viewRect().y).as("Page Down scrolls down by one view, up to the end of the page")
            .isEqualTo(Math.min(start.y + start.height, lowest));

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, 0));
        assertThat(score.viewRect().y).as("Page Up scrolls back up").isEqualTo(start.y);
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
