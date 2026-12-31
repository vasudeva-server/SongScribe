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
 * A measured text with its place relative to the rest of the score.
 *
 * @param spaceAbove separates the text from what is above it on its page
 */
public record ScoreTextBlock(MeasuredText text, Ss spaceAbove, Centering centering) {

    /** The part of the width of a text that centers in the line, which positions its left edge. */
    public enum Centering {

        WHOLE_WIDTH,

        /** A text wider than two thirds of the line starts where one of two thirds does. */
        AT_MOST_TWO_THIRDS_OF_LINE;

        private static final double MAX_CENTERED_LINE_FRACTION = 2.0 / 3.0;

        /** @return the left edge of the text, from the left edge of the line */
        public Ss left(Ss lineWidth, Ss textWidth) {
            var lineWidthSs = lineWidth.value();
            var textWidthSs = textWidth.value();
            var centeredWidthSs = switch (this) {
                case WHOLE_WIDTH -> textWidthSs;
                case AT_MOST_TWO_THIRDS_OF_LINE ->
                    Math.min(textWidthSs, lineWidthSs * MAX_CENTERED_LINE_FRACTION);
            };

            return new Ss((lineWidthSs - centeredWidthSs) / 2);
        }
    }

    /** Requires a text with at least one line. Each row is the line with the same index. */
    public Paginator.Block toPaginatorBlock() {
        var rows = text.lines()
            .stream()
            .map(line -> new Paginator.Row(line.top(), line.bottom(), line.isBlank()))
            .toList();

        return new Paginator.Block(spaceAbove, rows);
    }
}
