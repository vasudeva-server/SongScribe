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

import songscribe.dom.LyricsSource;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * Lookup table between a {@link LyricsSource} and the text of its
 * {@link MiscellaneousField#LYRICS_SOURCE} field.
 */
final class LyricsSourceMapping {

    private static final MusicXmlLookup<LyricsSource, String> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(LyricsSource.class), LyricsSourceMapping::toMusicXml);

    private LyricsSourceMapping() {}

    static String toMusicXml(LyricsSource source) {
        return switch (source) {
            case LYRICIST -> "LYRICIST";
            case TEXT -> "TEXT";
            case OTHER -> "OTHER";
        };
    }

    static LyricsSource fromMusicXml(String text) throws DamagedDocumentException {
        return LOOKUP.read(text, new TagName(MiscellaneousField.LYRICS_SOURCE.token()));
    }
}
