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
package songscribe.dom;

/**
 * A document in which a glissando joins a grace note to a host that sounds the same pitch, as
 * {@link NoteElement#soundsSamePitchAs} defines it. A glissando cannot join two such notes, and a
 * paired grace note cannot stand without its glissando, so the document is damaged.
 */
public final class SamePitchGracePairException extends RefusedSongException {

    /**
     * @param location the first such grace note, in song order
     */
    SamePitchGracePairException(ElementLocation location) {
        super(
            "a glissando joins a grace note to a note of the same pitch at line " + location.lineNumber() +
            ", element " + location.elementNumber());
    }
}
