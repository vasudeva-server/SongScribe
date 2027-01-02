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

import songscribe.dom.MarginLimits;

/** The document-level font roles, each with its built-in font. */
public enum FontKey {
    TITLE(SourceSans3Font.PS_SEMIBOLD, 20, Sizes.TITLE_RANGE),
    SUBTITLE(SourceSans3Font.PS_MEDIUM, 16, Sizes.SUBTITLE_RANGE),

    /** The syllables under the staves. */
    LYRICS(SourceSans3Font.PS_REGULAR, 12, Sizes.LYRICS_RANGE),

    /** The lyrics below the staves, except the Bangla ones, and the translation. */
    BLOCK_TEXT(SourceSans3Font.PS_REGULAR, 12, Sizes.TEXT_BELOW_STAVES_RANGE),

    ATTRIBUTION(SourceSans3Font.PS_MEDIUM, 11, Sizes.SMALL_TEXT_RANGE),
    SUB_ATTRIBUTION(SourceSans3Font.PS_MEDIUM_ITALIC, 11, Sizes.SMALL_TEXT_RANGE),
    ANNOTATION(SourceSans3Font.PS_MEDIUM, 11, Sizes.SMALL_TEXT_RANGE),
    BANGLA("TiroBangla", 11, Sizes.TEXT_BELOW_STAVES_RANGE),
    FOOTNOTE(SourceSans3Font.PS_MEDIUM_ITALIC, 11, Sizes.SMALL_TEXT_RANGE),
    PAGE_NUMBER(SourceSans3Font.PS_MEDIUM, 10, Sizes.PAGE_NUMBER_RANGE);

    private static final class Sizes {

        private static final int TITLE_LEAST_POINTS = 12;
        private static final int TITLE_GREATEST_POINTS = 36;

        private static final int SUBTITLE_LEAST_POINTS = 10;
        private static final int SUBTITLE_GREATEST_POINTS = 28;

        private static final int LYRICS_LEAST_POINTS = 9;
        private static final int LYRICS_GREATEST_POINTS = 16;

        private static final int TEXT_BELOW_STAVES_LEAST_POINTS = 9;
        private static final int TEXT_BELOW_STAVES_GREATEST_POINTS = 18;

        private static final int SMALL_TEXT_LEAST_POINTS = 8;
        private static final int SMALL_TEXT_GREATEST_POINTS = 16;

        private static final int PAGE_NUMBER_LEAST_POINTS = 8;
        private static final int PAGE_NUMBER_GREATEST_POINTS = 14;

        private static final FontSizeRange TITLE_RANGE = range(TITLE_LEAST_POINTS, TITLE_GREATEST_POINTS);
        private static final FontSizeRange SUBTITLE_RANGE = range(SUBTITLE_LEAST_POINTS, SUBTITLE_GREATEST_POINTS);
        private static final FontSizeRange LYRICS_RANGE = range(LYRICS_LEAST_POINTS, LYRICS_GREATEST_POINTS);
        private static final FontSizeRange TEXT_BELOW_STAVES_RANGE =
            range(TEXT_BELOW_STAVES_LEAST_POINTS, TEXT_BELOW_STAVES_GREATEST_POINTS);
        private static final FontSizeRange SMALL_TEXT_RANGE = range(SMALL_TEXT_LEAST_POINTS, SMALL_TEXT_GREATEST_POINTS);
        private static final FontSizeRange PAGE_NUMBER_RANGE = range(PAGE_NUMBER_LEAST_POINTS, PAGE_NUMBER_GREATEST_POINTS);

        private static FontSizeRange range(int leastPoints, int greatestPoints) {
            return new FontSizeRange(new FontSize(leastPoints), new FontSize(greatestPoints));
        }
    }

    private final FontSizeRange sizes;
    private final DocumentFont builtInFont;

    FontKey(String psName, int points, FontSizeRange sizes) {
        // Before the font, because the constructor of DocumentFont reads the range of its role.
        this.sizes = sizes;
        builtInFont = new DocumentFont(this, psName, new FontSize(points));
    }

    /**
     * The sizes that a font of this role can have.
     * <p>
     * The range of {@link #BLOCK_TEXT} must hold that of {@link #LYRICS}, because text blocks take the
     * font of the lyrics in a file that states none for them.
     * <p>
     * At the greatest size of {@link #PAGE_NUMBER}, a number of three digits still fits beside the
     * copyright line on a line of {@link MarginLimits#LEAST_LINE_WIDTH}.
     */
    public FontSizeRange sizes() {
        return sizes;
    }

    /**
     * A new song states this font for the role: the user has no preference that changes it. A song that
     * states no font for the role has this font also, so a change to it changes the look of such older
     * songs.
     */
    public DocumentFont builtInFont() {
        return builtInFont;
    }
}
