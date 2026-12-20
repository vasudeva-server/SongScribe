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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.emptyTag;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * Each reader opens a document with no line as a song with one empty line, and reports nothing, as
 * {@code SongLoad.run} promises for every load.
 */
class FileWithNoLineReadTest extends UnitTest {

    private static final Key LEGACY_KEY = Key.THREE_FLATS;

    private static final String LEGACY_DOCUMENT =
        legacyDocument(element("keys", Integer.toString(LEGACY_KEY.accidentalCount())));

    /** One measure that starts no new system, and so states no key: a key needs a line. */
    private static final String MUSICXML_DOCUMENT = scoreWithMeasureBody("")
        .replace(
            emptyTag(
                MusicXmlRoundTripSupport.PRINT,
                MusicXmlRoundTripSupport.ATTR_NEW_SYSTEM,
                MusicXmlRoundTripSupport.YES),
            "")
        .replace(
            element(MusicXmlRoundTripSupport.KEY, element(MusicXmlRoundTripSupport.FIFTHS, "0")),
            "");

    static Stream<ReaderCase> readerCases() {
        return ReaderCase.ofEachReader(MUSICXML_DOCUMENT, LEGACY_DOCUMENT);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("readerCases")
    void testADocumentWithNoLineOpensWithOneEmptyLineAndReportsNothing(ReaderCase testCase) throws Exception {
        var result = testCase.read().load();
        var song = result.song();

        assertThat(song.getLines()).hasSize(1);
        assertThat(song.getLines().getFirst().effectiveElementCount())
            .as("the elements in front of the final barline")
            .isZero();
        assertThat(result.report().changes()).isEmpty();
    }

    @Test
    void testTheLineTakesTheKeyThatALegacyDocumentStates() throws Exception {
        var legacyReader = ReaderCase.ofEachReader(MUSICXML_DOCUMENT, LEGACY_DOCUMENT).toList().getLast();

        assertThat(legacyReader.read().load().song().getStartingKey()).isEqualTo(LEGACY_KEY);
    }
}
