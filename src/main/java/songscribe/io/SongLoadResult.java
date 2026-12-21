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

public sealed interface SongLoadResult permits
    SongLoadResult.Success,
    SongLoadResult.FileNotFound,
    SongLoadResult.IoError,
    SongLoadResult.DamagedLegacyDocument,
    SongLoadResult.NewerVersion,
    SongLoadResult.WrongSoftware,
    SongLoadResult.UnsupportedExtension,
    SongLoadResult.InvalidMusicXmlDocument,
    SongLoadResult.StrandedKeyChange,
    SongLoadResult.UnsupportedVersion {

    /**
     * @param format the format the song was read as
     */
    record Success(SongLoad.LoadedSong loaded, SongFormat format) implements SongLoadResult {}

    record FileNotFound(NoSuchFileException cause) implements SongLoadResult {}

    record IoError(IOException cause) implements SongLoadResult {}

    /**
     * The result for a {@code .mssw} document that cannot be read; a MusicXML document gives
     * {@link InvalidMusicXmlDocument} instead.
     */
    record DamagedLegacyDocument(Throwable cause) implements SongLoadResult {}

    record NewerVersion(SAXException cause) implements SongLoadResult {}

    record WrongSoftware(@Nullable String software) implements SongLoadResult {}

    /**
     * The result for a file whose extension SongScribe does not open.
     */
    record UnsupportedExtension(String extension) implements SongLoadResult {}

    /**
     * The result for a {@code .musicxml}/{@code .xml} document that SongScribe refuses for its
     * content. The alert names only the file; {@code cause} states what was refused, and its
     * location, for the log.
     */
    record InvalidMusicXmlDocument(Throwable cause) implements SongLoadResult {}

    record StrandedKeyChange(StrandedKeyChangeException cause) implements SongLoadResult {}

    /**
     * The file names SongScribe as its writer but carries a version
     * {@link songscribe.io.musicxml.SoftwareProvenance#check} refuses.
     */
    record UnsupportedVersion(String version) implements SongLoadResult {}
}
