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

import org.jspecify.annotations.Nullable;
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

    private static final int SPACE_ABOVE_FOOTNOTE_ROWS = 2;

    private static final int LINES_OF_A_MULTI_LINE_SONG = 3;

    private static final int UPPER_BLOCK_ROWS = 3;

    private static final int FOOTNOTE_ROWS_THAT_MOVE_A_BLOCK = 7;

    /** The rows of a block whose last part leaves room for one more row on its page. */
    private static final int BROKEN_BLOCK_ROWS = 2 * PAGE_ROWS - 1;

    private static final int BLANK_ROWS_ABOVE_THE_LAST = 2;

    private static final int ROWS_ABOVE_THE_BLANK_ROWS = BROKEN_BLOCK_ROWS - 1 - BLANK_ROWS_ABOVE_THE_LAST;

    private static final int ROWS_ABOVE_A_LOW_STAFF_LINE = 3;

    /** They fit on a page with one staff line, but not below {@link #ROWS_ABOVE_A_LOW_STAFF_LINE}. */
    private static final int FOOTNOTE_ROWS_UNDER_A_LOW_STAFF_LINE = 8;

    private static final char BLANK_ROW = '_';

    private static final char FILLED_ROW = 'x';

    /** A block, as its rows from the top: {@value #FILLED_ROW} is a row and {@value #BLANK_ROW} a blank one. */
    private record Text(int spaceAboveRows, String rows) {

        static Text of(int rowCount) {
            return new Text(0, String.valueOf(FILLED_ROW).repeat(rowCount));
        }

        Text withSpaceAbove(int spaceRows) {
            return new Text(spaceRows, rows);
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
        int firstLineTopRows,
        List<Text> flowBlocks,
        @Nullable Text pinnedBlock
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static SongCase song(String description, List<Text> flowBlocks, @Nullable Text pinnedBlock) {
        return new SongCase(description, 1, PageHeight.ROWS, 0, flowBlocks, pinnedBlock);
    }

    private static SongCase staffLines(String description, PageHeight pageHeight) {
        return new SongCase(description, LINES_OF_A_MULTI_LINE_SONG, pageHeight, 0, List.of(), null);
    }

    private static final SongCase STAFF_LINES_EXACT_FIT =
        staffLines("the staff lines fit a page exactly", PageHeight.THE_STAFF_LINES);

    private static final SongCase BLOCKS_EXACT_FIT = song(
        "the staff line, a block and a pinned block fit a page exactly",
        List.of(Text.of(HALF_PAGE_ROWS)),
        Text.of(PAGE_ROWS - HALF_PAGE_ROWS - 1));

    private static final SongCase FILLED_PAGE_THEN_PINNED = song(
        "content fills a page without the pinned block",
        List.of(Text.of(HALF_PAGE_ROWS - 1), Text.of(HALF_PAGE_ROWS)),
        Text.of(SHORT_BLOCK_ROWS));

    private static final SongCase BLOCK_ALONE_ON_LAST_PAGE = song(
        "a block that fits a page but not the page less the pinned block is alone on the last page",
        List.of(Text.of(PAGE_ROWS)),
        Text.of(SHORT_BLOCK_ROWS));

    private static final SongCase SPACE_ABOVE_FOOTNOTES_EXACT_FIT = song(
        "footnotes and the space above them fit a page exactly",
        List.of(),
        Text.of(PAGE_ROWS - 1 - SPACE_ABOVE_FOOTNOTE_ROWS).withSpaceAbove(SPACE_ABOVE_FOOTNOTE_ROWS));

    private static final SongCase SPACE_ABOVE_FOOTNOTES_TOO_TALL = song(
        "footnotes that fit a page only without the space above them move to the next page",
        List.of(),
        Text.of(PAGE_ROWS - 1).withSpaceAbove(SPACE_ABOVE_FOOTNOTE_ROWS));

    private static final SongCase LAST_BLOCK_ONLY_MOVES = song(
        "only the last block moves, although the page that it leaves still has no room for the footnotes",
        List.of(Text.of(UPPER_BLOCK_ROWS), Text.of(SHORT_BLOCK_ROWS)),
        Text.of(FOOTNOTE_ROWS_THAT_MOVE_A_BLOCK));

    private static final SongCase LAST_STAFF_LINE_MOVES = new SongCase(
        "the last staff line moves with the footnotes, on a page that the staff lines fill exactly",
        LINES_OF_A_MULTI_LINE_SONG, PageHeight.THE_STAFF_LINES, 0, List.of(), Text.of(1));

    private static final SongCase LAST_ROW_OF_BROKEN_BLOCK_MOVES = song(
        "a broken block whose last part leaves no room for the pinned block",
        List.of(Text.of(BROKEN_BLOCK_ROWS)),
        Text.of(SHORT_BLOCK_ROWS));

    private static final SongCase ROW_BELOW_BLANK_ROWS_MOVES = song(
        "the last row of a broken block moves, and the blank rows above it are in no part",
        List.of(new Text(
            0,
            String.valueOf(FILLED_ROW).repeat(ROWS_ABOVE_THE_BLANK_ROWS)
                + String.valueOf(BLANK_ROW).repeat(BLANK_ROWS_ABOVE_THE_LAST)
                + FILLED_ROW)),
        Text.of(SHORT_BLOCK_ROWS));

    private static final SongCase PINNED_BLOCK_TOO_TALL_TO_SHARE = song(
        "a pinned block that cannot share the last page",
        List.of(Text.of(HALF_PAGE_ROWS)),
        Text.of(PAGE_ROWS - 1));

    private static final SongCase SPACE_ABOVE_FOOTNOTES_KEEPS_THE_LAST_BLOCK = song(
        "the last block and the footnotes fit on one page only without the space above the footnotes",
        List.of(Text.of(UPPER_BLOCK_ROWS), Text.of(SHORT_BLOCK_ROWS)),
        Text.of(FOOTNOTE_ROWS_THAT_MOVE_A_BLOCK).withSpaceAbove(SPACE_ABOVE_FOOTNOTE_ROWS));

    private static final SongCase ONLY_STAFF_LINE_STAYS = new SongCase(
        "the only staff line stays, although it and the footnotes would fit on a further page",
        1, PageHeight.ROWS, ROWS_ABOVE_A_LOW_STAFF_LINE, List.of(), Text.of(FOOTNOTE_ROWS_UNDER_A_LOW_STAFF_LINE));

    private static Stream<SongCase> rowsTallerThanAPage() {
        return Stream.of(
            new SongCase(
                "lyrics of one row that is taller than a page",
                1, PageHeight.HALF_A_STAFF_LINE, 0, List.of(Text.of(1)), null),
            new SongCase(
                "footnotes of one row that is taller than a page",
                1, PageHeight.HALF_A_STAFF_LINE, 0, List.of(), Text.of(1)));
    }

    private static Stream<SongCase> tallBlocks() {
        return Stream.of(TALLER_THAN_A_PAGE, TALLER_THAN_TWO_PAGES).flatMap(tallRows -> Stream.concat(
            IntStream.range(0, FLOW_BLOCK_COUNT).mapToObj(tallIndex -> song(
                "flow block " + tallIndex + " of " + tallRows + " rows",
                IntStream.range(0, FLOW_BLOCK_COUNT)
                    .mapToObj(i -> Text.of(i == tallIndex ? tallRows : SHORT_BLOCK_ROWS))
                    .toList(),
                null)),
            Stream.of(song(
                "footnotes of " + tallRows + " rows",
                List.of(),
                Text.of(tallRows)))));
    }

    private static Stream<SongCase> songs() {
        return Stream.of(
            Stream.of(
                STAFF_LINES_EXACT_FIT,
                SPACE_ABOVE_FOOTNOTES_EXACT_FIT,
                SPACE_ABOVE_FOOTNOTES_TOO_TALL,
                BLOCKS_EXACT_FIT,
                staffLines("a staff line taller than a page", PageHeight.HALF_A_STAFF_LINE),
                song(
                    "a break that falls on blank rows",
                    List.of(new Text(0, "xxxxxxxxx__xxxx")),
                    null),
                song(
                    "a block that follows the last part of a broken one",
                    List.of(Text.of(TALLER_THAN_A_PAGE), new Text(1, "xx")),
                    null),
                song(
                    "three flow blocks that fit a page alone but not together",
                    List.of(Text.of(HALF_PAGE_ROWS), Text.of(HALF_PAGE_ROWS), Text.of(HALF_PAGE_ROWS)),
                    null),
                FILLED_PAGE_THEN_PINNED,
                BLOCK_ALONE_ON_LAST_PAGE,
                LAST_BLOCK_ONLY_MOVES,
                LAST_STAFF_LINE_MOVES,
                LAST_ROW_OF_BROKEN_BLOCK_MOVES,
                ROW_BELOW_BLANK_ROWS_MOVES,
                PINNED_BLOCK_TOO_TALL_TO_SHARE,
                SPACE_ABOVE_FOOTNOTES_KEEPS_THE_LAST_BLOCK,
                ONLY_STAFF_LINE_STAYS,
                new SongCase(
                    "a first line that starts at the bottom of the page",
                    LINES_OF_A_MULTI_LINE_SONG, PageHeight.ROWS, PAGE_ROWS, List.of(), null)),
            tallBlocks(),
            rowsTallerThanAPage()
        ).flatMap(cases -> cases);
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
            var pinnedText = songCase.pinnedBlock();
            var input = new Paginator.Input(
                new Ss(pageHeightSs),
                new Ss(songCase.firstLineTopRows() * rowHeightSs),
                spacing,
                songCase.flowBlocks().stream().map(text -> text.toBlock(rowHeightSs)).toList(),
                pinnedText == null ? null : pinnedText.toBlock(rowHeightSs));

            return new Measured(songCase, spacing, input);
        }

        double pageHeightSs() {
            return input.pageContentHeight().value();
        }

        /** The flow blocks and then the pinned block, if there is one. */
        List<Paginator.Block> allBlocks() {
            return Stream.concat(input.flowBlocks().stream(), pinnedBlocks().stream()).toList();
        }

        /** The pinned block, as a list of none or one. */
        List<Paginator.Block> pinnedBlocks() {
            var pinnedBlock = input.pinnedBlock();

            return pinnedBlock == null ? List.of() : List.of(pinnedBlock);
        }
    }

    private enum ItemKind {
        STAFF_LINE, FLOW_PART, PINNED_PART
    }

    /** @param rowCount the rows of a part of a block; 0 for a staff line */
    private record Item(
        ItemKind kind, int pageIndex, double topSs, double bottomSs, double spaceAboveSs, int rowCount, ContentFit fit
    ) {

        boolean isLoneRowTallerThan(double pageHeightSs) {
            return rowCount == 1 && bottomSs - topSs > pageHeightSs + TOLERANCE_SS;
        }
    }

    /** The parts of the pinned block, as a list of none or one to stand beside {@link Measured#pinnedBlocks}. */
    private static List<List<Paginator.Part>> pinnedPartsOf(Measured measured, Paginator.Pagination pagination) {
        return measured.pinnedBlocks().isEmpty() ? List.of() : List.of(pagination.pinnedParts());
    }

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
                items.add(new Item(
                    kind, part.pageIndex(), topSs, topSs + heightSs, block.spaceAbove().value(),
                    part.rows().end() - part.rows().first(), part.fit()));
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
            items.add(new Item(ItemKind.STAFF_LINE, line.pageIndex(), topSs, bottomSs, 0, 0, line.fit()));
        }

        items.addAll(partItems(ItemKind.FLOW_PART, measured.input().flowBlocks(), pagination.flowBlocks()));
        items.addAll(
            partItems(ItemKind.PINNED_PART, measured.pinnedBlocks(), pinnedPartsOf(measured, pagination)));

        return items;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testTheItemsKeepTheirOrderAndNeverOverlap(SongCase songCase) {
        var measured = Measured.of(songCase);
        var items = itemsOf(measured, Paginator.paginate(measured.input()));

        assertThat(items.getFirst().topSs()).isCloseTo(measured.input().firstLineTop().value(), within(TOLERANCE_SS));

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
    void testEveryPageHasAnItemAndOnlyAFirstStaffLineOrALoneTallRowPassesTheBottom(SongCase songCase) {
        var measured = Measured.of(songCase);
        var pagination = Paginator.paginate(measured.input());
        var items = itemsOf(measured, pagination);

        assertThat(items.stream().map(Item::pageIndex).collect(Collectors.toSet()))
            .containsExactlyInAnyOrderElementsOf(IntStream.range(0, pagination.pageCount()).boxed().toList());

        for (var i = 0; i < items.size(); i++) {
            var item = items.get(i);
            var isFirstOnPage = i == 0 || items.get(i - 1).pageIndex() != item.pageIndex();

            var passesBottom = item.bottomSs() > measured.pageHeightSs() + TOLERANCE_SS;

            var isFirstStaffLine = item.kind() == ItemKind.STAFF_LINE && isFirstOnPage;

            if (!isFirstStaffLine && !item.isLoneRowTallerThan(measured.pageHeightSs())) {
                assertThat(passesBottom).isFalse();
            }

            assertThat(item.fit()).isEqualTo(passesBottom ? ContentFit.CUT : ContentFit.FITS);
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

        if (songCase.pinnedBlock() == null) {
            assertThat(pagination.pinnedParts()).isEmpty();
            return;
        }

        var last = itemsOf(measured, pagination).getLast();

        assertThat(last.pageIndex()).isEqualTo(pagination.pageCount() - 1);

        if (!last.isLoneRowTallerThan(measured.pageHeightSs())) {
            assertThat(last.bottomSs()).isCloseTo(measured.pageHeightSs(), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testABlockBreaksOnlyWhenTallerThanAPageAndItsPartsHoldEveryFilledRow(SongCase songCase) {
        var measured = Measured.of(songCase);
        var pagination = Paginator.paginate(measured.input());
        var blocks = measured.allBlocks();
        var partsOfEachBlock = Stream.concat(
            pagination.flowBlocks().stream(), pinnedPartsOf(measured, pagination).stream()).toList();

        assertThat(partsOfEachBlock).hasSameSizeAs(blocks);

        for (var i = 0; i < blocks.size(); i++) {
            var rows = blocks.get(i).rows();
            var parts = partsOfEachBlock.get(i);

            if (rows.getLast().bottom().value() <= measured.pageHeightSs() + TOLERANCE_SS) {
                assertThat(parts).singleElement()
                    .extracting(Paginator.Part::rows)
                    .isEqualTo(new RowRange(0, rows.size()));
                continue;
            }

            if (rows.stream().filter(row -> !row.isBlank()).count() > 1) {
                assertThat(parts).hasSizeGreaterThan(1);
            }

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

    /** The rows of a block that stand on one page. */
    private record RowsOnPage(int pageIndex, RowRange rows) {

        static List<RowsOnPage> of(List<Paginator.Part> parts) {
            return parts.stream().map(part -> new RowsOnPage(part.pageIndex(), part.rows())).toList();
        }
    }

    /** The one part of a block of {@code rowCount} rows that is not broken. */
    private static List<RowsOnPage> wholeOnPage(int pageIndex, int rowCount) {
        return List.of(new RowsOnPage(pageIndex, new RowRange(0, rowCount)));
    }

    /**
     * @param linePages the page of each staff line
     * @param flowParts the page and the rows of each part of each flow block
     * @param pinnedParts the page and the rows of each part of the pinned block
     */
    private record PagesCase(
        SongCase songCase, List<Integer> linePages, List<List<RowsOnPage>> flowParts, List<RowsOnPage> pinnedParts
    ) {

        @Override
        public String toString() {
            return songCase.toString();
        }
    }

    private static Stream<PagesCase> pagesCases() {
        return Stream.of(
            new PagesCase(STAFF_LINES_EXACT_FIT, List.of(0, 0, 0), List.of(), List.of()),
            new PagesCase(
                BLOCKS_EXACT_FIT,
                List.of(0),
                List.of(wholeOnPage(0, HALF_PAGE_ROWS)),
                wholeOnPage(0, PAGE_ROWS - HALF_PAGE_ROWS - 1)),
            new PagesCase(
                SPACE_ABOVE_FOOTNOTES_EXACT_FIT,
                List.of(0),
                List.of(),
                wholeOnPage(0, PAGE_ROWS - 1 - SPACE_ABOVE_FOOTNOTE_ROWS)),
            new PagesCase(SPACE_ABOVE_FOOTNOTES_TOO_TALL, List.of(0), List.of(), wholeOnPage(1, PAGE_ROWS - 1)),
            // The block that the pinned block pushes off the page stays off it.
            new PagesCase(
                FILLED_PAGE_THEN_PINNED,
                List.of(0),
                List.of(wholeOnPage(0, HALF_PAGE_ROWS - 1), wholeOnPage(1, HALF_PAGE_ROWS)),
                wholeOnPage(1, SHORT_BLOCK_ROWS)),
            // The block is alone on its page, so only the pinned block moves.
            new PagesCase(
                BLOCK_ALONE_ON_LAST_PAGE,
                List.of(0),
                List.of(wholeOnPage(1, PAGE_ROWS)),
                wholeOnPage(2, SHORT_BLOCK_ROWS)),
            new PagesCase(
                LAST_BLOCK_ONLY_MOVES,
                List.of(0),
                List.of(wholeOnPage(0, UPPER_BLOCK_ROWS), wholeOnPage(1, SHORT_BLOCK_ROWS)),
                wholeOnPage(1, FOOTNOTE_ROWS_THAT_MOVE_A_BLOCK)),
            new PagesCase(LAST_STAFF_LINE_MOVES, List.of(0, 0, 1), List.of(), wholeOnPage(1, 1)),
            new PagesCase(
                LAST_ROW_OF_BROKEN_BLOCK_MOVES,
                List.of(0),
                List.of(List.of(
                    new RowsOnPage(1, new RowRange(0, PAGE_ROWS)),
                    new RowsOnPage(2, new RowRange(PAGE_ROWS, BROKEN_BLOCK_ROWS - 1)),
                    new RowsOnPage(3, new RowRange(BROKEN_BLOCK_ROWS - 1, BROKEN_BLOCK_ROWS)))),
                wholeOnPage(3, SHORT_BLOCK_ROWS)),
            new PagesCase(
                ROW_BELOW_BLANK_ROWS_MOVES,
                List.of(0),
                List.of(List.of(
                    new RowsOnPage(1, new RowRange(0, PAGE_ROWS)),
                    new RowsOnPage(2, new RowRange(PAGE_ROWS, ROWS_ABOVE_THE_BLANK_ROWS)),
                    new RowsOnPage(3, new RowRange(BROKEN_BLOCK_ROWS - 1, BROKEN_BLOCK_ROWS)))),
                wholeOnPage(3, SHORT_BLOCK_ROWS)),
            new PagesCase(
                PINNED_BLOCK_TOO_TALL_TO_SHARE,
                List.of(0),
                List.of(wholeOnPage(0, HALF_PAGE_ROWS)),
                wholeOnPage(1, PAGE_ROWS - 1)),
            new PagesCase(
                SPACE_ABOVE_FOOTNOTES_KEEPS_THE_LAST_BLOCK,
                List.of(0),
                List.of(wholeOnPage(0, UPPER_BLOCK_ROWS), wholeOnPage(0, SHORT_BLOCK_ROWS)),
                wholeOnPage(1, FOOTNOTE_ROWS_THAT_MOVE_A_BLOCK)),
            new PagesCase(
                ONLY_STAFF_LINE_STAYS,
                List.of(0),
                List.of(),
                wholeOnPage(1, FOOTNOTE_ROWS_UNDER_A_LOW_STAFF_LINE)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pagesCases")
    void testTheItemsAndTheirRowsStandOnTheExpectedPages(PagesCase testCase) {
        var pagination = Paginator.paginate(Measured.of(testCase.songCase()).input());

        assertThat(pagination.lines().stream().map(Paginator.LinePlacement::pageIndex).toList())
            .isEqualTo(testCase.linePages());
        assertThat(pagination.flowBlocks().stream().map(RowsOnPage::of).toList()).isEqualTo(testCase.flowParts());
        assertThat(RowsOnPage.of(pagination.pinnedParts())).isEqualTo(testCase.pinnedParts());
    }

    /** @param rows {@link #NO_ROWS} for a staff line */
    private record Place(int pageIndex, Ss top, RowRange rows) {

        private static final RowRange NO_ROWS = new RowRange(0, 0);

        /** The places of the staff lines and then of the parts of the flow blocks. */
        static List<Place> beforeThePinnedBlock(Paginator.Pagination pagination) {
            return Stream.concat(
                pagination.lines().stream().map(line -> new Place(line.pageIndex(), line.top(), NO_ROWS)),
                pagination.flowBlocks()
                    .stream()
                    .flatMap(List::stream)
                    .map(part -> new Place(part.pageIndex(), part.top(), part.rows()))).toList();
        }
    }

    private static Stream<SongCase> songsWithAPinnedBlock() {
        return songs().filter(songCase -> songCase.pinnedBlock() != null);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songsWithAPinnedBlock")
    void testThePinnedBlockMovesNoItemButTheLastOntoItsOwnPage(SongCase songCase) {
        var input = Measured.of(songCase).input();
        var pagination = Paginator.paginate(input);
        var paginationWithoutPinned = Paginator.paginate(new Paginator.Input(
            input.pageContentHeight(), input.firstLineTop(), input.staffSpacing(), input.flowBlocks(), null));
        var places = Place.beforeThePinnedBlock(pagination);
        var placesWithoutPinned = Place.beforeThePinnedBlock(paginationWithoutPinned);
        var lastIndex = placesWithoutPinned.size() - 1;

        assertThat(places.subList(0, lastIndex)).isEqualTo(placesWithoutPinned.subList(0, lastIndex));

        if (places.equals(placesWithoutPinned)) {
            return;
        }

        var moved = places.getLast();
        var lastWithoutPinned = placesWithoutPinned.getLast();

        assertThat(moved.pageIndex())
            .isEqualTo(pagination.pinnedParts().getFirst().pageIndex())
            .isEqualTo(paginationWithoutPinned.pageCount());

        if (places.size() == placesWithoutPinned.size()) {
            assertThat(moved.rows()).isEqualTo(lastWithoutPinned.rows());
            return;
        }

        assertThat(places).hasSize(placesWithoutPinned.size() + 1);

        var left = places.get(lastIndex);
        assertThat(left.pageIndex()).isEqualTo(lastWithoutPinned.pageIndex());
        assertThat(left.top()).isEqualTo(lastWithoutPinned.top());
        assertThat(left.rows().first()).isEqualTo(lastWithoutPinned.rows().first());
        assertThat(left.rows().end()).isLessThan(lastWithoutPinned.rows().end());
    }
}
