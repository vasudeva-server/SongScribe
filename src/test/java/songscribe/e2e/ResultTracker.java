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

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeTestExecutionCallback;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;
import org.junit.jupiter.api.extension.TestWatcher;

import songscribe.ui.component.MainFrame;

/**
 * Shows the progress of an e2e run in its log window, stops the run after the first failure, and
 * gives a person who debugs the run control of each test. The counts, the log and slow mode last
 * for the whole run.
 */
@SuppressWarnings("AssignmentToStaticFieldFromInstanceMethod")
final class ResultTracker
    implements AfterAllCallback, BeforeTestExecutionCallback, ExecutionCondition, TestWatcher, InvocationInterceptor {

    static final boolean DEBUG_MODE = Boolean.getBoolean("e2e.debug");
    private static final boolean FAIL_FAST = Boolean.getBoolean("e2e.failFast");

    /** The pause in slow mode before each test and between UI actions. */
    static final int SLOW_DELAY_MS = 1000;

    private static final int MESSAGE_PADDING_VIEW_PX = 12;
    private static final int DIALOG_SIDE_PADDING_VIEW_PX = 16;
    private static final int BUTTON_GAP_VIEW_PX = 13;

    private static boolean slowMode = false;
    private static int passCount = 0;
    private static int failCount = 0;
    private static int remainingCount = 0;

    private static @Nullable RunLog runLog = null;

    private boolean continueMode = false;

    /** Can change between two tests, so do not keep the answer. */
    static boolean isSlowMode() {
        return slowMode;
    }

    @Override
    public <T> T interceptTestClassConstructor(
        Invocation<T> invocation,
        ReflectiveInvocationContext<Constructor<T>> invocationContext,
        ExtensionContext extensionContext
    ) throws Throwable {
        // JUnit calls neither beforeAll nor afterAll for a class whose constructor fails, so afterAll
        // cannot count this failure.
        try {
            return invocation.proceed();
        } catch (Throwable throwable) {
            failCount++;
            log(log -> log.failed(new RunLog.Entry(namesTo(extensionContext), "constructor", null), throwable));
            throw throwable;
        }
    }

    @Override
    public void afterAll(ExtensionContext context) {
        // The exception of a class context comes from a @BeforeAll or @AfterAll method or a class-level
        // extension. JUnit keeps the exception of a test method in the context of that method only.
        context.getExecutionException().ifPresent(cause -> {
            failCount++;
            log(log -> log.failed(new RunLog.Entry(namesTo(context), "setup or cleanup of the class", null), cause));
        });
    }

    @Override
    public void beforeTestExecution(ExtensionContext context) {
        log(log -> log.started(testEntry(context)));

        if (DEBUG_MODE && !continueMode) {
            showDebugDialog(buildTestIdentity(context));
        }

        if (slowMode) {
            try {
                Thread.sleep(SLOW_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void testSuccessful(ExtensionContext context) {
        passCount++;
        log(log -> log.passed(testEntry(context)));
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        failCount++;
        log(log -> log.failed(testEntry(context), cause));
    }

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        if (FAIL_FAST && failCount > 0) {
            return ConditionEvaluationResult.disabled("Fail-fast: a previous test or class failed");
        }

        return ConditionEvaluationResult.enabled("");
    }

    private static String buildTestIdentity(ExtensionContext context) {
        return String.join(" > ", namesTo(context));
    }

    private static RunLog.Entry testEntry(ExtensionContext testContext) {
        var names = namesTo(testContext);

        var last = names.size() - 1;

        // The parent of one invocation of a method that runs more than once, such as one case of a
        // parameterized test, is the context of the method. The parent of any other test is a class.
        if (testContext.getParent().flatMap(ExtensionContext::getTestMethod).isEmpty()) {
            return new RunLog.Entry(names.subList(0, last), names.get(last), null);
        }

        var methodIndex = last - 1;

        return new RunLog.Entry(names.subList(0, methodIndex), names.get(methodIndex), names.get(last));
    }

    /** The names of the classes that contain the context, outermost first, then the name of the context. */
    private static List<String> namesTo(ExtensionContext context) {
        var parts = new ArrayList<String>();
        var current = context;

        while (current != null) {
            var displayName = current.getDisplayName();

            // Skip the engine-level context (e.g. "JUnit Jupiter")
            if (current.getParent().isEmpty()) {
                break;
            }

            if (displayName.endsWith("()")) {
                displayName = displayName.substring(0, displayName.length() - 2);
            }

            parts.addFirst(displayName);
            current = current.getParent().orElse(null);
        }

        return parts;
    }

    private static void log(Consumer<RunLog> entry) {
        var log = requireRunLog();

        GuiActionRunner.execute(() -> {
            entry.accept(log);
            log.showCounts(counts());
        });
    }

    private static RunLog.Counts counts() {
        return new RunLog.Counts(passCount, failCount, remainingCount);
    }

    /** Does not open the log window, because a run of the unit tests must show none. */
    static void showRemaining(int count) {
        remainingCount = count;

        var log = runLog;

        if (log != null) {
            GuiActionRunner.execute(() -> log.showCounts(counts()));
        }
    }

    /** Call this after the theme of the application starts and before its main window shows. */
    static void showRunLog() {
        requireRunLog();
    }

    private static RunLog requireRunLog() {
        var existing = runLog;

        if (existing != null) {
            return existing;
        }

        var created = AppDriver.readOnEventThread(() -> new RunLog(counts()));
        runLog = created;

        return created;
    }

    private enum DebugAction { OK, CONTINUE, STOP }

    private void showDebugDialog(String testIdentity) {
        var result = new DebugAction[]{DebugAction.OK};
        var latch = new CountDownLatch(1);

        SwingUtilities.invokeLater(() -> {
            var dialog = new JDialog(MainFrame.getInstance(), "E2E Debug", true);
            dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

            var messageLabel = new JLabel(testIdentity);
            messageLabel.setBorder(BorderFactory.createEmptyBorder(
                MESSAGE_PADDING_VIEW_PX, DIALOG_SIDE_PADDING_VIEW_PX, MESSAGE_PADDING_VIEW_PX, DIALOG_SIDE_PADDING_VIEW_PX));

            var okButton = new JButton("OK");
            var slowButton = new JButton(slowMode ? "Slow Off" : "Slow On");
            var continueButton = new JButton("Continue");
            var stopButton = new JButton("Stop");

            okButton.addActionListener(_ -> {
                result[0] = DebugAction.OK;
                dialog.dispose();
                latch.countDown();
            });

            slowButton.addActionListener(_ -> {
                slowMode = !slowMode;
                slowButton.setText(slowMode ? "Slow Off" : "Slow On");
            });

            continueButton.addActionListener(_ -> {
                result[0] = DebugAction.CONTINUE;
                dialog.dispose();
                latch.countDown();
            });

            stopButton.addActionListener(_ -> {
                result[0] = DebugAction.STOP;
                dialog.dispose();
                latch.countDown();
            });

            var buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, BUTTON_GAP_VIEW_PX, 0));
            buttonPanel.setBorder(BorderFactory.createEmptyBorder(
                0, DIALOG_SIDE_PADDING_VIEW_PX, BUTTON_GAP_VIEW_PX, DIALOG_SIDE_PADDING_VIEW_PX));
            buttonPanel.add(stopButton);
            buttonPanel.add(continueButton);
            buttonPanel.add(slowButton);
            buttonPanel.add(okButton);

            dialog.getRootPane().setDefaultButton(okButton);
            dialog.setLayout(new BorderLayout());
            dialog.add(messageLabel, BorderLayout.CENTER);
            dialog.add(buttonPanel, BorderLayout.SOUTH);
            dialog.pack();
            dialog.setLocationRelativeTo(MainFrame.getInstance());
            dialog.addWindowListener(new WindowAdapter() {
                @Override
                public void windowOpened(WindowEvent e) {
                    okButton.requestFocusInWindow();
                }
            });
            dialog.setVisible(true);
        });

        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        if (result[0] == DebugAction.STOP) {
            System.exit(0);
        }

        if (result[0] == DebugAction.CONTINUE) {
            continueMode = true;
        }
    }

}
