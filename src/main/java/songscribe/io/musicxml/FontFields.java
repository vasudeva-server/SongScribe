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

import songscribe.font.FontKey;

/** The two {@code <miscellaneous-field>}s that store the font of one role: its PostScript name and its point size. */
final class FontFields {

    private final MiscellaneousField name;
    private final MiscellaneousField size;

    private FontFields(MiscellaneousField name, MiscellaneousField size) {
        this.name = name;
        this.size = size;
    }

    MiscellaneousField name() {
        return name;
    }

    MiscellaneousField size() {
        return size;
    }

    static FontFields from(FontKey key) {
        return switch (key) {
            case TITLE ->
                new FontFields(MiscellaneousField.TITLE_FONT, MiscellaneousField.TITLE_FONT_SIZE);
            case SUBTITLE ->
                new FontFields(MiscellaneousField.SUBTITLE_FONT, MiscellaneousField.SUBTITLE_FONT_SIZE);
            case LYRICS ->
                new FontFields(MiscellaneousField.LYRICS_FONT, MiscellaneousField.LYRICS_FONT_SIZE);
            case BLOCK_TEXT ->
                new FontFields(MiscellaneousField.BLOCK_TEXT_FONT, MiscellaneousField.BLOCK_TEXT_FONT_SIZE);
            case ATTRIBUTION ->
                new FontFields(MiscellaneousField.ATTRIBUTION_FONT, MiscellaneousField.ATTRIBUTION_FONT_SIZE);
            case SUB_ATTRIBUTION ->
                new FontFields(MiscellaneousField.SUB_ATTRIBUTION_FONT, MiscellaneousField.SUB_ATTRIBUTION_FONT_SIZE);
            case ANNOTATION ->
                new FontFields(MiscellaneousField.ANNOTATION_FONT, MiscellaneousField.ANNOTATION_FONT_SIZE);
            case BANGLA ->
                new FontFields(MiscellaneousField.BANGLA_FONT, MiscellaneousField.BANGLA_FONT_SIZE);
            case FOOTNOTE ->
                new FontFields(MiscellaneousField.FOOTNOTE_FONT, MiscellaneousField.FOOTNOTE_FONT_SIZE);
            case PAGE_NUMBER ->
                new FontFields(MiscellaneousField.PAGE_NUMBER_FONT, MiscellaneousField.PAGE_NUMBER_FONT_SIZE);
        };
    }
}
