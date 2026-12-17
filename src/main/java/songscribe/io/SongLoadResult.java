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

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.xml.sax.SAXException;

import songscribe.dom.ConflictingHostSyllableException;
import songscribe.dom.RefusedSongException;
import songscribe.dom.SongLoad;
import songscribe.dom.SpeedOutOfRangeException;
import songscribe.dom.StrandedKeyChangeException;

public sealed interface SongLoadResult permits SongLoadResult.Success, SongLoadResult.Failure {

    record Success(SongLoad.LoadedSong loaded) implements SongLoadResult {}

    sealed interface Failure extends SongLoadResult permits
            SongLoadResult.IoError,
            SongLoadResult.ParseError,
            SongLoadResult.NewerVersion,
            SongLoadResult.WrongSoftware,
            SongLoadResult.UnsupportedFileFormat,
            SongLoadResult.InvalidFileFormat,
            SongLoadResult.StrandedKeyChange,
            SongLoadResult.UnsupportedVersion {
        File file();
    }

    record IoError(File file, IOException cause) implements Failure {}

    record ParseError(File file, SAXException cause) implements Failure {}

    record NewerVersion(File file, SongIO.NewerVersionException cause) implements Failure {}

    record WrongSoftware(File file, @Nullable String software) implements Failure {}

    /**
     * The result for a file whose extension SongScribe does not open.
     */
    record UnsupportedFileFormat(File file, String extension) implements Failure {}

    /**
     * The result for a {@code .musicxml}/{@code .xml} or {@code .mssw} document that cannot be
     * read as this program's format.
     */
    record InvalidFileFormat(File file, String detail) implements Failure {}

    record StrandedKeyChange(File file, StrandedKeyChangeException cause) implements Failure {}

    /**
     * The file names SongScribe as its writer but carries a version
     * {@link songscribe.io.musicxml.SoftwareProvenance#check} refuses.
     */
    record UnsupportedVersion(File file, String version) implements Failure {}

    /**
     * Every refusal except a stranded key change gives {@link ParseError}, so the user sees a damaged
     * file.
     *
     * @param log gets what is wrong, and where, as an error for a {@link ParseError}
     */
    static Failure refused(Logger log, File file, RefusedSongException cause) {
        return switch (cause) {
            case StrandedKeyChangeException stranded -> new StrandedKeyChange(file, stranded);
            case ConflictingHostSyllableException _, SpeedOutOfRangeException _ ->
                new ParseError(file, DocumentValidation.corrupt(log, "Corrupt document: {}", cause.getMessage()));
        };
    }
}
