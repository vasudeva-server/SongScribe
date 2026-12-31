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
import java.awt.Point;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Collection;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JOptionPaneFinder;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.AbstractContainerFixture;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JButtonFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.assertj.swing.fixture.JTextComponentFixture;

import songscribe.Strings;
import songscribe.checks.TestNames;
import songscribe.ui.action.UIAction;
import songscribe.ui.dialog.AboutDialog;
import songscribe.ui.dialog.BaseDialog;
import songscribe.ui.dialog.PreferencesDialog;
import songscribe.ui.dialog.SongSettingsDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives dialogs and alerts: waits for one to open, finds its buttons and its tabs, and presses
 * them.
 * <p>
 * Call a method that answers a live window component or song object on the event thread, as
 * {@link AppDriver} states. Every other method moves to that thread itself.
 */
final class DialogDriver {

    /** macOS follows it with the name of the process, which differs in a test run. */
    static final String ABOUT_ITEM_PREFIX = "About ";

    /** macOS ends the title of the item with an ellipsis. */
    static final String SETTINGS_ITEM_PREFIX = "Settings";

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
        var alreadyShowing = AppDriver.readOnEventThread(() -> Arrays.stream(Window.getWindows())
            .filter(window -> window.isShowing() && name.equals(window.getName()))
            .toList());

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

    DialogFixture awaitDialogFromMenu(UIAction action, Class<?> dialogClass) {
        return awaitDialog(app.menuItemClick(action), dialogClass);
    }

    /**
     * @param description names the item in the failure when no item matches
     */
    DialogFixture awaitDialogFromMenu(String description, Predicate<JMenuItem> matches, Class<?> dialogClass) {
        return awaitDialog(app.menuItemClick(description, matches), dialogClass);
    }

    /**
     * @param dialogClass a class that carries {@link songscribe.checks.TestName}
     */
    DialogFixture awaitDialog(Class<?> dialogClass) {
        return WindowFinder.findDialog(TestNames.of(dialogClass))
            .withTimeout(DIALOG_TIMEOUT_MS)
            .using(app.robot());
    }

    /**
     * {@code trigger} is queued and not run at once, because an alert holds the event thread.
     */
    JOptionPaneFixture awaitAlert(Runnable trigger) {
        SwingUtilities.invokeLater(trigger);

        return awaitAlert();
    }

    JOptionPaneFixture awaitAlertFromMenu(UIAction action) {
        return awaitAlert(app.menuItemClick(action));
    }

    /**
     * @param description names the item in the failure when no item matches
     */
    JOptionPaneFixture awaitAlertFromMenu(String description, Predicate<JMenuItem> matches) {
        return awaitAlert(app.menuItemClick(description, matches));
    }

    /**
     * A user gesture cannot open a second alert while one shows, so the showing alert is the one
     * the gesture opened.
     */
    JOptionPaneFixture awaitAlert() {
        return JOptionPaneFinder.findOptionPane()
            .withTimeout(DIALOG_TIMEOUT_MS)
            .using(app.robot());
    }

    void dismissAlert(JOptionPaneFixture alert) {
        alert.okButton().click();
        app.robot().waitForIdle();
    }

    /**
     * The warning is modal, so a click on the score or the toolbar does nothing until it is
     * dismissed. A song with a line that overflows shows it once, at its first layout.
     */
    void dismissOverflowWarning() {
        var alert = awaitAlert();
        alert.requireTitle(Strings.ALERT_TITLE_LINES_DO_NOT_FIT.get());
        dismissAlert(alert);
    }

    /** Asserts that {@code alert} says that a line start of the lyrics was deleted, and that no alert follows it. */
    void dismissLineStartAlert(JOptionPaneFixture alert) {
        assertThat(messageOf(alert)).as("the alert says that a line start was deleted")
            .isEqualTo(Strings.ALERT_LINE_START.get());
        dismissAlert(alert);
        app.pause();
        assertNoAlertShows("the message shows one time");
    }

    /**
     * An alert that does show is closed first, so that no dialog stays open for the next class.
     */
    void assertNoAlertShows(String promise) {
        var alerts = showingAlerts();
        alerts.forEach(alert -> new JOptionPaneFixture(app.robot(), alert).okButton().click());
        assertThat(alerts).as(promise).isEmpty();
    }

    String messageOf(JOptionPaneFixture alert) {
        return String.valueOf(GuiActionRunner.execute(() -> alert.target().getMessage()));
    }

    Collection<JDialog> showingDialogs() {
        return Arrays.stream(Window.getWindows())
            .filter(JDialog.class::isInstance)
            .map(JDialog.class::cast)
            .filter(Window::isShowing)
            .toList();
    }

    Collection<JOptionPane> showingAlerts() {
        return app.showingComponentsOf(JOptionPane.class);
    }

    JButtonFixture button(AbstractContainerFixture<?, ?, ?> window, String text) {
        return window.button(new GenericTypeMatcher<>(JButton.class) {
            @Override
            protected boolean isMatching(JButton candidate) {
                return text.equals(candidate.getText());
            }
        });
    }

