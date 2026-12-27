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
 * The application is back in the foreground, and mouse events reach the score again.
 *
 * <p>This is later than window activation, and until it, {@code Component.getMousePosition()}
 * returns null in the window. A handler that needs the mouse position must react to this message
 * rather than to window activation. It can arrive with no
 * {@link ApplicationDidEnterBackgroundNotification} before it.
 */
public class ApplicationDidBecomeActiveNotification extends Message {
}
