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
import java.util.EnumMap;

import songscribe.prefs.Prefs;

/**
 * One font for each {@link FontKey} of a document. Immutable.
 */
public final class DocumentFonts {

    private final EnumMap<FontKey, Font> fonts;

    private DocumentFonts(EnumMap<FontKey, Font> fonts) {
        this.fonts = fonts;
    }

    public Font getFont(FontKey key) {
        var font = fonts.get(key);

        if (font == null) {
            throw new IllegalStateException("Font not set for role: " + key);
        }

        return font;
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

    public Font getAttributionFont() {
        return getFont(FontKey.ATTRIBUTION);
    }

    public Font getSubAttributionFont() {
        return getFont(FontKey.SUB_ATTRIBUTION);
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

    public DocumentFonts withFont(FontKey key, Font font) {
        var changed = new EnumMap<>(fonts);
        changed.put(key, font);

        return new DocumentFonts(changed);
    }

    public DocumentFonts withFont(FontKey key, String psName, int size) {
        return withFont(key, InstalledFonts.createFont(psName, size));
    }

    /**
     * The defaults are built in, and no preference overrides them.
     */
    public static DocumentFonts defaultFonts() {
        var defaults = new EnumMap<FontKey, Font>(FontKey.class);

        for (var key : FontKey.values()) {
            defaults.put(key, InstalledFonts.createFont(
                Prefs.getDefaultString(key.defaultNameKey()), Prefs.getDefaultInt(key.defaultSizeKey())));
        }

        return new DocumentFonts(defaults);
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof DocumentFonts other && fonts.equals(other.fonts);
    }

    @Override
    public int hashCode() {
        return fonts.hashCode();
    }
}
