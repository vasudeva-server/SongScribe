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

package songscribe.lint;

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/** When {@link Linter#getReport} answers a new report, and when the same one. */
class LinterTest extends UnitTest {

    private static Song song() {
        return LintSongs.song("N N");
    }

    private static void appendNote(Song song) {
        song.withModification(() -> {
            var line = song.getLine(0);
            line.insertRun(line.elementCount(), List.of(crotchet()));
        });
    }

    @Test
    void testTheReportIsTheSameWhileNothingChanges() {
        var linter = new Linter(song(), Script.LATIN);

        assertThat(linter.getReport(Script.LATIN)).isSameAs(linter.getReport(Script.LATIN));
    }

    @Test
    void testAnEditAndItsUndoEachGiveANewReportOfTheSongAsItThenIs() {
        var song = song();
        var linter = new Linter(song, Script.LATIN);

        try (var undo = new SongUndo()) {
            var before = linter.getReport(Script.LATIN);

            appendNote(song);
            var afterEdit = linter.getReport(Script.LATIN);

            undo.history().undo();
            var afterUndo = linter.getReport(Script.LATIN);

            assertThat(afterEdit).isNotSameAs(before);
            assertThat(afterEdit.findings()).as("the new note has no lyric either").hasSize(before.findings().size() + 1);
            assertThat(afterUndo).isNotSameAs(afterEdit);
            assertThat(afterUndo.findings()).hasSameSizeAs(before.findings());
        }
    }

    @Test
    void testAChangeOfScriptGivesANewReport() {
        var linter = new Linter(song(), Script.LATIN);
        var latin = linter.getReport(Script.LATIN);

        assertThat(linter.getReport(Script.BENGALI)).isNotSameAs(latin);
    }
}
