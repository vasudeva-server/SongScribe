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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * A note holds one articulation per type: a put over an articulation of the same type keeps the
 * notator's hand-placed position, and copying articulations from a snapshot does too, which is how
 * an undo puts back the articulation that an edit replaced.
 */
class NoteElementArticulationsTest extends UnitTest {

    private static final double REPLACED_X_OFFSET_SS = 1.5;
    private static final double REPLACED_Y_OFFSET_SS = -2.25;
    private static final double SOURCE_X_OFFSET_SS = -0.75;
    private static final double SOURCE_Y_OFFSET_SS = 3.5;

    @ParameterizedTest(name = "{0}")
    @EnumSource(ArticulationType.class)
    void testAPutOverAnArticulationOfTheSameTypeTakesItsOffsetsAndReplacesIt(ArticulationType type) {
        var note = crotchet();
        var replaced = placedArticulationOn(note, type, REPLACED_X_OFFSET_SS, REPLACED_Y_OFFSET_SS);
        var replacement = new Articulation(type);

        note.putArticulation(replacement);

        assertThat(replacement.getUserXOffsetSs()).isEqualTo(REPLACED_X_OFFSET_SS);
        assertThat(replacement.getUserYOffsetSs()).isEqualTo(REPLACED_Y_OFFSET_SS);
        assertThat(note.getArticulations()).containsExactly(replacement).doesNotContain(replaced);
        assertThat(note.findArticulation(type)).isSameAs(replacement);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(ArticulationType.class)
    void testCopyingArticulationsOntoANoteHoldingTheTypeLeavesTheSourcesOffsets(ArticulationType type) {
        var note = crotchet();
        var source = crotchet();
        placedArticulationOn(note, type, REPLACED_X_OFFSET_SS, REPLACED_Y_OFFSET_SS);
        placedArticulationOn(source, type, SOURCE_X_OFFSET_SS, SOURCE_Y_OFFSET_SS);

        note.copyArticulationsFrom(source);

        var held = note.findArticulation(type);
        assertThat(held).isNotNull();
        assertThat(held.getUserXOffsetSs()).isEqualTo(SOURCE_X_OFFSET_SS);
        assertThat(held.getUserYOffsetSs()).isEqualTo(SOURCE_Y_OFFSET_SS);
    }

    private static Articulation placedArticulationOn(
            NoteElement note, ArticulationType type, double xOffsetSs, double yOffsetSs) {
        var articulation = new Articulation(type);
        note.putArticulation(articulation);
        articulation.setUserXOffsetSs(xOffsetSs);
        articulation.setUserYOffsetSs(yOffsetSs);

        return articulation;
    }
}
