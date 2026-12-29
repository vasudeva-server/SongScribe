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

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.EditRelay;
import songscribe.dom.LineRange;
import songscribe.dom.Lyric;
import songscribe.dom.ReportedChange;
import songscribe.dom.Script;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.XmlFixtures.legacyLine;
import static songscribe.io.XmlFixtures.legacyNote;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.NEW_SYSTEM_PRINT;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SYLLABLE;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.UNKNOWN_LYRIC_NUMBER;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.lyricNumbered;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * Which script a {@code <lyric number>} names: a number that names a script loads as that script
 * and is written back with the same number. A lyric whose number names none is dropped by each
 * reader, the song opens, and the load's report names each line that lost a lyric once.
 *
 * <p>The numbers are written out rather than read from {@code LyricNumbers}: documents holding
 * them are already on disk, so a test that asked the production code which number means which
 * script would agree with a transposed pair.
 */
class LyricNumberReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;

    private static final int SECOND_LINE_INDEX = 1;

    /** One lyric number and the script it names. */
    private record NumberedScript(int number, Script script) {

        @Override
        public String toString() {
            return number + " is " + script;
        }
    }

    static Stream<NumberedScript> numberedScripts() {
        return Stream.of(
            new NumberedScript(1, Script.LATIN),
            new NumberedScript(2, Script.BENGALI)
        );
    }

    @Test
    void testEveryScriptHasANumberedCase() {
        var covered = numberedScripts().map(NumberedScript::script).toArray(Script[]::new);

        assertThat(covered).containsExactlyInAnyOrder(Script.values());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numberedScripts")
    void testALyricNumberLoadsAsItsScriptAndWritesBackWithTheSameNumber(NumberedScript numbered)
        throws Exception {
        var song = EditRelay.open(parseResult(scoreWithLyricNumbered(numbered.number())));

        var lyric = song.getLine(FIRST_LINE_INDEX).getElement(0).getLyricForScript(numbered.script());
        assertThat(lyric).as("the lyric loads as the script its number names")
            .isInstanceOfSatisfying(Lyric.Syllable.class, syllable -> assertThat(syllable.text().value()).isEqualTo(SYLLABLE));

        assertThat(writeToString(song))
            .as("the lyric is written back under its number")
            .containsPattern("<lyric[^>]*\\bnumber=\"" + numbered.number() + '"');
    }

    @Test
    void testEachLostLyricIsReportedOnItsOwnLine() throws Exception {
        var unknownLyric = lyricNumbered(UNKNOWN_LYRIC_NUMBER);

        var result = parseResult(scoreWithMeasureBody(
            middleCEighth(unknownLyric) + middleCEighth(unknownLyric)
                + NEW_SYSTEM_PRINT
                + middleCEighth(unknownLyric)));

        assertThat(result.report().changes())
            .extracting(ReportedChange::where)
            .containsExactlyInAnyOrder(
                new LineRange(FIRST_LINE_INDEX, FIRST_LINE_INDEX),
                new LineRange(SECOND_LINE_INDEX, SECOND_LINE_INDEX));
    }

    static Stream<ReaderCase> readerCases() {
        var lyric = lyricNumbered(UNKNOWN_LYRIC_NUMBER);

        return ReaderCase.ofEachReader(
            scoreWithMeasureBody(middleCEighth(lyric)),
            legacyDocument("", legacyLine(
                "", legacyNote("CROTCHET", lyric), legacyNote("FINAL_DOUBLE_BARLINE"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("readerCases")
    void testALyricWhoseNumberNamesNoScriptIsDroppedAndReportedOnce(ReaderCase testCase) throws Exception {
        var result = testCase.read().load();

        assertThat(EditRelay.open(result).getLine(FIRST_LINE_INDEX).getElement(0).getLyrics())
            .as("the song loads without the lyric")
            .isEmpty();
        assertThat(result.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.LYRICS_REMOVED,
            ChangeReason.General.LYRICS_OF_NO_SCRIPT,
            new LineRange(FIRST_LINE_INDEX, FIRST_LINE_INDEX)));
    }

    private static String scoreWithLyricNumbered(int number) {
        return scoreWithMeasureBody(middleCEighth(lyricNumbered(number)));
    }
}
