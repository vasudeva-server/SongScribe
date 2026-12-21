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
import songscribe.dom.SongNumber;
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
import static songscribe.io.XmlFixtures.openTag;

/**
 * The place from which the reader of each format takes the number of the song, and that the load
 * reports a text there that is no song number.
 */
class SongNumberReadTest extends UnitTest {

    private static final String NOT_A_NUMBER = "12a";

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

    static Stream<NumberedFileCase> numberedFileCases() {
        return Stream.of(
            new NumberedFileCase("a legacy document", "numbered.mssw", legacyDocument(
                element("number", NOT_A_NUMBER),
                legacyLine("", legacyNote("CROTCHET"), legacyNote("FINAL_DOUBLE_BARLINE")))),
            new NumberedFileCase("a MusicXML document", "numbered.musicxml", numberedMusicXmlDocument()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numberedFileCases")
    void testATextThatIsNoSongNumberGivesNoNumberAndIsReported(NumberedFileCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve(testCase.fileName());
        Files.writeString(file, testCase.content());

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH, new OpeningBeamOffsetLimits()))
            .isInstanceOfSatisfying(SongLoadResult.Success.class, success -> {
                assertThat(success.loaded().song().getMetadata().number()).isEqualTo(SongNumber.NoNumber.INSTANCE);
                assertThat(reasonsReportedUnder(success.loaded().report(), ChangeHeading.SONG_NUMBER_REMOVED))
                    .containsExactly(new ChangeReason.NotASongNumber(NOT_A_NUMBER));
            });
    }

    private static String numberedMusicXmlDocument() {
        var titleTag = openTag("movement-title");

        return musicXmlDocument(buildSong(line -> line.append(crotchet())))
            .replace(titleTag, element("movement-number", NOT_A_NUMBER) + titleTag);
    }
}
