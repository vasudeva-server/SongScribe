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
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;

import songscribe.dom.ElementLocation;
import songscribe.dom.LineStartNotation;
import songscribe.dom.LyricNotes;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.LyricEditor;
import songscribe.ui.component.RecordedBeep;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives the lyric editor as a user does: Edit Lyric on a note selected with a click, and keys
 * dispatched as real {@link KeyEvent}s on the open editor.
 * <p>
 * Call a method that answers a live window component or song object on the event thread, as
 * {@link AppDriver} states. Every other method moves to that thread itself.
 */
final class LyricEditorDriver {

    private final AppDriver app;
    private final ScoreDriver score;

    LyricEditorDriver(ScoreDriver score) {
        app = score.app();
        this.score = score;
    }

    static final String SYLLABLE = "la";

    void openLyricEditorOn(ElementLocation location) {
        score.selectNote(location);
        // A click on the button of a disabled action does nothing and reports nothing.
        assertThat(score.selection()).as("the click selects the note").isNotNull();
        assertThat(AppDriver.readOnEventThread(AppDriver.actions().editLyricAction::isEnabled))
            .as("Edit Lyric is enabled for the selected note")
            .isTrue();
        app.clickToolbarButton(AppDriver.actions().editLyricAction);
        assertEditorOn(location,"Edit Lyric opens the editor on the selected note");
    }

    void type(String text) {
        for (var character : text.toCharArray()) {
            GuiActionRunner.execute(() -> typeNow(character));
            app.pause();
        }
    }

    /**
     * Call it on the event thread; {@link #type} does, and a key that opens a modal dialog must be
     * queued there instead.
     */
    void typeNow(char character) {
        app.sendCharacter(activeEditor(), character);
    }

    /** Types a character that the editor refuses, and asserts that it asks for exactly one beep. */
    void typeRefused(char character) {
        GuiActionRunner.execute(() -> {
            try (var recordedBeep = new RecordedBeep()) {
                typeNow(character);
                recordedBeep.assertCount(1);
            }
        });
        app.pause();
    }

    /**
     * {@link AppDriver#pressKey} sends to the score view, which holds none of the editor's key
     * bindings.
     */
    void pressEditorKey(KeyStroke keyStroke) {
        GuiActionRunner.execute(() -> app.sendKey(activeEditor(), keyStroke));
        app.pause();
    }

    /**
     * {@link AppDriver#pressShortcut} moves the focus to the score view, which ends the edit.
     */
    void pressEditorShortcut(UIAction action) {
        pressEditorKey(app.requireShortcutOf(action));
    }

    /** Closes the editor without a commit, so no alert can open again. */
    void closeEditor() {
        pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        assertThat(GuiActionRunner.execute(() -> ScoreDriver.scoreView().getActiveLyricEditor()))
            .as("Escape closes the lyric editor")
            .isNull();
    }

    LyricEditor activeEditor() {
        var editor = ScoreDriver.scoreView().getActiveLyricEditor();
        assertThat(editor).as("a lyric editor is open").isNotNull();

        return editor;
    }

    void assertEditorOn(ElementLocation location, String promise) {
        GuiActionRunner.execute(() -> {
            var expected = score.song().elementAt(location);
            assertThat(activeEditor().editedLyric().element()).as(promise).isSameAs(expected);
        });
    }

    /** Each line of the song with its lyrics and its line starts, in the notation of {@link LineStartNotation}. */
    List<String> lineStartNotation() {
        return AppDriver.readOnEventThread(() -> LineStartNotation.notation(score.song()));
    }

    String lyricNotationOfElement(ElementLocation location) {
        return lyricNotationOfLine(location.lineIndex()).get(location.elementIndex());
    }

    List<String> lyricNotationOfLine(int lineIndex) {
        return AppDriver.readOnEventThread(() -> LyricNotes.notation(score.song().getLine(lineIndex)));
    }
}
