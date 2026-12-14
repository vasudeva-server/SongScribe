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

import org.jspecify.annotations.Nullable;

import songscribe.dom.ChangeReport;
import songscribe.dom.DeliveredEdit;
import songscribe.dom.Song;

/**
 * The notification that a song kept a new edit. An undo or a redo of that edit posts an
 * {@link EditWasReplayedNotification} instead.
 */
public final class SongWasEditedNotification extends SongDidChangeNotification {

    private final DeliveredEdit edit;
    private final ChangeReport report;
    private final @Nullable String opName;

    /**
     * @param opName the label that the caller of the bracket gave, or {@code null} when it gave none
     */
    public SongWasEditedNotification(Song song, DeliveredEdit edit, ChangeReport report, @Nullable String opName) {
        super(song, edit.mutations());
        this.edit = edit;
        this.report = report;
        this.opName = opName;
    }

    public DeliveredEdit getEdit() {
        return edit;
    }

    public ChangeReport getReport() {
        return report;
    }

    /** @return the label that the caller of the bracket gave, or {@code null} when it gave none */
    public @Nullable String getOpName() {
        return opName;
    }
}
