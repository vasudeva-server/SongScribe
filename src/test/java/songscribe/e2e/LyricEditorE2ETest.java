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
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Line;
import songscribe.dom.LyricNotes;
import songscribe.layout.LayoutResult;
import songscribe.ui.action.Actions;
import songscribe.ui.component.LyricEditor;
import songscribe.ui.component.score.LineComponent;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives the lyric editor as a user does: Edit Lyric on a note selected with a click, and keys
 * dispatched as real {@link KeyEvent}s on the open editor.
 */
abstract class LyricEditorE2ETest extends E2ETest {

    protected static final int MIDDLE_STAFF_LINE = 0;

    protected static final String SYLLABLE = "la";

    protected void addLineAtEnd() {
        var label = Strings.get(Strings.MENU_SONG_LINE_AT_END);
        clickMenuItem("the item that adds a line at the end", item -> label.equals(item.getText()));
    }

    /** Selects the note with a click in select mode. */
    protected void selectNote(int lineIndex, int elementIndex) {
        enterSelectMode();
        clickAt(noteScreenPosition(lineIndex, elementIndex));
    }

    /** Selects the note with a click and opens the editor on it through Edit Lyric. */
    protected void openLyricEditorOn(int lineIndex, int elementIndex) {
        selectNote(lineIndex, elementIndex);
        clickAction(Actions.EDIT_LYRIC_ACTION);
        assertEditorOn(lineIndex, elementIndex, "Edit Lyric opens the editor on the selected note");
    }

    /** Types {@code text} into the editor, one key-typed event per character. */
    protected void type(String text) {
        for (var character : text.toCharArray()) {
            GuiActionRunner.execute(() -> typeNow(character));
            pause();
        }
    }

    /**
     * Dispatches one key-typed event on the editor. Call it on the event thread; {@link #type}
     * does, and a key that opens a modal dialog must be queued there instead.
     */
    protected void typeNow(char character) {
        var editor = activeEditor();
        editor.dispatchEvent(new KeyEvent(
            editor, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, character));
    }

    /**
     * Presses and releases a key on the editor itself. {@link #pressKey} sends to the score view,
     * which holds none of the editor's key bindings.
     */
    protected void pressEditorKey(int keyCode, int modifiers) {
        GuiActionRunner.execute(() -> {
            var editor = activeEditor();
            var now = System.currentTimeMillis();
            editor.dispatchEvent(new KeyEvent(editor, KeyEvent.KEY_PRESSED, now, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED));
            editor.dispatchEvent(new KeyEvent(editor, KeyEvent.KEY_RELEASED, now, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED));
        });
        pause();
    }

    /** Closes the editor with Escape, which commits nothing, so no later commit can reopen an alert. */
    protected void closeEditor() {
        pressEditorKey(KeyEvent.VK_ESCAPE, 0);
        assertThat(GuiActionRunner.execute(() -> scoreView().getActiveLyricEditor()))
            .as("Escape closes the lyric editor")
            .isNull();
    }

    protected LineComponent lineComponentOf(int lineIndex) {
        var lineComponent = scoreView().getLineComponent(lineIndex);
        assertThat(lineComponent).isNotNull();

        return lineComponent;
    }

    /** {@code null} while the line's layout is invalid and not yet redone. */
    protected @Nullable LayoutResult layoutResultOf(int lineIndex) {
        return GuiActionRunner.execute(() -> lineComponentOf(lineIndex).getLayoutResult());
    }

    /** The line's layout, laid out again first so that it reflects the model. */
    protected LayoutResult freshLayoutOf(int lineIndex) {
        performLayout(lineIndex);

        return Objects.requireNonNull(layoutResultOf(lineIndex));
    }

    protected LyricEditor activeEditor() {
        var editor = scoreView().getActiveLyricEditor();
        assertThat(editor).as("a lyric editor is open").isNotNull();

        return editor;
    }

    protected void assertEditorOn(int lineIndex, int elementIndex, String promise) {
        GuiActionRunner.execute(() -> {
            var expected = song().getLine(lineIndex).getElement(elementIndex);
            assertThat(activeEditor().getActiveElement()).as(promise).isSameAs(expected);
        });
    }

    /** The notation of the lyric on one element, as {@link LyricNotes#notation(Line)} reads it. */
    protected String notationOn(int lineIndex, int elementIndex) {
        return notationOf(lineIndex).get(elementIndex);
    }

    /** The notation of every lyric on the line, as {@link LyricNotes#notation(Line)} reads it. */
    protected List<String> notationOf(int lineIndex) {
        return Objects.requireNonNull(
            GuiActionRunner.execute(() -> LyricNotes.notation(song().getLine(lineIndex))));
    }
}
