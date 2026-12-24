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

import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A note value with its dots, and the rules that its duration obeys in every time unit.
 */
public record NoteDurationCase(NoteValue value, Dots dots) {

    /** The duration of a note with no tuplet, in one time unit. */
    @FunctionalInterface
    public interface TimeUnit {
        int duration(NoteValue value, Dots dots);
    }

    public static Stream<NoteDurationCase> every() {
        return Arrays.stream(NoteValue.values())
            .flatMap(value -> Arrays.stream(Dots.values()).map(dots -> new NoteDurationCase(value, dots)));
    }

    /**
     * Asserts that in {@code unit} this duration is exactly the plain one lengthened by the dots:
     * {@code dotted × 2^d = plain × (2^(d+1) − 1)} for {@code d} dots.
     */
    public void assertDotsAreExact(TimeUnit unit) {
        var plain = unit.duration(value, Dots.NONE);
        var dotted = unit.duration(value, dots);
        var count = dots.count();

        assertThat(dotted * (1 << count)).isEqualTo(plain * ((1 << (count + 1)) - 1));
    }

    /** Asserts that in {@code unit} each plain note value lasts exactly twice the next shorter one. */
    public static void assertEachValueLastsTwiceTheNext(TimeUnit unit) {
        var values = NoteValue.values();

        for (var i = 1; i < values.length; i++) {
            assertThat(unit.duration(values[i - 1], Dots.NONE))
                .as("%s against %s", values[i - 1], values[i])
                .isEqualTo(unit.duration(values[i], Dots.NONE) * 2);
        }
    }
}
