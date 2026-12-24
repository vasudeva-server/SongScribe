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

package songscribe.io;

import java.io.File;
import java.io.IOException;

import songscribe.dom.Song;
import songscribe.io.musicxml.MusicXmlWriter;
import songscribe.util.FileUtils;

/**
 * Saves a {@link Song} to a file as MusicXML, the only format SongScribe writes.
 */
public final class SongFileWriter {

    private SongFileWriter() {}

    /**
     * @param file the file to write, which need not exist; a symbolic link stands for the file that
     *             it points to
     * @throws IOException when the song cannot be written as MusicXML, {@code file} is read-only, or
     *                     the write fails
     * @effects {@code file} holds the whole song, and nothing else
     * @effects {@code file} and its folder are otherwise left as {@link FileUtils#replaceContent}
     *          promises, on success and on failure; a song that cannot be written as MusicXML
     *          changes neither
     */
    public static void write(Song song, File file) throws IOException {
        FileUtils.replaceContent(file.toPath(), musicXml(song));
    }

    private static byte[] musicXml(Song song) throws IOException {
        try {
            return MusicXmlWriter.toMusicXml(song);
        } catch (RuntimeException | LinkageError e) {
            // JAXB does not confine itself to JAXBException: a graph it cannot serialize surfaces as
            // a ClassCastException from deep inside the runtime. A failed one-time set-up of the
            // MusicXML classes arrives as a LinkageError: ExceptionInInitializerError on the first
            // call, NoClassDefFoundError on every later one. Either must reach the user as a failed
            // save, never as an uncaught error.
            throw new IOException("The song cannot be written as MusicXML", e);
        }
    }
}
