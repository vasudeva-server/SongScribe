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
package songscribe.dom;

import java.util.Objects;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link BeatsPerMinute#from}: the conversion at the file boundary accepts exactly the values from
 * {@link BeatsPerMinute#MIN} to {@link BeatsPerMinute#MAX}.
 */
class BeatsPerMinuteTest extends UnitTest {

    @Test
    void testOfConvertsExactlyTheValuesInTheRangeAndKeepsThem() {
        var tried = IntStream.concat(
            IntStream.of(Integer.MIN_VALUE, -1, 0),
            IntStream.concat(
                IntStream.rangeClosed(BeatsPerMinute.MIN - 1, BeatsPerMinute.MAX + 1),
                IntStream.of(Integer.MAX_VALUE)));

        var converted = tried.mapToObj(BeatsPerMinute::from)
            .filter(Objects::nonNull)
            .map(BeatsPerMinute::value)
            .toList();

        assertThat(converted)
            .containsExactlyElementsOf(IntStream.rangeClosed(BeatsPerMinute.MIN, BeatsPerMinute.MAX).boxed().toList());
    }
}
