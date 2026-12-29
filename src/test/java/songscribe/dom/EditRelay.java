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

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.MutationBatch;

/**
 * The {@link EditListener} that a test song is opened with, for a test that starts to listen after
 * the song is built. It hands each outcome to the listeners attached at that time, in the order
 * they were attached. An edit that no listener is attached for reaches nothing: no notification is
 * posted for it.
 */
public final class EditRelay implements EditListener {

    private static final Map<Song, EditRelay> RELAYS = Collections.synchronizedMap(new WeakHashMap<>());

    private static final Map<SongLoad.LoadedSong, Song> OPENED = Collections.synchronizedMap(new WeakHashMap<>());

    private final List<EditListener> listeners = new CopyOnWriteArrayList<>();

    private EditRelay() {
    }

    /** A blank song, open for editing. */
    public static Song blankSong(LineWidth lineWidth) {
        var relay = new EditRelay();
        var song = new Song(lineWidth, relay);
        RELAYS.put(song, relay);

        return song;
    }

    /** Opens the song of {@code loaded} on the first call, and answers that song on every call. */
    public static Song open(SongLoad.LoadedSong loaded) {
        return OPENED.computeIfAbsent(loaded, unopened -> {
            var relay = new EditRelay();
            var song = unopened.openForEditing(relay);
            RELAYS.put(song, relay);

            return song;
        });
    }

    /** Opens a song that is in a load. */
    static Song open(Song song) {
        var relay = new EditRelay();
        song.openForEditing(relay);
        RELAYS.put(song, relay);

        return song;
    }

    /**
     * @throws IllegalArgumentException when this class did not open {@code song}
     */
    public static EditRelay of(Song song) {
        var relay = RELAYS.get(song);

        if (relay == null) {
            throw new IllegalArgumentException("the song was not opened with an EditRelay");
        }

        return relay;
    }

    public void attach(EditListener listener) {
        listeners.add(listener);
    }

    public void detach(EditListener listener) {
        listeners.remove(listener);
    }

    @Override
    public void refused() {
        listeners.forEach(EditListener::refused);
    }

    @Override
    public void replayed(Song song, MutationBatch batch) {
        listeners.forEach(listener -> listener.replayed(song, batch));
    }

    @Override
    public void edited(DeliveredEdit edit, ChangeReport report, @Nullable OpName label) {
        listeners.forEach(listener -> listener.edited(edit, report, label));
    }
}
