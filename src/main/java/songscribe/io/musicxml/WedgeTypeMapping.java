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

import org.audiveris.proxymusic.WedgeType;

import songscribe.dom.Hairpin;
import songscribe.dom.Hairpin.Kind;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * Bidirectional mapping between a {@link Hairpin}'s {@link Kind} and its MusicXML
 * {@code <wedge type>}.
 */
final class WedgeTypeMapping {

    private static final MusicXmlLookup<Kind, WedgeType> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(Kind.class), WedgeTypeMapping::toMusicXml);

    private WedgeTypeMapping() {}

    static WedgeType toMusicXml(Kind kind) {
        return switch (kind) {
            case Kind.CRESCENDO -> WedgeType.CRESCENDO;
            case Kind.DIMINUENDO -> WedgeType.DIMINUENDO;
        };
    }

    /**
     * @param wedgeType a type that starts a hairpin; the caller handles {@code stop} itself
     * @throws DamagedDocumentException for {@code stop} and {@code continue}, which no hairpin
     *     kind writes
     */
    static Kind fromMusicXml(WedgeType wedgeType) throws DamagedDocumentException {
        return LOOKUP.read(wedgeType, new TagName(MusicXmlTags.WEDGE));
    }
}
