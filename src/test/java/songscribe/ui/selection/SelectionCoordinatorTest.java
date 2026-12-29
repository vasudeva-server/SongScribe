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
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.Spanning;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.dom.TupletValidator;
import songscribe.hit.HitTarget;
import songscribe.ui.component.ScoreView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverRest;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.ui.selection.ChangeNotifications.changeOf;

/**
 * What {@link SelectionCoordinator#revalidate} promises about the selection it leaves after a
 * change to the song, and about the answers on its elements; that each change of the selection or of
 * the active line is announced once, and that a call that changes nothing announces nothing; what a selected line offers; whose lyric the selection edits; that the anchor stays through
 * repeated extensions; which lines show a selected tie; and which lines a change of the selection
 * repaints.
 */
class SelectionCoordinatorTest extends UnitTest {

    private static final int LINE_LENGTH = 6;
    private static final int LINE_INDEX = 0;
    private static final int EMPTY_LINE_INDEX = 1;
    private static final int LINE_ABOVE_MOVED_INDEX = 1;
    private static final int MOVED_LINE_INDEX = LINE_ABOVE_MOVED_INDEX + 1;
    private static final int TIE_ANCHOR_LINE_INDEX = 1;
    private static final int TIE_END_LINE_INDEX = 2;
    private static final int SELECTED_BEGIN = 2;
    private static final int SELECTED_END = 3;
    private static final ElementRange SELECTED = new ElementRange(SELECTED_BEGIN, SELECTED_END);
    private static final int BEFORE_SELECTED = SELECTED.begin() - 1;
    private static final int AFTER_SELECTED = SELECTED.end() + 1;
    private static final int LYRIC_INDEX = 0;
    private static final int GRACE_INDEX = 0;
    private static final int HOST_INDEX = GRACE_INDEX + 1;
    private static final int BARLINE_INDEX = 1;
    private static final ElementRange TRIPLET_SITE = new ElementRange(SELECTED_BEGIN, AFTER_SELECTED);

    private ScoreView scoreView;
    private SelectionCoordinator coordinator;

    /** The class's one instance serves every test, so each needs a coordinator and a score view of its own. */
    @BeforeEach
    void createCoordinator() {
        scoreView = mock(ScoreView.class);
        coordinator = new SelectionCoordinator(scoreView);
    }

    @Test
    void testRangeWhoseNotesAreDeletedIsDroppedAndAnnounced() {
        var line = lineOfQuavers(LINE_LENGTH);
        coordinator.selectRange(line, SELECTED);
        var notification = changeOf(messageCenter, line,
            edited -> edited.deleteElements(edited.effectiveRange(SELECTED)));
        clearInvocations(scoreView);

        coordinator.revalidate(notification);

        assertThat(coordinator.hasSelectedElements()).isFalse();
        verify(scoreView).selectionChanged();
    }

    @Test
    void testRangeShiftedByAnInsertionBeforeItMovesAndIsAnnounced() {
        var line = lineOfQuavers(LINE_LENGTH);
        coordinator.selectRange(line, SELECTED);
        var notification = changeOf(messageCenter, line,
            edited -> edited.insertRun(BEFORE_SELECTED, List.of(quaver())));
        clearInvocations(scoreView);

        coordinator.revalidate(notification);

        var range = coordinator.getRange();
        assertThat(range).isNotNull();
        assertThat(range.range()).isEqualTo(new ElementRange(SELECTED.begin() + 1, SELECTED.end() + 1));
        verify(scoreView).selectionChanged();
    }

    @Test
    void testRangeUntouchedByTheChangeIsNotAnnounced() {
        var line = lineOfQuavers(LINE_LENGTH);
        coordinator.selectRange(line, SELECTED);
        var notification = changeOf(messageCenter, line, edited -> edited.insertRun(AFTER_SELECTED, List.of(quaver())));
        clearInvocations(scoreView);

        coordinator.revalidate(notification);

        var range = coordinator.getRange();
        assertThat(range).isNotNull();
        assertThat(range.range()).isEqualTo(SELECTED);
        verify(scoreView, never()).selectionChanged();
    }

