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

import java.util.concurrent.Callable;
import java.util.function.ToDoubleFunction;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatUnit;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ChangeReason.FontSizeLimit;
import songscribe.dom.EditRelay;
import songscribe.dom.LineRest;
import songscribe.dom.NoteValue;
import songscribe.dom.PaperSize;
import songscribe.dom.ReportedChange;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.io.musicxml.MusicXmlRoundTripSupport.DocumentCase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.movedSideways;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_ENCODING;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.SOFTWARE_IDENTIFICATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.TEST_DEFAULTS;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.annotationDirection;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.assertRefused;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.barline;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.creditType;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.creditWords;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.defaults;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.defaultsWithPageLayout;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.fontNameField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.fontSizeField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronome;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronomeWithAnnotationWords;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronomeWithWedge;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithCredit;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithKeyBeforeAnyLine;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBodyBeforeAnyLine;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.tempo;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * A damaged file is refused, and no song is made from it. Each nested class states its corpus of
 * damaged files, and the valid forms that are read beside them.
 */
class MusicXmlDamagedDocumentReadTest extends UnitTest {

    /** A {@code <page-margins>} that states each margin, in tenths. */
    private static final String USABLE_MARGINS =
        "<page-margins type=\"both\"><left-margin>100</left-margin><right-margin>100</right-margin>"
            + "<top-margin>100</top-margin><bottom-margin>100</bottom-margin></page-margins>";

    private static final String LETTER_WIDTH_TENTHS =
        Double.toString(PaperSize.LETTER.width().value() * MusicXmlUnits.TENTHS_PER_STAFF_SPACE);

    private static final double READ_TOLERANCE_SS = 1e-6;

    /**
     * A file that leaves out a part of the head that SongScribe always writes, or states one of the
     * two font fields of a role without the other, is refused. The corpus is the damaged files below,
     * each one with one part missing.
     */
    @Nested
    class AHeadWithAPartMissing {

        private static final String UNKNOWN_SOURCE_NAME = "no-such-source";

