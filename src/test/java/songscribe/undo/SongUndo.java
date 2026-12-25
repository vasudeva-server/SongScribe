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

package songscribe.undo;

import java.util.ArrayList;
import java.util.List;

import com.google.errorprone.annotations.MustBeClosed;
import net.engio.mbassy.listener.Handler;

import songscribe.dom.ChangeReport;
import songscribe.dom.Song;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.SongWasEditedNotification;

/**
 * The undo history of a song that no window shows, with the edits that song delivers, in
 * arrival order. An edit of another song on the bus is not collected.
 *
 * <p>It is subscribed to the message bus until {@link #close()}, so a test closes it in a
 * {@code finally} block or a try-with-resources statement.
 */
public final class SongUndo implements AutoCloseable {

    private final Song song;
    private final UndoHistory history;
    private final MessageSubscription subscription;
    private final List<SongWasEditedNotification> edits = new ArrayList<>();

    @MustBeClosed
    public SongUndo(Song song) {
        this(song, ChangeReport.EMPTY);
    }

    /**
     * @param loadReport what the load of the song changed
     */
    @MustBeClosed
    public SongUndo(Song song, ChangeReport loadReport) {
        this.song = song;
        history = new UndoHistory(song, loadReport);
        subscription = new MessageSubscription(this);
    }

    @Handler
    void songWasEdited(SongWasEditedNotification notification) {
        if (notification.getSong() == song) {
            edits.add(notification);
        }
    }

    public List<SongWasEditedNotification> edits() {
        return edits;
    }

    public UndoHistory history() {
        return history;
    }

    @Override
    public void close() {
        subscription.dispose();
    }
}
