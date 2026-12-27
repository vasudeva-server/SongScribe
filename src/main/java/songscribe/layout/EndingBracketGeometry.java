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
import java.awt.font.TextAttribute;
import java.util.Map;
import java.util.function.Function;

import songscribe.dom.BarElement;
import songscribe.dom.Ending;
import songscribe.dom.Line;
import songscribe.dom.StaffElement;
import songscribe.engraving.EngravingConstants;
import songscribe.font.LocalFonts;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Layout geometry for {@link Ending} volta brackets. {@code Ending} is a DOM type and may not
 * depend on {@code songscribe.layout}, so its geometry lives here.
 */
public final class EndingBracketGeometry {

    /** The stroke is centered on its path, so the ink reaches this far past the path on each side. */
    static final double HALF_STROKE_SS = EngravingConstants.VOLTA_BRACKET_SS / 2;

    public static final double VOLTA_TICK_HEIGHT_SS = 2.0;

    public static final double LABEL_X_INSET_SS = 0.9;

    public static final double LABEL_Y_OFFSET_SS = 0.5;

    private static final float LABEL_FONT_SCALE = 0.6f;

    private static final float MUSIC_FONT_SIZE_SS = 4.0f;

    /**
     * The space added after each character of a label, as a fraction of the font size. It is what
     * parts the number from the period: the font itself sets them against each other.
     */
    static final float LABEL_TRACKING = 0.05f;

    /** The value of {@link TextAttribute#KERNING} for no kerning, which has no constant there. */
    private static final int KERNING_OFF = 0;

    // The font kerns "1." and "2." apart by different amounts, which would add to the tracking.
    static final Font ENDING_FONT = LocalFonts.load(
            "emmentaler-16.otf", MUSIC_FONT_SIZE_SS * LABEL_FONT_SCALE)
        .deriveFont(Map.of(TextAttribute.TRACKING, LABEL_TRACKING, TextAttribute.KERNING, KERNING_OFF));

    private EndingBracketGeometry() {
    }

    /**
     * The first bracket of an ending runs from the element the ending opens on to its split, and the
     * second from the split to the ending's end.
     * <p>
     * Each X is where the bracket's path runs, from the X rules below:
     * <ul>
     *   <li>At a bar — a barline or a repeat, the split included — a bracket opens on the bar's
     *       opening anchor and closes on its closing anchor, each measured from the bar's column X
     *       ({@link songscribe.dom.BarAppearance#openingAnchorSs},
     *       {@link songscribe.dom.BarAppearance#closingAnchorSs}).</li>
     *   <li>At a note or a rest, a bracket opens {@link AccidentalGeometry#ACCIDENTAL_PADDING_SS} left
     *       of its column's left edge ({@link ElementColumn#getLeftEdgeXSs}), and closes one
     *       advance of {@link SMuFLGlyph#AUGMENTATION_DOT} right of its column's right edge
     *       ({@link ElementColumn#getRightEdgeXSs}), whether or not the element is dotted.</li>
     * </ul>
     * The second bracket closes at the ending's end bar when it has one, and past its end element
     * otherwise.
     *
     * @param line     the line containing the ending
     * @param columnFn returns the {@link ElementColumn} of an element of {@code line}
     * @invariant the first bracket is always closed; the second is closed exactly when
     *            {@link Ending#isSecondBracketClosed()}
     */
    public static BracketRange.Pair computeBracketRanges(
        Ending ending,
        Line line,
        Function<? super StaffElement, ElementColumn> columnFn
    ) {
        // The ending owns which of its elements is the split; do not search for it here. A scan
        // that includes the anchor takes an anchor that is itself a repeat for the split.
        var split = ending.getSplitElement();

        var startElement = line.getElement(ending.getOpeningElementIndex());
        var closingElement = line.getElement(ending.getClosingElementIndex());

        // The split lies strictly between anchor and end, so both brackets always exist.
        var firstBracket = firstBracketRange(startElement, split, columnFn);
        var secondBracket = secondBracketRange(ending, closingElement, split, columnFn);

        return new BracketRange.Pair(firstBracket, secondBracket);
    }

    private static BracketRange firstBracketRange(
        StaffElement startElement,
        BarElement split,
        Function<? super StaffElement, ElementColumn> columnFn
    ) {
        var startColumn = columnFn.apply(startElement);
        double x1;

        // For barlines and repeats, the bar states the anchor its opening arm hangs from.
        // For notes/rests, anchor to the element's left extent.
        if (startElement instanceof BarElement startBar) {
            x1 = startColumn.getXSs() + startBar.bar().openingAnchorSs();
        }
        else {
            x1 = startColumn.getLeftEdgeXSs() - AccidentalGeometry.ACCIDENTAL_PADDING_SS;
        }

        var x2 = columnFn.apply(split).getXSs() + split.bar().closingAnchorSs();

        return new BracketRange(x1, x2, BracketRange.Closure.CLOSED);
    }

    private static BracketRange secondBracketRange(
        Ending ending,
        StaffElement closingElement,
        BarElement split,
        Function<? super StaffElement, ElementColumn> columnFn
    ) {
        var x1 = columnFn.apply(split).getXSs() + split.bar().openingAnchorSs();
        var closingColumn = columnFn.apply(closingElement);
        double x2;

        if (closingElement instanceof BarElement closingBar) {
            x2 = closingColumn.getXSs() + closingBar.bar().closingAnchorSs();
        }
        else {
            x2 = closingColumn.getRightEdgeXSs()
                + SMuFLMetadata.advanceWidthSs(SMuFLGlyph.AUGMENTATION_DOT);
        }

        var closure = ending.isSecondBracketClosed()
            ? BracketRange.Closure.CLOSED
            : BracketRange.Closure.OPEN;

        return new BracketRange(x1, x2, closure);
    }

}
