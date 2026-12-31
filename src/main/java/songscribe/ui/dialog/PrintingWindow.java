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
package songscribe.ui.dialog;

import java.awt.Dialog;
import java.awt.Graphics;
import java.awt.Window;
import java.awt.print.PrinterException;
import java.time.Duration;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.ui.DialogWindows;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.VisibleDialogs;

/**
 * The application-modal window that is on screen while a print job runs. The user cannot close it.
 * <p>
 * The job runs on the event thread, because the renderers and
 * {@link songscribe.font.TextMeasurement} belong to that thread. On macOS,
 * {@link java.awt.print.PrinterJob#print()} on the event thread runs a secondary event loop, and draws
 * each page between the events of that loop, from the live song. An edit between two pages would
 * print a song that differs from its layout, so this window must stay modal until the job ends: it
 * is what stops an edit and a command until the last page is drawn.
 */
public final class PrintingWindow {

    private static final Duration MIN_TIME_ON_SCREEN = Duration.ofSeconds(2);

    /** Printing that can fail. */
    @FunctionalInterface
    public interface Job {
        void run() throws PrinterException;
    }

    private final Job job;
    private final JDialog dialog;

    private boolean isJobScheduled = false;
    private long shownAtNanos = 0;
    private @Nullable PrinterException printerFailure = null;
    private @Nullable RuntimeException runtimeFailure = null;

    private PrintingWindow(Window owner, Job job) {
        this.job = job;
        dialog = new JDialog(owner, Dialog.ModalityType.APPLICATION_MODAL);

        var label = new JLabel(Strings.DIALOG_PRINT_PROGRESS.get()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                scheduleJob();
            }
        };
        label.setBorder(UIUtils.spacingBorder(FlatLafKey.DIALOG_STD_PADDING));

        dialog.setContentPane(label);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        dialog.setResizable(false);
        dialog.pack();
        DialogWindows.position(dialog, owner);
    }

    /**
     * Shows the window over {@code owner} and runs {@code job} once the window is painted. Returns,
     * or throws what the job threw, when the window has closed, which is not before it has been on
     * screen for {@link #MIN_TIME_ON_SCREEN}. Call it on the event thread.
     */
    public static void show(Window owner, Job job) throws PrinterException {
        new PrintingWindow(owner, job).showUntilJobEnds();
    }

    private void showUntilJobEnds() throws PrinterException {
        var membership = VisibleDialogs.newMembership();
        membership.open();

        try {
            dialog.setVisible(true);
        } finally {
            dialog.dispose();
            membership.close();
        }

        if (printerFailure != null) {
            throw printerFailure;
        }

        if (runtimeFailure != null) {
            throw runtimeFailure;
        }
    }

    // Queued from the first paint, so that the window has its text before the job occupies the thread.
    private void scheduleJob() {
        if (isJobScheduled) {
            return;
        }

        isJobScheduled = true;
        shownAtNanos = System.nanoTime();
        SwingUtilities.invokeLater(this::runJob);
    }

    private void runJob() {
        try {
            job.run();
        } catch (PrinterException e) {
            printerFailure = e;
        } catch (RuntimeException e) {
            runtimeFailure = e;
        } finally {
            closeAfterMinimumTime();
        }
    }

    private void closeAfterMinimumTime() {
        var onScreen = Duration.ofNanos(System.nanoTime() - shownAtNanos);
        var remaining = MIN_TIME_ON_SCREEN.minus(onScreen);

        if (!remaining.isPositive()) {
            dialog.dispose();
            return;
        }

        // A sleep here would hold the event thread and leave the window unpainted.
        var closeTimer = new Timer(Math.toIntExact(remaining.toMillis()), _ -> dialog.dispose());
        closeTimer.setRepeats(false);
        closeTimer.start();
    }
}
