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

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.LineStartNotation;
import songscribe.dom.Script;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.layout.LineLayouts;
import songscribe.ui.component.RecordedBeep;
import songscribe.ui.selection.SelectionCoordinator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * What {@link LineStartAction} promises: the selections for which it is on, what it acts on, and when it
 * beeps. The rules of where a line can start are tested in {@code LineStartsTest}.
 */
class LineStartActionTest extends UnitTest {

    private static final int REFUSED_BEEPS = 1;

    /**
     * @param before in the notation of {@link LineStartNotation}, with a {@code ^} at the selected element
     */
    private record PerformCase(String description, String before, String after, int beeps) {

        static PerformCase toggles(String description, String before, String after) {
            return new PerformCase(description, before, after, 0);
        }

        static PerformCase refuses(String description, String before) {
            return new PerformCase(description, before, before.replace("^", ""), REFUSED_BEEPS);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PerformCase> elementCases() {
        return Stream.concat(
            noteAndLyricCases(),
            Stream.of(
                PerformCase.toggles("the host of a grace note, whose lyric is on the grace note",
                    "*N=a N=b g/=c ^N N=d", "*N=a N=b | *g/=c N N=d"),
                PerformCase.toggles("a rest in front of a word start",
                    "*N=a N=b ^R N=c N=d", "*N=a N=b | *R N=c N=d"),
                PerformCase.refuses("a rest in front of a note with no lyric", "*N=a N=b ^R N N=c N=d")));
    }

    static Stream<PerformCase> noteAndLyricCases() {
        return Stream.of(
            PerformCase.toggles("a word start that starts no line",
                "*N=a N=b ^N=c N=d", "*N=a N=b | *N=c N=d"),
            PerformCase.toggles("a line start",
                "*N=a N=b | ^*N=c N=d", "*N=a N=b N=c N=d"),
            PerformCase.refuses("a later syllable of a word", "*N=a N=b N=c- ^N=d N=e"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("elementCases")
    void testASelectedNoteOrRestIsToggledOrRefusedWithOneBeep(PerformCase testCase) {
        assertPerforms(testCase, SelectionCoordinator::selectSingleElement);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("noteAndLyricCases")
    void testASelectedLyricIsToggledOrRefusedWithOneBeep(PerformCase testCase) {
        assertPerforms(testCase, (coordinator, line, index) ->
            coordinator.selectLyric(line.getElement(index), Script.LATIN));
    }

    /** Selects the element at an index of a line, or its lyric. */
    private interface Selector {
        void select(SelectionCoordinator coordinator, Line line, int index);
    }

    private void assertPerforms(PerformCase testCase, Selector selector) {
        var line = LineStartNotation.song(testCase.before()).getLine(0);
        var selectedIndex = LineStartNotation.marked(testCase.before()).elementIndex();
        var action = actionWithSelection(coordinator -> selector.select(coordinator, line, selectedIndex));

        assertThat(action.updateEnabledState()).as("the command is on").isTrue();

        try (var recordedBeep = new RecordedBeep()) {
            action.perform(this);
            recordedBeep.assertCount(testCase.beeps());
        }

        assertThat(LineStartNotation.notation(line)).isEqualTo(testCase.after());
    }

    @Test
    void testARefusalThatAnAlertExplainsDoesNotBeepAndChangesNothing() {
        var line = LineLayouts.narrowestSongToFit(
            fillerCount -> LineStartNotation.song("*N=a N=b N=c N=d" + LineLayouts.fillerNotation(fillerCount)),
            0).getLine(0);
        var notationBefore = LineStartNotation.notation(line);
        var noteThatNeedsABarline = 2;
        var action = actionWithSelection(coordinator -> coordinator.selectSingleElement(line, noteThatNeedsABarline));

        try (var recordedBeep = new RecordedBeep()) {
            action.perform(this);
            recordedBeep.assertCount(0);
        }

        assertThat(LineStartNotation.notation(line)).isEqualTo(notationBefore);
    }

    private record DisabledCase(String description, BiConsumer<SelectionCoordinator, Line> select) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static final String LINE_WITH_BARLINE = "*N=a N=b | N=c N=d";
    private static final int BARLINE_INDEX = 2;
    private static final ElementRange TWO_NOTES = new ElementRange(0, 1);

    static Stream<DisabledCase> disabledCases() {
        return Stream.of(
            new DisabledCase("nothing", (_, _) -> { }),
            new DisabledCase("a barline", (coordinator, line) -> coordinator.selectSingleElement(line, BARLINE_INDEX)),
            new DisabledCase("two notes", (coordinator, line) -> coordinator.selectRange(line, TWO_NOTES)),
            new DisabledCase("a whole line", SelectionCoordinator::selectLine));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("disabledCases")
    void testTheCommandIsOffForASelectionThatIsNotOneNoteRestOrLyric(DisabledCase testCase) {
        var line = LineStartNotation.song(LINE_WITH_BARLINE).getLine(0);
        var action = actionWithSelection(coordinator -> testCase.select().accept(coordinator, line));

        assertThat(action.updateEnabledState()).isFalse();
    }

    private LineStartAction actionWithSelection(Consumer<SelectionCoordinator> select) {
        var env = MockEnvHelper.setupMockEnv(messageCenter);
        var coordinator = new SelectionCoordinator(env.score());
        when(env.score().getSelectionCoordinator()).thenReturn(coordinator);
        select.accept(coordinator);

        return LineStartAction.createAction(new ActionContext(env.frame(), messageCenter));
    }
}
