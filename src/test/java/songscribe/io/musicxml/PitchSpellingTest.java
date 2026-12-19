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
package songscribe.io.musicxml;

import org.audiveris.proxymusic.Step;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.PitchClass;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link PitchSpelling} writes each pitch class as the {@code <step>} of the same letter, and
 * reads each {@code <step>} as the staff position of that letter.
 */
class PitchSpellingTest extends UnitTest {

    private static final int OCTAVE = 4;

    private static final int HALF_SPACES_BETWEEN_ADJACENT_LETTERS = 1;

    @ParameterizedTest
    @EnumSource(PitchClass.class)
    void testEveryPitchClassIsWrittenAsTheStepOfItsLetter(PitchClass pitchClass) {
        assertThat(PitchSpelling.stepFor(pitchClass).name()).isEqualTo(pitchClass.name());
    }

    @Test
    void testEachStepAboveTheLastReadsOneHalfStaffSpaceHigher() {
        var letters = new Step[] {Step.C, Step.D, Step.E, Step.F, Step.G, Step.A, Step.B};

        for (var i = 1; i < letters.length; i++) {
            var lower = PitchSpelling.staffPositionFor(letters[i - 1], OCTAVE).value();
            var higher = PitchSpelling.staffPositionFor(letters[i], OCTAVE).value();

            assertThat(lower - higher)
                .as("%s above %s", letters[i], letters[i - 1])
                .isEqualTo(HALF_SPACES_BETWEEN_ADJACENT_LETTERS);
        }
    }
}
