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

    static final RecentDocuments NONE = new RecentDocuments(List.of());

    public RecentDocuments {
        paths = paths.stream()
            .map(RecentDocuments::absoluteNormalized)
            .filter(path -> path.getFileName() != null)
            .distinct()
            .limit(MAX_SIZE)
            .toList();
    }

    /**
     * @param document can be relative or have {@code .} and {@code ..} in it, and it then names the
     *                 same document as its absolute and normalized form
     * @return a list in which {@code document} is first and is listed once. The others keep their
     *         order, and the oldest are dropped past {@value #MAX_SIZE}.
     */
    RecentDocuments withNewest(Path document) {
        var newest = new ArrayList<>(paths);
        newest.addFirst(document);

        return new RecentDocuments(newest);
    }

    /**
     * @param document can be relative or have {@code .} and {@code ..} in it, and it then names the
     *                 same document as its absolute and normalized form
     * @return a list that does not hold {@code document}. The others keep their order.
     */
    RecentDocuments without(Path document) {
        var remaining = new ArrayList<>(paths);
        remaining.remove(absoluteNormalized(document));

        return new RecentDocuments(remaining);
    }

    /**
     * A label is the file name alone, or the name, " — " and the last names of its folder. Files
     * with the same name show the same number of folder names: the smallest number that tells them
     * apart, which is none for a name that only one file has. They show more only when a label would
     * equal that of a file with another name. A folder that has no more names than the number to
     * show is given as its whole path, with the home folder as {@code ~}.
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
