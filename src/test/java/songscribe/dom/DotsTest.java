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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

/**
 * {@link Dots#augment}'s promise that every {@link NoteValue} augments to an exact integer at
 * {@link NoteValue#TICKS_PER_QUARTER}, the tick base in the model.
 */
class DotsTest extends UnitTest {

    private static final NoteDurationCase.TimeUnit MODEL_TICKS =
        (value, dots) -> dots.augment(value.ticks());

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.NoteDurationCase#every")
    void testAugmentIsExactForEveryNoteValueAndDots(NoteDurationCase testCase) {
        testCase.assertDotsAreExact(MODEL_TICKS);
    }

    @Test
    void testEachNoteValueLastsTwiceTheNext() {
        NoteDurationCase.assertEachValueLastsTwiceTheNext(MODEL_TICKS);
    }
}
