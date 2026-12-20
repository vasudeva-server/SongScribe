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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import org.xml.sax.SAXException;

import songscribe.dom.RefusedSongException;
import songscribe.dom.SongLoad;

/**
 * Reads a MusicXML 4.0 document produced by {@link MusicXmlWriter} back into a song.
 *
 * <p>This is not a general MusicXML importer — it only handles SongScribe's own output.
 */
public final class MusicXmlReader {

    private MusicXmlReader() {}

    /**
     * Opening a file runs on the event dispatch thread, where the first open would otherwise stall
     * while the schema is compiled and the binding model is built.
     */
    public static void warmUp() {
        MusicXmlParser.warmUp();
    }

    /**
     * Refuses a file rather than load part of it, except that a mark the song cannot keep is
     * dropped and the rest is read: a span mark that does not pair or does not fit on one line, and
     * a lyric whose number names no script, are reported in the loaded song; a syllable or an
     * annotation with no text is dropped without a report. A retired accidental reads as its
     * replacement, and a hidden tempo is shown; each is reported. A caller tells the refusals apart
     * by their type; the user is shown one result for a damaged document.
     *
     * @throws IOException if the file cannot be read
     * @throws songscribe.io.DamagedDocumentException if the document is not well-formed or is
     *     damaged; if it lacks a value that every SongScribe that wrote MusicXML writes; if a value
     *     is one its domain type refuses; or if a note or a barline element comes before the first
     *     line
     * @throws songscribe.io.ForeignSoftwareException if another program wrote the document
     * @throws songscribe.io.UnsupportedVersionException if a SongScribe version that this program
     *     does not read wrote the document
     * @throws songscribe.io.NewerMajorVersionException if a SongScribe of a newer major version
     *     than this program wrote the document
     * @throws RefusedSongException if the document is well formed but states a song that the model
     *     cannot hold, as {@link SongLoad#run} states
     */
    public static SongLoad.LoadedSong read(File file)
        throws IOException, SAXException, RefusedSongException {
        return read(Files.readAllBytes(file.toPath()));
    }

    static SongLoad.LoadedSong read(byte[] document) throws SAXException, RefusedSongException {
        return SongMapper.map(MusicXmlParser.parse(document));
    }

}
