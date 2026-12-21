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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;

/**
 * {@link NoteElement#isTiedToNext()}'s invariant across a conversion: a tied note converted by
 * {@link StaffElement#convertedFrom} to any note type stays tied exactly when the converted note
 * can carry a tie. The two forced-stem rules, {@link NoteElement#stemOpposesNaturalDirection()}
 * and {@link NoteElement#stemCountsAsForcedInBeam()}, over every head region and stem direction.
 */
class NoteElementTest extends UnitTest {

    private static final int TIED = 3;
    private static final int MIDDLE_LINE = 0;
    private static final int BELOW_MIDDLE_LINE = 3;
    private static final int ABOVE_MIDDLE_LINE = -3;

    static Stream<ElementType> noteTypes() {
        return Stream.of(ElementType.values()).filter(ElementType::isNote);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("noteTypes")
    void testATiedNoteConvertedToANoteTypeStaysTiedOnlyWhenItCanCarryATie(ElementType targetType) {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED + " ~ " + TIED);
        var tied = song.getLine(0).noteAt(0);

        assertThat(tied.isTiedToNext()).as("the fixture reaches the case only if the source is tied").isTrue();

        var converted = (NoteElement) StaffElement.convertedFrom(targetType, tied);

        assertThat(converted.isTiedToNext()).isEqualTo(converted.canCarryTie());
    }

    private record ForcedStemCase(
        String description,
        NoteElement note,
        boolean opposesNaturalDirection,
        boolean countsAsForcedInBeam) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ForcedStemCase> forcedStemCases() {
        var up = new Stem.Forced(Direction.UP);
        var down = new Stem.Forced(Direction.DOWN);

        return Stream.of(
            new ForcedStemCase("below the middle line, stem up", note(BELOW_MIDDLE_LINE, up), false, false),
            new ForcedStemCase("below the middle line, stem down", note(BELOW_MIDDLE_LINE, down), true, true),
            new ForcedStemCase("above the middle line, stem up", note(ABOVE_MIDDLE_LINE, up), true, true),
            new ForcedStemCase("above the middle line, stem down", note(ABOVE_MIDDLE_LINE, down), false, false),
            new ForcedStemCase("on the middle line, stem up", note(MIDDLE_LINE, up), true, false),
            new ForcedStemCase("on the middle line, stem down", note(MIDDLE_LINE, down), false, false),
            new ForcedStemCase("grace note above the middle line", graceQuaver(ABOVE_MIDDLE_LINE), false, false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("forcedStemCases")
    void testAStemOpposesItsNaturalDirectionOnlyWhenItPointsAwayFromWhereItsHeadWouldTurnIt(
        ForcedStemCase testCase) {
        assertThat(testCase.note().stemOpposesNaturalDirection()).isEqualTo(testCase.opposesNaturalDirection());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("forcedStemCases")
    void testAStemCountsAsForcedInABeamOnlyWhenItsHeadIsOffTheMiddleLineAndItOpposesItsNaturalDirection(
        ForcedStemCase testCase) {
        assertThat(testCase.note().stemCountsAsForcedInBeam()).isEqualTo(testCase.countsAsForcedInBeam());
    }
}
