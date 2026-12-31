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
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import songscribe.dom.Ss;

/**
 * The pages of a song, with the place of all that stands on them. Immutable. It is the same at every
 * zoom and on paper, so whatever shows or prints a song takes the pages from here.
 * <p>
 * Page indexes count from 0. The number and the place of the pages on the screen are not here.
 */
public final class ScorePages {

    private static final Ss SPACE_ABOVE_STAFF = new Ss(1.5);

    /**
     * What a song's pages are made of.
     *
     * @param lines the layout of each staff line, from the top; at least one
     * @param lyricFontMetrics what {@code lines} were laid out with
     * @param title has no lines when the song has no title
     * @param subtitle has no lines when the song has no subtitle
     * @param textBlocks no entry for a kind that the song has no text for
     */
    public record Input(
        List<LayoutResult> lines,
        LyricFontMetrics lyricFontMetrics,
        ScoreTextBlock title,
        ScoreTextBlock subtitle,
        Map<TextBlockKind, ScoreTextBlock> textBlocks,
        Ss lineWidth,
        PageModel.Size pageSize
    ) {

        public Input {
            lines = List.copyOf(lines);
            textBlocks = Map.copyOf(textBlocks);
        }

        private List<PresentBlock> blocksAt(TextBlockKind.Position position) {
            var blocks = new ArrayList<PresentBlock>();

            for (var kind : TextBlockKind.values()) {
                var block = textBlocks.get(kind);

                if (block != null && kind.position() == position) {
                    blocks.add(new PresentBlock(kind, block));
                }
            }

            return blocks;
        }
    }

    private record PresentBlock(TextBlockKind kind, ScoreTextBlock block) {

        private Ss width() {
            return block.text().width();
        }
    }

    /** What stands at a placement. */
    public sealed interface Content {

        record StaffLine(LayoutResult layout) implements Content {}

        record Text(MeasuredText text) implements Content {}
    }

    /**
     * @param left measured from the left edge of the content area of the page
     * @param top measured down from the top of the content area of the page
     * @param width of a staff line, the width of the staff, also when its content is wider. The
     *     content past the end of the staff is not to be shown.
     */
    public record Placement<C extends Content>(
        int pageIndex, Ss left, Ss top, Ss width, Ss height, C content
    ) {}

    private final Input input;

    private final int pageCount;

    private final List<Placement<Content.Text>> title;

    private final List<Placement<Content.Text>> subtitle;

    private final List<Placement<Content.StaffLine>> lines;

    private final Map<TextBlockKind, List<Placement<Content.Text>>> textBlocks;

    private ScorePages(Input input) {
        this.input = input;

        var titleBlock = input.title();
        var subtitleBlock = input.subtitle();
        var titleTopSs = titleBlock.spaceAbove().value();
        var subtitleTopSs =
            titleTopSs + titleBlock.text().height().value() + subtitleBlock.spaceAbove().value();
        var headerHeightSs =
            subtitleTopSs + subtitleBlock.text().height().value() + SPACE_ABOVE_STAFF.value();

        var flowBlocks = input.blocksAt(TextBlockKind.Position.FLOW);
        var pinnedBlocks = input.blocksAt(TextBlockKind.Position.PINNED_TO_LAST_PAGE);
        var pagination = Paginator.paginate(new Paginator.Input(
            input.pageSize().contentHeight(),
            new Ss(headerHeightSs),
            StaffSpacing.of(input.lines()),
            toPaginatorBlocks(flowBlocks),
            toPaginatorBlocks(pinnedBlocks)));

        pageCount = pagination.pageCount();
        title = placeTitle(titleBlock, new Ss(titleTopSs), input.lineWidth());
        subtitle = placeTitle(subtitleBlock, new Ss(subtitleTopSs), input.lineWidth());
        lines = placeLines(input, pagination.lines());

        // The blocks that flow share one left edge, also when they stand on different pages.
        var widestFlowSs = flowBlocks.stream().mapToDouble(block -> block.width().value()).max().orElse(0);
        var placements = new EnumMap<TextBlockKind, List<Placement<Content.Text>>>(TextBlockKind.class);
        placements.putAll(placeBlocks(
            flowBlocks, pagination.flowBlocks(), block -> leftOf(block, new Ss(widestFlowSs), input)));
        placements.putAll(placeBlocks(
            pinnedBlocks, pagination.pinnedBlocks(), block -> leftOf(block, block.width(), input)));
        textBlocks = Map.copyOf(placements);
    }

