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
import javax.swing.JButton;
import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.Strings;
import songscribe.ui.dialog.FontDialog;
import songscribe.ui.dialog.SongSettingsDialog;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_TEMPO_CHANGE;

/**
 * The range of three integer spinners: the tempo dialog's, on the song's tempo
 * and on a tempo change, and the font chooser's size. One spinner walks the whole behavior;
 * every spinner checks the Enter. Typed text above the maximum warns on Tab and on
 * Enter, keeps focus in the field and never reaches the spinner's value; an arrow keeps the value
 * inside the range; a letter does not go in; a value inside the range, typed one key at a time
 * through a first digit below the minimum, commits; and one Enter on a value inside the range
 * commits it and accepts the dialog.
 */
class NumericSpinnerRangeTest extends E2ETest {

    /** Inside every spinner's range, with a first digit below every spinner's minimum. */
    private static final String INSIDE_VALUE = "120";

    private static final char LETTER = 'x';

    /** The name {@code BasicSpinnerUI} gives the spinner's up arrow. */
    private static final String NEXT_BUTTON = "Spinner.nextButton";

    private static final String EMPTY = "";

    /** The spinner that the full walk covers; every spinner shares the one filter and the one range check. */
    private static final Spinner WALKED_SPINNER = Spinner.SONG_TEMPO;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

    enum Spinner {
        SONG_TEMPO,
        TEMPO_CHANGE,
        FONT_SIZE
    }

    /** A spinner of an open dialog, with its text field and its range. */
    private record OpenSpinner(DialogFixture dialog, JSpinner spinner, JFormattedTextField field, int min, int max) {
    }

    @Test
    void testTabOnAValueAboveTheMaximumWarnsKeepsTheFocusAndDoesNotCommit() {
        var walked = openSpinner(WALKED_SPINNER);
        var initial = valueOf(walked.spinner());
        typeAboveTheMaximum(walked);

        dialogs.awaitAlert(() -> dialogs.dispatchKey(walked.field(), KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)))
            .okButton()
            .click();
        app.robot().waitForIdle();
        app.pause();

        assertThat(app.focusOwner()).as("Tab on a value above the maximum keeps focus in the field")
            .isSameAs(walked.field());
        assertThat(valueOf(walked.spinner())).as("the value above the maximum does not commit on Tab")
            .isEqualTo(initial);

