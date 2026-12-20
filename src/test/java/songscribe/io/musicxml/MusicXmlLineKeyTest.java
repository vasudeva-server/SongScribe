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

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Key;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * A line that establishes a key of its own, other than the one the line before it ends in, comes
 * back from a write and a read in that key.
 */
class MusicXmlLineKeyTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    @Test
    void testALineThatEstablishesItsOwnKeyKeepsItThroughAWriteAndARead() throws Exception {
        var song = songOfLines(List.of(crotchet()), List.of(crotchet()));
        song.withModification(() -> song.getLine(SECOND_LINE).setKey(Key.ONE_SHARP));

        var read = roundTrip(song);

        assertThat(read.getLine(FIRST_LINE).getRunningKey()).isEqualTo(song.getLine(FIRST_LINE).getRunningKey());
        assertThat(read.getLine(SECOND_LINE).getRunningKey()).isEqualTo(Key.ONE_SHARP);
    }

    @Test
    void testAKeyChangeFromTheKeyWithNoAccidentalsWritesNoCancel() throws Exception {
        var song = songOfLines(List.of(crotchet()), List.of(crotchet()));
        song.withModification(() -> {
            song.getLine(FIRST_LINE).setKey(Key.NO_ACCIDENTALS);
            song.getLine(SECOND_LINE).setKey(Key.ONE_SHARP);
        });

        assertThat(writeToString(song)).doesNotContain("<cancel>");
    }

    @Test
    void testAKeyChangeFromSharpsToFlatsWritesTheFifthsOfTheKeyCancelled() throws Exception {
        var song = songOfLines(List.of(crotchet()), List.of(crotchet()));
        song.withModification(() -> {
            song.getLine(FIRST_LINE).setKey(Key.THREE_SHARPS);
            song.getLine(SECOND_LINE).setKey(Key.TWO_FLATS);
        });

        assertThat(writeToString(song)).contains("<cancel>" + Key.THREE_SHARPS.fifths() + "</cancel>");
    }
}
