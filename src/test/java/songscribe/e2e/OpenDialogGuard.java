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

import java.awt.AWTEvent;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ComponentEvent;
import java.awt.event.InvocationEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler;

/**
 * Fails a test that lets a modal dialog hold it or outlive it, and closes the dialog. Without it, a test that opens an
 * alert inside {@link GuiActionRunner#execute} waits forever: the call returns only when the alert closes, and the code
 * that closes it comes after the call.
 */
final class OpenDialogGuard implements AfterEachCallback, TestExecutionExceptionHandler {

    private static final String EVENT_THREAD_ACTION_PACKAGE = GuiActionRunner.class.getPackageName();

    private static final String QUEUED_CALL_CLASS = InvocationEvent.class.getName();

    /** The click that closes a dialog can still be on its way when the test method returns. */
    private static final long CLOSING_TIMEOUT_MS = 2_000;

    private static final long CLOSING_POLL_MS = 20;

    /** The dialogs that held a test and that no failure names yet. Only the event thread uses it. */
    private static final List<String> dialogsThatHeldTheTest = new ArrayList<>();

    /** Call this once for the process, before the application can show a dialog. */
    static void install() {
        // A dialog posts WINDOW_OPENED only the first time that it shows, and COMPONENT_SHOWN each time.
        Toolkit.getDefaultToolkit().addAWTEventListener(
            OpenDialogGuard::closeWhenItHoldsTheTest, AWTEvent.COMPONENT_EVENT_MASK);
    }

    private static void closeWhenItHoldsTheTest(AWTEvent event) {
        if (event.getID() == ComponentEvent.COMPONENT_SHOWN
            && event.getSource() instanceof Dialog dialog
            && dialog.isModal()
            && isInsideCallThatTheTestWaitsFor()) {
            dialogsThatHeldTheTest.add(describe(dialog));
            SwingUtilities.invokeLater(dialog::dispose);
        }
    }

    /**
     * A modal dialog dispatches events from inside the call that opened it, so that call is on the stack. A test thread
     * waits for a call of {@link GuiActionRunner} only when the event queue runs it. On the event thread,
     * {@code GuiActionRunner} runs it directly, and no test thread waits.
     */
    private static boolean isInsideCallThatTheTestWaitsFor() {
        var stack = Thread.currentThread().getStackTrace();

        for (var i = 1; i < stack.length; i++) {
            if (stack[i].getClassName().equals(QUEUED_CALL_CLASS)
                && stack[i - 1].getClassName().startsWith(EVENT_THREAD_ACTION_PACKAGE)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public void handleTestExecutionException(ExtensionContext context, Throwable throwable) throws Throwable {
        var held = takeDialogsThatHeldTheTest();

        if (held.isEmpty()) {
            throw throwable;
        }

        throw new AssertionError(heldMessage(held), throwable);
    }

    @Override
    public void afterEach(ExtensionContext context) throws InterruptedException {
        var held = takeDialogsThatHeldTheTest();
        var leftOpen = closeDialogsLeftOpen();

        if (!held.isEmpty()) {
            throw new AssertionError(heldMessage(held));
        }

        // A test that failed before it closed its dialog has its own failure to report.
        if (!leftOpen.isEmpty() && context.getExecutionException().isEmpty()) {
            throw new AssertionError("The test ended with a dialog open: " + String.join("; ", leftOpen));
        }
    }

    private static String heldMessage(List<String> held) {
        return "A dialog opened inside a call that the test waits for, where no later step of the test can close it: "
            + String.join("; ", held) + ". Open an expected dialog through DialogDriver.";
    }

    private static List<String> takeDialogsThatHeldTheTest() {
        return AppDriver.readOnEventThread(() -> {
            var taken = List.copyOf(dialogsThatHeldTheTest);
            dialogsThatHeldTheTest.clear();

            return taken;
        });
    }

    private static List<String> closeDialogsLeftOpen() throws InterruptedException {
        var deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(CLOSING_TIMEOUT_MS);

        while (!AppDriver.readOnEventThread(OpenDialogGuard::showingModalDialogs).isEmpty()) {
            if (System.nanoTime() >= deadline) {
                return AppDriver.readOnEventThread(() -> {
                    var dialogs = showingModalDialogs();
                    var descriptions = dialogs.stream().map(OpenDialogGuard::describe).toList();
                    dialogs.forEach(Window::dispose);

                    return descriptions;
                });
            }

            Thread.sleep(CLOSING_POLL_MS);
        }

        return List.of();
    }

    private static List<Dialog> showingModalDialogs() {
        return Arrays.stream(Window.getWindows())
            .filter(Window::isShowing)
            .filter(Dialog.class::isInstance)
            .map(Dialog.class::cast)
            .filter(Dialog::isModal)
            .toList();
    }

    private static String describe(Dialog dialog) {
        var alertText = alertTextIn(dialog);

        return alertText.isEmpty()
            ? "\"%s\" (%s)".formatted(dialog.getTitle(), dialog.getClass().getSimpleName())
            : "the alert \"%s\"".formatted(alertText);
    }

    /** Empty when the container holds no {@link JOptionPane}. */
    private static String alertTextIn(Container container) {
        for (var child : container.getComponents()) {
            if (child instanceof JOptionPane alert) {
                return String.valueOf(alert.getMessage());
            }

            if (child instanceof Container nested) {
                var text = alertTextIn(nested);

                if (!text.isEmpty()) {
                    return text;
                }
            }
        }

        return "";
    }
}
