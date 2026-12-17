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

package songscribe.io.musicxml;

import java.util.List;

import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.StartStop;
import org.audiveris.proxymusic.Tied;
import org.audiveris.proxymusic.TiedType;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.NoteElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.build;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;

/**
 * A tie is note state, so unlike a span it survives a write and a read across a line break as
 * well as within a line.
 */
class MusicXmlTieTest extends UnitTest {

    private static final int PITCH = 3;
    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int FIRST_ELEMENT = 0;
    private static final int SECOND_ELEMENT = 1;

    @Test
    void testATieWithinALineAndATieAcrossALineBreakSurviveAWriteAndARead() throws Exception {
        var song = compactSong(Key.NO_ACCIDENTALS, PITCH + " ~ " + PITCH + " ~", PITCH + " " + PITCH);

        var read = roundTrip(song);
        var readFirstLine = read.getLine(FIRST_LINE);
        var readAnchor = (NoteElement) readFirstLine.getElement(FIRST_ELEMENT);
        var readCrossing = (NoteElement) readFirstLine.getElement(SECOND_ELEMENT);
        var readNextLineFirst = (NoteElement) read.getLine(SECOND_LINE).getElement(FIRST_ELEMENT);
        var readControl = (NoteElement) read.getLine(SECOND_LINE).getElement(SECOND_ELEMENT);

        assertThat(readAnchor.isTiedTo(readCrossing)).as("the tie within the line").isTrue();
        assertThat(readCrossing.isTiedTo(readNextLineFirst)).as("the tie across the line break").isTrue();
        assertThat(readNextLineFirst.isTiedToNext()).as("the note the chain ends on").isFalse();
        assertThat(readControl.isTiedToNext()).as("the untied note after the chain").isFalse();
        assertThat(readNextLineFirst.isTiedTo(readControl)).as("no tie runs on to the control note").isFalse();
    }

    @Test
    void testTheWriterEmitsATieAndATiedForEachEndOfATieChain() {
        var song = compactSong(Key.NO_ACCIDENTALS, PITCH + " ~ " + PITCH + " ~ " + PITCH + " " + PITCH);

        var notes = build(song).getPart().stream()
            .flatMap(part -> part.getMeasure().stream())
            .flatMap(measure -> measure.getNoteOrBackupOrForward().stream())
            .filter(Note.class::isInstance)
            .map(Note.class::cast)
            .toList();

        assertThat(notes.stream().map(note -> note.getTie().stream().map(tie -> tie.getType()).toList()).toList())
            .as("the <tie> markers of each note: a chain's middle note stops one tie and starts the next")
            .containsExactly(
                List.of(StartStop.START),
                List.of(StartStop.STOP, StartStop.START),
                List.of(StartStop.STOP),
                List.of());
        assertThat(notes.stream().map(MusicXmlTieTest::tiedTypes).toList())
            .as("the <tied> markers of each note")
            .containsExactly(
                List.of(TiedType.START),
                List.of(TiedType.STOP, TiedType.START),
                List.of(TiedType.STOP),
                List.of());
    }

    private static List<TiedType> tiedTypes(Note note) {
        return note.getNotations().stream()
            .flatMap(notations -> notations.getTiedOrSlurOrTuplet().stream())
            .filter(Tied.class::isInstance)
            .map(Tied.class::cast)
            .map(tied -> tied.getType())
            .toList();
    }

}
