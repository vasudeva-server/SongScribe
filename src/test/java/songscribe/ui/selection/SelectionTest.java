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

package songscribe.ui.selection;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.hit.HitTarget;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * Where an arrow and a Shift+arrow land from a selection, and how a range follows its elements
 * through the edits of its line.
 */
class SelectionTest extends UnitTest {

    private static final int LINE_LENGTH = 6;

    private static final int FOUR_NOTE_LINE = 0;
    private static final int TWO_NOTE_LINE = 1;
    private static final int EMPTY_LINE = 2;
    private static final int LAST_LINE = 3;

    private static final int FOUR_NOTE_LINE_END = 3;
    private static final int TWO_NOTE_LINE_END = 1;
    private static final int LAST_NOTE = 1;
    private static final int TERMINAL = 2;

    /** Lines of four notes, two notes, nothing, and two notes before the song's terminal. */
    private static Song fourLineSong() {
        return songOfLines(List.of(
            List.of(quaver(), quaver(), quaver(), quaver()),
            List.of(quaver(), quaver()),
            List.of(),
            List.of(quaver(), quaver(), finalDoubleBarline())));
    }

    /** An element of {@link #fourLineSong} by the line it is on. */
    private record Element(int line, int index) {}

    /**
     * @param from  the anchor of the selected range
     * @param focus the index of its other end
     * @param to    null when the selection stays
     */
    private record StepCase(
        String description,
        Element from,
        int focus,
        Selection.Step step,
        @Nullable Element to
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static StepCase fromOne(
        String description, Element from, Selection.Step step, @Nullable Element to
    ) {
        return new StepCase(description, from, from.index(), step, to);
    }

    static Stream<StepCase> stepCases() {
        var previous = Selection.Step.PREVIOUS;
        var next = Selection.Step.NEXT;

        return Stream.of(
            new StepCase("several, previous", new Element(FOUR_NOTE_LINE, 0), FOUR_NOTE_LINE_END, previous,
                new Element(FOUR_NOTE_LINE, 2)),
            new StepCase("several, next", new Element(FOUR_NOTE_LINE, 0), FOUR_NOTE_LINE_END, next,
                new Element(FOUR_NOTE_LINE, 1)),
            fromOne("one, previous", new Element(FOUR_NOTE_LINE, 2), previous, new Element(FOUR_NOTE_LINE, 1)),
            fromOne("one, next", new Element(FOUR_NOTE_LINE, 1), next, new Element(FOUR_NOTE_LINE, 2)),
            fromOne("first of a line, previous", new Element(TWO_NOTE_LINE, 0), previous,
                new Element(FOUR_NOTE_LINE, FOUR_NOTE_LINE_END)),
            fromOne("last of a line, next", new Element(FOUR_NOTE_LINE, FOUR_NOTE_LINE_END), next,
                new Element(TWO_NOTE_LINE, 0)),
            fromOne("first of the song, previous", new Element(FOUR_NOTE_LINE, 0), previous, null),
            fromOne("above an empty line, next", new Element(TWO_NOTE_LINE, TWO_NOTE_LINE_END), next, null),
            fromOne("below an empty line, previous", new Element(LAST_LINE, 0), previous, null),
            fromOne("last note of the song, next", new Element(LAST_LINE, LAST_NOTE), next, null),
            fromOne("the terminal, previous", new Element(LAST_LINE, TERMINAL), previous,
                new Element(LAST_LINE, LAST_NOTE)),
            fromOne("the terminal, next", new Element(LAST_LINE, TERMINAL), next, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stepCases")
    void testAnArrowSelectsTheNeighboringElement(StepCase testCase) {
        var song = fourLineSong();
        var from = testCase.from();
        var selection = new Selection.Range(song.getLine(from.line()), from.index(), testCase.focus());

        var stepped = selection.stepped(testCase.step());

        var to = testCase.to();
        var expected = to == null ? null : Selection.Range.single(song.getLine(to.line()), to.index());
        assertThat(stepped).isEqualTo(expected);
    }

    @ParameterizedTest
    @MethodSource("selectedLineCases")
    void testAnArrowTreatsASelectedLineAsAllOfItsElements(Selection.Step step, int landing) {
        var line = fourLineSong().getLine(FOUR_NOTE_LINE);
        var selection = new Selection.Target(line, new HitTarget.StaffLine());

        assertThat(selection.stepped(step)).isEqualTo(Selection.Range.single(line, landing));
    }

    static Stream<Arguments> selectedLineCases() {
        return Stream.of(
            Arguments.of(Selection.Step.PREVIOUS, 2),
            Arguments.of(Selection.Step.NEXT, 1));
    }

    static Stream<Arguments> selectionsOfNoElement() {
        var song = fourLineSong();
        var noteLine = song.getLine(FOUR_NOTE_LINE);

        return Stream.of(
            Arguments.of(new Selection.Target(song.getLine(EMPTY_LINE), new HitTarget.StaffLine())),
            Arguments.of(new Selection.Target(noteLine, new HitTarget.Lyric(noteLine.getElement(0), Script.LATIN))));
    }

    @ParameterizedTest
    @MethodSource("selectionsOfNoElement")
    void testAnArrowDoesNothingWhenNoElementIsSelected(Selection selection) {
        for (var step : Selection.Step.values()) {
            assertThat(selection.stepped(step)).as("%s", step).isNull();
        }
    }

    /**
     * @param target null when the focus cannot move
     */
    private record ExtensionCase(
        String description,
        Element focus,
        Selection.Step step,
        @Nullable Integer target
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ExtensionCase> extensionCases() {
        var previous = Selection.Step.PREVIOUS;
        var next = Selection.Step.NEXT;

        return Stream.of(
            new ExtensionCase("previous", new Element(FOUR_NOTE_LINE, 2), previous, 1),
            new ExtensionCase("next", new Element(FOUR_NOTE_LINE, 2), next, FOUR_NOTE_LINE_END),
            new ExtensionCase("previous from the first element", new Element(FOUR_NOTE_LINE, 0), previous, null),
            new ExtensionCase("next from the last element", new Element(FOUR_NOTE_LINE, FOUR_NOTE_LINE_END), next,
                null),
            new ExtensionCase("next onto the terminal", new Element(LAST_LINE, LAST_NOTE), next, null),
            new ExtensionCase("next from the terminal", new Element(LAST_LINE, TERMINAL), next, null),
            new ExtensionCase("previous from the terminal", new Element(LAST_LINE, TERMINAL), previous, LAST_NOTE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("extensionCases")
    void testAShiftArrowMovesTheFocusByOneShortOfTheTerminal(ExtensionCase testCase) {
        var focus = testCase.focus();
        var range = Selection.Range.single(fourLineSong().getLine(focus.line()), focus.index());

        assertThat(range.extensionTarget(testCase.step())).isEqualTo(testCase.target());
    }

    private record Ends(int anchor, int focus) {}

    /**
     * @param after null when nothing of the range survives
     */
    private record SpliceCase(String description, Ends before, Consumer<Line> edit, @Nullable Ends after) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Consumer<Line> insertionAt(int index) {
        return line -> line.insertRun(index, List.of(quaver()));
    }

    private static Consumer<Line> deletionOf(int begin, int end) {
        return line -> line.deleteElements(line.effectiveRange(new ElementRange(begin, end)));
    }

    static Stream<SpliceCase> spliceCases() {
        var range = new Ends(2, 3);
        var backward = new Ends(4, 1);

        return Stream.of(
            new SpliceCase("insertion before", range, insertionAt(1), new Ends(3, 4)),
            new SpliceCase("insertion at the first element", range, insertionAt(2), new Ends(3, 4)),
            new SpliceCase("insertion inside", range, insertionAt(3), new Ends(2, 4)),
            new SpliceCase("insertion after", range, insertionAt(4), new Ends(2, 3)),
            new SpliceCase("deletion before", range, deletionOf(0, 0), new Ends(1, 2)),
            new SpliceCase("deletion of the first element", range, deletionOf(2, 2), new Ends(2, 2)),
            new SpliceCase("deletion of the last element", range, deletionOf(3, 3), new Ends(2, 2)),
            new SpliceCase("deletion across the first element", range, deletionOf(1, 2), new Ends(1, 1)),
            new SpliceCase("deletion across the last element", range, deletionOf(3, 4), new Ends(2, 2)),
            new SpliceCase("deletion of every element", range, deletionOf(2, 3), null),
            new SpliceCase("deletion after", range, deletionOf(4, 5), new Ends(2, 3)),
            new SpliceCase("backward, deletion inside", backward, deletionOf(2, 3), new Ends(2, 1)),
            new SpliceCase("backward, the anchor deleted", backward, deletionOf(4, 4), new Ends(3, 1)),
            new SpliceCase("backward, the focus deleted", backward, deletionOf(1, 1), new Ends(3, 1)),
            new SpliceCase("two insertions, taken in order", range, insertionAt(0).andThen(insertionAt(4)),
                new Ends(3, 5)),
            new SpliceCase("replacement inside", range, line -> line.setElement(2, crotchetRest()),
                new Ends(2, 3)),
            new SpliceCase("insertion on another line", range,
                line -> insertionAt(0).accept(line.getSong().getLine(line.index() + 1)), new Ends(2, 3)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spliceCases")
    void testARangeFollowsItsElementsThroughAnEdit(SpliceCase testCase) {
        var line = lineOfQuavers(LINE_LENGTH);
        var before = testCase.before();
        var range = new Selection.Range(line, before.anchor(), before.focus());
        var batch = ChangeNotifications.changeOf(line, testCase.edit()).getBatch();

        var spliced = range.after(batch);

        var after = testCase.after();
        var expected = after == null ? null : new Selection.Range(line, after.anchor(), after.focus());
        assertThat(spliced).isEqualTo(expected);
    }
}
