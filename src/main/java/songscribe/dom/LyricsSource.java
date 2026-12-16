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
package songscribe.dom;

import songscribe.Strings;

/**
 * Where the words of a song come from.
 *
 * <p>The names of the constants are written to MusicXML files. A new name for a constant makes each
 * saved file that holds the old name unreadable.
 */
public enum LyricsSource {
    LYRICIST(Strings.ATTRIBUTION_CREDIT_LYRICIST, Strings.DIALOG_SONG_SETTINGS_SOURCE_LYRICIST),
    TEXT(Strings.ATTRIBUTION_CREDIT_TEXT, Strings.DIALOG_SONG_SETTINGS_SOURCE_TEXT),
    OTHER(Strings.ATTRIBUTION_CREDIT_OTHER, Strings.DIALOG_SONG_SETTINGS_SOURCE_OTHER);

    private final String headingKey;
    private final String labelKey;

    LyricsSource(String headingKey, String labelKey) {
        this.headingKey = headingKey;
        this.labelKey = labelKey;
    }

    /**
     * The words that stand before the name of a person in a credit.
     *
     * @param roles what the person is credited with, such as "Words and Music"
     */
    String heading(String roles) {
        return Strings.get(headingKey, roles);
    }

    @Override
    public String toString() {
        return Strings.get(labelKey);
    }
}
