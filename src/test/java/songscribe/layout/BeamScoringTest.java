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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.layout.BeamScoring.StemInput;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Corpus: the beam positions LilyPond 2.26 reports ({@code Beam.positions}, read in
 * {@code after-line-breaking}) for the same stems, in staff spaces, Y up from the middle staff
 * line. Each row's stems are the stems LilyPond engraved for the notes named in its description,
 * with the X positions LilyPond gave them.
 */
class BeamScoringTest extends UnitTest {

    /** LilyPond prints positions to two decimals, and the quant offsets differ from it by hundredths. */
    private static final double LILYPOND_TOLERANCE_SS = 0.02;

    private record ScoringCase(
        String description,
        List<StemInput> stems,
        Direction direction,
        double expectedLeftYUpSs,
        double expectedRightYUpSs
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<ScoringCase> lilyPondCases() {
        return Stream.of(
            new ScoringCase(
                "equal pitches on the middle line",
                List.of(new StemInput(0.0, 0, 1, false), new StemInput(1.6042, 0, 1, false)),
                Direction.DOWN,
                -3.0,
                -3.0),
            new ScoringCase(
                "rising pair",
                List.of(new StemInput(0.0, -2, 1, false), new StemInput(1.6042, -1, 1, false)),
                Direction.UP,
                2.0,
                2.19),
            new ScoringCase(
                "falling pair",
                List.of(new StemInput(0.0, 2, 1, false), new StemInput(1.6042, 0, 1, false)),
                Direction.DOWN,
                -2.19,
                -2.81),
            new ScoringCase(
                "rising run of three",
                List.of(
                    new StemInput(0.0, -2, 1, false),
                    new StemInput(1.6042, -1, 1, false),
                    new StemInput(3.6984, 0, 1, false)),
                Direction.UP,
                2.19,
                2.81),
            new ScoringCase(
                "valley between equal ends",
                List.of(
                    new StemInput(0.0, 0, 1, false),
                    new StemInput(1.6042, -2, 1, false),
                    new StemInput(3.2084, 0, 1, false)),
                Direction.UP,
                3.0,
                3.0),
            new ScoringCase(
                "forced ends around a valley",
                List.of(
                    new StemInput(0.0, 1, 1, true),
                    new StemInput(1.4742, -2, 1, false),
                    new StemInput(3.0784, 1, 1, true)),
                Direction.UP,
                2.81,
                2.81),
            new ScoringCase(
                "zigzag of four",
                List.of(
                    new StemInput(0.0, 3, 1, false),
                    new StemInput(2.0942, -1, 1, true),
                    new StemInput(3.6984, -2, 1, true),
                    new StemInput(5.3026, 0, 1, false)),
                Direction.DOWN,
                -3.5,
                -3.5),
            new ScoringCase(
                "stems up from far below the staff",
                List.of(new StemInput(0.0, -6, 1, false), new StemInput(1.6042, -5, 1, false)),
                Direction.UP,
                0.0,
                0.19),
            new ScoringCase(
                "stems down from far above the staff",
                List.of(new StemInput(0.0, 5, 1, false), new StemInput(1.6042, 6, 1, false)),
                Direction.DOWN,
                -0.19,
                0.0),
            new ScoringCase(
                "eighth then thirty-second",
                List.of(new StemInput(0.0, -2, 1, false), new StemInput(2.0942, 0, 3, false)),
                Direction.UP,
                3.0,
                3.5),
            new ScoringCase(
                "eighth then thirty-second on one pitch",
                List.of(new StemInput(0.0, -1, 1, false), new StemInput(1.6042, -1, 3, false)),
                Direction.UP,
                2.81,
                2.81),
            new ScoringCase(
                "sixteenths falling",
                List.of(new StemInput(0.0, 1, 2, false), new StemInput(1.6042, -1, 2, true)),
                Direction.DOWN,
                -3.0,
                -3.5),
            new ScoringCase(
                "sixteenths rising into thirty-seconds",
                List.of(
                    new StemInput(0.0, -2, 2, false),
                    new StemInput(1.6042, -1, 2, false),
                    new StemInput(3.2084, 0, 3, false),
                    new StemInput(4.8126, 1, 3, true)),
                Direction.UP,
                3.0,
                3.81),
            new ScoringCase(
                "forced stems rising",
                List.of(new StemInput(0.0, 2, 1, true), new StemInput(1.6042, 3, 1, true)),
                Direction.UP,
                3.5,
                3.81),
            new ScoringCase(
                "forced stems falling in a run of three",
                List.of(
                    new StemInput(0.0, 3, 1, true),
                    new StemInput(1.6042, 2, 1, true),
                    new StemInput(3.6984, 1, 1, true)),
                Direction.UP,
                3.81,
                3.19),
            new ScoringCase(
                "forced pair just above the middle line",
                List.of(new StemInput(0.0, 1, 1, true), new StemInput(1.6042, 2, 1, true)),
                Direction.UP,
                3.19,
                3.5),
            new ScoringCase(
                "up then down through the middle",
                List.of(
                    new StemInput(0.0, -2, 1, false),
                    new StemInput(1.6042, 0, 1, false),
                    new StemInput(3.2084, 2, 1, true),
                    new StemInput(4.6826, -1, 1, false)),
                Direction.UP,
                3.5,
                3.5),
            new ScoringCase(
                "three steps rising below the middle line",
                List.of(
                    new StemInput(0.0, -3, 1, false),
                    new StemInput(2.0942, -2, 1, false),
                    new StemInput(3.6984, -1, 1, false)),
                Direction.UP,
                2.19,
                2.81),
            new ScoringCase(
                "five steps rising across the middle line",
                List.of(
                    new StemInput(0.0, -1, 1, false),
                    new StemInput(1.6042, 0, 1, false),
                    new StemInput(3.2084, 1, 1, true),
                    new StemInput(4.8126, 2, 1, true),
                    new StemInput(6.4168, 3, 1, true)),
                Direction.UP,
                2.81,
                4.0),
            new ScoringCase(
                "forced stems far above the staff",
                List.of(new StemInput(0.0, 14, 1, true), new StemInput(2.0942, 12, 1, true)),
                Direction.UP,
                9.5,
                9.0),
            new ScoringCase(
                "stems up from far below the staff, wide pair",
                List.of(new StemInput(0.0, -9, 1, false), new StemInput(1.9563, -8, 1, false)),
                Direction.UP,
                0.0,
                0.19),
            new ScoringCase(
                "forced sixteenths on one pitch",
                List.of(new StemInput(0.0, 5, 2, true), new StemInput(1.6042, 5, 2, true)),
                Direction.UP,
                5.19,
                5.19));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lilyPondCases")
    void testSolveMatchesLilyPond(ScoringCase testCase) {
        var solved = BeamScoring.solve(testCase.stems(), testCase.direction());

        var xSpan = testCase.stems().getLast().xSs() - testCase.stems().getFirst().xSs();
        var rightYUpSs = solved.leftYUpSs() + solved.slopeYUp() * xSpan;

        assertThat(solved.leftYUpSs()).isCloseTo(testCase.expectedLeftYUpSs(), within(LILYPOND_TOLERANCE_SS));
        assertThat(rightYUpSs).isCloseTo(testCase.expectedRightYUpSs(), within(LILYPOND_TOLERANCE_SS));
    }
}
