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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.StartingMark;
import songscribe.dom.TempoChangeAttachment;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;

/**
 * Asks the user what becomes of a tempo change or beat change that an edit would leave on the
 * song's first element.
 */
public final class StartingMarkPrompt {

    private static final int CANCEL_OPTION = 0;
    private static final int UPDATE_OPTION = 1;
    private static final int REMOVE_OPTION = 2;

    private StartingMarkPrompt() {
    }

    /**
     * Call this before the modification bracket of the edit opens, as the last question, so that
     * Cancel leaves nothing to reverse.
     *
     * @param startingMark what the edit would leave; {@code null} when it leaves no mark, and then
     *     nothing is asked
     * @return the step that completes the edit, to run in the open bracket after the edit's own
     *     changes; {@code null} when the user canceled, and the edit must not be made
     */
    public static @Nullable Runnable ask(@Nullable StartingMark startingMark) {
        if (startingMark == null) {
            return () -> {
            };
        }

        var choice = new OptionDialogs.Choice(
            Strings.CONFIRM_TITLE_STARTING_TEMPO,
            LocalizedMessage.of(
                Strings.CONFIRM_STARTING_TEMPO, new LocalizedMessage(markNameKey(startingMark.mark()))),
            OptionDialogs.MessageType.QUESTION,
            List.of(
                Strings.get(Strings.BUTTON_CANCEL),
                Strings.get(Strings.BUTTON_UPDATE),
                Strings.get(Strings.LABEL_BUTTON_REMOVE)),
            CANCEL_OPTION
        );

        return switch (OptionDialogs.showChoiceDialog(null, choice)) {
            case UPDATE_OPTION -> () -> startingMark.apply(StartingMark.Answer.UPDATE);
            case REMOVE_OPTION -> () -> startingMark.apply(StartingMark.Answer.REMOVE);
            // Cancel, and a window that was closed.
            default -> null;
        };
    }

    private static String markNameKey(MetronomeAttachment mark) {
        return switch (mark) {
            case TempoChangeAttachment _ -> Strings.CONFIRM_STARTING_TEMPO_TEMPO;
            case BeatChangeAttachment _ -> Strings.CONFIRM_STARTING_TEMPO_BEAT;
        };
    }
}
