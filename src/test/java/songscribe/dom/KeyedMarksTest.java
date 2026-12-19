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

import java.util.EnumMap;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A put over a mark held under the same key keeps the notator's hand-placed position, and
 * replacing a store's marks with copies of a snapshot's keeps the snapshot's positions, which is
 * how an undo puts back a mark that an edit replaced.
 */
class KeyedMarksTest extends UnitTest {

    private static final UserOffset REPLACED_OFFSET = new UserOffset(new Ss(1.5), new Ss(-2.25));
    private static final UserOffset SOURCE_OFFSET = new UserOffset(new Ss(-0.75), new Ss(3.5));

    @ParameterizedTest(name = "{0}")
    @EnumSource(ArticulationType.class)
    void testAPutOverAMarkUnderTheSameKeyTakesItsOffsetsAndReplacesIt(ArticulationType key) {
        var marks = newMarks();
        var replaced = placedMarkIn(marks, key, REPLACED_OFFSET);
        var replacement = new Articulation(key);

        marks.put(replacement);

        assertThat(replacement.getUserOffset()).isEqualTo(REPLACED_OFFSET);
        assertThat(marks.view()).containsExactly(replacement).doesNotContain(replaced);
        assertThat(marks.find(key)).isSameAs(replacement);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(ArticulationType.class)
    void testReplacingWithCopiesOverAMarkUnderTheSameKeyLeavesTheSourcesOffsets(ArticulationType key) {
        var marks = newMarks();
        var source = newMarks();
        placedMarkIn(marks, key, REPLACED_OFFSET);
        placedMarkIn(source, key, SOURCE_OFFSET);

        marks.replaceWithCopiesOf(source);

        var held = marks.find(key);
        assertThat(held).isNotNull();
        assertThat(held.getUserOffset()).isEqualTo(SOURCE_OFFSET);
    }

    private static KeyedMarks<ArticulationType, Articulation> newMarks() {
        return new KeyedMarks<>(
            new EnumMap<>(ArticulationType.class), Articulation::getType, Articulation::copy);
    }

    private static Articulation placedMarkIn(
            KeyedMarks<ArticulationType, Articulation> marks,
            ArticulationType key,
            UserOffset offset) {
        var mark = new Articulation(key);
        marks.put(mark);
        mark.setUserOffset(offset);

        return mark;
    }
}
