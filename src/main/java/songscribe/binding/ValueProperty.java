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

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** A {@link Property} that holds its value itself, for state with no control behind it. */
public final class ValueProperty<T extends @Nullable Object> extends TrackedValue<T> implements Property<T> {

    private T value;

    public ValueProperty(T initial) {
        value = initial;
    }

    @Override
    T read() {
        return value;
    }

    /**
     * Notifies only when {@code newValue} differs from the held value by {@link Objects#equals},
     * so writing the held value again is silent.
     */
    @Override
    public void set(T newValue) {
        if (Objects.equals(value, newValue)) {
            return;
        }

        value = newValue;
        notifyObservers();
    }
}
