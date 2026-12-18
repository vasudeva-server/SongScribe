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

package songscribe.dom;

import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * What {@link ElementWrite} promises about a write made on a detached element: the original is
 * never touched, a later write of a field wins, a dot count is written only where an element takes
 * one, and the accidental of another note is carried as the intent it was written with.
 */
class ElementWriteTest extends UnitTest {

    private static final int START = 3;
    private static final int FIRST_TARGET = 4;
    private static final int LAST_TARGET = 5;

    @Test
    void testAppliedAllLeavesTheOriginalAsItWasAndTheLaterWriteOfAFieldWins() {
        var original = note(START);

        var result = ElementWrite.appliedAll(original,
            new ElementWrite.SetStaffPosition(new StaffPosition(FIRST_TARGET)),
            new ElementWrite.SetStaffPosition(new StaffPosition(LAST_TARGET)));

        assertThat(result).isNotSameAs(original);
        assertThat(result.getStaffPosition()).isEqualTo(new StaffPosition(LAST_TARGET));
        assertThat(original.getStaffPosition()).isEqualTo(new StaffPosition(START));
    }

    @Test
    void testPitchedAsACarriedChoiceChoosesThatAccidental() {
        var source = new ElementWrite.Choose(Accidental.SHARP).applied(note(START));

        var result = ElementWrite.pitchedAs(source).applied(note(FIRST_TARGET));

        assertThat(result.accidentalState().intent()).isEqualTo(new AccidentalState.Chosen(Accidental.SHARP));
    }

    @Test
    void testPitchedAsANoteThatChoseNothingAdoptsWhatIsInForceWhereTheTargetStands() {
        var source = new ElementWrite.Adopt().applied(note(START));

        var result = ElementWrite.pitchedAs(source).applied(note(FIRST_TARGET));

        assertThat(result.accidentalState().intent()).isEqualTo(new AccidentalState.Adopting());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("elementsThatTakeDots")
    void testWithDotsGivesAnElementTheDotsAndLeavesTheOriginalAsItWas(String name, Supplier<StaffElement> factory) {
        var original = factory.get();

        var result = ElementWrite.withDots(original, Dots.ONE);

        assertThat(((Dottable) result).dots()).isEqualTo(Dots.ONE);
        assertThat(((Dottable) original).dots()).isEqualTo(Dots.NONE);
    }

    private static Stream<Arguments> elementsThatTakeDots() {
        Supplier<StaffElement> note = () -> note(START);
        Supplier<StaffElement> rest = StaffElementFactory::crotchetRest;

        return Stream.of(Arguments.of("note", note), Arguments.of("rest", rest));
    }

    @Test
    void testWithDotsAnswersAnElementThatTakesNoDotsItself() {
        var barline = singleBarline();

        assertThat(ElementWrite.withDots(barline, Dots.ONE)).isSameAs(barline);
    }
}
