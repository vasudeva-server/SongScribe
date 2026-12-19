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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.FileExtensions;
import songscribe.dom.RefusedSongException;
import songscribe.dom.Ss;
import songscribe.io.musicxml.ForeignSoftwareException;
import songscribe.io.musicxml.InvalidFormatException;
import songscribe.io.musicxml.MusicXmlReader;
import songscribe.io.musicxml.UnsupportedVersionException;
import songscribe.util.FileUtils;

/**
 * Routes an open request to the correct reader based on file extension.
 * <p>
 * Opening a file never writes to it: the caller decides whether to save, because rewriting here
 * would delete musical content from disk before the user had seen it.
 */
public final class SongFileLoader {

    private static final Logger LOG = LoggerFactory.getLogger(SongFileLoader.class);

    private SongFileLoader() {}

    /**
     * @param lineWidth the line width of a song whose document states none
     * @return by the file's extension, matched case-insensitively:
     *     <ul>
     *     <li>{@code .mssw}: {@link SongLoadResult.Success}; {@link SongLoadResult.NewerVersion}
     *         for a document whose version is newer than this program reads;
     *         {@link SongLoadResult.StrandedKeyChange}; {@link SongLoadResult.ParseError} for a
     *         document that is not well formed, has no {@code <song>} or {@code <composition>}
     *         element, has no readable {@code version} attribute on that element, holds a value
     *         damaged beyond reading, has a speed out of range, or has a syllable on the host of a
     *         paired grace note that conflicts with the lyric of the grace note;
     *         {@link SongLoadResult.IoError} when the file cannot be read.
     *     <li>{@code .musicxml} or {@code .xml}: {@link SongLoadResult.Success};
     *         {@link SongLoadResult.InvalidFileFormat} for a root element other than
     *         {@code <score-partwise>}, or a MusicXML version that is missing, unparseable or
     *         older than the one this program writes; otherwise, whatever the content,
     *         {@link SongLoadResult.WrongSoftware} for a document another program wrote and
     *         {@link SongLoadResult.UnsupportedVersion} for one written by a SongScribe version
     *         this program does not read; {@link SongLoadResult.InvalidFileFormat} for a
     *         note or a syllable in a form that a SongScribe song cannot hold, whose detail names
     *         the value for more dots than {@link songscribe.dom.Dots} has, a pitch off the staff
     *         grid or an unknown note type, and names the element for an absent note type or an
     *         unknown kind of syllable;
     *         {@link SongLoadResult.StrandedKeyChange};
     *         {@link SongLoadResult.ParseError} for a document that is not well formed, holds a
     *         value damaged beyond reading, has a speed out of range, or has a syllable on the host
     *         of a paired grace note that conflicts with the lyric of the grace note;
     *         {@link SongLoadResult.IoError} when the file cannot be read.
     *     <li>any other extension, or none: {@link SongLoadResult.UnsupportedFileFormat}, naming
     *         the extension.
     *     </ul>
     *     A reader that fails on a defect in this program, not in the file, gives
     *     {@link SongLoadResult.ParseError}.
     */
    public static SongLoadResult load(File file, Ss lineWidth) {
        try {
            if (FileUtils.hasExtension(file, FileExtensions.SONGWRITER)) {
                return loadLegacy(file, lineWidth);
            }

            if (FileUtils.hasExtension(file, FileExtensions.MUSICXML, FileExtensions.XML)) {
                return loadMusicXml(file, lineWidth);
            }
        } catch (RefusedSongException e) {
            return SongLoadResult.refused(file, e);
        } catch (SAXException e) {
            return new SongLoadResult.ParseError(file, e);
        } catch (IOException e) {
            return new SongLoadResult.IoError(file, e);
        } catch (RuntimeException e) {
            // A RuntimeException out of a reader or its load is a bug — for MusicXML most
            // plausibly a null read off the generated ProxyMusic graph, which NullAway cannot
            // check. It is logged with its stack trace so the bug stays findable, and reported as
            // a damaged file, because taking the application down is the wrong answer to a file
            // the user merely tried to open.
            LOG.error("Unexpected failure reading file '{}'", file.getName(), e);
            return new SongLoadResult.ParseError(file, new SAXException("Unexpected reader failure", e));
        }

        return new SongLoadResult.UnsupportedFileFormat(file, FileUtils.getExtension(file.getName()));
    }

    private static SongLoadResult loadLegacy(File file, Ss lineWidth)
        throws IOException, SAXException, RefusedSongException {
        try {
            return new SongLoadResult.Success(LegacySongLoader.read(file, lineWidth));
        } catch (SongIO.NewerVersionException e) {
            return new SongLoadResult.NewerVersion(file, e);
        }
    }

    private static SongLoadResult loadMusicXml(File file, Ss lineWidth)
        throws IOException, SAXException, RefusedSongException {
        try {
            return new SongLoadResult.Success(MusicXmlReader.read(file, lineWidth));
        } catch (ForeignSoftwareException e) {
            return new SongLoadResult.WrongSoftware(file, e.software());
        } catch (UnsupportedVersionException e) {
            return new SongLoadResult.UnsupportedVersion(file, e.version());
        } catch (InvalidFormatException e) {
            return new SongLoadResult.InvalidFileFormat(file, e.detail());
        }
    }
}
