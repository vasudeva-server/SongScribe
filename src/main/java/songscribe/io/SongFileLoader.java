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
import java.nio.file.NoSuchFileException;
import java.util.function.Function;

import org.xml.sax.SAXException;

import songscribe.dom.ConflictingHostSyllableException;
import songscribe.dom.LineWidth;
import songscribe.dom.RefusedSongException;
import songscribe.dom.SpeedOutOfRangeException;
import songscribe.dom.StrandedKeyChangeException;
import songscribe.io.musicxml.ForeignSoftwareException;
import songscribe.io.musicxml.MusicXmlReader;
import songscribe.io.musicxml.NewerMajorVersionException;
import songscribe.io.musicxml.UnsupportedVersionException;
import songscribe.util.FileUtils;

/**
 * Opens a song file of any {@link SongFormat}.
 * <p>
 * Opening a file never writes to it: the caller decides whether to save, because rewriting here
 * would delete musical content from disk before the user had seen it.
 */
public final class SongFileLoader {

    private SongFileLoader() {}

    /**
     * @param lineWidth the line width of a {@code .mssw} song, whose document states none; ignored
     *     for a MusicXML document
     * @return a result for every file: nothing the file holds makes this throw. By the file's
     *     extension, matched case-insensitively:
     *     <ul>
     *     <li>{@code .mssw}: {@link SongLoadResult.Success}; {@link SongLoadResult.NewerVersion}
     *         for a document whose version is newer than this program reads;
     *         {@link SongLoadResult.StrandedKeyChange}; {@link SongLoadResult.DamagedLegacyDocument} for a
     *         document that is not well formed, has no {@code <song>} or {@code <composition>}
     *         element, has no readable {@code version} attribute on that element, holds a value
     *         damaged beyond reading, has a speed out of range, or has a syllable on the host of a
     *         paired grace note that conflicts with the lyric of the grace note;
     *         {@link SongLoadResult.FileNotFound} when the file does not exist;
     *         {@link SongLoadResult.IoError} when it cannot be read for another reason.
     *     <li>{@code .musicxml} or {@code .xml}: {@link SongLoadResult.Success};
     *         {@link SongLoadResult.InvalidMusicXmlDocument} for every document SongScribe refuses for
     *         its content: one that is not well formed, has the wrong root element or MusicXML
     *         version, holds a value damaged beyond reading, or states something a SongScribe
     *         song cannot hold or that SongScribe never writes;
     *         {@link SongLoadResult.WrongSoftware} for a document another program wrote,
     *         {@link SongLoadResult.UnsupportedVersion} for one written by a SongScribe version
     *         this program does not read, and {@link SongLoadResult.NewerVersion} for one written
     *         by a SongScribe of a newer major version; {@link SongLoadResult.StrandedKeyChange};
     *         {@link SongLoadResult.FileNotFound} when the file does not exist;
     *         {@link SongLoadResult.IoError} when it cannot be read for another reason. Who wrote the document
     *         is judged before its content: once the document up to the end of
     *         {@code <identification>} is well formed and its root element and MusicXML version
     *         pass, {@code WrongSoftware}, {@code UnsupportedVersion} and {@code NewerVersion} are
     *         given whatever the rest of the document holds.
     *     <li>any other extension, or none: {@link SongLoadResult.UnsupportedExtension}, naming
     *         the extension.
     *     </ul>
     *     A reader that fails on a defect in this program, not in the file, gives the result of
     *     a damaged document of its format: {@link SongLoadResult.DamagedLegacyDocument} for {@code .mssw},
     *     {@link SongLoadResult.InvalidMusicXmlDocument} for MusicXML.
     */
    public static SongLoadResult load(File file, LineWidth lineWidth) {
        var format = SongFormat.of(file);

        if (format == null) {
            return new SongLoadResult.UnsupportedExtension(FileUtils.getExtension(file.getName()));
        }

        return switch (format) {
            case LEGACY -> read(() -> loadLegacy(file, lineWidth), SongLoadResult.DamagedLegacyDocument::new);
            case MUSICXML -> read(() -> loadMusicXml(file), SongLoadResult.InvalidMusicXmlDocument::new);
        };
    }

    @FunctionalInterface
    private interface SongRead {
        SongLoadResult read() throws IOException, SAXException, RefusedSongException;
    }

    /**
     * @param damaged the result of a document of this format that SongScribe refuses for its
     *     content
     */
    private static SongLoadResult read(SongRead songRead, Function<Throwable, SongLoadResult> damaged) {
        try {
            return songRead.read();
        } catch (RefusedSongException e) {
            return switch (e) {
                case StrandedKeyChangeException stranded -> new SongLoadResult.StrandedKeyChange(stranded);
                case ConflictingHostSyllableException _, SpeedOutOfRangeException _ -> damaged.apply(e);
            };
        } catch (SAXException e) {
            return damaged.apply(e);
        } catch (NoSuchFileException e) {
            return new SongLoadResult.FileNotFound(e);
        } catch (IOException e) {
            return new SongLoadResult.IoError(e);
        } catch (RuntimeException | LinkageError e) {
            // A RuntimeException out of a reader or its load is a bug — for MusicXML most
            // plausibly a null read off the generated ProxyMusic graph, which NullAway cannot
            // check — and a LinkageError is a failed set-up of the MusicXML classes. Either is
            // reported as a damaged file, because taking the application down is the wrong answer
            // to a file the user merely tried to open.
            return damaged.apply(e);
        }
    }

    private static SongLoadResult loadLegacy(File file, LineWidth lineWidth)
        throws IOException, SAXException, RefusedSongException {
        try {
            return new SongLoadResult.Success(LegacySongLoader.read(file, lineWidth), SongFormat.LEGACY);
        } catch (SongIO.NewerVersionException e) {
            return new SongLoadResult.NewerVersion(e);
        }
    }

    private static SongLoadResult loadMusicXml(File file)
        throws IOException, DamagedDocumentException, RefusedSongException {
        try {
            return new SongLoadResult.Success(MusicXmlReader.read(file), SongFormat.MUSICXML);
        } catch (ForeignSoftwareException e) {
            return new SongLoadResult.WrongSoftware(e.software());
        } catch (UnsupportedVersionException e) {
            return new SongLoadResult.UnsupportedVersion(e.version());
        } catch (NewerMajorVersionException e) {
            return new SongLoadResult.NewerVersion(e);
        }
    }
}
