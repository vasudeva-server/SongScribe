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

import java.awt.Window;
import java.util.Arrays;
import java.util.List;
import javax.swing.JDialog;

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.NoteElement;
import songscribe.engraving.StaffPosition;
import songscribe.hit.HitTarget;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.OtherValueDialog;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.modifyLabel;

/**
 * A double-click on the song's tempo mark opens the tempo dialog on the song's own tempo, which
 * it changes as one undo step. In edit mode the click enters a note instead. In the dialog,
 * "Show only description" needs a description and keeps it, and the prompt that {@code Other…}
 * opens leaves the selection unchanged until its OK and refuses a description that the list shows.
 */
class SongTempoDialogTest extends E2ETest {

    private static final String ENTERED_DESCRIPTION = "Like a quiet river";

    /** Text that shows nothing, so the prompt refuses it. */
    private static final String NO_BREAK_SPACE = "\u00A0";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final UndoDriver undo = new UndoDriver(score);
    private final AttachmentDialogDriver attachments = new AttachmentDialogDriver(score, dialogs, hitRegions);

    @Test
    void testADoubleClickOnTheMarkOpensTheDialogOnTheSongsTempo() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var tempo = score.songTempo();

        var dialog = attachments.openSongTempo();

        assertThat(dialog.target().getTitle()).as("the dialog names the song's tempo")
            .isEqualTo(Strings.get(Strings.DIALOG_TEMPO_TITLE));
        dialog.spinner(TempoDialog.TEMPO_SPINNER).requireValue(tempo.beatsPerMinute().value());

        dialogs.pressCancel(dialog);
    }

    @Test
    void testOkWritesTheSongsTempoAsOneUndoStep() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var cleanTitle = undo.cleanTitle();
        var before = score.songTempo();

        var dialog = attachments.openSongTempo();
        dialog.spinner(TempoDialog.TEMPO_SPINNER).increment();
        dialogs.pressButton(dialog, modifyLabel());

        assertThat(score.songTempo().beatsPerMinute().value()).as("OK writes the song's tempo")
            .isEqualTo(before.beatsPerMinute().value() + 1);
        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_CHANGE_TEMPO, cleanTitle);
        assertThat(score.songTempo()).as("one Undo restores it").isEqualTo(before);
    }

    @Test
    void testShowOnlyTheDescriptionNeedsADescriptionAndKeepsIt() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var description = score.songTempo().marking().description();
        var none = Strings.get(Strings.LABEL_NONE);

        var dialog = attachments.openSongTempo();
        var descriptions = dialog.comboBox(TempoDialog.TEMPO_DESCRIPTION_COMBO);
        var showOnlyDescription = dialog.checkBox(TempoDialog.TEMPO_SHOW_ONLY_DESCRIPTION);

        descriptions.selectItem(none);
        descriptions.requireSelection(none);
        showOnlyDescription.requireDisabled();

        descriptions.selectItem(description);
        showOnlyDescription.requireEnabled();

        showOnlyDescription.check();
        descriptions.selectItem(none);
        descriptions.requireSelection(description);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testTheOtherRowKeepsTheSelectionAndOpensThePromptWhichRefusesInvisibleTextAndOkSelectsTheEnteredDescription() {
        score.loadFixture(SongFixture.THREE_NOTES);

        var description = score.songTempo().marking().description();

        var dialog = attachments.openSongTempo();
        var descriptions = dialog.comboBox(TempoDialog.TEMPO_DESCRIPTION_COMBO);
        descriptions.selectItem(Strings.get(Strings.LABEL_OTHER));

        var prompt = dialogs.awaitDialog(OtherValueDialog.class);
        descriptions.requireSelection(description);
        dialogs.enterText(prompt.textBox(OtherValueDialog.VALUE_FIELD), NO_BREAK_SPACE);
        dialogs.button(prompt, Strings.get(Strings.DIALOG_BUTTON_OK)).requireDisabled();

        dialogs.enterText(prompt.textBox(OtherValueDialog.VALUE_FIELD), ENTERED_DESCRIPTION);
        dialogs.pressOk(prompt);

        descriptions.requireSelection(ENTERED_DESCRIPTION);

        dialogs.pressCancel(dialog);
    }

    @Test
    void testThePromptRefusesADescriptionThatTheListShowsAndStaysOpen() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var description = score.songTempo().marking().description();

        var dialog = attachments.openSongTempo();
        dialog.comboBox(TempoDialog.TEMPO_DESCRIPTION_COMBO).selectItem(Strings.get(Strings.LABEL_OTHER));

        var prompt = dialogs.awaitDialog(OtherValueDialog.class);
        dialogs.enterText(prompt.textBox(OtherValueDialog.VALUE_FIELD), description);
        var alert = dialogs.awaitAlertFromButton(prompt, Strings.get(Strings.DIALOG_BUTTON_OK));
        dialogs.dismissAlert(alert);

        assertThat(AppDriver.readOnEventThread(prompt.target()::isShowing)).as("the prompt stays open").isTrue();

        dialogs.pressCancel(prompt);
        dialogs.pressCancel(dialog);
    }

    @Test
    void testOkWritesAnEnteredDescriptionAsOneUndoStep() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var cleanTitle = undo.cleanTitle();
        var before = score.songTempo();

        var dialog = attachments.openSongTempo();
        dialog.comboBox(TempoDialog.TEMPO_DESCRIPTION_COMBO).selectItem(Strings.get(Strings.LABEL_OTHER));
        var prompt = dialogs.awaitDialog(OtherValueDialog.class);
        dialogs.enterText(prompt.textBox(OtherValueDialog.VALUE_FIELD), ENTERED_DESCRIPTION);
        dialogs.pressOk(prompt);
        dialogs.pressButton(dialog, modifyLabel());

        assertThat(score.songTempo().marking().description()).as("OK writes the entered description")
            .isEqualTo(ENTERED_DESCRIPTION);
        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_CHANGE_TEMPO, cleanTitle);
        assertThat(score.songTempo()).as("one Undo restores the tempo").isEqualTo(before);
    }

    @Test
    void testInEditModeADoubleClickOnTheMarkEntersANoteAndOpensNoDialog() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var markPoint = hitRegions.screenPointOf(ScoreDriver.FIRST_LINE, new HitTarget.SongTempo());
        score.enterEditMode();
        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        var before = staffPositions();
        var clickedPosition = score.staffPositionAt(ScoreDriver.FIRST_LINE, markPoint);

        app.doubleClickAt(markPoint);

        assertThat(Arrays.stream(Window.getWindows())
            .filter(window -> window instanceof JDialog && window.isShowing())
            .toList()).as("no dialog opens").isEmpty();
        assertThat(staffPositions())
            .as("the first click enters one note at the clicked place, and the second does nothing")
            .containsExactly(before.get(0), before.get(1), clickedPosition, before.get(2));
    }

    private List<StaffPosition> staffPositions() {
        return AppDriver.readOnEventThread(() -> score.elementsOf(ScoreDriver.FIRST_LINE).stream()
            .filter(NoteElement.class::isInstance)
            .map(element -> ((NoteElement) element).getStaffPosition())
            .toList());
    }
}
