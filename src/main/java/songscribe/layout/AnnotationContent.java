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

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

import songscribe.dom.Annotation;
import songscribe.dom.DocumentScale;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;

/**
 * The measured content of one annotation: its lines, stacked top to bottom and left-aligned in
 * the block.
 *
 * <p>Every line's box is the ink of {@link #SHARED_BOX_REFERENCE} in the annotation's font,
 * whatever the line's own ink, and consecutive boxes are separated by a gap of
 * {@value #LINE_GAP_RATIO} × the box height. So line 1 of every annotation in one font has the
 * same box and the same baseline offset: two annotations that stack to the same level share
 * line 1's baseline.
 *
 * @param lines    the typeset lines, top to bottom; each line's {@code xSs} is 0, and its
 *                 baseline offset is from the block's top
 * @param widthSs  the widest line's advance, not its ink width
 * @param heightSs {@code n × box + (n − 1) × gap} for {@code n} lines, where {@code box} is the
 *                 shared box height and {@code gap} the gap between lines
 */
public record AnnotationContent(List<TextItem> lines, double widthSs, double heightSs)
    implements DecorationContent {

    /**
     * Every capital, every lowercase letter with a descender, and both parentheses. It has no
     * accented letter, because annotations do not use them.
     */
    private static final String SHARED_BOX_REFERENCE = "ABCDEFGHIJKLMNOPQRSTUVWXYZgjpqy()";

    private static final double LINE_GAP_RATIO = 0.2;

    public AnnotationContent {
        lines = List.copyOf(lines);
    }

    /**
     * @param font sized in document pixels
     */
    public static AnnotationContent forAnnotation(Annotation annotation, Font font) {
        var sharedBox = ReferenceInk.of(SHARED_BOX_REFERENCE, font);
        var gapSs = LINE_GAP_RATIO * sharedBox.heightSs();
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

        return new AnnotationContent(items, widthSs, stack.heightSs());
    }

    /**
     * @return the last line's baseline offset from the block's top, in staff spaces
     */
    public double lastBaselineOffsetSs() {
        return lines.getLast().baselineOffsetSs();
    }
}
