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

import org.jspecify.annotations.Nullable;

import songscribe.dom.LineStarts.Toggle;

/**
 * A request to start a line of the lyric text at an element, or to stop starting one, as one edit that
 * has not happened yet.
 *
 * <p>Valid until the song next changes.
 */
public final class LineStartToggle {

    private final Line line;
    private final StaffElement element;
    private final Toggle effect;

    /** {@code null} unless the line start moves. */
    private final @Nullable StaffElement movedStart;

    private final SettledSong settledSong;

    public LineStartToggle(LyricPosition<Line> position) {
        line = position.run();
        element = position.element();

        var index = position.index();
        effect = LineStarts.toggleAt(line, index);

        var movedIndex = effect == Toggle.MOVES ? LineStarts.lineStartLeadingTo(line, index) : null;
        movedStart = movedIndex == null ? null : line.getElement(movedIndex);

        var projectedSong = ProjectedSong.asItStands(line.getSong());
        writeOn(projectedSong.projectedLine(line));
        settledSong = projectedSong.settled();
    }

    /**
     * As {@link LineStarts#toggleAt} answers it.
     */
    public Toggle effect() {
        return effect;
    }

    /** The line that the element is on. */
    public Line line() {
        return line;
    }

    /**
     * The song when the edit that calls {@link #make} closes. It is the song as it stands when the
     * request is refused.
     */
    public SettledSong settledSong() {
        return settledSong;
    }

    /**
     * Whether the line start gets a barline of its own, which the line must have room for.
     */
    public boolean addsBarline() {
        return settledSong.projectedLine(line).elementCount() > line.elementCount();
    }

    /**
     * The caller holds an open modification bracket.
     *
     * @effects when the bracket closes, the song is as {@link #settledSong} states, and one undo of the
     *     bracket restores it
     */
    public void make() {
        writeOn(line);
    }

    private void writeOn(LyricRun<?> run) {
        if (movedStart != null) {
            write(run, movedStart, LinePlace.IN_LINE);
        }

        switch (effect) {
            case STARTS, MOVES -> write(run, element, LinePlace.LINE_START);
            case STOPS -> write(run, element, LinePlace.IN_LINE);
            case REFUSED -> { }
        }
    }

    private static void write(LyricRun<?> run, StaffElement element, LinePlace place) {
        if (element instanceof DottableElement dottable) {
            run.writeLinePlace(dottable, place);
        }
    }
}
