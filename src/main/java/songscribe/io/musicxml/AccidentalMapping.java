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

import org.audiveris.proxymusic.AccidentalValue;
import org.jspecify.annotations.Nullable;

import songscribe.dom.Accidental;

/**
 * Bidirectional lookup between SongScribe {@link Accidental} values and
 * their MusicXML {@code <accidental>} glyph.
 *
 * <p>Every {@link Accidental} has a glyph, and {@link #forValue} is its exact inverse.
 */
final class AccidentalMapping {

    private static final Map<AccidentalValue, Accidental> REVERSE_MAP = Map.of(
        AccidentalValue.NATURAL,      Accidental.NATURAL,
        AccidentalValue.FLAT,         Accidental.FLAT,
        AccidentalValue.SHARP,        Accidental.SHARP,
        AccidentalValue.FLAT_FLAT,    Accidental.DOUBLE_FLAT,
        AccidentalValue.DOUBLE_SHARP, Accidental.DOUBLE_SHARP
    );

    /**
     * The glyphs that SongScribe wrote for the retired natural-flat and natural-sharp, which a
     * file of those versions still holds.
     */
    private static final Map<AccidentalValue, Accidental> RETIRED_MAP = Map.of(
        AccidentalValue.NATURAL_FLAT,  Accidental.FLAT,
        AccidentalValue.NATURAL_SHARP, Accidental.SHARP
    );

    private AccidentalMapping() {}

    static AccidentalValue forAccidental(Accidental accidental) {
        return switch (accidental) {
            case NATURAL -> AccidentalValue.NATURAL;
            case FLAT -> AccidentalValue.FLAT;
            case SHARP -> AccidentalValue.SHARP;
            case DOUBLE_FLAT -> AccidentalValue.FLAT_FLAT;
            case DOUBLE_SHARP -> AccidentalValue.DOUBLE_SHARP;
        };
    }

    /**
     * Returns {@code null} for a glyph that SongScribe does not write.
     */
    static @Nullable Accidental forValue(AccidentalValue value) {
        return REVERSE_MAP.get(value);
    }

    /**
     * Returns {@code null} for a glyph that SongScribe never wrote.
     */
    static @Nullable Accidental forRetiredValue(AccidentalValue value) {
        return RETIRED_MAP.get(value);
    }
}
