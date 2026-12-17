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
package songscribe.ui.component;

import java.util.List;

import songscribe.Strings;
import songscribe.dom.Line;
import songscribe.dom.Song;
import songscribe.dom.SplitWords;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;

/**
 * Asks the user to confirm the insertion or the deletion of a line that splits a word, because the
 * edit deletes that word.
 *
 * <p>Ask before the modification bracket of the edit opens. Each method answers {@code false} when
 * the user canceled, and the edit must not be made. Nothing is asked when the edit splits no word.
 */
final class SplitWordPrompt {

    private static final int CANCEL_OPTION = 0;
    private static final int CONTINUE_OPTION = 1;

    private SplitWordPrompt() {
    }

    static boolean confirmInsertion(Song song, int index) {
        return SplitWords.ofLineInsertion(song, index).place() == null
            || confirm(Strings.CONFIRM_TITLE_INSERT_LINE, Strings.CONFIRM_INSERT_LINE_SPLITS_WORD);
    }

    static boolean confirmDeletion(Line line) {
        var place = SplitWords.ofLineDeletion(line).place();

        if (place == null) {
            return true;
        }

        return confirm(Strings.CONFIRM_TITLE_DELETE_LINE, switch (place) {
            case END_OF_PREVIOUS_LINE -> Strings.CONFIRM_DELETE_LINE_SPLITS_WORD_PREVIOUS;
            case START_OF_NEXT_LINE -> Strings.CONFIRM_DELETE_LINE_SPLITS_WORD_NEXT;
            case BOTH -> Strings.CONFIRM_DELETE_LINE_SPLITS_WORD_BOTH;
        });
    }

    private static boolean confirm(String titleKey, String messageKey) {
        var choice = new OptionDialogs.Choice(
            titleKey,
            new LocalizedMessage(messageKey),
            OptionDialogs.MessageType.QUESTION,
            List.of(Strings.get(Strings.BUTTON_CANCEL), Strings.get(Strings.BUTTON_CONTINUE)),
            CONTINUE_OPTION
        );

        return OptionDialogs.showChoiceDialog(null, choice) == CONTINUE_OPTION;
    }
}
