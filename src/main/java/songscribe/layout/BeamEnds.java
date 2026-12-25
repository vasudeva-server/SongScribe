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

import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.dom.NoteElement;
import songscribe.engraving.StemMetrics;

/** The notes at the two ends of one drawn beam. */
public record BeamEnds(NoteElement first, NoteElement last) {

    /** The ends of the primary beam. */
    static BeamEnds of(Beam beam) {
        var members = beam.members();

        return new BeamEnds(members.getFirst().note(), members.getLast().note());
    }

    /**
     * From the left edge of the first note's stem to the right edge of the last note's stem.
     *
     * @param direction the direction of the beam, which its stems are drawn in
     */
    public Footprint inkFootprint(Direction direction, LayoutResult layoutResult) {
        return inkFootprint(direction, layoutResult.lineColumns());
    }

    /**
     * From the left edge of the first note's stem to the right edge of the last note's stem.
     *
     * @param direction the direction of the beam, which its stems are drawn in
     */
    Footprint inkFootprint(Direction direction, LineColumns lineColumns) {
        var halfStemSs = StemMetrics.halfWidthSs();

        return Footprint.spanning(
            lineColumns.stemCenterXSs(first, direction) - halfStemSs,
            lineColumns.stemCenterXSs(last, direction) + halfStemSs);
    }
}
