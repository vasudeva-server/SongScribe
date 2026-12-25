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
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;

import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import songscribe.dom.NoteOffsetLimits;
import songscribe.dom.LineWidth;
import songscribe.dom.RefusedSongException;
import songscribe.dom.SongLoad;
import songscribe.dom.StoredLayout;

/**
 * Reads an {@code .mssw} document into a song.
 *
 * <p>The document can state that the user moved a mark. The distance is ignored, so
 * each mark stands where layout puts it.
 */
public final class LegacySongLoader {


    private LegacySongLoader() {}

    public static SongLoad.LoadedSong read(File file, LineWidth lineWidth, NoteOffsetLimits offsetLimits)
        throws IOException, SAXException, RefusedSongException {
        try (var source = new FileInputSource(file)) {
            return read(source, lineWidth, offsetLimits);
        }
    }

    public static SongLoad.LoadedSong read(InputSource source, LineWidth lineWidth, NoteOffsetLimits offsetLimits)
        throws IOException, SAXException, RefusedSongException {
        SAXParser parser;

        try {
            parser = HardenedXmlFactories.newHardenedSaxFactory().newSAXParser();
        } catch (ParserConfigurationException e) {
            throw new SAXException("Failed to create SAX parser", e);
        }

        return SongLoad.<SAXException, IOException>run(StoredLayout.ofNewSong(lineWidth), offsetLimits, song -> {
            var reader = new SongIO.DocumentReader(song);
            parser.parse(source, reader);

            return reader.finishBuild();
        });
    }
}
