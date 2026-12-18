/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.message.notification;

import songscribe.dom.Song;
import songscribe.message.mutation.MutationBatch;

/**
 * The notification that the song changed. The batch holds every change that the edit, undo or redo
 * made, and a song that did not change posts none.
 */
public abstract sealed class SongDidChangeNotification extends LintInputsDidChangeNotification
    permits SongWasEditedNotification, EditWasReplayedNotification {

    private final Song song;
    private final MutationBatch batch;

    protected SongDidChangeNotification(Song song, MutationBatch batch) {
        this.song = song;
        this.batch = batch;
    }

    public Song getSong() {
        return song;
    }

    public MutationBatch getBatch() {
        return batch;
    }

    @Override
    public String toString() {
        return super.toString() + "(mutations=" + batch + ')';
    }
}
