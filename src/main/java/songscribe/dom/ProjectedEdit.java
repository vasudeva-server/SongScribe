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

import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.function.Consumer;

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * An edit to one line's elements that has not happened yet: the elements it removes from the
 * line, the elements it puts in their place, and the key the line starts in once it lands.
 *
 * <p>The key the line starts in is part of the edit because an edit can move it
 * ({@link #movingLineKeyTo}).
 *
 * <p>Built before the edit and read before it commits: the removed elements and the projected
 * song are taken from the song when this is built.
 */
public final class ProjectedEdit {

    private final Line line;
    private final int index;
    private final List<StaffElement> removed;
    private final List<StaffElement> inserted;
    private final ProjectedSong projectedSong;

    /**
     * @param projectedSong the song with the edit made on {@code line}
     */
    private ProjectedEdit(Line line, Change change, ProjectedSong projectedSong) {
        this.line = line;
        index = change.index();
        removed = change.removed();
        inserted = change.inserted();
        this.projectedSong = projectedSong;
    }

    /**
     * What the edit does to the elements of its line.
     *
     * @param index where the first removed element stood, and the first inserted one will stand
     */
    private record Change(int index, List<StaffElement> removed, List<StaffElement> inserted) {

        static Change of(int index, List<StaffElement> removed, List<? extends StaffElement> inserted) {
            return new Change(index, List.copyOf(removed), List.copyOf(inserted));
        }
    }

    /**
     * @param line  one of its song's lines
     * @param index in {@code 0..line.elementCount()}
     */
    public static ProjectedEdit inserting(Line line, int index, List<? extends StaffElement> inserted) {
        var projectedSong = ProjectedSong.asItStands(line.getSong());
        projectedSong.projectedLine(line).insertRun(index, inserted);

        return new ProjectedEdit(line, Change.of(index, List.of(), inserted), projectedSong);
    }

    /**
     * The edit that makes a grace note on a line permanent, puts {@code host} directly behind it, and
     * pairs the two.
     *
     * @param insertion waits for its host
     */
    static ProjectedEdit pairing(ProvisionalInsertion insertion, StaffElement host) {
        var line = insertion.line();
        var graceIndex = insertion.index();
        var hostIndex = graceIndex + 1;
        var projectedSong = ProjectedSong.asItStands(line.getSong());
        var projectedLine = projectedSong.projectedLine(line);

        projectedLine.repairNeighborsAfterUntrackedInsertion(graceIndex);
        projectedLine.insertRun(hostIndex, List.of(host));
        projectedLine.write(insertion.note(), new ElementWrite.SetSlide(Slide.GLISSANDO));
        projectedLine.normalizeGracePair(graceIndex);

        return new ProjectedEdit(line, Change.of(hostIndex, List.of(), List.of(host)), projectedSong);
    }

    /**
     * An edit that puts {@code newElement} in the place of {@code taken}, as {@code projectedSong}
     * already holds it.
     *
     * @param line  one of its song's lines
     * @param taken the replaced element and what it takes along
     */
    static ProjectedEdit substituted(
        Line line, ElementRange taken, StaffElement newElement, ProjectedSong projectedSong) {

        return new ProjectedEdit(
            line, Change.of(taken.begin(), line.getElements(taken), List.of(newElement)), projectedSong);
    }

    /**
     * An edit that puts each of {@code newElements} in the place of the element at its index, so a
     * tie into that element stays when it holds to what then follows it, and so does its beam.
     *
     * @param line        one of its song's lines
     * @param newElements not empty; one for the song's terminal is not projected, because the song
     *                    itself maintains the terminal
     */
    public static ProjectedEdit substituting(
        Line line, SortedMap<Integer, ? extends StaffElement> newElements) {

        var changed = new ElementRange(newElements.firstKey(), newElements.lastKey());
        var removed = line.getElements(changed);
        var inserted = new ArrayList<>(removed);
        newElements.forEach((index, element) -> inserted.set(index - changed.begin(), element));

        var projectedSong = ProjectedSong.asItStands(line.getSong());
        projectedSong.projectedLine(line).replaceInBeams(newElements.headMap(line.effectiveElementCount()));

        return new ProjectedEdit(line, Change.of(changed.begin(), removed, inserted), projectedSong);
    }

    /**
     * An edit that deletes {@code replaced} and then inserts {@code inserted}, so a tie into the
     * deleted elements goes, whatever is inserted. {@link #substituting} is the edit that keeps it.
     *
     * @param line one of its song's lines
     */
    public static ProjectedEdit replacing(Line line, ElementRange replaced, List<? extends StaffElement> inserted) {
        var begin = replaced.begin();
        var projectedSong = ProjectedSong.asItStands(line.getSong());
        var projectedLine = projectedSong.projectedLine(line);

        projectedLine.deleteRange(replaced);
        projectedLine.insertRun(begin, inserted);

        return new ProjectedEdit(line, Change.of(begin, line.getElements(replaced), inserted), projectedSong);
    }

    /**
     * @param key the key the edit gives the line as its own when it lands
     * @return this edit, with its line starting in {@code key}
     */
    public ProjectedEdit movingLineKeyTo(Key key) {
        return adjusted(projectedLine -> projectedLine.rekeyTo(key));
    }

    /**
     * This edit when it also removes the {@link StaffElementRun#restatingKeyChangeRange} of each key
     * change on its line that then restates the key in effect.
     */
    public ProjectedEdit withoutRestatedKeyChanges() {
        return adjusted(projectedLine ->
            projectedLine.deleteRanges(projectedLine.redundantKeyChangeRanges(projectedLine.startKey())));
    }

    private ProjectedEdit adjusted(Consumer<ProjectedLine> adjustment) {
        var adjustedSong = projectedSong.copy();
        adjustment.accept(adjustedSong.projectedLine(line));

        return new ProjectedEdit(line, new Change(index, removed, inserted), adjustedSong);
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

    public ProjectedSong projectedSong() {
        return projectedSong;
    }

    public ProjectedLine projectedLine() {
        return projectedSong.projectedLine(line);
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

        return AccidentalChain.walk(projectedSong, edit);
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

    private boolean movesKey() {
        return projectedLine().startsInMovedKey();
    }
}
