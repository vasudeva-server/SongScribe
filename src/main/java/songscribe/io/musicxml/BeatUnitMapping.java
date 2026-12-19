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

import java.util.EnumSet;

import songscribe.dom.BeatUnit;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * Bidirectional lookup table between SongScribe {@link BeatUnit} values and
 * their MusicXML beat-unit representation: a type token ({@code <beat-unit>}
 * or {@code <metronome-type>}) plus a dot count ({@code <beat-unit-dot/>} or
 * {@code <metronome-dot/>}).
 */
final class BeatUnitMapping {

    private static final MusicXmlLookup<BeatUnit, BeatUnitEntry> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(BeatUnit.class), BeatUnitMapping::toMusicXml);

    private BeatUnitMapping() {}

    static BeatUnitEntry toMusicXml(BeatUnit unit) {
        return new BeatUnitEntry(
            NoteTypeMapping.toMusicXml(unit.noteValue()), unit.dotted() ? 1 : 0);
    }

    /**
     * @param token    the {@code <beat-unit>} or {@code <metronome-type>} text, trimmed
     * @param dotCount the number of {@code <beat-unit-dot/>} or {@code <metronome-dot/>} children
     * @param element  the {@code <beat-unit>} or {@code <metronome-type>} element that stated
     *                 {@code token}
     * @throws DamagedDocumentException for a token and dot count that no {@link BeatUnit} maps to
     */
    static BeatUnit fromMusicXml(String token, int dotCount, TagName element) throws DamagedDocumentException {
        return LOOKUP.read(new BeatUnitEntry(token, dotCount), element);
    }

    record BeatUnitEntry(String token, int dotCount) {}
}
