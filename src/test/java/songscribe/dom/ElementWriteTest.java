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

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.note;

/**
 * What {@link ElementWrite} promises about a write made on a detached element: a copy leaves the
 * original untouched, a later write of a field wins, a write in place refuses an element on a
 * line, and the accidental of another note is carried as the intent it was written with.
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

    private record IntentCase(ElementWrite<? super NoteElement> sourceWrite, Object expectedIntent) {}

    private static Stream<IntentCase> accidentalIntentCases() {
        return Stream.of(
            new IntentCase(new ElementWrite.Choose(Accidental.SHARP), new AccidentalState.Chosen(Accidental.SHARP)),
            new IntentCase(new ElementWrite.Adopt(), new AccidentalState.Adopting()));
    }

    @ParameterizedTest
    @MethodSource("accidentalIntentCases")
    void testAccidentalIntentOfCarriesTheIntentTheSourceWasWrittenWith(IntentCase intentCase) {
        var source = (NoteElement) intentCase.sourceWrite().applied(note(START));

        var result = ElementWrite.accidentalIntentOf(source).applied(note(FIRST_TARGET));

        assertThat(result.accidentalState().intent()).isEqualTo(intentCase.expectedIntent());
    }

    @Test
    void testWriteDetachedLandsTheWritesOnTheElementInOrder() {
        var note = note(START);

        ElementWrite.writeDetached(note,
            new ElementWrite.SetStaffPosition(new StaffPosition(FIRST_TARGET)),
            new ElementWrite.SetStaffPosition(new StaffPosition(LAST_TARGET)));

        assertThat(note.getStaffPosition()).isEqualTo(new StaffPosition(LAST_TARGET));
    }

    @Test
    void testWriteDetachedRefusesAnElementOnALineAndWritesNothing() {
        var note = (NoteElement) songOfLines(List.of(note(START))).getLine(0).getElement(0);
        var write = new ElementWrite.SetStaffPosition(new StaffPosition(FIRST_TARGET));

        assertThatThrownBy(() -> ElementWrite.writeDetached(note, write)).isInstanceOf(IllegalStateException.class);
        assertThat(note.getStaffPosition()).isEqualTo(new StaffPosition(START));
    }
}
