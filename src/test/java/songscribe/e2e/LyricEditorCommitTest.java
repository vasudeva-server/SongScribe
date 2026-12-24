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
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.Script;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;
import songscribe.ui.action.NewAction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the lyric editor writes when Enter commits text that reaches it by a paste, past the keys
 * the editor handles itself, and what happens to the typed text when a command replaces or prints
 * the song or the editor loses the focus.
 */
class LyricEditorCommitTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @Test
    void testAPastedNoBreakSpaceCommittedWithEnterErasesTheLyric() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        var note = SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.FIRST_NOTE);
        assertThat(lyrics.lyricNotationOfElement(note)).as("the note holds a syllable before the paste")
            .isEqualTo(LyricEditorDriver.SYLLABLE);

        lyrics.openLyricEditorOn(note);
        GuiActionRunner.execute(() -> {
            var editor = lyrics.activeEditor();
            editor.selectAll();
            editor.replaceSelection("\u00A0");
        });
        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));

        assertThat(GuiActionRunner.execute(
            () -> score.song().elementAt(note).getLyricForScript(Script.LATIN)))
            .as("a pasted no-break space committed with Enter erases the lyric")
            .isNull();
    }

    @Test
    void testNewAsksToSaveASyllableThatIsStillInTheEditor() {
        typeASyllableOnTheNoteWithoutOne();
        assertThat(GuiActionRunner.execute(() -> score.scoreView().getUndoHistory().isModified()))
            .as("the song has no other change")
            .isFalse();

        var question = dialogs.awaitAlertFromMenu("File > New", item -> item.getAction() instanceof NewAction);
        question.requireTitle(Strings.get(Strings.CONFIRM_TITLE_SAVE_CHANGES));
        dialogs.pressButton(question, Strings.get(Strings.BUTTON_DONT_SAVE));
    }

    @Test
    void testPrintJudgesTheSongWithTheSyllableThatIsStillInTheEditor() {
        typeASyllableOnTheNoteWithoutOne();

        var alert = dialogs.awaitAlertFromMenu(Actions.PRINT_ACTION);

        assertThat(dialogs.messageOf(alert))
            .as("the typed syllable leaves the song with no error, so Print is not refused")
            .isEqualTo(Strings.get(Strings.ALERT_PRINT_NOT_IMPLEMENTED));
        alert.okButton().click();
        app.robot().waitForIdle();
    }

    @Test
    void testTheScoreKeysWorkAfterTheEditorLosesTheFocus() {
        typeASyllableOnTheNoteWithoutOne();

        app.clickMenuItem(Actions.FOCUS_SCORE_ACTION);

        assertTheEditIsOverAndTheScoreKeysWork();
    }

    @Test
    void testTheScoreKeysWorkAfterASwitchToAnotherApplicationWithTheEditorOpen() {
        typeASyllableOnTheNoteWithoutOne();

        app.switchToOtherApplicationAndBack();

        assertTheEditIsOverAndTheScoreKeysWork();
    }

    private void typeASyllableOnTheNoteWithoutOne() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        lyrics.openLyricEditorOn(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC));
        lyrics.type(LyricEditorDriver.SYLLABLE);
    }

    private void assertTheEditIsOverAndTheScoreKeysWork() {
        var note = SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC);
        assertThat(GuiActionRunner.execute(() -> score.scoreView().getActiveLyricEditor()))
            .as("the loss of the focus closes the lyric editor")
            .isNull();
        assertThat(lyrics.lyricNotationOfElement(note)).as("the loss of the focus writes the syllable")
            .isEqualTo(LyricEditorDriver.SYLLABLE);

        score.selectNote(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.FIRST_NOTE));
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));

        GuiActionRunner.execute(() -> {
            var expected = score.song().elementAt(note);
            assertThat(score.scoreView().getSingleSelectedElement())
                .as("the Right arrow key selects the next note")
                .isSameAs(expected);
        });
    }
}
