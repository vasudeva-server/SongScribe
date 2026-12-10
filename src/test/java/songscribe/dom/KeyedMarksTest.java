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

    private static final double REPLACED_X_OFFSET_SS = 1.5;
    private static final double REPLACED_Y_OFFSET_SS = -2.25;
    private static final double SOURCE_X_OFFSET_SS = -0.75;
    private static final double SOURCE_Y_OFFSET_SS = 3.5;

    @ParameterizedTest(name = "{0}")
    @EnumSource(ArticulationType.class)
    void testAPutOverAMarkUnderTheSameKeyTakesItsOffsetsAndReplacesIt(ArticulationType key) {
        var marks = newMarks();
        var replaced = placedMarkIn(marks, key, REPLACED_X_OFFSET_SS, REPLACED_Y_OFFSET_SS);
        var replacement = new Articulation(key);

        marks.put(replacement);

        assertThat(replacement.getUserXOffsetSs()).isEqualTo(REPLACED_X_OFFSET_SS);
        assertThat(replacement.getUserYOffsetSs()).isEqualTo(REPLACED_Y_OFFSET_SS);
        assertThat(marks.view()).containsExactly(replacement).doesNotContain(replaced);
        assertThat(marks.find(key)).isSameAs(replacement);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(ArticulationType.class)
    void testReplacingWithCopiesOverAMarkUnderTheSameKeyLeavesTheSourcesOffsets(ArticulationType key) {
        var marks = newMarks();
        var source = newMarks();
        placedMarkIn(marks, key, REPLACED_X_OFFSET_SS, REPLACED_Y_OFFSET_SS);
        placedMarkIn(source, key, SOURCE_X_OFFSET_SS, SOURCE_Y_OFFSET_SS);

        marks.replaceWithCopiesOf(source);

        var held = marks.find(key);
        assertThat(held).isNotNull();
        assertThat(held.getUserXOffsetSs()).isEqualTo(SOURCE_X_OFFSET_SS);
        assertThat(held.getUserYOffsetSs()).isEqualTo(SOURCE_Y_OFFSET_SS);
    }

    private static KeyedMarks<ArticulationType, Articulation> newMarks() {
        return new KeyedMarks<>(
            new EnumMap<>(ArticulationType.class), Articulation::getType, Articulation::copy);
    }

    private static Articulation placedMarkIn(
            KeyedMarks<ArticulationType, Articulation> marks,
            ArticulationType key,
            double xOffsetSs,
            double yOffsetSs) {
        var mark = new Articulation(key);
        marks.put(mark);
        mark.setUserXOffsetSs(xOffsetSs);
        mark.setUserYOffsetSs(yOffsetSs);

        return mark;
    }
}
