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

import org.jspecify.annotations.Nullable;

import songscribe.dom.Annotation;
import songscribe.dom.AttributionFormatter;
import songscribe.dom.AttributionLine;
import songscribe.dom.DocumentScale;
import songscribe.dom.Song;
import songscribe.error.RuntimeError;
import songscribe.font.DocumentFontsHolder;
import songscribe.font.FontKey;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;

/**
 * The measured lines of a block of text, typeset top to bottom: an annotation, or the song's
 * attribution block.
 *
 * @param lines    the typeset lines, top to bottom, positioned relative to the block's top-left
 *                 corner
 * @param widthSs  the block's width, in staff spaces
 * @param heightSs the block's height, in staff spaces
 */
public record TextBlock(List<TextItem> lines, double widthSs, double heightSs)
    implements DecorationContent {

    private static final String ANNOTATION_BOX_REFERENCE = "ABCDEFGHIJKLMNOPQRSTUVWXYZgjpqy()";

    private static final double ANNOTATION_LINE_GAP_RATIO = 0.2;

    private static final double ATTRIBUTION_LEADING_SS = 0.5;

    private static final double SUB_ATTRIBUTION_GAP_SS = 0.5;

    private static final String ATTRIBUTION_BOX_REFERENCE = "Ty";

    public TextBlock {
        lines = List.copyOf(lines);
    }

    /**
     * The lines are left-aligned, and the width is the widest line's advance. Line 1 of every
     * annotation in one font has the same baseline offset, whatever its ink, so two annotations
     * that stack to the same level share line 1's baseline.
     *
     * @param font sized in document pixels
     */
    public static TextBlock forAnnotation(Annotation annotation, Font font) {
        var sharedBox = ReferenceInk.of(ANNOTATION_BOX_REFERENCE, font);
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

        return new TextBlock(items, widthSs, stack.heightSs());
    }

    public static TextBlock forAttribution(Song song, DocumentFontsHolder fonts) {
        return forAttributionLines(
            AttributionFormatter.lines(song.getMetadata().attribution(), song.showTranslation()),
            fonts.getAttributionFont(),
            fonts.getSubAttributionFont());
    }

    /**
     * Each line's ink is centered in the block, and the width is the widest line's ink width,
     * never zero.
     *
     * @param lines              the lines to typeset, in order; never empty, no line blank, and
     *                           every credit line precedes every sub-attribution line
     * @param attributionFont    the font for {@link FontKey#ATTRIBUTION} lines, sized in document
     *                           pixels
     * @param subAttributionFont the font for {@link FontKey#SUB_ATTRIBUTION} lines, sized in
     *                           document pixels
     */
    public static TextBlock forAttributionLines(
        List<AttributionLine> lines,
        Font attributionFont,
        Font subAttributionFont) {

        var attributionBox = ReferenceInk.of(ATTRIBUTION_BOX_REFERENCE, attributionFont);
        var subAttributionBox = ReferenceInk.of(ATTRIBUTION_BOX_REFERENCE, subAttributionFont);
        var scaledAttributionFont = DocumentScale.fontSizedInSs(attributionFont);
        var scaledSubAttributionFont = DocumentScale.fontSizedInSs(subAttributionFont);
        var firstSubAttributionIndex = firstSubAttributionIndex(lines);

        var measured = new ArrayList<MeasuredLine>(lines.size());
        var widthSs = 0.0;
        var stack = new LineStack();
        var lastIndex = lines.size() - 1;

        for (var i = 0; i <= lastIndex; i++) {
            var line = lines.get(i);
            var isAttribution = line.font() == FontKey.ATTRIBUTION;
            var font = isAttribution ? attributionFont : subAttributionFont;
            var lineBox = isAttribution ? attributionBox : subAttributionBox;

            if (firstSubAttributionIndex != null && i == firstSubAttributionIndex) {
                stack.addGap(SUB_ATTRIBUTION_GAP_SS);
            }

            // The ink rather than the advance: centering measures ink so a negative left bearing
            // (the "W" in "Words") does not overhang the box.
            var inkPx = TextMeasurement.visualBounds(line.text(), font);

            if (inkPx == null) {
                throw RuntimeError.exit("attribution line has no ink: \"" + line.text() + "\"");
            }

            var inkWidthSs = DocumentScale.pxToSs(inkPx.getWidth());
            widthSs = Math.max(widthSs, inkWidthSs);
            measured.add(new MeasuredLine(
                line.text(),
                isAttribution ? scaledAttributionFont : scaledSubAttributionFont,
                inkWidthSs,
                DocumentScale.pxToSs(inkPx.getX()),
                stack.addLine(lineBox)));

            if (i < lastIndex) {
                stack.addGap(ATTRIBUTION_LEADING_SS);
            }
        }

        var items = new ArrayList<TextItem>(measured.size());

        for (var line : measured) {
            // Center the ink within the block, then shift back by its left bearing so the ink's
            // left edge — not the drawing origin — is what the centering places.
            items.add(new TextItem(
                line.text(),
                line.scaledFont(),
                (widthSs - line.inkWidthSs()) / 2.0 - line.inkXSs(),
                line.baselineOffsetSs()));
        }

        return new TextBlock(items, widthSs, stack.heightSs());
    }

    /**
     * @return the last line's baseline offset from the block's top, in staff spaces
     */
    public double lastBaselineOffsetSs() {
        return lines.getLast().baselineOffsetSs();
    }

    private record MeasuredLine(
        String text,
        Font scaledFont,
        double inkWidthSs,
        double inkXSs,
        double baselineOffsetSs) {}

    private static @Nullable Integer firstSubAttributionIndex(List<AttributionLine> lines) {
        for (var i = 0; i < lines.size(); i++) {
            if (lines.get(i).font() != FontKey.ATTRIBUTION) {
                return i;
            }
        }

        return null;
    }
}
