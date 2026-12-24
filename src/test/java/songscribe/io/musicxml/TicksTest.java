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

package songscribe.io.musicxml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.NoteDurationCase;

/**
 * {@link Ticks#DIVISIONS}'s promise that every note value and dot count lasts a whole number of
 * ticks in a MusicXML file.
 */
class TicksTest extends UnitTest {

    private static final NoteDurationCase.TimeUnit MUSICXML_TICKS =
        (value, dots) -> Ticks.performed(value, dots, null);

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.NoteDurationCase#every")
    void testDotsAreExactForEveryNoteValueAndDots(NoteDurationCase testCase) {
        testCase.assertDotsAreExact(MUSICXML_TICKS);
    }

    @Test
    void testEachNoteValueLastsTwiceTheNext() {
        NoteDurationCase.assertEachValueLastsTwiceTheNext(MUSICXML_TICKS);
    }
}
