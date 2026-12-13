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
import java.util.List;
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;

import songscribe.dom.Line;
import songscribe.dom.LyricNotes;
import songscribe.ui.action.Actions;
import songscribe.ui.component.LyricEditor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives the lyric editor as a user does: Edit Lyric on a note selected with a click, and keys
 * dispatched as real {@link java.awt.event.KeyEvent}s on the open editor.
 */
final class LyricEditorDriver {

    private final AppDriver app;
    private final ScoreDriver score;

    LyricEditorDriver(ScoreDriver score) {
        app = score.app();
        this.score = score;
    }

    static final String SYLLABLE = "la";

    /** Selects the note with a click and opens the editor on it through Edit Lyric. */
    void openLyricEditorOn(int lineIndex, int elementIndex) {
        score.selectNote(lineIndex, elementIndex);
        app.clickAction(Actions.EDIT_LYRIC_ACTION);
        assertEditorOn(lineIndex, elementIndex, "Edit Lyric opens the editor on the selected note");
    }

    /** Types {@code text} into the editor, one key-typed event per character. */
    void type(String text) {
        for (var character : text.toCharArray()) {
            GuiActionRunner.execute(() -> typeNow(character));
            app.pause();
        }
    }

    /**
     * Dispatches one key-typed event on the editor. Call it on the event thread; {@link #type}
     * does, and a key that opens a modal dialog must be queued there instead.
     */
    void typeNow(char character) {
        var editor = activeEditor();
        editor.dispatchEvent(new KeyEvent(
            editor, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, character));
    }

    /**
     * Presses and releases a key on the editor itself. {@link AppDriver#pressKey} sends to the
     * score view, which holds none of the editor's key bindings.
     */
    void pressEditorKey(int keyCode, int modifiers) {
        GuiActionRunner.execute(() -> {
            var editor = activeEditor();
            var now = System.currentTimeMillis();
            editor.dispatchEvent(new KeyEvent(editor, KeyEvent.KEY_PRESSED, now, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED));
            editor.dispatchEvent(new KeyEvent(editor, KeyEvent.KEY_RELEASED, now, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED));
        });
        app.pause();
    }

    /** Closes the editor with Escape, which commits nothing, so no later commit can reopen an alert. */
    void closeEditor() {
        pressEditorKey(KeyEvent.VK_ESCAPE, 0);
        assertThat(GuiActionRunner.execute(() -> score.scoreView().getActiveLyricEditor()))
            .as("Escape closes the lyric editor")
            .isNull();
    }

    LyricEditor activeEditor() {
        var editor = score.scoreView().getActiveLyricEditor();
        assertThat(editor).as("a lyric editor is open").isNotNull();

        return editor;
    }

    void assertEditorOn(int lineIndex, int elementIndex, String promise) {
        GuiActionRunner.execute(() -> {
            var expected = score.song().getLine(lineIndex).getElement(elementIndex);
            assertThat(activeEditor().getActiveElement()).as(promise).isSameAs(expected);
        });
    }

    /** The notation of the lyric on one element, as {@link LyricNotes#notation(Line)} reads it. */
    String notationOn(int lineIndex, int elementIndex) {
        return notationOf(lineIndex).get(elementIndex);
    }

    /** The notation of every lyric on the line, as {@link LyricNotes#notation(Line)} reads it. */
    List<String> notationOf(int lineIndex) {
        return Objects.requireNonNull(
            GuiActionRunner.execute(() -> LyricNotes.notation(score.song().getLine(lineIndex))));
    }
}
