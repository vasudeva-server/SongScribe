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

import org.jspecify.annotations.Nullable;

/**
 * One line as an edit will leave it: the line, its elements after the edit, and the key it starts
 * in. The line itself does not change.
 *
 * <p>Read before the edit commits.
 *
 * <p>The edit leaves the song's terminal, when the line holds it, as the last element.
 */
public final class ProjectedLine implements StaffElementRun {

    /**
     * @param lineIndex the index on the line whose place the element keeps; null for an element
     *                  that the edit inserts
     */
    private record Slot(StaffElement element, @Nullable Integer lineIndex) {}

    private final Line line;
    private final List<Slot> slots;
    private final Start start;

    private sealed interface Start {
        Key key();

        /**
         * The line establishes {@code key}.
         */
        record Own(Key key) implements Start {}

        /**
         * The line inherits {@code key}.
         */
        record Inherited(Key key) implements Start {}
    }

    private ProjectedLine(Line line, List<Slot> slots, Start start) {
        this.line = line;
        this.slots = List.copyOf(slots);
        this.start = start;
    }

    private ProjectedLine withSlots(List<Slot> newSlots) {
        return new ProjectedLine(line, newSlots, start);
    }

    /**
     * @param line one of its song's lines
     */
    public static ProjectedLine asItStands(Line line) {
        var elementCount = line.elementCount();
        var slots = new ArrayList<Slot>(elementCount);

        for (var i = 0; i < elementCount; i++) {
            slots.add(new Slot(line.getElement(i), i));
        }

        var runningKey = line.getRunningKey();
        Start start = line.getKey() != null ? new Start.Own(runningKey) : new Start.Inherited(runningKey);

        return new ProjectedLine(line, slots, start);
    }

    /**
     * The line with {@code key} as its own.
     */
    ProjectedLine rekeyedTo(Key key) {
        return new ProjectedLine(line, slots, new Start.Own(key));
    }

    /**
     * The line with no key of its own, after a line that ends in {@code key}.
     */
    ProjectedLine inheriting(Key key) {
        return new ProjectedLine(line, slots, new Start.Inherited(key));
    }

    /**
     * @param index in {@code 0..elementCount()}
     */
    ProjectedLine inserting(int index, List<? extends StaffElement> inserted) {
        var projected = new ArrayList<>(slots);
        projected.addAll(index, inserted.stream().map(element -> new Slot(element, null)).toList());

        return withSlots(projected);
    }

    /**
     * @param ranges indices of this projection, ascending and pairwise disjoint
     */
    ProjectedLine withoutRanges(List<ElementRange> ranges) {
        var projected = new ArrayList<>(slots);

        for (var range : ranges.reversed()) {
            projected.subList(range.begin(), range.end() + 1).clear();
        }

        return withSlots(projected);
    }

    /**
     * @param standIn takes the place of the element at {@code index}, its beam included
     */
    public ProjectedLine withStandIn(int index, StaffElement standIn) {
        var projected = new ArrayList<>(slots);
        projected.set(index, new Slot(standIn, projected.get(index).lineIndex()));

        return withSlots(projected);
    }

    /**
     * Without the {@link #restatingKeyChangeRange} of each key change that restates the key in
     * effect: an edit that leaves one removes it.
     */
    public ProjectedLine withoutRestatedKeyChanges() {
        return withoutRanges(redundantKeyChangeRanges(start.key()).stream().map(EffectiveRange::range).toList());
    }

    public Line line() {
        return line;
    }

    public Key startKey() {
        return start.key();
    }

    boolean startsInMovedKey() {
        return start.key() != line.getRunningKey();
    }

    /**
     * @return null when the line inherits the key it starts in
     */
    @Nullable Key ownKey() {
        return start instanceof Start.Own own ? own.key() : null;
    }

    /**
     * @param index an insertion index, {@code 0..elementCount()}
     */
    public Key keyBefore(int index) {
        return keyBefore(index, start.key());
    }

    public Key keyAtEndOfLine() {
        return keyBefore(elementCount());
    }

    /**
     * @return null when the element joins no beam, and for an element that the edit inserts,
     *         because the edit decides its beam only when it lands
     */
    public @Nullable Beam beamJoining(int index) {
        var lineIndex = slots.get(index).lineIndex();

        return lineIndex == null ? null : line.spanRegistry().findBeamJoining(lineIndex);
    }

    @Override
    public StaffElement getElement(int index) {
        return slots.get(index).element();
    }

    @Override
    public int elementCount() {
        return slots.size();
    }

    @Override
    public int effectiveElementCount() {
        return slots.size() - (line.elementCount() - line.effectiveElementCount());
    }

    /**
     * The song-start slot depends only on the lines before this one, and the edit changes none of
     * them.
     */
    @Override
    public boolean isSongStartAt(int index) {
        return line.isSongStartAt(index);
    }
}
