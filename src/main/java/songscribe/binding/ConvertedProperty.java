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

/** A {@link ViewProperty} of type {@code A} seen as a property of type {@code B}. */
final class ConvertedProperty<A extends @Nullable Object, B extends @Nullable Object> extends TrackedValue<B>
    implements StoredProperty<B> {

    private final ViewProperty<A> stored;
    private final Transform<A, B> transform;

    ConvertedProperty(ViewProperty<A> stored, Transform<A, B> transform) {
        super(stored);
        this.stored = stored;
        this.transform = transform;
    }

    @Override
    B read() {
        return transform.forward().apply(stored.read());
    }

    @Override
    public void set(B value) {
        stored.set(transform.backward().apply(value));
    }
}
