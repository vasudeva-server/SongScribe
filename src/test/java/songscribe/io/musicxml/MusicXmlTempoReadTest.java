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

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatUnit;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.LineRange;
import songscribe.dom.NoteValue;
import songscribe.dom.ReportedChange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronome;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.tempo;

/**
 * A hidden metronome ({@code print-object="no"}) keeps its beat and its speed when the file is
 * read. A tempo that precedes the first line is the song's tempo.
 */
class MusicXmlTempoReadTest extends UnitTest {

    private static final int BPM = 92;
    private static final int OTHER_BPM = 60;
    private static final String SECOND_MEASURE_NUMBER = "2";
    private static final int FIRST_LINE_INDEX = 0;

    /**
     * A {@code <metronome print-object="no">} direction body, ready for a measure.
     */
    private static String hiddenMetronome() {
        return
            "      " + openTag(MusicXmlRoundTripSupport.DIRECTION) + '\n' +
            "        " + openTag(MusicXmlRoundTripSupport.DIRECTION_TYPE) + '\n' +
            "          " + openTag(
                MusicXmlTags.METRONOME,
                MusicXmlRoundTripSupport.ATTR_PRINT_OBJECT,
                MusicXmlRoundTripSupport.NO
            ) + '\n' +
            "            " + element(MusicXmlRoundTripSupport.BEAT_UNIT, NoteTypeMapping.toMusicXml(NoteValue.QUARTER)) + '\n' +
            "            " + element(MusicXmlTags.PER_MINUTE, Integer.toString(BPM)) + '\n' +
            "          " + closeTag(MusicXmlTags.METRONOME) + '\n' +
            "        " + closeTag(MusicXmlRoundTripSupport.DIRECTION_TYPE) + '\n' +
            "      " + closeTag(MusicXmlRoundTripSupport.DIRECTION) + '\n';
    }

    @Test
    void testHidingTheMetronomeKeepsTheBeatAndTheBpm() throws Exception {
        var tempo = parse(scoreWithMeasureBody(hiddenMetronome())).getTempo();

        assertThat(tempo.beatsPerMinute().value()).isEqualTo(BPM);
        assertThat(tempo.beat()).isEqualTo(BeatUnit.CROTCHET);
    }

    @Test
    void testAHiddenSongTempoIsShownAndReportedOnTheFirstLine() throws Exception {
        var result = parseResult(scoreWithMeasureBody(hiddenMetronome() + middleCEighth()));

        assertThat(result.report().changes()).containsExactly(hiddenTempoShownOnFirstLine());
    }

    @Test
    void testAHiddenTempoChangeIsShownAndReportedOnItsLine() throws Exception {
        var visibleSongTempo = metronome(
            tempo(NoteTypeMapping.toMusicXml(NoteValue.QUARTER), Integer.toString(OTHER_BPM)));
        var result = parseResult(scoreWithMeasureBody(
            visibleSongTempo + middleCEighth() + hiddenMetronome() + middleCEighth()));

        assertThat(result.report().changes()).containsExactly(hiddenTempoShownOnFirstLine());
    }

    @Test
    void testATempoInALaterMeasureIsAChangeOnItsNoteWhenTheFirstMeasureStatesNone() throws Exception {
        var secondMeasureTempo = closeTag(MusicXmlRoundTripSupport.MEASURE) + '\n'
            + openTag(MusicXmlRoundTripSupport.MEASURE, MusicXmlRoundTripSupport.ATTR_NUMBER, SECOND_MEASURE_NUMBER) + '\n'
            + metronome(tempo(NoteTypeMapping.toMusicXml(NoteValue.QUARTER), Integer.toString(OTHER_BPM)))
            + middleCEighth();
        var result = parseResult(scoreWithMeasureBody(middleCEighth() + secondMeasureTempo));
        var line = result.song().getLine(FIRST_LINE_INDEX);

        assertThat(line.getElement(0).findAttachment(AttachmentKind.METRONOME)).isNull();
        assertThat(line.getElement(1).findAttachment(AttachmentKind.METRONOME)).isNotNull();
        assertThat(result.report().changes()).isEmpty();
    }

    private static ReportedChange hiddenTempoShownOnFirstLine() {
        return new ReportedChange(
            ChangeHeading.HIDDEN_TEMPOS_SHOWN,
            ChangeReason.General.HIDDEN_TEMPO_NO_DESCRIPTION,
            new LineRange(FIRST_LINE_INDEX, FIRST_LINE_INDEX));
    }
}
