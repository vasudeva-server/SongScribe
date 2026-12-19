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

import java.time.Clock;

import songscribe.dom.Song;

/**
 * Serializes a {@link Song} as MusicXML.
 */
public final class MusicXmlWriter {

    private MusicXmlWriter() {}

    /** The bytes of the file. */
    public static byte[] writeSong(Song song) {
        return writeSong(song, Clock.systemDefaultZone());
    }

    /**
     * The copyright year and the encoding date of the document come from {@code clock}.
     *
     * @return the bytes of the file
     */
    public static byte[] writeSong(Song song, Clock clock) {
        return MusicXmlSerializer.marshal(ScorePartwiseBuilder.build(song, clock));
    }
}
