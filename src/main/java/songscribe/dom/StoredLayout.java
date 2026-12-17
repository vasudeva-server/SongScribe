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

/**
 * The layout values of a song that its file states and that no edit changes.
 *
 * @param lineWidth                 positive
 * @param attributionUserYOffsetSs positive downward, from the position that layout gives the
 *                                 attribution block
 */
public record StoredLayout(Ss lineWidth, LineRest lineRest, double attributionUserYOffsetSs) {

    /**
     * The values of a song that no file states.
     */
    public static StoredLayout ofNewSong(Ss lineWidth) {
        return new StoredLayout(lineWidth, LineRest.DEFAULT, 0);
    }
}
