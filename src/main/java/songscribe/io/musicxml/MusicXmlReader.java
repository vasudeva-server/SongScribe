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

import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import songscribe.dom.RefusedSongException;
import songscribe.dom.SongLoad;
import songscribe.dom.Ss;
import songscribe.io.FileInputSource;

/**
 * Reads a MusicXML 4.0 document produced by {@link MusicXmlWriter} back into a song.
 *
 * <p>This is not a general MusicXML importer — it only handles SongScribe's own output.
 */
public final class MusicXmlReader {

    private MusicXmlReader() {}

    /**
     * Opening a file runs on the event dispatch thread, where the first open would otherwise stall
     * while the binding model is built.
     */
    public static void warmUp() {
        MusicXmlParser.warmUp();
    }

    /**
     * When the document carries no {@code <defaults>} font block, the song's fonts are
     * {@link songscribe.font.DocumentFonts#defaultFonts()}.
     */
    public static SongLoad.LoadedSong read(InputSource source, Ss lineWidth)
        throws IOException, SAXException, RefusedSongException {
        return SongMapper.map(MusicXmlParser.parse(source), lineWidth);
    }

    public static SongLoad.LoadedSong read(File file, Ss lineWidth)
        throws IOException, SAXException, RefusedSongException {
        try (var source = new FileInputSource(file)) {
            return read(source, lineWidth);
        }
    }

}
