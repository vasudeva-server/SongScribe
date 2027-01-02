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

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

import songscribe.dom.PendingMarks;
import songscribe.dom.RecordedChange;
import songscribe.dom.Song;
import songscribe.font.DocumentFonts;

/**
 * The body of a document of any version after 1.0: the lines, each with its own notes and marks,
 * the view block, which states the fonts, and the tempo of the song.
 */
final class LaterBodyReader extends LegacyBodyReader {

    private static final String XML_LINES = "lines";
    private static final String XML_VIEW = "view";

    private final LineIO.LineReader lineReader;
    private final ViewIO.ViewReader viewReader = new ViewIO.ViewReader();

    private @Nullable Block openBlock = null;

    LaterBodyReader(LegacyVersion version, Song song, ReaderChanges changes) {
        super(version, song, changes);
        lineReader = new LineIO.LineReader(song, changes);
    }

    @Override
    boolean startElement(String qName, Attributes attributes) throws SAXException {
        switch (openBlock) {
            case LINES -> lineReader.startElement11(qName, attributes);
            case VIEW -> viewReader.startElement11(qName);
            case TEMPO -> tempoReader.startElement11(qName);
            case null -> {
                switch (qName) {
                    case XML_LINES -> openBlock = Block.LINES;
                    case XML_VIEW -> openBlock = Block.VIEW;
                    case TempoIO.XML_TEMPO -> {
                        openBlock = Block.TEMPO;
                        tempoReader.startElement11(qName);
                    }
                    default -> {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    @Override
    boolean endElement(String qName) throws SAXException {
        if (qName.equals(XML_LINES) || qName.equals(XML_VIEW)) {
            openBlock = null;
            return true;
        }

        switch (openBlock) {
            case LINES -> {
                var line = lineReader.endElement11(qName);

                if (line != null) {
                    addLine(line);
                }
            }
            case VIEW -> viewReader.endElement11(qName);
            case TEMPO -> {
                var tempo = tempoReader.endElement11(qName);

                if (tempo != null) {
                    openBlock = null;
                    acceptSongTempo(tempo);
                }
            }
            case null -> {
                return false;
            }
        }

        return true;
    }

    @Override
    boolean characters(char[] ch, int start, int length) {
        switch (openBlock) {
            case LINES -> lineReader.characters(ch, start, length);
            case VIEW -> viewReader.characters(ch, start, length);
            case TEMPO -> tempoReader.characters(ch, start, length);
            case null -> {
                return false;
            }
        }

        return true;
    }

    @Override
    DocumentFonts fonts(Consumer<? super RecordedChange> report) {
        return viewReader.getDocumentFonts(report);
    }

    @Override
    PendingMarks pendingMarks() {
        return lineReader.pendingMarks();
    }

    private enum Block {
        LINES,
        VIEW,
        TEMPO,
    }
}
