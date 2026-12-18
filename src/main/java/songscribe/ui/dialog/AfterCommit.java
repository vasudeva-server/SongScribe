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
 * What a dialog does once its controller has committed or removed.
 */
public enum AfterCommit {

    /**
     * The commit is done, or there was nothing to commit.
     */
    CLOSE,

    /**
     * The song refused the commit and is as it was, so the user can change the values.
     */
    STAY_OPEN;

    /**
     * @return {@link #CLOSE} when the song kept the edit, otherwise {@link #STAY_OPEN}
     */
    public static AfterCommit from(EditOutcome outcome) {
        return switch (outcome) {
            case ACCEPTED -> CLOSE;
            case REFUSED -> STAY_OPEN;
        };
    }
}
