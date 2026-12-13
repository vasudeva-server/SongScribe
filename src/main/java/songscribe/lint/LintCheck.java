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

package songscribe.lint;

import java.util.List;

import songscribe.dom.Script;
import songscribe.dom.Song;

/**
 * The algorithm of one {@link LintRule}.
 */
@FunctionalInterface
interface LintCheck {

    /**
     * @param song         the song to examine; read only
     * @param activeScript the script the score shows
     * @return every violation of the rule in {@code song}, in any order
     */
    List<Violation> check(Song song, Script activeScript);
}
