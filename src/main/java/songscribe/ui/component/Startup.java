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

package songscribe.ui.component;

import java.io.File;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.SongScribe;
import songscribe.Strings;
import songscribe.error.RuntimeError;
import songscribe.prefs.Prefs;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.playback.MidiController;

/** The launch of the application, from the splash to the first startup action. */
public final class Startup {

    private static final Logger LOG = LoggerFactory.getLogger(Startup.class);

    private static final Duration MIN_SPLASH_DURATION = Duration.ofSeconds(2);
    private static final Duration MIDI_INIT_TIMEOUT = Duration.ofSeconds(5);

    /** Far enough off every screen that the pre-warm dialog is never seen. */
    private static final int OFFSCREEN_COORDINATE_VIEW_PX = -10000;

    private static final String FATAL_LOG_MESSAGE = "Fatal startup error";
    private static final String FAILURE_MESSAGE = "Application startup failed";

    private final SplashWindow splashWindow = new SplashWindow();
    private final StartupErrorQueue errors = new StartupErrorQueue(this::showError);

    private Startup() {}

    /**
     * Call once per process, on the event thread.
     *
     * @param args the files that the command line names; with none, the preference of the user
     *     decides what opens
     */
    public static void run(String[] args) {
        Startup startup;

        try {
            // Initialize the minimal theme (Regular font face + preferred family)
            // before creating the splash so it renders in Source Sans, not a fallback.
            SongScribe.initMinimalTheme();
            startup = new Startup();
        } catch (Exception e) {
            LOG.error(FAILURE_MESSAGE, e);
            throw RuntimeError.exit(FATAL_LOG_MESSAGE, FAILURE_MESSAGE);
        }

        startup.launch(args);
    }

    private void launch(String[] args) {
        try {
            splashWindow.showSplash();
            var splashShownAt = Instant.now();

            // Start MIDI init on a daemon thread so it runs in parallel with font
            // installation and window construction.
            var midiReadyLatch = MidiController.openMidiAsync(errors::report);

            RecentDocumentsManager.forgetMissingFiles();

            // Build the main window while MIDI initializes in the background, but do NOT
            // show it — reveal() will show it after the gate fires on the EDT.
            var mainFrame = SongScribe.buildMainWindow();
            var startupAction = startupAction(mainFrame, args);
            var directoryNotCreated = Prefs.directoryNotCreated();

            if (directoryNotCreated != null) {
                errors.report(new StartupError.Warning(
                    Strings.ALERT_TITLE_INITIALIZATION_ERROR,
                    LocalizedMessage.of(
                        Strings.ERROR_PREFERENCES_DIRECTORY_CREATE,
                        directoryNotCreated.toString()
                    )
                ));
            }

            var gate = new Thread(
                () -> runStartupGate(splashShownAt, midiReadyLatch, () -> reveal(mainFrame, startupAction)),
                "startup-gate"
            );
            gate.setDaemon(true);
            gate.start();
        } catch (Exception e) {
            LOG.error(FAILURE_MESSAGE, e);
            errors.report(new StartupError.Fatal(FAILURE_MESSAGE));
            SwingUtilities.invokeLater(errors::reveal);
        }
    }

    private static Runnable startupAction(MainFrame mainFrame, String[] args) {
        if (args.length == 0) {
            return mainFrame::performStartupAction;
        }

        var namedFiles = Arrays.stream(args).map(File::new).toList();
        return () -> mainFrame.openNamedFiles(namedFiles);
    }

    private void showError(StartupError error) {
        splashWindow.closeSplash();

        switch (error) {
            case StartupError.Fatal(var userMessage) ->
                throw RuntimeError.exit(FATAL_LOG_MESSAGE, userMessage);
            case StartupError.Warning(var titleKey, var message) ->
                OptionDialogs.showWarningMessage(null, titleKey, message);
        }
    }

    /**
     * Runs on the {@code "startup-gate"} thread. The splash never flashes by, and a broken MIDI
     * device never stops the window from appearing.
     */
    private static void runStartupGate(Instant splashShownAt, CountDownLatch midiReadyLatch, Runnable reveal) {
        try {
            Thread.sleep(remaining(MIN_SPLASH_DURATION, splashShownAt));
        } catch (InterruptedException ignored) {}

        var midiWait = remaining(MIDI_INIT_TIMEOUT, splashShownAt);

        try {
            midiReadyLatch.await(midiWait.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) {}

        SwingUtilities.invokeLater(reveal);
    }

    private void reveal(MainFrame mainFrame, Runnable startupAction) {
        errors.reveal();

        splashWindow.closeSplash();
        mainFrame.showWindow();
        preWarmDialogPeer(mainFrame);
        LOG.info("Application UI ready");

        startupAction.run();
    }

    /** Without this, the first dialog that the user opens is slow. */
    private static void preWarmDialogPeer(MainFrame mainFrame) {
        SwingUtilities.invokeLater(() -> {
            try {
                var dummy = createPreWarmDialog(mainFrame);

                SwingUtilities.invokeLater(dummy::dispose);
            } catch (Exception e) {
                // Never let pre-warming break startup
                LOG.warn("Could not pre-warm the dialog peer", e);
            }
        });
    }

    private static JDialog createPreWarmDialog(MainFrame mainFrame) {
        var dummy = new JDialog(mainFrame, "Pre-warm", false);
        dummy.setResizable(false);

        // Critical order: set location *and* make sure it's offscreen before any realization
        dummy.setLocation(OFFSCREEN_COORDINATE_VIEW_PX, OFFSCREEN_COORDINATE_VIEW_PX);

        // Optional but helps on some platforms: pack first (forces some peer init without showing)
        dummy.pack();

        dummy.setVisible(true);
        return dummy;
    }

    private static Duration remaining(Duration limit, Instant start) {
        var left = limit.minus(Duration.between(start, Instant.now()));

        if (left.isNegative()) {
            return Duration.ZERO;
        }

        // Instant.now() is the wall clock, which can step back and leave more than the limit.
        return left.compareTo(limit) > 0 ? limit : left;
    }
}
