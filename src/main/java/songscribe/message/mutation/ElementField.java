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

package songscribe.message.mutation;

/**
 * A field of a staff element that a recorded write can change.
 */
public enum ElementField {
    SLIDE,
    PITCH,
    STEM,
    FERMATA,
    ACCIDENTAL,
    DOT_COUNT,
    ARTICULATION,
    DYNAMIC,
    METRONOME,
    ANNOTATION,
    LYRIC,

    /** Whether a line of the lyric text begins at a note. */
    LINE_PLACE,

    /**
     * The key of a key change. A modification that rewrites it must name this field, because the
     * keys that the following lines inherit are brought up to date only for a modification that
     * does, in an undo and a redo too.
     */
    KEY,

    /** The sideways offset the user gave an element. */
    USER_X_OFFSET;

    /**
     * A modification of this field changes the element's written duration. A new field must be
     * classified here, because a tuplet whose member changes its written duration no longer fills
     * its bracket and is removed.
     */
    public boolean affectsDuration() {
        return switch (this) {
            case DOT_COUNT -> true;
            case SLIDE, PITCH, STEM, FERMATA, ACCIDENTAL, ARTICULATION, DYNAMIC, METRONOME, ANNOTATION,
                 LYRIC, LINE_PLACE, KEY, USER_X_OFFSET -> false;
        };
    }

    /**
     * A change to this field can change which accidental is in force. A new field must be
     * classified here, because the chain walk decides the accidentals after a modification only of
     * a field that enters it.
     */
    public boolean entersAccidentalChain() {
        return switch (this) {
            case PITCH, ACCIDENTAL, KEY -> true;
            case SLIDE, STEM, FERMATA, DOT_COUNT, ARTICULATION, DYNAMIC, METRONOME, ANNOTATION, LYRIC,
                 LINE_PLACE, USER_X_OFFSET -> false;
        };
    }
}
