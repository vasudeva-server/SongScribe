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

    /** The least space between the title and the subtitle and the top of the paint extent of the first staff line. */
    public static final double SPACE_BELOW_HEADER_SS = 1.5;

    /** The least space around the title and the subtitle to what stands under them. */
    public static final double TITLE_CLEARANCE_SS = 2.5;

    /**
     * What a song's pages are made of.
     *
     * @param lines the layout of each staff line, from the top; at least one
     * @param lyricFontMetrics what {@code lines} were laid out with
     * @param title has no lines when the song has no title
     * @param subtitle has no lines when the song has no subtitle
     * @param textBlocks no entry for a kind that the song has no text for
     * @param geometry must have the line width that {@code lines} were laid out at
     */
    public record Input(
        List<LayoutResult> lines,
        LyricFontMetrics lyricFontMetrics,
        MeasuredText title,
        MeasuredText subtitle,
        Map<TextBlockKind, ScoreTextBlock> textBlocks,
        PageGeometry geometry,
        PageNumbering pageNumbering
    ) {

        public Input {
            lines = List.copyOf(lines);
            textBlocks = Map.copyOf(textBlocks);
        }

        /** The blocks that follow the staves, from the top. */
        private List<PresentBlock> flowBlocks() {
            var blocks = new ArrayList<PresentBlock>();

            for (var kind : TextBlockKind.values()) {
                var block = textBlocks.get(kind);

                if (block != null && kind != TextBlockKind.PINNED_TO_LAST_PAGE) {
                    blocks.add(new PresentBlock(kind, block));
                }
            }

            return blocks;
        }
    }

    private record PresentBlock(TextBlockKind kind, ScoreTextBlock block) {

        private MeasuredText text() {
            return block.text();
        }
    }

    /** Where the ink of a text can be on a page of every side, from the left edge of the content area. */
    private record PrintableSpan(Ss left, Ss right) {

        private static PrintableSpan of(PageGeometry geometry) {
            var reach = geometry.reachPastContent();

            return new PrintableSpan(
                new Ss(-reach.left().value()),
                new Ss(geometry.lineWidth().value() + reach.right().value()));
        }

        /**
         * @param textLeft the left edge of the text
         * @param ink from the left edge of the text
         * @return the left edge nearest to {@code textLeft} that puts all the ink in the span, or the one
         *     that starts the ink at the left side of the span when the ink is wider than the span
         */
        private Ss movedInside(Ss textLeft, MeasuredText.InkSpan ink) {
            var leastSs = left.value() - ink.left().value();
            var greatestSs = right.value() - ink.right().value();

            return new Ss(Math.max(leastSs, Math.min(textLeft.value(), greatestSs)));
        }

        private ContentFit fitOf(MeasuredText text, Ss textLeft) {
            var ink = text.ink();
            var inkLeft = new Ss(textLeft.value() + ink.left().value());
            var inkRight = new Ss(textLeft.value() + ink.right().value());
            var isInside = inkLeft.isAtLeast(left) && right.isAtLeast(inkRight);

            return isInside ? text.contentFit() : ContentFit.CUT;
        }
    }

    /** What stands at a placement. */
    public sealed interface Content {

        record StaffLine(LayoutResult layout, ContentFit fit) implements Content {}

        /** @param fit of the whole text, also when this is one part of a text that breaks */
        record Text(MeasuredText text, ContentFit fit) implements Content {}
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

    private final List<PageFooter.Row> footerRows;

    private final List<Placement<Content.Text>> title;

    private final List<Placement<Content.Text>> subtitle;

    private final List<Placement<Content.StaffLine>> lines;

    private final Map<TextBlockKind, List<Placement<Content.Text>>> textBlocks;

    private ScorePages(Input input) {
        this.input = input;

        var titleText = input.title();
        var subtitleText = input.subtitle();
        var subtitleTop = titleText.height();
        var headerBottomSs = subtitleTop.value() + subtitleText.height().value();

        var geometry = input.geometry();
        title = placeTitle(titleText, new Ss(0), geometry);
        subtitle = placeTitle(subtitleText, subtitleTop, geometry);

        var firstLine = input.lines().getFirst();
        var firstLineTopSs = Stream.concat(title.stream(), subtitle.stream())
            .mapToDouble(placement -> leastLineTopSs(placement, firstLine))
            .reduce(headerBottomSs + SPACE_BELOW_HEADER_SS, Math::max);

        var flowBlocks = input.flowBlocks();
        var pinnedBlock = input.textBlocks().get(TextBlockKind.PINNED_TO_LAST_PAGE);
        var pagination = Paginator.paginate(new Paginator.Input(
            geometry.contentHeight(),
            new Ss(firstLineTopSs),
            StaffSpacing.of(input.lines()),
            flowBlocks.stream().map(block -> block.block().toPaginatorBlock()).toList(),
            pinnedBlock == null ? null : pinnedBlock.toPaginatorBlock()));

        footerRows = geometry.footerRows(input.pageNumbering(), pagination.pageCount());
        lines = placeLines(input, pagination.lines());

        var placements = new EnumMap<TextBlockKind, List<Placement<Content.Text>>>(TextBlockKind.class);
        placements.putAll(placeFlowBlocks(flowBlocks, pagination.flowBlocks(), geometry));

        if (pinnedBlock != null) {
            var text = pinnedBlock.text();
            var left = leftEdge(geometry, text.width(), text.ink());
            placements.put(
                TextBlockKind.PINNED_TO_LAST_PAGE, placeParts(text, left, pagination.pinnedParts(), geometry));
        }

        textBlocks = Map.copyOf(placements);
    }

    /**
     * @invariant the paint extent of the first staff line starts at least {@value #SPACE_BELOW_HEADER_SS}
     *     staff spaces below the title and the subtitle
     * @invariant the content of the first staff line starts at least {@value #TITLE_CLEARANCE_SS} staff
     *     spaces below each line of the title and the subtitle that it stands under. Content less than
     *     that distance to the side of the ink of a line counts as under it.
     * @invariant the first staff line is as high as these two distances let it be
     * @invariant the title, the subtitle and the footnotes are each centered between the margins by their
     *     width, and so is the widest of the texts that follow the staves, unless that puts ink past
     *     {@link PageGeometry#reachPastContent}
     * @invariant the ink of each text stays within {@link PageGeometry#reachPastContent}, because a printer
     *     cuts what is past the printable area. Ink that is too wide for that starts at the left end of the
     *     reach.
     * @invariant the blocks that follow the staves share one left edge, and count as one text for the clause
     *     above
     */
    public static ScorePages of(Input input) {
        return new ScorePages(input);
    }

    /** @return the highest top of the paint extent of {@code line} that keeps its content clear of the text */
    private static double leastLineTopSs(Placement<Content.Text> placement, LayoutResult line) {
        var leftSs = placement.left().value();
        var leastMidlineSs = Double.NEGATIVE_INFINITY;

        for (var row : placement.content().text().lines()) {
            var ink = row.ink();

            if (ink == null) {
                continue;
            }

            var inkFootprint = Footprint.spanning(leftSs + ink.left().value(), leftSs + ink.right().value());
            var contentYSs = line.skyline().highestYSsOver(inkFootprint.expandedBy(TITLE_CLEARANCE_SS));
            var rowBottomSs = placement.top().value() + row.bottom().value();
            leastMidlineSs = Math.max(leastMidlineSs, rowBottomSs + TITLE_CLEARANCE_SS - contentYSs);
        }

        return leastMidlineSs - line.paintAboveMidlineSs();
    }

    /** @return measured from the left margin */
    private static Ss leftEdge(PageGeometry geometry, Ss width, MeasuredText.InkSpan ink) {
        var centered = new Ss((geometry.lineWidth().value() - width.value()) / 2);

        return PrintableSpan.of(geometry).movedInside(centered, ink);
    }

    private static List<Placement<Content.Text>> placeTitle(MeasuredText text, Ss top, PageGeometry geometry) {
        if (text.lines().isEmpty()) {
            return List.of();
        }

        var left = leftEdge(geometry, text.width(), text.ink());
        var fit = PrintableSpan.of(geometry).fitOf(text, left);

        return List.of(placeText(0, new TopLeft(left, top), new Content.Text(text, fit)));
    }

    /** The top left corner of a text, from that of the content area of its page. */
    private record TopLeft(Ss left, Ss top) {}

    private static Placement<Content.Text> placeText(int pageIndex, TopLeft corner, Content.Text content) {
        var text = content.text();

        return new Placement<>(pageIndex, corner.left(), corner.top(), text.width(), text.height(), content);
    }

    private static List<Placement<Content.StaffLine>> placeLines(
        Input input, List<Paginator.LinePlacement> linePlacements
    ) {
        return IntStream.range(0, linePlacements.size())
            .mapToObj(i -> {
                var placement = linePlacements.get(i);
                var layout = input.lines().get(i);
                var widthFit = layout.overflowsStaffWidth() ? ContentFit.CUT : ContentFit.FITS;

                return new Placement<>(
                    placement.pageIndex(),
                    new Ss(0),
                    placement.top(),
                    input.geometry().lineWidth(),
                    layout.paintLineHeightSs(),
                    new Content.StaffLine(layout, widthFit.and(placement.fit())));
            })
            .toList();
    }

    /** The blocks that flow share one left edge, also when they stand on different pages. */
    private static Map<TextBlockKind, List<Placement<Content.Text>>> placeFlowBlocks(
        List<PresentBlock> blocks, List<List<Paginator.Part>> partsOfEachBlock, PageGeometry geometry
    ) {
        var placements = new EnumMap<TextBlockKind, List<Placement<Content.Text>>>(TextBlockKind.class);

        if (blocks.isEmpty()) {
            return placements;
        }

        var widest = new Ss(blocks.stream().mapToDouble(block -> block.text().width().value()).max().orElseThrow());
        var ink = blocks.stream()
            .map(block -> block.text().ink())
            .reduce(MeasuredText.InkSpan::union)
            .orElseThrow();
        var left = leftEdge(geometry, widest, ink);

        for (var i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i);
            placements.put(block.kind(), placeParts(block.text(), left, partsOfEachBlock.get(i), geometry));
        }

        return placements;
    }

    private static List<Placement<Content.Text>> placeParts(
        MeasuredText wholeText, Ss left, List<Paginator.Part> parts, PageGeometry geometry
    ) {
        var fit = parts.stream()
            .map(Paginator.Part::fit)
            .reduce(PrintableSpan.of(geometry).fitOf(wholeText, left), ContentFit::and);

        return parts.stream()
            .map(part -> {
                var content = new Content.Text(wholeText.part(part.rows()), fit);

                return placeText(part.pageIndex(), new TopLeft(left, part.top()), content);
            })
            .toList();
    }

    /** @return whether {@link #of} gives these same pages for {@code input} */
    public boolean areOf(Input input) {
        return this.input.equals(input);
    }

    public int pageCount() {
        return footerRows.size();
    }

    public PageGeometry geometry() {
        return input.geometry();
    }

    /** One row for each page, in page order. */
    public List<PageFooter.Row> footerRows() {
        return footerRows;
    }

    public PageFooter.Row footerRowOn(int pageIndex) {
        return footerRows.get(pageIndex);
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

    /** All that stands on one page, in no particular order. The footer is not included. */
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
        var lineFits = lines.stream().map(placement -> placement.content().fit());
        var textFits = Stream.concat(Stream.of(title, subtitle), textBlocks.values().stream())
            .flatMap(List::stream)
            .map(placement -> placement.content().fit());

        return Stream.concat(lineFits, textFits).reduce(ContentFit.FITS, ContentFit::and);
    }
}
