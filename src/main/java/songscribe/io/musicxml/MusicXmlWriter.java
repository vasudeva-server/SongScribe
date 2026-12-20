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

    /**
     * Builds the binding model that the first {@link #toMusicXml(Song)} would otherwise build on
     * the event dispatch thread, so call it from a background thread.
     */
    public static void warmUp() {
        MusicXmlSerializer.warmUp();
    }

    /**
     * The copyright year and the encoding date come from the system clock in the default time zone.
     * Throws an unchecked exception when the song cannot be written as MusicXML.
     *
     * @return the bytes of the file, in UTF-8
     */
    public static byte[] toMusicXml(Song song) {
        return toMusicXml(song, Clock.systemDefaultZone());
    }

    /**
     * Throws an unchecked exception when the song cannot be written as MusicXML.
     *
     * @param clock the source of the copyright year and the encoding date of the document
     * @return the bytes of the file, in UTF-8
     */
    public static byte[] toMusicXml(Song song, Clock clock) {
        return MusicXmlSerializer.marshal(ScorePartwiseBuilder.build(song, clock));
    }
}
