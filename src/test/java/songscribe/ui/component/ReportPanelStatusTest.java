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

package songscribe.ui.component;

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ChangeReport;
import songscribe.dom.ReportedChange;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.Ss;
import songscribe.dom.StaffElementFactory;
import songscribe.message.notification.SongWasEditedNotification;
import songscribe.ui.action.MockEnvHelper;
import songscribe.undo.SongUndo;
import songscribe.undo.UndoHistory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The status that {@link ReportPanel} publishes across a sequence of edits.
 */
class ReportPanelStatusTest extends UnitTest {

    private static final ChangeReport ONE_CHANGE = new ChangeReport(
        List.of(new ReportedChange(ChangeHeading.BEAMS_REMOVED, ChangeReason.General.BEAM_TIED_NOTES, null)));

    @Test
    void testAnUndoAfterChangesReturnsTheStatusToEmpty() {
        // Made before the panel, which would also hear the edits that they are made from.
        var song = cleanSong();
        SongWasEditedNotification edit;
        UndoHistory history;

        try (var undo = new SongUndo(song)) {
            song.withModification(() -> song.setRowHeightAdjustmentSs(new Ss(1)));
            edit = withOneChange(undo.edits().getFirst());
            history = undo.history();
        }

        var panel = new ReportPanel(MockEnvHelper.setupMockEnv().frame());
        panel.songWasEdited(edit);
        assertThat(panel.status().get()).as("the status after the edit").isEqualTo(ReportStatus.CHANGES);

        history.undo();

        assertThat(panel.status().get()).isEqualTo(ReportStatus.EMPTY);
    }

    /**
     * The song holds a rest and no note, because the missing-lyric rule reports every note sung on
     * no syllable.
     */
    private static Song cleanSong() {
        return SongFactory.buildSong(line -> line.append(StaffElementFactory.crotchetRest()));
    }

    /**
     * The notification of a real edit, because only a song delivers one, with {@link #ONE_CHANGE} in
     * place of that edit's own report.
     */
    private static SongWasEditedNotification withOneChange(SongWasEditedNotification edit) {
        return new SongWasEditedNotification(edit.getSong(), edit.getBatch(), ONE_CHANGE);
    }
}
