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

package songscribe.ui.component.score;

import java.awt.Dimension;

import songscribe.ui.ViewScale;
import songscribe.ui.ViewScale.ZoomPercent;

/**
 * The space that the window has for the pages of the score, in view pixels, without the empty space
 * around the pages.
 *
 * @param size the space while no scroll bar shows
 * @param scrollBarWidth what a vertical scroll bar takes from the width of {@code size} while the pages
 *     are higher than {@code size}
 */
public record PageSpace(Dimension size, int scrollBarWidth) {

    /**
     * @return the highest percent at which one whole page of {@code pageStack} fits, or
     *     {@link ZoomPercent#MIN} when it fits at no percent. The zoom of {@code pageStack} has no
     *     effect.
     */
    public ZoomPercent highestPercentFor(PageStack pageStack) {
        for (var value = ZoomPercent.MAX.value(); value > ZoomPercent.MIN.value(); value--) {
            var percent = new ZoomPercent(value);

            if (fits(pageStack.at(ViewScale.at(percent)))) {
                return percent;
            }
        }

        return ZoomPercent.MIN;
    }

    private boolean fits(PageStack pageStack) {
        var pageSize = pageStack.pageSize();
        var hasScrollBar = pageStack.size().height > size.height;
        var width = hasScrollBar ? size.width - scrollBarWidth : size.width;

        return pageSize.width <= width && pageSize.height <= size.height;
    }
}
