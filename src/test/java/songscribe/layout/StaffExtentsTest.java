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

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Direction;

import static org.assertj.core.api.Assertions.assertThat;

class StaffExtentsTest extends UnitTest {

    private static final double LINE_WIDTH_SS = 40.0;
    private static final double LOWER_Y_SS = -3.0;
    private static final double HIGHER_Y_SS = -5.0;
    private static final double MIDDLE_LINE_Y_SS = 0.0;

    @Test
    void testWithoutAnswersForWhatLayUnderARemovedReservation() {
        var line = new Footprint(0, LINE_WIDTH_SS);
        var extents = new StaffExtents(line);
        var removed = new StaffExtents(line);
        removed.ySet(Direction.UP, line, HIGHER_Y_SS);
        extents.ySet(Direction.UP, line, LOWER_Y_SS);
        extents.add(removed);

        var remaining = extents.without(removed);

        assertThat(remaining.yGet(Direction.UP, line, MIDDLE_LINE_Y_SS)).isEqualTo(LOWER_Y_SS);
        assertThat(extents.yGet(Direction.UP, line, MIDDLE_LINE_Y_SS)).isEqualTo(HIGHER_Y_SS);
    }
}
