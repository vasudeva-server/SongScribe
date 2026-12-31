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
import java.util.function.IntToDoubleFunction;
import java.util.stream.IntStream;

import songscribe.dom.Ss;

/**
 * Divides a song into pages.
 * <p>
 * A <em>staff line</em> is a line of music, and a <em>row</em> is a line of text. An <em>item</em> is a
 * staff line, a block, or one part of a broken block. Page indexes count from 0, and each top is
 * measured down from the top of the content area of its page.
 */
public final class Paginator {

    /** Absorbs the rounding in a bottom that is a sum of doubles, nothing more. */
    private static final double FIT_TOLERANCE_SS = 1e-6;

    /**
     * What there is to divide.
     *
     * @param pageContentHeight the height of a page between its vertical margins
     * @param headerHeight what stands above the first staff line on the first page, with the gap
     *     below it; 0 for none
     * @param flowBlocks the blocks that follow the last staff line, from the top
     * @param pinnedBlocks the blocks that stand at the bottom of the last page, from the top. The
     *     blocks after one that is taller than a page must fit on one page together, with the space
     *     above each of them and one row of the taller block above them.
     */
    public record Input(
        Ss pageContentHeight,
        Ss headerHeight,
        StaffSpacing staffSpacing,
        List<Block> flowBlocks,
        List<Block> pinnedBlocks
    ) {

        public Input {
            flowBlocks = List.copyOf(flowBlocks);
            pinnedBlocks = List.copyOf(pinnedBlocks);
        }
    }

    /**
     * A block of text.
     *
     * @param spaceAbove separates the block from what is above it on its page
     * @param rows from the top, at least one of them not blank. The top of the first is 0, and no two
     *     overlap. The bottom of the last is the bottom of the block.
     */
    public record Block(Ss spaceAbove, List<Row> rows) {

        public Block {
            rows = List.copyOf(rows);
        }

        private double heightSs() {
            return rows.getLast().bottom().value();
        }

        private double heightWithSpaceSs() {
            return spaceAbove.value() + heightSs();
        }
    }

    /**
     * @param top measured down from the top of the block
     * @param bottom measured down from the top of the block
     */
    public record Row(Ss top, Ss bottom, boolean isBlank) {}

    /**
     * @param lines one for each staff line, in order
     * @param flowBlocks the parts of each flow block, in the order of {@link Input#flowBlocks}
     * @param pinnedBlocks the parts of each pinned block, in the order of {@link Input#pinnedBlocks}
     */
    public record Pagination(
        int pageCount,
        List<LinePlacement> lines,
        List<List<Part>> flowBlocks,
        List<List<Part>> pinnedBlocks
    ) {

        public Pagination {
            lines = List.copyOf(lines);
            flowBlocks = List.copyOf(flowBlocks);
            pinnedBlocks = List.copyOf(pinnedBlocks);
        }
    }

    /** @param top the top of the line's paint extent */
    public record LinePlacement(int pageIndex, Ss top) {}

    /**
     * The rows of a block that stand on one page.
     *
     * @param top the top of the first of these rows
     */
    public record Part(int pageIndex, Ss top, RowRange rows) {}

    /** @param end the index after the last row */
    public record RowRange(int first, int end) {}

    private Paginator() {}

