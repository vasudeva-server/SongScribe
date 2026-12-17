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
 * A new line that is built element by element before {@link #place} puts it at the end of the song
 * that it was built for, during a load or a suspension of mutation tracking. An append repairs
 * nothing around the element, which is correct only while the line is in no song: no lyric chain or
 * glissando can reach it yet.
 */
public final class LineDraft {

    private final Song song;

    private final Line line;

    public LineDraft(Song song) {
        this.song = song;
        line = new Line(song);
    }

    /**
     * The line that {@link #place} puts in the song: the same object before and after it.
     */
    public Line line() {
        return line;
    }

    /**
     * Must be called before {@link #place}.
     */
    public ElementInLine append(StaffElement element) {
        var index = line.elementCount();
        line.addElement(index, element);

        return ElementInLine.at(line, index);
    }

    /**
     * Must be called once, while the song is in a load or under a suspension of mutation tracking.
     * Nothing is repaired at the line break in front of the line, so in an edit a word or a
     * melisma that crosses that break would stay unrepaired.
     */
    public void place() {
        song.insertLineStructurally(song.lineCount(), line);
    }
}
