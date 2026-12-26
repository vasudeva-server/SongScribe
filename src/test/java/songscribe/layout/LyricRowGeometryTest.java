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

package songscribe.layout;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Key;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/** Which content of a line the lyrics keep their gap from. */
class LyricRowGeometryTest extends UnitTest {

    @ParameterizedTest
    @EnumSource(Accidental.class)
    void testAnAccidentalOnALowNoteDoesNotMoveTheLyrics(Accidental accidental) {
        var key = keyThatDraws(accidental);
        var plain = noteOnTheBottomLine(null);
        var altered = noteOnTheBottomLine(accidental);

        var plainRowTopYSs = lyricRowTopYSs(key, plain);
        var alteredRowTopYSs = lyricRowTopYSs(key, altered);

        assertThat(AccidentalGeometry.stackingBoundsSs(altered))
            .as("the box of the accidental that the note draws")
            .isNotNull();
        assertThat(alteredRowTopYSs).isCloseTo(plainRowTopYSs, within(TOLERANCE_SS));
    }

    /** A natural is drawn only where the key alters the note, which is an E. */
    private static Key keyThatDraws(Accidental accidental) {
        return accidental == Accidental.NATURAL ? Key.TWO_FLATS : Key.NO_ACCIDENTALS;
    }

    private static NoteElement noteOnTheBottomLine(@Nullable Accidental accidental) {
        return withLyric(
            note(StaffPosition.OUTERMOST_STAFF_LINE_SP, accidental),
            Script.LATIN,
            new Lyric.Syllable(text("na"), SyllableEnd.WORD_END));
    }

    private static double lyricRowTopYSs(Key key, NoteElement note) {
        var song = buildSong(draft -> {
            draft.line().setKey(key);
            draft.append(note);
        });
        var result = LineLayouts.layOut(song.getLine(0));

        var lyricBox = result.getLyricBox(note);
        assertThat(lyricBox).as("the box of the syllable").isNotNull();

        return result.lyricBoxRectSs(lyricBox).getMinY();
    }
}
