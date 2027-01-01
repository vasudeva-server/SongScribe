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

import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeReason;
import songscribe.dom.DocumentScale;
import songscribe.dom.EditRelay;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MarginName;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.ReportedChange;
import songscribe.dom.Ss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.TEST_DEFAULTS;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.defaults;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.defaultsWithPageLayout;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/** What the margins and the line width of a file become when the file is read. */
class PageMarginsReadTest extends UnitTest {

    private static final double TOLERANCE_SS = 1e-6;

    private static final String PAGE_MARGINS = "page-margins";

    private static final String BOTH = "both";

    private static final String ODD = "odd";

    private static final String EVEN = "even";

    /** The widest line on Letter: its width less the two printable margins. */
    private static final double WIDEST_LETTER_LINE_INCHES =
        PaperSize.LETTER.widthInches() - 2 * DocumentScale.ssToInches(PageMargins.PRINTABLE_MARGIN);

    private static final double LEAST_LINE_INCHES = DocumentScale.ssToInches(MarginLimits.LEAST_LINE_WIDTH);

    private static final double WIDER_THAN_LETTER_TENTHS = 1200;

    private static final double SHORTER_THAN_LEAST_TENTHS = 600;

    private record ReadCase(
        String description, String document, PageSetup expected, List<ChangeReason> reasons) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** A {@code <page-margins>} of the values in inches; a {@code null} value or type is left out. */
    private static String pageMargins(
        @Nullable String type,
        @Nullable Double left,
        @Nullable Double right,
        @Nullable Double top,
        @Nullable Double bottom) {

        var open = type == null
            ? openTag(PAGE_MARGINS)
            : openTag(PAGE_MARGINS, MusicXmlRoundTripSupport.ATTR_TYPE, type);

        return open
            + margin(MusicXmlTags.LEFT_MARGIN, left)
            + margin(MusicXmlTags.RIGHT_MARGIN, right)
            + margin(MusicXmlTags.TOP_MARGIN, top)
            + margin(MusicXmlTags.BOTTOM_MARGIN, bottom)
            + closeTag(PAGE_MARGINS);
    }

    private static String margin(String tag, @Nullable Double inches) {
        return inches == null ? "" : element(tag, tenths(DocumentScale.inchesToSs(inches)));
    }

    private static String tenths(Ss length) {
        return Double.toString(length.value() * MusicXmlUnits.TENTHS_PER_STAFF_SPACE);
    }

    private static String document(PaperSize paper, @Nullable String versoFirst, String... marginElements) {
        var pageLayout = element(MusicXmlTags.PAGE_HEIGHT, tenths(paper.height()))
            + element(MusicXmlTags.PAGE_WIDTH, tenths(paper.width()))
            + String.join("", marginElements);
        var score = versoFirst == null
            ? scoreWithMeasureBody(middleCEighth())
            : scoreWithIdentification("", miscellaneousField(MiscellaneousField.VERSO_FIRST, versoFirst));

        return score.replace(TEST_DEFAULTS, defaultsWithPageLayout(pageLayout));
    }

    private static PageMargins margins(double left, double right, double top, double bottom) {
        return new PageMargins(
            DocumentScale.inchesToSs(top), DocumentScale.inchesToSs(bottom),
            DocumentScale.inchesToSs(left), DocumentScale.inchesToSs(right));
    }

    /** A document whose one element has margins that are made legal for Letter. */
    private static ReadCase illegal(
        String description, double left, double right, double top, double bottom, ChangeReason reason) {

        var paper = PaperSize.LETTER;
        var legal = MarginLimits.legal(paper, margins(left, right, top, bottom));

        return new ReadCase(
            description,
            document(paper, null, pageMargins(BOTH, left, right, top, bottom)),
            new PageSetup(paper, legal, MarginMirroring.NONE),
            List.of(reason));
    }

    private static ReadCase unusable(String description, @Nullable String versoFirst, String... marginElements) {
        var paper = PaperSize.A4;

        return new ReadCase(
            description,
            document(paper, versoFirst, marginElements),
            PageSetup.ofNewSong(paper),
            List.of(ChangeReason.General.PAGE_MARGINS_UNUSABLE));
    }