    /**
     * An item fits on a page when its bottom is at or above the bottom of the content area; an exact
     * fit counts. A block is broken when it is taller than the content area of a page, and only then.
     *
     * @return the place of every staff line and block
     * @invariant the staff lines, then the flow blocks, then the pinned blocks are in order down the
     *     pages, and no two items on a page overlap
     * @invariant every page holds an item, and the first page holds a staff line
     * @invariant the first staff line is directly below the header
     * @invariant the midlines of adjacent staff lines on one page are
     *     {@link StaffSpacing#midlinePitch} apart
     * @invariant the first item on a page after the first is at the top of the page, unless it is a
     *     pinned block on the last page; the space above a block that is first on its page is dropped
     * @invariant a block that is not first on its page has at least its space above it
     * @invariant only a staff line that is first on its page, or a row that is alone in its part and
     *     taller than a page, passes the bottom of the content area
     * @invariant a block that is not broken has one part, with all of its rows
     * @invariant the parts of a broken block are on consecutive pages, the first of them at the top of
     *     a page unless it is on the last page. Together they hold every row that is not blank, once
     *     and in order, and no part starts or ends with a blank row.
     * @invariant when there are pinned blocks, the bottom of the last one is at the bottom of the
     *     content area of the last page
     * @invariant the pinned blocks either all stand on one page, below the last staff line or flow
     *     block, or have pages of their own. To make room for them on a shared page, items or rows
     *     from the end of the last page can move to a further page. When they have pages of their own,
     *     every other item is where it is without pinned blocks.
     * @invariant when a broken pinned block has other pinned blocks after it, the last page holds at
     *     least one row of the broken block above them
     */
    public static Pagination paginate(Input input) {
        var contentHeightSs = input.pageContentHeight().value();
        var pinnedBlocks = input.pinnedBlocks();
        var unreserved = fillContent(input, page -> contentHeightSs);

        if (pinnedBlocks.isEmpty()) {
            return unreserved.withPinned(unreserved.pageCount(), List.of());
        }

        /*
            The pinned blocks reduce the capacity of the last page, but which page is last depends
            on the capacity. Exactly two passes settle it; a third would never end:

              pass 1   full capacity              page N   [ A B C ]   exactly full, N is last
              pass 2   N less the pinned blocks   page N   [ A B ]
                                                  page N+1 [ C ... pinned ]
              pass 3   N is not last, so full     page N   [ A B C ]   C is back, as in pass 1

            Page N keeps the capacity that pushed C out, although it is not the last page now.
         */
        var lastPage = unreserved.pageCount() - 1;
        var unpinnedHeightSs = contentHeightSs - totalHeightSs(pinnedBlocks);
        var reserved = fillContent(input, page -> page == lastPage ? unpinnedHeightSs : contentHeightSs);

        if (fits(reserved.bottomSs(), unpinnedHeightSs)) {
            var pageCount = reserved.pageCount();
            return reserved.withPinned(pageCount, stackPinned(pinnedBlocks, pageCount - 1, unpinnedHeightSs));
        }

        return withPinnedOnOwnPages(unreserved, pinnedBlocks, contentHeightSs);
    }

    private static boolean fits(double bottomSs, double capacitySs) {
        return bottomSs <= capacitySs + FIT_TOLERANCE_SS;
    }

    private static double totalHeightSs(List<Block> blocks) {
        return blocks.stream().mapToDouble(Block::heightWithSpaceSs).sum();
    }

    private static Content fillContent(Input input, IntToDoubleFunction capacityOfPageSs) {
        var filler = new PageFiller(
            input.pageContentHeight().value(), capacityOfPageSs, 0, input.headerHeight().value());
        var lines = filler.placeLines(input.staffSpacing());
        var flowBlocks = input.flowBlocks().stream().map(block -> filler.placeBlock(block, 0)).toList();
        return new Content(filler.pageIndex + 1, filler.bottomSs, lines, flowBlocks);
    }

    private static List<List<Part>> stackPinned(List<Block> blocks, int pageIndex, double topSs) {
        var placed = new ArrayList<List<Part>>();
        var bottomSs = topSs;

        for (var block : blocks) {
            placed.add(List.of(wholeBlock(block, pageIndex, bottomSs + block.spaceAbove().value())));
            bottomSs += block.heightWithSpaceSs();
        }

        return placed;
    }

    private static Pagination withPinnedOnOwnPages(
        Content content, List<Block> pinnedBlocks, double contentHeightSs
    ) {
        var filler = new PageFiller(contentHeightSs, page -> contentHeightSs, content.pageCount(), 0);
        var filled = new ArrayList<List<Part>>();

        for (var i = 0; i < pinnedBlocks.size(); i++) {
            var following = pinnedBlocks.subList(i + 1, pinnedBlocks.size());
            filled.add(filler.placeBlock(pinnedBlocks.get(i), totalHeightSs(following)));
        }

        var lastPage = filler.pageIndex;
        var dropSs = Math.max(0, contentHeightSs - filler.bottomSs);
        var dropped = filled.stream()
            .map(parts -> parts.stream()
                .map(part -> part.pageIndex() == lastPage ? movedDown(part, dropSs) : part)
                .toList())
            .toList();

        return content.withPinned(lastPage + 1, dropped);
    }

    private static Part movedDown(Part part, double distanceSs) {
        return new Part(part.pageIndex(), new Ss(part.top().value() + distanceSs), part.rows());
    }

