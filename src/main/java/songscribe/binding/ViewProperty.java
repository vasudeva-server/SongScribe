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

import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/** An {@link ObservableView} that also writes the storage it views. */
public final class ViewProperty<T extends @Nullable Object> extends ObservableView<T> implements Property<T> {

    public enum WriteNotification {
        /** The storage reports a write on its own, so the property notifying too would notify twice. */
        FROM_SOURCE,

        /** The storage reports nothing, so the write is the notification. */
        FROM_WRITE
    }

    private final Consumer<T> writer;
    private final WriteNotification writeNotification;

    public ViewProperty(Supplier<T> reader, Consumer<T> writer, WriteNotification writeNotification) {
        super(reader);
        this.writer = writer;
        this.writeNotification = writeNotification;
    }

    @Override
    public void set(T value) {
        writer.accept(value);

        if (writeNotification == WriteNotification.FROM_WRITE) {
            notifyObservers();
        }
    }

    /**
     * Call this only on a view of storage that outlives the bindings made on it, as
     * {@link StoredProperty} states.
     *
     * <p>A notification of this view is a notification of the result, and the reverse. Any number
     * of results can be made, and none needs a release.
     */
    public <S extends @Nullable Object> StoredProperty<S> converted(Transform<T, S> transform) {
        return new ConvertedProperty<>(this, transform);
    }
}