    /** A document with a line width and no margins, on Letter. */
    private static ReadCase lineOnly(
        String description, String pageWidth, double expectedLineInches, List<ChangeReason> reasons) {

        var paper = PaperSize.LETTER;
        var side = (paper.widthInches() - expectedLineInches) / 2;
        var expected = new PageSetup(
            paper,
            new PageMargins(
                PageMargins.DEFAULT.top(), PageMargins.DEFAULT.bottom(),
                DocumentScale.inchesToSs(side), DocumentScale.inchesToSs(side)),
            MarginMirroring.NONE);

        return new ReadCase(
            description,
            scoreWithMeasureBody(middleCEighth()).replace(TEST_DEFAULTS, defaults(pageWidth)),
            expected,
            reasons);
    }

    private static Stream<ReadCase> readCases() {
        var odd = pageMargins(ODD, 1.0, 0.5, 0.5, 0.75);
        var even = pageMargins(EVEN, 0.5, 1.0, 0.5, 0.75);
        var both = pageMargins(BOTH, 0.5, 0.5, 0.5, 0.75);

        return Stream.of(
            illegal("a margin below its least value", 0.1, 0.5, 0.5, 0.75,
                new ChangeReason.MarginTooSmall(MarginName.LEFT)),
            illegal("a margin of zero", 0.5, 0.5, 0, 0.75, new ChangeReason.MarginTooSmall(MarginName.TOP)),
            illegal("a negative margin", 0.5, 0.5, 0.5, -1, new ChangeReason.MarginTooSmall(MarginName.BOTTOM)),
            illegal("margins that leave no line", 5, 6, 0.5, 0.75,
                ChangeReason.General.MARGINS_LEAVE_SHORT_LINE),
            illegal("margins that leave too little height", 0.5, 0.5, 5, 5.5,
                ChangeReason.General.MARGINS_LEAVE_LOW_CONTENT),
            unusable("only an even element", null, even),
            unusable("only an odd element", null, odd),
            unusable("both with odd", null, both, odd),
            unusable("an element with no type", null, pageMargins(null, 0.5, 0.5, 0.5, 0.75)),
            unusable("an even element that is not the odd one exchanged", null,
                odd, pageMargins(EVEN, 1.0, 0.5, 0.5, 0.75)),
            unusable("an element that lacks a margin", null, pageMargins(BOTH, 0.5, 0.5, 0.5, null)),
            unusable("verso-first with a text other than true", "no", odd, even),
            unusable("verso-first with both", MiscellaneousField.TRUE, both),
            lineOnly("a line wider than the widest", Double.toString(WIDER_THAN_LETTER_TENTHS),
                WIDEST_LETTER_LINE_INCHES, List.of(ChangeReason.General.LINE_TOO_WIDE_FOR_PAGE)),
            lineOnly("the widest line", tenths(DocumentScale.inchesToSs(WIDEST_LETTER_LINE_INCHES)),
                WIDEST_LETTER_LINE_INCHES, List.of()),
            lineOnly("a line shorter than the least", Double.toString(SHORTER_THAN_LEAST_TENTHS),
                LEAST_LINE_INCHES, List.of(ChangeReason.General.LINE_TOO_SHORT)),
            lineOnly("the least line", tenths(DocumentScale.inchesToSs(LEAST_LINE_INCHES)),
                LEAST_LINE_INCHES, List.of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("readCases")
    void testTheFileIsReadWithLegalMarginsAndAReportOfEachChange(ReadCase testCase) throws Exception {
        var loaded = parseResult(testCase.document());
        var reasons = loaded.report().changes().stream().map(ReportedChange::reason).toList();
        var pageSetup = EditRelay.open(loaded).getPageSetup();

        assertThat(reasons).containsExactlyInAnyOrderElementsOf(testCase.reasons());

        var expected = testCase.expected();
        assertThat(pageSetup.paper()).isEqualTo(expected.paper());
        assertThat(pageSetup.mirroring()).isEqualTo(expected.mirroring());
        assertThat(pageSetup.margins().top().value())
            .isCloseTo(expected.margins().top().value(), within(TOLERANCE_SS));
        assertThat(pageSetup.margins().bottom().value())
            .isCloseTo(expected.margins().bottom().value(), within(TOLERANCE_SS));
        assertThat(pageSetup.margins().left().value())
            .isCloseTo(expected.margins().left().value(), within(TOLERANCE_SS));
        assertThat(pageSetup.margins().right().value())
            .isCloseTo(expected.margins().right().value(), within(TOLERANCE_SS));
    }
}
