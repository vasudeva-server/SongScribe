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

package songscribe.font;

/** The document-level font roles, each with its built-in font. */
public enum FontKey {
    TITLE(SourceSans3Font.PS_SEMIBOLD, 20, FontSizeRange.ANY),
    SUBTITLE(SourceSans3Font.PS_MEDIUM, 16, FontSizeRange.ANY),

    /** The syllables under the staves. */
    LYRICS(SourceSans3Font.PS_REGULAR, 12, FontSizeRange.ANY),

    /** The lyrics below the staves, except the Bangla ones, and the translation. */
    BLOCK_TEXT(SourceSans3Font.PS_REGULAR, 12, FontSizeRange.ANY),

    ATTRIBUTION(SourceSans3Font.PS_MEDIUM, 11, FontSizeRange.ANY),
    SUB_ATTRIBUTION(SourceSans3Font.PS_MEDIUM_ITALIC, 11, FontSizeRange.ANY),
    ANNOTATION(SourceSans3Font.PS_MEDIUM, 11, FontSizeRange.ANY),
    BANGLA("TiroBangla", 11, FontSizeRange.ANY),
    FOOTNOTE(SourceSans3Font.PS_MEDIUM_ITALIC, 11, FontSizeRange.ANY),
    PAGE_NUMBER(SourceSans3Font.PS_MEDIUM, 10, PageNumberSizes.RANGE);

    private static final class PageNumberSizes {

        private static final int LEAST_POINTS = 8;
        private static final int GREATEST_POINTS = 14;

        private static final FontSizeRange RANGE =
            new FontSizeRange(new FontSize(LEAST_POINTS), new FontSize(GREATEST_POINTS));
    }

    private final DocumentFont builtInFont;
    private final FontSizeRange sizes;

    FontKey(String psName, int points, FontSizeRange sizes) {
        builtInFont = new DocumentFont(psName, new FontSize(points));
        this.sizes = sizes;
    }

    /**
     * The sizes that a font of this role can have. {@link #PAGE_NUMBER} has a range of its own,
     * because the number stands in the bottom margin, beside the copyright line.
     */
    public FontSizeRange sizes() {
        return sizes;
    }

    /** A new song states this font for the role: the user has no preference that changes it. */
    public DocumentFont builtInFont() {
        return builtInFont;
    }
}
