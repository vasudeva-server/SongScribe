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
import java.util.stream.IntStream;

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * An edit to one line's elements that has not happened yet: the elements it removes from the
 * line, the elements it puts in their place, and the song once it lands, with the line starts and
 * the barlines that the song then settles ({@link LineStarts}).
 *
 * <p>Built before the edit and read before it commits: the removed elements and the projected
 * song are taken from the song when this is built.
 */
public final class ProjectedEdit {

    private final Line line;
    private final Change change;
    private final SettledSong settledSong;

    /**
     * @param settledSong the song with the edit made on {@code line}
     */
    private ProjectedEdit(Line line, Change change, SettledSong settledSong) {
        this.line = line;
        this.change = change;
        this.settledSong = settledSong;
    }

    /**
     * What the edit does to the elements of its line.
     *
     * @param index where the first removed element stood, and where the first inserted one lands
     */
    private record Change(int index, List<StaffElement> removed, List<StaffElement> inserted) {

        static Change of(int index, List<StaffElement> removed, List<? extends StaffElement> inserted) {
            return new Change(index, List.copyOf(removed), List.copyOf(inserted));
        }
    }

    /**
     * An edit whose line starts and their barlines are not settled, so that it can still be adjusted.
     * It gives no access to its projected song, which is not the song that the edit leaves.
     */
    public static final class Draft {

        private final Line line;
        private final Change change;
        private final ProjectedSong projectedSong;

        /**
         * @param projectedSong the song with the edit made on {@code line}, and not settled
         */
        private Draft(Line line, Change change, ProjectedSong projectedSong) {
            this.line = line;
            this.change = change;
            this.projectedSong = projectedSong;
        }

        /**
         * @param key the key the edit gives the line as its own when it lands
         * @return this edit, with its line starting in {@code key}
         */
        public Draft movingLineKeyTo(Key key) {
            return adjusted(projectedLine -> projectedLine.rekeyTo(key));
        }

        /**
         * This edit when it also removes the {@link StaffElementRun#restatingKeyChangeRange} of each key
         * change on its line that then restates the key in effect.
         */
        public Draft withoutRestatedKeyChanges() {
            return adjusted(projectedLine ->
                projectedLine.deleteRanges(projectedLine.redundantKeyChangeRanges(projectedLine.startKey())));
        }

        private Draft adjusted(Consumer<ProjectedLine> adjustment) {
            var adjustedSong = projectedSong.copy();
            adjustment.accept(adjustedSong.projectedLine(line));

            return new Draft(line, change, adjustedSong);
        }

        /**
         * This edit as the song is when it closes. The song must not have changed since the draft was
         * built.
         */
        public ProjectedEdit settled() {
            return new ProjectedEdit(line, change, projectedSong.settled());
        }
    }

    /**
     * @param line  one of its song's lines
     * @param index in {@code 0..line.elementCount()}
     */
    public static Draft inserting(Line line, int index, List<? extends StaffElement> inserted) {
        var projectedSong = ProjectedSong.asItStands(line.getSong());
        projectedSong.projectedLine(line).insertRun(index, inserted);

        return new Draft(line, Change.of(index, List.of(), inserted), projectedSong);
    }

    /**
     * The edit that makes a grace note on a line permanent, puts {@code host} directly behind it, and
     * pairs the two.
     *
     * @param insertion waits for its host
     */
    static Draft pairing(ProvisionalInsertion insertion, StaffElement host) {
        var line = insertion.line();
        var graceIndex = insertion.index();
        var hostIndex = graceIndex + 1;
        var projectedSong = ProjectedSong.asItStands(line.getSong());
        var projectedLine = projectedSong.projectedLine(line);

        insertion.pairOn(
            projectedLine,
            () -> projectedLine.repairNeighborsAfterUntrackedInsertion(graceIndex),
            () -> {
                projectedLine.insertRun(hostIndex, List.of(host));

                return host;
            });

        return new Draft(line, Change.of(hostIndex, List.of(), List.of(host)), projectedSong);
    }

