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
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_ENCODING;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_IDENTIFICATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.TEST_DEFAULTS;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * A file that leaves out a part of the head that SongScribe always writes, or states one of the two
 * font fields of a role without the other, is refused. The corpus is the damaged files below, each
 * one with one part missing.
 */
class HeaderDamagedReadTest extends UnitTest {

    /**
     * @param document the damaged file's text
     */
    private record DamagedFileCase(String description, Supplier<String> document) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static String withoutElement(String tag) {
        return scoreWithMeasureBody(middleCEighth()).replaceAll("<" + tag + "[^>]*/>", "");
    }

    static Stream<DamagedFileCase> damagedFileCases() {
        var fontFields = FontFields.from(FontKey.TITLE);
        var face = DocumentFonts.defaultFonts().getFont(FontKey.TITLE).getPSName();

        return Stream.of(
            new DamagedFileCase("no <defaults>", () -> scoreWithMeasureBody(middleCEighth()).replace(TEST_DEFAULTS, "")),
            new DamagedFileCase("no <miscellaneous>", () -> scoreWithMeasureBody(middleCEighth())
                .replace(
                    SOFTWARE_IDENTIFICATION,
                    openTag(MusicXmlTags.IDENTIFICATION) + SOFTWARE_ENCODING + closeTag(MusicXmlTags.IDENTIFICATION))),
            new DamagedFileCase("no <word-font>", () -> withoutElement(MusicXmlTags.WORD_FONT)),
            new DamagedFileCase("no <lyric-font>", () -> withoutElement(MusicXmlTags.LYRIC_FONT)),
            new DamagedFileCase("a font name field without its size field",
                () -> scoreWithIdentification("", miscellaneousField(fontFields.name(), face))),
            new DamagedFileCase("a font size field without its name field",
                () -> scoreWithIdentification("", miscellaneousField(fontFields.size(), Integer.toString(FontSize.MIN))))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("damagedFileCases")
    void testAFileThatLeavesOutAPartOfTheHeadIsRefused(DamagedFileCase testCase) {
        assertThatThrownBy(() -> parse(testCase.document().get())).isInstanceOf(DamagedDocumentException.class);
    }
}
