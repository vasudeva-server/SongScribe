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
package songscribe.io.musicxml;

import java.util.IdentityHashMap;
import java.util.Map;

import org.audiveris.proxymusic.Note;

import songscribe.dom.StaffElement;
import songscribe.error.RuntimeError;

/**
 * The {@code <note>} that each element of the song wrote, recorded by {@link NoteBuilder}. Elements
 * are matched by identity: {@code StaffElement} defines no {@code equals}/{@code hashCode}, and
 * value equality would collide equivalent rests and attach a span to the wrong note.
 */
final class BuildIndex {

    private final Map<StaffElement, Note> notes = new IdentityHashMap<>();

    void record(StaffElement element, Note note) {
        notes.put(element, note);
    }

    /**
     * Every note and rest writes a {@code <note>}, so asking for any other element, or for an element
     * not yet built, is a defect of the caller.
     */
    Note noteOf(StaffElement element) {
        var note = notes.get(element);

        if (note == null) {
            throw RuntimeError.exit("The " + element.getType() + " element wrote no <note>");
        }

        return note;
    }
}
