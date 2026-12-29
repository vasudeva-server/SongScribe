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
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link Linter#getReport} answers the same report while nothing changes, and after a change the
 * findings of the song and the script as they then are.
 */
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
        var linter = new Linter(song());

        assertThat(linter.getReport(Script.LATIN)).isSameAs(linter.getReport(Script.LATIN));
    }

    @Test
    void testAnEditAndItsUndoEachGiveANewReportOfTheSongAsItThenIs() {
        var song = song();
        var linter = new Linter(song);

        try (var undo = new SongUndo(song, messageCenter)) {
            var before = linter.getReport(Script.LATIN);

            appendNote(song);
            var afterEdit = linter.getReport(Script.LATIN);

            undo.history().undo();
            var afterUndo = linter.getReport(Script.LATIN);

            assertThat(afterEdit.findings()).as("the new note has no lyric either").hasSize(before.findings().size() + 1);
            assertThat(afterUndo.findings()).hasSameSizeAs(before.findings());
        }
    }

    @Test
    void testAChangeOfScriptGivesTheFindingsOfThatScript() {
        var note = syllable("la", SyllableEnd.WORD_END);
        var linter = new Linter(songOfLines(List.<StaffElement>of(note)));

        var latin = linter.getReport(Script.LATIN);
        var bengali = linter.getReport(Script.BENGALI);

        assertThat(latin.findings()).isEmpty();
        assertThat(bengali.findings()).hasSize(1);

        var finding = bengali.findings().getFirst();

        assertThat(finding.reason()).isEqualTo(LintReason.LYRIC_MISSING);
        assertThat(finding.element()).isSameAs(note);
    }
}
