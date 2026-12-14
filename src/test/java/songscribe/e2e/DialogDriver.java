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

import java.awt.Component;
import java.awt.Dialog;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Collection;
import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JOptionPaneFinder;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.AbstractContainerFixture;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JButtonFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.checks.TestNames;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.BaseDialog;
import songscribe.ui.dialog.SongSettingsDialog;

/**
 * Drives dialogs and alerts: waits for one to open, finds its buttons and its tabs, and presses
 * them.
 */
final class DialogDriver {

    private static final int DIALOG_TIMEOUT_MS = 10_000;

    private final AppDriver app;

    DialogDriver(AppDriver app) {
        this.app = app;
    }

    /**
     * Queues {@code trigger} on the event thread and waits for a window of {@code dialogClass}
     * that was not already showing. The trigger is queued rather than run because a modal dialog
     * holds the event thread until it closes.
     *
     * @param dialogClass a class that carries {@link songscribe.checks.TestName}
     */
    DialogFixture awaitDialog(Runnable trigger, Class<?> dialogClass) {
        var name = TestNames.of(dialogClass);

        // A dialog this test closed can still be showing when the trigger is queued, and a
        // match on the name alone would then answer the closed dialog rather than the new one.
        var alreadyShowing = Objects.requireNonNull(GuiActionRunner.execute(() -> Arrays.stream(Window.getWindows())
            .filter(window -> window.isShowing() && name.equals(window.getName()))
            .toList()));

        SwingUtilities.invokeLater(trigger);

        return WindowFinder.findDialog(new GenericTypeMatcher<>(Dialog.class) {
                @Override
                protected boolean isMatching(Dialog dialog) {
                    return dialog.isShowing() && name.equals(dialog.getName()) && !alreadyShowing.contains(dialog);
                }
            })
            .withTimeout(DIALOG_TIMEOUT_MS)
            .using(app.robot());
    }

    /**
     * Waits for the showing window of {@code dialogClass}, for a dialog that a robot gesture opens.
     *
     * @param dialogClass a class that carries {@link songscribe.checks.TestName}
     */
    DialogFixture awaitDialog(Class<?> dialogClass) {
        return WindowFinder.findDialog(TestNames.of(dialogClass))
            .withTimeout(DIALOG_TIMEOUT_MS)
            .using(app.robot());
    }

    /**
     * Queues {@code trigger} on the event thread and waits for the alert it shows. The trigger is
     * queued rather than run because an alert is modal and holds the event thread until it closes.
     */
    JOptionPaneFixture awaitAlert(Runnable trigger) {
        SwingUtilities.invokeLater(trigger);

        return awaitAlert();
    }

    /**
     * Waits for the showing alert, for an alert that a robot gesture opens. A user gesture cannot
     * open a second alert while one shows, so the showing alert is the one the gesture opened.
     */
    JOptionPaneFixture awaitAlert() {
        return JOptionPaneFinder.findOptionPane()
            .withTimeout(DIALOG_TIMEOUT_MS)
            .using(app.robot());
    }

    /** The message of an alert, as text. */
    String messageOf(JOptionPaneFixture alert) {
        return String.valueOf(GuiActionRunner.execute(() -> alert.target().getMessage()));
    }

    Collection<JOptionPane> showingAlerts() {
        return app.robot().finder().findAll(new GenericTypeMatcher<>(JOptionPane.class, true) {
            @Override
            protected boolean isMatching(JOptionPane candidate) {
                return true;
            }
        });
    }

    /** The button labeled {@code text} in {@code window}. */
    JButtonFixture button(AbstractContainerFixture<?, ?, ?> window, String text) {
        return window.button(new GenericTypeMatcher<>(JButton.class) {
            @Override
            protected boolean isMatching(JButton candidate) {
                return text.equals(candidate.getText());
            }
        });
    }

    /** Clicks the button labeled {@code text} in {@code window} and waits for what the click posts. */
    void pressButton(AbstractContainerFixture<?, ?, ?> window, String text) {
        button(window, text).click();

        app.robot().waitForIdle();
        app.pause();
    }

    /** Answers a confirmation with "Yes", as {@link #pressButton}. */
    void pressYes(JOptionPaneFixture confirmation) {
        pressButton(confirmation, Objects.requireNonNull(UIManager.getString("OptionPane.yesButtonText")));
    }

    /** Answers a confirmation with "No", as {@link #pressButton}. */
    void pressNo(JOptionPaneFixture confirmation) {
        pressButton(confirmation, Objects.requireNonNull(UIManager.getString("OptionPane.noButtonText")));
    }

    /** Clicks the row of a tabbed dialog's sidebar that shows the title of a tab. */
    void selectTab(DialogFixture dialog, String titleKey) {
        dialog.list(BaseDialog.TAB_LIST).clickItem(Strings.get(titleKey));
        app.robot().waitForIdle();
        app.pause();
    }

    /** Opens Song Settings from the menu. */
    DialogFixture openSongSettings() {
        var item = Objects.requireNonNull(GuiActionRunner.execute(
            () -> app.findMenuItemForAction(null, Actions.SONG_SETTINGS_ACTION)));

        return awaitDialog(item::doClick, SongSettingsDialog.class);
    }

    /**
     * Replaces the text of {@code field} with key events, which the focus manager delivers to the
     * field when it owns the focus. The field has the focus when this is called.
     */
    void replaceText(JTextComponent field, String text) {
        GuiActionRunner.execute(field::selectAll);

        if (text.isEmpty()) {
            GuiActionRunner.execute(() -> dispatchKey(field, KeyEvent.VK_BACK_SPACE));
        }

        for (var character : text.toCharArray()) {
            typeKey(field, character);
        }

        app.pause();
    }

    /** Sends a key-typed event for {@code character} to {@code field}. */
    void typeKey(JTextComponent field, char character) {
        GuiActionRunner.execute(() -> field.dispatchEvent(new KeyEvent(
            field, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, character)));
    }

    /**
     * Sends a key press and release to {@code field} on the calling thread, which is the event
     * thread. A press that opens an alert returns only when the alert closes.
     */
    void dispatchKey(JTextComponent field, int keyCode) {
        var now = System.currentTimeMillis();
        field.dispatchEvent(new KeyEvent(field, KeyEvent.KEY_PRESSED, now, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
        field.dispatchEvent(new KeyEvent(field, KeyEvent.KEY_RELEASED, now, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
    }

    /** The component that has the keyboard focus, or {@code null} when none has. */
    @Nullable Component focusOwner() {
        return GuiActionRunner.execute(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
    }
}
