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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.SongFactory;
import songscribe.dom.SongTitle;
import songscribe.layout.OpeningBeamOffsetLimits;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.XmlFixtures.legacyLine;
import static songscribe.io.XmlFixtures.legacyNote;
import static songscribe.io.XmlFixtures.musicXmlDocument;

/** What the reader of each format makes of a file whose song has no title that shows. */
class SongTitleReadTest extends UnitTest {

    private static final String MUSIC_XML_TITLE_TAG = "movement-title";

    private static final String SPACES = "   ";
    private static final String NO_BREAK_SPACE = "\u00A0";

    /**
     * A file that states no title that shows.
     *
     * @param fileName its extension picks the reader
     */
    private record UntitledFileCase(String description, String fileName, String content) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<UntitledFileCase> untitledFileCases() {
        return Stream.concat(
            casesOf("a legacy document", "untitled.mssw", SongIO.XML_TITLE, legacyDocument(
                "", legacyLine("", legacyNote("CROTCHET"), legacyNote("FINAL_DOUBLE_BARLINE")))),
            casesOf("a MusicXML document", "untitled.musicxml", MUSIC_XML_TITLE_TAG,
                musicXmlDocument(buildSong(line -> line.append(crotchet())))));
    }

    /** @param document states the title of {@link SongTitle#untitled()} in {@code titleTag} */
    private static Stream<UntitledFileCase> casesOf(
        String format, String fileName, String titleTag, String document) {
        var statedTitle = element(titleTag, SongTitle.untitled().text());

        // A replacement that finds nothing would leave a titled document, and the case would fail.
        return Stream.of(
            new UntitledFileCase(format + " with no title element", fileName, document.replace(statedTitle, "")),
            new UntitledFileCase(
                format + " with an empty title", fileName, document.replace(statedTitle, element(titleTag, ""))),
            new UntitledFileCase(
                format + " with a title of spaces", fileName, document.replace(statedTitle, element(titleTag, SPACES))),
            new UntitledFileCase(
                format + " with a title of a no-break space", fileName,
                document.replace(statedTitle, element(titleTag, NO_BREAK_SPACE))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("untitledFileCases")
    void testAFileWithNoTitleThatShowsOpensAsUntitledAndIsReported(UntitledFileCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve(testCase.fileName());
        Files.writeString(file, testCase.content());

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH, new OpeningBeamOffsetLimits()))
            .isInstanceOfSatisfying(SongLoadResult.Success.class, success -> {
                assertThat(success.loaded().song().getMetadata().title()).isEqualTo(SongTitle.untitled());
                assertThat(reasonsReportedUnder(success.loaded().report(), ChangeHeading.SONG_TITLE_ADDED))
                    .containsExactly(ChangeReason.General.NO_SONG_TITLE);
            });
    }
}
