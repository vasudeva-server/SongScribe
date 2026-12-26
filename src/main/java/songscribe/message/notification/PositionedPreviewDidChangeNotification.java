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

import songscribe.dom.StaffElement;
import songscribe.message.Message;

/** Tells which element at a place on the score there is to describe. */
public class PositionedPreviewDidChangeNotification extends Message {

    @Nullable
    private final StaffElement positionedElement;

    /** @param positionedElement null when no positioned element is described */
    public PositionedPreviewDidChangeNotification(@Nullable StaffElement positionedElement) {
        this.positionedElement = positionedElement;
    }

    /** Null when no positioned element is described. */
    @Nullable
    public StaffElement getPositionedElement() {
        return positionedElement;
    }
}
