/*
 * SongScribe — a music notation application
 *
 * Copyright (C) 2006-present Himadri Music (https://github.com/vasudeva-server)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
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

import songscribe.Fixtures;
import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.EditRelay;
import songscribe.dom.SongNumber;
import songscribe.dom.SongTitle;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.legacyOneNoteDocument;
import static songscribe.io.XmlFixtures.musicXmlDocument;
import static songscribe.io.XmlFixtures.openTag;

/**
 * What the reader of each format makes of the number and the title of a song: the place from which
 * it takes the number, that the load reports a text there that is no song number, and what a file
 * whose song has no title that shows opens as.
 */
class SongHeaderTextReadTest extends UnitTest {

    private static final String NOT_A_NUMBER = "12a";

    private static final String MUSIC_XML_TITLE_TAG = "movement-title";

    private static final String SPACES = "   ";
    private static final String NO_BREAK_SPACE = "\u00A0";

    /**
     * A file that states {@link #NOT_A_NUMBER} as the number of its song.
     *
     * @param fileName its extension picks the reader
     */
    private record NumberedFileCase(String description, String fileName, String content) {

        @Override
        public String toString() {
            return description;
        }
    }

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

    static Stream<NumberedFileCase> numberedFileCases() {
        return Stream.of(
            new NumberedFileCase("a legacy document", "numbered.mssw",
                legacyOneNoteDocument(element("number", NOT_A_NUMBER))),
            new NumberedFileCase("a MusicXML document", "numbered.musicxml", numberedMusicXmlDocument()));
    }

    static Stream<UntitledFileCase> untitledFileCases() {
        return Stream.concat(
            casesOf("a legacy document", "untitled.mssw", SongIO.XML_TITLE, legacyOneNoteDocument("")),
            casesOf("a MusicXML document", "untitled.musicxml", MUSIC_XML_TITLE_TAG,
                musicXmlDocument(buildSong(line -> line.append(crotchet())))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numberedFileCases")
    void testATextThatIsNoSongNumberGivesNoNumberAndIsReported(NumberedFileCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve(testCase.fileName());
        Files.writeString(file, testCase.content());

        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOfSatisfying(SongLoadResult.Success.class, success -> {
                assertThat(EditRelay.open(success.loaded())
                    .getMetadata().number()).isEqualTo(SongNumber.NoNumber.INSTANCE);
                assertThat(reasonsReportedUnder(success.loaded().report(), ChangeHeading.SONG_NUMBER_REMOVED))
                    .containsExactly(new ChangeReason.NotASongNumber(NOT_A_NUMBER));
            });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("untitledFileCases")
    void testAFileWithNoTitleThatShowsOpensAsUntitledAndIsReported(UntitledFileCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve(testCase.fileName());
        Files.writeString(file, testCase.content());

        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOfSatisfying(SongLoadResult.Success.class, success -> {
                assertThat(EditRelay.open(success.loaded()).getMetadata().title()).isEqualTo(SongTitle.untitled());
                assertThat(reasonsReportedUnder(success.loaded().report(), ChangeHeading.SONG_TITLE_ADDED))
                    .containsExactly(ChangeReason.General.NO_SONG_TITLE);
            });
    }

    private static String numberedMusicXmlDocument() {
        var titleTag = openTag(MUSIC_XML_TITLE_TAG);

        return musicXmlDocument(buildSong(line -> line.append(crotchet())))
            .replace(titleTag, element("movement-number", NOT_A_NUMBER) + titleTag);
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
}
