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
 * What kind of change the song made on its own, as the user is told about it.
 */
public enum ChangeHeading {
    ACCIDENTALS_CONVERTED(Strings.REPORT_ACCIDENTALS_CONVERTED),
    ANNOTATIONS_REMOVED(Strings.REPORT_ANNOTATIONS_REMOVED),
    BARLINES_REMOVED(Strings.REPORT_BARLINES_REMOVED),
    BEAMS_REMOVED(Strings.REPORT_BEAMS_REMOVED),
    BEAT_CHANGES_REMOVED(Strings.REPORT_BEAT_CHANGES_REMOVED),
    BREATH_MARKS_REMOVED(Strings.REPORT_BREATH_MARKS_REMOVED),
    DATES_CHANGED(Strings.REPORT_DATES_CHANGED),
    DYNAMICS_REMOVED(Strings.REPORT_DYNAMICS_REMOVED),
    ENDINGS_REMOVED(Strings.REPORT_ENDINGS_REMOVED),
    FERMATAS_REMOVED(Strings.REPORT_FERMATAS_REMOVED),
    FINAL_BARLINES_REMOVED(Strings.REPORT_FINAL_BARLINES_REMOVED),
    FONT_SIZES_CHANGED(Strings.REPORT_FONT_SIZES_CHANGED),
    GLISSANDOS_REMOVED(Strings.REPORT_GLISSANDOS_REMOVED),
    GRACE_NOTES_REMOVED(Strings.REPORT_GRACE_NOTES_REMOVED),
    HAIRPINS_REMOVED(Strings.REPORT_HAIRPINS_REMOVED),
    HIDDEN_TEMPOS_SHOWN(Strings.REPORT_HIDDEN_TEMPOS_SHOWN),
    LEADING_BARS_REMOVED(Strings.REPORT_LEADING_BARS_REMOVED),
    LYRIC_CHAINS_ENDED(Strings.REPORT_LYRIC_CHAINS_ENDED),
    LYRICS_REMOVED(Strings.REPORT_LYRICS_REMOVED),
    MELISMAS_ENDED(Strings.REPORT_MELISMAS_ENDED),
    MELISMAS_SHORTENED(Strings.REPORT_MELISMAS_SHORTENED),
    NOTE_POSITIONS_CHANGED(Strings.REPORT_NOTE_POSITIONS_CHANGED),
    PAGE_MARGINS_CHANGED(Strings.REPORT_PAGE_MARGINS_CHANGED),
    SONG_NUMBER_REMOVED(Strings.REPORT_SONG_NUMBER_REMOVED),
    SONG_TITLE_ADDED(Strings.REPORT_SONG_TITLE_ADDED),
    TEMPO_CHANGES_REMOVED(Strings.REPORT_TEMPO_CHANGES_REMOVED),
    TIES_REMOVED(Strings.REPORT_TIES_REMOVED),
    TRILLS_REMOVED(Strings.REPORT_TRILLS_REMOVED),
    TUPLETS_REMOVED(Strings.REPORT_TUPLETS_REMOVED),
    TUPLETS_UPDATED(Strings.REPORT_TUPLETS_UPDATED),
    WORDS_ENDED(Strings.REPORT_WORDS_ENDED);

    private final Strings.PlainKey key;

    ChangeHeading(Strings.PlainKey key) {
        this.key = key;
    }

    /**
     * The text is plain, not markup.
     */
    public String text() {
        return key.get();
    }
}
