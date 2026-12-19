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

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/** {@link DiatonicPitch#staffPosition()} puts each letter step one half staff space higher. */
class DiatonicPitchTest extends UnitTest {

    private static final int ANCHOR_OCTAVE = 4;

    private static final int ANCHOR_POSITION = 0;

    private static final int OTHER_OCTAVE = 5;

    private static final int HALF_SPACES_PER_STEP = 1;

    @Test
    void testB4IsAtPositionZero() {
        assertThat(new DiatonicPitch(PitchClass.B, ANCHOR_OCTAVE).staffPosition())
            .isEqualTo(ANCHOR_POSITION);
    }

    @Test
    void testEachLetterAboveTheLastWithinAnOctaveIsOneHalfSpaceHigher() {
        var letters = PitchClass.values();

        for (var i = 1; i < letters.length; i++) {
            var lower = new DiatonicPitch(letters[i - 1], OTHER_OCTAVE).staffPosition();
            var higher = new DiatonicPitch(letters[i], OTHER_OCTAVE).staffPosition();

            assertThat(lower - higher)
                .as("%s above %s", letters[i], letters[i - 1])
                .isEqualTo(HALF_SPACES_PER_STEP);
        }
    }

    @Test
    void testCOfTheNextOctaveIsOneHalfSpaceAboveB() {
        var b = new DiatonicPitch(PitchClass.B, ANCHOR_OCTAVE).staffPosition();
        var c = new DiatonicPitch(PitchClass.C, ANCHOR_OCTAVE + 1).staffPosition();

        assertThat(b - c).isEqualTo(HALF_SPACES_PER_STEP);
    }
}
