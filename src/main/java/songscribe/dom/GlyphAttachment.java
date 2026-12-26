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

package songscribe.dom;

import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * A mark that is one SMuFL glyph: a fermata or a dynamic.
 */
public abstract sealed class GlyphAttachment extends Attachment implements IntrinsicHeight
    permits FermataAttachment, DynamicAttachment {

    /**
     * The mark must be drawn with this glyph, because the space reserved for it is {@link #boxSs}.
     */
    public abstract SMuFLGlyph glyph();

    /**
     * The mark is reserved by this box, the one of {@link #glyph}.
     */
    public final BBox boxSs() {
        return SMuFLMetadata.bboxSs(glyph());
    }

    @Override
    public final double intrinsicHeightSs() {
        return boxSs().heightSs();
    }
}
