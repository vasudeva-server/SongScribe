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

import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThatCode;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.TEST_DEFAULTS;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * A {@code <creator>}, a {@code <miscellaneous-field>} or a {@code <credit-type>} of a kind that this
 * SongScribe does not define is dropped, and the file opens.
 */
class HeaderUnknownKindReadTest extends UnitTest {

    private static final String UNKNOWN_KIND = "kind-of-a-newer-version";

    /**
     * @param document the text of a file that holds one element of an unknown kind
     */
    private record UnknownKindCase(String description, Supplier<String> document) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<UnknownKindCase> unknownKindCases() {
        return Stream.of(
            new UnknownKindCase("a <creator>", () -> MusicXmlRoundTripSupport.scoreWithIdentification(
                openTag("creator", "type", UNKNOWN_KIND) + "someone" + closeTag("creator"), "")),
            new UnknownKindCase("a <miscellaneous-field>", () -> MusicXmlRoundTripSupport.scoreWithIdentification(
                "", openTag("miscellaneous-field", "name", UNKNOWN_KIND) + "text" + closeTag("miscellaneous-field"))),
            new UnknownKindCase("a <credit-type>", () -> scoreWithMeasureBody(middleCEighth())
                .replace(TEST_DEFAULTS, TEST_DEFAULTS
                    + openTag("credit")
                    + openTag("credit-type") + UNKNOWN_KIND + closeTag("credit-type")
                    + openTag("credit-words") + "text" + closeTag("credit-words")
                    + closeTag("credit")))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unknownKindCases")
    void testAnElementOfAnUnknownKindIsDropped(UnknownKindCase testCase) {
        assertThatCode(() -> parse(testCase.document().get())).doesNotThrowAnyException();
    }
}
