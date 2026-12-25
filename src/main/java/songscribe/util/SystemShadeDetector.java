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
package songscribe.util;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.regex.Pattern;

import com.formdev.flatlaf.util.SystemInfo;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.lookandfeel.Shade;
import songscribe.ui.platform.mac.ObjC;

/**
 * Detects the shade that the operating system uses, and notifies registered listeners when it
 * changes. Only macOS is implemented; elsewhere {@link #shade()} is always {@link Shade#LIGHT}.
 */
public final class SystemShadeDetector {

    private static final Logger LOG = LoggerFactory.getLogger(SystemShadeDetector.class);

    private static final String APPLE_INTERFACE_STYLE_KEY = "AppleInterfaceStyle";
    private static final Pattern DARK_PATTERN = Pattern.compile("dark", Pattern.CASE_INSENSITIVE);
    private static final Duration SHADE_POLL_INTERVAL = Duration.ofSeconds(2);
    private static final String POLL_THREAD_NAME = "system-shade-detector";

    private static final SystemShadeDetector INSTANCE = new SystemShadeDetector();

    private final Set<Runnable> listeners = new CopyOnWriteArraySet<>();

    private volatile @Nullable Thread pollThread;
    private volatile Shade lastShade = Shade.LIGHT;

    private SystemShadeDetector() {
    }

    /**
     * Safe to call from any thread. When the system cannot be read, this is the last shade that
     * the poll read, or {@link Shade#LIGHT} before the first one.
     */
    public static Shade shade() {
        return INSTANCE.readShade();
    }

    /**
     * The listener runs on the polling thread; it must marshal to the EDT itself if it touches
     * Swing. It calls {@link #shade()} for the present shade.
     */
    public static void registerListener(Runnable listener) {
        INSTANCE.addListener(listener);
    }

    public static void removeListener(Runnable listener) {
        INSTANCE.dropListener(listener);
    }

    private synchronized void addListener(Runnable listener) {
        listeners.add(listener);

        if (pollThread == null) {
            startPolling();
        }
    }

    private synchronized void dropListener(Runnable listener) {
        listeners.remove(listener);

        if (listeners.isEmpty()) {
            stopPolling();
        }
    }

    private void startPolling() {
        lastShade = readShade();

        var thread = new Thread(this::pollLoop, POLL_THREAD_NAME);
        thread.setDaemon(true);
        pollThread = thread;
        thread.start();
    }

    private void stopPolling() {
        var thread = pollThread;

        if (thread != null) {
            thread.interrupt();
            pollThread = null;
        }
    }

    private void pollLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                //noinspection BusyWait
                Thread.sleep(SHADE_POLL_INTERVAL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }

            var shade = readShade();

            if (shade != lastShade) {
                lastShade = shade;
                notifyListeners();
            }
        }
    }

    private void notifyListeners() {
        for (var listener : listeners) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                LOG.warn("System shade listener failed", e);
            }
        }
    }

    private Shade readShade() {
        if (!SystemInfo.isMacOS) {
            return Shade.LIGHT;
        }

        try {
            return readMacInterfaceStyle();
        } catch (RuntimeException e) {
            LOG.warn("System shade detection failed, keeping the last known shade", e);

            // Only the poll writes lastShade: a write here would hide the change from the poll.
            return lastShade;
        }
    }

    private Shade readMacInterfaceStyle() {
        return ObjC.withAutoreleasePool(() -> {
            var userDefaults = ObjC.msgSend(ObjC.objcClass("NSUserDefaults"), ObjC.selector("standardUserDefaults"));
            var key = ObjC.javaToNsString(APPLE_INTERFACE_STYLE_KEY);
            var value = ObjC.msgSend(userDefaults, ObjC.selector("objectForKey:"), key);
            var style = ObjC.nsStringToJava(value);
            return style != null && DARK_PATTERN.matcher(style).find() ? Shade.DARK : Shade.LIGHT;
        });
    }
}
