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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.ATTR_NAME;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.CREATOR;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.MISCELLANEOUS_FIELD;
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

    /** A file with the unknown element, and the same file without it. */
    private record UnknownKindCase(String description, String withElement, String withoutElement) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static String unknownCredit() {
        return openTag(MusicXmlTags.CREDIT)
            + openTag(MusicXmlTags.CREDIT_TYPE) + UNKNOWN_KIND + closeTag(MusicXmlTags.CREDIT_TYPE)
            + openTag(MusicXmlTags.CREDIT_WORDS) + "text" + closeTag(MusicXmlTags.CREDIT_WORDS)
            + closeTag(MusicXmlTags.CREDIT);
    }

    static Stream<UnknownKindCase> unknownKindCases() {
        var plain = scoreWithMeasureBody(middleCEighth());

        return Stream.of(
            new UnknownKindCase("a <creator>",
                MusicXmlRoundTripSupport.scoreWithIdentification(
                    openTag(CREATOR, MusicXmlTags.TYPE, UNKNOWN_KIND) + "someone"
                        + closeTag(CREATOR), ""),
                MusicXmlRoundTripSupport.scoreWithIdentification("", "")),
            new UnknownKindCase("a <miscellaneous-field>",
                MusicXmlRoundTripSupport.scoreWithIdentification(
                    "", openTag(MISCELLANEOUS_FIELD, ATTR_NAME, UNKNOWN_KIND) + "text"
                        + closeTag(MISCELLANEOUS_FIELD)),
                MusicXmlRoundTripSupport.scoreWithIdentification("", "")),
            new UnknownKindCase("a <credit-type>",
                plain.replace(TEST_DEFAULTS, TEST_DEFAULTS + unknownCredit()),
                plain)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unknownKindCases")
    void testAnElementOfAnUnknownKindIsDropped(UnknownKindCase testCase) throws Exception {
        var with = parse(testCase.withElement());
        var without = parse(testCase.withoutElement());

        assertThat(with.getMetadata()).isEqualTo(without.getMetadata());
        assertThat(with.getFonts()).isEqualTo(without.getFonts());
        assertThat(with.getUnderLyrics()).isEqualTo(without.getUnderLyrics());
        assertThat(with.getBanglaLyrics()).isEqualTo(without.getBanglaLyrics());
        assertThat(with.getTranslatedLyrics()).isEqualTo(without.getTranslatedLyrics());
        assertThat(with.getFootnotes()).isEqualTo(without.getFootnotes());
    }
}