    @Test
    void testStaleTargetIsDroppedAndAnnounced() {
        var lyricNote = syllable("la", SyllableEnd.WORD_END);
        var line = songOfLines(List.of(List.of(lyricNote, crotchet(), crotchet()))).getLine(LINE_INDEX);
        coordinator.select(line, new HitTarget.Lyric(lyricNote, Script.LATIN));
        var notification =
            changeOf(messageCenter, line,
                edited -> edited.deleteElements(edited.effectiveRange(ElementRange.single(LYRIC_INDEX))));
        clearInvocations(scoreView);

        coordinator.revalidate(notification);

        assertThat(coordinator.getSelectedTarget()).isNull();
        assertThat(coordinator.getActiveLine()).isSameAs(line);
        verify(scoreView).selectionChanged();
    }

    @Test
    void testASelectedLyricStaysSelectedThroughAnEditThatLeavesItInPlace() {
        var lyricNote = syllable("la", SyllableEnd.WORD_END);
        var line = songOfLines(List.of(List.of(lyricNote, crotchet(), crotchet()))).getLine(LINE_INDEX);
        var lyric = new HitTarget.Lyric(lyricNote, Script.LATIN);
        coordinator.select(line, lyric);
        var notification = changeOf(messageCenter, line, edited -> edited.setElement(LYRIC_INDEX + 1, crotchetRest()));
        clearInvocations(scoreView);

        coordinator.revalidate(notification);

        assertThat(coordinator.getSelectedTarget()).isEqualTo(lyric);
        verify(scoreView, never()).selectionChanged();
    }

    @Test
    void testDeletingTheActiveLineLeavesNoLineActive() {
        var line = lineOfQuavers(LINE_LENGTH);
        coordinator.selectRange(line, SELECTED);

        var notification = changeOf(messageCenter, line, edited -> edited.getSong().deleteLine(edited.index()));
        clearInvocations(scoreView);

        coordinator.revalidate(notification);

        assertThat(coordinator.getActiveLine()).isNull();
        assertThat(coordinator.hasSelection()).isFalse();
        verify(scoreView).selectionChanged();
    }

