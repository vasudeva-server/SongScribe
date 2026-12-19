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

import java.util.Map;

import songscribe.dom.NoteValue;

/**
 * Bidirectional lookup table between a SongScribe {@link NoteValue} and its MusicXML
 * {@code <type>} token.
 */
final class NoteTypeMapping {

    static final String TYPE_WHOLE   = "whole";
    static final String TYPE_HALF    = "half";
    static final String TYPE_QUARTER = "quarter";
    static final String TYPE_EIGHTH  = "eighth";
    static final String TYPE_16TH    = "16th";
    static final String TYPE_32ND    = "32nd";

    // The forward direction is an exhaustive switch in typeToken(), so it needs no map and no
    // null branch.

    private static final Map<String, NoteValue> REVERSE_MAP = Map.of(
        TYPE_WHOLE,   NoteValue.WHOLE,
        TYPE_HALF,    NoteValue.HALF,
        TYPE_QUARTER, NoteValue.QUARTER,
        TYPE_EIGHTH,  NoteValue.EIGHTH,
        TYPE_16TH,    NoteValue.SIXTEENTH,
        TYPE_32ND,    NoteValue.THIRTY_SECOND
    );

    private NoteTypeMapping() {}

    static String typeToken(NoteValue value) {
        return switch (value) {
            case WHOLE -> TYPE_WHOLE;
            case HALF -> TYPE_HALF;
            case QUARTER -> TYPE_QUARTER;
            case EIGHTH -> TYPE_EIGHTH;
            case SIXTEENTH -> TYPE_16TH;
            case THIRTY_SECOND -> TYPE_32ND;
        };
    }

    /**
     * {@code typeToken} is already trimmed.
     *
     * @throws InvalidFormatException for a token that SongScribe does not write
     */
    static NoteValue noteValueForTypeToken(String typeToken) throws InvalidFormatException {
        var value = REVERSE_MAP.get(typeToken);

        if (value == null) {
            throw new InvalidFormatException("Unrecognised note type token: '" + typeToken + '\'');
        }

        return value;
    }
}