        static Stream<DocumentCase> damagedFileCases() {
            return Stream.of(
                new DocumentCase("no <page-layout>", () -> scoreWithMeasureBody(middleCEighth()).replaceAll(
                    "<" + MusicXmlTags.PAGE_LAYOUT + ">.*?</" + MusicXmlTags.PAGE_LAYOUT + ">", "")),
                new DocumentCase("no <page-width>", () -> withoutPart(MusicXmlTags.PAGE_WIDTH)),
                new DocumentCase("<page-margins> with no <page-height>",
                    () -> scoreWithMeasureBody(middleCEighth()).replace(
                        TEST_DEFAULTS,
                        defaultsWithPageLayout(
                            element(MusicXmlTags.PAGE_WIDTH, LETTER_WIDTH_TENTHS) + USABLE_MARGINS))),
                new DocumentCase("a credit with no <credit-type>", () -> scoreWithCredit(creditWords("text"))),
                new DocumentCase("a credit with no <credit-words>",
                    () -> scoreWithCredit(creditType(CreditType.TITLE.token()))),
                new DocumentCase("a font element with no font-family",
                    () -> withoutAttributeOfWordFont(MusicXmlTags.ATTR_FONT_FAMILY)),
                new DocumentCase("a font element with no font-size",
                    () -> withoutAttributeOfWordFont(MusicXmlTags.ATTR_FONT_SIZE)),
                new DocumentCase("no <defaults>",
                    () -> scoreWithMeasureBody(middleCEighth()).replace(TEST_DEFAULTS, "")),
                new DocumentCase("no <miscellaneous>", () -> scoreWithMeasureBody(middleCEighth())
                    .replace(
                        SOFTWARE_IDENTIFICATION,
                        openTag(MusicXmlTags.IDENTIFICATION) + SOFTWARE_ENCODING
                            + closeTag(MusicXmlTags.IDENTIFICATION))),
                new DocumentCase("no <word-font>", () -> withoutElement(MusicXmlTags.WORD_FONT)),
                new DocumentCase("no <lyric-font>", () -> withoutElement(MusicXmlTags.LYRIC_FONT)),
                new DocumentCase("a font name field without its size field",
                    () -> scoreWithIdentification("", fontNameField(FontKey.TITLE))),
                new DocumentCase("a font size field without its name field",
                    () -> scoreWithIdentification("", fontSizeField(
                        FontKey.TITLE, Integer.toString(FontKey.TITLE.sizes().least().points())))),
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
    }

    /**
     * A file that states a number which the song cannot hold is refused. The corpus is the damaged
     * files below, each one with one number that is out of its range: a page width that is not
     * positive, a line rest below {@link LineRest#MIN_SS}, one that is no number and one that is not
     * finite, a row height adjustment that is no number, a font size that is not a finite number greater
     * than 0, and a page width, a page height, a margin or a position of a note that is outside the range
     * of a {@code double}. A margin is refused also in a {@code <page-margins>} that comes after an
     * unusable one. A file with {@code <page-margins>} must also state a paper of a known size.
     *
     * <p>These font sizes are not damaged, wherever the file states them: a decimal one, which is read as
     * the nearest whole size, a half rounded up; one outside the {@link FontKey#sizes()} of its role,
     * which becomes the nearest limit and is reported; and one in a file that does not declare point
     * sizes, which is in document pixels.
     */
    @Nested
    class ANumberTheSongCannotHold {

        /** A decimal with more digits before the point than a {@code double} can hold. */
        private static final String OUT_OF_RANGE = "1E+400";

        private static final double VALID_PAGE_WIDTH_TENTHS = 1000.0;
        private static final double VALID_LINE_REST_SS = 3.5;
        private static final double VALID_ROW_HEIGHT_ADJUSTMENT_SS = 1.5;
        private static final double VALID_NOTE_OFFSET_TENTHS = 25.0;

        /** The offset of the note that the song is written with, before the file's text replaces it. */
        private static final double WRITTEN_OFFSET_SS = 1.0;

        private static final int WHOLE_FONT_SIZE = 12;
        private static final double HALF = 0.5;
        private static final double LESS_THAN_HALF = 0.25;

        /** A size in document pixels, and the whole size in points nearest to it. */
        private static final int OLDER_FONT_SIZE = 24;
        private static final int POINTS_OF_OLDER_FONT_SIZE = 15;

        private static final String NOT_A_NUMBER = "NaN";
        private static final String INFINITY = "Infinity";
        private static final String ZERO = "0";
        private static final String NEGATIVE = "-1";

        private static final String BELOW_MINIMUM_LINE_REST = Double.toString(LineRest.MIN_SS / 2);

        private static final String LETTER_HEIGHT_TENTHS =
            Double.toString(PaperSize.LETTER.height().value() * MusicXmlUnits.TENTHS_PER_STAFF_SPACE);

        private static final String MARGINS_WITH_ONE_OUT_OF_RANGE = USABLE_MARGINS.replaceFirst(
            "<" + MusicXmlTags.LEFT_MARGIN + ">[^<]*", "<" + MusicXmlTags.LEFT_MARGIN + ">" + OUT_OF_RANGE);

        private static final String MARGINS_WITH_ONE_MISSING = USABLE_MARGINS.replaceFirst(
            "<" + MusicXmlTags.LEFT_MARGIN + ">[^<]*</" + MusicXmlTags.LEFT_MARGIN + ">", "");

        /**
         * @param document the file's text, with a valid number where the damaged files have a bad one
         * @param numberRead the number that the song holds, read through its public API
         * @param expected the number the file states, in the unit that the song holds it in
         */
        private record ValidFileCase(String description, Callable<String> document, ToDoubleFunction<Song> numberRead,
                                     double expected) {

            @Override
            public String toString() {
                return description;
            }
        }

        /** Where a file states the size of a font. */
        private enum FontSizePlace {
            WORD_FONT_OF_DEFAULTS(FontKey.ANNOTATION) {
                @Override
                String document(String sizeText) {
                    return withSizeOfFontElement(MusicXmlTags.WORD_FONT, sizeText);
                }
            },
            LYRIC_FONT_OF_DEFAULTS(FontKey.LYRICS) {
                @Override
                String document(String sizeText) {
                    return withSizeOfFontElement(MusicXmlTags.LYRIC_FONT, sizeText);
                }
            },
            CREDIT(CreditType.TITLE.fontKey) {
                @Override
                String document(String sizeText) {
                    return scoreWithCredit(titleCreditBody(sizeText));
                }
            },
            FONT_FIELD(FontKey.TITLE) {
                @Override
                String document(String sizeText) {
                    return withFontSize(FontKey.TITLE, sizeText);
                }
            };

            final FontKey key;

            FontSizePlace(FontKey key) {
                this.key = key;
            }

            /** A file that states {@code sizeText} as the size of the font of {@link #key} here. */
            abstract String document(String sizeText);
        }

        /**
         * @param stated the decimal size that the file states
         * @param expected the whole size that the song holds
         */
        private record DecimalFontSizeCase(FontSizePlace place, double stated, int expected) {

            @Override
            public String toString() {
                return stated + " in " + place + " → " + expected;
            }
        }

        static Stream<DocumentCase> damagedFileCases() {
            return Stream.of(
                new DocumentCase("a page width of zero", () -> withPageWidth(ZERO)),
                new DocumentCase("a negative page width", () -> withPageWidth(NEGATIVE)),
                new DocumentCase("a page width outside the range of a double", () -> withPageWidth(OUT_OF_RANGE)),
                new DocumentCase("a line rest below the minimum",
                    () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, BELOW_MINIMUM_LINE_REST)),
                new DocumentCase("a line rest that is no number",
                    () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, NOT_A_NUMBER)),
                new DocumentCase("a line rest that is not finite",
                    () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, INFINITY)),
                new DocumentCase("a row height adjustment that is no number",
                    () -> withField(MiscellaneousField.ROW_HEIGHT_ADJUSTMENT, NOT_A_NUMBER)),
                new DocumentCase("a font size that is no number",
                    () -> withFontSize(FontKey.TITLE, NOT_A_NUMBER)),
                new DocumentCase("a font size that is not finite",
                    () -> withFontSize(FontKey.TITLE, INFINITY)),
                new DocumentCase("a font size of zero", () -> withFontSize(FontKey.TITLE, ZERO)),
                new DocumentCase("a negative font size", () -> withFontSize(FontKey.TITLE, NEGATIVE)),
                new DocumentCase("a position of a note outside the range of a double",
                    () -> withNoteOffset(OUT_OF_RANGE)),
                new DocumentCase("<page-margins> on a paper of no known size",
                    () -> scoreWithMeasureBody(middleCEighth()).replace(
                        TEST_DEFAULTS,
                        defaultsWithPageLayout(
                            element(MusicXmlTags.PAGE_HEIGHT, Double.toString(VALID_PAGE_WIDTH_TENTHS))
                                + element(MusicXmlTags.PAGE_WIDTH, Double.toString(VALID_PAGE_WIDTH_TENTHS))
                                + USABLE_MARGINS))),
                new DocumentCase("a margin outside the range of a double",
                    () -> withLetterPage(LETTER_HEIGHT_TENTHS, MARGINS_WITH_ONE_OUT_OF_RANGE)),
                new DocumentCase("a margin outside the range of a double after an unusable <page-margins>",
                    () -> withLetterPage(
                        LETTER_HEIGHT_TENTHS, MARGINS_WITH_ONE_MISSING + MARGINS_WITH_ONE_OUT_OF_RANGE)),
                new DocumentCase("a page height outside the range of a double",
                    () -> withLetterPage(OUT_OF_RANGE, USABLE_MARGINS))
            );
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("damagedFileCases")
        void testAFileThatStatesANumberTheSongCannotHoldIsRefused(DocumentCase testCase) {
            assertRefused(testCase);
        }

