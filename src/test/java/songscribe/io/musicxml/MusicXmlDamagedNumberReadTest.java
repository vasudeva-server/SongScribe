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

package songscribe.io.musicxml;

import java.util.concurrent.Callable;
import java.util.function.ToDoubleFunction;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementWrite;
import songscribe.dom.LineRest;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.Ss;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.TEST_DEFAULTS;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.defaults;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * A file that states a number which the song cannot hold is refused, and no song is made from it.
 * The corpus is the damaged files below, each one with one number that is out of its range: a page
 * width that is not positive or not finite, a line rest below {@link LineRest#MIN_SS} or not
 * finite, a row height adjustment that is no number, a font size that is not a whole number or lies
 * outside {@link FontSize#MIN}..{@link FontSize#MAX}, and a position of a note that is outside the
 * range of a {@code double}.
 */
class MusicXmlDamagedNumberReadTest extends UnitTest {

    /** A decimal with more digits before the point than a {@code double} can hold. */
    private static final String OUT_OF_RANGE = "1E+400";

    private static final double VALID_PAGE_WIDTH_TENTHS = 1000.0;
    private static final double VALID_LINE_REST_SS = 3.5;
    private static final double VALID_ROW_HEIGHT_ADJUSTMENT_SS = 1.5;
    private static final double VALID_NOTE_OFFSET_TENTHS = 25.0;

    private static final String DECIMAL_FONT_SIZE = "12.5";
    private static final String NOT_A_NUMBER = "NaN";
    private static final String INFINITY = "Infinity";
    private static final String ZERO = "0";
    private static final String NEGATIVE = "-1";

    private static final String BELOW_MINIMUM_LINE_REST = Double.toString(LineRest.MIN_SS / 2);

    /**
     * @param document the damaged file's text
     */
    private record DamagedFileCase(String description, Callable<String> document) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DamagedFileCase> damagedFileCases() {
        return Stream.of(
            new DamagedFileCase("a page width of zero", () -> withPageWidth(ZERO)),
            new DamagedFileCase("a negative page width", () -> withPageWidth(NEGATIVE)),
            new DamagedFileCase("a page width outside the range of a double", () -> withPageWidth(OUT_OF_RANGE)),
            new DamagedFileCase("a line rest below the minimum",
                () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, BELOW_MINIMUM_LINE_REST)),
            new DamagedFileCase("a line rest that is no number",
                () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, NOT_A_NUMBER)),
            new DamagedFileCase("a line rest that is not finite",
                () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, INFINITY)),
            new DamagedFileCase("a row height adjustment that is no number",
                () -> withField(MiscellaneousField.ROW_HEIGHT_ADJUSTMENT, NOT_A_NUMBER)),
            new DamagedFileCase("a font size below the minimum", () -> withTitleFontSize(Integer.toString(FontSize.MIN - 1))),
            new DamagedFileCase("a font size above the maximum", () -> withTitleFontSize(Integer.toString(FontSize.MAX + 1))),
            new DamagedFileCase("a font size that is not a whole number", () -> withTitleFontSize(DECIMAL_FONT_SIZE)),
            new DamagedFileCase("a position of a note outside the range of a double", () -> withNoteOffset(OUT_OF_RANGE))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("damagedFileCases")
    void testAFileThatStatesANumberTheSongCannotHoldIsRefused(DamagedFileCase testCase) {
        assertThatThrownBy(() -> parse(testCase.document().call())).isInstanceOf(DamagedDocumentException.class);
    }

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

    static Stream<ValidFileCase> validFileCases() {
        return Stream.of(
            new ValidFileCase("a page width",
                () -> withPageWidth(Double.toString(VALID_PAGE_WIDTH_TENTHS)),
                song -> song.getLineWidthSs().value(),
                VALID_PAGE_WIDTH_TENTHS / MusicXmlUnits.TENTHS_PER_STAFF_SPACE),
            new ValidFileCase("a line rest",
                () -> withField(MiscellaneousField.DEFAULT_REST_LENGTH, Double.toString(VALID_LINE_REST_SS)),
                song -> song.getLineRest().valueSs(),
                VALID_LINE_REST_SS),
            new ValidFileCase("a row height adjustment",
                () -> withField(MiscellaneousField.ROW_HEIGHT_ADJUSTMENT, Double.toString(VALID_ROW_HEIGHT_ADJUSTMENT_SS)),
                song -> song.getRowHeightAdjustmentSs().value(),
                VALID_ROW_HEIGHT_ADJUSTMENT_SS),
            new ValidFileCase("the minimum font size",
                () -> withTitleFontSize(Integer.toString(FontSize.MIN)),
                MusicXmlDamagedNumberReadTest::titleFontSize,
                FontSize.MIN),
            new ValidFileCase("the maximum font size",
                () -> withTitleFontSize(Integer.toString(FontSize.MAX)),
                MusicXmlDamagedNumberReadTest::titleFontSize,
                FontSize.MAX),
            new ValidFileCase("a position of a note",
                () -> withNoteOffset(Double.toString(VALID_NOTE_OFFSET_TENTHS)),
                song -> song.getLine(0).getElement(0).getUserXOffset().value(),
                VALID_NOTE_OFFSET_TENTHS / MusicXmlUnits.TENTHS_PER_STAFF_SPACE)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validFileCases")
    void testAFileThatStatesAValidNumberIsReadWithThatNumber(ValidFileCase testCase) throws Exception {
        var song = parse(testCase.document().call());

        assertThat(testCase.numberRead().applyAsDouble(song)).isEqualTo(testCase.expected());
    }

    private static String withPageWidth(String pageWidth) {
        return scoreWithMeasureBody(middleCEighth()).replace(TEST_DEFAULTS, defaults(pageWidth));
    }

    private static String withField(MiscellaneousField field, String text) {
        return scoreWithIdentification("", miscellaneousField(field, text));
    }

    /** A file whose title font states a face that exists and {@code sizeText} as its size. */
    private static String withTitleFontSize(String sizeText) {
        var fontFields = FontFields.from(FontKey.TITLE);
        var face = DocumentFonts.defaultFonts().getFont(FontKey.TITLE).getPSName();

        return scoreWithIdentification(
            "", miscellaneousField(fontFields.name(), face) + miscellaneousField(fontFields.size(), sizeText));
    }

    private static double titleFontSize(Song song) {
        return song.getFonts().getFont(FontKey.TITLE).getSize();
    }

    /** The written file of a song with one note, whose stated offset is then replaced. */
    private static String withNoteOffset(String relativeX) throws Exception {
        var song = SongFactory.buildSong(line -> {
            var note = crotchet();
            ElementWrite.writeDetached(note, new ElementWrite.SetUserXOffset(new Ss(1.0)));
            line.append(note);
        });
        var written = writeToString(song);
        var offsetAttribute = Pattern.compile(Pattern.quote(MusicXmlTags.ATTR_RELATIVE_X) + "=\"[^\"]*\"");
        var damaged = offsetAttribute.matcher(written).replaceFirst(attr(MusicXmlTags.ATTR_RELATIVE_X, relativeX));

        if (damaged.equals(written)) {
            throw new AssertionError("the fixture reaches the case only if the writer states the offset");
        }

        return damaged;
    }
}
