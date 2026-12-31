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

package songscribe.message.notification;

import songscribe.dom.ChangeReport;
import songscribe.dom.DeliveredEdit;
import songscribe.dom.Song;
import songscribe.message.mutation.MutationBatch;

/**
 * The notification that a song kept a new edit. An undo or a redo of that edit posts an
 * {@link EditWasReplayedNotification} instead.
 */
public final class SongWasEditedNotification extends SongDidChangeNotification {

    private final ChangeReport report;
    private final boolean lostLineStart;

    /**
     * @param lostLineStart as {@link DeliveredEdit#lostLineStart} answers it for the edit
     */
    public SongWasEditedNotification(Song song, MutationBatch batch, ChangeReport report, boolean lostLineStart) {
        super(song, batch);
        this.report = report;
        this.lostLineStart = lostLineStart;
    }

    public ChangeReport getReport() {
        return report;
    }

    /**
     * As {@link DeliveredEdit#lostLineStart}.
     */
    public boolean lostLineStart() {
        return lostLineStart;
    }
}
