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

import songscribe.smufl.SMuFLGlyph;

/**
 * A single SMuFL glyph in a decoration's typeset content.
 *
 * @param scale the share of the music font's full size at which the glyph is drawn; always a
 *     constant and never a calculated value, because the font of each distinct value is kept for
 *     the life of the app
 */
public record GlyphItem(SMuFLGlyph glyph, double scale, double xSs, double baselineOffsetSs)
    implements TypesetItem {

    @Override
    public GlyphItem translateYSs(double dySs) {
        return new GlyphItem(glyph, scale, xSs, baselineOffsetSs + dySs);
    }
}
