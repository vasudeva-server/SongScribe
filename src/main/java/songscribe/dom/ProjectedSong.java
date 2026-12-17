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

package songscribe.dom;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * The song as an edit will leave it, for a chain walk taken before the edit lands.
 */
final class ProjectedSong implements AccidentalScanView {

    private final Song song;
    private final List<ProjectedLine> projectedLines;
    private final int firstProjectedIndex;

    /**
     * @param projectedLines every line whose elements or starting key the edit changes; consecutive,
     *                       in song order, and not empty
     */
    ProjectedSong(List<ProjectedLine> projectedLines) {
        this.projectedLines = projectedLines;

        var firstLine = projectedLines.getFirst().line();
        song = firstLine.getSong();
        firstProjectedIndex = firstLine.index();
    }

    @Override
    public int lineCount() {
        return song.lineCount();
    }

    @Override
    public Line line(int lineIndex) {
        return song.getLine(lineIndex);
    }

    @Override
    public StaffElementRun run(int lineIndex) {
        var projectedLine = findProjectedLine(lineIndex);

        return projectedLine != null ? projectedLine : song.getLine(lineIndex);
    }

    /**
     * Null also for a line whose own key restates the key it will inherit, because the edit clears
     * such a key when it ends ({@link RedundantKeyRule}).
     */
    @Override
    public @Nullable Key ownKey(int lineIndex) {
        var projectedLine = findProjectedLine(lineIndex);
        var key = projectedLine != null ? projectedLine.ownKey() : song.getLine(lineIndex).getKey();

        if (key == null || lineIndex == 0) {
            return key;
        }

        return RedundantKeyRule.keptOwnKey(key, keyAtEndOf(lineIndex - 1));
    }

    @Override
    public Key startKey(int lineIndex) {
        var projectedLine = findProjectedLine(lineIndex);

        if (projectedLine != null) {
            return projectedLine.startKey();
        }

        var line = song.getLine(lineIndex);

        if (lineIndex < firstProjectedIndex) {
            return line.getRunningKey();
        }

        var ownKey = line.getKey();

        return ownKey != null ? ownKey : keyAtEndOf(lineIndex - 1);
    }

    private Key keyAtEndOf(int lineIndex) {
        return keyBefore(new Cursor(lineIndex, run(lineIndex).elementCount()));
    }

    /** Null for a line that the edit leaves as it stands. */
    private @Nullable ProjectedLine findProjectedLine(int lineIndex) {
        var index = lineIndex - firstProjectedIndex;

        return index >= 0 && index < projectedLines.size() ? projectedLines.get(index) : null;
    }
}
