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
package songscribe.io.musicxml;

import org.audiveris.proxymusic.LeftCenterRight;
import org.jspecify.annotations.Nullable;

import songscribe.font.FontKey;

/**
 * The {@code <credit-type>} values that SongScribe defines, each with the font and the style its
 * words use.
 */
enum CreditType implements XmlToken {
    TITLE("title", FontKey.TITLE, Style.CENTERED),
    SUBTITLE("subtitle", FontKey.SUBTITLE, Style.PLAIN),
    COMPOSER("composer", FontKey.ATTRIBUTION, Style.ATTRIBUTION),
    LYRICIST("lyricist", FontKey.ATTRIBUTION, Style.ATTRIBUTION),
    ARRANGER("arranger", FontKey.ATTRIBUTION, Style.ATTRIBUTION),
    COMPOSITION_DATE("composition date", FontKey.ATTRIBUTION, Style.ATTRIBUTION),
    LYRICS_DATE("lyrics date", FontKey.ATTRIBUTION, Style.ATTRIBUTION),
    RIGHTS("rights", FontKey.ATTRIBUTION, Style.ATTRIBUTION),
    PLACE("place", FontKey.ATTRIBUTION, Style.ATTRIBUTION),
    UNDERLYRICS("underlyrics", FontKey.BLOCK_TEXT, Style.PLAIN),
    BANGLA_LYRICS("bangla-lyrics", FontKey.BANGLA, Style.BANGLA),
    TRANSLATION("translation", FontKey.BLOCK_TEXT, Style.PLAIN),
    FOOTNOTES("footnotes", FontKey.FOOTNOTE, Style.PLAIN);

    /**
     * The presentation of the words of a credit.
     *
     * @param justify the {@code justify} of the words, or {@code null} to leave it out
     * @param xmlLang the {@code xml:lang} of the words, or {@code null} to leave it out
     * @param shift   whether the words take the vertical offset the song stores for its attribution
     *                block
     */
    record Style(@Nullable LeftCenterRight justify, @Nullable String xmlLang, Shift shift) {

        enum Shift {
            NONE,
            ATTRIBUTION
        }

        // The Bangla ISO 639-1 code.
        private static final String LANGUAGE_BANGLA = "bn";

        static final Style PLAIN = new Style(null, null, Shift.NONE);
        static final Style CENTERED = new Style(LeftCenterRight.CENTER, null, Shift.NONE);
        static final Style ATTRIBUTION = new Style(null, null, Shift.ATTRIBUTION);
        static final Style BANGLA = new Style(null, LANGUAGE_BANGLA, Shift.NONE);

        boolean takesAttributionOffset() {
            return shift == Shift.ATTRIBUTION;
        }
    }

    private final String token;

    final FontKey fontKey;

    final Style style;

    CreditType(String token, FontKey fontKey, Style style) {
        this.token = token;
        this.fontKey = fontKey;
        this.style = style;
    }

    @Override
    public String token() {
        return token;
    }
}
