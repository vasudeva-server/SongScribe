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

package songscribe.ui.component;

import songscribe.Strings;
import songscribe.dom.Line;
import songscribe.dom.LineStarts;
import songscribe.dom.StaffElementRun.EffectiveRange;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;

/**
 * Tells the user what happens to the places at which a line of the lyrics begins ({@link LineStarts}).
 */
final class LineStartPrompt {

    private LineStartPrompt() {
    }

    /**
     * Call after the edit, because the message says what the edit did.
     */
    static void tellOfLoss() {
        warn(Strings.ALERT_LINE_START);
    }

    /**
     * Call before the modification bracket of the edit opens, and before every other question.
     *
     * @param range what the deletion takes
     * @return whether the deletion must not be made, because it takes the barline that a line start
     *     needs; the user has then been told why
     */
    static boolean refuseBarlineDeletion(Line line, EffectiveRange range) {
        if (!line.leavesLineStartWithoutBar(range)) {
            return false;
        }

        warn(Strings.ALERT_LINE_START_BARLINE);

        return true;
    }

    private static void warn(Strings.PlainKey messageKey) {
        OptionDialogs.showWarningMessage(
            null, Strings.ALERT_TITLE_LINE_START, LocalizedMessage.of(messageKey));
    }
}
