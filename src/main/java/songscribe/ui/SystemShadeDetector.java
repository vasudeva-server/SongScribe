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
package songscribe.ui;

import java.time.Duration;

import com.formdev.flatlaf.util.SystemInfo;
import org.jspecify.annotations.Nullable;

import songscribe.lookandfeel.Shade;
import songscribe.ui.platform.mac.MacSystemShade;

/**
 * Detects the shade that the operating system uses, and tells its owner when it changes. Only
 * macOS is implemented; elsewhere {@link #watch} always returns {@link Shade#LIGHT}.
 * <p>
 * Safe to call from any thread. A change that a watch finds as it stops can still be reported
 * after {@link #stopWatching} returns, or after the {@link #watch} that replaces it.
 */
final class SystemShadeDetector {

    private static final Duration SHADE_POLL_INTERVAL = Duration.ofSeconds(2);
    private static final String POLL_THREAD_NAME = "system-shade-detector";

    private final Runnable onChange;

    private @Nullable Thread pollThread;

    /**
     * @param onChange runs on the polling thread, so it must marshal to the EDT itself if it
     *                 touches Swing. It must not throw: a throw ends the watch.
     */
    SystemShadeDetector(Runnable onChange) {
        this.onChange = onChange;
    }

    /**
     * Can be called whether or not a watch runs; a call replaces the watch of an earlier one.
     * Each change of the system's shade after the returned reading is reported to
     * {@code onChange}, after a delay, until {@link #stopWatching} or the next call of this
     * method, whose result then holds the change. A change that reverts within the delay is not
     * reported.
     *
     * @return the shade that the system has now
     */
    synchronized Shade watch() {
        if (!SystemInfo.isMacOS) {
            return Shade.LIGHT;
        }

        var shade = MacSystemShade.read();

        // A thread that already runs compares against an older reading than the one returned here,
        // so a change back to that older shade would never be reported. Do not reuse it.
        stopWatching();

        var thread = new Thread(() -> pollLoop(shade), POLL_THREAD_NAME);
        thread.setDaemon(true);
        pollThread = thread;
        thread.start();

        return shade;
    }

    /** Can be called whether or not a watch runs. */
    synchronized void stopWatching() {
        var thread = pollThread;

        if (thread != null) {
            thread.interrupt();
            pollThread = null;
        }
    }

    private void pollLoop(Shade startingShade) {
        var lastShade = startingShade;

        while (!Thread.currentThread().isInterrupted()) {
            try {
                //noinspection BusyWait
                Thread.sleep(SHADE_POLL_INTERVAL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }

            var shade = MacSystemShade.read();

            if (shade != lastShade) {
                lastShade = shade;
                onChange.run();
            }
        }
    }
}
