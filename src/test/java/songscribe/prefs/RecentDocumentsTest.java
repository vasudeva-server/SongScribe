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
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class RecentDocumentsTest extends UnitTest {

    private static final Path HOME = Path.of(System.getProperty("user.home"));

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

    /** Only an edited preferences file holds such a path. */
    @Test
    void testAPathWithNoFileNameIsLeftOut() {
        var document = HOME.resolve("Hymn.musicxml");

        var documents = new RecentDocuments(List.of(Path.of("/"), document));

        assertThat(documents.paths()).containsExactly(document);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("labelCases")
    void testLabelsHaveTheFewestFolderNamesThatMakeThemDiffer(LabelCase testCase) {
        assertThat(new RecentDocuments(testCase.paths()).labels()).isEqualTo(testCase.expectedLabels());
    }
}
