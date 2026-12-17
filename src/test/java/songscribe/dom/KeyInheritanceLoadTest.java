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

package songscribe.dom;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.SongFactory.LineBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link KeyInheritance#settleAfterParsing}, as {@link SongLoad#run} runs it: a line whose own key
 * equals the key it inherits gives that key up, and the load does not report it; a document whose
 * first line names no key loads in {@link Key#DEFAULT}.
 */
class KeyInheritanceLoadTest extends UnitTest {

    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;
    private static final Key OTHER_KEY = Key.TWO_SHARPS;

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;

    @Test
    void testALineWhoseOwnKeyEqualsItsInheritedKeyLoadsWithNoKeyOfItsOwn() throws RefusedSongException {
        var loaded = loadSong(lineIn(DOCUMENT_KEY), lineIn(DOCUMENT_KEY), lineIn(OTHER_KEY));
        var song = loaded.song();

        assertThat(song.getLine(FIRST_LINE).getKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(song.getLine(SECOND_LINE).getKey()).isNull();
        assertThat(song.getLine(THIRD_LINE).getKey()).isEqualTo(OTHER_KEY);
        assertThat(loaded.report().changes()).isEmpty();
    }

    @Test
    void testADocumentWhoseFirstLineNamesNoKeyLoadsInTheDefaultKey() throws RefusedSongException {
        var song = loadSong(line -> line.append(crotchet())).song();

        assertThat(song.getLine(FIRST_LINE).getKey()).isEqualTo(Key.DEFAULT);
    }

    private static LineBuilder lineIn(Key key) {
        return line -> {
            line.line().setKey(key);
            line.append(crotchet());
        };
    }
}