    /** Leaves the pointer where it is. */
    void pressButtonByKeyboard(AbstractContainerFixture<?, ?, ?> window, Strings.PlainKey buttonKey) {
        var button = button(window, buttonKey.get()).target();
        // Not the focus or key methods of the fixture, which move the mouse onto the button.
        GuiActionRunner.execute(() -> {
            button.requestFocusInWindow();
        });
        app.robot().waitForIdle();
        app.pause();
        assertThat(AppDriver.readOnEventThread(button::isFocusOwner)).as("the button has the focus").isTrue();
        app.robot().pressAndReleaseKey(KeyEvent.VK_SPACE);

        app.robot().waitForIdle();
        app.pause();
    }

    void pressButton(AbstractContainerFixture<?, ?, ?> window, String text) {
        button(window, text).click();

        app.robot().waitForIdle();
        app.pause();
    }

    void pressButtonWithKey(AbstractContainerFixture<?, ?, ?> window, Strings.PlainKey buttonKey) {
        pressButton(window, buttonKey.get());
    }

    void pressSave(JOptionPaneFixture alert) {
        pressButtonWithKey(alert, Strings.BUTTON_SAVE);
    }

    void pressRevert(JOptionPaneFixture alert) {
        pressButtonWithKey(alert, Strings.BUTTON_REVERT);
    }

    void pressOk(AbstractContainerFixture<?, ?, ?> window) {
        pressButtonWithKey(window, Strings.DIALOG_BUTTON_OK);
    }

    void pressCancel(AbstractContainerFixture<?, ?, ?> window) {
        pressButtonWithKey(window, Strings.BUTTON_CANCEL);
    }

    /** For cleanup: does nothing when the window no longer shows. */
    void cancelIfShowing(AbstractContainerFixture<?, ?, ?> window) {
        if (isShowing(window)) {
            var cancelButton = cancelButton(window).target();
            GuiActionRunner.execute(() -> cancelButton.doClick());
        }
    }

    JButtonFixture cancelButton(AbstractContainerFixture<?, ?, ?> window) {
        return button(window, Strings.BUTTON_CANCEL.get());
    }

    /** Moves the window of the button, so that the center of the button is at the point. */
    void moveWindowToPutButtonAt(JButtonFixture button, Point screenPoint) {
        var target = button.target();

        GuiActionRunner.execute(() -> {
            var window = SwingUtilities.getWindowAncestor(target);
            var center = centerOnScreen(target);
            window.setLocation(
                window.getX() + screenPoint.x - center.x,
                window.getY() + screenPoint.y - center.y);
        });
        app.robot().waitForIdle();
        app.pause();

        assertThat(AppDriver.readOnEventThread(() -> centerOnScreen(target)))
            .as("the system lets the window move, so that the button is at the point")
            .isEqualTo(screenPoint);
    }

    private static Point centerOnScreen(Component component) {
        var center = component.getLocationOnScreen();
        center.translate(component.getWidth() / 2, component.getHeight() / 2);

        return center;
    }

    void pressEscape(JOptionPaneFixture alert) {
        GuiActionRunner.execute(
            () -> app.sendKey(alert.target(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)));
        app.robot().waitForIdle();
        app.pause();
    }

    JOptionPaneFixture awaitAlertFromButton(DialogFixture dialog, String text) {
        var target = button(dialog, text).target();

        return awaitAlert(target::doClick);
    }

    /** Do not call it on the event thread, which the selection from the native menu needs. */
    DialogFixture openAbout() {
        app.selectApplicationMenuItem(ABOUT_ITEM_PREFIX);

        return awaitDialog(AboutDialog.class);
    }

    /** For cleanup: does nothing when the window no longer shows. */
    void closeAboutIfShowing(DialogFixture about) {
        if (isShowing(about)) {
            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        }
    }

    boolean isShowing(AbstractContainerFixture<?, ?, ?> window) {
        return AppDriver.readOnEventThread(window.target()::isShowing);
    }

    void assertOutside(DialogFixture dialog, Point screenPoint) {
        assertThat(AppDriver.readOnEventThread(() -> dialog.target().getBounds()).contains(screenPoint))
            .as("the window covers the point")
            .isFalse();
    }

    DialogFixture openPreferences() {
        var preferencesAction = AppDriver.actions().preferencesAction;

        return awaitDialog(() -> preferencesAction.perform(preferencesAction), PreferencesDialog.class);
    }

    void selectTab(DialogFixture dialog, Strings.PlainKey titleKey) {
        dialog.list(BaseDialog.TAB_LIST).clickItem(titleKey.get());
        app.robot().waitForIdle();
        app.pause();
    }

    DialogFixture openSongSettings() {
        return awaitDialogFromMenu(AppDriver.actions().songSettingsAction, SongSettingsDialog.class);
    }

    void enterText(JTextComponentFixture field, String text) {
        var target = field.target();
        app.robot().click(target);
        app.pause();
        replaceText(target, text);
    }

    /**
     * The key events reach the field through the focus manager, so the field must have the focus.
     */
    void replaceText(JTextComponent field, String text) {
        GuiActionRunner.execute(field::selectAll);

        if (text.isEmpty()) {
            GuiActionRunner.execute(() -> dispatchKey(field, KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0)));
        }

        for (var character : text.toCharArray()) {
            typeKey(field, character);
        }

        app.pause();
    }

    void typeKey(JTextComponent field, char character) {
        GuiActionRunner.execute(() -> app.sendCharacter(field, character));
    }

    /**
     * Runs on the calling thread, which must be the event thread. A press that opens an alert returns only when the alert closes.
     */
    void dispatchKey(JTextComponent field, KeyStroke keyStroke) {
        app.sendKey(field, keyStroke);
    }
}
