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

package songscribe.ui.edit;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElement;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;

/** The placed element that the edits at the last insertion act on. */
public final class LastInsertion {

    private static final LastInsertion INSTANCE = new LastInsertion();

    static {
        MessageSubscription.addProcessListener(INSTANCE);
    }

    @Nullable
    private Insertion pendingInsertion = null;

    @Nullable
    private Insertion lastInsertion = null;

    private LastInsertion() {}

    /**
     * @return null when the latest change of a song was neither a placement nor followed by
     *     {@link #keep}, when the edit of a placement deleted the element that it placed, before the
     *     first placement or {@code keep}, and after a change of mode or of document until the next
     *     placement or {@code keep}
     */
    @Nullable
    public static Insertion get() {
        return INSTANCE.lastInsertion;
    }

    /**
     * For an edit that was no placement. Call it after that edit has committed, because the change
     * of the song that the edit reports clears an earlier call. A placement goes through
     * {@link EditModeManager#elementWasPlaced}.
     *
     * @param insertion of an element that is in a line
     * @effects {@link #get} returns {@code insertion} until the next change of a song, of the mode
     *     or of the document
     */
    public static void keep(Insertion insertion) {
        INSTANCE.lastInsertion = insertion;
    }

    /**
     * Only call this on a path that is certain to commit: the next song change of any kind
     * promotes an unclaimed pending insertion, which would then resurface as a stale target.
     */
    static void arm(StaffElement element) {
        INSTANCE.pendingInsertion = new Insertion(element);
    }

    @Handler
    public void songDidChange(SongDidChangeNotification message) {
        var pending = pendingInsertion;
        pendingInsertion = null;

        // A rule that ran as the edit closed can have deleted the placed element.
        lastInsertion = pending != null && pending.element().getParentLine() != null ? pending : null;
    }

    @Handler
    public void modeDidChange(ModeDidChangeNotification message) {
        reset();
    }

    @Handler
    public void documentDidLoad(DocumentDidLoadNotification message) {
        reset();
    }

    private void reset() {
        pendingInsertion = null;
        lastInsertion = null;
    }
}
