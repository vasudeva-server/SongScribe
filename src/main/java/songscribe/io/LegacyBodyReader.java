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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

import songscribe.dom.LineDraft;
import songscribe.dom.PendingMarks;
import songscribe.dom.RecordedChange;
import songscribe.dom.Song;
import songscribe.dom.Tempo;
import songscribe.font.DocumentFonts;

/**
 * Reads the body of one {@code .mssw} document: the elements of the song that hold elements of
 * their own. Every other element of the song is a leaf tag, which the body reader leaves to its
 * caller. The answers about the content are complete once the parse is.
 */
abstract sealed class LegacyBodyReader permits OriginalBodyReader, LaterBodyReader {

    protected final Song song;
    protected final ReaderChanges changes;
    protected final TempoIO.TempoReader tempoReader = new TempoIO.TempoReader();

    private final LegacyVersion version;
    private final List<LineDraft> lines = new ArrayList<>();
    private @Nullable Tempo songTempo = null;

    protected LegacyBodyReader(LegacyVersion version, Song song, ReaderChanges changes) {
        this.version = version;
        this.song = song;
        this.changes = changes;
    }

    static LegacyBodyReader forVersion(LegacyVersion version, Song song, ReaderChanges changes) {
        return version.isOriginal()
            ? new OriginalBodyReader(version, song, changes)
            : new LaterBodyReader(version, song, changes);
    }

    /**
     * @return whether the element is part of the body
     */
    abstract boolean startElement(String qName, Attributes attributes) throws SAXException;

    /**
     * @return whether the element is part of the body
     */
    abstract boolean endElement(String qName) throws SAXException;

    /**
     * @return whether the text is part of the body
     */
    abstract boolean characters(char[] ch, int start, int length);

    /**
     * @param report gets each change that is made to a size that the document states
     */
    abstract DocumentFonts fonts(Consumer<? super RecordedChange> report);

    abstract PendingMarks pendingMarks();

    final LegacyVersion version() {
        return version;
    }

    /**
     * Empty when the document has no line.
     */
    final List<LineDraft> lines() {
        return Collections.unmodifiableList(lines);
    }

    /**
     * {@code null} when the document states no tempo for the song.
     */
    final @Nullable Tempo songTempo() {
        return songTempo;
    }

    protected final void addLine(LineDraft line) {
        lines.add(line);
    }

    /**
     * @param tempo the tempo that {@link #tempoReader} read last
     */
    protected final void acceptSongTempo(Tempo tempo) {
        songTempo = tempo;

        if (tempoReader.shownHiddenMetronome()) {
            changes.songTempoShown();
        }
    }
}
