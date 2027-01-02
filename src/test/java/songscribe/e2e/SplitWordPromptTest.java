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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The insertion and the deletion of a line that split a word ask first. Cancel changes nothing, and
 * Continue makes the edit and deletes the word in one undo step. Which words an edit splits is
 * unit-tested in {@code SplitWordsTest}.
 */
class SplitWordPromptTest extends E2ETest {

    private static final int LINE_COUNT = 2;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(app);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @Test
    void testInsertLineAsksAndContinueDeletesTheWordInOneUndoStep() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var cleanTitle = undo.cleanTitle();

        dialogs.pressButtonWithKey(insertALineAfterTheFirst(), Strings.BUTTON_CONTINUE);

        assertThat(score.lineCount()).as("the line is inserted").isEqualTo(LINE_COUNT + 1);
        assertNoLyricsOn(ScoreDriver.FIRST_LINE, "the line before");
        assertNoLyricsOn(ScoreDriver.SECOND_LINE + 1, "the line after");

        undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_INSERT_LINE, cleanTitle);
    }

    @Test
    void testCancelOfInsertLineChangesNothing() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var cleanTitle = undo.cleanTitle();

        dialogs.pressCancel(insertALineAfterTheFirst());

        assertThat(score.lineCount()).as("no line is inserted").isEqualTo(LINE_COUNT);
        undo.assertUnmodified(cleanTitle, "after Cancel");
    }

    @Test
    void testDeleteLineAsksAndContinueDeletesTheWordInOneUndoStep() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var cleanTitle = undo.cleanTitle();

        dialogs.pressButtonWithKey(
            deleteLine(ScoreDriver.SECOND_LINE, Strings.CONFIRM_DELETE_LINE_SPLITS_WORD_PREVIOUS), Strings.BUTTON_CONTINUE);

        assertThat(score.lineCount()).as("the line is deleted").isEqualTo(LINE_COUNT - 1);
        assertNoLyricsOn(ScoreDriver.FIRST_LINE, "the line before");

        undo.undo();

        assertThat(score.lineCount()).as("one Undo restores the line").isEqualTo(LINE_COUNT);
        undo.assertUnmodified(cleanTitle, "one Undo takes the deletion back");
    }

    @Test
    void testCancelOfDeleteLineChangesNothing() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var cleanTitle = undo.cleanTitle();

        dialogs.pressCancel(deleteLine(ScoreDriver.FIRST_LINE, Strings.CONFIRM_DELETE_LINE_SPLITS_WORD_NEXT));

        assertThat(score.lineCount()).as("no line is deleted").isEqualTo(LINE_COUNT);
        undo.assertUnmodified(cleanTitle, "after Cancel");
    }

    private JOptionPaneFixture insertALineAfterTheFirst() {
        score.selectLine(ScoreDriver.FIRST_LINE);

        var insertAfter = Strings.MENU_EDIT_INSERT_LINE_AFTER.get();
        var prompt = dialogs.awaitAlertFromMenu(insertAfter, item -> insertAfter.equals(item.getText()));
        assertThat(dialogs.messageOf(prompt)).isEqualTo(Strings.CONFIRM_INSERT_LINE_SPLITS_WORD.get());

        return prompt;
    }

    /** @param placeKey where the one word that the deletion splits stands */
    private JOptionPaneFixture deleteLine(int lineIndex, Strings.PlainKey placeKey) {
        score.selectLine(lineIndex);

        var prompt = dialogs.awaitAlertFromMenu(AppDriver.actions().deleteAction);
        assertThat(dialogs.messageOf(prompt))
            .isEqualTo(Strings.CONFIRM_DELETE_LINE_SPLITS_WORD.format(1, placeKey.get()));

        return prompt;
    }

    private void assertNoLyricsOn(int lineIndex, String description) {
        assertThat(lyrics.lyricNotationOfLine(lineIndex)).as(description).allMatch(String::isEmpty);
    }
}
