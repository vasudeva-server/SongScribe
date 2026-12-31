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

import java.util.function.Supplier;
import javax.swing.SwingUtilities;

import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;

/** The last page status that was read, which is read again some time after a request. */
final class PageStatusTracker {

    private final Supplier<PageStatus> reader;

    private final ValueProperty<PageStatus> status = new ValueProperty<>(new PageStatus(0, 1));

    private boolean readPending = false;

    PageStatusTracker(Supplier<PageStatus> reader) {
        this.reader = reader;
    }

    ObservableValue<PageStatus> status() {
        return status;
    }

    /**
     * Never notifies during this call, so a layout can make it: a {@code revalidate} by an observer
     * is lost while the component is in a validation, and a zoom restores the scroll position only
     * after it validates.
     */
    void requestRead() {
        if (readPending) {
            return;
        }

        readPending = true;
        SwingUtilities.invokeLater(() -> {
            readPending = false;
            status.set(reader.get());
        });
    }
}
