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
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.SongFactory.LineBuilder;
import songscribe.dom.Ss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

class PaginatorTest extends UnitTest {

    private static final int MIDDLE_STAFF_POSITION = 0;

    /** The height of a page in rows of text, where a row is as tall as the one staff line of a song. */
    private static final int PAGE_ROWS = 10;

    private static final int TALLER_THAN_A_PAGE = PAGE_ROWS + 3;

    private static final int TALLER_THAN_TWO_PAGES = 2 * PAGE_ROWS + 3;

    private static final int FLOW_BLOCK_COUNT = 3;

    private static final int SHORT_BLOCK_ROWS = 2;

    private static final int HALF_PAGE_ROWS = PAGE_ROWS / 2;

    private static final int LINES_OF_A_MULTI_LINE_SONG = 3;

    private static final char BLANK_ROW = '_';

    private static final char FILLED_ROW = 'x';

    /** A block, as its rows from the top: {@value #FILLED_ROW} is a row and {@value #BLANK_ROW} a blank one. */
    private record Text(int spaceAboveRows, String rows) {

        static Text of(int rowCount) {
            return new Text(0, String.valueOf(FILLED_ROW).repeat(rowCount));
        }

        Paginator.Block toBlock(double rowHeightSs) {
            var blockRows = IntStream.range(0, rows.length())
                .mapToObj(i -> new Paginator.Row(
                    new Ss(i * rowHeightSs), new Ss((i + 1) * rowHeightSs), rows.charAt(i) == BLANK_ROW))
                .toList();

            return new Paginator.Block(new Ss(spaceAboveRows * rowHeightSs), blockRows);
        }
    }

    /** How the height of the page comes from the staff lines. */
    private enum PageHeight {
        /** {@link #PAGE_ROWS} rows, each as tall as the first staff line. */
        ROWS,

        /** Exactly what the staff lines take up. */
        THE_STAFF_LINES,

        /** Half of the first staff line. */
        HALF_A_STAFF_LINE
    }

