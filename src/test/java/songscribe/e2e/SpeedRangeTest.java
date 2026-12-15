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

package songscribe.e2e;

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import net.engio.mbassy.listener.Handler;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.StaffElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.ClipboardDidChangeNotification;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.BeatChangeDialog;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.BEAT_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.modifyLabel;

/**
 * A beat change never takes the speed out of the range a tempo can state. The Beat Change dialog
 * refuses one that would, and an edit elsewhere that would put one out of range is refused with an
 * alert and changes nothing. Which speeds are in range is {@link songscribe.dom.QuarterNotesPerMinute}'s promise.
 */
class SpeedRangeTest extends E2ETest {

    /** With a quaver beat, the slowest speed a tempo can state. */
    private static final int SLOWEST_BPM = BeatsPerMinute.MIN;

    /** With a quaver beat, a speed that can be halved and stay in range. */
    private static final int TWICE_SLOWEST_BPM = 2 * BeatsPerMinute.MIN;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final AttachmentDialogDriver attachments = new AttachmentDialogDriver(score, dialogs, hitRegions);

    @Test
    void testTheDialogRefusesABeatChangeThatLeavesTheRange() {
        score.loadFixture(SongFixture.SLOWEST_TEMPO);
        assertThat(score.songTempo().beatsPerMinute().value()).as("the song is at the slowest speed")
            .isEqualTo(SLOWEST_BPM);

        var bareNote = SongFixture.SLOWEST_TEMPO.at(Place.BARE_NOTE);
        var dialog = attachments.openDialog(BEAT_CHANGE, bareNote);
        dialog.comboBox(BeatChangeDialog.DURATION_COMBO).selectItem(BeatUnit.SEMI_BREVE.ordinal());
        var addButton = dialogs.button(dialog, Strings.get(Strings.LABEL_BUTTON_ADD)).target();

        var alert = dialogs.awaitAlert(addButton::doClick);
        assertThat(dialogs.messageOf(alert))
            .as("the alert gives the reason")
            .contains(Strings.get(Strings.ERROR_BEAT_CHANGE_OUT_OF_RANGE));
        alert.okButton().click();
        app.robot().waitForIdle();

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(attachments.valueAt(BEAT_CHANGE, bareNote)).as("nothing is written").isNull();

        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testASlowerSongTempoThatPutsALaterBeatChangeOutOfRangeIsRefusedAndTheDialogStaysOpen() {
        score.loadFixture(SongFixture.HALVING_BEAT_CHANGE);
        assertThat(score.songTempo().beatsPerMinute().value()).as("the song can be halved and stay in range")
            .isEqualTo(TWICE_SLOWEST_BPM);
        var beatChangeNote = SongFixture.HALVING_BEAT_CHANGE.at(Place.BEAT_CHANGE_NOTE);
        var halving = attachments.valueAt(BEAT_CHANGE, beatChangeNote);
        assertThat(halving).as("the song holds a beat change").isNotNull();

        var dialog = attachments.openSongTempo();
        dialog.spinner(TempoDialog.TEMPO_SPINNER).select(SLOWEST_BPM);
        var modifyButton = dialogs.button(dialog, modifyLabel()).target();

        dismissRefusal(dialogs.awaitAlert(modifyButton::doClick));

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(score.songTempo().beatsPerMinute().value()).as("the tempo is not changed")
            .isEqualTo(TWICE_SLOWEST_BPM);
        assertThat(attachments.valueAt(BEAT_CHANGE, beatChangeNote)).as("the beat change stands").isEqualTo(halving);

        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testRemovingATempoChangeThatALaterBeatChangeNeedsIsRefusedAndTheDialogStaysOpen() {
        score.loadFixture(SongFixture.FAST_SECTION_IN_SLOW_SONG);
        var tempoChangeNote = SongFixture.FAST_SECTION_IN_SLOW_SONG.at(Place.TEMPO_CHANGE_NOTE);

        var dialog = attachments.openDialog(TEMPO_CHANGE, tempoChangeNote);
        var removeButton = dialogs.button(dialog, Strings.get(Strings.LABEL_BUTTON_REMOVE)).target();

        dismissRefusal(dialogs.awaitAlert(removeButton::doClick));

        assertThat(dialog.target().isShowing()).as("the dialog stays open").isTrue();
        assertThat(attachments.valueAt(TEMPO_CHANGE, tempoChangeNote)).as("the tempo change stands").isNotNull();

        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    @Test
    void testARefusedDeleteOfATempoChangeKeepsItAndItsSelection() {
        score.loadFixture(SongFixture.FAST_SECTION_IN_SLOW_SONG);
        var tempoChangeNote = SongFixture.FAST_SECTION_IN_SLOW_SONG.at(Place.TEMPO_CHANGE_NOTE);
        var mark = hitRegions.selectDecoration(
            ScoreDriver.FIRST_LINE, hitRegions.attachmentTarget(tempoChangeNote, AttachmentKind.METRONOME));

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
        dismissRefusal(dialogs.awaitAlert());

        assertThat(attachments.valueAt(TEMPO_CHANGE, tempoChangeNote)).as("the tempo change stands").isNotNull();
        assertThat(hitRegions.selectedTarget()).as("the mark stays selected").isEqualTo(mark);
    }

    @Test
    void testARefusedCutKeepsTheSelectionAndTheClipboard() {
        score.loadFixture(SongFixture.FAST_SECTION_IN_SLOW_SONG);
        var tempoChangeNote = SongFixture.FAST_SECTION_IN_SLOW_SONG.at(Place.TEMPO_CHANGE_NOTE);
        var cleanTitle = undo.cleanTitle();
        score.selectNote(tempoChangeNote);
        var selected = selectedElement();
        var clipboard = new ClipboardRecorder();

        try {
            app.pressShortcut(Actions.CUT_ACTION);
            dismissRefusal(dialogs.awaitAlert());
        } finally {
            clipboard.subscription.dispose();
        }

        assertThat(attachments.valueAt(TEMPO_CHANGE, tempoChangeNote)).as("the tempo change stands").isNotNull();
        assertThat(selectedElement()).as("the note stays selected").isNotNull().isSameAs(selected);
        assertThat(clipboard.changed).as("the clipboard is as it was").isFalse();
        undo.assertUnmodified(cleanTitle, "the refused Cut");
    }

    @Test
    void testARefusedPasteOverATempoChangeKeepsItTheSelectionAndLeavesNoPasteMode() {
        score.loadFixture(SongFixture.FAST_SECTION_IN_SLOW_SONG);
        var tempoChangeNote = SongFixture.FAST_SECTION_IN_SLOW_SONG.at(Place.TEMPO_CHANGE_NOTE);
        var cleanTitle = undo.cleanTitle();
        score.selectNote(SongFixture.FAST_SECTION_IN_SLOW_SONG.at(Place.FIRST_NOTE));
        app.pressShortcut(Actions.COPY_ACTION);
        score.selectNote(tempoChangeNote);
        var selected = selectedElement();

        app.pressShortcut(Actions.PASTE_ACTION);
        dismissRefusal(dialogs.awaitAlert());

        assertThat(attachments.valueAt(TEMPO_CHANGE, tempoChangeNote)).as("the tempo change stands").isNotNull();
        assertThat(selectedElement()).as("the note stays selected").isNotNull().isSameAs(selected);
        assertThat(score.isPlacementPending()).as("no paste mode starts").isFalse();
        undo.assertUnmodified(cleanTitle, "the refused Paste");
    }

    @Test
    void testARefusedPasteAtAnInsertionPointKeepsPasteMode() {
        score.loadFixture(SongFixture.SLOW_SECTION_BEFORE_DOUBLING);
        var cleanTitle = undo.cleanTitle();
        score.selectNote(SongFixture.SLOW_SECTION_BEFORE_DOUBLING.at(Place.FAST_NOTE));
        app.pressShortcut(Actions.COPY_ACTION);
        score.deselectAll();
        var elementCount = score.elementCount(ScoreDriver.FIRST_LINE);

        try {
            app.clickMenuItem(Actions.PASTE_ACTION);
            assertThat(score.isPlacementPending()).as("the paste starts paste mode").isTrue();

            var insertionPoint = score.insertionPointBefore(
                SongFixture.SLOW_SECTION_BEFORE_DOUBLING.at(Place.BEAT_CHANGE_NOTE), ScoreDriver.MIDDLE_STAFF_LINE);
            app.clickAt(insertionPoint);
            dismissRefusal(dialogs.awaitAlert());

            assertThat(score.isPlacementPending()).as("paste mode is as it was before the click").isTrue();
            undo.assertUnmodified(cleanTitle, "the refused Paste");
            assertThat(score.elementCount(ScoreDriver.FIRST_LINE)).as("nothing is pasted").isEqualTo(elementCount);
        } finally {
            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        }
    }

    private void dismissRefusal(JOptionPaneFixture alert) {
        var owner = GuiActionRunner.execute(() -> SwingUtilities.getWindowAncestor(alert.target()).getOwner());
        assertThat(owner).as("the alert belongs to a window on screen, so it is centered on it").isNotNull();
        assertThat(owner.isShowing()).as("the alert's owner is on screen").isTrue();

        assertThat(dialogs.messageOf(alert))
            .as("the alert gives the reason")
            .contains(Strings.get(Strings.ERROR_EDIT_SPEED_OUT_OF_RANGE));
        alert.okButton().click();
        app.robot().waitForIdle();
    }

    private @Nullable StaffElement selectedElement() {
        return GuiActionRunner.execute(() -> score.scoreView().getSingleSelectedElement());
    }

    private static final class ClipboardRecorder {

        private final MessageSubscription subscription = new MessageSubscription(this);
        private volatile boolean changed = false;

        @Handler
        void clipboardDidChange(ClipboardDidChangeNotification notification) {
            changed = true;
        }
    }
}
