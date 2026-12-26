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
import java.util.Map;
import java.util.function.Function;

/**
 * The font a document states for each {@link FontKey}, and the installed font that draws it.
 * Immutable.
 * <p>
 * A role keeps the name its document states even when no installed font has that name: then
 * {@link #getFont(FontKey)} answers a substitute, and {@link #get(FontKey)} still answers the
 * stated name, which is what a save writes. Two instances are equal when they state the same
 * fonts.
 */
public final class DocumentFonts {

    private final DocumentFont[] stated = new DocumentFont[FontKey.values().length];

    private final Font[] resolved = new Font[FontKey.values().length];

    private DocumentFonts(Function<? super FontKey, DocumentFont> statedOf) {
        for (var key : FontKey.values()) {
            var documentFont = statedOf.apply(key);
            stated[key.ordinal()] = documentFont;
            resolved[key.ordinal()] = documentFont.resolve();
        }
    }

    public DocumentFont get(FontKey key) {
        return stated[key.ordinal()];
    }

    public Font getFont(FontKey key) {
        return resolved[key.ordinal()];
    }

    public AttributionFonts attributionFonts() {
        return new AttributionFonts(getFont(FontKey.ATTRIBUTION), getFont(FontKey.SUB_ATTRIBUTION));
    }

    public DocumentFonts withFont(FontKey key, DocumentFont font) {
        return new DocumentFonts(role -> role == key ? font : get(role));
    }

    public static DocumentFonts defaultFonts() {
        return new DocumentFonts(FontKey::builtInFont);
    }

    /**
     * @param fonts the stated font of each role; a role absent from it has its {@link FontKey#builtInFont()}
     */
    public static DocumentFonts stating(Map<FontKey, DocumentFont> fonts) {
        return new DocumentFonts(key -> {
            var font = fonts.get(key);
            return font != null ? font : key.builtInFont();
        });
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof DocumentFonts other && Arrays.equals(stated, other.stated);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(stated);
    }
}