    /**
     * An edit that puts {@code inserted} at {@code target} of a line, as a paste does.
     *
     * @param line           one of its song's lines
     * @param reconciliation what the paste does to the spans of the line and to the copied ones; made
     *                       for {@code line} and {@code target}
     */
    static Draft pasting(
        Line line,
        StaffElementRun.InsertionTarget target,
        List<? extends StaffElement> inserted,
        PasteSpanReconciliation reconciliation) {

        var insertIndex = target.insertIndex();
        var deleteRange = target.deleteRange();
        var projectedSong = ProjectedSong.asItStands(line.getSong());
        var projectedLine = projectedSong.projectedLine(line);
        List<StaffElement> removed = List.of();

        projectedLine.removeSpans(reconciliation.targetSpansToRemove());

        if (deleteRange != null) {
            removed = line.getElements(deleteRange.range());
            projectedLine.deleteRange(deleteRange);
        }

        projectedLine.insertRun(insertIndex, inserted);
        projectedLine.addSpans(reconciliation.copiedSpansToLand());

        return new Draft(line, Change.of(insertIndex, removed, inserted), projectedSong);
    }

    /**
     * An edit that puts {@code newElement} in the place of {@code taken}, as {@code projectedSong}
     * already holds it.
     *
     * @param line          one of its song's lines
     * @param taken         the replaced element and what it takes along
     * @param projectedSong not settled
     */
    static Draft substituted(
        Line line, ElementRange taken, StaffElement newElement, ProjectedSong projectedSong) {

        return new Draft(
            line, Change.of(taken.begin(), line.getElements(taken), List.of(newElement)), projectedSong);
    }

    /**
     * An edit that puts each of {@code newElements} in the place of the element at its index, so a
     * tie into that element stays when it holds to what then follows it.
     *
     * @param line        one of its song's lines
     * @param newElements not empty
     */
    public static Draft substituting(Line line, SortedMap<Integer, ? extends StaffElement> newElements) {
        var changed = new ElementRange(newElements.firstKey(), newElements.lastKey());
        var removed = line.getElements(changed);
        var inserted = new ArrayList<>(removed);
        newElements.forEach((index, element) -> inserted.set(index - changed.begin(), element));

        var projectedSong = ProjectedSong.asItStands(line.getSong());
        projectedSong.projectedLine(line).replace(newElements);

        return new Draft(line, Change.of(changed.begin(), removed, inserted), projectedSong);
    }

    /**
     * An edit that deletes {@code replaced} and then inserts {@code inserted}, so a tie into the
     * deleted elements goes, whatever is inserted. {@link #substituting} is the edit that keeps it.
     *
     * @param line one of its song's lines
     */
    public static Draft replacing(Line line, ElementRange replaced, List<? extends StaffElement> inserted) {
        var begin = replaced.begin();
        var projectedSong = ProjectedSong.asItStands(line.getSong());
        var projectedLine = projectedSong.projectedLine(line);

        projectedLine.deleteRange(replaced);
        projectedLine.insertRun(begin, inserted);

        return new Draft(line, Change.of(begin, line.getElements(replaced), inserted), projectedSong);
    }

    public Line line() {
        return line;
    }

    /**
     * Where the first inserted element stands on {@link #projectedLine}, or, when the edit inserts
     * nothing, the element that stood behind the removed ones. A barline that the song adds or removes
     * in front of the edit counts, so the edit itself is made at {@link #landingIndex}.
     */
    public int settledIndex() {
        return settledPlaceOf(change.index()).index();
    }

    /**
     * The index on the line at which the edit removes and inserts its elements.
     */
    public int landingIndex() {
        return change.index();
    }

    private Cursor settledPlaceOf(int unsettledIndex) {
        return settledSong.settledPlaceOf(new Cursor(line.index(), unsettledIndex));
    }

    public List<StaffElement> inserted() {
        return change.inserted();
    }

    public SettledSong settledSong() {
        return settledSong;
    }

    public ProjectedLine projectedLine() {
        return settledSong.projectedLine(line);
    }

    /**
     * Touches no note.
     *
     * @return the accidental state of each note whose state the edit changes, as it will be once
     * the edit lands, naming each note at most once; the notes can be on lines that this edit does not
     * hold
     */
    public List<AccidentalChain.Restamp> walk() {
        var start = settledPlaceOf(change.index());
        var removed = change.removed();
        var standing = standingInEditedRange();
        var edit = movesKey()
            ? ChainEdit.lineRekeyedAndReplaced(start, removed, standing)
            : ChainEdit.replaced(start, removed, standing);

        return settledSong.walk(edit);
    }

    /**
     * The inserted elements, and each barline that the song adds between two of them.
     */
    private List<StaffElement> standingInEditedRange() {
        var inserted = change.inserted();

        if (inserted.isEmpty()) {
            return List.of();
        }

        var lastIndex = settledPlaceOf(change.index() + inserted.size() - 1).index();

        return IntStream.rangeClosed(settledIndex(), lastIndex).mapToObj(projectedLine()::getElement).toList();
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
