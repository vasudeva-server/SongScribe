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
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.xml.sax.SAXException;

import songscribe.dom.ChangeReport;
import songscribe.dom.RefusedSongException;
import songscribe.dom.Song;
import songscribe.dom.SongLoad;
import songscribe.dom.SpeedOutOfRangeException;
import songscribe.dom.StrandedKeyChangeException;
import songscribe.font.DocumentFonts;

public sealed interface SongLoadResult permits SongLoadResult.Success, SongLoadResult.Failure {

    /**
     * A successfully loaded song, with what the loader reports about the load.
     */
    record Success(
        Song song, DocumentFonts fonts, List<LoadWarning> warnings, ChangeReport report
    ) implements SongLoadResult {

        // Defensive copy — the record's contract is immutability, and both readers
        // build the warning list incrementally before handing it over.
        public Success {
            warnings = List.copyOf(warnings);
        }

        public static Success loaded(SongLoad.LoadedSong<? extends ReaderBuild> loaded) {
            var built = loaded.built();
            return new Success(loaded.song(), built.fonts(), built.warnings(), loaded.report());
        }
    }

    sealed interface Failure extends SongLoadResult permits
            SongLoadResult.IoError,
            SongLoadResult.ParseError,
            SongLoadResult.NewerVersion,
            SongLoadResult.LineWidthTooLarge,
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

    record LineWidthTooLarge(File file, double actualInches, double maxInches) implements Failure {}

    record WrongSoftware(File file, @Nullable String software) implements Failure {

        // Single source of truth for this failure's message, shared with the
        // reader exception that produces it, so the wording cannot drift.
        public static String message(@Nullable String software) {
            return "File was not created by SongScribe (software: " + software + ')';
        }
    }

    /**
     * The result for a file whose extension SongScribe does not open.
     */
    record UnsupportedFileFormat(File file, String extension) implements Failure {

        public static String message(String extension) {
            return "Unsupported file type: " + extension;
        }
    }

    /**
     * The result for a {@code .musicxml}/{@code .xml} or {@code .mssw} document that cannot be
     * read as this program's format.
     */
    record InvalidFileFormat(File file, String detail) implements Failure {

        public static String message(String detail) {
            return "Invalid file format: " + detail;
        }
    }

    record StrandedKeyChange(File file, StrandedKeyChangeException cause) implements Failure {}

    /**
     * The file names SongScribe as its writer but carries a version
     * {@link songscribe.io.musicxml.SoftwareProvenance#check} refuses.
     */
    record UnsupportedVersion(File file, String version) implements Failure {}

    /**
     * A speed out of range gives {@link ParseError}, so the user sees a damaged file.
     *
     * @param log the reader's, which gets the place of a speed out of range as an error
     */
    static Failure refused(Logger log, File file, RefusedSongException cause) {
        return switch (cause) {
            case StrandedKeyChangeException stranded -> new StrandedKeyChange(file, stranded);
            case SpeedOutOfRangeException outOfRange ->
                new ParseError(file, DocumentValidation.corrupt(log, "Corrupt document: {}", outOfRange.getMessage()));
        };
    }

    default Song songOrThrow() throws IOException, SAXException, SongIO.NewerVersionException {
        return switch (this) {
            case Success s -> s.song();
            case IoError e -> throw e.cause();
            case ParseError e -> throw e.cause();
            case NewerVersion e -> throw e.cause();
            case LineWidthTooLarge e -> throw new IOException(
                "Line width " + e.actualInches() + " inches exceeds maximum " + e.maxInches() + " inches");
            case WrongSoftware e -> throw new IOException(WrongSoftware.message(e.software()));
            case UnsupportedFileFormat e -> throw new IOException(UnsupportedFileFormat.message(e.extension()));
            case InvalidFileFormat e -> throw new IOException(InvalidFileFormat.message(e.detail()));
            case StrandedKeyChange e -> throw new IOException(e.cause().getMessage(), e.cause());
            case UnsupportedVersion e -> throw new IOException(
                "Unsupported SongScribe version: " + e.version());
        };
    }
}
