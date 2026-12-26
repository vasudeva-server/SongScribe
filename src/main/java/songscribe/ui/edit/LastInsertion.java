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

    // The insertion armed by the placement code, still inside the modification bracket.
    // It is promoted to lastInsertion when the bracket closes and the song change arrives.
    @Nullable
    private Insertion pendingInsertion = null;

    // The most recent song change that was a placement, or null if the most recent
    // song change was anything else.
    @Nullable
    private Insertion lastInsertion = null;

    private LastInsertion() {}

    /** Null if the most recent song change was not a placement. */
    @Nullable
    public static Insertion get() {
        return INSTANCE.lastInsertion;
    }

    /**
     * For a caller that has already watched an edit commit, so the notification that cleared
     * the slot has been delivered. Placement goes through {@link EditModeManager#elementWasPlaced}
     * instead, because it has to name its target from inside the bracket.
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
