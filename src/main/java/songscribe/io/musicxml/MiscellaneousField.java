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

import songscribe.io.TagName;

/** The {@code <miscellaneous-field name>} values that SongScribe defines. */
enum MiscellaneousField implements XmlToken {
    COMPOSITION_DATE("composition-date"),
    LYRICS_DATE("lyrics-date"),
    COMPOSITION_PLACE("composition-place"),
    LYRICS_SOURCE("lyrics-source"),
    MUSIC_SOURCE("music-source"),
    UNOFFICIAL_TRANSLATION("unofficial-translation"),
    TITLE_FONT("title-font"),
    TITLE_FONT_SIZE("title-font-size"),
    SUBTITLE_FONT("subtitle-font"),
    SUBTITLE_FONT_SIZE("subtitle-font-size"),
    LYRICS_FONT("lyrics-font"),
    LYRICS_FONT_SIZE("lyrics-font-size"),
    BLOCK_TEXT_FONT("block-text-font"),
    BLOCK_TEXT_FONT_SIZE("block-text-font-size"),
    ATTRIBUTION_FONT("attribution-font"),
    ATTRIBUTION_FONT_SIZE("attribution-font-size"),
    SUB_ATTRIBUTION_FONT("sub-attribution-font"),
    SUB_ATTRIBUTION_FONT_SIZE("sub-attribution-font-size"),
    ANNOTATION_FONT("annotation-font"),
    ANNOTATION_FONT_SIZE("annotation-font-size"),
    BANGLA_FONT("bangla-font"),
    BANGLA_FONT_SIZE("bangla-font-size"),
    FOOTNOTE_FONT("footnote-font"),
    FOOTNOTE_FONT_SIZE("footnote-font-size"),
    PAGE_NUMBER_FONT("page-number-font"),
    PAGE_NUMBER_FONT_SIZE("page-number-font-size"),
    ROW_HEIGHT_ADJUSTMENT("row-height-adjustment"),
    DEFAULT_REST_LENGTH("default-rest-length"),

    /** Whether the first page is a left-hand page. Only a file with mirrored margins states it. */
    VERSO_FIRST("verso-first");

    /** The text of a field that states a flag. A flag that is off has no field. */
    static final String TRUE = "true";

    private final String token;

    MiscellaneousField(String token) {
        this.token = token;
    }

    @Override
    public String token() {
        return token;
    }

    /** The label that names this field in a refusal. */
    TagName tagName() {
        return new TagName(token);
    }
}
