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

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MarginPosition;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.Ss;
import songscribe.engraving.Staff;
import songscribe.font.FontKey;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;

class ScorePagesTest extends UnitTest {

    /** Wider than every paper size. */
    private static final int MOST_FOOTNOTE_WORDS = 50;

    private static final double ROUNDING_SS = 1e-6;

    private static final Ss NO_SPACE = new Ss(0);

    /** The pages of a song with one staff line, the title and the footnotes, which can be empty. */
    private static ScorePages pagesOf(PageSetup setup, ScoreTextBlock title, String footnotes) {
        var song = buildSong(line -> line.append(crotchet()));
        song.setPageSetup(setup);
        song.setFootnotes(footnotes);
        var lyricsFont = song.getFonts().getFont(FontKey.LYRICS);
        var footnoteBlock = TextBlockKind.FOOTNOTES.block(song);

        return ScorePages.of(new ScorePages.Input(
            List.of(LineLayouts.layOut(song.getLine(0))),
            LyricFontMetrics.forFont(lyricsFont),
            title,
            titleOf("", NO_SPACE),
            footnoteBlock == null ? Map.of() : Map.of(TextBlockKind.FOOTNOTES, footnoteBlock),
            new PageGeometry(setup, PageFooter.withNumbersIn(lyricsFont)),
            PageNumbering.SONGS_OF_SEVERAL_PAGES));
    }

    private static ScoreTextBlock titleOf(String text, Ss spaceAbove) {
        var measured = MeasuredText.of(text, FontKey.TITLE.builtInFont().resolve());

        return new ScoreTextBlock(measured, spaceAbove, ScoreTextBlock.Centering.WHOLE_WIDTH);
    }

    @ParameterizedTest
    @EnumSource(PaperSize.class)
    void testAFootnoteIsInThePrintableAreaUnlessItIsWiderThanTheArea(PaperSize paper) {
        var setup = PageSetup.ofNewSong(paper);
        var printableMarginSs = PageMargins.PRINTABLE_MARGIN.value();
        var printableRightSs = paper.width().value() - printableMarginSs;
        var fits = EnumSet.noneOf(ContentFit.class);

        for (var words = 1; words <= MOST_FOOTNOTE_WORDS; words++) {
            var pages = pagesOf(setup, titleOf("", NO_SPACE), "word ".repeat(words).strip());
            var placement = pages.textBlock(TextBlockKind.FOOTNOTES).getFirst();
            var contentLeft = pages.geometry().contentArea(placement.pageIndex()).left();
            var ink = placement.content().text().ink();
            var inkLeftSs = contentLeft.value() + placement.left().value() + ink.left().value();
            var inkWidthSs = ink.right().value() - ink.left().value();
            var expectedFit = inkWidthSs <= printableRightSs - printableMarginSs ? ContentFit.FITS : ContentFit.CUT;
            fits.add(expectedFit);

            assertThat(pages.contentFit()).as("%d words", words).isEqualTo(expectedFit);
            assertThat(inkLeftSs).as("the left of %d words", words)
                .isGreaterThanOrEqualTo(printableMarginSs - ROUNDING_SS);

            if (expectedFit == ContentFit.FITS) {
                assertThat(inkLeftSs + inkWidthSs).as("the right of %d words", words)
                    .isLessThanOrEqualTo(printableRightSs + ROUNDING_SS);
            }
        }

        assertThat(fits).as("the footnotes reach both cases").containsExactlyInAnyOrder(ContentFit.values());
    }

    @ParameterizedTest
    @EnumSource(PaperSize.class)
    void testAStaffLineThatPassesTheBottomOfTheContentIsCut(PaperSize paper) {
        var contentHeightSs = MarginLimits.LEAST_CONTENT_HEIGHT.value();
        var bottom = new Ss(paper.height().value() - PageMargins.DEFAULT.top().value() - contentHeightSs);
        var setup = new PageSetup(
            paper, PageMargins.DEFAULT.with(MarginPosition.BOTTOM, bottom), MarginMirroring.NONE);
        // With the title below this space, less than the height of a staff is left.
        var title = titleOf("Title", new Ss(contentHeightSs - Staff.STAFF_HEIGHT_SS));

        var pages = pagesOf(setup, title, "");

        var firstLine = pages.lines().getFirst();
        assertThat(firstLine.top().value() + firstLine.height().value())
            .isGreaterThan(pages.geometry().contentHeight().value());
        assertThat(firstLine.content().fit()).isEqualTo(ContentFit.CUT);
        assertThat(pages.contentFit()).isEqualTo(ContentFit.CUT);
    }
}
