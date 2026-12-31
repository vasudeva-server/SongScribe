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
import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.Fixtures;
import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.layout.ContentFit;
import songscribe.layout.PageModel;
import songscribe.layout.ScorePages;
import songscribe.layout.TextBlockKind;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.SongDocument;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ScorePrintableTest extends UnitTest {

    private static final String TWO_PAGE_SONG = "two-pages";

    private static final String TALL_LYRICS_SONG = "lyrics-taller-than-page";

    private static final String ONE_PAGE_SONG = "footnotes-and-bangla";

    private static final int TWO_PAGES = 2;

    /** Wider than every paper size. */
    private static final int MOST_FOOTNOTE_WORDS = 50;

    private static final double ROUNDING_SS = 1e-6;

    /** How far antialiasing can carry ink past the edge of what is drawn. */
    private static final int ANTIALIAS_PX = 1;

    /** Shorter than a row of the copyright line, and enough to reach the letters in it. */
    private static final int BOTTOM_STRIP_PX = 8;

    private static final double CENTER_TOLERANCE_PX = 2;

    /** Absorbs the rounding of a size in inches made into points. */
    private static final double PAPER_TOLERANCE_POINTS = 1e-6;

    private static final int WHITE_RGB = Color.WHITE.getRGB();

    private PageModel.Size storedPageSize = PageModel.Size.LETTER;

    private boolean storedAlwaysShowPageNumbers = false;

    @BeforeAll
    void storeThePreferences() throws Exception {
        storedPageSize = onEventThread(PageModel::getSize);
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

    private ScorePages pagesOf(String fixtureName, PageModel.Size pageSize)
        throws InterruptedException, InvocationTargetException, URISyntaxException {

        return onEventThread(viewOf(fixtureName, pageSize)::pages);
    }

    private ScoreView viewOf(String fixtureName, PageModel.Size pageSize)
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

    @ParameterizedTest
    @ValueSource(strings = {ONE_PAGE_SONG, TWO_PAGE_SONG})
    void testTheFirstPageHasANumberOnlyWhenPageNumbersAlwaysShow(String fixtureName) throws Exception {
        var view = viewOf(fixtureName, PageModel.Size.LETTER);

        for (var alwaysShown : new boolean[] {false, true}) {
            var pages = onEventThread(() -> {
                Prefs.put(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS, alwaysShown);
                return view.pages();
            });
            var image = print(new ScorePrintable(pages), pages, 0);

            assertThat(bottomMarginInk(image, contentArea(pages)).isEmpty()).isEqualTo(!alwaysShown);
            assertInkIsInThePrintableArea(image, pages);
        }
    }

    @ParameterizedTest
    @EnumSource(PageModel.Size.class)
    void testAFootnoteIsInThePrintableAreaUnlessItIsWiderThanTheArea(PageModel.Size pageSize) throws Exception {
        var view = viewOf(ONE_PAGE_SONG, pageSize);
        var printableMarginSs = DocumentScale.toSs(PageModel.getPrintableMargin()).value();
        var printableRightSs = DocumentScale.toSs(pageSize.pageWidth()).value() - printableMarginSs;
        var fits = EnumSet.noneOf(ContentFit.class);

        for (var words = 1; words <= MOST_FOOTNOTE_WORDS; words++) {
            var footnote = "word ".repeat(words).strip();
            var pages = onEventThread(() -> {
                var song = view.getSong();
                song.withModification(() -> song.setFootnotes(footnote));

                return view.pages();
            });
            var placement = pages.textBlock(TextBlockKind.FOOTNOTES).getFirst();
            var contentLeft = PageModel.getHorizontalMargin(pageSize, pages.lineWidth());
            var leftSs = DocumentScale.toSs(contentLeft).value() + placement.left().value();
            var widthSs = placement.width().value();
            var expectedFit = widthSs <= printableRightSs - printableMarginSs ? ContentFit.FITS : ContentFit.CUT;
            fits.add(expectedFit);

            assertThat(pages.contentFit()).as("%d words", words).isEqualTo(expectedFit);
            assertThat(leftSs).as("the left of %d words", words)
                .isGreaterThanOrEqualTo(printableMarginSs - ROUNDING_SS);

            if (expectedFit == ContentFit.FITS) {
                assertThat(leftSs + widthSs).as("the right of %d words", words)
                    .isLessThanOrEqualTo(printableRightSs + ROUNDING_SS);
            }
        }

        assertThat(fits).as("the footnotes reach both cases").containsExactlyInAnyOrder(ContentFit.values());
    }

    /** A printed page, one image pixel to a document pixel. */
    private static BufferedImage print(ScorePrintable printable, ScorePages pages, int pageIndex)
        throws InterruptedException, InvocationTargetException {

        var pageSize = pages.pageSize();
        var image = new BufferedImage(
            (int) Math.ceil(pageSize.pageWidth().value()),
            (int) Math.ceil(pageSize.pageHeight().value()),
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

    /** The content area, between the margins, in whole pixels of a printed page. */
    private static Rectangle contentArea(ScorePages pages) {
        var pageSize = pages.pageSize();
        var horizontalMargin = PageModel.getHorizontalMargin(pageSize, pages.lineWidth()).value();
        var verticalMargin = PageModel.getVerticalMargin().value();
        var left = (int) Math.floor(horizontalMargin);
        var top = (int) Math.floor(verticalMargin);
        var right = (int) Math.ceil(pageSize.pageWidth().value() - horizontalMargin);
        var bottom = (int) Math.floor(pageSize.pageHeight().value() - verticalMargin);

        return new Rectangle(left, top, right - left, bottom - top);
    }

    private static Rectangle grownByAntialiasing(Rectangle area) {
        var grown = new Rectangle(area);
        grown.grow(ANTIALIAS_PX, ANTIALIAS_PX);

        return grown;
    }

    private static Rectangle bottomMarginInk(BufferedImage image, Rectangle content) {
        var marginTop = content.y + content.height + ANTIALIAS_PX + 1;

        return inkWhere(image, (x, y) -> y >= marginTop);
    }

    /** Ink outside the content area that is not in the bottom margin. */
    private static Rectangle strayInk(BufferedImage image, Rectangle content) {
        var allowed = grownByAntialiasing(content);

        return inkWhere(image, (x, y) -> !allowed.contains(x, y) && y < allowed.y + allowed.height);
    }

    private static void assertInkIsInThePrintableArea(BufferedImage image, ScorePages pages) {
        var ink = inkWhere(image, (_, _) -> true);
        var pageSize = pages.pageSize();
        var margin = PageModel.getPrintableMargin().value() - ANTIALIAS_PX;
        var printable = new Rectangle2D.Double(
            margin,
            margin,
            pageSize.pageWidth().value() - 2 * margin,
            pageSize.pageHeight().value() - 2 * margin);

        assertThat(printable.contains(ink)).as("the ink %s is in the printable area %s", ink, printable).isTrue();
    }

    private static Rectangle contentInk(BufferedImage image, Rectangle content) {
        return inkWhere(image, content::contains);
    }

    private static Rectangle bottomStripInk(BufferedImage image, Rectangle content) {
        var stripTop = content.y + content.height - BOTTOM_STRIP_PX;

        return inkWhere(image, (x, y) -> content.contains(x, y) && y >= stripTop);
    }

    @ParameterizedTest
    @EnumSource(PageModel.Size.class)
    void testASongOfTwoPagesPrintsInsideTheMarginsOfThePaper(PageModel.Size pageSize) throws Exception {
        var pages = pagesOf(TWO_PAGE_SONG, pageSize);
        var printable = new ScorePrintable(pages);
        assertThat(printable.getNumberOfPages()).isEqualTo(TWO_PAGES);

        var pageFormat = printable.getPageFormat(0);
        assertThat(pageFormat.getWidth()).isCloseTo(
            pageSize.widthInches() * DocumentScale.POINTS_PER_INCH, within(PAPER_TOLERANCE_POINTS));
        assertThat(pageFormat.getHeight()).isCloseTo(
            pageSize.heightInches() * DocumentScale.POINTS_PER_INCH, within(PAPER_TOLERANCE_POINTS));

        var content = contentArea(pages);
        var first = print(printable, pages, 0);
        var last = print(printable, pages, 1);

        for (var page : new BufferedImage[] {first, last}) {
            assertThat(contentInk(page, content).isEmpty()).isFalse();
            assertThat(strayInk(page, content)).isEqualTo(new Rectangle());
            assertInkIsInThePrintableArea(page, pages);
        }

        assertThat(bottomMarginInk(first, content)).isEqualTo(new Rectangle());

        var pageNumber = bottomMarginInk(last, content);
        assertThat(pageNumber.isEmpty()).isFalse();
        assertThat(pageNumber.getCenterX()).isCloseTo(last.getWidth() / 2.0, within(CENTER_TOLERANCE_PX));

        assertThat(bottomStripInk(last, content).isEmpty()).isFalse();
        assertThat(bottomStripInk(first, content)).isEqualTo(new Rectangle());

        var g2 = first.createGraphics();
        assertThat(printable.print(g2, pageFormat, pages.pageCount())).isEqualTo(Printable.NO_SUCH_PAGE);
        g2.dispose();
    }

    @ParameterizedTest
    @EnumSource(PageModel.Size.class)
    void testLyricsTallerThanAPagePrintInsideTheMarginsOfEveryPageTheyReach(PageModel.Size pageSize)
        throws Exception {

        var pages = pagesOf(TALL_LYRICS_SONG, pageSize);
        var printable = new ScorePrintable(pages);
        var content = contentArea(pages);
        var lyricsPages = pages.textBlock(TextBlockKind.UNDER_LYRICS).stream()
            .map(ScorePages.Placement::pageIndex)
            .toList();
        assertThat(lyricsPages).hasSizeGreaterThan(1);

        for (var pageIndex : lyricsPages) {
            var image = print(printable, pages, pageIndex);

            assertThat(contentInk(image, content).isEmpty()).isFalse();
            assertThat(strayInk(image, content)).isEqualTo(new Rectangle());
            assertInkIsInThePrintableArea(image, pages);

            // Only the page number stands in the bottom margin, centered from left to right.
            var pageNumber = bottomMarginInk(image, content);

            if (pageIndex == 0) {
                assertThat(pageNumber).isEqualTo(new Rectangle());
            } else {
                assertThat(pageNumber.getCenterX())
                    .isCloseTo(image.getWidth() / 2.0, within(CENTER_TOLERANCE_PX));
                assertThat(pageNumber.width).isLessThan(content.width / 2);
            }
        }
    }
}
