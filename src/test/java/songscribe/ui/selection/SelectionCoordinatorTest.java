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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.engio.mbassy.listener.Handler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;
import songscribe.hit.HitTarget;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.component.ScoreView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * What {@link SelectionCoordinator#revalidate} promises about the selection it leaves after a
 * change to the song, and about announcing a change of it.
 */
class SelectionCoordinatorTest extends UnitTest {

    private static final int LINE_LENGTH = 6;
    private static final int LINE_INDEX = 0;
    private static final int EMPTY_LINE_INDEX = 1;
    private static final int SELECTED_BEGIN = 2;
    private static final int SELECTED_END = 3;
    private static final ElementRange SELECTED = new ElementRange(SELECTED_BEGIN, SELECTED_END);
    private static final int BEFORE_SELECTED = SELECTED.begin() - 1;
    private static final int AFTER_SELECTED = SELECTED.end() + 1;
    private static final int LYRIC_INDEX = 0;

    private ScoreView scoreView;
    private SelectionCoordinator coordinator;

    /**
     * The coordinator subscribes to the bus, and {@link #disposeCoordinator} ends that after each
     * test; the class's one instance serves every test, so each needs a coordinator and a score
     * view of its own.
     */
    @BeforeEach
    void createCoordinator() {
        scoreView = mock(ScoreView.class);
        coordinator = new SelectionCoordinator(scoreView);
    }

    @AfterEach
    void disposeCoordinator() {
        coordinator.dispose();
    }

    /** Takes the notification of the one edit that {@link #changeOf} makes. */
    private static final class ChangeRecorder {

        private final List<SongDidChangeNotification> notifications = new ArrayList<>();
        private final MessageSubscription subscription = new MessageSubscription(this);

        @Handler
        void songDidChange(SongDidChangeNotification notification) {
            notifications.add(notification);
        }
    }

    /**
     * Edits {@code line}'s song, with nothing selected while the edit posts its notification.
     * The coordinator's own listeners read a selected range when that notification arrives, and
     * in the application {@code revalidate} runs ahead of them; with nothing selected they leave
     * the coordinator as it was.
     */
    private static SongDidChangeNotification changeOf(Line line, Consumer<Line> edit) {
        var recorder = new ChangeRecorder();

        try {
            line.getSong().withModification(() -> edit.accept(line));
        } finally {
            recorder.subscription.dispose();
        }

        assertThat(recorder.notifications).hasSize(1);
        return recorder.notifications.getFirst();
    }

    /**
     * Selects {@link #SELECTED} on {@code line} in the indices it held before the edit, which is
     * the selection {@code revalidate} finds when it runs.
     */
    private void selectRangeOfTheEditedLine(Line line) {
        coordinator.registerLine(LINE_INDEX, line);
        coordinator.activateLine(LINE_INDEX);
        coordinator.selectRange(SELECTED);
    }

    @Test
    void testRangeWhoseNotesAreDeletedIsDroppedAndAnnounced() {
        var line = lineOfQuavers(LINE_LENGTH);
        var notification = changeOf(line, edited -> edited.deleteElements(edited.effectiveRange(SELECTED)));
        selectRangeOfTheEditedLine(line);

        coordinator.revalidate(notification);

        assertThat(coordinator.hasActiveSelection()).isFalse();
        verify(scoreView).selectionChanged();
    }

    @Test
    void testRangeShiftedByAnInsertionBeforeItMovesAndIsAnnounced() {
        var line = lineOfQuavers(LINE_LENGTH);
        var notification = changeOf(line, edited -> edited.insertRun(BEFORE_SELECTED, List.of(quaver())));
        selectRangeOfTheEditedLine(line);

        coordinator.revalidate(notification);

        var range = coordinator.getRange();
        assertThat(range).isNotNull();
        assertThat(range.range()).isEqualTo(new ElementRange(SELECTED.begin() + 1, SELECTED.end() + 1));
        verify(scoreView).selectionChanged();
    }

    @Test
    void testRangeUntouchedByTheChangeIsNotAnnounced() {
        var line = lineOfQuavers(LINE_LENGTH);
        var notification = changeOf(line, edited -> edited.insertRun(AFTER_SELECTED, List.of(quaver())));
        selectRangeOfTheEditedLine(line);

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
        var notification =
            changeOf(line, edited -> edited.deleteElements(edited.effectiveRange(ElementRange.single(LYRIC_INDEX))));
        coordinator.registerLine(LINE_INDEX, line);
        coordinator.activateLine(LINE_INDEX);
        coordinator.select(new HitTarget.Lyric(lyricNote, Script.LATIN));

        coordinator.revalidate(notification);

        assertThat(coordinator.getSelectedTarget()).isNull();
        verify(scoreView).selectionChanged();
    }

    private void selectLine(int lineIndex, Line line) {
        coordinator.registerLine(lineIndex, line);
        coordinator.activateLine(lineIndex);
        coordinator.select(new HitTarget.StaffLine());
    }

    @Test
    void testSelectedLineWithElementsCanSelectAllOfThem() {
        var line = lineOfQuavers(LINE_LENGTH);
        selectLine(LINE_INDEX, line);

        assertThat(coordinator.canSelectAll()).isTrue();
        var selection = coordinator.getSelection();
        assertThat(selection).isNotNull();
        assertThat(selection.range()).isEqualTo(new ElementRange(0, LINE_LENGTH - 1));
    }

    @Test
    void testSelectedEmptyLineCannotSelectAllAndReadsAsNoSelection() {
        var emptyLine = lineOfQuavers(LINE_LENGTH).getSong().getLine(EMPTY_LINE_INDEX);
        selectLine(EMPTY_LINE_INDEX, emptyLine);

        assertThat(coordinator.canSelectAll()).isFalse();
        assertThat(coordinator.getSelection()).isNull();
    }
}
