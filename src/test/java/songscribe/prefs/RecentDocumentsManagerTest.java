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
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/** The list of recent documents over several changes of it. */
class RecentDocumentsManagerTest extends UnitTest {

    private static final Path FIRST = Path.of("first").toAbsolutePath();
    private static final Path SECOND = Path.of("second").toAbsolutePath();
    private static final Path THIRD = Path.of("third").toAbsolutePath();

    /** A relative path with a detour, which names the same file as {@link #FIRST}. */
    private static final Path FIRST_BY_ANOTHER_ROUTE = Path.of("folder", "..", "first");

    private List<Path> before = List.of();

    @BeforeEach
    void emptyTheList() {
        before = RecentDocumentsManager.getRecents().paths();
        RecentDocumentsManager.clear();
    }

    @AfterEach
    void restoreTheList() {
        RecentDocumentsManager.clear();
        before.reversed().forEach(RecentDocumentsManager::add);
    }

    @Test
    void testADocumentAddedAgainMovesToTheFrontAndIsListedOnce() {
        RecentDocumentsManager.add(FIRST);
        RecentDocumentsManager.add(SECOND);

        RecentDocumentsManager.add(FIRST_BY_ANOTHER_ROUTE);

        assertThat(RecentDocumentsManager.getRecents().paths()).containsExactly(FIRST, SECOND);
    }

    @Test
    void testTheOldestDocumentIsDroppedPastTheLimit() {
        var documents = IntStream.rangeClosed(0, RecentDocuments.MAX_SIZE)
            .mapToObj(number -> Path.of("song" + number).toAbsolutePath())
            .toList();

        documents.forEach(RecentDocumentsManager::add);

        assertThat(RecentDocumentsManager.getRecents().paths())
            .containsExactlyElementsOf(documents.reversed().subList(0, RecentDocuments.MAX_SIZE));
    }

    @Test
    void testRemovingADocumentByAnotherRouteKeepsTheOthersInOrder() {
        RecentDocumentsManager.add(THIRD);
        RecentDocumentsManager.add(FIRST);
        RecentDocumentsManager.add(SECOND);

        RecentDocumentsManager.remove(FIRST_BY_ANOTHER_ROUTE);

        assertThat(RecentDocumentsManager.getRecents().paths()).containsExactly(SECOND, THIRD);
    }
}
