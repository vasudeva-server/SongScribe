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

package songscribe.io.musicxml;

import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.LineRange;
import songscribe.dom.ReportedChange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.XmlFixtures.legacyLine;
import static songscribe.io.XmlFixtures.legacyNote;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.UNKNOWN_LYRIC_NUMBER;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.lyricNumbered;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * Each reader drops a lyric whose number names no script, opens the song, and reports the line that
 * lost the lyric once.
 */
class UnknownLyricNumberReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;

    static Stream<ReaderCase> readerCases() {
        var lyric = lyricNumbered(UNKNOWN_LYRIC_NUMBER);

        return ReaderCase.ofEachReader(
            scoreWithMeasureBody(middleCEighth(lyric)),
            legacyDocument("", legacyLine(
                "", legacyNote("CROTCHET", lyric), legacyNote("FINAL_DOUBLE_BARLINE"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("readerCases")
    void testALyricWhoseNumberNamesNoScriptIsDroppedAndReportedOnce(ReaderCase testCase, @TempDir Path directory)
        throws Exception {
        var result = testCase.read().from(directory);

        assertThat(result.song().getLine(FIRST_LINE_INDEX).getElement(0).getLyrics())
            .as("the song loads without the lyric")
            .isEmpty();
        assertThat(result.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.LYRICS_REMOVED,
            ChangeReason.General.LYRICS_OF_NO_SCRIPT,
            new LineRange(FIRST_LINE_INDEX, FIRST_LINE_INDEX)));
    }
}
