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

package songscribe.ui.selection;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Line;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.hit.HitTarget;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.DocumentMutation;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.MutationBatch;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;

/**
 * The one thing selected in the score, in whichever of its two shapes.
 *
 * <p>A {@code Range} is a contiguous run of elements and names none individually; a
 * {@code Target} names exactly one thing, including the staff line, and spans nothing. Neither
 * shape can express the other.
 *
 * <p>{@link HitTarget} is wrapped rather than extended: a {@code Range} is not something a click
 * resolves to, and adding it there would put an unreachable arm in every switch on the registry
 * and renderer path. A target is narrowed to {@code Selectable}, so a kind a press never selects
 * cannot be stored.
 *
 * <p>The variants are immutable, so "the selection changed" and "the field was assigned" are
 * the same event.
 */
public sealed interface Selection {

    /** A direction along a staff line. */
    enum Step {
        PREVIOUS(-1),
        NEXT(1);

        private final int indexOffset;

        Step(int indexOffset) {
            this.indexOffset = indexOffset;
        }
    }

    Line line();

    /**
     * Null for a target other than a staff line, and for a staff line with no element other than
     * the song's terminal. A selected staff line answers every such element.
     */
    @Nullable ElementRangeInLine elementRange();

    /**
     * The selection that stands after {@code batch}, or null if nothing of it survives. The batch
     * must not delete the line of the selection.
     */
    @Nullable Selection after(MutationBatch batch);

    /**
     * The one element that an arrow in the direction of {@code step} selects, as a range. An
     * element here is any element of a line but the song's terminal, and a selected staff line
     * counts as all of its elements.
     * <p>
     * From several elements, the arrow selects the element one in from the end that it moves away
     * from: {@code PREVIOUS} selects the one before the last, and {@code NEXT} the one after the
     * first.
     * <p>
     * From one element, the arrow selects its neighbor on the line. From the first element,
     * {@code PREVIOUS} selects the last element of the line above, and from the last element,
     * {@code NEXT} selects the first element of the line below. The selection stays when that line
     * does not exist or has no element: an empty line is not passed over. From the terminal,
     * {@code PREVIOUS} selects the element before it, and {@code NEXT} leaves the selection.
     *
     * @return null if no element is selected, or the selection stays where it is
     */
    default @Nullable Range stepped(Step step) {
        var elements = elementRange();

        if (elements == null) {
            return null;
        }

        var line = elements.line();
        var bounds = elements.range();

        if (bounds.size() > 1) {
            // Collapses toward the arrow, landing one step in from the trailing edge.
            var trailingEdge = (step == Step.PREVIOUS) ? bounds.end() : bounds.begin();
            return Range.single(line, trailingEdge + step.indexOffset);
        }

        var current = bounds.begin();

        // A current index past the last element before the terminal is the terminal itself.
        // Without it in the bound, a step forward from there would leave the line.
        var boundary = (step == Step.PREVIOUS)
            ? 0
            : Math.max(current, line.effectiveElementCount() - 1);

        if (current != boundary) {
            return Range.single(line, current + step.indexOffset);
        }

        var adjacentIndex = line.index() + step.indexOffset;
        var song = line.getSong();

        if (adjacentIndex < 0 || adjacentIndex >= song.lineCount()) {
            return null;
        }

        var adjacentLine = song.getLine(adjacentIndex);
        var elementCount = adjacentLine.effectiveElementCount();

        if (elementCount == 0) {
            return null;
        }

        return Range.single(adjacentLine, (step == Step.PREVIOUS) ? elementCount - 1 : 0);
    }

    /**
     * An index range on one line. The anchor is the element a plain click or drag selected
     * from; it stays there until the next plain click or drag, however Shift-extension grows the
     * range around it. The focus is the other end. Each is the index of an element of the line.
     * A range of several elements never reaches the song's terminal: an end given on the terminal
     * moves to the element before it.
     * <p>
     * {@link #after} treats {@code begin} and {@code end} with different boundary
     * predicates: an insertion at {@code begin} slides the whole range right, while a deletion
     * at {@code begin} is an interior shrink. Keep them as two functions; a single signed-delta
     * helper is off by one on every insertion at {@code begin}.
     */
    record Range(Line line, int anchor, int focus) implements Selection {

        public Range {
            if (anchor != focus) {
                var lastIndex = line.effectiveElementCount() - 1;
                anchor = Math.min(anchor, lastIndex);
                focus = Math.min(focus, lastIndex);
            }
        }

        public static Range single(Line line, int elementIndex) {
            return new Range(line, elementIndex, elementIndex);
        }

        public ElementRange range() {
            return new ElementRange(Math.min(anchor, focus), Math.max(anchor, focus));
        }

