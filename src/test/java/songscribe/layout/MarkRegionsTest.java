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
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The invariant a {@link MarkRegions} carries: a mark has a region, and its highest region starts
 * at the mark's top edge.
 */
class MarkRegionsTest extends UnitTest {

    private static final double REGION_WIDTH_SS = 2.0;

    private static final double REGION_HEIGHT_SS = 1.0;

    private static final double LOWER_REGION_Y_SS = 3.0;

    private static final double TOP_OFFSET_SS = 1.5;

    private record RejectedCase(String description, List<CollisionRegion> regions) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RejectedCase> rejectedCases() {
        return Stream.of(
            new RejectedCase("no region", List.of()),
            new RejectedCase("the highest region below the top edge",
                List.of(new CollisionRegion(0, TOP_OFFSET_SS, REGION_WIDTH_SS, REGION_HEIGHT_SS))),
            new RejectedCase("the highest region above the top edge",
                List.of(new CollisionRegion(0, -TOP_OFFSET_SS, REGION_WIDTH_SS, REGION_HEIGHT_SS))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedCases")
    void testARegionListThatBreaksTheInvariantIsRejected(RejectedCase rejectedCase) {
        assertThatThrownBy(() -> new MarkRegions(rejectedCase.regions()))
            .isInstanceOf(RuntimeException.class);
    }

    @Test
    void testTopAlignedMovesTheHighestRegionToTheTopEdgeAndReportsTheShift() {
        var aligned = MarkRegions.topAligned(List.of(
            new CollisionRegion(0, TOP_OFFSET_SS + LOWER_REGION_Y_SS, REGION_WIDTH_SS, REGION_HEIGHT_SS),
            new CollisionRegion(0, TOP_OFFSET_SS, REGION_WIDTH_SS, REGION_HEIGHT_SS)));

        assertThat(aligned.topYSs()).isEqualTo(TOP_OFFSET_SS);
        assertThat(aligned.regions().all())
            .extracting(CollisionRegion::yOffsetSs)
            .containsExactlyInAnyOrder(LOWER_REGION_Y_SS, 0.0);
    }
}