    private record AnnouncementCase(
        String description,
        BiConsumer<SelectionCoordinator, Line> firstState,
        BiConsumer<SelectionCoordinator, Line> call,
        int announcements
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<AnnouncementCase> announcementCases() {
        return Stream.of(
            new AnnouncementCase("another range on the same line",
                (coordinator, line) -> coordinator.selectRange(line, SELECTED),
                (coordinator, line) -> coordinator.selectRange(line, TRIPLET_SITE), 1),
            new AnnouncementCase("a selected range to its line active with nothing selected",
                (coordinator, line) -> coordinator.selectRange(line, SELECTED),
                SelectionCoordinator::activateLine, 1),
            new AnnouncementCase("an active line with nothing selected to no active line",
                SelectionCoordinator::activateLine,
                (coordinator, _) -> coordinator.clearSelection(), 1),
            new AnnouncementCase("the same range again",
                (coordinator, line) -> coordinator.selectRange(line, SELECTED),
                (coordinator, line) -> coordinator.selectRange(line, SELECTED), 0),
            new AnnouncementCase("a clear when no line is active",
                (coordinator, _) -> coordinator.clearSelection(),
                (coordinator, _) -> coordinator.clearSelection(), 0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("announcementCases")
    void testAChangeIsAnnouncedOnceAndACallThatChangesNothingIsNot(AnnouncementCase testCase) {
        var line = lineOfQuavers(LINE_LENGTH);
        testCase.firstState().accept(coordinator, line);
        clearInvocations(scoreView);

        testCase.call().accept(coordinator, line);

        verify(scoreView, times(testCase.announcements())).selectionChanged();
    }

    @Test
    void testTheAnchorStaysThroughRepeatedExtensions() {
        var line = lineOfQuavers(LINE_LENGTH);
        coordinator.selectSingleElement(line, SELECTED_BEGIN);

        coordinator.extendSelectionTo(AFTER_SELECTED);

        assertThat(coordinator.requireRange().anchor()).isEqualTo(SELECTED_BEGIN);
        assertThat(coordinator.requireRange().range()).isEqualTo(new ElementRange(SELECTED_BEGIN, AFTER_SELECTED));

        coordinator.extendSelectionTo(BEFORE_SELECTED);

        assertThat(coordinator.requireRange().anchor()).isEqualTo(SELECTED_BEGIN);
        assertThat(coordinator.requireRange().range()).isEqualTo(new ElementRange(BEFORE_SELECTED, SELECTED_BEGIN));
    }

    /**
     * @param holderIndex null when the selection edits no lyric
     */
    private record SyllableHolderCase(
        String description,
        Line line,
        BiConsumer<SelectionCoordinator, Line> select,
        @Nullable Integer holderIndex
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<SyllableHolderCase> syllableHolderCases() {
        return Stream.of(
            new SyllableHolderCase("a selected line with one note", lineOfQuavers(1),
                SelectionCoordinator::selectLine, null),
            new SyllableHolderCase("one selected note", lineOfQuavers(LINE_LENGTH),
                (coordinator, line) -> coordinator.selectSingleElement(line, SELECTED_BEGIN), SELECTED_BEGIN),
            new SyllableHolderCase("two selected notes", lineOfQuavers(LINE_LENGTH),
                (coordinator, line) -> coordinator.selectRange(line, SELECTED), null),
            new SyllableHolderCase("the selected host of a grace note",
                songOfLines(List.of(List.of(pairedGrace(null), crotchet()))).getLine(LINE_INDEX),
                (coordinator, line) -> coordinator.selectSingleElement(line, HOST_INDEX), GRACE_INDEX),
            new SyllableHolderCase("a selected barline between two notes",
                songOfLines(List.of(List.of(crotchet(), singleBarline(), crotchet()))).getLine(LINE_INDEX),
                (coordinator, line) -> coordinator.selectSingleElement(line, BARLINE_INDEX), null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("syllableHolderCases")
    void testTheSelectionEditsTheLyricOfTheHolderOfItsOneElement(SyllableHolderCase testCase) {
        var line = testCase.line();
        testCase.select().accept(coordinator, line);

        var holderIndex = testCase.holderIndex();
        var expected = holderIndex == null ? null : line.getElement(holderIndex);
        assertThat(coordinator.getSelectedSyllableHolder()).isSameAs(expected);
    }

    @Test
    void testAnswersAboutTheSelectedElementsFollowAnEditThatKeepsTheRange() {
        var line = lineOfQuavers(LINE_LENGTH);
        coordinator.selectRange(line, TRIPLET_SITE);
        assertThat(coordinator.selectionHasRests()).isFalse();

        coordinator.revalidate(changeOf(messageCenter, line,
            edited -> edited.setElement(TRIPLET_SITE.begin(), quaverRest())));

        assertThat(coordinator.selectionHasRests()).isTrue();

        var untupletedState = coordinator.tupletMenuState();

        coordinator.revalidate(changeOf(messageCenter, line, edited -> addTriplet(edited, TRIPLET_SITE)));

        assertThat(coordinator.tupletMenuState())
            .isEqualTo(new TupletMenuState(untupletedState.validGrades(), TupletGrade.TRIPLET))
            .isNotEqualTo(untupletedState);
    }

    private static void addTriplet(Line line, ElementRange range) {
        var spanning = Tuplet.spanning(
            Tuplet.Site.at(line, range), TupletGrade.TRIPLET, TupletValidator.Strictness.STRICT);

        if (!(spanning instanceof Spanning.Spanned<Tuplet>(var tuplet, var _))) {
            throw new AssertionError("the site cannot hold a triplet: " + spanning);
        }

        tuplet.addTo();
    }

    /** What is selected on a line that an edit then moves. */
    private enum SelectedOnMovedLine {
        STAFF_LINE {
            @Override
            void select(SelectionCoordinator coordinator, Line line) {
                coordinator.selectLine(line);
            }

            @Override
            boolean isSelectedOn(SelectionCoordinator coordinator, Line line) {
                return coordinator.isSelected(new HitTarget.StaffLine(), line);
            }
        },

        NOTE {
            @Override
            void select(SelectionCoordinator coordinator, Line line) {
                coordinator.selectSingleElement(line, 0);
            }

            @Override
            boolean isSelectedOn(SelectionCoordinator coordinator, Line line) {
                return coordinator.isElementSelected(0, line);
            }
        },

        LYRIC {
            @Override
            void select(SelectionCoordinator coordinator, Line line) {
                coordinator.selectLyric(line.getElement(LYRIC_INDEX), Script.LATIN);
            }

            @Override
            boolean isSelectedOn(SelectionCoordinator coordinator, Line line) {
                return coordinator.isSelected(new HitTarget.Lyric(line.getElement(LYRIC_INDEX), Script.LATIN), line);
            }
        };

        abstract void select(SelectionCoordinator coordinator, Line line);

        abstract boolean isSelectedOn(SelectionCoordinator coordinator, Line line);
    }

    private record MovedLineCase(String description, SelectedOnMovedLine selected, Consumer<Song> edit) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MovedLineCase> movedLineCases() {
        return Stream.of(SelectedOnMovedLine.values()).flatMap(selected -> Stream.of(
            new MovedLineCase(
                selected + ", a line inserted above",
                selected,
                song -> song.insertEmptyLine(LINE_ABOVE_MOVED_INDEX)),
            new MovedLineCase(
                selected + ", the line above deleted",
                selected,
                song -> song.deleteLine(LINE_ABOVE_MOVED_INDEX))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("movedLineCases")
    void testTheSelectionStaysOnItsLineWhenAnEditAboveMovesTheLine(MovedLineCase testCase) {
        var song = songOfLines(List.of(
            List.of(crotchet()),
            List.of(crotchet()),
            List.of(syllable("la", SyllableEnd.WORD_END)),
            List.of(crotchet())));
        var line = song.getLine(MOVED_LINE_INDEX);
        var selected = testCase.selected();
        selected.select(coordinator, line);

        coordinator.revalidate(changeOf(messageCenter, line, _ -> testCase.edit().accept(song)));

        var lineInFormerPlace = song.getLine(MOVED_LINE_INDEX);
        assertThat(lineInFormerPlace).isNotSameAs(line);
        assertThat(coordinator.getActiveLine()).isSameAs(line);
        assertThat(selected.isSelectedOn(coordinator, line)).isTrue();
        assertThat(selected.isSelectedOn(coordinator, lineInFormerPlace)).isFalse();
    }

    @Test
    void testSelectAllFromASelectedLineSelectsEveryElementFromTheFirst() {
        var line = lineOfQuavers(LINE_LENGTH);
        coordinator.selectLine(line);
        assertThat(coordinator.canSelectAll()).isTrue();

        coordinator.selectAll();

        assertThat(coordinator.getRange()).isEqualTo(new Selection.Range(line, 0, LINE_LENGTH - 1));
    }

    @Test
    void testASelectedLineCountsAsAllOfItsElements() {
        var line = lineOfQuavers(LINE_LENGTH);
        coordinator.selectLine(line);

        var elementRange = coordinator.getSelectedElementRange();
        assertThat(elementRange).isNotNull();
        assertThat(elementRange.range()).isEqualTo(new ElementRange(0, LINE_LENGTH - 1));
    }

    @Test
    void testSelectedEmptyLineCannotSelectAllAndReadsAsNoSelection() {
        var emptyLine = lineOfQuavers(LINE_LENGTH).getSong().getLine(EMPTY_LINE_INDEX);
        coordinator.selectLine(emptyLine);

        assertThat(coordinator.canSelectAll()).isFalse();
        assertThat(coordinator.getSelectedElementRange()).isNull();
    }

    /**
     * @param drawingLines the lines that draw the first selection or the second
     */
    private record RepaintCase(
        String description,
        BiConsumer<SelectionCoordinator, Song> firstSelection,
        BiConsumer<SelectionCoordinator, Song> change,
        List<Integer> drawingLines
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static void selectLyricOn(SelectionCoordinator coordinator, Song song, int lineIndex) {
        coordinator.selectLyric(song.getLine(lineIndex).getElement(0), Script.LATIN);
    }

    /** Three lines of one note. The first two notes have a lyric, and the last two are tied. */
    private static Song songWithATieAcrossTheLineBreak() {
        var song = songOfLines(List.of(
            List.of(syllable("la", SyllableEnd.WORD_END)),
            List.of(syllable("la", SyllableEnd.WORD_END)),
            List.of(crotchet())));
        var anchorLine = song.getLine(TIE_ANCHOR_LINE_INDEX);
        song.withModification(() -> anchorLine.addTie((NoteElement) anchorLine.getElement(0)));
        return song;
    }

    private static HitTarget.Tie tieAcrossTheLineBreak(Song song) {
        var tie = ((NoteElement) song.getLine(TIE_ANCHOR_LINE_INDEX).getElement(0)).tie();
        assertThat(tie).isNotNull();
        return new HitTarget.Tie(tie);
    }

    /** Selects the tie from its half on the line of its end. */
    private static void selectTieAcrossTheLineBreak(SelectionCoordinator coordinator, Song song) {
        coordinator.select(song.getLine(TIE_END_LINE_INDEX), tieAcrossTheLineBreak(song));
    }

    @Test
    void testATieAcrossALineBreakIsSelectedOnBothOfItsLinesAndOnNoOther() {
        var song = songWithATieAcrossTheLineBreak();
        var tie = tieAcrossTheLineBreak(song);

        selectTieAcrossTheLineBreak(coordinator, song);

        assertThat(coordinator.isSelected(tie, song.getLine(TIE_ANCHOR_LINE_INDEX))).isTrue();
        assertThat(coordinator.isSelected(tie, song.getLine(TIE_END_LINE_INDEX))).isTrue();
        assertThat(coordinator.isSelected(tie, song.getLine(LINE_INDEX))).isFalse();
    }

    static Stream<RepaintCase> repaintCases() {
        return Stream.of(
            new RepaintCase(
                "a lyric to a lyric on another line",
                (coordinator, song) -> selectLyricOn(coordinator, song, LINE_INDEX),
                (coordinator, song) -> selectLyricOn(coordinator, song, TIE_ANCHOR_LINE_INDEX),
                List.of(LINE_INDEX, TIE_ANCHOR_LINE_INDEX)),
            new RepaintCase(
                "a tie across a line break to a note on one of its lines",
                SelectionCoordinatorTest::selectTieAcrossTheLineBreak,
                (coordinator, song) -> coordinator.selectSingleElement(song.getLine(TIE_END_LINE_INDEX), 0),
                List.of(TIE_ANCHOR_LINE_INDEX, TIE_END_LINE_INDEX)),
            new RepaintCase(
                "a tie across a line break to nothing",
                SelectionCoordinatorTest::selectTieAcrossTheLineBreak,
                (coordinator, _) -> coordinator.clearSelection(),
                List.of(TIE_ANCHOR_LINE_INDEX, TIE_END_LINE_INDEX)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("repaintCases")
    void testAChangeRepaintsExactlyTheLinesThatDrewTheOldSelectionOrDrawTheNewOne(RepaintCase testCase) {
        var song = songWithATieAcrossTheLineBreak();

        testCase.firstSelection().accept(coordinator, song);
        clearInvocations(scoreView);

        testCase.change().accept(coordinator, song);

        var repainted = ArgumentCaptor.forClass(Line.class);
        verify(scoreView, atLeastOnce()).repaintLine(repainted.capture());
        assertThat(repainted.getAllValues())
            .containsOnly(testCase.drawingLines().stream().map(song::getLine).toArray(Line[]::new));
    }
}
