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

import songscribe.dom.Annotation;
import songscribe.dom.DocumentScale;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;

/**
 * The measured content of one annotation. Every annotation's box is the same height, with its
 * baseline at the same offset, whatever its own ink: two annotations that stack to the same level
 * share a baseline.
 *
 * @param text     drawn at the box's left edge, its baseline offset from the box's top
 * @param widthSs  the text's advance, not its ink width; zero for empty text
 * @param heightSs the height of the ink of {@link #SHARED_BOX_REFERENCE}
 */
public record AnnotationContent(TextItem text, double widthSs, double heightSs)
    implements DecorationContent {

    /**
     * Every capital, every lowercase letter with a descender, and both parentheses. It has no
     * accented letter, because annotations do not use them.
     */
    private static final String SHARED_BOX_REFERENCE = "ABCDEFGHIJKLMNOPQRSTUVWXYZgjpqy()";

    /**
     * @param font sized in document pixels
     */
    public static AnnotationContent forAnnotation(Annotation annotation, Font font) {
        var text = annotation.text();
        var sharedBox = ReferenceInk.of(SHARED_BOX_REFERENCE, font);
        var widthSs = text.isEmpty() ? 0.0 : TextMeasurement.textWidthSs(font, text).value();

        return new AnnotationContent(
            new TextItem(text, DocumentScale.fontSizedInSs(font), 0, sharedBox.aboveBaselineSs()),
            widthSs,
            sharedBox.heightSs());
    }
}
