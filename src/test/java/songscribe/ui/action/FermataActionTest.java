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

package songscribe.ui.action;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.NoteValue;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.ui.selection.Selection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * The Fermata command is off while the selected element is inside a tuplet, its two ends and a
 * grace note included, and on for the notes next to the tuplet.
 */
class FermataActionTest extends UnitTest {

    /** Covers a grace note, and has a quaver before it and one after it. */
    private static final ElementRange TRIPLET = new ElementRange(1, 4);

    private static final int GRACE_INDEX = 2;
    private static final int MIDDLE_INDEX = 3;

    private record EnabledCase(String description, int selectedIndex, boolean expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<EnabledCase> enabledCases() {
        return Stream.of(
            new EnabledCase("the note just before the tuplet", TRIPLET.begin() - 1, true),
            new EnabledCase("the first note of the tuplet", TRIPLET.begin(), false),
            new EnabledCase("a grace note inside the tuplet", GRACE_INDEX, false),
            new EnabledCase("a middle note of the tuplet", MIDDLE_INDEX, false),
            new EnabledCase("the last note of the tuplet", TRIPLET.end(), false),
            new EnabledCase("the note just after the tuplet", TRIPLET.end() + 1, true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("enabledCases")
    void testTheCommandIsOffOnlyForAnElementInsideATuplet(EnabledCase testCase) {
        var action = actionWithSelected(lineWithTriplet(), testCase.selectedIndex());

        assertThat(action.updateEnabledState()).isEqualTo(testCase.expected());
    }

    private static Line lineWithTriplet() {
        var song = songOfLines(List.of(quaver(), quaver(), graceQuaver(), quaver(), quaver(), quaver()));
        var line = song.getLine(0);
        addInEdit(song, () -> tripletOver(line, TRIPLET, NoteValue.EIGHTH));

        return line;
    }

    private FermataAction actionWithSelected(Line line, int index) {
        var env = MockEnvHelper.setupMockEnv(messageCenter);
        var selection = Selection.Range.single(line, index);
        var coordinator = env.coordinator();

        when(coordinator.getSelectedElementRange()).thenReturn(selection.elementRange());
        when(coordinator.requireRange()).thenReturn(selection);
        when(coordinator.getRangeSize()).thenReturn(selection.range().size());

        return FermataAction.createAction(new ActionContext(env.frame(), messageCenter));
    }
}