    public static ScorePages of(Input input) {
        return new ScorePages(input);
    }

    private static List<Paginator.Block> toPaginatorBlocks(List<PresentBlock> blocks) {
        return blocks.stream().map(block -> block.block().toPaginatorBlock()).toList();
    }

    private static Ss leftOf(PresentBlock block, Ss centeredWidth, Input input) {
        return block.block().centering().left(input.lineWidth(), centeredWidth);
    }

    private static List<Placement<Content.Text>> placeTitle(ScoreTextBlock block, Ss top, Ss lineWidth) {
        var text = block.text();

        if (text.lines().isEmpty()) {
            return List.of();
        }

        return List.of(placeText(0, block.centering().left(lineWidth, text.width()), top, text));
    }

    private static Placement<Content.Text> placeText(int pageIndex, Ss left, Ss top, MeasuredText text) {
        return new Placement<>(pageIndex, left, top, text.width(), text.height(), new Content.Text(text));
    }

    private static List<Placement<Content.StaffLine>> placeLines(
        Input input, List<Paginator.LinePlacement> linePlacements
    ) {
        return IntStream.range(0, linePlacements.size())
            .mapToObj(i -> {
                var placement = linePlacements.get(i);
                var layout = input.lines().get(i);

                return new Placement<>(
                    placement.pageIndex(),
                    new Ss(0),
                    placement.top(),
                    input.lineWidth(),
                    layout.paintLineHeightSs(),
                    new Content.StaffLine(layout));
            })
            .toList();
    }

    private static Map<TextBlockKind, List<Placement<Content.Text>>> placeBlocks(
        List<PresentBlock> blocks,
        List<List<Paginator.Part>> partsOfEachBlock,
        Function<PresentBlock, Ss> leftOfBlock
    ) {
        var placements = new EnumMap<TextBlockKind, List<Placement<Content.Text>>>(TextBlockKind.class);

        for (var i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i);
            var left = leftOfBlock.apply(block);
            var parts = partsOfEachBlock.get(i)
                .stream()
                .map(part -> {
                    var rows = part.rows();
                    var text = block.block().text().part(rows.first(), rows.end());

                    return placeText(part.pageIndex(), left, part.top(), text);
                })
                .toList();
            placements.put(block.kind(), parts);
        }

        return placements;
    }

    /** @return whether {@link #of} gives these same pages for {@code input} */
    public boolean areOf(Input input) {
        return this.input.equals(input);
    }

    public int pageCount() {
        return pageCount;
    }

    public PageModel.Size pageSize() {
        return input.pageSize();
    }

    /** The width of the content area of every page. */
    public Ss lineWidth() {
        return input.lineWidth();
    }

    /** What the staff lines of these pages were laid out with, and must be drawn with. */
    public LyricFontMetrics lyricFontMetrics() {
        return input.lyricFontMetrics();
    }

    /** One placement, or none when the song has no title. */
    public List<Placement<Content.Text>> title() {
        return title;
    }

    /** One placement, or none when the song has no subtitle. */
    public List<Placement<Content.Text>> subtitle() {
        return subtitle;
    }

    /** One placement for each staff line, from the top. */
    public List<Placement<Content.StaffLine>> lines() {
        return lines;
    }

    /**
     * One placement for each part of a block that breaks, in page order; one for any other block; none
     * when the song has no text for the block.
     */
    public List<Placement<Content.Text>> textBlock(TextBlockKind kind) {
        return textBlocks.getOrDefault(kind, List.of());
    }

    /** All that stands on one page, in no particular order. The page number is not included. */
    public List<Placement<? extends Content>> placementsOn(int pageIndex) {
        var placements = new ArrayList<Placement<? extends Content>>();
        placements.addAll(title);
        placements.addAll(subtitle);
        placements.addAll(lines);
        textBlocks.values().forEach(placements::addAll);
        placements.removeIf(placement -> placement.pageIndex() != pageIndex);

        return placements;
    }

    public ContentFit contentFit() {
        var isAnyLineCut = input.lines().stream().anyMatch(LayoutResult::overflowsStaffWidth);
        var isAnyTitleCut = Stream.of(input.title(), input.subtitle())
            .anyMatch(block -> block.text().hasOmittedLines());

        return isAnyLineCut || isAnyTitleCut ? ContentFit.CUT : ContentFit.FITS;
    }
}
