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

import static org.assertj.core.api.Assertions.assertThat;

/** {@link PlayingNoteMarker}: a read gives back what was written, on both sides of each sign bit. */
class PlayingNoteMarkerTest extends UnitTest {

    private static final List<Integer> INDEXES = List.of(
        0,
        (int) Byte.MAX_VALUE,
        Byte.MAX_VALUE + 1,
        Byte.toUnsignedInt((byte) -1),
        Byte.toUnsignedInt((byte) -1) + 1,
        PlayingNoteMarker.MAX_INDEX);

    @ParameterizedTest
    @MethodSource("markers")
    void testAReadGivesBackTheMarkerThatWasWritten(PlayingNoteMarker marker) throws Exception {
        assertThat(PlayingNoteMarker.from(marker.toMessage())).isEqualTo(marker);
    }

    static Stream<PlayingNoteMarker> markers() {
        return INDEXES.stream()
            .flatMap(line -> INDEXES.stream().map(element -> new PlayingNoteMarker(line, element)));
    }
}
