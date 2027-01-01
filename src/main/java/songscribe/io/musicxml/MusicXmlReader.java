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

import songscribe.dom.NoteOffsetLimits;
import songscribe.dom.PaperSize;
import songscribe.dom.RefusedSongException;
import songscribe.dom.SongLoad;
import songscribe.io.DamagedDocumentException;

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
     * Refuses a document rather than load part of it, except where the song cannot keep a mark as
     * the document states it:
     *
     * <ul>
     *   <li>A mark attached to notes is dropped when it is a span mark that does not pair or does
     *       not fit on one line, a mark on an element that cannot carry it, a second mark of one
     *       kind before one element, a direction mark that no element follows, or a tuplet whose
     *       ratio cannot be read. The notes stay, and each drop makes one entry in the loaded
     *       song's report.
     *   <li>A lyric whose number names no script is dropped, and each line that lost one is
     *       reported once.
     *   <li>A syllable or an annotation with blank text is dropped with no report.
     *   <li>A retired accidental reads as its replacement, and the load makes one entry for the
     *       whole song, naming no line.
     *   <li>A hidden tempo with no description is shown, and each line that held one is reported.
     *   <li>A tuplet whose ratio the document does not state keeps the ratio its beat gives, and is
     *       reported as updated.
     *   <li>A note whose offset {@code offsetLimits} limits takes the limited offset, and
     *       each such note is reported.
     *   <li>Page margins that are not legal are made legal, margins that are
     *       incomplete or contradictory become the default ones, and a line width that gives no legal
     *       margins is changed. Each change is reported.
     * </ul>
     *
     * <p>Before the first line, a document may hold only {@code <attributes>} that state no key,
     * and one {@code <direction>} that states the song's tempo.
     *
     * <p>A song that {@link MusicXmlWriter} wrote reads back with the same marks, with an equal page
     * setup, and with an empty report unless {@code offsetLimits} limits a note's offset.
     *
     * <p>A caller tells the refusals apart by their type; the user is shown one result for a
     * damaged document.
     *
     * @param unstatedPaper the paper of a document that states no page margins
     * @throws IOException if the file cannot be read
     * @throws DamagedDocumentException if the document is not well-formed; if, outside the drops
     *     above, it lacks a value that every SongScribe since {@link SoftwareProvenance#MIN_VERSION}
     *     writes, or states one that its domain type refuses; or if it holds before the first line
     *     anything that the paragraph above does not allow
     * @throws ForeignSoftwareException if another program wrote the document
     * @throws UnsupportedVersionException if a SongScribe version that this program does not read
     *     wrote the document
     * @throws NewerMajorVersionException if a SongScribe of a newer major version than this program
     *     wrote the document
     * @throws RefusedSongException if the document is well formed but states a song that the model
     *     cannot hold, as {@link SongLoad#run} states
     */
    public static SongLoad.LoadedSong read(File file, PaperSize unstatedPaper, NoteOffsetLimits offsetLimits)
        throws IOException, DamagedDocumentException, ForeignSoftwareException, UnsupportedVersionException,
        NewerMajorVersionException, RefusedSongException {
        return read(Files.readAllBytes(file.toPath()), unstatedPaper, offsetLimits);
    }

    /**
     * Reads a document already in memory, under the contract of
     * {@link #read(File, PaperSize, NoteOffsetLimits)} except for the {@code IOException},
     * which it never throws.
     */
    static SongLoad.LoadedSong read(byte[] document, PaperSize unstatedPaper, NoteOffsetLimits offsetLimits)
        throws DamagedDocumentException, ForeignSoftwareException, UnsupportedVersionException,
        NewerMajorVersionException, RefusedSongException {
        return SongMapper.map(MusicXmlParser.parse(document), unstatedPaper, offsetLimits);
    }

}
