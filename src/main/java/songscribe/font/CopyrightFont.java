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
 * The font of the copyright line, which every page carries and no document states.
 * <p>
 * Do not make this a {@link FontKey}: a save writes the font of every {@code FontKey} into the file.
 */
public final class CopyrightFont {

    private static final double POINTS = 9;

    private CopyrightFont() {}

    /** @return sized in document pixels, at a size that is not a whole number */
    public static Font font() {
        return InstalledFonts.createFont(
            SourceSans3Font.PS_MEDIUM, (float) DocumentScale.pointsToDocPx(POINTS).value());
    }
}
