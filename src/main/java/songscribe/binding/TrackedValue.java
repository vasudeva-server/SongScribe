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

import org.jspecify.annotations.Nullable;

/**
 * An {@link ObservableValue} with observers of its own, whose every read is visible to
 * {@link Bindings#computed}.
 */
abstract sealed class TrackedValue<T extends @Nullable Object> implements ObservableValue<T>
    permits Computed, ObservableView, ValueProperty {

    private final Observers observers = new Observers();

    @Override
    public final T get() {
        DependencyTracker.track(this);

        return read();
    }

    /** Only {@link #get} may call this: a read made any other way is invisible to {@link Bindings#computed}. */
    abstract T read();

    @Override
    public final Subscription observe(Runnable onNotify) {
        return observers.add(onNotify);
    }

    void notifyObservers() {
        observers.notifyObservers();
    }
}
