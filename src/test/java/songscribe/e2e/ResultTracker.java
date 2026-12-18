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
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeTestExecutionCallback;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;
import org.junit.jupiter.api.extension.TestWatcher;

import songscribe.ui.component.MainFrame;

/**
 * Shows the progress of an e2e run over the score, stops the run after the first failure, and
 * gives a person who debugs the run control of each test. The counts and slow mode last for the
 * whole run.
 */
@SuppressWarnings("AssignmentToStaticFieldFromInstanceMethod")
final class ResultTracker
    implements BeforeAllCallback, AfterAllCallback, BeforeTestExecutionCallback, ExecutionCondition, TestWatcher,
    InvocationInterceptor {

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

    private @Nullable StatusOverlay statusOverlay = null;
    private boolean continueMode = false;

    /** Can change between two tests, so do not keep the answer. */
    static boolean isSlowMode() {
        return slowMode;
    }

    /** The main window exists by now, because JUnit creates a per-class test instance before this. */
    @Override
    public void beforeAll(ExtensionContext context) {
        statusOverlay = GuiActionRunner.execute(StatusOverlay::new);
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
            throw throwable;
        }
    }

    @Override
    public void afterAll(ExtensionContext context) {
        // The exception of a class context comes from a @BeforeAll or @AfterAll method or a class-level
        // extension. JUnit keeps the exception of a test method in the context of that method only.
        if (context.getExecutionException().isPresent()) {
            failCount++;
        }

        var overlay = statusOverlay;

        // JUnit also calls afterAll when beforeAll threw, and then no overlay exists.
        if (overlay != null) {
            GuiActionRunner.execute(overlay::dispose);
            statusOverlay = null;
        }
    }

    @Override
    public void beforeTestExecution(ExtensionContext context) {
        showStatus(context);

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
        showStatus(context);
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        failCount++;
        showStatus(context);
    }

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        if (FAIL_FAST && failCount > 0) {
            return ConditionEvaluationResult.disabled("Fail-fast: a previous test or class failed");
        }

        return ConditionEvaluationResult.enabled("");
    }

    private static String buildTestIdentity(ExtensionContext context) {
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

        return String.join(" > ", parts);
    }

    private void showStatus(ExtensionContext context) {
        var text = String.format(
            "<html>&nbsp;&nbsp;<font color='#4caf50'>+%d</font>&nbsp;<font color='#f44336'>-%d</font>"
                + "&nbsp;&nbsp;&mdash;&nbsp;&nbsp;%s&nbsp;&nbsp;</html>",
            passCount,
            failCount,
            buildTestIdentity(context).replace(">", "&gt;")
        );
        var overlay = requireStatusOverlay();

        GuiActionRunner.execute(() -> overlay.show(text));
    }

    private StatusOverlay requireStatusOverlay() {
        return Objects.requireNonNull(statusOverlay, "the status overlay exists from beforeAll to afterAll");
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

    /** Lives from its construction, which shows it, to {@link #dispose}. Use it on the event thread only. */
    private static final class StatusOverlay {

        private static final int ARC_VIEW_PX = 4;

        /** Margin between the bottoms of the overlay and the score view when the score view fits on screen. */
        private static final int SCORE_MARGIN_VIEW_PX = 8;

        /** Margin between the bottoms of the overlay and the screen when the score view extends below the screen. */
        private static final int SCREEN_MARGIN_VIEW_PX = 13;

        private static final int VERTICAL_PADDING_VIEW_PX = 6;
        private static final int HORIZONTAL_PADDING_VIEW_PX = 12;
        private static final int FONT_SIZE_PT = 16;
        private static final int BACKGROUND_ALPHA = 180;

        private static final Color TRANSPARENT = new Color(0, 0, 0, 0);
        private static final Color BACKGROUND = new Color(0, 0, 0, BACKGROUND_ALPHA);

        private final JWindow window = new JWindow(MainFrame.getInstance());
        private final JLabel label = new JLabel("", SwingConstants.CENTER);

        StatusOverlay() {
            label.setFont(new Font("Source Sans 3", Font.BOLD, FONT_SIZE_PT));
            label.setForeground(Color.WHITE);
            label.setBorder(BorderFactory.createEmptyBorder(
                VERTICAL_PADDING_VIEW_PX, HORIZONTAL_PADDING_VIEW_PX, VERTICAL_PADDING_VIEW_PX, HORIZONTAL_PADDING_VIEW_PX));

            var panel = new JPanel(new BorderLayout()) {
                @Override
                protected void paintComponent(Graphics g) {
                    var graphics2d = (Graphics2D) g.create();
                    graphics2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    graphics2d.setColor(BACKGROUND);
                    graphics2d.fillRoundRect(0, 0, getWidth(), getHeight(), ARC_VIEW_PX * 2, ARC_VIEW_PX * 2);
                    graphics2d.dispose();
                }
            };
            panel.setOpaque(false);
            panel.add(label);

            window.setBackground(TRANSPARENT);
            window.setContentPane(panel);
            window.setAlwaysOnTop(true);
            window.setVisible(true);
        }

        void show(String text) {
            label.setText(text);
            window.pack();
            position();
        }

        void dispose() {
            window.dispose();
        }

        private void position() {
            var scoreView = MainFrame.getInstance().getScoreView();
            var scoreLocation = scoreView.getLocationOnScreen();
            var scoreSize = scoreView.getSize();
            var overlaySize = window.getPreferredSize();
            var screenBounds = window.getGraphicsConfiguration().getBounds();

            int overlayY;

            var screenBottom = screenBounds.y + screenBounds.height;

            if (scoreLocation.y + scoreSize.height > screenBottom) {
                overlayY = screenBottom - overlaySize.height - SCREEN_MARGIN_VIEW_PX;
            } else {
                overlayY = scoreLocation.y + scoreSize.height - overlaySize.height - SCORE_MARGIN_VIEW_PX;
            }

            window.setLocation(scoreLocation.x + (scoreSize.width - overlaySize.width) / 2, overlayY);
            window.setSize(overlaySize);
        }
    }
}
