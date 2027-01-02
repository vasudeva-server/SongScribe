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

package songscribe.layout;

import songscribe.dom.Ss;

/**
 * A measured text below the staves, with its place relative to the rest of the score.
 *
 * @param text has at least one line
 * @param spaceAbove separates the text from what is above it on its page
 */
public record ScoreTextBlock(MeasuredText text, Ss spaceAbove) {

    /** Each row is the line with the same index. */
    public Paginator.Block toPaginatorBlock() {
        var rows = text.lines()
            .stream()
            .map(line -> new Paginator.Row(line.top(), line.bottom(), line.isBlank()))
            .toList();

        return new Paginator.Block(spaceAbove, rows);
    }
}
