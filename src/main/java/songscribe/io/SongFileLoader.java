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
import songscribe.dom.NoteOffsetLimits;
import songscribe.dom.PaperSize;
import songscribe.dom.RefusedSongException;
import songscribe.dom.SamePitchGracePairException;
import songscribe.dom.SpeedOutOfRangeException;
import songscribe.dom.StrandedKeyChangeException;
import songscribe.io.musicxml.ForeignSoftwareException;
import songscribe.io.musicxml.MusicXmlReader;
import songscribe.io.musicxml.NewerMajorVersionException;
import songscribe.io.musicxml.UnsupportedVersionException;

/**
 * Opens a song file of any {@link SongFormat}.
 * <p>
 * Opening a file never writes to it: the caller decides whether to save, because rewriting here
 * would delete musical content from disk before the user had seen it.
 */
public final class SongFileLoader {

    private SongFileLoader() {}

    /**
     * @param unstatedPaper the paper of a song whose file states no page margins, as no {@code .mssw}
     *     document does; ignored for any other file
     * @return a result for every file: nothing the file holds makes this throw. The format is
     *     chosen by the file's extension, matched case-insensitively; any other extension, or
     *     none, gives {@link SongLoadResult.UnsupportedExtension} before the file is looked for.
     *     Either format can give {@link SongLoadResult.Success},
     *     {@link SongLoadResult.FileNotFound}, {@link SongLoadResult.UnreadableFile},
     *     {@link SongLoadResult.NewerVersion} and {@link SongLoadResult.StrandedKeyChange}.
     *     Beyond those:
     *     <ul>
     *     <li>{@code .mssw}: {@link SongLoadResult.DamagedLegacyDocument}.
     *     <li>{@code .musicxml} or {@code .xml}: {@link SongLoadResult.InvalidMusicXmlDocument},
     *         {@link SongLoadResult.WrongSoftware} and {@link SongLoadResult.UnsupportedVersion}.
     *         Who wrote the document is judged before its content: once the document up to the
     *         end of {@code <identification>} is well formed and its root element and MusicXML
     *         version pass, {@code WrongSoftware}, {@code UnsupportedVersion} and
     *         {@code NewerVersion} are given whatever the rest of the document holds.
     *     </ul>
     *     A reader that fails on a defect in this program, not in the file, gives the damaged
     *     result of its format: {@code DamagedLegacyDocument} or {@code InvalidMusicXmlDocument}.
     */
    public static SongLoadResult load(File file, PaperSize unstatedPaper, NoteOffsetLimits offsetLimits) {
        var format = SongFormat.of(file);

        if (format == null) {
            return new SongLoadResult.UnsupportedExtension(SongFormat.extensionOf(file));
        }

        return switch (format) {
            case LEGACY -> read(
                () -> loadLegacy(file, unstatedPaper, offsetLimits), SongLoadResult.DamagedLegacyDocument::new);
            case MUSICXML -> read(
                () -> loadMusicXml(file, unstatedPaper, offsetLimits), SongLoadResult.InvalidMusicXmlDocument::new);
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
                case SamePitchGracePairException _, ConflictingHostSyllableException _, SpeedOutOfRangeException _ ->
                    damaged.apply(e);
            };
        } catch (SAXException e) {
            return damaged.apply(e);
        } catch (NoSuchFileException e) {
            return new SongLoadResult.FileNotFound(e);
        } catch (IOException e) {
            return new SongLoadResult.UnreadableFile(e);
        } catch (RuntimeException | LinkageError e) {
            // A RuntimeException out of a reader or its load is a bug — for MusicXML most
            // plausibly a null read off the generated ProxyMusic graph, which NullAway cannot
            // check — and a LinkageError is a failed set-up of the MusicXML classes. Either is
            // reported as a damaged file, because taking the application down is the wrong answer
            // to a file the user merely tried to open.
            return damaged.apply(e);
        }
    }

    private static SongLoadResult loadLegacy(File file, PaperSize paper, NoteOffsetLimits offsetLimits)
        throws IOException, SAXException, RefusedSongException {
        try {
            return new SongLoadResult.Success(LegacySongLoader.read(file, paper, offsetLimits), SongFormat.LEGACY);
        } catch (SongIO.NewerVersionException e) {
            return new SongLoadResult.NewerVersion(e);
        }
    }

    private static SongLoadResult loadMusicXml(File file, PaperSize unstatedPaper, NoteOffsetLimits offsetLimits)
        throws IOException, DamagedDocumentException, RefusedSongException {
        try {
            return new SongLoadResult.Success(
                MusicXmlReader.read(file, unstatedPaper, offsetLimits), SongFormat.MUSICXML);
        } catch (ForeignSoftwareException e) {
            return new SongLoadResult.WrongSoftware(e.software());
        } catch (UnsupportedVersionException e) {
            return new SongLoadResult.UnsupportedVersion(e.version());
        } catch (NewerMajorVersionException e) {
            return new SongLoadResult.NewerVersion(e);
        }
    }
}
