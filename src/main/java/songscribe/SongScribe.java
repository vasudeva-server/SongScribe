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
import java.util.Arrays;
import java.util.Locale;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.SystemInfo;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

import songscribe.io.musicxml.MusicXmlReader;
import songscribe.io.musicxml.MusicXmlWriter;
import songscribe.message.MessageCenter;
import songscribe.ui.FatalErrorAlert;
import songscribe.ui.OptionDialogs;
import songscribe.ui.component.Startup;
import songscribe.util.AppDirectories;

/** The entry point of the application. */
public final class SongScribe {

    private static final String LOG_DIR_PROPERTY = "songscribe.log.dir";
    private static final String LOG_FILE_PROPERTY = "songscribe.log.file";
    private static final String LOG_FILE_NAME = "songscribe.log";
    private static final String LOG_LEVEL_PROPERTY = "songscribe.log.level";
    private static final int BANNER_WIDTH = 40;

    private SongScribe() {}

    /** Null if the platform's log directory could not be created. */
    private static @Nullable Path resolveLogDir() {
        var logDir = AppDirectories.logFolder();

        try {
            Files.createDirectories(logDir);
        } catch (IOException e) {
            System.out.println("Warning: could not create log directory: " + logDir);
            return null;
        }

        return logDir;
    }

    /** Must run before anything starts a logger, because Logback reads these settings once. */
    private static void configureLogging() {
        var logDir = System.getenv("CONSOLE_LOG") == null ? resolveLogDir() : null;

        if (logDir == null) {
            System.setProperty("logback.configurationFile", "logback-console.xml");
        } else {
            var logFile = logDir.resolve(LOG_FILE_NAME);
            System.setProperty(LOG_DIR_PROPERTY, logDir.toString());
            System.setProperty(LOG_FILE_PROPERTY, logFile.toString());
            truncateLogIfRequested(logFile);
        }

        var logLevel = System.getenv("LOG_LEVEL");

        if (logLevel != null) {
            System.setProperty(LOG_LEVEL_PROPERTY, logLevel.toUpperCase(Locale.ROOT));
        }
    }

    private static void truncateLogIfRequested(Path logFile) {
        if (System.getenv("TRUNCATE_LOG") == null) {
            return;
        }

        try {
            Files.deleteIfExists(logFile);
        } catch (IOException e) {
            System.err.println("Failed to delete log file: " + e.getMessage());
        }
    }

    private static void logBanner() {
        var log = LoggerFactory.getLogger(SongScribe.class);
        var border = "*".repeat(BANNER_WIDTH);
        log.info(border);
        log.info("* SongScribe {}", Version.PUBLIC_VERSION);
        log.info(border);
        log.info("Log level: {}", System.getProperty(LOG_LEVEL_PROPERTY, "INFO"));
    }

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
            // A one-time setup fails as an ExceptionInInitializerError. It is not fatal: the save
            // and open paths report their own failures.
            LoggerFactory.getLogger(SongScribe.class).warn("{} warm-up failed", subject, e);
        }
    }

    static void main(String[] args) {
        configureLogging();
        OptionDialogs.enableDialogs();
        FatalErrorAlert.install();

        // macOS system properties must be set on the main thread before
        // AWT/Swing is initialized — setting them later has no effect.
        if (SystemInfo.isMacOS) {
            System.setProperty("apple.laf.useScreenMenuBar", "true");
            System.setProperty("apple.awt.application.appearance", "system");
        }

        // Enable anti-aliasing for fonts. Like the macOS properties above, these are
        // read during AWT/Swing initialization, so they must be set on the main thread
        // before the toolkit starts. The macOS toolkit does not read
        // awt.useSystemAAFontSettings; Startup.initMinimalTheme sets the hint there.
        System.setProperty("swing.aatext", "true");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("apple.awt.textantialiasing", "true");

        // Allow Swing components to handle a property change with a null property name,
        // which indicates more than one property has changed.
        System.setProperty("swing.actions.reconfigureOnNull", "true");

        logBanner();

        warmMusicXml();

        var namedFiles = Arrays.stream(args).map(File::new).toList();
        var messageCenter = new MessageCenter();
        // The UI bootstraps on the EDT so the splash can appear immediately.
        SwingUtilities.invokeLater(() -> Startup.run(namedFiles, messageCenter));
    }
}
