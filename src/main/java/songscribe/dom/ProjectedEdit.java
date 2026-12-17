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

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * An edit to one line's elements that has not happened yet: the elements it removes from the
 * line, the elements it puts in their place, and the key the line starts in once it lands.
 *
 * <p>The key the line starts in is part of the edit because an edit can move it
 * ({@link #movingLineKeyTo}).
 *
 * <p>Built before the edit and read before it commits: the removed elements and the projected
 * line are taken from the line when this is built.
 */
public final class ProjectedEdit {

    private final Line line;
    private final int index;
    private final List<StaffElement> removed;
    private final List<StaffElement> inserted;
    private final ProjectedLine projectedLine;

    private ProjectedEdit(
        int index, List<StaffElement> removed, List<? extends StaffElement> inserted, ProjectedLine projectedLine) {

        line = projectedLine.line();
        this.index = index;
        this.removed = List.copyOf(removed);
        this.inserted = List.copyOf(inserted);
        this.projectedLine = projectedLine;
    }

    /**
     * @param line  one of its song's lines
     * @param index in {@code 0..line.elementCount()}
     */
    public static ProjectedEdit inserting(Line line, int index, List<? extends StaffElement> inserted) {
        return new ProjectedEdit(
            index, List.of(), inserted, ProjectedLine.asItStands(line).inserting(index, inserted));
    }

    /**
     * @param line one of its song's lines
     */
    public static ProjectedEdit replacing(Line line, ElementRange replaced, List<? extends StaffElement> inserted) {
        var begin = replaced.begin();

        return new ProjectedEdit(
            begin, line.getElements(replaced), inserted,
            ProjectedLine.asItStands(line).withoutRanges(List.of(replaced)).inserting(begin, inserted));
    }

    /**
     * @param key the key the edit gives the line as its own when it lands
     * @return this edit, with its line starting in {@code key}
     */
    public ProjectedEdit movingLineKeyTo(Key key) {
        return new ProjectedEdit(index, removed, inserted, projectedLine.rekeyedTo(key));
    }

    public Line line() {
        return line;
    }

    public int index() {
        return index;
    }

    public List<StaffElement> removed() {
        return removed;
    }

    public List<StaffElement> inserted() {
        return inserted;
    }

    public ProjectedLine projectedLine() {
        return projectedLine;
    }

    /**
     * @return null when the line is its song's last line
     */
    public @Nullable Key nextLineStartKey() {
        return line.isLast() ? null : projectedSong().startKey(line.index() + 1);
    }

    /**
     * Touches no note.
     *
     * @return the accidental state of each note whose state the edit changes, as it will be once
     * the edit lands; the notes can be on lines that this edit does not hold
     */
    public List<AccidentalChain.Restamp> walk() {
        var start = new Cursor(line.index(), index);
        var edit = movesKey()
            ? ChainEdit.lineRekeyedAndReplaced(start, removed, inserted)
            : ChainEdit.replaced(start, removed, inserted);

        return AccidentalChain.walk(projectedSong(), edit);
    }

    /**
     * The state the chain walk gives {@code note} once this edit lands, so the pitch a note
     * that adopts what is in force will sound is known before it lands. Touches no note.
     *
     * @param note one of the elements this edit inserts
     */
    AccidentalState decidedFor(NoteElement note) {
        return walk().stream()
            .filter(restamp -> restamp.note() == note)
            .<AccidentalState>map(AccidentalChain.Restamp::state)
            .findFirst()
            .orElse(note.accidentalState());
    }

    private ProjectedSong projectedSong() {
        return new ProjectedSong(List.of(projectedLine));
    }

    private boolean movesKey() {
        return !projectedLine.startKey().equals(line.getRunningKey());
    }
}
