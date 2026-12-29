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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/**
 * Holds each startup error until the main window can appear, and shows it then. An error that is
 * reported later is shown at once. Each error is shown exactly once, unless a fatal error is shown
 * before it, because that ends the process.
 */
final class StartupErrorQueue {

    private final Consumer<? super StartupError> showError;
    private final List<StartupError> heldErrors = new ArrayList<>();
    private boolean revealed = false;

    StartupErrorQueue(Consumer<? super StartupError> showError) {
        this.showError = showError;
    }

    /** Can be called on any thread. */
    void report(StartupError error) {
        SwingUtilities.invokeLater(() -> holdOrShow(error));
    }

    /**
     * Call it once, on the event thread. A held fatal error is shown before any held warning.
     */
    void reveal() {
        // An alert runs the event loop while it is open, so a report can arrive during the loop
        // below. Set the flag and remove each error before the error is shown.
        revealed = true;
        heldErrors.sort(Comparator.comparing(error -> error instanceof StartupError.Warning));

        while (!heldErrors.isEmpty()) {
            showError.accept(heldErrors.removeFirst());
        }
    }

    private void holdOrShow(StartupError error) {
        if (revealed) {
            showError.accept(error);
        } else {
            heldErrors.add(error);
        }
    }
}
