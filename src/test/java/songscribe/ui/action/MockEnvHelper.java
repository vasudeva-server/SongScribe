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
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.layout.LineLayouts;
import songscribe.lint.Linter;
import songscribe.ui.Mode;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.ScoreViewController;
import songscribe.ui.component.SongDocument;
import songscribe.ui.dialog.VisibleDialogs;
import songscribe.ui.edit.EditModeManager;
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

    private static boolean isEditModeInitialized = false;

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
     * factory parameter. {@code MainFrame.getInstance()} is left unstubbed: code reaching it is a
     * constructor-injection finding, not a case for a wider mock.
     */
    public static MockEnv setupMockEnv() {
        var mockFrame = mock(MainFrame.class);
        var mockScore = mock(ScoreView.class);
        var mockCoordinator = mock(SelectionCoordinator.class);
        var mockCtrl = mock(ScoreViewController.class);

        when(mockFrame.getRootPane()).thenReturn(mock(JRootPane.class, RETURNS_DEEP_STUBS));
        when(mockFrame.getScoreView()).thenReturn(mockScore);
        when(mockScore.playback()).thenReturn(new PlaybackController(mockScore));
        when(mockFrame.visibleDialogs()).thenReturn(new VisibleDialogs());
        when(mockFrame.getScoreViewController()).thenReturn(mockCtrl);
        when(mockFrame.getMusicEditOperations()).thenReturn(mock(MusicEditOperations.class));
        when(mockScore.getSelectionCoordinator()).thenReturn(mockCoordinator);
        when(mockScore.zoomPercent()).thenReturn(new ValueProperty<>(ZoomPercent.NATURAL));
        when(mockScore.getActiveScript()).thenReturn(Script.LATIN);
        when(mockScore.getLyricMeasurement()).thenReturn(LineLayouts.LYRIC_MEASUREMENT);
        when(mockScore.getMode()).thenReturn(Mode.EDIT);
        when(mockScore.getRangeSize()).thenReturn(0);
        when(mockScore.getController()).thenReturn(mockCtrl);

        // An action may read the song and its lint report when it computes its enabled state.
        var mockSong = mock(Song.class);
        when(mockScore.getSong()).thenReturn(mockSong);
        var emptySong = new Song(SongFactory.TEST_LINE_WIDTH);
        when(mockScore.getLintReport()).thenReturn(new Linter(emptySong).getReport(Script.LATIN));
        when(mockScore.getDocument()).thenReturn(mock(SongDocument.class));

        // Every action is performed through the undo history, which must run what it is given.
        when(mockScore.getUndoHistory()).thenReturn(new UndoHistory(emptySong, ChangeReport.EMPTY));

        // An action reads the edit mode when it computes its enabled state. The edit mode is a
        // process singleton that may be initialized once, so it keeps the first mock score view.
        if (!isEditModeInitialized) {
            EditModeManager.init(mockScore);
            isEditModeInitialized = true;
        }

        return new MockEnv(mockFrame, mockScore, mockCoordinator, mockCtrl);
    }
}
