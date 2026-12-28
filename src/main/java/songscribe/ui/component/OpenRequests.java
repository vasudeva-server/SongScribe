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

package songscribe.ui.component;

import java.awt.AWTEvent;
import java.awt.Dialog;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

/**
 * The files that the system asked the app to open and that wait, because a modal window or a native
 * file dialog is up, or because the main window has not appeared yet. A song that opened under a
 * window would replace the song that the window was opened for. Use it on the EDT only.
 */
final class OpenRequests {

    private final Consumer<? super List<File>> openFiles;
    private final Queue<List<File>> waitingRequests = new ArrayDeque<>();
    private boolean started = false;
    private int runningChoosers = 0;

    /** @param openFiles receives the files of one request */
    OpenRequests(Consumer<? super List<File>> openFiles) {
        this.openFiles = openFiles;

        // Never removed: the main window lives for the process.
        // AWT posts WINDOW_CLOSED when a window is disposed, so the event arrives after the code
        // that opened a modal window has returned. A handler that runs during the close would open
        // the song before that code has finished with the old one.
        Toolkit.getDefaultToolkit().addAWTEventListener(
            event -> {
                if (event.getID() == WindowEvent.WINDOW_CLOSED) {
                    openWaiting();
                }
            },
            AWTEvent.WINDOW_EVENT_MASK
        );
    }

    /**
     * Call it once, when the main window has appeared. The requests that wait open in a later event.
     */
    void start() {
        started = true;
        SwingUtilities.invokeLater(this::openWaiting);
    }

    /** @param files must not be empty */
    void add(List<File> files) {
        waitingRequests.add(files);
        openWaiting();
    }

    boolean isWaiting() {
        return !waitingRequests.isEmpty();
    }

    /**
     * The requests wait while {@code chooser} runs. Show a native file dialog only through
     * {@link songscribe.ui.dialog.PlatformFileDialog}: it is no AWT window, so nothing else shows
     * that it is up.
     */
    <T extends @Nullable Object> T holdWhile(Supplier<T> chooser) {
        runningChoosers++;

        try {
            return chooser.get();
        } finally {
            runningChoosers--;
            SwingUtilities.invokeLater(this::openWaiting);
        }
    }

    private void openWaiting() {
        while (isWaiting() && !isBlocked()) {
            // An alert runs the event loop while it is open, so this method can be called again
            // before the request has opened.
            openFiles.accept(waitingRequests.remove());
        }
    }

    private boolean isBlocked() {
        return !started || runningChoosers > 0 || isModalWindowShowing();
    }

    private static boolean isModalWindowShowing() {
        return Arrays.stream(Window.getWindows())
            .anyMatch(window -> window instanceof Dialog dialog && dialog.isModal() && dialog.isShowing());
    }
}
