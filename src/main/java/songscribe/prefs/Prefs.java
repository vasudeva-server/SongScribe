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

import java.nio.file.Path;

import org.jspecify.annotations.Nullable;

import songscribe.binding.StoredProperty;

/**
 * The {@link PrefsStore} of the user's own files, for the whole process.
 *
 * <p>Reading and writing are allowed on the event thread only.
 */
public final class Prefs {

    private static final PrefsStore INSTANCE = new PrefsStore(PrefsLocation.resolve());

    private Prefs() {}

    public static <T> T get(PrefsKey<T> key) {
        return INSTANCE.get(key);
    }

    public static <T> T getDefault(PrefsKey<T> key) {
        return key.defaultValue();
    }

    public static <T> StoredProperty<T> property(PrefsKey<T> key) {
        return INSTANCE.property(key);
    }

    public static <T> void put(PrefsKey<T> key, T value) {
        INSTANCE.put(key, value);
    }

    /**
     * @return the folder of the preferences file when it could not be created, so that no
     *         preference is kept after the app quits; {@code null} when the folder exists
     */
    public static @Nullable Path directoryNotCreated() {
        return INSTANCE.directoryNotCreated();
    }
}