        static Stream<ValidFileCase> validFileCases() {
            return Stream.concat(limitFontSizeCases(), Stream.of(
                new ValidFileCase("a page width",
                    () -> withPageWidth(Double.toString(VALID_PAGE_WIDTH_TENTHS)),
                    song -> song.getLineWidthSs().value(),
                    VALID_PAGE_WIDTH_TENTHS / MusicXmlUnits.TENTHS_PER_STAFF_SPACE),
                new ValidFileCase("a line rest",
                    () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, Double.toString(VALID_LINE_REST_SS)),
                    song -> song.getLineRest().valueSs(),
                    VALID_LINE_REST_SS),
                new ValidFileCase("a row height adjustment",
                    () -> withField(
                        MiscellaneousField.ROW_HEIGHT_ADJUSTMENT, Double.toString(VALID_ROW_HEIGHT_ADJUSTMENT_SS)),
                    song -> song.getRowHeightAdjustmentSs().value(),
                    VALID_ROW_HEIGHT_ADJUSTMENT_SS),
                new ValidFileCase("a position of a note",
                    () -> withNoteOffset(Double.toString(VALID_NOTE_OFFSET_TENTHS)),
                    song -> song.getLine(0).getElement(0).getUserXOffset().value(),
                    VALID_NOTE_OFFSET_TENTHS / MusicXmlUnits.TENTHS_PER_STAFF_SPACE)
            ));
        }

