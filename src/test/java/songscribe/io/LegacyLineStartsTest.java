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

package songscribe.io;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.EditRelay;
import songscribe.dom.LineStartNotation;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.XmlFixtures.legacyLine;
import static songscribe.io.XmlFixtures.legacyNote;
import static songscribe.io.XmlFixtures.readLegacy;
import static songscribe.io.XmlFixtures.replacingPresent;

/**
 * A legacy file states no line start of the lyrics, so its song gets the default ones. Which place on a
 * line is the default one is tested in {@code LineStartsTest}.
 */
class LegacyLineStartsTest extends UnitTest {

    private static final String NOTE = "CROTCHET";
    private static final String REST = "CROTCHETREST";

    private static final String VERSION_OF_FIXTURE = attr("version", "2.10");

    /** Only a file from before version 2.6 states its lyrics as one text for the whole song. */
    private static final String VERSION_WITH_ONE_LYRICS_TEXT = attr("version", "2.5");

    @Test
    void testEachStaffLineOfALegacySongStartsOneLineOfTheLyrics() throws Exception {
        var document = replacingPresent(
            legacyDocument(
                element("lyrics", "a b\nc d-\ne f g"),
                legacyLine("", legacyNote(NOTE), legacyNote(NOTE)),
                legacyLine("", legacyNote(REST), legacyNote(NOTE), legacyNote(NOTE)),
                legacyLine("", legacyNote(NOTE), legacyNote(NOTE), legacyNote(NOTE))),
            VERSION_OF_FIXTURE, VERSION_WITH_ONE_LYRICS_TEXT);

        var song = EditRelay.open(readLegacy(document));

        assertThat(LineStartNotation.notation(song))
            .containsExactly("*N=a N=b", "*R N=c N=d-", "N=e | *N=f N=g F");
    }
}
