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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A key change draws cancellation naturals when it goes between sharps and flats, or from either
 * into the key with no accidentals, and never when it starts from the key with no accidentals.
 */
class KeyTest extends UnitTest {

    private record KeyChange(Key source, Key target) {

        @Override
        public String toString() {
            return source + " to " + target;
        }
    }

    static Stream<KeyChange> keyChanges() {
        return Stream.of(Key.values())
            .flatMap(source -> Stream.of(Key.values()).map(target -> new KeyChange(source, target)));
    }

    private static boolean hasSharps(Key key) {
        return key.fifths() > 0;
    }

    private static boolean hasFlats(Key key) {
        return key.fifths() < 0;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChanges")
    void testAKeyChangeCancelsWhenItLeavesSharpsOrFlatsForTheOtherSideOrForNoAccidentals(KeyChange change) {
        var source = change.source();
        var target = change.target();
        var leavesSharps = hasSharps(source) && !hasSharps(target);
        var leavesFlats = hasFlats(source) && !hasFlats(target);

        assertThat(target.cancels(source)).isEqualTo(leavesSharps || leavesFlats);
    }
}
