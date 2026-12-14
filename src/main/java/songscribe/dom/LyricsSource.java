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
    LYRICIST(" by ", Strings.DIALOG_SONG_SETTINGS_SOURCE_LYRICIST),
    TEXT(" from ", Strings.DIALOG_SONG_SETTINGS_SOURCE_TEXT),
    OTHER(": ", Strings.DIALOG_SONG_SETTINGS_SOURCE_OTHER);

    private final String connector;
    private final String labelKey;

    LyricsSource(String connector, String labelKey) {
        this.connector = connector;
        this.labelKey = labelKey;
    }

    public String getConnector() {
        return connector;
    }

    @Override
    public String toString() {
        return Strings.get(labelKey);
    }
}
