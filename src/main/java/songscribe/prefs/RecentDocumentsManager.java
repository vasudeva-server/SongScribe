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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import songscribe.binding.ObservableValue;
import songscribe.binding.StoredProperty;

/**
 * The documents that the user used last, newest first. They are kept from one run to the next.
 *
 * <p>EDT-only, as {@link Prefs} is.
 */
public final class RecentDocumentsManager {

    /** The largest number of documents that the list of recent documents holds. */
    public static final int MAX_SIZE = 10;

    private static final StoredProperty<List<Path>> RECENT_FILES = Prefs.property(PrefsKey.RECENT_FILES);

    private RecentDocumentsManager() {}

    public static ObservableValue<List<Path>> recents() {
        return RECENT_FILES;
    }

    public static List<Path> getRecents() {
        return RECENT_FILES.get();
    }

    /**
     * @effects {@code document} is first in the list, as an absolute and normalized path, and the
     *          list holds that path once
     * @effects the list holds at most {@value #MAX_SIZE} documents: the oldest are dropped
     */
    public static void add(Path document) {
        var normalized = absoluteNormalized(document);
        var paths = new ArrayList<>(getRecents());

        paths.remove(normalized);
        paths.addFirst(normalized);

        while (paths.size() > MAX_SIZE) {
            paths.removeLast();
        }

        RECENT_FILES.set(paths);
    }

    /**
     * @effects the list does not hold the absolute and normalized form of {@code document}, and
     *          the other documents keep their order
     */
    public static void remove(Path document) {
        var paths = new ArrayList<>(getRecents());
        paths.remove(absoluteNormalized(document));
        RECENT_FILES.set(paths);
    }

    public static void clear() {
        RECENT_FILES.set(List.of());
    }

    public static void forgetMissingFiles() {
        var paths = getRecents();
        var existing = paths.stream().filter(Files::exists).toList();

        if (existing.size() < paths.size()) {
            RECENT_FILES.set(existing);
        }
    }

    private static Path absoluteNormalized(Path document) {
        return document.toAbsolutePath().normalize();
    }
}
