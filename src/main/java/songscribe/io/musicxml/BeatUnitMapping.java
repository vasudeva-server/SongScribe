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

    static BeatUnitEntry entryFor(BeatUnit unit) {
        return new BeatUnitEntry(
            NoteTypeMapping.typeToken(unit.noteValue()), unit.dotted() ? 1 : 0);
    }

    /**
     * @param token    the {@code <beat-unit>} or {@code <metronome-type>} text, trimmed
     * @param dotCount the number of {@code <beat-unit-dot/>} or {@code <metronome-dot/>} children
     * @invariant for every {@link BeatUnit}, passing the token and dot count of its
     *     {@link #entryFor} returns that unit
     * @throws InvalidFormatException for a token and dot count that no {@link BeatUnit} maps to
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
