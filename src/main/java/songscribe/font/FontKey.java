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

import songscribe.prefs.SystemPrefsKey;

/** The document-level font roles. */
public enum FontKey {
    TITLE(SystemPrefsKey.TITLE_FONT, SystemPrefsKey.TITLE_FONT_SIZE),
    SUBTITLE(SystemPrefsKey.SUBTITLE_FONT, SystemPrefsKey.SUBTITLE_FONT_SIZE),
    LYRICS(SystemPrefsKey.LYRICS_FONT, SystemPrefsKey.LYRICS_FONT_SIZE),
    ATTRIBUTION(SystemPrefsKey.ATTRIBUTION_FONT, SystemPrefsKey.ATTRIBUTION_FONT_SIZE),
    SUB_ATTRIBUTION(SystemPrefsKey.SUB_ATTRIBUTION_FONT, SystemPrefsKey.SUB_ATTRIBUTION_FONT_SIZE),
    ANNOTATION(SystemPrefsKey.ANNOTATION_FONT, SystemPrefsKey.ANNOTATION_FONT_SIZE),
    BANGLA(SystemPrefsKey.BANGLA_FONT, SystemPrefsKey.BANGLA_FONT_SIZE),
    FOOTNOTE(SystemPrefsKey.FOOTNOTE_FONT, SystemPrefsKey.FOOTNOTE_FONT_SIZE);

    private final SystemPrefsKey defaultNameKey;
    private final SystemPrefsKey defaultSizeKey;

    FontKey(SystemPrefsKey defaultNameKey, SystemPrefsKey defaultSizeKey) {
        this.defaultNameKey = defaultNameKey;
        this.defaultSizeKey = defaultSizeKey;
    }

    SystemPrefsKey defaultNameKey() {
        return defaultNameKey;
    }

    SystemPrefsKey defaultSizeKey() {
        return defaultSizeKey;
    }
}
