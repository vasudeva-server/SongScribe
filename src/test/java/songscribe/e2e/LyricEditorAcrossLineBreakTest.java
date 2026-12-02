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

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.Line;
import songscribe.dom.LyricNotes;
import songscribe.dom.Song;
import songscribe.layout.LayoutResult;
import songscribe.ui.action.Actions;
import songscribe.ui.component.LyricEditor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The lyric editor's keys across a line break, with real key events on the editor and a real
 * repaint: {@code -} and {@code _} on a line's last note open the editor on the next line, Tab
 * and Shift-Tab move it between lines, {@code _} in an empty editor on a line's first note
 * extends a melisma back from the line before and redraws that line, and a pasted space committed
 * with Enter erases the lyric. Where each key's chain lands is unit-tested in
 * {@code LyricChainTest} and {@code LyricPositionTest}.
 */
class LyricEditorAcrossLineBreakTest extends E2ETest {

    private static final int MIDDLE_STAFF_LINE = 0;

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    private static final int THIRD_LINE = 2;

    private static final int LAST_OF_TWO = 1;

    private static final String SYLLABLE = "la";

    /** What {@link LyricNotes#notation(Line)} writes after a syllable that starts a melisma. */
    private static final String MELISMA_MARK = "_";

    /** What {@link LyricNotes#notation(Line)} writes for a carrier that stops a melisma. */
    private static final String STOPS_MARK = "|";

    @Test
    void testTheEditorsKeysCrossALineBreak() {
        buildThreeLines();

        openLyricEditorOn(FIRST_LINE, LAST_OF_TWO);
        type(SYLLABLE);
        type("-");
        assertEditorOn(SECOND_LINE, 0, "a hyphen on a line's last note opens the next line's first note");

        pressEditorKey(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK);
        assertEditorOn(FIRST_LINE, LAST_OF_TWO, "Shift-Tab on a line's first note opens the line before");

        pressEditorKey(KeyEvent.VK_TAB, 0);
        assertEditorOn(SECOND_LINE, 0, "Tab on a line's last note opens the next line");

        performLayout(FIRST_LINE);
        var firstLineLayout = layoutResultOf(FIRST_LINE);
        assertThat(firstLineLayout).as("the line before is laid out before the gesture").isNotNull();
        type("_");
        assertEditorOn(SECOND_LINE, LAST_OF_TWO, "the editor moves on past the carrier it laid");
        assertThat(notationOn(FIRST_LINE, LAST_OF_TWO))
            .as("an underscore in an empty editor on a line's first note extends a melisma from the line before")
            .isEqualTo(SYLLABLE + MELISMA_MARK);
        robot.waitForIdle();
        assertThat(layoutResultOf(FIRST_LINE))
            .as("the line the melisma now starts on is laid out again")
            .isNotSameAs(firstLineLayout);

        type(SYLLABLE);
        type("_");
        assertThat(notationOn(THIRD_LINE, 0))
            .as("an underscore on a line's last note closes the melisma on the next line's first note")
            .isEqualTo(STOPS_MARK);

        openLyricEditorOn(SECOND_LINE, LAST_OF_TWO);
        GuiActionRunner.execute(() -> {
            var editor = activeEditor();
            editor.selectAll();
            editor.replaceSelection(" ");
        });
        pressEditorKey(KeyEvent.VK_ENTER, 0);
        assertThat(GuiActionRunner.execute(
            () -> song().getLine(SECOND_LINE).getElement(LAST_OF_TWO).getLyricForScript(Song.Script.LATIN)))
            .as("a pasted space committed with Enter erases the lyric")
            .isNull();
    }

    /** Two notes on the first line, two on the second and one on the third, all with no lyric. */
    private void buildThreeLines() {
        resetSong();
        buildNotes(FIRST_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        addLineAtEnd();
        buildNotes(SECOND_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        addLineAtEnd();
        buildNotes(THIRD_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
    }

    private void addLineAtEnd() {
        var label = Strings.get(Strings.MENU_SONG_LINE_AT_END);
        clickMenuItem("the item that adds a line at the end", item -> label.equals(item.getText()));
    }

    /** Selects the note with a click and opens the editor on it through Edit Lyric. */
    private void openLyricEditorOn(int lineIndex, int elementIndex) {
        enterSelectMode();
        clickAt(noteScreenPosition(lineIndex, elementIndex));
        clickAction(Actions.EDIT_LYRIC_ACTION);
        assertEditorOn(lineIndex, elementIndex, "Edit Lyric opens the editor on the selected note");
    }

    /** Types {@code text} into the editor, one key-typed event per character. */
    private void type(String text) {
        for (var character : text.toCharArray()) {
            GuiActionRunner.execute(() -> {
                var editor = activeEditor();
                editor.dispatchEvent(new KeyEvent(
                    editor, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, character));
            });
            pause();
        }
    }

    /**
     * Presses and releases a key on the editor itself. {@link #pressKey} sends to the score view,
     * which holds none of the editor's key bindings.
     */
    private void pressEditorKey(int keyCode, int modifiers) {
        GuiActionRunner.execute(() -> {
            var editor = activeEditor();
            var now = System.currentTimeMillis();
            editor.dispatchEvent(new KeyEvent(editor, KeyEvent.KEY_PRESSED, now, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED));
            editor.dispatchEvent(new KeyEvent(editor, KeyEvent.KEY_RELEASED, now, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED));
        });
        pause();
    }

    /** {@code null} while the line's layout is invalid and not yet redone. */
    private @Nullable LayoutResult layoutResultOf(int lineIndex) {
        return GuiActionRunner.execute(() -> {
            var lineComponent = scoreView().getLineComponent(lineIndex);
            assertThat(lineComponent).isNotNull();

            return lineComponent.getLayoutResult();
        });
    }

    private LyricEditor activeEditor() {
        var editor = scoreView().getActiveLyricEditor();
        assertThat(editor).as("a lyric editor is open").isNotNull();

        return editor;
    }

    private void assertEditorOn(int lineIndex, int elementIndex, String promise) {
        GuiActionRunner.execute(() -> {
            var expected = song().getLine(lineIndex).getElement(elementIndex);
            assertThat(activeEditor().getActiveElement()).as(promise).isSameAs(expected);
        });
    }

    /** The notation of the lyric on one element, as {@link LyricNotes#notation(Line)} reads it. */
    private String notationOn(int lineIndex, int elementIndex) {
        return Objects.requireNonNull(
            GuiActionRunner.execute(() -> LyricNotes.notation(song().getLine(lineIndex)).get(elementIndex)));
    }
}
