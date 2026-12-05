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

import net.engio.mbassy.listener.Handler;

import songscribe.dom.Song;
import songscribe.font.DocumentFonts;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.SongDidChangeNotification;

/**
 * An undo engine over one song, for a test with no main window, that also keeps every song
 * change it sees, in arrival order.
 *
 * <p>It is subscribed to the message bus until {@link #close()}, so a test closes it in a
 * {@code finally} block or a try-with-resources statement.
 */
public final class SongUndo implements AutoCloseable {

    /** A replay target over one song, which takes no font change. */
    private record SongTarget(Song song) implements ReplayTarget {
        @Override
        public Song getSong() {
            return song;
        }

        @Override
        public void setFonts(DocumentFonts fonts) {
            throw new AssertionError("a replayed test batch set the document fonts");
        }
    }

    private final UndoController controller;
    private final MessageSubscription controllerSubscription;
    private final MessageSubscription subscription;
    private final List<SongDidChangeNotification> changes = new ArrayList<>();

    public SongUndo(Song song) {
        controller = new UndoController(() -> new SongTarget(song));
        controllerSubscription = new MessageSubscription(controller);
        subscription = new MessageSubscription(this);
    }

    @Handler
    void songDidChange(SongDidChangeNotification notification) {
        changes.add(notification);
    }

    /**
     * Every song change since this was made, edits and replays alike, in arrival order.
     */
    public List<SongDidChangeNotification> changes() {
        return changes;
    }

    public void undo() {
        controller.performUndo();
    }

    public void redo() {
        controller.performRedo();
    }

    @Override
    public void close() {
        subscription.dispose();
        controllerSubscription.dispose();
    }
}
