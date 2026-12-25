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
package songscribe;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.SystemInfo;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

import songscribe.error.RuntimeError;
import songscribe.io.musicxml.MusicXmlReader;
import songscribe.io.musicxml.MusicXmlWriter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.util.UIUtils;

public final class SongScribe {

    private SongScribe() {}

    /** Null if the platform's log directory could not be created. */
    private static @Nullable String resolveLogDir() {
        var userHome = System.getProperty("user.home");
        String dir;

        if (SystemInfo.isMacOS) {
            dir = userHome + "/Library/Logs/SongScribe";
        } else if (SystemInfo.isWindows) {
            var appData = System.getenv("APPDATA");
            dir = (appData != null ? appData : userHome) + "/SongScribe/Logs";
        } else {
            dir = userHome + "/.songscribe/logs";
        }

        var logDir = new File(dir);

        if (!logDir.exists() && !logDir.mkdirs()) {
            System.out.println("Warning: could not create log directory: " + dir);
            return null;
        }

        return dir;
    }

    private static void configureLogging() {
        if (System.getenv("CONSOLE_LOG") != null) {
            var consoleLogUrl = SongScribe.class.getResource("/logback-console.xml");

            if (consoleLogUrl != null) {
                System.setProperty("logback.configurationFile", consoleLogUrl.toString());
            }
        } else {
            var logDir = resolveLogDir();

            if (logDir != null) {
                System.setProperty("songscribe.log.dir", logDir);
            }

            // If logDir is null, songscribe.log.dir stays unset → FILE appender
            // fails to initialize → only CONSOLE appender activates.
        }

        var logLevel = System.getenv("LOG_LEVEL");

        if (logLevel != null) {
            System.setProperty("songscribe.log.level", logLevel.toUpperCase());
        }
    }

    private static void truncateLogIfRequested() {
        if (System.getenv("TRUNCATE_LOG") == null) {
            return;
        }

        // Delete the log file before Logback initializes so it starts fresh.
        // songscribe.log.dir is set by configureLogging() — if unset, logging
        // goes to the console and there is nothing to delete.
        var logDir = System.getProperty("songscribe.log.dir");

        if (logDir == null) {
            return;
        }

        try {
            Files.deleteIfExists(Path.of(logDir, "songscribe.log"));
        } catch (IOException e) {
            System.err.println("Failed to delete log file: " + e.getMessage());
        }
    }

    public static void logBanner(String appName) {
        var log = LoggerFactory.getLogger(SongScribe.class);
        var border = "*".repeat(40);
        log.info(border);
        log.info("* {} {}", appName, Version.PUBLIC_VERSION);
        log.info(border);
        log.info("Log level: {}", System.getProperty("songscribe.log.level", "INFO"));
    }

    /**
     * A failure here is not fatal: the save and open paths report their own failures. The catch
     * is {@link Throwable} because a one-time setup fails as an {@link ExceptionInInitializerError}.
     */
    private static void warmMusicXml() {
        var warmUp = new Thread(() -> {
            // The reader goes first: the most recent document can reopen at launch, on the event
            // dispatch thread, and that open compiles the schema itself if it starts before this.
            runWarmUp(MusicXmlReader::warmUp, "MusicXML reader");
            runWarmUp(MusicXmlWriter::warmUp, "MusicXML writer");
        }, "musicxml-warmup");

        warmUp.setDaemon(true);
        warmUp.start();
    }

    private static void runWarmUp(Runnable warmUp, String subject) {
        try {
            warmUp.run();
        } catch (Throwable e) {
            LoggerFactory.getLogger(SongScribe.class).warn("{} warm-up failed", subject, e);
        }
    }

    static void main(String[] args) {
        configureLogging();

        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            // If the fatal-error alert is already showing, let the EDT continue
            // processing so the dialog remains interactive.
            if (throwable instanceof RuntimeError.ExitInProgressError) {
                return;
            }

            Runnable handler = () -> {
                try {
                    throw RuntimeError.exit("Uncaught exception in thread: " + thread.getName(), throwable);
                } catch (RuntimeError.ExitInProgressError ignored) {
                    // Exit is already in progress; swallow so the error never escapes
                    // into the AWT nested event loop and kills the in-progress dialog.
                }
            };

            if (SwingUtilities.isEventDispatchThread()) {
                handler.run();
            } else {
                SwingUtilities.invokeLater(handler);
            }
        });

        // macOS system properties must be set on the main thread before
        // AWT/Swing is initialized — setting them later has no effect.
        if (SystemInfo.isMacOS) {
            System.setProperty("apple.laf.useScreenMenuBar", "true");
            System.setProperty("apple.awt.application.appearance", "system");
        }

        // Enable anti-aliasing for fonts. Like the macOS properties above, these are
        // read during AWT/Swing initialization, so they must be set on the main thread
        // before the toolkit starts. The macOS toolkit does not read
        // awt.useSystemAAFontSettings; UIUtils.initMinimalTheme sets the hint there.
        System.setProperty("swing.aatext", "true");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("apple.awt.textantialiasing", "true");

        // Allow Swing components to handle a property change with a null property name,
        // which indicates more than one property has changed.
        System.setProperty("swing.actions.reconfigureOnNull", "true");

        truncateLogIfRequested();
        logBanner("SongScribe");

        warmMusicXml();

        // The UI bootstraps on the EDT so the splash can appear immediately.
        SwingUtilities.invokeLater(() -> MainFrame.main(args));
    }

    /**
     * Requires {@link UIUtils#initMinimalTheme} to have run. Call it once per process: each call
     * constructs a {@code PreviewElementManager}, which registers for the life of the process and
     * cannot be removed, so a second call makes every preview update run twice.
     */
    public static MainFrame buildMainWindow() {
        UIUtils.installEagerFonts();

        var mainFrame = MainFrame.getInstance();

        // A process listener is kept by the bus, so nothing here needs to keep it.
        new PreviewElementManager(mainFrame.getScoreView());

        return mainFrame;
    }
}
