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

import org.audiveris.proxymusic.StemValue;

import songscribe.dom.Direction;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * Bidirectional mapping between the direction of a stem and its MusicXML {@code <stem>} value.
 */
final class StemMapping {

    private static final MusicXmlLookup<Direction, StemValue> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(Direction.class), StemMapping::toMusicXml);

    private StemMapping() {}

    static StemValue toMusicXml(Direction direction) {
        return switch (direction) {
            case UP -> StemValue.UP;
            case DOWN -> StemValue.DOWN;
        };
    }

    /**
     * @throws DamagedDocumentException for {@code none} and {@code double}, which no stem writes
     */
    static Direction fromMusicXml(StemValue stemValue) throws DamagedDocumentException {
        return LOOKUP.read(stemValue, new TagName(MusicXmlTags.STEM));
    }
}
