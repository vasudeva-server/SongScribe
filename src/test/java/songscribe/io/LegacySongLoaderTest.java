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

package songscribe.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.SongFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.XmlFixtures.legacyLine;
import static songscribe.io.XmlFixtures.legacyNote;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.XmlFixtures.originalDocument;

/**
 * {@link SongFileLoader#load} on a {@code .mssw} file that cannot be read: it gives the result that
 * names the fault, never a crash and never an empty song.
 */
class LegacySongLoaderTest extends UnitTest {

    /**
     * A document that cannot be read.
     *
     * @param description the case, as the test's display name
     * @param document    the document's text
     * @param expected    the result type that names its fault
     */
    private record UnreadableCase(String description, String document, Class<? extends SongLoadResult> expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableCases")
    void testEachDocumentThatCannotBeReadGivesTheResultThatNamesItsFault(UnreadableCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve("unreadable.mssw");
        Files.writeString(file, testCase.document());

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH)).isInstanceOf(testCase.expected());
    }

    @Test
    void testAFileThatDoesNotExistIsAnIoError(@TempDir Path directory) {
        var file = directory.resolve("missing.mssw");

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH)).isInstanceOf(SongLoadResult.IoError.class);
    }

    static Stream<UnreadableCase> unreadableCases() {
        return Stream.of(
            new UnreadableCase("a document with no song element", "<?xml version=\"1.0\"?><other/>", SongLoadResult.ParseError.class),
            new UnreadableCase("a song element with no version attribute", "<?xml version=\"1.0\"?><song/>", SongLoadResult.ParseError.class),
            new UnreadableCase("a version with no period", songWithVersion("2"), SongLoadResult.ParseError.class),
            new UnreadableCase("a version that is not numbers", songWithVersion("a.b"), SongLoadResult.ParseError.class),
            new UnreadableCase("a version older than the first", songWithVersion("0.9"), SongLoadResult.ParseError.class),
            new UnreadableCase("a damaged unofficial-translation flag", legacyDocument("<unofficialTranslation>tru</unofficialTranslation>"), SongLoadResult.ParseError.class),
            new UnreadableCase("a lyric number that is no number", legacyDocument("", legacyLine("", legacyNote("NOTE", openTag("lyric", "number", "x") + closeTag("lyric")))), SongLoadResult.ParseError.class),
            new UnreadableCase("a note with no type in a later version", legacyDocument("", legacyLine("", openTag("note") + closeTag("note"))), SongLoadResult.ParseError.class),
            new UnreadableCase("a note with no type in version 1.0", originalDocument("", openTag("note") + closeTag("note")), SongLoadResult.ParseError.class),
            new UnreadableCase("a version newer than the program reads", songWithVersion("99.0"), SongLoadResult.NewerVersion.class));
    }

    private static String songWithVersion(String version) {
        return "<?xml version=\"1.0\"?><song version=\"" + version + "\"/>";
    }
}
