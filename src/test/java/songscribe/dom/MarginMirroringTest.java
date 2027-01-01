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

package songscribe.dom;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class MarginMirroringTest extends UnitTest {

    @ParameterizedTest
    @EnumSource(MarginMirroring.class)
    void testThePagesAlternateFromTheSideOfTheFirstUnlessThereIsNoMirroring(MarginMirroring mirroring) {
        var expectedSides = switch (mirroring) {
            case NONE -> List.of(PageSide.RIGHT_HAND, PageSide.RIGHT_HAND, PageSide.RIGHT_HAND);
            case FIRST_PAGE_RIGHT -> List.of(PageSide.RIGHT_HAND, PageSide.LEFT_HAND, PageSide.RIGHT_HAND);
            case FIRST_PAGE_LEFT -> List.of(PageSide.LEFT_HAND, PageSide.RIGHT_HAND, PageSide.LEFT_HAND);
        };

        var sides = IntStream.range(0, expectedSides.size()).mapToObj(mirroring::sideOf).toList();

        assertThat(sides).isEqualTo(expectedSides);
    }
}
