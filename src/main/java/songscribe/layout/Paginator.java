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
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Ss;

/**
 * Divides a song into pages.
 * <p>
 * A <em>staff line</em> is a line of music, and a <em>row</em> is a line of text. An <em>item</em> is a
 * staff line, a block, or one part of a broken block. Page indexes count from 0, and each top is
 * measured down from the top of the content area of its page.
 */
public final class Paginator {

    /**
     * What there is to divide.
     *
     * @param pageContentHeight the height of a page between its vertical margins
     * @param firstLineTop the top of the paint extent of the first staff line, on the first page
     * @param flowBlocks the blocks that follow the last staff line, from the top
     * @param pinnedBlock the block that stands at the bottom of the last page, or {@code null} for none
     */
    public record Input(
        Ss pageContentHeight,
        Ss firstLineTop,
        StaffSpacing staffSpacing,
        List<Block> flowBlocks,
        @Nullable Block pinnedBlock
    ) {

        public Input {
            flowBlocks = List.copyOf(flowBlocks);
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

        private boolean isTallerThan(ContentArea contentArea) {
            return !contentArea.holds(heightSs());
        }

        /** @param bottomSs the bottom of the item that the block would stand below */
        private boolean fitsBelow(double bottomSs, ContentArea contentArea) {
            return contentArea.holds(bottomSs + heightWithSpaceSs());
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
     * @param pinnedParts the parts of the pinned block; empty when there is none
     */
    public record Pagination(
        int pageCount,
        List<LinePlacement> lines,
        List<List<Part>> flowBlocks,
        List<Part> pinnedParts
    ) {

        public Pagination {
            lines = List.copyOf(lines);
            flowBlocks = List.copyOf(flowBlocks);
            pinnedParts = List.copyOf(pinnedParts);
        }
    }

    /**
     * @param top the top of the line's paint extent
     * @param fit whether the line stays above the bottom of the content area
     */
    public record LinePlacement(int pageIndex, Ss top, ContentFit fit) {}

    /**
     * The rows of a block that stand on one page.
     *
     * @param top the top of the first of these rows
     * @param fit whether the rows stay above the bottom of the content area
     */
    public record Part(int pageIndex, Ss top, RowRange rows, ContentFit fit) {}

    /** The part of a page between its vertical margins. */
    private record ContentArea(Ss height) {

        /** An exact fit counts, also when rounding puts the bottom just past it. */
        private boolean holds(double bottomSs) {
            return height.isAtLeast(new Ss(bottomSs));
        }

        /** @return 0 when the item passes the bottom of the area */
        private double freeHeightBelowSs(double bottomSs) {
            return Math.max(0, height.value() - bottomSs);
        }
    }

    private Paginator() {}

    /**
     * An item fits on a page when its bottom is at or above the bottom of the content area; an exact
     * fit counts. A block is broken when it is taller than the content area of a page, and only then.
     *
     * @return the place of every staff line and block
     * @invariant the staff lines, then the flow blocks, then the pinned block are in order down the
     *     pages, and no two items on a page overlap
     * @invariant every page holds an item, and the first page holds a staff line
     * @invariant the top of the first staff line is at {@link Input#firstLineTop}
     * @invariant the midlines of adjacent staff lines on one page are
     *     {@link StaffSpacing#midlinePitch} apart
     * @invariant the first item on a page after the first is at the top of the page, unless it is the
     *     pinned block on the last page; the space above a block that is first on its page is dropped
     * @invariant a block that is not first on its page has at least its space above it
     * @invariant only a staff line that is first on its page, or a row that is alone in its part and
     *     taller than a page, passes the bottom of the content area. The fit of an item is
     *     {@link ContentFit#CUT} exactly when the item passes that bottom.
     * @invariant a block that is not broken has one part, with all of its rows
     * @invariant the parts of a broken block are on consecutive pages, the first of them at the top of
     *     a page unless it is on the last page. Together they hold every row that is not blank, once
     *     and in order, and no part starts or ends with a blank row. Each part holds as many rows as
     *     fit on its page, unless its last row moved to the page of the pinned block.
     * @invariant the bottom of the pinned block is at the bottom of the content area of the last page,
     *     unless its last row is alone in its part and taller than a page
     * @invariant when the pinned block and its space above fit below the other items on the last page,
     *     it stands there, and every other item is where it is without a pinned block
     * @invariant otherwise, only the last item before the pinned block moves, to the top of a further
     *     page, and the pinned block stands on that page with it. This happens only when that item is
     *     not alone on its page, and when the item and the pinned block with its space above fit on one
     *     page. To move more items never helps, because each further item only takes more of the room
     *     on the page of the pinned block. Every other item is where it is without a pinned block, so
     *     the page that the item leaves reserves no room for the pinned block.
     * @invariant when that last item is the last part of a broken block, its last row that is not blank
     *     moves in place of the whole part, under the same condition of height. The part that stays
     *     keeps its place.
     * @invariant otherwise, the pinned block has pages of its own, and every other item is where it is
     *     without a pinned block
     */
    public static Pagination paginate(Input input) {
        var contentArea = new ContentArea(input.pageContentHeight());
        var pinnedBlock = input.pinnedBlock();
        var content = fillContent(input, contentArea);

        if (pinnedBlock == null) {
            return content.withPinned(content.pageCount(), List.of());
        }

        if (content.hasRoomFor(pinnedBlock, contentArea)) {
            return content.withPinnedOnLastPage(pinnedBlock, contentArea);
        }

        var moved = content.withLastItemMovedFor(pinnedBlock, input, contentArea);

        if (moved != null) {
            return moved.withPinnedOnLastPage(pinnedBlock, contentArea);
        }

        return withPinnedOnOwnPages(content, pinnedBlock, contentArea);
    }

    private static Content fillContent(Input input, ContentArea contentArea) {
        var filler = new PageFiller(contentArea, 0, input.firstLineTop().value());
        var lines = filler.placeLines(input.staffSpacing());
        var flowBlocks = input.flowBlocks().stream().map(filler::placeBlock).toList();
        return new Content(filler.pageIndex + 1, filler.bottomSs, lines, flowBlocks);
    }

    private static Pagination withPinnedOnOwnPages(Content content, Block pinnedBlock, ContentArea contentArea) {
        var filler = new PageFiller(contentArea, content.pageCount(), 0);
        var parts = filler.placeBlock(pinnedBlock);
        var lastPage = filler.pageIndex;
        var dropSs = contentArea.freeHeightBelowSs(filler.bottomSs);
        var dropped = parts.stream()
            .map(part -> part.pageIndex() == lastPage ? movedDown(part, dropSs) : part)
            .toList();

        return content.withPinned(lastPage + 1, dropped);
    }

    /** @param distanceSs at most the free height below the part, so that its fit stays the same */
    private static Part movedDown(Part part, double distanceSs) {
        return new Part(part.pageIndex(), new Ss(part.top().value() + distanceSs), part.rows(), part.fit());
    }

    /** Requires a place where the whole block is above the bottom of the content area. */
    private static Part wholeBlock(Block block, int pageIndex, double topSs) {
        return new Part(pageIndex, new Ss(topSs), new RowRange(0, block.rows().size()), ContentFit.FITS);
    }

    /**
     * The staff lines and the flow blocks on their pages.
     *
     * @param bottomSs the bottom of the last item, on the last page
     */
    private record Content(
        int pageCount, double bottomSs, List<LinePlacement> lines, List<List<Part>> flowBlocks
    ) {

        private Pagination withPinned(int totalPageCount, List<Part> pinnedParts) {
            return new Pagination(totalPageCount, lines, flowBlocks, pinnedParts);
        }

        private boolean hasRoomFor(Block pinnedBlock, ContentArea contentArea) {
            return pinnedBlock.fitsBelow(bottomSs, contentArea);
        }

        /** Requires {@link #hasRoomFor}. */
        private Pagination withPinnedOnLastPage(Block pinnedBlock, ContentArea contentArea) {
            var topSs = contentArea.height().value() - pinnedBlock.heightSs();
            return withPinned(pageCount, List.of(wholeBlock(pinnedBlock, pageCount - 1, topSs)));
        }

        /**
         * Requires that the pinned block does not fit below the last item on the present last page.
         *
         * @return the content with its last item, or the last row of a broken block, alone on a further
         *     page, where the pinned block has room below it; {@code null} when no item can share a
         *     further page with the pinned block
         */
        private @Nullable Content withLastItemMovedFor(Block pinnedBlock, Input input, ContentArea contentArea) {
            // No check for an item that is alone on its page is needed after the first page: that item is
            // at the top, so a further page has no more room for the pinned block than this one.
            if (flowBlocks.isEmpty()) {
                // The first staff line stands below the title, so a move would gain room, and would leave
                // the first page without music.
                if (lines.size() == 1) {
                    return null;
                }

                var lineHeightSs = lastLineHeightSs(input.staffSpacing());
                return pinnedBlock.fitsBelow(lineHeightSs, contentArea) ? withLastLineMoved(lineHeightSs) : null;
            }

            var lastBlock = input.flowBlocks().getLast();

            if (lastBlock.isTallerThan(contentArea)) {
                var rows = lastBlock.rows();
                var lastRow = rows.get(flowBlocks.getLast().getLast().rows().end() - 1);
                var rowHeightSs = lastRow.bottom().value() - lastRow.top().value();
                return pinnedBlock.fitsBelow(rowHeightSs, contentArea) ? withLastRowMoved(rows, rowHeightSs) : null;
            }

            return pinnedBlock.fitsBelow(lastBlock.heightSs(), contentArea) ? withLastBlockMoved(lastBlock) : null;
        }

        private double lastLineHeightSs(StaffSpacing staffSpacing) {
            var lastLine = lines.size() - 1;
            return staffSpacing.paintAboveMidline(lastLine).value()
                + staffSpacing.paintBelowMidline(lastLine).value();
        }

        private Content withLastLineMoved(double lineHeightSs) {
            var movedLine = new LinePlacement(pageCount, new Ss(0), ContentFit.FITS);
            return new Content(pageCount + 1, lineHeightSs, withLast(lines, movedLine), flowBlocks);
        }

        private Content withLastBlockMoved(Block block) {
            var movedParts = List.of(wholeBlock(block, pageCount, 0));
            return new Content(pageCount + 1, block.heightSs(), lines, withLast(flowBlocks, movedParts));
        }

        /** Requires that the last part of the last flow block has another row that is not blank. */
        private Content withLastRowMoved(List<Row> rows, double rowHeightSs) {
            var parts = flowBlocks.getLast();
            var lastPart = parts.getLast();
            var firstRow = lastPart.rows().first();
            var end = lastPart.rows().end();
            var movedRow = end - 1;
            var stayingEnd = movedRow;

            while (rows.get(stayingEnd - 1).isBlank()) {
                stayingEnd--;
            }

            var stayingPart = new Part(
                lastPart.pageIndex(), lastPart.top(), new RowRange(firstRow, stayingEnd), lastPart.fit());
            var movedPart = new Part(pageCount, new Ss(0), new RowRange(movedRow, end), ContentFit.FITS);
            var newParts = new ArrayList<>(withLast(parts, stayingPart));
            newParts.add(movedPart);

            return new Content(pageCount + 1, rowHeightSs, lines, withLast(flowBlocks, newParts));
        }

        private static <T> List<T> withLast(List<T> items, T last) {
            var changed = new ArrayList<>(items);
            changed.set(changed.size() - 1, last);
            return changed;
        }
    }

    /** Places items from the top of a page, each below the one before it, and starts pages as needed. */
    private static final class PageFiller {

        private final ContentArea contentArea;

        private int pageIndex;
        private double bottomSs;
        private boolean pageHasItem = false;

        private PageFiller(ContentArea contentArea, int firstPageIndex, double firstTopSs) {
            this.contentArea = contentArea;
            pageIndex = firstPageIndex;
            bottomSs = firstTopSs;
        }

        private ContentFit fitOf(double itemBottomSs) {
            return contentArea.holds(itemBottomSs) ? ContentFit.FITS : ContentFit.CUT;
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

                if (pageHasItem && !contentArea.holds(midlineSs + pitchSs + belowSs)) {
                    startPage();
                }

                midlineSs = pageHasItem ? midlineSs + pitchSs : bottomSs + aboveSs;
                var lineBottomSs = midlineSs + belowSs;
                placements.add(
                    new LinePlacement(pageIndex, new Ss(midlineSs - aboveSs), fitOf(lineBottomSs)));
                endItemAt(lineBottomSs);
            }

            return placements;
        }

        private List<Part> placeBlock(Block block) {
            if (pageHasItem && !block.fitsBelow(bottomSs, contentArea)) {
                startPage();
            }

            if (block.isTallerThan(contentArea)) {
                return placeBrokenBlock(block.rows());
            }

            var topSs = pageHasItem ? bottomSs + block.spaceAbove().value() : bottomSs;
            endItemAt(topSs + block.heightSs());
            return List.of(wholeBlock(block, pageIndex, topSs));
        }

        private List<Part> placeBrokenBlock(List<Row> rows) {
            var parts = new ArrayList<Part>();
            var filledRows = IntStream.range(0, rows.size()).filter(i -> !rows.get(i).isBlank()).toArray();
            var placedCount = 0;

            while (placedCount < filledRows.length) {
                if (pageHasItem) {
                    startPage();
                }

                var first = filledRows[placedCount];
                var firstTopSs = rows.get(first).top().value();
                var last = first;
                placedCount++;

                while (placedCount < filledRows.length) {
                    var next = filledRows[placedCount];

                    if (!contentArea.holds(rows.get(next).bottom().value() - firstTopSs)) {
                        break;
                    }

                    last = next;
                    placedCount++;
                }

                var partBottomSs = rows.get(last).bottom().value() - firstTopSs;
                parts.add(new Part(
                    pageIndex, new Ss(0), new RowRange(first, last + 1), fitOf(partBottomSs)));
                endItemAt(partBottomSs);
            }

            return parts;
        }
    }
}
