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

package songscribe.ui.action;

import net.engio.mbassy.listener.Handler;

import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;

/**
 * An action whose check mark follows what the song holds over the selection.
 * {@link #mirroredState} is read also while nothing is selected.
 */
public abstract class SelectionMirroredUIAction extends MirroredUIAction {

    protected SelectionMirroredUIAction(
        ActionContext context, ActionPresentation presentation, AvailabilityRules rules
    ) {
        super(context, presentation, rules);
    }

    @Handler
    public final void musicSelectionDidChange(MusicSelectionDidChangeNotification message) {
        mirror();
    }

    /**
     * A span that undo or redo adds or removes leaves the selection range intact, so no
     * {@link MusicSelectionDidChangeNotification} comes, and without this handler the checked
     * state stays stale.
     */
    @Handler
    public final void songDidChange(SongDidChangeNotification message) {
        mirror();
    }
}
