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

package songscribe.e2e;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.ChangeHeading;
import songscribe.report.ReportRow;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.BeatChangeDialog;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A beat change never takes the speed out of the range a tempo can state. The Beat Change dialog
 * refuses one that would, and an edit elsewhere that puts one out of range removes it and reports
 * it. Which speeds are in range is {@link songscribe.dom.QuarterNotesPerMinute}'s promise.
 */
class SpeedRangeTest extends AttachmentDialogE2ETest {

    /** With a quaver beat, the slowest speed a tempo can state. */
    private static final int SLOWEST_BPM = BeatsPerMinute.MIN;

    /** With a quaver beat, a speed that can be halved and stay in range. */
    private static final int TWICE_SLOWEST_BPM = 2 * BeatsPerMinute.MIN;

    @Test
    void testTheDialogRefusesABeatChangeThatLeavesTheRange() {
        buildThreeNotes();
        setSongTempo(BeatUnit.QUAVER, SLOWEST_BPM);

        var dialog = openDialog(BEAT_CHANGE, BARE_NOTE);
        dialog.comboBox(BeatChangeDialog.DURATION_COMBO).selectItem(BeatUnit.SEMI_BREVE.ordinal());
        var addButton = button(dialog, Strings.get(Strings.LABEL_BUTTON_ADD)).target();

        var alert = awaitAlert(addButton::doClick);
        assertThat(String.valueOf(GuiActionRunner.execute(() -> alert.target().getMessage())))
            .as("the alert gives the reason")
            .contains(Strings.get(Strings.ERROR_BEAT_CHANGE_OUT_OF_RANGE));
        alert.okButton().click();
        robot.waitForIdle();

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(valueAt(BEAT_CHANGE, BARE_NOTE)).as("nothing is written").isNull();

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testASlowerSongTempoRemovesABeatChangeItPutsOutOfRangeAndReportsIt() {
        buildThreeNotes();
        showMessagesPanel();
        setSongTempo(BeatUnit.QUAVER, TWICE_SLOWEST_BPM);

        var dialog = openDialog(BEAT_CHANGE, BARE_NOTE);
        dialog.comboBox(BeatChangeDialog.DURATION_COMBO).selectItem(BeatUnit.MINIM.ordinal());
        pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));
        var halving = new BeatChange(BeatUnit.MINIM, BeatUnit.CROTCHET);
        assertThat(valueAt(BEAT_CHANGE, BARE_NOTE)).as("a beat change that stays in range stands").isEqualTo(halving);
        assertThat(changeHeadings()).as("nothing is removed yet").doesNotContain(ChangeHeading.BEAT_CHANGES_REMOVED.text());

        setSongTempo(BeatUnit.QUAVER, SLOWEST_BPM);

        assertThat(valueAt(BEAT_CHANGE, BARE_NOTE)).as("the beat change goes").isNull();
        assertThat(changeHeadings()).as("the Messages panel reports it once")
            .containsOnlyOnce(ChangeHeading.BEAT_CHANGES_REMOVED.text());

        clickAction(Actions.UNDO_ACTION);

        assertThat(songBpm()).as("one Undo restores the tempo").isEqualTo(TWICE_SLOWEST_BPM);
        assertThat(valueAt(BEAT_CHANGE, BARE_NOTE)).as("and the beat change").isEqualTo(halving);
    }

    private void setSongTempo(BeatUnit beat, int bpm) {
        var dialog = openSongSettings();
        selectTab(dialog, Strings.DIALOG_SONG_SETTINGS_TAB_MUSIC);
        dialog.comboBox(SongSettingsDialog.TEMPO_TYPE_COMBO).selectItem(beat.ordinal());
        dialog.spinner(SongSettingsDialog.TEMPO_SPINNER).select(bpm);
        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_OK));

        assertThat(songBpm()).as("Song Settings sets the tempo").isEqualTo(bpm);
    }

    private int songBpm() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getTempo().beatsPerMinute().value()));
    }

    private List<String> changeHeadings() {
        var list = reportList();

        return Objects.requireNonNull(GuiActionRunner.execute(() -> IntStream.range(0, list.getModel().getSize())
            .mapToObj(list.getModel()::getElementAt)
            .filter(ReportRow.ChangeRow.class::isInstance)
            .map(row -> ((ReportRow) row).heading())
            .toList()));
    }
}
