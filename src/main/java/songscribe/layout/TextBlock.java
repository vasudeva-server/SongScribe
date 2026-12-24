/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.layout;

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

import songscribe.dom.Annotation;
import songscribe.dom.Attribution;
import songscribe.dom.DocumentScale;
import songscribe.dom.DocumentScale.SsFont;
import songscribe.font.AttributionFonts;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;

/**
 * The measured lines of a block of text, typeset top to bottom: an annotation, or the song's
 * attribution block.
 */
public final class TextBlock implements DecorationContent {

    private static final String ANNOTATION_BOX_REFERENCE = "ABCDEFGHIJKLMNOPQRSTUVWXYZgjpqy()";

    private static final double ANNOTATION_LINE_GAP_RATIO = 0.2;

    private static final double ATTRIBUTION_LEADING_SS = 0.5;

    private static final double SUB_ATTRIBUTION_GAP_SS = 0.5;

    private static final String ATTRIBUTION_BOX_REFERENCE = "Ty";

    private final List<TextItem> items;
    private final MarkRegions regions;

    /** Private, because nothing here can check that the regions hold the lines. */
    private TextBlock(List<TextItem> items, List<CollisionRegion> regions) {
        this.items = List.copyOf(items);
        this.regions = new MarkRegions(regions);
    }

    /**
     * @param font sized in document pixels
     * @return the annotation's lines, left-aligned, top to bottom in their order
     * @invariant {@link #widthSs} is the advance of the widest line
     * @invariant the box of a line and the gap between lines depend on the font alone, never on the
     *     text, so annotations in one font that stack to the same level share line 1's baseline
     */
    public static TextBlock forAnnotation(Annotation annotation, Font font) {
        var sharedBox = ReferenceInk.from(ANNOTATION_BOX_REFERENCE, font);
        var gapSs = ANNOTATION_LINE_GAP_RATIO * sharedBox.heightSs();
        var scaledFont = DocumentScale.fontSizedInSs(font);
        var annotationLines = annotation.lines();
        var items = new ArrayList<TextItem>(annotationLines.size());
        var stack = new LineStack();
        var widthSs = 0.0;

        for (var line : annotationLines) {
            if (!items.isEmpty()) {
                stack.addGap(gapSs);
            }

            items.add(new TextItem(line, scaledFont, 0, stack.addLine(sharedBox)));
            widthSs = Math.max(widthSs, TextMeasurement.textWidthSs(font, line).value());
        }

        return new TextBlock(
            items, List.of(new CollisionRegion(0, 0, widthSs, stack.heightSs())));
    }

    /**
     * @param fonts sized in document pixels
     * @return the credit lines, and below them the detail lines, each list top to bottom in its
     *     order
     * @invariant {@link #widthSs} is the ink width of the line with the widest ink
     * @invariant the ink of each line is centered in that width
     * @invariant each line has a region of its own, as wide as its ink, so that the space beside a
     *     short line is open to the marks below the block
     */
    public static TextBlock forAttributionLines(Attribution.Lines lines, AttributionFonts fonts) {
        var stack = new LineStack();
        var measured = new ArrayList<>(stackLines(lines.credits(), fonts.credits(), stack));
        var details = lines.details();

        if (!details.isEmpty()) {
            stack.addGap(ATTRIBUTION_LEADING_SS + SUB_ATTRIBUTION_GAP_SS);
            measured.addAll(stackLines(details, fonts.details(), stack));
        }

        var widthSs = measured.stream().mapToDouble(StackedLine::inkWidthSs).max().orElseThrow();
        var items = new ArrayList<TextItem>(measured.size());
        var regions = new ArrayList<CollisionRegion>(measured.size());

        for (var line : measured) {
            var inkLeftSs = (widthSs - line.inkWidthSs()) / 2.0;
            var baselineOffsetSs = line.baselineOffsetSs();
            var lineBox = line.lineBox();

            // The shift by the left bearing puts the ink's left edge, not the drawing origin, where
            // the centering places it.
            items.add(new TextItem(
                line.text(), line.scaledFont(), inkLeftSs - line.inkXSs(), baselineOffsetSs));
            regions.add(new CollisionRegion(
                inkLeftSs,
                baselineOffsetSs - lineBox.aboveBaselineSs(),
                line.inkWidthSs(),
                lineBox.heightSs()));
        }

        return new TextBlock(items, regions);
    }

    @Override
    public List<TextItem> items() {
        return items;
    }

    public double widthSs() {
        return regions.widthSs();
    }

    public double heightSs() {
        return regions.heightSs();
    }

    @Override
    public MarkRegions regions() {
        return regions;
    }

    public double lastBaselineOffsetSs() {
        return items.getLast().baselineOffsetSs();
    }

    /** An attribution line with its ink measured, before its X position is known. */
    private record StackedLine(
        String text,
        SsFont scaledFont,
        ReferenceInk lineBox,
        double inkWidthSs,
        double inkXSs,
        double baselineOffsetSs) {}

    private static List<StackedLine> stackLines(List<String> lines, Font font, LineStack stack) {
        var lineBox = ReferenceInk.from(ATTRIBUTION_BOX_REFERENCE, font);
        var scaledFont = DocumentScale.fontSizedInSs(font);
        var measured = new ArrayList<StackedLine>(lines.size());

        for (var line : lines) {
            if (!measured.isEmpty()) {
                stack.addGap(ATTRIBUTION_LEADING_SS);
            }

            // The ink rather than the advance: centering measures ink so a negative left bearing
            // (the "W" in "Words") does not overhang the box.
            var ink = TextMeasurement.requireVisualBounds(line, font);

            measured.add(new StackedLine(
                line,
                scaledFont,
                lineBox,
                DocumentScale.pxToSs(ink.getWidth()),
                DocumentScale.pxToSs(ink.getX()),
                stack.addLine(lineBox)));
        }

        return measured;
    }
}
