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
 * macOS is implemented; elsewhere {@link #shade()} is always {@link Shade#LIGHT}.
 * <p>
 * {@link #startWatching} and {@link #stopWatching} can each be called whether or not a watch
 * runs. A change that the watch finds as it stops can still be reported after
 * {@link #stopWatching} returns.
 */
final class SystemShadeDetector {

    private static final Duration SHADE_POLL_INTERVAL = Duration.ofSeconds(2);
    private static final String POLL_THREAD_NAME = "system-shade-detector";

    private final Runnable onChange;

    private volatile @Nullable Thread pollThread;
    private volatile Shade lastShade = Shade.LIGHT;

    /**
     * @param onChange runs on the polling thread, so it must marshal to the EDT itself if it
     *                 touches Swing. It must not throw: a throw ends the watch.
     */
    SystemShadeDetector(Runnable onChange) {
        this.onChange = onChange;
    }

    /** Safe to call from any thread. */
    Shade shade() {
        return SystemInfo.isMacOS ? MacSystemShade.read() : Shade.LIGHT;
    }

    /**
     * A watch that this call starts never reports a change made before the call, so read
     * {@link #shade()} after it, not before.
     */
    synchronized void startWatching() {
        if (!SystemInfo.isMacOS || pollThread != null) {
            return;
        }

        lastShade = shade();

        var thread = new Thread(this::pollLoop, POLL_THREAD_NAME);
        thread.setDaemon(true);
        pollThread = thread;
        thread.start();
    }

    synchronized void stopWatching() {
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

            var shade = shade();

            if (shade != lastShade) {
                lastShade = shade;
                onChange.run();
            }
        }
    }
}
