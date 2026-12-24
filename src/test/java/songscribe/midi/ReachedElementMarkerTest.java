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

package songscribe.midi;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementLocation;

import static org.assertj.core.api.Assertions.assertThat;

/** {@link ReachedElementMarker}: a read gives back what was written, on both sides of each sign bit. */
class ReachedElementMarkerTest extends UnitTest {

    private static final List<Integer> INDEXES = List.of(
        0,
        (int) Byte.MAX_VALUE,
        Byte.MAX_VALUE + 1,
        Byte.toUnsignedInt((byte) -1),
        Byte.toUnsignedInt((byte) -1) + 1,
        (int) Short.MAX_VALUE,
        Short.MAX_VALUE + 1,
        ReachedElementMarker.MAX_INDEX);

    @ParameterizedTest
    @MethodSource("locations")
    void testAReadGivesBackTheLocationThatWasWritten(ElementLocation location) throws Exception {
        assertThat(ReachedElementMarker.from(ReachedElementMarker.toMessage(location))).isEqualTo(location);
    }

    static Stream<ElementLocation> locations() {
        return INDEXES.stream()
            .flatMap(line -> INDEXES.stream().map(element -> new ElementLocation(line, element)));
    }
}
