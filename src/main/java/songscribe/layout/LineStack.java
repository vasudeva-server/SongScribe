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
 * A vertical stack of text line boxes and gaps, built top to bottom. Each box and gap lies directly
 * below what was added before it, and the height of the stack is the sum of them all.
 */
final class LineStack {

    private double heightSs = 0.0;

    /**
     * @return the new line's baseline offset from the top of the stack, in staff spaces
     */
    double addLine(ReferenceInk lineBox) {
        var baselineOffsetSs = heightSs + lineBox.aboveBaselineSs();
        heightSs += lineBox.heightSs();
        return baselineOffsetSs;
    }

    /**
     * @param gapSs not negative
     */
    void addGap(double gapSs) {
        heightSs += gapSs;
    }

    double heightSs() {
        return heightSs;
    }
}
