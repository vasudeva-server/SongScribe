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

package songscribe.prefs;

import songscribe.binding.StoredProperty;

/**
 * The user's preferences: the store, the file behind it, and the observable views of it.
 *
 * <p>A {@code put} or {@code reset} of one key notifies the views of that key and no other. The
 * observers of one key run in the order in which they registered. A view needs no release.
 *
 * <p>Reading and writing are EDT-only: every {@code put} and {@code reset} notifies the views,
 * {@code songscribe.binding} is unsynchronized, and so is the store.
 *
 * <p>A stored value that its key cannot read, such as text for a number, reads as the default.
 */
public final class Prefs {

    private static final PrefsStore INSTANCE = new PrefsStore(PrefsLocation.resolve());

    private Prefs() {}

    public static <T> T get(PrefsKey<T> key) {
        return INSTANCE.get(key);
    }

    public static <T> T getDefault(PrefsKey<T> key) {
        return INSTANCE.getDefault(key);
    }

    public static <T> StoredProperty<T> property(PrefsKey<T> key) {
        return INSTANCE.property(key);
    }

    public static <T> void put(PrefsKey<T> key, T value) {
        INSTANCE.put(key, value);
    }

    public static void reset(PrefsKey<?> key) {
        INSTANCE.reset(key);
    }
}
