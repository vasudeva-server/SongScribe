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

import java.awt.RenderingHints;
import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.extras.FlatInspector;
import com.formdev.flatlaf.extras.FlatUIDefaultsInspector;
import com.formdev.flatlaf.util.SystemInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.error.RuntimeError;
import songscribe.error.UserMessage;
import songscribe.font.LocalFonts;
import songscribe.font.SourceSans3Font;
import songscribe.message.MessageCenter;
import songscribe.prefs.Prefs;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.ui.AppearanceManager;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.component.score.EntryGesture;
import songscribe.ui.component.score.PreviewFollower;
import songscribe.ui.playback.MidiController;
import songscribe.util.LogUtils;

/** The launch of the application, from the splash to the first startup action. */
public final class Startup {

    private static final Logger LOG = LoggerFactory.getLogger(Startup.class);

    private static final Duration MIN_SPLASH_DURATION = Duration.ofSeconds(2);
    private static final Duration MIDI_INIT_TIMEOUT = Duration.ofSeconds(5);

    /** Far enough off every screen that the pre-warm dialog is never seen. */
    private static final int OFFSCREEN_COORDINATE_VIEW_PX = -10000;

    private static final String FATAL_LOG_MESSAGE = "Fatal startup error";
    private static final UserMessage FAILURE_MESSAGE = new UserMessage("Application startup failed");

    private final SplashWindow splashWindow = new SplashWindow();
    private final StartupErrorQueue errors = new StartupErrorQueue(this::showError);

    private Startup() {}

    /**
     * Call once per process, on the event thread.
     *
     * @param namedFiles the files that the command line names; with none, the preference of the
     *     user decides what opens
     */
    public static void run(List<File> namedFiles, MessageCenter messageCenter) {
        Theme theme;
        Startup startup;

        try {
            // Initialize the minimal theme (Regular font face + preferred family)
            // before creating the splash so it renders in Source Sans, not a fallback.
            theme = initMinimalTheme();
            startup = new Startup();
        } catch (Exception e) {
            throw RuntimeError.exit(FATAL_LOG_MESSAGE, e, FAILURE_MESSAGE);
        }

        startup.launch(theme, namedFiles, messageCenter);
    }

    public static Theme initMinimalTheme() {
        // Every component measures its text under the antialiasing hint it gets from the UI
        // defaults. On macOS the toolkit suggests LCD, which FlatLaf passes on, but macOS paints
        // grayscale text, whose glyph widths differ: text measured under LCD paints wider than
        // its component and covers the right padding. A developer default outranks the hint
        // of every look and feel, so it holds across theme changes.
        if (SystemInfo.isMacOS) {
            UIManager.put(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        }

        SourceSans3Font.installRegular();

        FlatLaf.setPreferredFontFamily(SourceSans3Font.FAMILY);

        AppearanceManager.init();

        if (LogUtils.isDebugRun()) {
            FlatUIDefaultsInspector.install("ctrl shift alt Y");
            FlatInspector.install("ctrl shift alt X");
        }

        return new Theme();
    }

    /** Call it once per process, because of {@link PreviewFollower}. */
    // The theme parameter is never read: it is the proof that the theme was initialized.
    @SuppressWarnings("unused")
    public static MainFrame buildMainWindow(Theme theme, MessageCenter messageCenter) {
        installEagerFonts();

        var mainFrame = new MainFrame(messageCenter);

        // A process listener is kept by the bus, so nothing here needs to keep it.
        new PreviewFollower(mainFrame.getScoreView(), messageCenter);
        EntryGesture.install();

        return mainFrame;
    }

    private static void installEagerFonts() {
        SourceSans3Font.installRemaining();
        LocalFonts.install("TiroBangla-Regular.ttf");
    }

    private void launch(Theme theme, List<File> namedFiles, MessageCenter messageCenter) {
        try {
            splashWindow.showSplash();
            var splashShownNanos = System.nanoTime();

            // Start MIDI init on a daemon thread so it runs in parallel with font
            // installation and window construction.
            var midiReadyLatch = MidiController.openMidiAsync(messageCenter, errors::report);

            RecentDocumentsManager.forgetMissingFiles();

            // Build the main window while MIDI initializes in the background, but do NOT
            // show it — reveal() will show it after the gate fires on the EDT.
            var mainFrame = buildMainWindow(theme, messageCenter);
            var startupAction = startupAction(mainFrame, namedFiles);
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
                () -> runStartupGate(splashShownNanos, midiReadyLatch, () -> reveal(mainFrame, startupAction)),
                "startup-gate"
            );
            gate.setDaemon(true);
            gate.start();
        } catch (Exception e) {
            LOG.error(FAILURE_MESSAGE.text(), e);
            errors.report(new StartupError.Fatal(FAILURE_MESSAGE));
            SwingUtilities.invokeLater(errors::reveal);
        }
    }

    private static Runnable startupAction(MainFrame mainFrame, List<File> namedFiles) {
        if (namedFiles.isEmpty()) {
            return mainFrame::performStartupAction;
        }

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
    private static void runStartupGate(long splashShownNanos, CountDownLatch midiReadyLatch, Runnable reveal) {
        try {
            Thread.sleep(remaining(MIN_SPLASH_DURATION, splashShownNanos));
        } catch (InterruptedException ignored) {}

        var midiWait = remaining(MIDI_INIT_TIMEOUT, splashShownNanos);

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

    private static Duration remaining(Duration limit, long startNanos) {
        return limit.minusNanos(System.nanoTime() - startNanos);
    }

    /** That the minimal theme is initialized. */
    public static final class Theme {

        private Theme() {}
    }
}
