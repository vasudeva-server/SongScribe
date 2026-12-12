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

import java.awt.event.KeyEvent;
import java.util.Objects;
import javax.swing.SwingUtilities;

import net.engio.mbassy.listener.Handler;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.StaffElement;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.ClipboardDidChangeNotification;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.BeatChangeDialog;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A beat change never takes the speed out of the range a tempo can state. The Beat Change dialog
 * refuses one that would, and an edit elsewhere that would put one out of range is refused with an
 * alert and changes nothing. Which speeds are in range is {@link songscribe.dom.QuarterNotesPerMinute}'s promise.
 */
class SpeedRangeTest extends AttachmentDialogE2ETest {

    /** With a quaver beat, the slowest speed a tempo can state. */
    private static final int SLOWEST_BPM = BeatsPerMinute.MIN;

    /** With a quaver beat, a speed that can be halved and stay in range. */
    private static final int TWICE_SLOWEST_BPM = 2 * BeatsPerMinute.MIN;

    /** The note that carries the tempo change of {@link #buildAFastSectionInASlowSong}. */
    private static final int TEMPO_CHANGE_INDEX = 1;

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
    void testASlowerSongTempoThatPutsALaterBeatChangeOutOfRangeIsRefusedAndTheDialogStaysOpen() {
        buildThreeNotes();
        setSongTempo(BeatUnit.QUAVER, TWICE_SLOWEST_BPM);
        var halving = addHalvingBeatChange();

        var dialog = openSongTempo();
        dialog.spinner(TempoDialog.TEMPO_SPINNER).select(SLOWEST_BPM);
        var modifyButton = button(dialog, modifyLabel()).target();

        dismissRefusal(awaitAlert(modifyButton::doClick));

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(songBpm()).as("the tempo is not changed").isEqualTo(TWICE_SLOWEST_BPM);
        assertThat(valueAt(BEAT_CHANGE, BARE_NOTE)).as("the beat change stands").isEqualTo(halving);

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testRemovingATempoChangeThatALaterBeatChangeNeedsIsRefusedAndTheDialogStaysOpen() {
        buildAFastSectionInASlowSong();

        var dialog = openDialog(TEMPO_CHANGE, TEMPO_CHANGE_INDEX);
        var removeButton = button(dialog, Strings.get(Strings.LABEL_BUTTON_REMOVE)).target();

        dismissRefusal(awaitAlert(removeButton::doClick));

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(valueAt(TEMPO_CHANGE, TEMPO_CHANGE_INDEX)).as("the tempo change stands").isNotNull();

        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testARefusedDeleteOfATempoChangeKeepsItAndItsSelection() {
        buildAFastSectionInASlowSong();
        var mark = selectDecoration(attachmentTarget(TEMPO_CHANGE_INDEX, AttachmentKind.METRONOME));

        pressKey(KeyEvent.VK_DELETE, 0);
        dismissRefusal(awaitAlert());

        assertThat(valueAt(TEMPO_CHANGE, TEMPO_CHANGE_INDEX)).as("the tempo change stands").isNotNull();
        assertThat(selectedTarget()).as("the mark stays selected").isEqualTo(mark);
    }

    @Test
    void testARefusedCutKeepsTheSelectionAndTheClipboard() {
        buildAFastSectionInASlowSong();
        selectNote(LINE, TEMPO_CHANGE_INDEX);
        var selected = selectedElement();
        var undoLabel = undoLabel();
        var clipboard = new ClipboardRecorder();

        try {
            pressShortcut(Actions.CUT_ACTION);
            dismissRefusal(awaitAlert());
        } finally {
            clipboard.subscription.dispose();
        }

        assertThat(valueAt(TEMPO_CHANGE, TEMPO_CHANGE_INDEX)).as("the tempo change stands").isNotNull();
        assertThat(selectedElement()).as("the note stays selected").isNotNull().isSameAs(selected);
        assertThat(clipboard.changed).as("the clipboard is as it was").isFalse();
        assertThat(undoLabel()).as("Undo still names the last accepted edit").isEqualTo(undoLabel);
    }

    /** Without the tempo change on {@value #TEMPO_CHANGE_INDEX}, the later beat change leaves the range. */
    private void buildAFastSectionInASlowSong() {
        buildThreeNotes();
        setSongTempo(BeatUnit.QUAVER, SLOWEST_BPM);

        var dialog = openDialog(TEMPO_CHANGE, TEMPO_CHANGE_INDEX);
        dialog.comboBox(TempoDialog.TEMPO_TYPE_COMBO).selectItem(BeatUnit.QUAVER.ordinal());
        dialog.spinner(TempoDialog.TEMPO_SPINNER).select(TWICE_SLOWEST_BPM);
        pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        addHalvingBeatChange();
    }

    /** Adds, on {@link #BARE_NOTE}, a beat change that halves the speed. */
    private BeatChange addHalvingBeatChange() {
        var dialog = openDialog(BEAT_CHANGE, BARE_NOTE);
        dialog.comboBox(BeatChangeDialog.DURATION_COMBO).selectItem(BeatUnit.MINIM.ordinal());
        pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        var halving = new BeatChange(BeatUnit.MINIM, BeatUnit.CROTCHET);
        assertThat(valueAt(BEAT_CHANGE, BARE_NOTE)).as("a beat change that stays in range stands").isEqualTo(halving);

        return halving;
    }

    private void dismissRefusal(JOptionPaneFixture alert) {
        var owner = GuiActionRunner.execute(() -> SwingUtilities.getWindowAncestor(alert.target()).getOwner());
        assertThat(owner).as("the alert belongs to a window on screen, so it is centered on it").isNotNull();
        assertThat(owner.isShowing()).as("the alert's owner is on screen").isTrue();

        assertThat(String.valueOf(GuiActionRunner.execute(() -> alert.target().getMessage())))
            .as("the alert gives the reason")
            .contains(Strings.get(Strings.ERROR_EDIT_SPEED_OUT_OF_RANGE));
        alert.okButton().click();
        robot.waitForIdle();
    }

    private @Nullable StaffElement selectedElement() {
        return GuiActionRunner.execute(() -> scoreView().getSingleSelectedElement());
    }

    private static final class ClipboardRecorder {

        private final MessageSubscription subscription = new MessageSubscription(this);
        private volatile boolean changed = false;

        @Handler
        void clipboardDidChange(ClipboardDidChangeNotification notification) {
            changed = true;
        }
    }

    private void setSongTempo(BeatUnit beat, int bpm) {
        var dialog = openSongTempo();
        dialog.comboBox(TempoDialog.TEMPO_TYPE_COMBO).selectItem(beat.ordinal());
        dialog.spinner(TempoDialog.TEMPO_SPINNER).select(bpm);
        pressButton(dialog, modifyLabel());

        assertThat(songBpm()).as("the tempo dialog sets the song's tempo").isEqualTo(bpm);
    }

    private int songBpm() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getTempo().beatsPerMinute().value()));
    }
}