        /**
         * Wider than {@code begin..end} at both ends by design: an element paired with one the
         * range names goes wherever its partner goes (see {@link Line#effectiveRange}), so it
         * must read as selected too. Nothing that validates an edit may read the selection
         * through this query; every other query reports {@code begin..end} itself.
         */
        public boolean contains(int elementIndex) {
            return line.effectiveRange(range()).range().contains(elementIndex);
        }

        /** The single selected element, or null if the range covers more than one. */
        public @Nullable StaffElement singleElement() {
            return (anchor == focus) ? line.getElement(anchor) : null;
        }

        @Override
        public ElementRangeInLine elementRange() {
            return new ElementRangeInLine(line, range());
        }

        /**
         * The index that the focus moves to when the range is extended by {@code step}. An
         * extension never reaches the song's terminal.
         *
         * @return null if the focus is at that end of the line
         */
        public @Nullable Integer extensionTarget(Step step) {
            var target = focus + step.indexOffset;
            var onLine = (step == Step.PREVIOUS)
                ? target >= 0
                : target <= line.effectiveElementCount() - 1;

            return onLine ? target : null;
        }

        /**
         * The range follows its elements through the insertions and deletions that {@code batch}
         * makes on its line, taken in their order. The batch must not delete that line.
         * <p>
         * An element inserted between two elements of the range joins it, and one inserted before
         * or after the range does not. A deleted element leaves the range. The anchor and the focus
         * keep their elements; a deleted one moves to the nearest element of the range that
         * survives, and each stays on its own side of the other. No other change to the song moves
         * the range.
         *
         * @return null if the batch deletes every element of the range
         */
        @Override
        public @Nullable Range after(MutationBatch batch) {
            var ends = new Ends(anchor, focus);

            // Only the final indices are on the line as it now is, so the Range, which reads the
            // line, is constructed after the last mutation.
            for (var mutation : batch.mutations()) {
                ends = splicedFor(ends, mutation);

                if (ends == null) {
                    return null;
                }
            }

            return new Range(line, ends.anchor(), ends.focus());
        }

        /**
         * The switch has no default arm, so a new mutation does not compile until it is decided
         * here.
         */
        private @Nullable Ends splicedFor(Ends ends, Mutation mutation) {
            return switch (mutation) {
                //noinspection ObjectEquality
                case ElementInsertion insertion when insertion.line() == line ->
                    ends.afterInsertion(insertion.index());

                //noinspection ObjectEquality
                case ElementDeletion deletion when deletion.line() == line ->
                    ends.afterDeletion(deletion.range().begin(), deletion.range().end());

                case ElementInsertion _, ElementDeletion _ -> ends;

                case ElementReplacement _, ElementModification _, LineInsertion _, LineDeletion _, LineKeyChange _,
                     SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _, AccidentalRestamp _,
                     DocumentMutation _ -> ends;
            };
        }

        /** The two ends of a range between two mutations of a batch. */
        private record Ends(int anchor, int focus) {

            Ends afterInsertion(int at) {
                return new Ends(shiftedByInsertion(anchor, at), shiftedByInsertion(focus, at));
            }

            /** Null if the deletion left nothing selected. */
            @Nullable Ends afterDeletion(int from, int to) {
                // A deleted begin moves onto the first survivor after the hole, and a deleted end
                // onto the last one before it.
                var begin = shiftedByDeletion(Math.min(anchor, focus), from, to, from);
                var end = shiftedByDeletion(Math.max(anchor, focus), from, to, from - 1);

                if (end < begin) {
                    return null;
                }

                return (anchor <= focus) ? new Ends(begin, end) : new Ends(end, begin);
            }

            private static int shiftedByInsertion(int index, int at) {
                return index >= at ? index + 1 : index;
            }

            private static int shiftedByDeletion(int index, int from, int to, int indexIfDeleted) {
                if (index < from) {
                    return index;
                }

                if (index > to) {
                    return index - ((to - from) + 1);
                }

                return indexIfDeleted;
            }
        }
    }

    /**
     * @param line the line that the target was selected on. A tie across a line break is drawn on
     *             a second line too.
     */
    record Target(Line line, HitTarget.Selectable target) implements Selection {

        @Override
        public @Nullable ElementRangeInLine elementRange() {
            return (target instanceof HitTarget.StaffLine)
                ? ElementRangeInLine.allEffectiveElements(line)
                : null;
        }

        /** Null once the target is no longer on the line; else this same target. */
        @Override
        public @Nullable Target after(MutationBatch batch) {
            return target.isLiveOn(line) ? this : null;
        }
    }
}
