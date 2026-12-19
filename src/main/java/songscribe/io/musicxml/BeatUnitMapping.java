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

import java.util.HashMap;
import java.util.Map;

import songscribe.dom.BeatUnit;

/**
 * Bidirectional lookup table between SongScribe {@link BeatUnit} values and
 * their MusicXML beat-unit representation: a type token ({@code <beat-unit>}
 * or {@code <metronome-type>}) plus a dot count ({@code <beat-unit-dot/>} or
 * {@code <metronome-dot/>}).
 */
final class BeatUnitMapping {

    // Derived from the same token/dot derivation entryFor uses, so the two directions cannot
    // drift apart.

    private static final Map<BeatUnitEntry, BeatUnit> REVERSE_MAP = buildReverseMap();

    private BeatUnitMapping() {}

    private static Map<BeatUnitEntry, BeatUnit> buildReverseMap() {
        var reverse = new HashMap<BeatUnitEntry, BeatUnit>();

        for (var unit : BeatUnit.values()) {
            reverse.put(entryFor(unit), unit);
        }

        return Map.copyOf(reverse);
    }

    /**
     * Returns the MusicXML beat-unit representation for the given {@link BeatUnit}.
     *
     * @param unit the beat unit being written
     * @return the token naming the unit's note value, with one dot when the unit is dotted
     *     and none otherwise
     */
    static BeatUnitEntry entryFor(BeatUnit unit) {
        return new BeatUnitEntry(
            NoteTypeMapping.typeToken(unit.noteValue()), unit.dotted() ? 1 : 0);
    }

    /**
     * Returns the {@link BeatUnit} for the given MusicXML beat-unit token and dot count.
     *
     * @param token    the {@code <beat-unit>} or {@code <metronome-type>} text, already trimmed
     * @param dotCount the number of {@code <beat-unit-dot/>} or {@code <metronome-dot/>} children
     * @return the unit {@link #entryFor} maps to that token and dot count
     * @throws InvalidFormatException for a token and dot count that SongScribe does not write
     */
    static BeatUnit beatUnitFor(String token, int dotCount) throws InvalidFormatException {
        var unit = REVERSE_MAP.get(new BeatUnitEntry(token, dotCount));

        if (unit == null) {
            throw new InvalidFormatException(
                "Unrecognised beat unit: '" + token + "' with " + dotCount + " dot(s)");
        }

        return unit;
    }

    record BeatUnitEntry(String token, int dotCount) {}
}
