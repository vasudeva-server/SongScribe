/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe;

import java.io.File;
import java.net.URISyntaxException;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.EditRelay;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SongLoad;
import songscribe.io.SongFileLoader;
import songscribe.io.SongLoadResult;
import songscribe.layout.OpeningNoteOffsetLimits;

/**
 * The song fixtures in {@code src/test/resources/fixtures/}, named without their extension.
 * Loading one changes no process-global state, so an e2e test loads fixtures through this class
 * without taking on {@link UnitTest}'s setup, which replaces the reaction of the process to a
 * fatal error and installs the fonts and the look and feel.
 */
public final class Fixtures {

    private static final String FIXTURES_DIRECTORY = "fixtures";

    private static final String LEGACY_EXTENSION = ".mssw";

    private static final String MUSICXML_EXTENSION = ".musicxml";

    private Fixtures() {
    }

    /**
     * Resolves a legacy {@code .mssw} fixture. Only a test of the legacy reader itself calls this;
     * everything else goes through {@link #load}.
     */
    public static File legacyFile(String fixtureName) throws URISyntaxException {
        var file = resource(fixtureName, LEGACY_EXTENSION);

        if (file == null) {
            throw new IllegalArgumentException("Fixture not found: " + fixtureName);
        }

        return file;
    }

    /** The parsed song of a fixture, as {@link #load} reads it. */
    public static Song song(String fixtureName) throws URISyntaxException {
        return EditRelay.open(load(fixtureName));
    }

    /**
     * The file of a fixture. A MusicXML fixture wins over a legacy one of the same name, so a new
     * fixture is written in the current storage format and read back through the current reader.
     */
    public static File file(String fixtureName) throws URISyntaxException {
        var musicXmlFile = resource(fixtureName, MUSICXML_EXTENSION);

        return musicXmlFile != null ? musicXmlFile : legacyFile(fixtureName);
    }

    /**
     * Reads the {@linkplain #file file} of a fixture, with the change report its load produced.
     */
    public static SongLoad.LoadedSong load(String fixtureName) throws URISyntaxException {
        var result = loadFile(file(fixtureName));

        if (result instanceof SongLoadResult.Success success) {
            return success.loaded();
        }

        throw new IllegalStateException(
            "Fixture '" + fixtureName + "' failed to load: " + result, causeOf(result));
    }

    /** What the app's loader makes of {@code file}, at the line width of the test songs. */
    public static SongLoadResult loadFile(File file) {
        return SongFileLoader.load(file, SongFactory.TEST_LINE_WIDTH, new OpeningNoteOffsetLimits());
    }

    private static @Nullable Throwable causeOf(SongLoadResult result) {
        return switch (result) {
            case SongLoadResult.FileNotFound notFound -> notFound.cause();
            case SongLoadResult.UnreadableFile unreadable -> unreadable.cause();
            case SongLoadResult.DamagedLegacyDocument damaged -> damaged.cause();
            case SongLoadResult.NewerVersion newer -> newer.cause();
            case SongLoadResult.InvalidMusicXmlDocument invalid -> invalid.cause();
            case SongLoadResult.StrandedKeyChange stranded -> stranded.cause();
            case SongLoadResult.Success ignored -> null;
            case SongLoadResult.WrongSoftware ignored -> null;
            case SongLoadResult.UnsupportedExtension ignored -> null;
            case SongLoadResult.UnsupportedVersion ignored -> null;
        };
    }

    /** Every file of the fixtures directory, in name order. */
    public static List<File> allFiles() throws URISyntaxException {
        var url = Fixtures.class.getClassLoader().getResource(FIXTURES_DIRECTORY);

        if (url == null) {
            throw new IllegalStateException("The fixtures directory is missing from the test resources");
        }

        var files = new File(url.toURI()).listFiles();

        if (files == null) {
            throw new IllegalStateException("The fixtures resource is not a directory");
        }

        return Stream.of(files).sorted().toList();
    }

    /** Null when no fixture of that name has that extension. */
    private static @Nullable File resource(String fixtureName, String extension) throws URISyntaxException {
        var url = Fixtures.class.getClassLoader().getResource(FIXTURES_DIRECTORY + "/" + fixtureName + extension);

        if (url == null) {
            return null;
        }

        return new File(url.toURI());
    }
}
