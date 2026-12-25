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

import java.util.List;
import java.util.stream.IntStream;

import songscribe.dom.LineRest;

/** A gap between two adjacent columns, with the spring that spaces it. */
record SprungGap(ColumnGap gap, Spring spring) {

    /** @return one for each two neighboring columns, each with the spring of {@link ColumnGap#spring} */
    static List<SprungGap> inLineOrder(List<ElementColumn> columns, LineRest lineRest) {
        return IntStream.range(0, columns.size() - 1)
            .mapToObj(gapIndex -> ColumnGap.at(columns, gapIndex))
            .map(gap -> new SprungGap(gap, gap.spring(lineRest)))
            .toList();
    }

    SprungGap withSpring(Spring newSpring) {
        return new SprungGap(gap, newSpring);
    }

    /**
     * How far the rest falls short of the room that the lyrics need, negative when it is longer. The flag
     * of the column on the left is not counted, because a stem flip must not change the lyric lift of the
     * line.
     */
    double lyricShortfallSs() {
        var restWithoutFlagSs = spring.restSs() - gap.prev().getFlagExtentSs();

        return gap.lyricRequirementSs() - restWithoutFlagSs;
    }
}
