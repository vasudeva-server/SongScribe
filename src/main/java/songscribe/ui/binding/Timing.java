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
package songscribe.ui.binding;

/** When a text control's property notifies. */
public enum Timing {
    /**
     * At each change of the text. One replacement that the user makes, such as typing over a
     * selection, can notify twice, the first time with the field empty. A {@code setText} notifies
     * once.
     */
    WHILE_TYPING,

    /** When the control loses focus, and at each {@code setText}, but not as the user types. */
    ON_COMMIT
}
