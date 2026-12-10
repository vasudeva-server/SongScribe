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

package songscribe.layout;

import songscribe.font.ReferenceInk;

/**
 * A vertical stack of text line boxes and gaps, built top to bottom, that yields each line's
 * baseline offset from the top of the stack. A stack starts empty, with a height of zero.
 *
 * <p>Mutable, and confined to the one method that builds it.
 */
final class LineStack {

    private double heightSs = 0.0;

    /**
     * Places a line box at the bottom of the stack.
     *
     * @return the new line's baseline offset from the top of the stack, in staff spaces: the
     *         height before the call plus {@code lineBox.aboveBaselineSs()}
     * @effects {@link #heightSs()} grows by {@code lineBox.heightSs()}
     */
    double addLine(ReferenceInk lineBox) {
        var baselineOffsetSs = heightSs + lineBox.aboveBaselineSs();
        heightSs += lineBox.heightSs();
        return baselineOffsetSs;
    }

    /**
     * @param gapSs not negative
     * @effects {@link #heightSs()} grows by {@code gapSs}
     */
    void addGap(double gapSs) {
        heightSs += gapSs;
    }

    /**
     * @return the sum of every line box height and every gap added so far, in staff spaces
     */
    double heightSs() {
        return heightSs;
    }
}
