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

package songscribe.ui;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.print.Printable;
import java.lang.reflect.InvocationTargetException;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.Fixtures;
import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.Ss;
import songscribe.engraving.Staff;
import songscribe.font.TextMeasurement;
import songscribe.layout.ContentFit;
import songscribe.layout.PageFooter;
import songscribe.layout.PageNumbering;
import songscribe.layout.ScorePages;
import songscribe.layout.ScorePages.Content;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.SongDocument;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ScorePrintableTest extends UnitTest {

    private static final String TWO_PAGE_SONG = "two-pages";

    private static final String TALL_LYRICS_SONG = "lyrics-taller-than-page";

    private static final String ONE_PAGE_SONG = "footnotes-and-bangla";

    private static final String LINE_MARKS_SONG = "lyric-line-marks";

    /** A footnote of one word with this many repeats is wider than every paper size. */
    private static final int MOST_FOOTNOTE_WORD_REPEATS = 50;

    /** How far antialiasing can carry ink past the edge of what is drawn. */
    private static final int ANTIALIAS_PX = 1;

    /** How far an edge of drawn ink can be from where the measurement puts it. */
    private static final int INK_TOLERANCE_PX = 2;

    /** Absorbs the rounding of a size in inches made into points. */
    private static final double PAPER_TOLERANCE_POINTS = 1e-6;

    private static final int WHITE_RGB = Color.WHITE.getRGB();

    private PaperSize storedPageSize = PaperSize.LETTER;

    private boolean storedAlwaysShowPageNumbers = false;

    @BeforeAll
    void storeThePreferences() throws Exception {
        storedPageSize = onEventThread(() -> Prefs.get(PrefsKey.PAGE_SIZE));
        storedAlwaysShowPageNumbers = onEventThread(() -> Prefs.get(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS));
    }

    @AfterAll
    void restoreThePreferences() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Prefs.put(PrefsKey.PAGE_SIZE, storedPageSize);
            Prefs.put(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS, storedAlwaysShowPageNumbers);
        });
    }

    private static <T> T onEventThread(Supplier<T> supplier)
        throws InterruptedException, InvocationTargetException {

        var result = new AtomicReference<T>();
        SwingUtilities.invokeAndWait(() -> result.set(supplier.get()));

        return result.get();
    }

    private ScoreView viewOf(String fixtureName, PaperSize pageSize)
        throws InterruptedException, InvocationTargetException, URISyntaxException {

        var file = Fixtures.file(fixtureName);

        return onEventThread(() -> {
            Prefs.put(PrefsKey.PAGE_SIZE, pageSize);
            Prefs.put(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS, false);
            var scoreView = new ScoreView(SongDocument.blank(messageCenter), messageCenter);
            assertThat(scoreView.openFile(file)).isTrue();

            return scoreView;
        });
    }

    /**
     * @param pageSetup what the song gets on a paper
     * @param footnote the footnotes that replace those of the fixture, or {@code null} to keep them
     */
    private record PrintCase(
        String description,
        String fixtureName,
        Function<PaperSize, PageSetup> pageSetup,
        @Nullable String footnote,
        ContentFit expectedFit
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record PaperPrintCase(PaperSize paper, PrintCase printCase) {

        @Override
        public String toString() {
            return printCase + " on " + paper;
        }
    }

    private static PageSetup setupOf(
        PaperSize paper, double top, double bottom, double left, double right, MarginMirroring mirroring) {

        var margins = new PageMargins(
            DocumentScale.inchesToSs(top), DocumentScale.inchesToSs(bottom),
            DocumentScale.inchesToSs(left), DocumentScale.inchesToSs(right));

        return new PageSetup(paper, margins, mirroring);
    }

    private static PageSetup minimumSetup(PaperSize paper) {
        return new PageSetup(paper, PageMargins.of(MarginLimits::least), MarginMirroring.NONE);
    }

    private static PrintCase fits(
        String description, String fixtureName, Function<PaperSize, PageSetup> pageSetup) {

        return new PrintCase(description, fixtureName, pageSetup, null, ContentFit.FITS);
    }

    private static List<PrintCase> printCases() {
        return List.of(
            fits("two pages, the default setup", TWO_PAGE_SONG, PageSetup::ofNewSong),
            fits("two pages, margins at the minimum", TWO_PAGE_SONG, ScorePrintableTest::minimumSetup),
            fits("two pages, a large top margin", TWO_PAGE_SONG,
                paper -> setupOf(paper, 1.5, 0.75, 0.5, 0.5, MarginMirroring.NONE)),
            fits("two pages, different side margins", TWO_PAGE_SONG,
                paper -> setupOf(paper, 0.5, 0.75, 1.5, 0.5, MarginMirroring.NONE)),
            fits("two pages, mirrored, first page at the right", TWO_PAGE_SONG,
                paper -> setupOf(paper, 0.5, 0.75, 1.5, 0.5, MarginMirroring.FIRST_PAGE_RIGHT)),
            fits("two pages, mirrored, first page at the left", TWO_PAGE_SONG,
                paper -> setupOf(paper, 0.5, 0.75, 1.5, 0.5, MarginMirroring.FIRST_PAGE_LEFT)),
            fits("one page, footnotes and Bangla", ONE_PAGE_SONG, PageSetup::ofNewSong),
            fits("lyrics taller than a page", TALL_LYRICS_SONG, PageSetup::ofNewSong),
            new PrintCase("two pages, a footnote wider than the paper", TWO_PAGE_SONG, PageSetup::ofNewSong,
                "word".repeat(MOST_FOOTNOTE_WORD_REPEATS), ContentFit.CUT));
    }

    private static Stream<PaperPrintCase> paperPrintCases() {
        return Arrays.stream(PaperSize.values())
            .flatMap(paper -> printCases().stream().map(printCase -> new PaperPrintCase(paper, printCase)));
    }

    @Test
    void testThePrintCasesReachBothContentFits() {
        assertThat(printCases()).extracting(PrintCase::expectedFit).contains(ContentFit.values());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("paperPrintCases")
    void testEveryPageOfAPrintStandsWhereThePageSetupPutsIt(PaperPrintCase testCase) throws Exception {
        var paper = testCase.paper();
        var printCase = testCase.printCase();
        var view = viewOf(printCase.fixtureName(), paper);
        var pages = onEventThread(() -> {
            var song = view.getSong();
            var footnote = printCase.footnote();
            song.withModification(() -> {
                song.setPageSetup(printCase.pageSetup().apply(paper));

                if (footnote != null) {
                    song.setFootnotes(footnote);
                }
            });

            return view.pages();
        });
        var printable = new ScorePrintable(pages);
        var fits = printCase.expectedFit() == ContentFit.FITS;

        assertThat(pages.contentFit()).isEqualTo(printCase.expectedFit());

        var pageFormat = printable.getPageFormat(0);
        assertThat(pageFormat.getWidth()).isCloseTo(
            paper.widthInches() * DocumentScale.POINTS_PER_INCH, within(PAPER_TOLERANCE_POINTS));
        assertThat(pageFormat.getHeight()).isCloseTo(
            paper.heightInches() * DocumentScale.POINTS_PER_INCH, within(PAPER_TOLERANCE_POINTS));

        var isTwoPageSong = printCase.fixtureName().equals(TWO_PAGE_SONG);

        if (isTwoPageSong || printCase.fixtureName().equals(TALL_LYRICS_SONG)) {
            assertThat(pages.pageCount()).isGreaterThan(1);
        }

        for (var pageIndex = 0; pageIndex < pages.pageCount(); pageIndex++) {
            var image = print(printable, pages, pageIndex);

            assertFooterStandsAsPageFooterPlacesIt(image, pages, pageIndex);

            if (fits) {
                assertInkIsInThePrintableArea(image, pages);
                assertContentStandsBetweenTheTopAndTheBottomMargin(image, pages, pageIndex);
            }

            // The staff lines of this song start at the left edge of the content, and nothing is left of them.
            if (fits && isTwoPageSong) {
                var contentLeftPx = pxOf(pages.geometry().contentArea(pageIndex).left());
                var footerTopPx = footerTopPx(pages.footerRowOn(pageIndex));
                var contentInk = inkWhere(image, (_, y) -> y < footerTopPx);

                assertThat((double) contentInk.x).isCloseTo(contentLeftPx, within((double) INK_TOLERANCE_PX));
            }
        }

        var g2 = print(printable, pages, 0).createGraphics();
        assertThat(printable.print(g2, pageFormat, pages.pageCount())).isEqualTo(Printable.NO_SUCH_PAGE);
        g2.dispose();
    }

    private static Stream<PageFooter.Label> labelsOf(PageFooter.Row row) {
        return Stream.concat(Stream.of(row.copyrightLine()), Stream.ofNullable(row.number()));
    }

    /**
     * All the ink below the content is that of the footer row, with the copyright line in its place, and
     * with the number in its place exactly when the song has several pages.
     */
    private static void assertFooterStandsAsPageFooterPlacesIt(
        BufferedImage image, ScorePages pages, int pageIndex) {

        var row = pages.footerRowOn(pageIndex);
        var labelAreas = labelsOf(row).map(label -> inkAreaOf(label, row)).toList();
        var footerTopPx = footerTopPx(row);

        assertThat(row.number() != null).as("the page has a number").isEqualTo(pages.pageCount() > 1);
        assertThat(inkWhere(image, (x, y) -> y >= footerTopPx
            && labelAreas.stream().noneMatch(area -> grown(area, INK_TOLERANCE_PX).contains(x, y))))
            .isEqualTo(new Rectangle());

        for (var expected : labelAreas) {
            var ink = inkWhere(
                image, (x, y) -> y >= footerTopPx && grown(expected, INK_TOLERANCE_PX).contains(x, y));

            assertThat((double) ink.x).isCloseTo(expected.x, within((double) INK_TOLERANCE_PX));
            assertThat(ink.getMaxX()).isCloseTo(expected.getMaxX(), within((double) INK_TOLERANCE_PX));
        }
    }

    /**
     * Where the first ink of a page starts.
     *
     * @param fromXPx the first column of pixels in which to look for it
     */
    private record FirstInk(double topPx, double fromXPx) {

        private static FirstInk of(ScorePages pages, int pageIndex) {
            var content = pages.geometry().contentArea(pageIndex);
            var first = pages.placementsOn(pageIndex).stream()
                .min(Comparator.comparingDouble(placement -> placement.top().value()))
                .orElseThrow();
            var placementTopSs = content.top().value() + first.top().value();

            return switch (first.content()) {
                case Content.StaffLine staffLine -> {
                    // The clef is at the left, and reaches above the staff. In the right half, the top
                    // staff line is the highest ink.
                    var staffTopSs = staffLine.layout().paintAboveMidlineSs() - Staff.STAFF_HALF_SS;
                    var centerSs = content.left().value() + content.width().value() / 2;

                    yield new FirstInk(pxOf(new Ss(placementTopSs + staffTopSs)), pxOf(new Ss(centerSs)));
                }
                case Content.Text text -> {
                    var line = text.text().lines().stream()
                        .filter(candidate -> !candidate.isBlank())
                        .findFirst()
                        .orElseThrow();
                    var ink = TextMeasurement.inkBounds(line.text(), line.font());
                    var baselinePx = pxOf(new Ss(placementTopSs + line.baseline().value()));

                    yield new FirstInk(baselinePx - ink.aboveBaseline(), 0);
                }
            };
        }
    }

    /** No ink of the content is outside the content area, and the first ink is where its placement puts it. */
    private static void assertContentStandsBetweenTheTopAndTheBottomMargin(
        BufferedImage image, ScorePages pages, int pageIndex) {

        var content = pages.geometry().contentArea(pageIndex);
        var contentTopPx = Math.floor(pxOf(content.top())) - ANTIALIAS_PX;
        var contentBottomPx =
            Math.ceil(pxOf(new Ss(content.top().value() + content.height().value()))) + ANTIALIAS_PX;
        var footerTopPx = footerTopPx(pages.footerRowOn(pageIndex));

        assertThat(inkWhere(image, (_, y) -> y < contentTopPx)).as("the ink above the content")
            .isEqualTo(new Rectangle());
        assertThat(inkWhere(image, (_, y) -> y >= contentBottomPx && y < footerTopPx))
            .as("the ink between the content and the footer")
            .isEqualTo(new Rectangle());

        var expected = FirstInk.of(pages, pageIndex);
        var ink = inkWhere(image, (x, y) -> x >= expected.fromXPx() && y < footerTopPx);

        assertThat((double) ink.y).as("the top of the first ink")
            .isCloseTo(expected.topPx(), within((double) INK_TOLERANCE_PX));
    }

    /** The ink of a label of the footer, in the pixels of a printed page. */
    private static Rectangle inkAreaOf(PageFooter.Label label, PageFooter.Row row) {
        var bounds = TextMeasurement.inkBounds(label.text(), label.font());

        return new Rectangle2D.Double(
            pxOf(label.originX()) + bounds.leftBearing(),
            pxOf(row.baseline()) - bounds.aboveBaseline(),
            bounds.width(),
            bounds.height()).getBounds();
    }

    private static double pxOf(Ss distance) {
        return DocumentScale.ssToDocPx(distance.value()).value();
    }

    /** The first pixel row of the ink of the footer row. */
    private static int footerTopPx(PageFooter.Row row) {
        return labelsOf(row).mapToInt(label -> inkAreaOf(label, row).y).min().orElseThrow() - ANTIALIAS_PX;
    }

    @ParameterizedTest
    @ValueSource(strings = {ONE_PAGE_SONG, TWO_PAGE_SONG})
    void testTheFirstPageHasNoNumberOnlyInASongOfOnePageWhenPageNumbersDoNotAlwaysShow(String fixtureName)
        throws Exception {

        var view = viewOf(fixtureName, PaperSize.LETTER);

        for (var alwaysShown : new boolean[] {false, true}) {
            var pages = onEventThread(() -> {
                Prefs.put(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS, alwaysShown);
                return view.pages();
            });
            var image = print(new ScorePrintable(pages), pages, 0);
            var numbered = pages.geometry().footerRows(PageNumbering.EVERY_SONG, pages.pageCount()).getFirst();
            var number = numbered.number();
            assertThat(number).isNotNull();
            var numberAreaPx = inkAreaOf(number, numbered);
            var footerTopPx = footerTopPx(numbered);

            var ink = inkWhere(image, (x, y) -> y >= footerTopPx && x >= numberAreaPx.x - ANTIALIAS_PX);

            assertThat(ink.isEmpty()).isEqualTo(fixtureName.equals(ONE_PAGE_SONG) && !alwaysShown);
            assertInkIsInThePrintableArea(image, pages);
        }
    }

    @ParameterizedTest
    @EnumSource(PaperSize.class)
    void testAPrintHasNoMarkOfALineStart(PaperSize paper) throws Exception {
        var view = viewOf(LINE_MARKS_SONG, paper);
        var pages = onEventThread(view::pages);
        var printable = new ScorePrintable(pages);
        var markRgb = ScoreColors.getLineStartMarkColor().getRGB();

        assertThat(pages.lines()).as("the lines of the pages").anyMatch(placement -> {
            var layout = placement.content().layout();

            return layout.line().getElements().stream()
                .anyMatch(element -> layout.getLineStartMark(element) != null);
        });

        for (var pageIndex = 0; pageIndex < pages.pageCount(); pageIndex++) {
            var image = print(printable, pages, pageIndex);

            assertThat(inkWhere(image, (x, y) -> image.getRGB(x, y) == markRgb)).isEqualTo(new Rectangle());
        }
    }

    /** A printed page, one image pixel to a document pixel. */
    private static BufferedImage print(ScorePrintable printable, ScorePages pages, int pageIndex)
        throws InterruptedException, InvocationTargetException {

        var pageSize = pages.geometry().paper();
        var image = new BufferedImage(
            (int) Math.ceil(pxOf(pageSize.width())),
            (int) Math.ceil(pxOf(pageSize.height())),
            BufferedImage.TYPE_INT_RGB);

        SwingUtilities.invokeAndWait(() -> {
            var g2 = image.createGraphics();
            g2.setColor(Color.WHITE);
            g2.fillRect(0, 0, image.getWidth(), image.getHeight());

            var docPxPerPoint = DocumentScale.PIXELS_PER_INCH / DocumentScale.POINTS_PER_INCH;
            g2.scale(docPxPerPoint, docPxPerPoint);
            var result = printable.print(g2, printable.getPageFormat(pageIndex), pageIndex);
            g2.dispose();
            assertThat(result).isEqualTo(Printable.PAGE_EXISTS);
        });

        return image;
    }

    /** The bounds of the ink at the pixels that {@code isCounted} takes; empty when there is none. */
    private static Rectangle inkWhere(BufferedImage image, BiPredicate<Integer, Integer> isCounted) {
        var ink = new Rectangle();

        for (var y = 0; y < image.getHeight(); y++) {
            for (var x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) != WHITE_RGB && isCounted.test(x, y)) {
                    var pixel = new Rectangle(x, y, 1, 1);
                    ink = ink.isEmpty() ? pixel : ink.union(pixel);
                }
            }
        }

        return ink;
    }

    private static Rectangle grown(Rectangle area, int distancePx) {
        var grown = new Rectangle(area);
        grown.grow(distancePx, distancePx);

        return grown;
    }

    private static void assertInkIsInThePrintableArea(BufferedImage image, ScorePages pages) {
        var ink = inkWhere(image, (_, _) -> true);
        var pageSize = pages.geometry().paper();
        var margin = pxOf(PageMargins.PRINTABLE_MARGIN);
        var touchedPixels = new Rectangle2D.Double(
            margin,
            margin,
            pxOf(pageSize.width()) - 2 * margin,
            pxOf(pageSize.height()) - 2 * margin).getBounds();
        var printable = grown(touchedPixels, ANTIALIAS_PX);

        assertThat(printable.contains(ink)).as("the ink %s is in the printable area %s", ink, printable).isTrue();
    }
}
