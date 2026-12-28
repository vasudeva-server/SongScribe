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

package songscribe.ui.component.score;

import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;

/**
 * The interaction that a press on a line belongs to, with what the press leaves for it. The click
 * that follows the press belongs to the same interaction.
 */
public sealed interface Press {

    /** The line does not act on the press, so nothing acts on its click. */
    record Refused() implements Press { }

    /** The press places a grace note, or is refused as one. */
    record GraceNote() implements Press { }

    /** The press is for the host of a grace note that waits for one. */
    record Host() implements Press { }

    /** The press is for a pending placement. */
    record Placement() implements Press { }

    /** A press that no entry or placement takes. */
    sealed interface Ordinary extends Press { }

    /** The press leaves nothing for its click. */
    record Plain() implements Ordinary { }

    /** A Shift press on an element of the line that holds the selected range. */
    record Extension(StaffElement target) implements Ordinary { }

    /** The press started a pitch drag on {@code note}, which the drag can delete from its line. */
    record NoteDrag(NoteElement note) implements Ordinary { }
}
