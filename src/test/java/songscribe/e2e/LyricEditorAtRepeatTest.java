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

package songscribe.e2e;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.dom.ElementLocation;
import songscribe.dom.LyricNotes;
import songscribe.e2e.SongFixture.Place;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The keys that continue a word or a melisma stop at a repeat: on the last note before one, and
 * in an empty editor on the first note after one, each leaves the editor on the note and changes
 * no lyric. Where a chain stops is unit-tested in {@code LyricChainTest}; this proves the
 * editor's refusal reaches the user. The beep of each refusal is checked by hand in
 * {@code LyricEditor.md}.
 */
class LyricEditorAtRepeatTest extends E2ETest {

    /** The keys that continue a word, a melisma and a compound word onto the next note. */
    private static final List<String> CHAIN_KEYS = List.of("-", "_", "=");

    /** The key that, in an empty editor, extends a melisma back from the lyric before. */
    private static final String EXTEND_BACK_KEY = "_";

    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    static Stream<String> chainKeys() {
        return CHAIN_KEYS.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainKeys")
    void testAKeyThatContinuesAChainChangesNothingOnTheLastNoteBeforeARepeat(String key) {
        score.loadFixture(SongFixture.REPEAT_BETWEEN_NOTE_PAIRS);

        openAndAssertRefused(key, SongFixture.REPEAT_BETWEEN_NOTE_PAIRS.at(Place.LAST_NOTE_BEFORE_REPEAT),
            "on the last note before a repeat");
    }

    @Test
    void testTheKeyThatExtendsAMelismaBackChangesNothingOnTheFirstNoteAfterARepeat() {
        score.loadFixture(SongFixture.REPEAT_BETWEEN_NOTE_PAIRS);

        openAndAssertRefused(EXTEND_BACK_KEY, SongFixture.REPEAT_BETWEEN_NOTE_PAIRS.at(Place.FIRST_NOTE_AFTER_REPEAT),
            "in an empty editor on the first note after a repeat");
    }

    private void openAndAssertRefused(String key, ElementLocation noteLocation, String where) {
        var before = songNotation();

        lyrics.openLyricEditorOn(noteLocation);
        lyrics.type(key);

        lyrics.assertEditorOn(noteLocation, key + " " + where + " leaves the editor on the note");
        assertThat(songNotation()).as(key + " " + where + " changes no lyric").isEqualTo(before);
        lyrics.closeEditor();
    }

    private List<List<String>> songNotation() {
        return AppDriver.readOnEventThread(() -> LyricNotes.notation(score.song()));
    }
}
