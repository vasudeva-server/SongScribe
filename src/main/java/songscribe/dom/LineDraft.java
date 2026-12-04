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

package songscribe.dom;

/**
 * A new line that is built element by element before {@link Song#addLine(LineDraft)} places it
 * in its song, during a load or a suspension of mutation tracking. An append repairs nothing
 * around the element, which is correct only while the line is in no song: no lyric chain or
 * glissando can reach it yet.
 */
public final class LineDraft {

    private final Line line;

    private boolean placed = false;

    public LineDraft(Song song) {
        line = new Line(song);
    }

    /**
     * The line's own state, such as its key, is set on it directly.
     */
    public Line line() {
        return line;
    }

    /**
     * The line is not placed yet. An element appended to a line that carries the song's terminal
     * lands in front of the terminal, so the terminal stays last.
     */
    public void append(StaffElement element) {
        if (placed) {
            throw new IllegalStateException("A placed line is edited through its operations");
        }

        line.addElement(element);
    }

    /**
     * The line is not placed yet.
     */
    Line place() {
        if (placed) {
            throw new IllegalStateException("The line is placed already");
        }

        placed = true;
        return line;
    }
}
