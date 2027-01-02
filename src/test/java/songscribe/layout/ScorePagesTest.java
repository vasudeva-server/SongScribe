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

package songscribe.layout;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MarginPosition;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.engraving.Staff;
import songscribe.font.DocumentFont;
import songscribe.font.FontKey;
import songscribe.font.TextMeasurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;

class ScorePagesTest extends UnitTest {

    /**
     * So many words on one line are wider than every paper size, in the font of each text block. As
     * footnotes they wrap.
     */
    private static final int MOST_WORDS = 50;

    /** A footnote of one word with this many repeats is wider than every paper size. */
    private static final int MOST_WORD_REPEATS = 50;

    private static final double ROUNDING_SS = 1e-6;

    private static final double WIDE_MARGIN_INCHES = 1.5;

    private static final double NARROW_MARGIN_INCHES = 0.5;

    private static final Consumer<Song> NO_TEXTS = _ -> {};

    private static final String WORD = "word";

    private enum LineCount {
        ONE, SEVERAL
    }

    /** What stands above the staves. Each of the two can be empty. */
    private record Header(MeasuredText title, MeasuredText subtitle) {

        private static final Header EMPTY = of("", "");

        private static Header of(String title, String subtitle) {
            return new Header(measured(title, FontKey.TITLE), measured(subtitle, FontKey.SUBTITLE));
        }

        private double widthSs() {
            return Math.max(title.width().value(), subtitle.width().value());
        }
    }

    private static MeasuredText measured(String text, FontKey fontKey) {
        return MeasuredText.of(text, fontKey.builtInFont().resolve());
    }

    /**
     * The pages of a song with one staff line.
     *
     * @param setTexts sets the texts below the staves
     */
    private static ScorePages pagesOf(PageSetup setup, Header header, Consumer<Song> setTexts) {
        var song = buildSong(line -> line.append(crotchet()));
        song.setPageSetup(setup);
        setTexts.accept(song);
        var fonts = song.getFonts();
        var textBlocks = new EnumMap<TextBlockKind, ScoreTextBlock>(TextBlockKind.class);

        for (var kind : TextBlockKind.values()) {
            var block = kind.block(song);

            if (block != null) {
                textBlocks.put(kind, block);
            }
        }

        return ScorePages.of(new ScorePages.Input(
            List.of(LineLayouts.layOut(song.getLine(0))),
            LyricFontMetrics.forFont(fonts.getFont(FontKey.LYRICS)),
            header.title(),
            header.subtitle(),
            textBlocks,
            new PageGeometry(setup, PageFooter.withNumbersIn(fonts.getFont(FontKey.PAGE_NUMBER))),
            PageNumbering.SONGS_OF_SEVERAL_PAGES));
    }

    private static String wordsOf(int count) {
        return (WORD + " ").repeat(count).strip();
    }

    /** @return the ink of the text, from the left edge of the content area */
    private static MeasuredText.InkSpan inkOnPage(ScorePages.Placement<ScorePages.Content.Text> placement) {
        var leftSs = placement.left().value();
        var ink = placement.content().text().ink();

        return new MeasuredText.InkSpan(
            new Ss(leftSs + ink.left().value()), new Ss(leftSs + ink.right().value()));
    }

    /**
     * Fails unless the ink is within the reach of the page, or starts at its left end when it is too wide.
     *
     * @param ink from the left edge of the content area
     * @return whether the reach is wide enough for the ink
     */
    private static ContentFit assertStaysWithinReach(
        PageGeometry geometry, MeasuredText.InkSpan ink, String description
    ) {
        var reach = geometry.reachPastContent();
        var reachLeftSs = -reach.left().value();
        var reachRightSs = geometry.lineWidth().value() + reach.right().value();
        var inkLeftSs = ink.left().value();
        var inkRightSs = ink.right().value();

        if (inkRightSs - inkLeftSs > reachRightSs - reachLeftSs) {
            assertThat(inkLeftSs).as("the left of %s, which is too wide", description)
                .isCloseTo(reachLeftSs, within(ROUNDING_SS));

            return ContentFit.CUT;
        }

        assertThat(inkLeftSs).as("the left of %s", description)
            .isGreaterThanOrEqualTo(reachLeftSs - ROUNDING_SS);
        assertThat(inkRightSs).as("the right of %s", description)
            .isLessThanOrEqualTo(reachRightSs + ROUNDING_SS);

        return ContentFit.FITS;
    }

    private record PageCase(PaperSize paper, MarginMirroring mirroring) {

        @Override
        public String toString() {
            return paper + ", mirroring " + mirroring;
        }
    }

