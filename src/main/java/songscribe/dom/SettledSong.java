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

import java.util.ArrayList;
import java.util.List;

/**
 * The song as it is when an edit closes: a {@link ProjectedSong} with the line starts and the barlines
 * that the song then settles ({@link LineStarts}).
 *
 * <p>Read before the edit commits.
 */
public final class SettledSong implements SongPreview {

    private final ProjectedSong projectedSong;
    private final LineStarts.Settled settled;

    /**
     * @param projectedSong the song that the settlement ran on
     * @param settled       what that settlement changed
     */
    SettledSong(ProjectedSong projectedSong, LineStarts.Settled settled) {
        this.projectedSong = projectedSong;
        this.settled = settled;
    }

    @Override
    public ProjectedLine projectedLine(Line line) {
        return projectedSong.projectedLine(line);
    }

    @Override
    public List<ProjectedLine> linesWithChangedLyrics(Script script) {
        return projectedSong.linesWithChangedLyrics(script);
    }

    /**
     * @param place in the song as the edit leaves it before the settlement
     * @return where the element that stood there stands in this song
     */
    Cursor settledPlaceOf(Cursor place) {
        return settled.settledPlaceOf(place);
    }

    /**
     * The accidental states that the barlines of line starts change, for an edit that changes no
     * element itself. Touches no note.
     */
    public List<AccidentalChain.Restamp> walk() {
        return AccidentalChain.walk(projectedSong, settled.chainEdits());
    }

    /**
     * As {@link #walk()}, for an edit that also makes {@code edit}.
     *
     * @param edit in the coordinates of this song
     */
    List<AccidentalChain.Restamp> walk(ChainEdit edit) {
        var edits = new ArrayList<ChainEdit>();
        edits.add(edit);
        edits.addAll(settled.chainEdits());

        return AccidentalChain.walk(projectedSong, edits);
    }
}
