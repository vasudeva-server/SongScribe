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
                5.19),
            new ScoringCase(
                "stems up from far below the staff, falling",
                List.of(new StemInput(0.0, -8, 1, false), new StemInput(1.9563, -9, 1, false)),
                Direction.UP,
                0.19,
                0.0),
            new ScoringCase(
                "stems down from far above the staff, falling",
                List.of(new StemInput(0.0, 13, 1, false), new StemInput(1.9563, 12, 1, false)),
                Direction.DOWN,
                0.0,
                -0.19),
            new ScoringCase(
                "two inner notes on opposite sides of equal ends, stems up",
                List.of(
                    new StemInput(0.0, 0, 1, false),
                    new StemInput(2.066, 4, 1, true),
                    new StemInput(3.632, -5, 1, false),
                    new StemInput(5.6981, 0, 1, false)),
                Direction.UP,
                4.5,
                4.5),
            new ScoringCase(
                "two inner notes on opposite sides of equal ends, stems down",
                List.of(
                    new StemInput(0.0, 1, 1, false),
                    new StemInput(2.066, 5, 1, false),
                    new StemInput(3.632, -5, 1, true),
                    new StemInput(5.6981, 1, 1, false)),
                Direction.DOWN,
                -4.81,
                -4.81),
            new ScoringCase(
                "alternating wave of five",
                List.of(
                    new StemInput(0.0, -2, 1, false),
                    new StemInput(2.066, 0, 1, false),
                    new StemInput(3.6702, -2, 1, false),
                    new StemInput(5.7362, 0, 1, false),
                    new StemInput(8.5424, -2, 1, false)),
                Direction.UP,
                3.0,
                3.0),
            new ScoringCase(
                "rise then fall in a run of five",
                List.of(
                    new StemInput(0.0, -2, 1, false),
                    new StemInput(1.816, -1, 1, false),
                    new StemInput(3.882, 1, 1, true),
                    new StemInput(5.6981, 0, 1, false),
                    new StemInput(7.5141, -1, 1, false)),
                Direction.UP,
                2.81,
                2.81),
            new ScoringCase(
                "forced down from far below, rising",
                List.of(new StemInput(0.0, -6, 1, true), new StemInput(1.816, -5, 1, true)),
                Direction.DOWN,
                -5.5,
                -5.19),
            new ScoringCase(
                "forced down from far below, falling",
                List.of(new StemInput(0.0, -5, 1, true), new StemInput(1.816, -6, 1, true)),
                Direction.DOWN,
                -5.19,
                -5.5),
            new ScoringCase(
                "forced stems down from far below, a run of three",
                List.of(
                    new StemInput(0.0, -6, 1, true),
                    new StemInput(2.066, -4, 1, true),
                    new StemInput(3.882, -5, 1, true)),
                Direction.DOWN,
                -5.5,
                -5.19),
            new ScoringCase(
                "forced stems up from far above, falling",
                List.of(new StemInput(0.0, 8, 1, true), new StemInput(1.9563, 7, 1, true)),
                Direction.UP,
                6.5,
                6.19),
            new ScoringCase(
                "near-flat rising pair",
                List.of(new StemInput(0.0, 0, 1, false), new StemInput(2.8062, 1, 1, true)),
                Direction.UP,
                2.81,
                3.0),
            new ScoringCase(
                "near-flat falling pair",
                List.of(new StemInput(0.0, 1, 1, true), new StemInput(1.816, 0, 1, false)),
                Direction.UP,
                3.0,
                2.81),
            new ScoringCase(
                "near-flat valley of three",
                List.of(
                    new StemInput(0.0, 1, 1, true),
                    new StemInput(1.816, 0, 1, false),
                    new StemInput(3.632, 1, 1, true)),
                Direction.UP,
                2.81,
                2.81),
            new ScoringCase(
                "near-flat rise at the end of three",
                List.of(
                    new StemInput(0.0, 0, 1, false),
                    new StemInput(1.816, 0, 1, false),
                    new StemInput(4.6222, 1, 1, true)),
                Direction.UP,
                2.81,
                3.19),
            new ScoringCase(
                "near-flat fall at the start of three",
                List.of(
                    new StemInput(0.0, 1, 1, true),
                    new StemInput(1.816, 0, 1, false),
                    new StemInput(3.632, 0, 1, false)),
                Direction.UP,
                3.19,
                2.81),
            new ScoringCase(
                "long flat beam of eight with a last note one step up",
                List.of(
                    new StemInput(0.0, 0, 1, false),
                    new StemInput(3.4283, 0, 1, false),
                    new StemInput(6.8566, 0, 1, false),
                    new StemInput(10.2849, 0, 1, false),
                    new StemInput(13.7132, 0, 1, false),
                    new StemInput(17.1415, 0, 1, false),
                    new StemInput(20.5698, 0, 1, false),
                    new StemInput(23.9981, 1, 1, false)),
                Direction.DOWN,
                -3.0,
                -3.0),
            new ScoringCase(
                "long beam of eight rising by one step at the end",
                List.of(
                    new StemInput(0.0, -1, 1, false),
                    new StemInput(3.4283, -1, 1, false),
                    new StemInput(6.8566, -1, 1, false),
                    new StemInput(10.2849, -1, 1, false),
                    new StemInput(13.7132, -1, 1, false),
                    new StemInput(17.1415, -1, 1, false),
                    new StemInput(20.5698, -1, 1, false),
                    new StemInput(23.9981, 0, 1, false)),
                Direction.UP,
                2.81,
                3.0),
            new ScoringCase(
                "zigzag of seven rising, stems down",
                List.of(
                    new StemInput(0.0, -2, 1, true),
                    new StemInput(2.5266, 0, 1, false),
                    new StemInput(4.8032, -1, 1, true),
                    new StemInput(7.3298, 1, 1, false),
                    new StemInput(9.6064, 0, 1, false),
                    new StemInput(12.133, 2, 1, false),
                    new StemInput(15.3455, 1, 1, false)),
                Direction.DOWN,
                -3.81,
                -2.81),
            new ScoringCase(
                "zigzag of seven rising, starting on the middle line",
                List.of(
                    new StemInput(0.0, 0, 1, false),
                    new StemInput(2.2766, -1, 1, true),
                    new StemInput(4.8032, 1, 1, false),
                    new StemInput(7.0798, 0, 1, false),
                    new StemInput(9.6064, 2, 1, false),
                    new StemInput(11.883, 1, 1, false),
                    new StemInput(14.4096, 3, 1, false)),
                Direction.DOWN,
                -2.81,
                -2.81),
            new ScoringCase(
                "equal pitches far below the staff",
                List.of(new StemInput(0.0, -9, 1, false), new StemInput(2.5042, -9, 1, false)),
                Direction.UP,
                0.0,
                0.0),
            new ScoringCase(
                "three equal pitches far below the staff",
                List.of(
                    new StemInput(0.0, -9, 1, false),
                    new StemInput(2.5042, -9, 1, false),
                    new StemInput(5.0084, -9, 1, false)),
                Direction.UP,
                0.0,
                0.0),
            new ScoringCase(
                "forced ends around a wave of four",
                List.of(
                    new StemInput(0.0, 1, 1, true),
                    new StemInput(2.2542, -2, 1, false),
                    new StemInput(6.0494, -1, 1, false),
                    new StemInput(8.3036, -3, 1, false),
                    new StemInput(10.8078, -2, 1, false),
                    new StemInput(13.562, 1, 1, true)),
                Direction.UP,
                2.81,
                2.81),
            new ScoringCase(
                "zigzag of six falling then rising",
                List.of(
                    new StemInput(0.0, -2, 1, false),
                    new StemInput(2.2542, -4, 1, false),
                    new StemInput(4.7584, -3, 1, false),
                    new StemInput(7.0126, -5, 1, false),
                    new StemInput(10.8568, -4, 1, false),
                    new StemInput(13.611, -2, 1, false)),
                Direction.UP,
                1.81,
                1.81));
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
