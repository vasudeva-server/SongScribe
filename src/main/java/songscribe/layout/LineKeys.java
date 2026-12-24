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

import org.jspecify.annotations.Nullable;

import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.ProjectedLine;

/**
 * The three keys a horizontal solve reads off a line, so a solve can be run against keys the
 * document does not hold. They travel together because changing one line's key moves all three;
 * projecting one while reading the others off the unedited document would measure a line that will
 * never exist.
 */
public final class LineKeys {

    private final Key headerKey;
    private final Key keyAtEndOfLine;
    private final @Nullable Key nextRunningKey;

    private LineKeys(Key headerKey, Key keyAtEndOfLine, @Nullable Key nextRunningKey) {
        this.headerKey = headerKey;
        this.keyAtEndOfLine = keyAtEndOfLine;
        this.nextRunningKey = nextRunningKey;
    }

    public static LineKeys from(Line line) {
        return new LineKeys(line.getRunningKey(), line.keyAtEndOfLine(), line.nextLineRunningKey());
    }

    public static LineKeys from(ProjectedLine projectedLine) {
        return new LineKeys(
            projectedLine.startKey(), projectedLine.keyAtEndOfLine(), projectedLine.nextLineStartKey());
    }

    public Key headerKey() {
        return headerKey;
    }

    public Key keyAtEndOfLine() {
        return keyAtEndOfLine;
    }

    /** @return {@code null} when the line has no line after it and so warns about nothing */
    public @Nullable Key nextRunningKey() {
        return nextRunningKey;
    }
}
