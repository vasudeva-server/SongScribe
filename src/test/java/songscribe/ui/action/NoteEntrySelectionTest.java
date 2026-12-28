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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.AccidentalState;
import songscribe.dom.ArticulationType;
import songscribe.dom.Dots;
import songscribe.dom.NoteElement;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.EntryChoices;

import static org.assertj.core.api.Assertions.assertThat;

class NoteEntrySelectionTest extends UnitTest {

    private record DecorationCase(String description, EntryChoices choices, Predicate<NoteElement> isCarried) {

        @Override
        public String toString() {
            return description;
        }
    }

    @BeforeAll
    void setUpEditMode() {
        MockEnvHelper.setupMockEnv();
    }

    /** The entry state lives for the process, so other test classes read it too. */
    @AfterEach
    void resetEntryState() {
        EditModeManager.getEntryState().reset();
    }

    static Stream<DecorationCase> decorationCases() {
        var dotCases = Stream.of(Dots.values())
            .filter(dots -> dots != Dots.NONE)
            .map(dots -> new DecorationCase(
                dots.name(),
                EntryChoices.DEFAULT.withDots(dots),
                note -> note.dots() == dots
            ));
        var accidentalCases = Stream.of(Accidental.values())
            .map(accidental -> new DecorationCase(
                accidental.name(),
                EntryChoices.DEFAULT.withAccidental(accidental),
                note -> note.accidentalState() instanceof AccidentalState.Chosen chosen
                    && chosen.sounding() == accidental
            ));
        var articulationCases = Stream.of(ArticulationType.values())
            .map(articulation -> new DecorationCase(
                articulation.name(),
                EntryChoices.DEFAULT.withArticulation(articulation),
                note -> note.hasArticulation(articulation)
            ));

        return Stream.of(dotCases, accidentalCases, articulationCases).flatMap(cases -> cases);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("decorationCases")
    void testAResetLeavesTheNextNoteUndecorated(DecorationCase testCase) {
        var entryState = EditModeManager.getEntryState();

        entryState.choose(testCase.choices());
        assertThat(testCase.isCarried().test(newNote())).as("the next note carries the choice").isTrue();

        entryState.reset();

        var note = newNote();
        assertThat(note.dots()).isEqualTo(Dots.NONE);
        assertThat(note.accidentalState()).isInstanceOf(AccidentalState.Adopting.class);
        assertThat(note.getArticulations()).isEmpty();
    }

    private static NoteElement newNote() {
        return (NoteElement) NoteEntrySelection.newElement();
    }
}
