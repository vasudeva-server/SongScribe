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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.AccidentalState;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Dots;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.ui.edit.EntryChoices;

import static org.assertj.core.api.Assertions.assertThat;

class NoteEntrySelectionTest extends UnitTest {

    private record DecorationCase(String description, EntryChoices choices) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DecorationCase> decorationCases() {
        var dotCases = Stream.of(Dots.values())
            .filter(dots -> dots != Dots.NONE)
            .map(dots -> new DecorationCase(dots.name(), EntryChoices.DEFAULT.withDots(dots)));
        var accidentalCases = Stream.of(Accidental.values())
            .map(accidental -> new DecorationCase(
                accidental.name(),
                EntryChoices.DEFAULT.withAccidental(accidental)
            ));
        var articulationCases = Stream.of(ArticulationType.values())
            .map(articulation -> new DecorationCase(
                articulation.name(),
                EntryChoices.DEFAULT.withArticulation(articulation)
            ));
        var undecoratedCases = Stream.of(new DecorationCase("no choice", EntryChoices.DEFAULT));

        return Stream.of(dotCases, accidentalCases, articulationCases, undecoratedCases)
            .flatMap(cases -> cases);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("decorationCases")
    void testANewNoteHasExactlyTheChosenDecorations(DecorationCase testCase) {
        var choices = testCase.choices();

        var note = (NoteElement) NoteEntrySelection.newElement(choices);

        assertThat(note.dots()).isEqualTo(choices.dots());
        var accidental = choices.accidental();

        if (accidental == null) {
            assertThat(note.accidentalState()).isInstanceOf(AccidentalState.Adopting.class);
        } else {
            assertThat(note.accidentalState()).isInstanceOfSatisfying(
                AccidentalState.Chosen.class,
                chosen -> assertThat(chosen.sounding()).isEqualTo(accidental)
            );
        }

        assertThat(note.getArticulations())
            .extracting(Articulation::getType)
            .containsExactlyInAnyOrderElementsOf(choices.articulations());
    }

    @ParameterizedTest
    @EnumSource(Dots.class)
    void testARestInRestModeHasTheChosenDots(Dots dots) {
        var element = NoteEntrySelection.newElement(EntryChoices.DEFAULT.withRestMode(true).withDots(dots));

        assertThat(element).isInstanceOfSatisfying(
            RestElement.class,
            rest -> assertThat(rest.dots()).isEqualTo(dots)
        );
    }
}
