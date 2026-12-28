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

import songscribe.message.Message;

/**
 * The application came to the front or an overlay closed, and the glass pane of the main window
 * holds back no mouse input.
 *
 * <p>While the pane is up, {@code Component.getMousePosition()} returns null in the window. A
 * handler that needs the mouse position must react to this message rather than to window
 * activation.
 *
 * <p>It can arrive with no {@link ApplicationDidEnterBackgroundNotification} before it, for example
 * at launch.
 */
public class MouseInputDidBecomeAvailableNotification extends Message {

    public enum Cause {
        OVERLAY_CLOSED,
        APPLICATION_RETURNED,
        /** The window came to the front with no background state before it, as at launch. */
        RAISED_WITH_NO_BACKGROUND
    }

    private final Cause cause;

    public MouseInputDidBecomeAvailableNotification(Cause cause) {
        this.cause = cause;
    }

    public Cause getCause() {
        return cause;
    }
}
