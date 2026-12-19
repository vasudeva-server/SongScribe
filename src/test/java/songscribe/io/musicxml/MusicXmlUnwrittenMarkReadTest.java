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

import org.audiveris.proxymusic.AccidentalValue;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.audiveris.proxymusic.WedgeType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.NoteValue;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.beatChangeTo;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.invisibleBarline;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronome;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCWithType;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.threeNoteTuplet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.timeModification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.wedge;

/**
 * A file that holds a mark SongScribe never writes is refused, and no song is made from it. The
 * corpus is one document for each such mark, beside the same document with a mark that SongScribe
 * does write, which the reader accepts: a refusal that the document reaches only because it is
 * malformed elsewhere would prove nothing.
 */
class MusicXmlUnwrittenMarkReadTest extends UnitTest {

    /** A beat unit that no SongScribe beat unit is written as. */
    private static final String UNWRITTEN_BEAT_UNIT = "64th";

    private static final String WRITTEN_TEMPO_UNIT = NoteTypeMapping.typeToken(NoteValue.QUARTER);
    private static final String WRITTEN_BEAT_CHANGE_UNIT = NoteTypeMapping.typeToken(NoteValue.EIGHTH);
    private static final String PER_MINUTE = "92";
    private static final String WRITTEN_NOTE_TYPE = NoteTypeMapping.typeToken(NoteValue.EIGHTH);
    private static final String UNWRITTEN_NOTE_TYPE = UNWRITTEN_BEAT_UNIT;
    private static final String TRIPLET_ACTUAL_NOTES = "3";
    private static final String TRIPLET_NORMAL_NOTES = "2";
    private static final String BEAT_UNIT_DOT = "<beat-unit-dot/>";

    private static final String WRITTEN_ENDING_START_NUMBER = EndingNumber.FIRST.token();
    private static final String WRITTEN_ENDING_STOP_NUMBER = EndingNumber.SECOND.token();
    private static final String UNWRITTEN_ENDING_NUMBER = "3";

    /**
     * @param writtenBody the measure body with a mark that SongScribe writes
     * @param unwrittenBody the same body with the mark replaced by one that it never writes
     */
    private record UnwrittenMarkCase(String description, String writtenBody, String unwrittenBody) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<UnwrittenMarkCase> unwrittenMarkCases() {
        return Stream.of(
            new UnwrittenMarkCase("an accidental glyph",
                accidentalBody(AccidentalValue.SHARP), accidentalBody(AccidentalValue.QUARTER_SHARP)),
            new UnwrittenMarkCase("a barline style",
                barlineBody(BarStyle.LIGHT_HEAVY), barlineBody(BarStyle.DASHED)),
            new UnwrittenMarkCase("a hairpin of type continue",
                hairpinBody(WedgeType.CRESCENDO), hairpinBody(WedgeType.CONTINUE)),
            new UnwrittenMarkCase("a volta ending numbered other than 1 or 2",
                endingBody(WRITTEN_ENDING_START_NUMBER), endingBody(UNWRITTEN_ENDING_NUMBER)),
            new UnwrittenMarkCase("a tempo change with an unknown beat unit",
                tempoBody(WRITTEN_TEMPO_UNIT, ""), tempoBody(UNWRITTEN_BEAT_UNIT, "")),
            new UnwrittenMarkCase("a tempo change with a dot count that no beat unit has",
                tempoBody(WRITTEN_TEMPO_UNIT, BEAT_UNIT_DOT), tempoBody(WRITTEN_TEMPO_UNIT, BEAT_UNIT_DOT + BEAT_UNIT_DOT)),
            new UnwrittenMarkCase("a beat change with an unknown beat unit",
                beatChangeBody(WRITTEN_BEAT_CHANGE_UNIT), beatChangeBody(UNWRITTEN_BEAT_UNIT)),
            new UnwrittenMarkCase("a note with an unknown note type",
                middleCWithType(WRITTEN_NOTE_TYPE), middleCWithType(UNWRITTEN_NOTE_TYPE)),
            new UnwrittenMarkCase("a time modification with an unknown normal type",
                tripletBody(WRITTEN_NOTE_TYPE), tripletBody(UNWRITTEN_NOTE_TYPE))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unwrittenMarkCases")
    void testAFileWithAMarkThatSongScribeNeverWritesIsRefused(UnwrittenMarkCase testCase) {
        assertThatCode(() -> parse(scoreWithMeasureBody(testCase.writtenBody()))).doesNotThrowAnyException();

        assertThatExceptionOfType(InvalidFormatException.class)
            .isThrownBy(() -> parse(scoreWithMeasureBody(testCase.unwrittenBody())));
    }

    /** Three eighths under one tuplet bracket, each stating {@code normalType} in its time modification. */
    private static String tripletBody(String normalType) {
        return threeNoteTuplet(timeModification(TRIPLET_ACTUAL_NOTES, TRIPLET_NORMAL_NOTES, normalType));
    }

    private static String accidentalBody(AccidentalValue glyph) {
        return middleCEighth(element("accidental", glyph.value()));
    }

    private static String barlineBody(BarStyle style) {
        return middleCEighth()
            + openTag(MusicXmlRoundTripSupport.BARLINE, MusicXmlRoundTripSupport.ATTR_LOCATION, RightLeftMiddle.RIGHT.value())
            + element(MusicXmlRoundTripSupport.BAR_STYLE, style.value())
            + closeTag(MusicXmlRoundTripSupport.BARLINE) + '\n';
    }

    private static String hairpinBody(WedgeType start) {
        return wedge(start.value()) + middleCEighth() + middleCEighth()
            + wedge(WedgeType.STOP.value()) + middleCEighth();
    }

    private static String endingBody(String startNumber) {
        return invisibleBarline(RightLeftMiddle.LEFT.value(), startNumber, MusicXmlRoundTripSupport.TYPE_START)
            + middleCEighth()
            + invisibleBarline(RightLeftMiddle.RIGHT.value(), WRITTEN_ENDING_STOP_NUMBER, MusicXmlRoundTripSupport.TYPE_STOP);
    }

    private static String tempoBody(String beatUnit, String dots) {
        return metronome(element(MusicXmlRoundTripSupport.BEAT_UNIT, beatUnit) + dots
            + element(MusicXmlTags.PER_MINUTE, PER_MINUTE)) + middleCEighth();
    }

    private static String beatChangeBody(String beatUnit) {
        return middleCEighth() + metronome(beatChangeTo(beatUnit)) + middleCEighth();
    }
}
