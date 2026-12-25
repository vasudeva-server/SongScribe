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

package songscribe.ui.renderer;

import org.jspecify.annotations.Nullable;

/**
 * The grace-note insertion preview's displacement, by {@code shiftSs} staff spaces, of the elements from
 * {@code fromIndex} up to but not including {@code untilIndex}. The layout stores no displacement, so
 * everything drawn on a displaced element, and each end of a mark that is on one, moves by it.
 *
 * @param untilIndex the index of the first element that keeps its place again, or the element count when
 *                   none does
 */
public record PreviewShift(int fromIndex, int untilIndex, double shiftSs) {

    /**
     * @param shift        {@code null} when there is no preview
     * @param elementIndex {@code null} for an end that is on no element, such as one at the edge of the
     *                     staff, which does not move
     * @return how far right the element, or the end that is on it, is drawn from where the layout put it
     */
    public static double shiftSsAt(@Nullable PreviewShift shift, @Nullable Integer elementIndex) {
        if (shift == null || elementIndex == null) {
            return 0;
        }

        return elementIndex >= shift.fromIndex && elementIndex < shift.untilIndex ? shift.shiftSs : 0;
    }
}
