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

package songscribe.binding;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * An {@link ObservableValue} that views storage owned by something else, never a second copy of
 * it. {@link ViewProperty} is the view that can also write the storage.
 *
 * <p>Whoever constructs a view calls {@link #notifyObservers} at each change of the storage, and
 * releases whatever registration does that. Storage that outlives the bindings made on it has one
 * view that lives as long as the storage, not one for each {@link Bindings}.
 */
public sealed class ObservableView<T extends @Nullable Object> extends TrackedValue<T> permits ViewProperty {

    private final Supplier<T> reader;

    public ObservableView(Supplier<T> reader) {
        this.reader = reader;
    }

    @Override
    final T read() {
        return reader.get();
    }

    @Override
    public final void notifyObservers() {
        super.notifyObservers();
    }
}
