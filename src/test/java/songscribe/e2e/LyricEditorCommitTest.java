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

import songscribe.dom.Song;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the lyric editor writes when Enter commits text that reaches it by a paste, past the keys
 * the editor handles itself.
 */
class LyricEditorCommitTest extends LyricEditorE2ETest {

    private static final int LINE = 0;

    private static final int NOTE = 0;

    @Test
    void testAPastedSpaceCommittedWithEnterErasesTheLyric() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        openLyricEditorOn(LINE, NOTE);
        type(SYLLABLE);
        pressEditorKey(KeyEvent.VK_ENTER, 0);
        assertThat(notationOn(LINE, NOTE)).as("the note holds a syllable before the paste").isEqualTo(SYLLABLE);

        openLyricEditorOn(LINE, NOTE);
        GuiActionRunner.execute(() -> {
            var editor = activeEditor();
            editor.selectAll();
            editor.replaceSelection(" ");
        });
        pressEditorKey(KeyEvent.VK_ENTER, 0);

        assertThat(GuiActionRunner.execute(
            () -> song().getLine(LINE).getElement(NOTE).getLyricForScript(Song.Script.LATIN)))
            .as("a pasted space committed with Enter erases the lyric")
            .isNull();
    }
}
