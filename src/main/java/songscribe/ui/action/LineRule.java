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

package songscribe.ui.action;

/**
 * What a selected line does to whether an action is enabled. It takes precedence over the
 * action's {@link SelectionRequirement}.
 */
public enum LineRule {

    /**
     * A selected line is judged against the action's {@link SelectionRequirement} as no selected
     * element. Each {@link UIAction.Flag} still sees the elements of the line.
     */
    JUDGED_BY_COUNT,

    DISABLES,

    /** A selected line meets the action's requirement, whatever it is. */
    SATISFIES
}
