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

import java.util.List;

import songscribe.dom.RecordedChange;
import songscribe.dom.Song;
import songscribe.dom.SongMetadata;
import songscribe.dom.Ss;
import songscribe.dom.StoredLayout;
import songscribe.font.DocumentFonts;

/**
 * The header that a MusicXML file states: what its score-header gives the song.
 *
 * <p>{@link #storedLayout} is what the load needs before it has a song, and {@link #applyTo} gives
 * the song the rest.
 *
 * @param changes what the conversion of the header changed, which {@link #applyTo} reports to the song
 */
record ScoreHeader(
    StoredLayout storedLayout,
    SongMetadata metadata,
    List<RecordedChange> changes,
    Ss rowHeightAdjustment,
    String underLyrics,
    String banglaLyrics,
    String translation,
    String footnotes,
    DocumentFonts fonts
) {

    ScoreHeader {
        changes = List.copyOf(changes);
    }

    /**
     * @param song the song that the load is building, so that {@link Song#report} joins the load's
     *     change report
     */
    void applyTo(Song song) {
        for (var change : changes) {
            song.report(change);
        }

        song.setMetadata(metadata);
        song.setRowHeightAdjustmentSs(rowHeightAdjustment);
        song.setUnderLyrics(underLyrics);
        song.setBanglaLyrics(banglaLyrics);
        song.setTranslatedLyrics(translation);
        song.setFootnotes(footnotes);
        song.setFonts(fonts);
    }
}
