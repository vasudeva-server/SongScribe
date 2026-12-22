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

package songscribe.dom;

/**
 * The measurements of an element type in staff spaces.
 */
record ElementBounds(
    double rightSs,
    double headTopSs,
    double headBottomSs,
    double upStemTipSs,
    double downStemTipSs
) {
    static ElementBounds symmetric(Size glyphSize, double topSs) {
        var bottomSs = topSs + glyphSize.heightSs();

        return new ElementBounds(glyphSize.widthSs(), topSs, bottomSs, topSs, bottomSs);
    }

    double headHeightSs() {
        return headBottomSs - headTopSs;
    }

    double heightUpSs() {
        return headBottomSs - upStemTipSs;
    }

    double heightDownSs() {
        return downStemTipSs - headTopSs;
    }
}
