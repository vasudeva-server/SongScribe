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
package songscribe.ui.dialog;

import java.util.List;

import songscribe.dom.Ss;
import songscribe.util.Copyable;

/**
 * Everything {@code SongSettingsDialog} shows, as values: the whole of what the dialog knows
 * about the document. Read once per opening and treated as a snapshot; the dialog is modal, so
 * nothing changes the document underneath it.
 *
 * <p>Only {@code settings} is edited. The other components are read-only: the dialog never writes
 * them back.
 *
 * @param lineWidthSs read and never written back — the width belongs to page setup
 * @param lyricWords the words of the lyrics in song order, empty when the song has no lyrics
 */
public record SongSettingsInput(
    SongSettings settings,
    Ss lineWidthSs,
    List<String> lyricWords,
    boolean hasTranslation
) implements Copyable<SongSettingsInput> {

    public SongSettingsInput {
        lyricWords = List.copyOf(lyricWords);
    }

    @Override
    public SongSettingsInput copy() {
        return this;
    }
}
