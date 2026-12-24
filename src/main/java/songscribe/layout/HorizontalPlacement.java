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

package songscribe.layout;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElement;

/**
 * Where the columns of one line stand after its spacing is solved.
 *
 * @param pinnedElement the bar that stands at the end of the staff, or in front of the accidentals
 *                      there, whatever the gap before it; {@code null} when the gaps place every
 *                      element, as they do on each line that overflows the staff
 */
record HorizontalPlacement(HorizontalNudges nudges, StaffFit staffFit, @Nullable StaffElement pinnedElement) {}
