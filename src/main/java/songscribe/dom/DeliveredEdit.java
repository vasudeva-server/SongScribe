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

package songscribe.dom;

import songscribe.message.mutation.MutationBatch;

/**
 * One edit that a song kept: every change it made, and its undo and redo on that song.
 *
 * <p>That the edits of a song are undone and redone in order is the caller's obligation; nothing
 * here checks it.
 */
public final class DeliveredEdit {

    private final EditSession session;
    private final MutationBatch batch;
    private final boolean lostLineStart;

    DeliveredEdit(EditSession session, MutationBatch batch, boolean lostLineStart) {
        this.session = session;
        this.batch = batch;
        this.lostLineStart = lostLineStart;
    }

    public Song song() {
        return session.song();
    }

    public MutationBatch batch() {
        return batch;
    }

    /**
     * Whether a line of the lyric text lost its start, so that the user must mark a new one. A line
     * start that moves is not lost, and neither is one that the user stopped or the opening of the song.
     */
    public boolean lostLineStart() {
        return lostLineStart;
    }

    /**
     * Restores the song to the state it held immediately before this edit. The effect of this edit
     * is the song's most recent change that is not undone, and no modification bracket is open.
     *
     * <p>Exactly inverts {@link #redo}.
     *
     * @effects reaches {@link EditListener#replayed} of the song once, with the inverse changes
     * @throws RuntimeException if a change cannot be applied — an index it names no longer
     *                          exists, or an element it names is gone. This means the edit was
     *                          undone out of turn; the song is then part way through the edit, and
     *                          the caller is expected to treat it as an engine bug rather than a
     *                          recoverable error.
     */
    public void undo() {
        session.undo(this);
    }

    /**
     * Restores the song to the state it held immediately after this edit. The song is in the state
     * that immediately precedes the edit, and no modification bracket is open.
     *
     * <p>Exactly inverts {@link #undo}.
     *
     * @effects reaches {@link EditListener#replayed} of the song once, with the re-applied
     *     changes
     * @throws RuntimeException under the conditions given for {@link #undo}
     */
    public void redo() {
        session.redo(this);
    }
}