    private record SongCase(
        String description,
        int lineCount,
        PageHeight pageHeight,
        int headerRows,
        List<Text> flowBlocks,
        List<Text> pinnedBlocks
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static SongCase song(String description, List<Text> flowBlocks, List<Text> pinnedBlocks) {
        return new SongCase(description, 1, PageHeight.ROWS, 0, flowBlocks, pinnedBlocks);
    }

    private static SongCase staffLines(String description, PageHeight pageHeight) {
        return new SongCase(description, LINES_OF_A_MULTI_LINE_SONG, pageHeight, 0, List.of(), List.of());
    }

    private static final Text COPYRIGHT = Text.of(1);

    private static final SongCase STAFF_LINES_EXACT_FIT =
        staffLines("the staff lines fit a page exactly", PageHeight.THE_STAFF_LINES);

    private static final SongCase BLOCKS_EXACT_FIT = song(
        "the staff line, a block and a pinned block fit a page exactly",
        List.of(Text.of(HALF_PAGE_ROWS)),
        List.of(Text.of(PAGE_ROWS - HALF_PAGE_ROWS - 1)));

    private static final SongCase FILLED_PAGE_THEN_PINNED = song(
        "content fills a page without the pinned block",
        List.of(Text.of(HALF_PAGE_ROWS - 1), Text.of(HALF_PAGE_ROWS)),
        List.of(Text.of(SHORT_BLOCK_ROWS)));

    private static final SongCase BLOCK_ALONE_ON_LAST_PAGE = song(
        "a block that fits a page but not the page less the pinned blocks is alone on the last page",
        List.of(Text.of(PAGE_ROWS)),
        List.of(Text.of(SHORT_BLOCK_ROWS)));

    private static final SongCase BROKEN_FOOTNOTES_THEN_COPYRIGHT = song(
        "broken footnotes whose last part leaves no room for the copyright line",
        List.of(),
        List.of(Text.of(2 * PAGE_ROWS), COPYRIGHT));

    private static Stream<SongCase> tallBlocks() {
        return Stream.of(TALLER_THAN_A_PAGE, TALLER_THAN_TWO_PAGES).flatMap(tallRows -> Stream.concat(
            IntStream.range(0, FLOW_BLOCK_COUNT).mapToObj(tallIndex -> song(
                "flow block " + tallIndex + " of " + tallRows + " rows",
                IntStream.range(0, FLOW_BLOCK_COUNT)
                    .mapToObj(i -> Text.of(i == tallIndex ? tallRows : SHORT_BLOCK_ROWS))
                    .toList(),
                List.of())),
            Stream.of(song(
                "footnotes of " + tallRows + " rows",
                List.of(),
                List.of(Text.of(tallRows), COPYRIGHT)))));
    }

    private static Stream<SongCase> songs() {
        return Stream.concat(
            Stream.of(
                STAFF_LINES_EXACT_FIT,
                BLOCKS_EXACT_FIT,
                staffLines("a staff line taller than a page", PageHeight.HALF_A_STAFF_LINE),
                song(
                    "a break that falls on blank rows",
                    List.of(new Text(0, "xxxxxxxxx__xxxx")),
                    List.of()),
                song(
                    "a block that follows the last part of a broken one",
                    List.of(Text.of(TALLER_THAN_A_PAGE), new Text(1, "xx")),
                    List.of()),
                song(
                    "three flow blocks that fit a page alone but not together",
                    List.of(Text.of(HALF_PAGE_ROWS), Text.of(HALF_PAGE_ROWS), Text.of(HALF_PAGE_ROWS)),
                    List.of()),
                FILLED_PAGE_THEN_PINNED,
                BLOCK_ALONE_ON_LAST_PAGE,
                song(
                    "a broken block whose last part leaves no room for the pinned blocks",
                    List.of(Text.of(2 * PAGE_ROWS - 1)),
                    List.of(Text.of(SHORT_BLOCK_ROWS))),
                song(
                    "pinned blocks that cannot share the last page",
                    List.of(Text.of(HALF_PAGE_ROWS)),
                    List.of(Text.of(PAGE_ROWS - 1))),
                song(
                    "footnotes that fit a page but not with the copyright line",
                    List.of(),
                    List.of(Text.of(PAGE_ROWS), COPYRIGHT)),
                BROKEN_FOOTNOTES_THEN_COPYRIGHT,
                new SongCase(
                    "a header that leaves no room for the first line",
                    LINES_OF_A_MULTI_LINE_SONG, PageHeight.ROWS, PAGE_ROWS, List.of(), List.of())),
            tallBlocks());
    }

    /** A song case with the measured sizes that its input and the places of its items come from. */
    private record Measured(SongCase songCase, StaffSpacing spacing, Paginator.Input input) {

        static Measured of(SongCase songCase) {
            var song = buildSong(IntStream.range(0, songCase.lineCount())
                .<LineBuilder>mapToObj(i -> line -> line.append(note(MIDDLE_STAFF_POSITION)))
                .toArray(LineBuilder[]::new));
            var spacing = StaffSpacing.of(IntStream.range(0, song.lineCount())
                .mapToObj(i -> LineLayouts.layOut(song.getLine(i)))
                .toList());
            var rowHeightSs = spacing.paintAboveMidline(0).value() + spacing.paintBelowMidline(0).value();
            var lastLine = spacing.lineCount() - 1;
            var pageHeightSs = switch (songCase.pageHeight()) {
                case ROWS -> PAGE_ROWS * rowHeightSs;
                case THE_STAFF_LINES -> spacing.paintAboveMidline(0).value()
                    + lastLine * spacing.midlinePitch().value()
                    + spacing.paintBelowMidline(lastLine).value();
                case HALF_A_STAFF_LINE -> rowHeightSs / 2;
            };
            var input = new Paginator.Input(
                new Ss(pageHeightSs),
                new Ss(songCase.headerRows() * rowHeightSs),
                spacing,
                songCase.flowBlocks().stream().map(text -> text.toBlock(rowHeightSs)).toList(),
                songCase.pinnedBlocks().stream().map(text -> text.toBlock(rowHeightSs)).toList());

            return new Measured(songCase, spacing, input);
        }

        double pageHeightSs() {
            return input.pageContentHeight().value();
        }
    }

    private enum ItemKind {
        STAFF_LINE, FLOW_PART, PINNED_PART
    }

    private record Item(ItemKind kind, int pageIndex, double topSs, double bottomSs, double spaceAboveSs) {}

    private static List<Item> partItems(
        ItemKind kind, List<Paginator.Block> blocks, List<List<Paginator.Part>> partsOfEachBlock
    ) {
        var items = new ArrayList<Item>();

        for (var i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i);

            for (var part : partsOfEachBlock.get(i)) {
                var rows = block.rows();
                var heightSs = rows.get(part.rows().end() - 1).bottom().value()
                    - rows.get(part.rows().first()).top().value();
                var topSs = part.top().value();
                items.add(new Item(kind, part.pageIndex(), topSs, topSs + heightSs, block.spaceAbove().value()));
            }
        }

        return items;
    }

