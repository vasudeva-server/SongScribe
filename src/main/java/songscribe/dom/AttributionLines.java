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
package songscribe.dom;

import java.util.List;

/**
 * The text of an attribution block, top to bottom.
 *
 * <p>The block cannot be measured without a credit, and cannot show a blank line or a line break
 * within a line, so the caller of the constructor owes both: {@code credits} is not empty, and no
 * line of either list is blank or holds a line break.
 *
 * @param credits who the song is credited to
 * @param details when and where the song is from, below the credits; empty when the song states
 *     neither
 */
public record AttributionLines(List<String> credits, List<String> details) {

    public AttributionLines {
        credits = List.copyOf(credits);
        details = List.copyOf(details);
    }
}
