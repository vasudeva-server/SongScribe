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
package songscribe.ui.dialog;

import songscribe.dom.EditOutcome;

/**
 * Whether a dialog closes after a removal, or after an OK whose values were not refused by
 * {@link DialogController#validate}.
 */
public enum AfterCommit implements SubmitOutcome {

    /**
     * The user has nothing more to do in the dialog. This is also the answer to an OK that changed
     * nothing.
     */
    CLOSE,

    /**
     * The song refused the edit and is as it was, so the user can change the values.
     */
    STAY_OPEN;

    public static AfterCommit from(EditOutcome outcome) {
        return switch (outcome) {
            case ACCEPTED -> CLOSE;
            case REFUSED -> STAY_OPEN;
        };
    }
}
