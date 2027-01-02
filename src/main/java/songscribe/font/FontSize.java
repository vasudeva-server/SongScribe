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

import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;

/**
 * The size of a font of a document.
 *
 * @param points a size on paper, from {@value #MIN} to {@value #MAX}; the constructor throws
 *     {@link IllegalArgumentException} for a size outside that range
 */
public record FontSize(int points) {

    /**
     * Do not increase this: a file that states its sizes in document pixels can state one of 6, whose
     * nearest whole size in points is 4, and a greater limit refuses that file.
     */
    public static final int MIN = 4;

    /**
     * Do not decrease this below 79: a file that states its sizes in document pixels can state one of
     * 128, whose nearest whole size in points is 79, and a smaller limit refuses that file.
     */
    public static final int MAX = 80;

    public FontSize {
        if (points < MIN || points > MAX) {
            throw new IllegalArgumentException("A font size is from " + MIN + " to " + MAX + " points, not " + points);
        }
    }

    public DocPx docPx() {
        return DocumentScale.pointsToDocPx(points);
    }
}
