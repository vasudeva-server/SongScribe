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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The documents that the user used last, newest first.
 *
 * @param paths each absolute, normalized and with a file name, none twice, and at most
 *              {@value #MAX_SIZE} of them. The constructor takes any list and makes it so: of
 *              two that are the same the first stays, and past the limit the first ones stay.
 */
public record RecentDocuments(List<Path> paths) {

    /** The largest number of documents that the list of recent documents holds. */
    public static final int MAX_SIZE = 10;

    public RecentDocuments {
        paths = paths.stream()
            .map(RecentDocuments::absoluteNormalized)
            .filter(path -> path.getFileName() != null)
            .distinct()
            .limit(MAX_SIZE)
            .toList();
    }

    RecentDocuments withNewest(Path document) {
        var newest = new ArrayList<>(paths);
        newest.addFirst(document);

        return new RecentDocuments(newest);
    }

    RecentDocuments without(Path document) {
        var remaining = new ArrayList<>(paths);
        remaining.remove(absoluteNormalized(document));

        return new RecentDocuments(remaining);
    }

    /**
     * A label is the file name alone, or the name, " — " and the last names of its folder. Each
     * label starts as the name alone. While files have the same label, every file that has the
     * name of one of them gets one more folder name. A folder with no more names than that is
     * given as its whole path, with the home folder as {@code ~}.
     *
     * @return the labels, in the order of the paths
     * @invariant Different files get different labels.
     */
    public List<String> labels() {
        var folderNameCounts = new HashMap<String, Integer>();

        while (true) {
            var labels = paths.stream()
                .map(path -> label(path, folderNameCounts.getOrDefault(fileName(path), 0)))
                .toList();

            var sharingNames = IntStream.range(0, paths.size())
                .filter(i -> Collections.frequency(labels, labels.get(i)) > 1)
                .mapToObj(i -> fileName(paths.get(i)))
                .collect(Collectors.toSet());

            if (sharingNames.isEmpty()) {
                return labels;
            }

            sharingNames.forEach(name -> folderNameCounts.merge(name, 1, Integer::sum));
        }
    }

    private static String fileName(Path path) {
        return path.getFileName().toString();
    }

    private static String label(Path path, int folderNameCount) {
        if (folderNameCount == 0) {
            return fileName(path);
        }

        var folder = path.getParent();

        if (folder == null) {
            throw new IllegalStateException("No parent folder: " + path);
        }

        return fileName(path) + " — " + folderText(folder, folderNameCount);
    }

    private static Path absoluteNormalized(Path document) {
        return document.toAbsolutePath().normalize();
    }

    private static String folderText(Path folder, int wantedNameCount) {
        var nameCount = folder.getNameCount();

        if (nameCount > wantedNameCount) {
            return folder.subpath(nameCount - wantedNameCount, nameCount).toString();
        }

        return tildeSubstitute(folder);
    }

    private static String tildeSubstitute(Path path) {
        var homePath = Path.of(System.getProperty("user.home"));

        if (path.startsWith(homePath)) {
            return Path.of("~").resolve(homePath.relativize(path)).toString();
        }

        return path.toString();
    }
}