    private static Part wholeBlock(Block block, int pageIndex, double topSs) {
        return new Part(pageIndex, new Ss(topSs), new RowRange(0, block.rows().size()));
    }

    /**
     * The staff lines and the flow blocks on their pages.
     *
     * @param bottomSs the bottom of the last item, on the last page
     */
    private record Content(
        int pageCount, double bottomSs, List<LinePlacement> lines, List<List<Part>> flowBlocks
    ) {

        private Pagination withPinned(int totalPageCount, List<List<Part>> pinnedBlocks) {
            return new Pagination(totalPageCount, lines, flowBlocks, pinnedBlocks);
        }
    }

    /** Places items from the top of a page, each below the one before it, and starts pages as needed. */
    private static final class PageFiller {

        private final double contentHeightSs;
        private final IntToDoubleFunction capacityOfPageSs;

        private int pageIndex;
        private double bottomSs;
        private boolean pageHasItem = false;

        private PageFiller(
            double contentHeightSs, IntToDoubleFunction capacityOfPageSs, int firstPageIndex, double firstTopSs
        ) {
            this.contentHeightSs = contentHeightSs;
            this.capacityOfPageSs = capacityOfPageSs;
            pageIndex = firstPageIndex;
            bottomSs = firstTopSs;
        }

        private double capacitySs() {
            return capacityOfPageSs.applyAsDouble(pageIndex);
        }

        private void startPage() {
            pageIndex++;
            bottomSs = 0;
            pageHasItem = false;
        }

        private void endItemAt(double itemBottomSs) {
            bottomSs = itemBottomSs;
            pageHasItem = true;
        }

        private List<LinePlacement> placeLines(StaffSpacing staffSpacing) {
            var placements = new ArrayList<LinePlacement>();
            var pitchSs = staffSpacing.midlinePitch().value();
            var midlineSs = 0.0;

            for (var i = 0; i < staffSpacing.lineCount(); i++) {
                var aboveSs = staffSpacing.paintAboveMidline(i).value();
                var belowSs = staffSpacing.paintBelowMidline(i).value();

                if (pageHasItem && !fits(midlineSs + pitchSs + belowSs, capacitySs())) {
                    startPage();
                }

                midlineSs = pageHasItem ? midlineSs + pitchSs : bottomSs + aboveSs;
                placements.add(new LinePlacement(pageIndex, new Ss(midlineSs - aboveSs)));
                endItemAt(midlineSs + belowSs);
            }

            return placements;
        }

        /**
         * @param followingSs the height to keep free below the last part of a block that breaks
         */
        private List<Part> placeBlock(Block block, double followingSs) {
            if (pageHasItem && !fits(bottomSs + block.heightWithSpaceSs(), capacitySs())) {
                startPage();
            }

            if (!fits(block.heightSs(), contentHeightSs)) {
                return placeBrokenBlock(block.rows(), followingSs);
            }

            var topSs = pageHasItem ? bottomSs + block.spaceAbove().value() : bottomSs;
            endItemAt(topSs + block.heightSs());
            return List.of(wholeBlock(block, pageIndex, topSs));
        }

        private List<Part> placeBrokenBlock(List<Row> rows, double followingSs) {
            var parts = new ArrayList<Part>();
            var filledRows = IntStream.range(0, rows.size()).filter(i -> !rows.get(i).isBlank()).toArray();
            var blockBottomSs = rows.get(filledRows[filledRows.length - 1]).bottom().value();
            var placedCount = 0;

            while (placedCount < filledRows.length) {
                if (pageHasItem) {
                    startPage();
                }

                var first = filledRows[placedCount];
                var firstTopSs = rows.get(first).top().value();
                var restHeightSs = blockBottomSs - firstTopSs;
                var restFits = fits(restHeightSs, capacitySs());
                var partCapacitySs = restFits ? capacitySs() - followingSs : capacitySs();
                var last = first;
                placedCount++;

                while (placedCount < filledRows.length) {
                    var next = filledRows[placedCount];

                    if (!fits(rows.get(next).bottom().value() - firstTopSs, partCapacitySs)) {
                        break;
                    }

                    last = next;
                    placedCount++;
                }

                parts.add(new Part(pageIndex, new Ss(0), new RowRange(first, last + 1)));
                endItemAt(rows.get(last).bottom().value() - firstTopSs);
            }

            return parts;
        }
    }
}
