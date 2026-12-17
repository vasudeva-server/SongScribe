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
package songscribe.e2e;

import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The insertion and the deletion of a line that split a word ask first. Cancel changes nothing, and
 * Continue makes the edit and deletes the word in one undo step. Which words an edit splits is
 * unit-tested in {@code SplitWordsTest}.
 */
class SplitWordPromptTest extends E2ETest {

    private static final int SECOND_LINE = ScoreDriver.FIRST_LINE + 1;

    private static final int LINE_COUNT = 2;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @Test
    void testInsertLineAsksAndContinueDeletesTheWordInOneUndoStep() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var cleanTitle = undo.cleanTitle();

        answer(insertALineAfterTheFirst(), Strings.BUTTON_CONTINUE);

        assertThat(lineCount()).as("the line is inserted").isEqualTo(LINE_COUNT + 1);
        assertNoLyricsOn(ScoreDriver.FIRST_LINE, "the line before");
        assertNoLyricsOn(SECOND_LINE + 1, "the line after");

        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_INSERT_LINE, cleanTitle);
    }

    @Test
    void testCancelOfInsertLineChangesNothing() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var cleanTitle = undo.cleanTitle();

        answer(insertALineAfterTheFirst(), Strings.BUTTON_CANCEL);

        assertThat(lineCount()).as("no line is inserted").isEqualTo(LINE_COUNT);
        undo.assertUnmodified(cleanTitle, "after Cancel");
    }

    @Test
    void testDeleteLineAsksAndContinueDeletesTheWordInOneUndoStep() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var cleanTitle = undo.cleanTitle();

        answer(
            deleteLine(SECOND_LINE, Strings.CONFIRM_DELETE_LINE_SPLITS_WORD_PREVIOUS), Strings.BUTTON_CONTINUE);

        assertThat(lineCount()).as("the line is deleted").isEqualTo(LINE_COUNT - 1);
        assertNoLyricsOn(ScoreDriver.FIRST_LINE, "the line before");

        undo.undo();

        assertThat(lineCount()).as("one Undo restores the line").isEqualTo(LINE_COUNT);
        undo.assertUnmodified(cleanTitle, "one Undo takes the deletion back");
    }

    @Test
    void testCancelOfDeleteLineChangesNothing() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var cleanTitle = undo.cleanTitle();

        answer(
            deleteLine(ScoreDriver.FIRST_LINE, Strings.CONFIRM_DELETE_LINE_SPLITS_WORD_NEXT), Strings.BUTTON_CANCEL);

        assertThat(lineCount()).as("no line is deleted").isEqualTo(LINE_COUNT);
        undo.assertUnmodified(cleanTitle, "after Cancel");
    }

    private JOptionPaneFixture insertALineAfterTheFirst() {
        selectLine(ScoreDriver.FIRST_LINE);

        var insertAfter = Strings.get(Strings.MENU_SONG_LINE_AFTER);
        var prompt = dialogs.awaitAlertFromMenu(insertAfter, item -> insertAfter.equals(item.getText()));
        assertThat(dialogs.messageOf(prompt)).isEqualTo(Strings.get(Strings.CONFIRM_INSERT_LINE_SPLITS_WORD));

        return prompt;
    }

    private JOptionPaneFixture deleteLine(int lineIndex, String messageKey) {
        selectLine(lineIndex);

        var prompt = dialogs.awaitAlertFromMenu(Actions.DELETE_ACTION);
        assertThat(dialogs.messageOf(prompt)).isEqualTo(Strings.get(messageKey));

        return prompt;
    }

    private void selectLine(int lineIndex) {
        score.enterSelectMode();
        app.clickAt(score.staffHeaderPoint(lineIndex));
    }

    private void answer(JOptionPaneFixture prompt, String buttonKey) {
        dialogs.pressButton(prompt, Strings.get(buttonKey));
    }

    private void assertNoLyricsOn(int lineIndex, String description) {
        assertThat(lyrics.lyricNotationOfLine(lineIndex)).as(description).allMatch(String::isEmpty);
    }

    private int lineCount() {
        return AppDriver.readOnEventThread(() -> score.song().lineCount());
    }
}
