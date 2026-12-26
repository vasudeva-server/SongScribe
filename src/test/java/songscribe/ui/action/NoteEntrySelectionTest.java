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

package songscribe.ui.action;

import java.util.function.Predicate;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.AccidentalState;
import songscribe.dom.ArticulationType;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;

import static org.assertj.core.api.Assertions.assertThat;

class NoteEntrySelectionTest extends UnitTest {

    private record DecorationCase(String description, SelectableUIAction action, Predicate<NoteElement> isCarried) {}

    @BeforeAll
    void initializeActions() {
        Actions.initialize(MockEnvHelper.setupMockEnv().frame());
    }

    private Stream<DecorationCase> decorationCases() {
        var dotCases = Actions.DOT_ACTION_GROUP.getActions()
            .stream()
            .map(action -> new DecorationCase(
                action.dots().name(),
                action,
                note -> note.dots() == action.dots()
            ));
        var accidentalCases = Actions.ACCIDENTAL_ACTION_GROUP.getActions()
            .stream()
            .map(action -> new DecorationCase(
                action.getAccidental().name(),
                action,
                note -> note.accidentalState() instanceof AccidentalState.Chosen chosen
                    && chosen.sounding() == action.getAccidental()
            ));
        var articulationCases = Stream.of(
            new DecorationCase(
                ArticulationType.ACCENT.name(),
                Actions.ACCENT_ACTION,
                note -> note.hasArticulation(ArticulationType.ACCENT)
            ),
            new DecorationCase(
                ArticulationType.STACCATO.name(),
                Actions.STACCATO_ACTION,
                note -> note.hasArticulation(ArticulationType.STACCATO)
            )
        );

        return Stream.of(dotCases, accidentalCases, articulationCases).flatMap(cases -> cases);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("decorationCases")
    void testClearedDecorationsLeaveTheNextNoteUndecorated(DecorationCase testCase) {
        var action = testCase.action();

        try {
            action.setSelected(true);
            assertThat(testCase.isCarried().test(newCrotchet())).isTrue();

            NoteEntrySelection.clearNoteDecorations();

            var note = newCrotchet();
            assertThat(note.dots()).isEqualTo(Dots.NONE);
            assertThat(note.accidentalState()).isInstanceOf(AccidentalState.Adopting.class);
            assertThat(note.getArticulations()).isEmpty();
        } finally {
            action.setSelected(false);
        }
    }

    private static NoteElement newCrotchet() {
        return (NoteElement) NoteEntrySelection.newElement(ElementType.CROTCHET);
    }
}