        private static Stream<ValidFileCase> limitFontSizeCases() {
            return Stream.of(FontKey.values()).flatMap(key -> Stream.of(key.sizes().least(), key.sizes().greatest())
                .map(size -> new ValidFileCase(
                    "a " + key + " font size of " + size.points(),
                    () -> withFontSize(key, Integer.toString(size.points())),
                    song -> fontPoints(song, key),
                    size.points())));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("validFileCases")
        void testAFileThatStatesAValidNumberIsReadWithThatNumber(ValidFileCase testCase) throws Exception {
            var song = parse(testCase.document().call());

            // The line width of a file with no margins comes back as the paper less two margins.
            assertThat(testCase.numberRead().applyAsDouble(song))
                .isCloseTo(testCase.expected(), within(READ_TOLERANCE_SS));
        }

        static Stream<DecimalFontSizeCase> decimalFontSizeCases() {
            return Stream.of(FontSizePlace.values()).flatMap(place -> Stream.of(
                new DecimalFontSizeCase(place, WHOLE_FONT_SIZE + HALF, WHOLE_FONT_SIZE + 1),
                new DecimalFontSizeCase(place, WHOLE_FONT_SIZE + LESS_THAN_HALF, WHOLE_FONT_SIZE)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("decimalFontSizeCases")
        void testADecimalFontSizeIsReadAsTheNearestWholeSize(DecimalFontSizeCase testCase) throws Exception {
            var place = testCase.place();
            var song = parse(place.document(Double.toString(testCase.stated())));

            assertThat(fontPoints(song, place.key)).isEqualTo(testCase.expected());
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(FontSizePlace.class)
        void testAFileThatDoesNotStatePointSizesIsReadAsStatingDocumentPixels(FontSizePlace place) throws Exception {
            var song = parse(withoutPointSizes(place.document(Integer.toString(OLDER_FONT_SIZE))));

            assertThat(fontPoints(song, place.key)).isEqualTo(POINTS_OF_OLDER_FONT_SIZE);
        }

        private record OutOfRangeFontSizeCase(FontKey key, int stated, FontSize expected, FontSizeLimit limit) {

            @Override
            public String toString() {
                return "a " + key + " font size of " + stated + " → " + expected.points();
            }
        }

        static Stream<OutOfRangeFontSizeCase> outOfRangeFontSizeCases() {
            return Stream.of(FontKey.values()).flatMap(key -> {
                var least = key.sizes().least();
                var greatest = key.sizes().greatest();

                return Stream.of(
                    new OutOfRangeFontSizeCase(key, least.points() - 1, least, FontSizeLimit.LEAST),
                    new OutOfRangeFontSizeCase(key, greatest.points() + 1, greatest, FontSizeLimit.GREATEST));
            });
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("outOfRangeFontSizeCases")
        void testAFontSizeOutsideTheRangeOfItsRoleBecomesTheNearestLimitAndIsReportedOnce(
            OutOfRangeFontSizeCase testCase
        ) throws Exception {
            var key = testCase.key();

            var loaded = parseResult(withFontSize(key, Integer.toString(testCase.stated())));

            assertThat(loaded.report().changes()).containsExactly(fontSizeChange(key, testCase.limit()));
            assertThat(fontPoints(EditRelay.open(loaded), key)).isEqualTo(testCase.expected().points());
        }

        @Test
        void testASizeThatACreditAndAFontFieldBothStateTooLargeIsReportedOnce() throws Exception {
            var tooLarge = Integer.toString(FontKey.TITLE.sizes().greatest().points() + 1);
            var document = withFontSize(FontKey.TITLE, tooLarge).replace(
                TEST_DEFAULTS,
                TEST_DEFAULTS + element(MusicXmlTags.CREDIT, titleCreditBody(tooLarge)));

            assertThat(parseResult(document).report().changes())
                .containsExactly(fontSizeChange(FontKey.TITLE, FontSizeLimit.GREATEST));
        }

        private static ReportedChange fontSizeChange(FontKey key, FontSizeLimit limit) {
            return new ReportedChange(
                ChangeHeading.FONT_SIZES_CHANGED, new ChangeReason.FontSizeLimited(key, limit), null);
        }

        /** The children of a {@code <credit>} that states {@code sizeText} as the size of the title. */
        private static String titleCreditBody(String sizeText) {
            var face = DocumentFonts.defaultFonts().getFont(CreditType.TITLE.fontKey).getPSName();

            return creditType(CreditType.TITLE.token()) +
                '<' + MusicXmlTags.CREDIT_WORDS + ' ' + attr(MusicXmlTags.ATTR_FONT_FAMILY, face) + ' ' +
                    attr(MusicXmlTags.ATTR_FONT_SIZE, sizeText) + '>' +
                "text" + closeTag(MusicXmlTags.CREDIT_WORDS);
        }

        /** @param tag an element of {@code <defaults>} that states a font */
        private static String withSizeOfFontElement(String tag, String sizeText) {
            return scoreWithMeasureBody(middleCEighth()).replaceFirst(
                "(<" + tag + "[^>]*? " + MusicXmlTags.ATTR_FONT_SIZE + "=\")[^\"]*", "$1" + sizeText);
        }

        private static String withoutPointSizes(String document) {
            var without = document.replaceFirst(
                "<" + MusicXmlTags.SUPPORTS + "[^>]*\"" + SupportedFeature.FONT_SIZE.element + "\"[^>]*/>", "");

            if (without.equals(document)) {
                throw new AssertionError("the fixture reaches the case only if the file declares point sizes");
            }

            return without;
        }

        private static String withPageWidth(String pageWidth) {
            return scoreWithMeasureBody(middleCEighth()).replace(TEST_DEFAULTS, defaults(pageWidth));
        }

        /** A file on Letter paper that states {@code pageHeight} and {@code pageMargins}. */
        private static String withLetterPage(String pageHeight, String pageMargins) {
            return scoreWithMeasureBody(middleCEighth()).replace(
                TEST_DEFAULTS,
                defaultsWithPageLayout(
                    element(MusicXmlTags.PAGE_HEIGHT, pageHeight)
                        + element(MusicXmlTags.PAGE_WIDTH, LETTER_WIDTH_TENTHS)
                        + pageMargins));
        }

        private static String withField(MiscellaneousField field, String text) {
            return scoreWithIdentification("", miscellaneousField(field, text));
        }

        /** A file whose font of {@code key} states a face that exists and {@code sizeText} as its size. */
        private static String withFontSize(FontKey key, String sizeText) {
            return scoreWithIdentification("", fontNameField(key) + fontSizeField(key, sizeText));
        }

        private static int fontPoints(Song song, FontKey key) {
            return song.getFonts().get(key).size().points();
        }

        /** The written file of a song with one note, whose stated offset is then replaced. */
        private static String withNoteOffset(String relativeX) throws Exception {
            var song = SongFactory.buildSong(line -> line.append(movedSideways(crotchet(), WRITTEN_OFFSET_SS)));
            var written = writeToString(song);
            var offsetAttribute = Pattern.compile(Pattern.quote(MusicXmlTags.ATTR_RELATIVE_X) + "=\"[^\"]*\"");
            var damaged = offsetAttribute.matcher(written)
                .replaceFirst(attr(MusicXmlTags.ATTR_RELATIVE_X, relativeX));

            if (damaged.equals(written)) {
                throw new AssertionError("the fixture reaches the case only if the writer states the offset");
            }

            return damaged;
        }
    }

    /**
     * Before the first line that a document starts, it may hold its {@code <attributes>} and one
     * {@code <direction>} that states the song's tempo. A {@code <key>}, a barline, a note, a second
     * {@code <direction>} or a {@code <direction>} that is no tempo or holds more than one, such as a
     * wedge or an annotation's words, needs a line, and a document that puts one there is refused.
     */
    @Nested
    class ContentBeforeTheFirstLine {

        private static final int BPM = 92;

        private static final String WEDGE_CRESCENDO = "crescendo";

        private static final String TEMPO =
            tempo(NoteTypeMapping.toMusicXml(NoteValue.QUARTER), Integer.toString(BPM));

        static Stream<DocumentCase> refusedCases() {
            return Stream.of(
                new DocumentCase("a key",
                    () -> scoreWithKeyBeforeAnyLine("")),
                new DocumentCase("a barline",
                    () -> scoreWithMeasureBodyBeforeAnyLine(singleBarline())),
                new DocumentCase("a note",
                    () -> scoreWithMeasureBodyBeforeAnyLine(middleCEighth())),
                new DocumentCase("a second direction",
                    () -> scoreWithMeasureBodyBeforeAnyLine(metronome(TEMPO) + metronome(TEMPO))),
                new DocumentCase("a direction that is no tempo",
                    () -> scoreWithMeasureBodyBeforeAnyLine(annotationDirection())),
                new DocumentCase("a tempo that also holds a wedge",
                    () -> scoreWithMeasureBodyBeforeAnyLine(metronomeWithWedge(TEMPO, WEDGE_CRESCENDO))),
                new DocumentCase("a tempo that also holds an annotation's words",
                    () -> scoreWithMeasureBodyBeforeAnyLine(metronomeWithAnnotationWords(TEMPO))));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusedCases")
        void testAChildThatNeedsALineIsRefusedBeforeTheFirstLine(DocumentCase testCase) {
            assertRefused(testCase);
        }

        @Test
        void testATempoBeforeTheFirstLineIsTheSongsTempo() throws Exception {
            var song = parse(scoreWithMeasureBodyBeforeAnyLine(metronome(TEMPO)));

            assertThat(song.getTempo().beatsPerMinute().value()).isEqualTo(BPM);
            assertThat(song.getTempo().beat()).isEqualTo(BeatUnit.CROTCHET);
        }

        private static String singleBarline() {
            return barline(RightLeftMiddle.RIGHT, BarStyle.REGULAR, null, "");
        }
    }
}
