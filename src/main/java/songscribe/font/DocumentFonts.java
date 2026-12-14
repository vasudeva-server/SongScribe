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
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import songscribe.prefs.Prefs;
import songscribe.prefs.SystemPrefsKey;

/**
 * Mutable holder for the eight document-level font roles.
 */
public final class DocumentFonts {

    private record FontPrefsKeys(FontKey key, SystemPrefsKey nameKey, SystemPrefsKey sizeKey) {}

    private static final FontPrefsKeys[] FONT_PREFS_KEYS = {
        new FontPrefsKeys(FontKey.TITLE,           SystemPrefsKey.TITLE_FONT,           SystemPrefsKey.TITLE_FONT_SIZE),
        new FontPrefsKeys(FontKey.SUBTITLE,        SystemPrefsKey.SUBTITLE_FONT,        SystemPrefsKey.SUBTITLE_FONT_SIZE),
        new FontPrefsKeys(FontKey.LYRICS,          SystemPrefsKey.LYRICS_FONT,          SystemPrefsKey.LYRICS_FONT_SIZE),
        new FontPrefsKeys(FontKey.ATTRIBUTION,     SystemPrefsKey.ATTRIBUTION_FONT,     SystemPrefsKey.ATTRIBUTION_FONT_SIZE),
        new FontPrefsKeys(FontKey.SUB_ATTRIBUTION, SystemPrefsKey.SUB_ATTRIBUTION_FONT, SystemPrefsKey.SUB_ATTRIBUTION_FONT_SIZE),
        new FontPrefsKeys(FontKey.ANNOTATION,      SystemPrefsKey.ANNOTATION_FONT,      SystemPrefsKey.ANNOTATION_FONT_SIZE),
        new FontPrefsKeys(FontKey.FOOTNOTE,        SystemPrefsKey.FOOTNOTE_FONT,        SystemPrefsKey.FOOTNOTE_FONT_SIZE),
        new FontPrefsKeys(FontKey.BANGLA,          SystemPrefsKey.BANGLA_FONT,          SystemPrefsKey.BANGLA_FONT_SIZE),
    };

    private final EnumMap<FontKey, Font> fonts = new EnumMap<>(FontKey.class);

    public DocumentFonts() {}

    /** Independent copy: mutations to either instance do not affect the other. */
    public DocumentFonts(DocumentFonts other) {
        fonts.putAll(other.fonts);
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

    public void setFont(FontKey key, Font font) {
        fonts.put(key, font);
    }

    public void setFont(FontKey key, String psName, int size) {
        fonts.put(key, InstalledFonts.createFont(psName, size));
    }

    /**
     * The defaults are built in, and no preference overrides them.
     */
    public static DocumentFonts defaultFonts() {
        return buildFrom(Prefs::getDefaultString, Prefs::getDefaultInt);
    }

    private static DocumentFonts buildFrom(
        Function<? super SystemPrefsKey, String> nameSource,
        ToIntFunction<? super SystemPrefsKey> sizeSource
    ) {
        var result = new DocumentFonts();

        for (var entry : FONT_PREFS_KEYS) {
            result.setFont(entry.key(), nameSource.apply(entry.nameKey()), sizeSource.applyAsInt(entry.sizeKey()));
        }

        return result;
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj ||
            obj instanceof DocumentFonts other && Objects.equals(fonts, other.fonts);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(fonts);
    }
}
