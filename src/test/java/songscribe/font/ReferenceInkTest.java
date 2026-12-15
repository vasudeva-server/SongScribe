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

package songscribe.font;

import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The middle of a reference's ink, measured downward from the baseline. */
class ReferenceInkTest extends UnitTest {

    private static final Offset<Double> TOLERANCE = within(1.0e-9);

    private record CenterCase(
        String description,
        double aboveBaselineSs,
        double heightSs,
        double expectedCenterYSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<CenterCase> centerCases() {
        return Stream.of(
            new CenterCase("ink ending at the baseline", 2.0, 2.0, -1.0),
            new CenterCase("ink stopping above the baseline", 3.0, 1.0, -2.5),
            new CenterCase("ink reaching below the baseline", 1.0, 4.0, 1.0),
            new CenterCase("ink centered on the baseline", 1.5, 3.0, 0.0));
    }

    @ParameterizedTest
    @MethodSource("centerCases")
    void testCenterYSsIsMeasuredDownwardFromTheBaseline(CenterCase testCase) {
        var ink = new ReferenceInk(testCase.aboveBaselineSs(), testCase.heightSs());

        assertThat(ink.centerYSs()).isCloseTo(testCase.expectedCenterYSs(), TOLERANCE);
    }
}
