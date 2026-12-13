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

package songscribe.e2e;

import java.awt.event.KeyEvent;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.dom.Script;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the lyric editor writes when Enter commits text that reaches it by a paste, past the keys
 * the editor handles itself.
 */
class LyricEditorCommitTest extends E2ETest {

    /** Three notes; 0 and 2 have the lyric {@value LyricEditorDriver#SYLLABLE}. */
    private static final String MIDDLE_NOTE_FIXTURE = "middle-note-without-lyric";

    private static final int LINE = ScoreDriver.FIRST_LINE;

    private static final int NOTE = 0;

    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @Test
    void testAPastedSpaceCommittedWithEnterErasesTheLyric() {
        score.loadFixture(MIDDLE_NOTE_FIXTURE);
        assertThat(lyrics.notationOn(LINE, NOTE)).as("the note holds a syllable before the paste")
            .isEqualTo(LyricEditorDriver.SYLLABLE);

        lyrics.openLyricEditorOn(LINE, NOTE);
        GuiActionRunner.execute(() -> {
            var editor = lyrics.activeEditor();
            editor.selectAll();
            editor.replaceSelection(" ");
        });
        lyrics.pressEditorKey(KeyEvent.VK_ENTER, 0);

        assertThat(GuiActionRunner.execute(
            () -> score.song().getLine(LINE).getElement(NOTE).getLyricForScript(Script.LATIN)))
            .as("a pasted space committed with Enter erases the lyric")
            .isNull();
    }
}
