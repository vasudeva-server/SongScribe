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
import songscribe.dom.BeatUnit;
import songscribe.dom.NoteValue;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * A hidden metronome ({@code print-object="no"}) keeps its beat and its speed when the file is
 * read. A tempo that precedes the first line is the song's tempo.
 */
class MusicXmlTempoReadTest extends UnitTest {

    private static final int BPM = 92;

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
}
