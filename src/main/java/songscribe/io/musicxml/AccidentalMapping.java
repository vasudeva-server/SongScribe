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
import java.util.Map;

import org.audiveris.proxymusic.AccidentalValue;

import songscribe.dom.Accidental;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * Bidirectional lookup between SongScribe {@link Accidental} values and
 * their MusicXML {@code <accidental>} glyph.
 */
final class AccidentalMapping {

    private static final MusicXmlLookup<Accidental, AccidentalValue> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(Accidental.class), AccidentalMapping::toMusicXml);

    /** The glyphs that earlier SongScribe versions wrote for the retired natural-flat and natural-sharp. */
    private static final Map<AccidentalValue, Accidental> RETIRED_MAP = Map.of(
        AccidentalValue.NATURAL_FLAT,  Accidental.FLAT,
        AccidentalValue.NATURAL_SHARP, Accidental.SHARP
    );

    private AccidentalMapping() {}

    static AccidentalValue toMusicXml(Accidental accidental) {
        return switch (accidental) {
            case NATURAL -> AccidentalValue.NATURAL;
            case FLAT -> AccidentalValue.FLAT;
            case SHARP -> AccidentalValue.SHARP;
            case DOUBLE_FLAT -> AccidentalValue.FLAT_FLAT;
            case DOUBLE_SHARP -> AccidentalValue.DOUBLE_SHARP;
        };
    }

    /**
     * The accidental that {@code value} stands for, whether SongScribe writes the glyph now or
     * wrote it in an earlier version.
     *
     * @invariant a natural-flat reads as a flat and a natural-sharp as a sharp, and
     *     {@link #isRetired} is {@code true} for each: a natural-flat cancels an earlier double
     *     flat, so the note sounds as a single flat, and a natural-sharp likewise
     * @throws DamagedDocumentException for a glyph that no SongScribe version wrote
     */
    static Accidental fromMusicXml(AccidentalValue value) throws DamagedDocumentException {
        var retired = RETIRED_MAP.get(value);

        if (retired != null) {
            return retired;
        }

        return LOOKUP.read(value, new TagName(MusicXmlTags.ACCIDENTAL));
    }

    static boolean isRetired(AccidentalValue value) {
        return RETIRED_MAP.containsKey(value);
    }
}
