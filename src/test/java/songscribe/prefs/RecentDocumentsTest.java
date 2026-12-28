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

package songscribe.prefs;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class RecentDocumentsTest extends UnitTest {

    private static final Path HOME = Path.of(System.getProperty("user.home"));

    private static final Path FIRST = Path.of("first").toAbsolutePath();
    private static final Path SECOND = Path.of("second").toAbsolutePath();
    private static final Path THIRD = Path.of("third").toAbsolutePath();

    /** A relative path with a detour, which names the same file as {@link #FIRST}. */
    private static final Path FIRST_BY_ANOTHER_ROUTE = Path.of("folder", "..", "first");

    /** Paths with a folder that is named as the home folder is shown, or a name that looks like a label. */
    private static final List<Path> DIFFICULT_PATHS = List.of(
        HOME.resolve("Hymn.musicxml"),
        HOME.resolve("songs/Hymn.musicxml"),
        Path.of("/~/Hymn.musicxml"),
        Path.of("/a/~/Hymn.musicxml"),
        Path.of("/a/~/songs/Hymn.musicxml"),
        Path.of("/Hymn.musicxml"),
        Path.of("/a/Hymn.musicxml — ~"),
        Path.of("/a/Hymn.musicxml — songs")
    );

    private record LabelCase(String description, List<Path> paths, List<String> expectedLabels) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LabelCase> labelCases() {
        return Stream.of(
            new LabelCase(
                "different names have no folder",
                List.of(Path.of("/a/Hymn.musicxml"), Path.of("/a/Song.musicxml")),
                List.of("Hymn.musicxml", "Song.musicxml")
            ),
            new LabelCase(
                "the top of a drive is its whole path",
                List.of(Path.of("/Hymn.musicxml"), Path.of("/a/b/Hymn.musicxml")),
                List.of("Hymn.musicxml — /", "Hymn.musicxml — b")
            ),
            new LabelCase(
                "a folder with no more names than wanted is its whole path",
                List.of(Path.of("/Hymn.musicxml"), Path.of("/a/Hymn.musicxml"), Path.of("/b/Hymn.musicxml")),
                List.of("Hymn.musicxml — /", "Hymn.musicxml — /a", "Hymn.musicxml — /b")
            ),
            new LabelCase(
                "folders with the same last name have two names",
                List.of(Path.of("/x/a/songs/Hymn.musicxml"), Path.of("/x/b/songs/Hymn.musicxml")),
                List.of("Hymn.musicxml — a/songs", "Hymn.musicxml — b/songs")
            ),
            new LabelCase(
                "each file of a name has as many folder names as the closest two need, in list order",
                List.of(
                    Path.of("/x/a/songs/Hymn.musicxml"),
                    Path.of("/x/Song.musicxml"),
                    Path.of("/x/b/songs/Hymn.musicxml"),
                    Path.of("/x/a/other/Hymn.musicxml")
                ),
                List.of(
                    "Hymn.musicxml — a/songs",
                    "Song.musicxml",
                    "Hymn.musicxml — b/songs",
                    "Hymn.musicxml — a/other"
                )
            ),
            new LabelCase(
                "a name that is the label of another file gets its folder",
                List.of(
                    Path.of("/p/b.musicxml/H.musicxml"),
                    Path.of("/q/c/H.musicxml"),
                    Path.of("/z/H.musicxml — b.musicxml")
                ),
                List.of(
                    "H.musicxml — /p/b.musicxml",
                    "H.musicxml — /q/c",
                    "H.musicxml — b.musicxml — /z"
                )
            ),
            new LabelCase(
                "the home folder in a whole path is a tilde",
                List.of(
                    HOME.resolve("songs/Hymn.musicxml"),
                    Path.of("/backup" + HOME).resolve("songs/Hymn.musicxml")
                ),
                List.of(
                    "Hymn.musicxml — ~/songs",
                    "Hymn.musicxml — " + HOME.subpath(0, HOME.getNameCount()).resolve("songs")
                )
            )
        );
    }

    static Stream<List<Path>> pairsAndGroupsOfThreeDifficultPaths() {
        var groups = new ArrayList<List<Path>>();
        var count = DIFFICULT_PATHS.size();

        for (var i = 0; i < count; i++) {
            for (var j = i + 1; j < count; j++) {
                var pair = List.of(DIFFICULT_PATHS.get(i), DIFFICULT_PATHS.get(j));
                groups.add(pair);

                for (var k = j + 1; k < count; k++) {
                    groups.add(List.of(pair.getFirst(), pair.getLast(), DIFFICULT_PATHS.get(k)));
                }
            }
        }

        return groups.stream();
    }

    @Test
    void testADocumentAddedAgainMovesToTheFrontAndIsListedOnce() {
        var documents = new RecentDocuments(List.of(SECOND, FIRST));

        assertThat(documents.withNewest(FIRST_BY_ANOTHER_ROUTE).paths()).containsExactly(FIRST, SECOND);
    }

    @Test
    void testTheOldestDocumentIsDroppedPastTheLimit() {
        var full = IntStream.range(0, RecentDocuments.MAX_SIZE)
            .mapToObj(number -> Path.of("song" + number).toAbsolutePath())
            .toList();

        var expected = new ArrayList<>(full);
        expected.removeLast();
        expected.addFirst(FIRST);

        assertThat(new RecentDocuments(full).withNewest(FIRST).paths()).containsExactlyElementsOf(expected);
    }

    @Test
    void testRemovingADocumentByAnotherRouteKeepsTheOthersInOrder() {
        var documents = new RecentDocuments(List.of(SECOND, FIRST, THIRD));

        assertThat(documents.without(FIRST_BY_ANOTHER_ROUTE).paths()).containsExactly(SECOND, THIRD);
    }

    /** Only an edited preferences file holds such a path. */
    @Test
    void testAPathWithNoFileNameIsLeftOut() {
        var document = HOME.resolve("Hymn.musicxml");

        var documents = new RecentDocuments(List.of(Path.of("/"), document));

        assertThat(documents.paths()).containsExactly(document);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("labelCases")
    void testFilesOfOneNameShowTheFewestFolderNamesThatTellThemApart(LabelCase testCase) {
        assertThat(new RecentDocuments(testCase.paths()).labels()).isEqualTo(testCase.expectedLabels());
    }

    @ParameterizedTest
    @MethodSource("pairsAndGroupsOfThreeDifficultPaths")
    void testDifferentFilesGetDifferentLabels(List<Path> paths) {
        assertThat(new RecentDocuments(paths).labels()).hasSameSizeAs(paths).doesNotHaveDuplicates();
    }
}
