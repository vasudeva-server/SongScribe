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

import java.io.IOException;
import java.nio.file.NoSuchFileException;

import org.jspecify.annotations.Nullable;
import org.xml.sax.SAXException;

import songscribe.dom.SongLoad;
import songscribe.dom.StrandedKeyChangeException;

/**
 * What opening a song file gave: the song, or the reason the file was not opened. Every result
 * but {@link Success} means that no song was opened.
 */
public sealed interface SongLoadResult permits
    SongLoadResult.Success,
    SongLoadResult.FileNotFound,
    SongLoadResult.UnreadableFile,
    SongLoadResult.DamagedLegacyDocument,
    SongLoadResult.NewerVersion,
    SongLoadResult.WrongSoftware,
    SongLoadResult.UnsupportedExtension,
    SongLoadResult.InvalidMusicXmlDocument,
    SongLoadResult.StrandedKeyChange,
    SongLoadResult.UnsupportedVersion {

    /**
     * The song the file holds, as read.
     *
     * @param format the format the file was read as
     */
    record Success(SongLoad.LoadedSong loaded, SongFormat format) implements SongLoadResult {}

    /**
     * The file does not exist. A file that exists but cannot be read is {@link UnreadableFile}.
     */
    record FileNotFound(NoSuchFileException cause) implements SongLoadResult {}

    /**
     * The file exists but cannot be read, for example for want of permission.
     */
    record UnreadableFile(IOException cause) implements SongLoadResult {}

    /**
     * The {@code .mssw} document cannot be read: it is not well formed, has no {@code <song>} or
     * {@code <composition>} element, has no readable {@code version} attribute on that element,
     * has a {@code version} older than the first {@code .mssw} version, holds a value damaged beyond
     * reading, has a speed out of range, has a glissando from a grace note to a note of the same
     * pitch, or has a syllable on the host of a paired grace note that conflicts with the lyric of
     * the grace note. A MusicXML document gives {@link InvalidMusicXmlDocument} instead.
     *
     * @param cause what was refused, or the defect in this program that stopped the read
     */
    record DamagedLegacyDocument(Throwable cause) implements SongLoadResult {}

    /**
     * The document, of either format, was written by a newer version of SongScribe than this
     * program reads; for MusicXML, one of a newer major version.
     */
    record NewerVersion(SAXException cause) implements SongLoadResult {}

    /**
     * The result for a MusicXML document that another program wrote.
     *
     * @param software the name of that program; null when the document names none, which a blank
     *     {@code <software>} also means
     */
    record WrongSoftware(@Nullable String software) implements SongLoadResult {}

    /**
     * The result for a file whose extension SongScribe does not open.
     */
    record UnsupportedExtension(String extension) implements SongLoadResult {}

    /**
     * The {@code .musicxml}/{@code .xml} document is refused for its content: it is not well
     * formed, has the wrong root element or MusicXML version, holds a value damaged beyond
     * reading, or states something a SongScribe song cannot hold or that SongScribe never writes.
     *
     * @param cause what was refused, and where in the document, or the defect in this program
     *     that stopped the read
     */
    record InvalidMusicXmlDocument(Throwable cause) implements SongLoadResult {}

    /**
     * The document holds a mid-line key change that restates the key already in effect, which a
     * song cannot hold.
     *
     * @param cause names the first line that holds one
     */
    record StrandedKeyChange(StrandedKeyChangeException cause) implements SongLoadResult {}

    /**
     * The file names SongScribe as its writer but carries a version this program does not read: not
     * a version number, or older than the first version that wrote MusicXML.
     *
     * @param version the version as the file states it
     */
    record UnsupportedVersion(String version) implements SongLoadResult {}
}
