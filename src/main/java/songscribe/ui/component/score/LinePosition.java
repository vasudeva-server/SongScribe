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

package songscribe.ui.component.score;

import java.awt.Point;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.ui.component.ScoreView;

/**
 * Where a line is in the score view, and at which scale. What is placed over the line must move when
 * its line position is no longer equal to the one it was placed for.
 *
 * @param originViewPx in the coordinates of the score view
 */
public record LinePosition(LineComponent line, Point originViewPx, double viewPxPerSs) {

    /** @return null when {@code line} is null or is not in the score view */
    public static @Nullable LinePosition of(@Nullable LineComponent line, ScoreView scoreView) {
        // A line component from before a rebuild is not in the hierarchy of the score view, so its
        // origin there is meaningless.
        if (line == null || !SwingUtilities.isDescendingFrom(line, scoreView)) {
            return null;
        }

        return new LinePosition(
            line, SwingUtilities.convertPoint(line, 0, 0, scoreView), scoreView.getViewScale().pxPerSs());
    }
}
