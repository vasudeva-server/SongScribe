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

import javax.swing.JRootPane;

import songscribe.binding.ValueProperty;
import songscribe.dom.ChangeReport;
import songscribe.dom.EditRelay;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.layout.LineLayouts;
import songscribe.lint.Linter;
import songscribe.message.MessageCenter;
import songscribe.ui.Mode;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.ScoreViewController;
import songscribe.ui.component.SongDocument;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.EntryState;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.selection.SelectionCoordinator;
import songscribe.undo.UndoHistory;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Shared test helper for setting up a mock MainFrame environment
 * used by action-level unit tests.
 */
public final class MockEnvHelper {

    private MockEnvHelper() {
    }

    public record MockEnv(
        MainFrame frame,
        ScoreView score,
        SelectionCoordinator coordinator,
        ScoreViewController ctrl
    ) {}

    /**
     * Creates a mock MainFrame environment for code that takes the frame as a constructor or
     * factory parameter.
     */
    public static MockEnv setupMockEnv(MessageCenter messageCenter) {
        var mockFrame = mock(MainFrame.class);
        var mockScore = mock(ScoreView.class);
        var mockCoordinator = mock(SelectionCoordinator.class);
        var mockCtrl = mock(ScoreViewController.class);

        when(mockFrame.getRootPane()).thenReturn(mock(JRootPane.class, RETURNS_DEEP_STUBS));
        when(mockFrame.getScoreView()).thenReturn(mockScore);
        when(mockScore.playback()).thenReturn(new PlaybackController(mockScore, messageCenter));
        when(mockScore.getMusicEditOperations()).thenReturn(mock(MusicEditOperations.class));
        when(mockScore.getSelectionCoordinator()).thenReturn(mockCoordinator);
        when(mockScore.zoomPercent()).thenReturn(new ValueProperty<>(ZoomPercent.NATURAL));
        when(mockScore.getActiveScript()).thenReturn(Script.LATIN);
        when(mockScore.getLyricMeasurement()).thenReturn(LineLayouts.LYRIC_MEASUREMENT);
        when(mockScore.getMode()).thenReturn(Mode.EDIT);
        when(mockScore.getController()).thenReturn(mockCtrl);

        // An action may read the song and its lint report when it computes its enabled state.
        var mockSong = mock(Song.class);
        when(mockScore.getSong()).thenReturn(mockSong);
        var emptySong = EditRelay.blankSong(SongFactory.TEST_LINE_WIDTH);
        when(mockScore.getLintReport()).thenReturn(new Linter(emptySong).getReport(Script.LATIN));
        when(mockScore.getDocument()).thenReturn(mock(SongDocument.class));

        // Every action is performed through the undo history, which must run what it is given.
        when(mockScore.getUndoHistory()).thenReturn(new UndoHistory(ChangeReport.EMPTY, messageCenter));

        // An action reads the edit mode when it computes its enabled state.
        var mockReflector = mock(ActionReflector.class);
        when(mockReflector.getEntryState()).thenReturn(new EntryState(messageCenter));
        var editMode = new EditModeManager(
            mockScore, mockReflector, mock(PreviewElementManager.class), messageCenter);
        when(mockScore.editMode()).thenReturn(editMode);

        return new MockEnv(mockFrame, mockScore, mockCoordinator, mockCtrl);
    }
}
