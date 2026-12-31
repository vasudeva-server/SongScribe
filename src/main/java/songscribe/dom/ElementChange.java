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

import java.util.Collections;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.ElementField;

/**
 * A pending change to the elements of a run, a {@link Line} or the projection of one: the run has not
 * been changed yet, and {@link #projectedElements} describes what it will look like once the change
 * lands.
 * <p>
 * A span is judged against the projection, never against the changed run, so that companion span
 * mutations can be recorded before the primary element mutation for correct undo replay.
 * <p>
 * The projection is a live view, valid only until the run's elements change. See
 * {@link ProjectedElements}.
 */
public sealed interface ElementChange {

    LyricRun<?> run();

    /**
     * The run's elements as they will be once this change is applied.
     * <p>
     * A fresh view per call, cheap to build and cheap to index — but never to be held
     * across the change that this describes.
     *
     * @return a live, unmodifiable view of the projected elements, valid until the run's
     *     elements next change
     */
    List<StaffElement> projectedElements();

    /**
     * Where the element at {@code index} stands in {@link #projectedElements}.
     * <p>
     * <b>A replacement re-points, it does not delete.</b> {@link Line#replace} points any span
     * whose anchor or end was a replaced element at that element's replacement, so for a replaced
     * element this answers the position of its replacement, and not that it is gone. Otherwise every
     * span whose endpoint is edited would be removed.
     *
     * @param index an index of {@link #run()}
     * @return {@code null} when a deletion removes the element
     */
    @Nullable Integer projectedIndexOf(int index);

    /**
     * A replaced element keeps its position. An element that the change inserts between two
     * elements of {@code range} is in the answer.
     *
     * @param range a range of {@link #run()}
     * @return the range of {@link #projectedElements} that holds what is left of {@code range}, or
     *     {@code null} when nothing is left
     */
    default @Nullable ElementRange projectedRangeOf(ElementRange range) {
        @Nullable Integer first = null;
        @Nullable Integer last = null;

        // No change moves an element past another, so what is left of the range is described by
        // its first and last position.
        for (var index = range.begin(); index <= range.end(); index++) {
            var projectedIndex = projectedIndexOf(index);

            if (projectedIndex == null) {
                continue;
            }

            if (first == null) {
                first = projectedIndex;
            }

            last = projectedIndex;
        }

        return first == null || last == null ? null : new ElementRange(first, last);
    }

    /**
     * The element that a span must end on, before this change lands, to end at {@code projectedIndex}
     * once it has landed. For a replaced element it is the one that is replaced, because the
     * replacement is on no run yet, and the change points the span at it when it lands.
     *
     * @param projectedIndex an index of {@link #projectedElements}
     */
    default StaffElement endpointAt(int projectedIndex) {
        return projectedElements().get(projectedIndex);
    }

    /**
     * @param run      the run being changed, still in its pre-insertion state
     * @param index    the position {@code inserted} will occupy, {@code 0..}{@link
     *                 LyricRun#elementCount()}
     * @param inserted the element being inserted
     */
    record Insertion(LyricRun<?> run, int index, StaffElement inserted) implements ElementChange {

        @Override
        public List<StaffElement> projectedElements() {
            return new ProjectedElements(run.elementCount() + 1, projectedIndex -> {
                if (projectedIndex == index) {
                    return inserted;
                }

                // Everything from the insertion point on has been pushed one along.
                return run.getElement(projectedIndex < index ? projectedIndex : projectedIndex - 1);
            });
        }

        @Override
        public @Nullable Integer projectedIndexOf(int elementIndex) {
            return elementIndex < index ? elementIndex : elementIndex + 1;
        }
    }

    /**
     * A set of {@code (index, newElement)} pairs at distinct indices.
     *
     * @param run         the run being changed, still in its pre-replacement state
     * @param newElements each replaced position, mapped to the element taking its place
     * @invariant {@code newElements} is non-empty, unmodifiable, and every key is an index of
     *     {@code run}
     */
    record Replacement(LyricRun<?> run, NavigableMap<Integer, StaffElement> newElements) implements ElementChange {

        public Replacement {
            if (newElements.isEmpty()) {
                throw new IllegalArgumentException("a replacement replaces at least one element");
            }

            var elementCount = run.elementCount();

            for (var index : newElements.keySet()) {
                Objects.checkIndex(index, elementCount);
            }

            newElements = Collections.unmodifiableNavigableMap(new TreeMap<>(newElements));
        }

        public static Replacement single(LyricRun<?> run, int index, StaffElement newElement) {
            var newElements = new TreeMap<Integer, StaffElement>();
            newElements.put(index, newElement);
            return new Replacement(run, newElements);
        }

        @Override
        public List<StaffElement> projectedElements() {
            return new ProjectedElements(run.elementCount(), projectedIndex -> {
                var newElement = newElements.get(projectedIndex);
                return newElement != null ? newElement : run.getElement(projectedIndex);
            });
        }

        @Override
        public StaffElement endpointAt(int projectedIndex) {
            return run.getElement(projectedIndex);
        }

        @Override
        public @Nullable Integer projectedIndexOf(int elementIndex) {
            return elementIndex;
        }
    }

    /**
     * @param run   the run being changed, still in its pre-deletion state
     * @param range the elements being removed, both ends included
     */
    record Deletion(LyricRun<?> run, ElementRange range) implements ElementChange {

        public List<StaffElement> deletedElements() {
            return IntStream.rangeClosed(range.begin(), range.end()).mapToObj(run::getElement).toList();
        }

        private int deletedCount() {
            return range.size();
        }

        @Override
        public List<StaffElement> projectedElements() {
            var deletedCount = deletedCount();
            var from = range.begin();

            return new ProjectedElements(
                run.elementCount() - deletedCount,
                projectedIndex -> run.getElement(
                    projectedIndex < from ? projectedIndex : projectedIndex + deletedCount));
        }

        @Override
        public @Nullable Integer projectedIndexOf(int elementIndex) {
            if (range.contains(elementIndex)) {
                return null;
            }

            return elementIndex < range.begin() ? elementIndex : elementIndex - deletedCount();
        }
    }

    /**
     * A span judges a modification on which fields change: a duration-affecting change
     * unbalances a tuplet the element sits in, an accidental restamp touches nothing.
     *
     * @param run    the run being changed, still in its pre-modification state
     * @param index  the position of the element being modified
     * @param fields the fields the modification rewrites
     */
    record Modification(LyricRun<?> run, int index, Set<ElementField> fields) implements ElementChange {

        @Override
        public List<StaffElement> projectedElements() {
            return new ProjectedElements(run.elementCount(), run::getElement);
        }

        @Override
        public @Nullable Integer projectedIndexOf(int elementIndex) {
            return elementIndex;
        }
    }

}