        close(WALKED_SPINNER, walked.dialog());
    }

    @Test
    void testEnterOnAValueAboveTheMaximumWarnsLeavesTheDialogOpenAndDoesNotCommit() {
        var walked = openSpinner(WALKED_SPINNER);
        var initial = valueOf(walked.spinner());
        typeAboveTheMaximum(walked);

        dialogs.awaitAlert(() -> dialogs.dispatchKey(walked.field(), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)))
            .okButton()
            .click();
        app.robot().waitForIdle();
        app.pause();

        assertThat(walked.dialog().target().isShowing()).as("Enter on a value above the maximum leaves the dialog open")
            .isTrue();
        assertThat(valueOf(walked.spinner())).as("the value above the maximum does not commit on Enter")
            .isEqualTo(initial);

        close(WALKED_SPINNER, walked.dialog());
    }

    @Test
    void testTheUpArrowKeepsTheValueInTheRangeWhenTheFieldHoldsAValueAboveTheMaximum() {
        var walked = openSpinner(WALKED_SPINNER);
        typeAboveTheMaximum(walked);

        app.robot().click(app.robot().finder().findByName(walked.spinner(), NEXT_BUTTON, JButton.class, true));
        app.robot().waitForIdle();
        app.pause();

        assertThat(valueOf(walked.spinner())).as("the up arrow keeps the value inside the range")
            .isBetween(walked.min(), walked.max());

        close(WALKED_SPINNER, walked.dialog());
    }

    @Test
    void testALetterDoesNotGoIn() {
        var walked = openSpinner(WALKED_SPINNER);
        dialogs.replaceText(walked.field(), EMPTY);
        dialogs.typeKey(walked.field(), INSIDE_VALUE.charAt(0));
        var beforeLetter = textOf(walked.field());

        dialogs.typeKey(walked.field(), LETTER);

        assertThat(textOf(walked.field())).as("a letter does not go in").isEqualTo(beforeLetter);

        close(WALKED_SPINNER, walked.dialog());
    }

    @Test
    void testAValueInTheRangeWhoseFirstDigitIsBelowTheMinimumGoesInAndCommitsOnTabWithNoWarning() {
        var walked = openSpinner(WALKED_SPINNER);
        var insideValue = Integer.parseInt(INSIDE_VALUE);
        assertThat(insideValue).as("the inside value is inside the range").isBetween(walked.min(), walked.max());
        assertThat(Character.getNumericValue(INSIDE_VALUE.charAt(0)))
            .as("the inside value's first digit is below the minimum")
            .isLessThan(walked.min());

        dialogs.replaceText(walked.field(), EMPTY);

        for (var character : INSIDE_VALUE.toCharArray()) {
            dialogs.typeKey(walked.field(), character);
        }

        assertThat(textOf(walked.field())).as("each digit goes in, the first one below the minimum")
            .isEqualTo(INSIDE_VALUE);

        GuiActionRunner.execute(() -> dialogs.dispatchKey(walked.field(), KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)));
        app.robot().waitForIdle();
        app.pause();

        assertThat(dialogs.showingAlerts()).as("Tab on a value inside the range warns of nothing").isEmpty();
        assertThat(valueOf(walked.spinner())).as("Tab commits a value inside the range").isEqualTo(insideValue);

        close(WALKED_SPINNER, walked.dialog());
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Spinner.class)
    void testOneEnterOnATypedValueInsideTheRangeCommitsItAndAcceptsTheDialog(Spinner which) {
        var opened = openSpinner(which);
        assertThat(valueOf(opened.spinner())).as("the typed value is a new one").isNotEqualTo(opened.max());

        app.robot().click(opened.field());
        app.pause();
        dialogs.replaceText(opened.field(), String.valueOf(opened.max()));
        GuiActionRunner.execute(() -> dialogs.dispatchKey(opened.field(), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)));
        app.robot().waitForIdle();
        app.pause();

        assertThat(valueOf(opened.spinner())).as("Enter commits the value").isEqualTo(opened.max());
        assertThat(opened.dialog().target().isShowing()).as("the same Enter accepts the dialog").isFalse();

        if (which == Spinner.FONT_SIZE) {
            dialogs.pressButton(dialogs.awaitDialog(SongSettingsDialog.class), Strings.get(Strings.DIALOG_BUTTON_CANCEL));
        }
    }

    /** Starts a song for the spinner, opens its dialog and finds the spinner. */
    private OpenSpinner openSpinner(Spinner which) {
        var dialog = open(which);
        var spinner = app.robot().finder().findByName(dialog.target(), spinnerName(which), JSpinner.class, true);
        var field = textFieldOf(spinner);
        var model = AppDriver.readOnEventThread(() -> (SpinnerNumberModel) spinner.getModel());
        var min = (Integer) AppDriver.readOnEventThread(model::getMinimum);
        var max = (Integer) AppDriver.readOnEventThread(model::getMaximum);

        return new OpenSpinner(dialog, spinner, field, min, max);
    }

    /** Puts the first value above the maximum in the field, which has the focus afterwards. */
    private void typeAboveTheMaximum(OpenSpinner opened) {
        app.robot().click(opened.field());
        app.pause();
        dialogs.replaceText(opened.field(), String.valueOf(opened.max() + 1));
    }

    private DialogFixture open(Spinner which) {
        return switch (which) {
            case SONG_TEMPO -> {
                score.newSong();
                yield attachments.openSongTempo();
            }
            case TEMPO_CHANGE -> {
                score.loadFixture(CARRIED_TEMPO_CHANGE.fixture());
                yield attachments.openDialog(CARRIED_TEMPO_CHANGE.dialogCase(), CARRIED_TEMPO_CHANGE.carrier());
            }
            case FONT_SIZE -> {
                score.newSong();
                var dialog = dialogs.openSongSettings();
                dialog.button(SongSettingsDialog.TITLE_FONT_CHOOSE_BUTTON).click();
                yield dialogs.awaitDialog(FontDialog.class);
            }
        };
    }

    private static String spinnerName(Spinner which) {
        return switch (which) {
            case SONG_TEMPO, TEMPO_CHANGE -> TempoDialog.TEMPO_SPINNER;
            case FONT_SIZE -> FontDialog.SIZE_SPINNER;
        };
    }

    private void close(Spinner which, DialogFixture dialog) {
        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));

        if (which == Spinner.FONT_SIZE) {
            dialogs.pressButton(dialogs.awaitDialog(SongSettingsDialog.class), Strings.get(Strings.DIALOG_BUTTON_CANCEL));
        }
    }

    private static JFormattedTextField textFieldOf(JSpinner spinner) {
        return AppDriver.readOnEventThread(() -> ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField());
    }

    private static int valueOf(JSpinner spinner) {
        return AppDriver.readOnEventThread(() -> (Integer) spinner.getValue());
    }

    private static String textOf(JFormattedTextField field) {
        return AppDriver.readOnEventThread(() -> field.getText());
    }
}