    /** The staff lines, the parts of the flow blocks and the parts of the pinned blocks, in that order. */
    private static List<Item> itemsOf(Measured measured, Paginator.Pagination pagination) {
        var items = new ArrayList<Item>();

        for (var i = 0; i < pagination.lines().size(); i++) {
            var line = pagination.lines().get(i);
            var topSs = line.top().value();
            var bottomSs = topSs + measured.spacing().paintAboveMidline(i).value()
                + measured.spacing().paintBelowMidline(i).value();
            items.add(new Item(ItemKind.STAFF_LINE, line.pageIndex(), topSs, bottomSs, 0));
        }

        items.addAll(partItems(ItemKind.FLOW_PART, measured.input().flowBlocks(), pagination.flowBlocks()));
        items.addAll(partItems(ItemKind.PINNED_PART, measured.input().pinnedBlocks(), pagination.pinnedBlocks()));

        return items;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testTheItemsKeepTheirOrderAndNeverOverlap(SongCase songCase) {
        var measured = Measured.of(songCase);
        var items = itemsOf(measured, Paginator.paginate(measured.input()));

        assertThat(items.getFirst().topSs()).isCloseTo(measured.input().headerHeight().value(), within(TOLERANCE_SS));

        for (var i = 1; i < items.size(); i++) {
            var previous = items.get(i - 1);
            var item = items.get(i);
            assertThat(item.pageIndex()).isGreaterThanOrEqualTo(previous.pageIndex());

            if (item.pageIndex() == previous.pageIndex()) {
                assertThat(item.topSs()).isGreaterThanOrEqualTo(previous.bottomSs() - TOLERANCE_SS);

                if (item.kind() != ItemKind.STAFF_LINE) {
                    assertThat(item.topSs() - previous.bottomSs())
                        .isGreaterThanOrEqualTo(item.spaceAboveSs() - TOLERANCE_SS);
                }
            } else if (item.kind() != ItemKind.PINNED_PART) {
                assertThat(item.topSs()).isCloseTo(0, within(TOLERANCE_SS));
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testEveryPageHasAnItemAndOnlyAStaffLineThatIsFirstPassesTheBottom(SongCase songCase) {
        var measured = Measured.of(songCase);
        var pagination = Paginator.paginate(measured.input());
        var items = itemsOf(measured, pagination);

        assertThat(items.stream().map(Item::pageIndex).collect(Collectors.toSet()))
            .containsExactlyInAnyOrderElementsOf(IntStream.range(0, pagination.pageCount()).boxed().toList());

        for (var i = 0; i < items.size(); i++) {
            var item = items.get(i);
            var isFirstOnPage = i == 0 || items.get(i - 1).pageIndex() != item.pageIndex();

            if (item.kind() != ItemKind.STAFF_LINE || !isFirstOnPage) {
                assertThat(item.bottomSs()).isLessThanOrEqualTo(measured.pageHeightSs() + TOLERANCE_SS);
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testTheMidlinesOnAPageAreOnePitchApart(SongCase songCase) {
        var measured = Measured.of(songCase);
        var lines = Paginator.paginate(measured.input()).lines();
        var spacing = measured.spacing();

        for (var i = 1; i < lines.size(); i++) {
            if (lines.get(i).pageIndex() != lines.get(i - 1).pageIndex()) {
                continue;
            }

            var previousMidlineSs = lines.get(i - 1).top().value() + spacing.paintAboveMidline(i - 1).value();
            var midlineSs = lines.get(i).top().value() + spacing.paintAboveMidline(i).value();

            assertThat(midlineSs - previousMidlineSs)
                .isCloseTo(spacing.midlinePitch().value(), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testTheLastPinnedBlockEndsAtTheBottomOfTheLastPage(SongCase songCase) {
        var measured = Measured.of(songCase);
        var pagination = Paginator.paginate(measured.input());

        if (songCase.pinnedBlocks().isEmpty()) {
            assertThat(pagination.pinnedBlocks()).isEmpty();
            return;
        }

        var last = itemsOf(measured, pagination).getLast();

        assertThat(last.pageIndex()).isEqualTo(pagination.pageCount() - 1);
        assertThat(last.bottomSs()).isCloseTo(measured.pageHeightSs(), within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testABlockBreaksOnlyWhenTallerThanAPageAndItsPartsHoldEveryFilledRow(SongCase songCase) {
        var measured = Measured.of(songCase);
        var pagination = Paginator.paginate(measured.input());
        var blocks = Stream.concat(
            measured.input().flowBlocks().stream(), measured.input().pinnedBlocks().stream()).toList();
        var partsOfEachBlock = Stream.concat(
            pagination.flowBlocks().stream(), pagination.pinnedBlocks().stream()).toList();

        assertThat(partsOfEachBlock).hasSameSizeAs(blocks);

        for (var i = 0; i < blocks.size(); i++) {
            var rows = blocks.get(i).rows();
            var parts = partsOfEachBlock.get(i);

            if (rows.getLast().bottom().value() <= measured.pageHeightSs() + TOLERANCE_SS) {
                assertThat(parts).singleElement()
                    .extracting(Paginator.Part::rows)
                    .isEqualTo(new Paginator.RowRange(0, rows.size()));
                continue;
            }

            assertThat(parts).hasSizeGreaterThan(1);

            for (var j = 0; j < parts.size(); j++) {
                var range = parts.get(j).rows();

                assertThat(parts.get(j).pageIndex()).isEqualTo(parts.getFirst().pageIndex() + j);
                assertThat(rows.get(range.first()).isBlank()).isFalse();
                assertThat(rows.get(range.end() - 1).isBlank()).isFalse();
            }

            var heldRows = parts.stream()
                .flatMap(part -> IntStream.range(part.rows().first(), part.rows().end()).boxed())
                .filter(row -> !rows.get(row).isBlank())
                .toList();

            assertThat(heldRows).containsExactlyElementsOf(
                IntStream.range(0, rows.size()).filter(row -> !rows.get(row).isBlank()).boxed().toList());
        }
    }

    /**
     * @param linePages the page of each staff line
     * @param flowPages the page of each part of each flow block
     * @param pinnedPages the page of each part of each pinned block
     */
    private record PagesCase(
        SongCase songCase, List<Integer> linePages, List<List<Integer>> flowPages, List<List<Integer>> pinnedPages
    ) {

        @Override
        public String toString() {
            return songCase.toString();
        }
    }

    private static Stream<PagesCase> pagesCases() {
        return Stream.of(
            new PagesCase(STAFF_LINES_EXACT_FIT, List.of(0, 0, 0), List.of(), List.of()),
            new PagesCase(BLOCKS_EXACT_FIT, List.of(0), List.of(List.of(0)), List.of(List.of(0))),
            // The block that the pinned block pushes off the page stays off it.
            new PagesCase(
                FILLED_PAGE_THEN_PINNED, List.of(0), List.of(List.of(0), List.of(1)), List.of(List.of(1))),
            // Reserving room cannot help, so only the pinned block moves.
            new PagesCase(BLOCK_ALONE_ON_LAST_PAGE, List.of(0), List.of(List.of(1)), List.of(List.of(2))),
            new PagesCase(
                BROKEN_FOOTNOTES_THEN_COPYRIGHT, List.of(0), List.of(), List.of(List.of(1, 2, 3), List.of(3))));
    }

    private static List<List<Integer>> pagesOfParts(List<List<Paginator.Part>> partsOfEachBlock) {
        return partsOfEachBlock.stream()
            .map(parts -> parts.stream().map(Paginator.Part::pageIndex).toList())
            .toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pagesCases")
    void testTheItemsStandOnTheExpectedPages(PagesCase testCase) {
        var pagination = Paginator.paginate(Measured.of(testCase.songCase()).input());

        assertThat(pagination.lines().stream().map(Paginator.LinePlacement::pageIndex).toList())
            .isEqualTo(testCase.linePages());
        assertThat(pagesOfParts(pagination.flowBlocks())).isEqualTo(testCase.flowPages());
        assertThat(pagesOfParts(pagination.pinnedBlocks())).isEqualTo(testCase.pinnedPages());
    }
}
