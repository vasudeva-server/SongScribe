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

package songscribe.ui;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.dom.Key;
import songscribe.dom.Song;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.ui.component.ScoreView;
import songscribe.ui.selection.SelectionCoordinator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;

/**
 * A beam turns as a whole when the user flips the stems of the selection or returns them to
 * automatic, also when the selection holds only a note tied to a note of the beam.
 */
class MusicEditOperationsTest extends UnitTest {

    private static final int BEAMED_LINE = 0;
    private static final int LINE_AFTER_BEAMED = 1;

    /** The two quavers under the beam in every song here. */
    private static final ElementRange BEAMED = new ElementRange(0, 1);

    /** The note after the beam, which the last note of the beam is tied to. */
    private static final ElementRange TIED_ON_BEAMED_LINE = ElementRange.single(BEAMED.end() + 1);

    private static final ElementRange TIED_ON_NEXT_LINE = ElementRange.single(0);

    private static final String BEAM_TIED_WITHIN_LINE = "Q Q ~ Q";

    private SelectionCoordinator coordinator;
    private MusicEditOperations operations;

    /** The class's one instance serves every test, so each needs a selection of its own. */
    @BeforeEach
    void createOperations() {
        coordinator = new SelectionCoordinator(mock(ScoreView.class));
        operations = new MusicEditOperations(coordinator);
    }

    /**
     * A song whose first two notes a beam is to join, and a selection in it.
     *
     * @param description  the selection, as the test's display name
     * @param notations    the compact notation of each line
     * @param selectedLine the index of the line that holds the selection
     * @param selected     the selected elements
     */
    private record StemCase(String description, List<String> notations, int selectedLine, ElementRange selected) {

        Song song() {
            return compactSong(Key.NO_ACCIDENTALS, notations.toArray(String[]::new));
        }
    }

    static Stream<StemCase> stemCases() {
        return Stream.of(
            new StemCase("the beam", List.of(BEAM_TIED_WITHIN_LINE), BEAMED_LINE, BEAMED),
            new StemCase("only a note tied to a note of the beam",
                List.of(BEAM_TIED_WITHIN_LINE), BEAMED_LINE, TIED_ON_BEAMED_LINE),
            new StemCase("only a note on the next line, tied to a note of the beam",
                List.of("Q Q ~", "Q"), LINE_AFTER_BEAMED, TIED_ON_NEXT_LINE)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemCases")
    void testAFlipTurnsEveryNoteOfTheBeam(StemCase testCase) {
        var song = testCase.song();
        var beam = addBeam(song);
        var flipped = beam.direction().opposite();
        select(song, testCase.selectedLine(), testCase.selected());

        operations.flipStemDirection();

        assertBeamPoints(beam, flipped);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemCases")
    void testAReturnToAutomaticTurnsEveryNoteOfTheBeam(StemCase testCase) {
        var song = testCase.song();
        var beam = addBeam(song);
        var automatic = beam.direction();
        select(song, BEAMED_LINE, BEAMED);
        operations.flipStemDirection();
        select(song, testCase.selectedLine(), testCase.selected());

        operations.autoStemDirection();

        assertBeamPoints(beam, automatic);
    }

    @Test
    void testAFlipOfTheTiedNoteAfterAFlipOfTheBeamTurnsTheWholeBeamBack() {
        var song = compactSong(Key.NO_ACCIDENTALS, BEAM_TIED_WITHIN_LINE);
        var beam = addBeam(song);
        var original = beam.direction();
        select(song, BEAMED_LINE, BEAMED);
        operations.flipStemDirection();
        select(song, BEAMED_LINE, TIED_ON_BEAMED_LINE);

        operations.flipStemDirection();

        assertBeamPoints(beam, original);
    }

    private static Beam addBeam(Song song) {
        return addInEdit(song, () -> beamOver(song.getLine(BEAMED_LINE), BEAMED));
    }

    private void select(Song song, int lineIndex, ElementRange range) {
        coordinator.selectRange(song.getLine(lineIndex), range);
    }

    private static void assertBeamPoints(Beam beam, Direction direction) {
        assertThat(beam.direction()).isEqualTo(direction);
        assertThat(beam.members()).allSatisfy(
            member -> assertThat(member.note().direction()).isEqualTo(direction));
    }
}
