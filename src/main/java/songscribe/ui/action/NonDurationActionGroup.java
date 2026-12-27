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

import java.util.function.Function;
import java.util.stream.Stream;

import net.engio.mbassy.listener.Handler;

import songscribe.message.HandlerPriority;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.DurationWasSelectedNotification;

/**
 * The non-duration actions (bars and breath mark), mutually exclusive with duration actions and
 * rest mode.
 */
public class NonDurationActionGroup extends ActionGroup<ElementTypeAction> {

    NonDurationActionGroup() {
        super(members());
        MessageSubscription.addProcessListener(this);
    }

    private static ElementTypeAction[] members() {
        return Stream.of(
                Stream.of(Actions.REPEAT_ACTIONS),
                Stream.of(Actions.BARLINE_ACTIONS),
                Stream.of(Actions.BREATH_MARK_ACTION))
            .flatMap(Function.identity())
            .toArray(ElementTypeAction[]::new);
    }

    // It's important for this to happen first, so that the non-duration actions
    // are deselected before any other handlers are called.
    @Handler(priority = HandlerPriority.HIGH)
    public void durationWasSelected(DurationWasSelectedNotification message) {
        clearSelection();
    }
}
