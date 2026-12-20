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
import java.util.Arrays;
import java.util.function.Function;

import songscribe.prefs.Prefs;

/**
 * One font for each {@link FontKey} of a document, each of a size that a {@link FontSize} allows.
 * Immutable.
 */
public final class DocumentFonts {

    private final Font[] fonts = new Font[FontKey.values().length];

    /**
     * @throws IllegalArgumentException when a font's size is outside the range of a {@link FontSize}
     */
    private DocumentFonts(Function<FontKey, Font> fontOf) {
        for (var key : FontKey.values()) {
            var font = fontOf.apply(key);
            // Built only for its check of the range: do not delete it as an unused value.
            new FontSize(font.getSize());
            fonts[key.ordinal()] = font;
        }
    }

    public Font getFont(FontKey key) {
        return fonts[key.ordinal()];
    }

    public Font getTitleFont() {
        return getFont(FontKey.TITLE);
    }

    public Font getSubtitleFont() {
        return getFont(FontKey.SUBTITLE);
    }

    public Font getLyricsFont() {
        return getFont(FontKey.LYRICS);
    }

    public AttributionFonts attributionFonts() {
        return new AttributionFonts(getFont(FontKey.ATTRIBUTION), getFont(FontKey.SUB_ATTRIBUTION));
    }

    public Font getAnnotationFont() {
        return getFont(FontKey.ANNOTATION);
    }

    public Font getFootnoteFont() {
        return getFont(FontKey.FOOTNOTE);
    }

    public Font getBanglaFont() {
        return getFont(FontKey.BANGLA);
    }

    /**
     * @throws IllegalArgumentException when the size of {@code font} is outside the range of a
     *     {@link FontSize}
     */
    public DocumentFonts withFont(FontKey key, Font font) {
        return new DocumentFonts(role -> role == key ? font : getFont(role));
    }

    public DocumentFonts withFont(FontKey key, String psName, FontSize size) {
        return withFont(key, InstalledFonts.createFont(psName, size.points()));
    }

    /**
     * The defaults are built in, and no preference overrides them.
     */
    public static DocumentFonts defaultFonts() {
        return new DocumentFonts(key -> InstalledFonts.createFont(
            Prefs.getDefaultString(key.defaultNameKey()),
            new FontSize(Prefs.getDefaultInt(key.defaultSizeKey())).points()));
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof DocumentFonts other && Arrays.equals(fonts, other.fonts);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(fonts);
    }
}
