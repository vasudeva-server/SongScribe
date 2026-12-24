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

/**
 * An {@link ObservableView} that also writes the storage it views. The promises of
 * {@link ObservableView} apply unchanged.
 */
public final class ViewProperty<T extends @Nullable Object> extends ObservableView<T> implements Property<T> {

    public enum WriteNotification {
        /** The storage reports a write on its own, so notifying here too would notify twice. */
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
     * Shares the observers of this view, so any number can be made and none needs a release.
     *
     * <p>For storage that keeps a value in another type than its callers want. A binding between
     * two properties converts with
     * {@link Bindings#bindBidirectional(Property, Property, Transform)} instead.
     */
    public <S extends @Nullable Object> Property<S> converted(Transform<T, S> transform) {
        return new Converted<>(this, transform);
    }

    private record Converted<T extends @Nullable Object, S extends @Nullable Object>(
        ViewProperty<T> stored,
        Transform<T, S> transform
    ) implements Property<S> {

        @Override
        public S get() {
            return transform.forward().apply(stored.get());
        }

        @Override
        public void set(S value) {
            stored.set(transform.backward().apply(value));
        }

        @Override
        public Subscription observe(Runnable onNotify) {
            return stored.observe(onNotify);
        }
    }
}
