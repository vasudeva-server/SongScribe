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

import static org.assertj.core.api.Assertions.assertThat;

/** What the tests of the springs of a line assert about two springs. */
final class SpringAssertions {

    private SpringAssertions() {}

    /** @param gap names the gap in a failure message */
    static void assertSameLengths(Spring actual, Spring expected, String gap) {
        assertThat(actual.restSs()).as("the rest of %s", gap).isEqualTo(expected.restSs());
        assertThat(actual.strutSs()).as("the strut of %s", gap).isEqualTo(expected.strutSs());
        assertThat(actual.floorWithRoomSs()).as("the floor of %s", gap).isEqualTo(expected.floorWithRoomSs());
        assertThat(actual.naturalLengthSs())
            .as("the natural length of %s", gap)
            .isEqualTo(expected.naturalLengthSs());
    }
}