    private static Stream<PageCase> pageCases() {
        return Stream.of(PaperSize.values())
            .flatMap(paper -> Stream.of(MarginMirroring.values()).map(mirroring -> new PageCase(paper, mirroring)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pageCases")
    void testAFootnoteStaysWithinTheReachUnlessItIsWiderThanTheReach(PageCase testCase) {
        var margins = PageMargins.DEFAULT
            .with(MarginPosition.LEFT, DocumentScale.inchesToSs(WIDE_MARGIN_INCHES))
            .with(MarginPosition.RIGHT, DocumentScale.inchesToSs(NARROW_MARGIN_INCHES));
        var setup = new PageSetup(testCase.paper(), margins, testCase.mirroring());
        var fits = EnumSet.noneOf(ContentFit.class);

        // One word, because a text of several words wraps and does not grow past the reach.
        for (var repeats = 1; repeats <= MOST_WORD_REPEATS; repeats++) {
            var footnotes = WORD.repeat(repeats);
            var pages = pagesOf(setup, Header.EMPTY, song -> song.setFootnotes(footnotes));
            var ink = inkOnPage(pages.textBlock(TextBlockKind.FOOTNOTES).getFirst());
            var expectedFit = assertStaysWithinReach(pages.geometry(), ink, "a word of " + repeats + " repeats");
            fits.add(expectedFit);

            assertThat(pages.contentFit()).as("%d repeats", repeats).isEqualTo(expectedFit);
        }

        assertThat(fits).as("the footnotes reach both cases").containsExactlyInAnyOrder(ContentFit.values());
    }

    private record FootnoteCase(String description, DocumentFont font, PageSetup setup) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** A new song's setup on A4, with side margins that leave a line of {@code lineWidth}. */
    private static PageSetup setupWithLineWidth(Ss lineWidth) {
        var setup = PageSetup.ofNewSong(PaperSize.A4);
        var side = new Ss((setup.paper().width().value() - lineWidth.value()) / 2);
        var margins = setup.margins().with(MarginPosition.LEFT, side).with(MarginPosition.RIGHT, side);

        return new PageSetup(setup.paper(), margins, MarginMirroring.NONE);
    }

    private static Stream<FootnoteCase> footnoteCases() {
        var builtIn = FontKey.FOOTNOTE.builtInFont();
        var greatest = builtIn.withSize(FontKey.FOOTNOTE.sizes().greatest());
        var newSongSetup = PageSetup.ofNewSong(PaperSize.A4);
        var narrowestSetup = setupWithLineWidth(MarginLimits.LEAST_LINE_WIDTH);

        return Stream.of(
            new FootnoteCase("built-in size, the line of a new song", builtIn, newSongSetup),
            new FootnoteCase("built-in size, the narrowest line", builtIn, narrowestSetup),
            new FootnoteCase("greatest size, the line of a new song", greatest, newSongSetup),
            new FootnoteCase("greatest size, the narrowest line", greatest, narrowestSetup));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("footnoteCases")
    void testFootnotesWrapWithinTheirGreatestWidthAndStandInTheCenter(FootnoteCase testCase) {
        var font = testCase.font().resolve();
        var greatestFootnoteWidthSs = DocumentScale.pxToSs(
            TextBlockKind.MAX_FOOTNOTE_WIDTH_EMS * font.getSize2D());
        var lineCounts = EnumSet.noneOf(LineCount.class);

        for (var words = 1; words <= MOST_WORDS; words++) {
            var footnotes = wordsOf(words);
            var pages = pagesOf(testCase.setup(), Header.EMPTY, song -> {
                song.setFonts(song.getFonts().withFonts(List.of(testCase.font())));
                song.setFootnotes(footnotes);
            });
            var placement = pages.textBlock(TextBlockKind.FOOTNOTES).getFirst();
            var lineWidthSs = pages.geometry().lineWidth().value();
            var wrapWidthSs = Math.min(greatestFootnoteWidthSs, lineWidthSs);
            var widthSs = placement.width().value();
            var leftSs = placement.left().value();
            var lines = placement.content().text().lines();
            lineCounts.add(lines.size() == 1 ? LineCount.ONE : LineCount.SEVERAL);

            assertThat(widthSs).as("the width with %d words", words)
                .isLessThanOrEqualTo(wrapWidthSs + ROUNDING_SS);
            assertThat(lines.subList(0, lines.size() - 1)).as("the lines that break with %d words", words)
                .allSatisfy(line -> {
                    var withNextWord = line.text() + " " + WORD;
                    assertThat(TextMeasurement.textWidthSs(font, withNextWord).value())
                        .isGreaterThan(wrapWidthSs - ROUNDING_SS);
                });
            assertThat(leftSs).as("the space left and right with %d words", words)
                .isCloseTo(lineWidthSs - leftSs - widthSs, within(ROUNDING_SS));
            assertThat(lines).as("the lines with %d words", words)
                .allSatisfy(line -> assertThat(line.x().value()).isZero());
        }

        assertThat(lineCounts).as("the footnotes reach both cases")
            .containsExactlyInAnyOrder(LineCount.values());
    }

    private static Stream<TextBlockKind> kindsThatFollowTheStaves() {
        return Stream.of(TextBlockKind.values()).filter(kind -> kind != TextBlockKind.PINNED_TO_LAST_PAGE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("kindsThatFollowTheStaves")
    void testTheBlocksAfterTheStavesMoveAsOneText(TextBlockKind grownKind) {
        var setup = PageSetup.ofNewSong(PaperSize.A4);
        var fits = EnumSet.noneOf(ContentFit.class);

        for (var words = 1; words <= MOST_WORDS; words++) {
            var grownText = wordsOf(words);
            Function<TextBlockKind, String> textOf = kind -> kind == grownKind ? grownText : wordsOf(1);
            var pages = pagesOf(setup, Header.EMPTY, song -> {
                song.setUnderLyrics(textOf.apply(TextBlockKind.UNDER_LYRICS));
                song.setBanglaLyrics(textOf.apply(TextBlockKind.BANGLA));
                song.setTranslatedLyrics(textOf.apply(TextBlockKind.TRANSLATION));
            });

            assertThat(kindsThatFollowTheStaves()).as("the blocks with a text")
                .allSatisfy(kind -> assertThat(pages.textBlock(kind)).isNotEmpty());

            var placements = kindsThatFollowTheStaves().flatMap(kind -> pages.textBlock(kind).stream()).toList();
            var leftSs = placements.getFirst().left().value();

            assertThat(placements).as("the left edges with %d words", words)
                .allSatisfy(placement ->
                    assertThat(placement.left().value()).isCloseTo(leftSs, within(ROUNDING_SS)));

            var ink = placements.stream()
                .map(ScorePagesTest::inkOnPage)
                .reduce(MeasuredText.InkSpan::union)
                .orElseThrow();
            fits.add(assertStaysWithinReach(pages.geometry(), ink, words + " words"));
        }

        assertThat(fits).as("the blocks reach both cases").containsExactlyInAnyOrder(ContentFit.values());
    }

    @ParameterizedTest
    @EnumSource(PaperSize.class)
    void testAStaffLineThatPassesTheBottomOfTheContentIsCut(PaperSize paper) {
        var contentHeightSs = MarginLimits.LEAST_CONTENT_HEIGHT.value();
        var bottom = new Ss(paper.height().value() - PageMargins.DEFAULT.top().value() - contentHeightSs);
        var setup = new PageSetup(
            paper, PageMargins.DEFAULT.with(MarginPosition.BOTTOM, bottom), MarginMirroring.NONE);
        // The gap alone leaves the height of a staff, so less than that is left below the title.
        var titleWord = measured("Title", FontKey.TITLE);
        var gap = new Ss(contentHeightSs - Staff.STAFF_HEIGHT_SS);
        var title = MeasuredText.headed(new MeasuredText.Headed(titleWord, gap, titleWord));

        var pages = pagesOf(setup, new Header(title, Header.EMPTY.subtitle()), NO_TEXTS);

        var firstLine = pages.lines().getFirst();
        assertThat(firstLine.top().value() + firstLine.height().value())
            .isGreaterThan(pages.geometry().contentHeight().value());
        assertThat(firstLine.content().fit()).isEqualTo(ContentFit.CUT);
        assertThat(pages.contentFit()).isEqualTo(ContentFit.CUT);
    }

    /**
     * The ink of one line of the title or the subtitle.
     *
     * @param bottomSs measured down from the top of the content area
     */
    private record HeaderRow(Footprint ink, double bottomSs) {

        private boolean isOver(MarkRectangle rectangle) {
            var footprint = rectangle.footprint();
            var sidewaysDistanceSs = Math.max(
                footprint.xSs() - ink.rightXSs(), ink.xSs() - footprint.rightXSs());

            return sidewaysDistanceSs < ScorePages.TITLE_CLEARANCE_SS;
        }
    }

    /** @param topSs measured down from the top of the content area */
    private record MarkRectangle(Footprint footprint, double topSs) {}

    private static List<HeaderRow> headerRowsOf(
        List<ScorePages.Placement<ScorePages.Content.Text>> headerPlacements
    ) {
        var rows = new ArrayList<HeaderRow>();

        for (var placement : headerPlacements) {
            for (var line : placement.content().text().lines()) {
                var ink = line.ink();

                if (ink != null) {
                    rows.add(new HeaderRow(
                        Footprint.spanning(ink.left().value(), ink.right().value())
                            .shiftedBy(placement.left().value()),
                        placement.top().value() + line.bottom().value()));
                }
            }
        }

        return rows;
    }

    /**
     * The regions of the credits and of the song's tempo mark. The staff, the clef and the note are too
     * low to decide the place of the line.
     */
    private static List<MarkRectangle> markRectanglesOf(
        ScorePages.Placement<ScorePages.Content.StaffLine> linePlacement
    ) {
        var layout = linePlacement.content().layout();
        var midlineSs = linePlacement.top().value() + layout.paintAboveMidlineSs();
        var decorationLayouts = layout.decorationLayouts();
        var attribution = decorationLayouts.attribution();
        var songTempoMark = decorationLayouts.songTempoMark();
        assertThat(attribution).isNotNull();
        assertThat(songTempoMark).isNotNull();

        return Stream.of(attribution, songTempoMark)
            .flatMap(mark -> mark.content().regions().all().stream()
                .map(region -> new MarkRectangle(
                    region.footprintAt(mark.xSs()), midlineSs + mark.ySs() + region.yOffsetSs())))
            .toList();
    }

    /** @param headerWith the header with the growing text in it */
    private record HeaderCase(String description, Function<String, Header> headerWith) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<HeaderCase> headerCases() {
        return Stream.of(
            new HeaderCase("a title alone", text -> Header.of(text, "")),
            new HeaderCase("a long subtitle under a short title", text -> Header.of("g", text)),
            new HeaderCase("a short subtitle under a long title", text -> Header.of(text, "g")),
            new HeaderCase("a title of two rows, the wide one first", text -> Header.of(text + "\ng", "")),
            new HeaderCase("a title of two rows, the wide one last", text -> Header.of("g\n" + text, "")));
    }

    /** The credits are at the right end of the line, the tempo mark at the left, and the header in the center. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("headerCases")
    void testTheFirstLineIsAsHighAsTheDistancesUnderTheTitleLetItBe(HeaderCase testCase) {
        var setup = PageSetup.ofNewSong(PaperSize.A4);
        var lineWidthSs = setup.lineWidth().value();
        var headerWith = testCase.headerWith();
        var text = new StringBuilder("g");
        var hasRectangleUnderRow = new HashSet<Boolean>();

        for (var header = headerWith.apply(text.toString());
             header.widthSs() < lineWidthSs;
             header = headerWith.apply(text.append('g').toString())) {

            var pages = pagesOf(setup, header, NO_TEXTS);
            var headerPlacements = Stream.concat(pages.title().stream(), pages.subtitle().stream()).toList();
            var lastPlacement = headerPlacements.getLast();
            var headerBottomSs = lastPlacement.top().value() + lastPlacement.height().value();
            var linePlacement = pages.lines().getFirst();
            var spareAboveLineSs =
                linePlacement.top().value() - headerBottomSs - ScorePages.SPACE_BELOW_HEADER_SS;
            var rectangles = markRectanglesOf(linePlacement);
            var sparesAboveRectanglesSs = headerRowsOf(headerPlacements).stream()
                .flatMap(row -> rectangles.stream()
                    .filter(row::isOver)
                    .map(rectangle -> rectangle.topSs() - row.bottomSs() - ScorePages.TITLE_CLEARANCE_SS))
                .toList();
            hasRectangleUnderRow.add(!sparesAboveRectanglesSs.isEmpty());

            assertThat(spareAboveLineSs).as("the spare space above the line, %s", text)
                .isGreaterThanOrEqualTo(-ROUNDING_SS);
            assertThat(sparesAboveRectanglesSs).as("the spare space above each mark under a row, %s", text)
                .allSatisfy(spareSs -> assertThat(spareSs).isGreaterThanOrEqualTo(-ROUNDING_SS));

            var leastSpareSs = sparesAboveRectanglesSs.stream().reduce(spareAboveLineSs, Math::min);
            assertThat(leastSpareSs).as("the least spare space, %s", text).isCloseTo(0.0, within(ROUNDING_SS));
        }

        assertThat(hasRectangleUnderRow).as("the steps with a mark under a row, and those without")
            .containsExactlyInAnyOrder(true, false);
    }
}
