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

import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatUnit;
import songscribe.dom.NoteValue;
import songscribe.io.musicxml.MusicXmlRoundTripSupport.DocumentCase;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.annotationDirection;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.assertRefused;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronome;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronomeWithAnnotationWords;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronomeWithWedge;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithKeyBeforeAnyLine;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBodyBeforeAnyLine;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.tempo;

/**
 * Before the first line that a document starts, it may hold its {@code <attributes>} and one
 * {@code <direction>} that states the song's tempo. A {@code <key>}, a barline, a note, a second
 * {@code <direction>} or a {@code <direction>} that is no tempo or holds more than one, such as a
 * wedge or an annotation's words, needs a line, and a document that puts one there is refused.
 */
class MusicXmlBeforeFirstLineReadTest extends UnitTest {

    private static final int BPM = 92;

    private static final String WEDGE_CRESCENDO = "crescendo";

    private static final String TEMPO = tempo(NoteTypeMapping.toMusicXml(NoteValue.QUARTER), Integer.toString(BPM));

    static Stream<DocumentCase> refusedCases() {
        return Stream.of(
            new DocumentCase("a key",
                () -> scoreWithKeyBeforeAnyLine("")),
            new DocumentCase("a barline",
                () -> scoreWithMeasureBodyBeforeAnyLine(singleBarline())),
            new DocumentCase("a note",
                () -> scoreWithMeasureBodyBeforeAnyLine(middleCEighth())),
            new DocumentCase("a second direction",
                () -> scoreWithMeasureBodyBeforeAnyLine(metronome(TEMPO) + metronome(TEMPO))),
            new DocumentCase("a direction that is no tempo",
                () -> scoreWithMeasureBodyBeforeAnyLine(annotationDirection())),
            new DocumentCase("a tempo that also holds a wedge",
                () -> scoreWithMeasureBodyBeforeAnyLine(metronomeWithWedge(TEMPO, WEDGE_CRESCENDO))),
            new DocumentCase("a tempo that also holds an annotation's words",
                () -> scoreWithMeasureBodyBeforeAnyLine(metronomeWithAnnotationWords(TEMPO))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedCases")
    void testAChildThatNeedsALineIsRefusedBeforeTheFirstLine(DocumentCase testCase) {
        assertRefused(testCase);
    }

    @Test
    void testATempoBeforeTheFirstLineIsTheSongsTempo() throws Exception {
        var song = parse(scoreWithMeasureBodyBeforeAnyLine(metronome(TEMPO)));

        assertThat(song.getTempo().beatsPerMinute().value()).isEqualTo(BPM);
        assertThat(song.getTempo().beat()).isEqualTo(BeatUnit.CROTCHET);
    }

    private static String singleBarline() {
        return MusicXmlRoundTripSupport.barline(RightLeftMiddle.RIGHT, BarStyle.REGULAR, null, "");
    }
}
