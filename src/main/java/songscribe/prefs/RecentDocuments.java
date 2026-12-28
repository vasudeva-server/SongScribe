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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * The documents that the user used last, newest first.
 *
 * @param paths each absolute, normalized and with a file name, none twice, and at most
 *              {@value #MAX_SIZE} of them. The constructor takes any list and makes it so.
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
     * A file name that is in the list once is the whole label. Files with the same name get the
     * name, " — " and their folder, with the smallest number of folder names, the same for each of
     * them, that makes the labels differ. A folder with no more names than that is given as its
     * whole path, with the home folder as {@code ~}.
     *
     * @return the labels, in the order of the paths
     * @invariant Different files get different labels.
     */
    public List<String> labels() {
        var nameToIndices = new LinkedHashMap<String, List<Integer>>();

        for (var i = 0; i < paths.size(); i++) {
            var filename = paths.get(i).getFileName().toString();
            nameToIndices.computeIfAbsent(filename, k -> new ArrayList<>()).add(i);
        }

        var labels = new String[paths.size()];

        for (var entry : nameToIndices.entrySet()) {
            var filename = entry.getKey();
            var indices = entry.getValue();

            if (indices.size() == 1) {
                labels[indices.getFirst()] = filename;
            } else {
                disambiguate(indices, filename, labels);
            }
        }

        return List.of(labels);
    }

    private void disambiguate(List<Integer> indices, String filename, String[] labels) {
        var folderTexts = new ArrayList<String>(indices.size());
        var wantedNameCount = 0;

        do {
            wantedNameCount++;
            folderTexts.clear();

            for (var index : indices) {
                var path = paths.get(index);
                var folder = path.getParent();

                if (folder == null) {
                    throw new IllegalStateException("No parent folder: " + path);
                }

                folderTexts.add(folderText(folder, wantedNameCount));
            }
        } while (new HashSet<>(folderTexts).size() < folderTexts.size());

        for (var i = 0; i < indices.size(); i++) {
            labels[indices.get(i)] = filename + " — " + folderTexts.get(i);
        }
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
