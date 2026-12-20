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
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.io.musicxml.MusicXmlRoundTripSupport.DocumentCase;

import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_ENCODING;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_IDENTIFICATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.TEST_DEFAULTS;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.assertRefused;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.fontNameField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.fontSizeField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * A file that leaves out a part of the head that SongScribe always writes, or states one of the two
 * font fields of a role without the other, is refused. The corpus is the damaged files below, each
 * one with one part missing.
 */
class HeaderDamagedReadTest extends UnitTest {

    private static final String UNKNOWN_SOURCE_NAME = "no-such-source";

    private static String withoutElement(String tag) {
        return scoreWithMeasureBody(middleCEighth()).replaceAll("<" + tag + "[^>]*/>", "");
    }

    private static String withoutPart(String tag) {
        return scoreWithMeasureBody(middleCEighth())
            .replaceAll("<" + tag + ">[^<]*</" + tag + ">", "")
            .replaceAll("<" + tag + "\\s*/>", "");
    }

    private static String withoutAttributeOfWordFont(String attribute) {
        return scoreWithMeasureBody(middleCEighth()).replaceAll(
            "(<" + MusicXmlTags.WORD_FONT + "[^>]*?) " + attribute + "=\"[^\"]*\"", "$1");
    }

    private static String withCredit(String creditBody) {
        return scoreWithMeasureBody(middleCEighth()).replace(TEST_DEFAULTS,
            TEST_DEFAULTS + openTag(MusicXmlTags.CREDIT) + creditBody + closeTag(MusicXmlTags.CREDIT));
    }

    private static String creditType() {
        return openTag(MusicXmlTags.CREDIT_TYPE) + CreditType.TITLE.token() + closeTag(MusicXmlTags.CREDIT_TYPE);
    }

    private static String creditWords() {
        return openTag(MusicXmlTags.CREDIT_WORDS) + "text" + closeTag(MusicXmlTags.CREDIT_WORDS);
    }

    static Stream<DocumentCase> damagedFileCases() {
        return Stream.of(
            new DocumentCase("no <page-layout>", () -> scoreWithMeasureBody(middleCEighth()).replaceAll(
                "<" + MusicXmlTags.PAGE_LAYOUT + ">.*?</" + MusicXmlTags.PAGE_LAYOUT + ">", "")),
            new DocumentCase("no <page-width>", () -> withoutPart(MusicXmlTags.PAGE_WIDTH)),
            new DocumentCase("a credit with no <credit-type>", () -> withCredit(creditWords())),
            new DocumentCase("a credit with no <credit-words>", () -> withCredit(creditType())),
            new DocumentCase("a font element with no font-family",
                () -> withoutAttributeOfWordFont(MusicXmlTags.ATTR_FONT_FAMILY)),
            new DocumentCase("a font element with no font-size",
                () -> withoutAttributeOfWordFont(MusicXmlTags.ATTR_FONT_SIZE)),
            new DocumentCase("no <defaults>", () -> scoreWithMeasureBody(middleCEighth()).replace(TEST_DEFAULTS, "")),
            new DocumentCase("no <miscellaneous>", () -> scoreWithMeasureBody(middleCEighth())
                .replace(
                    SOFTWARE_IDENTIFICATION,
                    openTag(MusicXmlTags.IDENTIFICATION) + SOFTWARE_ENCODING + closeTag(MusicXmlTags.IDENTIFICATION))),
            new DocumentCase("no <word-font>", () -> withoutElement(MusicXmlTags.WORD_FONT)),
            new DocumentCase("no <lyric-font>", () -> withoutElement(MusicXmlTags.LYRIC_FONT)),
            new DocumentCase("a font name field without its size field",
                () -> scoreWithIdentification("", fontNameField(FontKey.TITLE))),
            new DocumentCase("a font size field without its name field",
                () -> scoreWithIdentification("", fontSizeField(FontKey.TITLE, Integer.toString(FontSize.MIN)))),
            new DocumentCase("a lyrics source the writer has no name for",
                () -> scoreWithIdentification("",
                    miscellaneousField(MiscellaneousField.LYRICS_SOURCE, UNKNOWN_SOURCE_NAME))),
            new DocumentCase("a music source the writer has no name for",
                () -> scoreWithIdentification("",
                    miscellaneousField(MiscellaneousField.MUSIC_SOURCE, UNKNOWN_SOURCE_NAME)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("damagedFileCases")
    void testAFileThatLeavesOutAPartOfTheHeadIsRefused(DocumentCase testCase) {
        assertRefused(testCase);
    }
}
