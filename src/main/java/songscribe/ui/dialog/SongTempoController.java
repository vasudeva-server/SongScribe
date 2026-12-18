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

import songscribe.Strings;
import songscribe.dom.OpName;
import songscribe.dom.Song;
import songscribe.dom.Tempo;
import songscribe.ui.component.MainFrame;

/**
 * Reads and writes the song's own tempo, for {@link TempoDialog}. There is no Remove, because a
 * song always has a tempo.
 */
public final class SongTempoController extends DialogController<Tempo, Tempo> {

    private final Song song;

    SongTempoController(Song song) {
        this.song = song;
    }

    public static void edit(MainFrame mainFrame, Song song) {
        new TempoDialog(mainFrame, TempoDialog.Subject.SONG, new SongTempoController(song).ops())
            .setVisible(true);
    }

    @Override
    protected Tempo read() {
        return song.getTempo();
    }

    @Override
    protected boolean dataWasModified(Tempo values) {
        return !values.equals(read());
    }

    @Override
    protected AfterCommit commit(Tempo tempo) {
        return AfterCommit.from(
            song.edit(OpName.of(Strings.ACTION_EDIT_OP_CHANGE_TEMPO), () -> song.setTempo(tempo)));
    }
}
