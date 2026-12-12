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

import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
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

/**
 * The range of each integer spinner a dialog shows: the tempo dialog's, on the song's tempo
 * and on a tempo change, and the font chooser's size. One spinner walks the whole behavior;
 * every spinner checks the Enter. Typed text above the maximum warns on Tab and on
 * Enter, keeps focus in the field and never reaches the spinner's value; an arrow keeps the value
 * inside the range; a letter does not go in; a value inside the range, typed one key at a time
 * through a first digit below the minimum, commits; and one Enter on a value inside the range
 * commits it and accepts the dialog.
 */
class NumericSpinnerRangeTest extends AttachmentDialogE2ETest {

    /** Inside every spinner's range, with a first digit below every spinner's minimum. */
    private static final String INSIDE_VALUE = "120";

    private static final char LETTER = 'x';

    /** The name {@code BasicSpinnerUI} gives the spinner's up arrow. */
    private static final String NEXT_BUTTON = "Spinner.nextButton";

    private static final String EMPTY = "";

    /** The spinner that the full walk covers; every spinner shares the one filter and the one range check. */
    private static final Spinner WALKED_SPINNER = Spinner.SONG_TEMPO;

    enum Spinner {
        SONG_TEMPO,
        TEMPO_CHANGE,
        FONT_SIZE
    }

    @Test
    void testATypedValueOutsideTheRangeWarnsAndNeverReachesTheSpinner() {
        var which = WALKED_SPINNER;
        var dialog = open(which);
        var spinner = robot.finder().findByName(dialog.target(), spinnerName(which), JSpinner.class, true);
        var field = textFieldOf(spinner);
        var model = Objects.requireNonNull(GuiActionRunner.execute(() -> (SpinnerNumberModel) spinner.getModel()));
        var min = (Integer) Objects.requireNonNull(GuiActionRunner.execute(model::getMinimum));
        var max = (Integer) Objects.requireNonNull(GuiActionRunner.execute(model::getMaximum));
        var insideValue = Integer.parseInt(INSIDE_VALUE);
        assertThat(insideValue).as("the inside value is inside the range").isBetween(min, max);
        assertThat(Character.getNumericValue(INSIDE_VALUE.charAt(0)))
            .as("the inside value's first digit is below the minimum")
            .isLessThan(min);

        var initial = valueOf(spinner);
        robot.click(field);
        pause();
        replaceText(field, String.valueOf(max + 1));

        awaitAlert(() -> dispatchKey(field, KeyEvent.VK_TAB)).okButton().click();
        robot.waitForIdle();
        pause();
        assertThat(focusOwner()).as("Tab on a value above the maximum keeps focus in the field").isSameAs(field);
        assertThat(valueOf(spinner)).as("the value above the maximum does not commit on Tab").isEqualTo(initial);

        awaitAlert(() -> dispatchKey(field, KeyEvent.VK_ENTER)).okButton().click();
        robot.waitForIdle();
        pause();
        assertThat(dialog.target().isShowing()).as("Enter on a value above the maximum leaves the dialog open").isTrue();
        assertThat(valueOf(spinner)).as("the value above the maximum does not commit on Enter").isEqualTo(initial);

        robot.click(robot.finder().findByName(spinner, NEXT_BUTTON, JButton.class, true));
        robot.waitForIdle();
        pause();
        assertThat(valueOf(spinner)).as("the up arrow keeps the value inside the range").isBetween(min, max);

        replaceText(field, EMPTY);
        typeKey(field, INSIDE_VALUE.charAt(0));
        typeKey(field, INSIDE_VALUE.charAt(1));
        var beforeLetter = textOf(field);
        typeKey(field, LETTER);
        assertThat(textOf(field)).as("a letter does not go in").isEqualTo(beforeLetter);
        typeKey(field, INSIDE_VALUE.charAt(2));
        assertThat(textOf(field)).as("each digit goes in, the first one below the minimum").isEqualTo(INSIDE_VALUE);

        GuiActionRunner.execute(() -> dispatchKey(field, KeyEvent.VK_TAB));
        robot.waitForIdle();
        pause();
        assertThat(showingAlerts()).as("Tab on a value inside the range warns of nothing").isEmpty();
        assertThat(valueOf(spinner)).as("Tab commits a value inside the range").isEqualTo(insideValue);

        close(which, dialog);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Spinner.class)
    void testOneEnterOnATypedValueInsideTheRangeCommitsItAndAcceptsTheDialog(Spinner which) {
        var dialog = open(which);
        var spinner = robot.finder().findByName(dialog.target(), spinnerName(which), JSpinner.class, true);
        var field = textFieldOf(spinner);
        var max = (Integer) Objects.requireNonNull(
            GuiActionRunner.execute(() -> ((SpinnerNumberModel) spinner.getModel()).getMaximum()));
        assertThat(valueOf(spinner)).as("the typed value is a new one").isNotEqualTo(max);

        robot.click(field);
        pause();
        replaceText(field, String.valueOf(max));
        GuiActionRunner.execute(() -> dispatchKey(field, KeyEvent.VK_ENTER));
        robot.waitForIdle();
        pause();

        assertThat(valueOf(spinner)).as("Enter commits the value").isEqualTo(max);
        assertThat(dialog.target().isShowing()).as("the same Enter accepts the dialog").isFalse();

        if (which == Spinner.FONT_SIZE) {
            pressButton(awaitDialog(SongSettingsDialog.class), Strings.get(Strings.DIALOG_BUTTON_CANCEL));
        }
    }

    private DialogFixture open(Spinner which) {
        return switch (which) {
            case SONG_TEMPO -> {
                resetSong();
                yield openSongTempo();
            }
            case TEMPO_CHANGE -> {
                loadFixture(TEMPO_CHANGE.fixture());
                yield openDialog(TEMPO_CHANGE, TEMPO_CHANGE.carrierIndex());
            }
            case FONT_SIZE -> {
                resetSong();
                var dialog = openSongSettings();
                dialog.button(SongSettingsDialog.TITLE_FONT_CHOOSE_BUTTON).click();
                yield awaitDialog(FontDialog.class);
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
        pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));

        if (which == Spinner.FONT_SIZE) {
            pressButton(awaitDialog(SongSettingsDialog.class), Strings.get(Strings.DIALOG_BUTTON_CANCEL));
        }
    }

    private static JFormattedTextField textFieldOf(JSpinner spinner) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField()));
    }

    private static int valueOf(JSpinner spinner) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> (Integer) spinner.getValue()));
    }

    private static String textOf(JFormattedTextField field) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> field.getText()));
    }

    private static Object focusOwner() {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()));
    }

    /** Replaces the field's text with key events, which a typist's keys would send. */
    private void replaceText(JFormattedTextField field, String text) {
        GuiActionRunner.execute(field::selectAll);
        GuiActionRunner.execute(() -> dispatchKey(field, KeyEvent.VK_BACK_SPACE));

        for (var character : text.toCharArray()) {
            typeKey(field, character);
        }

        pause();
    }

    private static void typeKey(JFormattedTextField field, char character) {
        GuiActionRunner.execute(() -> field.dispatchEvent(new KeyEvent(
            field, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, character)));
    }

    /**
     * Sends a key press and release to the field on the calling thread. A press that opens an
     * alert returns only when the alert closes.
     */
    private static void dispatchKey(JFormattedTextField field, int keyCode) {
        var now = System.currentTimeMillis();
        field.dispatchEvent(new KeyEvent(field, KeyEvent.KEY_PRESSED, now, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
        field.dispatchEvent(new KeyEvent(field, KeyEvent.KEY_RELEASED, now, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
    }
}
