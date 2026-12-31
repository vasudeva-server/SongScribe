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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The song as an edit will leave it. The song itself does not change.
 *
 * <p>Read before the edit commits.
 */
public final class ProjectedSong implements SongPreview, AccidentalScanView {

    private final Song song;
    private final List<ProjectedLine> projectedLines = new ArrayList<>();

    /**
     * The notes that the edit unties because it deletes the element that the tie's walk reaches.
     */
    private final Set<StaffElement> untiedAnchors;

    /** Holds also each copy that this projection has in the place of an element that the edit writes. */
    private final ElementSuccessors successors;

    private ProjectedSong(Song song, Set<StaffElement> untiedAnchors, ElementSuccessors successors) {
        this.song = song;
        this.untiedAnchors = new HashSet<>(untiedAnchors);
        this.successors = successors;
    }

    public static ProjectedSong asItStands(Song song) {
        var projectedSong = new ProjectedSong(song, Set.of(), ElementSuccessors.none());

        for (var line : song.getLines()) {
            projectedSong.projectedLines.add(new ProjectedLine(projectedSong, line));
        }

        return projectedSong;
    }

    /**
     * The song as {@link LyricChain#commit} leaves it when its edit closes, and as it stands when the
     * commit refuses the edit.
     *
     * @param position the element that the edit is made on
     */
    public static SettledSong afterLyricEdit(LyricPosition<Line> position, Script script, LyricEdit edit) {
        var projectedSong = asItStands(position.run().getSong());
        projectedSong.projectedLine(position.run()).lyricChain(script).commit(position.index(), edit);

        return projectedSong.settled();
    }

    /**
     * This song as it is when the edit closes.
     */
    SettledSong settled() {
        var copy = copy();
        var settled = LineStarts.settle(copy.projectedLines, LineStarts.Before.of(song), copy.successors);

        return new SettledSong(copy, settled);
    }

    ProjectedSong copy() {
        var copy = new ProjectedSong(song, untiedAnchors, successors.copy());

        for (var projectedLine : projectedLines) {
            copy.projectedLines.add(projectedLine.copyIn(copy));
        }

        return copy;
    }

    @Override
    public ProjectedLine projectedLine(Line line) {
        return run(line.index());
    }

    @Override
    public List<ProjectedLine> linesWithChangedLyrics(Script script) {
        return projectedLines.stream().filter(projectedLine -> projectedLine.changesLyrics(script)).toList();
    }

    void replaced(StaffElement old, StaffElement successor) {
        successors.add(old, successor);
    }

    void untie(StaffElement anchor) {
        untiedAnchors.add(anchor);
    }

    boolean isUntied(StaffElement anchor) {
        return untiedAnchors.contains(anchor);
    }

    @Override
    public int lineCount() {
        return projectedLines.size();
    }

    @Override
    public Line line(int lineIndex) {
        return run(lineIndex).line();
    }

    @Override
    public ProjectedLine run(int lineIndex) {
        return projectedLines.get(lineIndex);
    }

    /**
     * Null also for a line whose own key restates the key it will inherit, because the edit clears
     * such a key when it ends ({@link RedundantKeyRule}).
     */
    @Override
    public @Nullable Key ownKey(int lineIndex) {
        var key = run(lineIndex).ownKey();

        if (key == null || lineIndex == 0) {
            return key;
        }

        return RedundantKeyRule.keptOwnKey(key, run(lineIndex - 1).keyAtEndOfLine());
    }

    @Override
    public Key startKey(int lineIndex) {
        return run(lineIndex).startKey();
    }
}
