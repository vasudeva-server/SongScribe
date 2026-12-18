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

package songscribe.font;

import java.awt.Font;

import songscribe.dom.DocumentScale;

/**
 * The vertical ink of a reference string set in one font. Texts of one role that are placed by one
 * reference share a baseline, whatever their own ink. Ink is measured rather than the font's ascent
 * and descent, because many fonts leave slack above the ascenders and below the descenders.
 *
 * @param aboveBaselineSs from the top of the reference's ink down to the baseline
 * @param heightSs        from the top of the reference's ink to its bottom
 */
public record ReferenceInk(double aboveBaselineSs, double heightSs) {

    /**
     * @param reference must not be empty
     * @param font      sized in document pixels
     */
    public static ReferenceInk from(String reference, Font font) {
        var boundsPx = TextMeasurement.requireVisualBounds(reference, font);

        return new ReferenceInk(
            DocumentScale.pxToSs(TextMeasurement.inkHeight(boundsPx)),
            DocumentScale.pxToSs(boundsPx.getHeight()));
    }

    /**
     * @return the middle of the ink, measured downward from the baseline, so it is negative for ink
     *     that is mostly above the baseline
     */
    public double centerYSs() {
        return heightSs / 2 - aboveBaselineSs;
    }
}
