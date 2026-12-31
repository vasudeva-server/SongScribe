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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.LineSpans.SpanAt;
import songscribe.dom.StaffElementRun.ElementRange;

/**
 * What a change to the elements of a run does to the spans over them. The line that makes the change
 * and the projection that predicts it both act on this one decision, so they cannot differ about a
 * span.
 *
 * <p>The whole decision is made before any of it is acted on, so the removal of one span cannot
 * change what another is judged against.
 *
 * @param deleted  the spans a deletion takes whole, each once; their removal is the one the user
 *                 asked for, so none is reported
 * @param removed  the other spans the change removes, each once, with its reason
 * @param reshaped each change of ends that the change makes; its replacement is on no line yet
 */
record SpanSweep(List<Span<?>> deleted, List<Removal> removed, List<Reshaping> reshaped) {

    SpanSweep {
        deleted = List.copyOf(deleted);
        removed = List.copyOf(removed);
        reshaped = List.copyOf(reshaped);
    }

    record Removal(Span<?> span, ChangeReason reason) {
    }

    /**
     * @param replaced    the spans that {@code replacement} takes the place of: one that moves, or
     *                    the hairpins that join into one
     * @param replacement on the elements that the change leaves
     */
    record Reshaping(List<Span<?>> replaced, Span<?> replacement) {

        Reshaping {
            replaced = List.copyOf(replaced);
        }
    }

    /**
     * @param change not yet applied to its run
     * @param spans  the spans over that run, each with both its ends on it
     */
    static SpanSweep of(ElementChange change, List<Span<?>> spans) {
        var deleted = new ArrayList<Span<?>>();
        var removed = new ArrayList<Removal>();
        var reshaped = new ArrayList<Reshaping>();

        // Each range is over the projection of the change, not over the run as it stands.
        var hairpinsByKind = new LinkedHashMap<Hairpin.Kind, List<SpanAt<Hairpin>>>();

        for (var span : spans) {
            var range = rangeOn(change.run(), span);

            if (takesWhole(change, range)) {
                deleted.add(span);
                continue;
            }

            switch (span.outcomeFor(change, range)) {
                case SpanOutcome.Keep _ -> { }
                case SpanOutcome.Remove(var reason) -> removed.add(new Removal(span, reason));
                case SpanOutcome.Reshape(var moved, var movedRange) -> {
                    if (moved instanceof Hairpin hairpin) {
                        hairpinsByKind
                            .computeIfAbsent(hairpin.getKind(), _ -> new ArrayList<>())
                            .add(new SpanAt<>(hairpin, movedRange));
                    } else {
                        reshaped.add(new Reshaping(List.of(moved), copyOver(moved, movedRange, change)));
                    }
                }
            }
        }

        for (var entry : hairpinsByKind.entrySet()) {
            // A deletion answers Reshape for every hairpin it keeps, so the reshaped hairpins of the
            // other kind are every one of that kind that survives the change.
            var oppositeRanges = hairpinsByKind.getOrDefault(entry.getKey().opposite(), List.of()).stream()
                .map(SpanAt::range)
                .toList();

            reshaped.addAll(joinAdjacent(entry.getValue(), oppositeRanges, change));
        }

        return new SpanSweep(deleted, removed, reshaped);
    }

    /**
     * @param spans the spans that this was decided for
     * @return the spans that the change leaves
     */
    List<Span<?>> appliedTo(List<Span<?>> spans) {
        var left = new ArrayList<>(spans);
        left.removeAll(deleted);
        removed.forEach(removal -> left.remove(removal.span()));

        for (var reshaping : reshaped) {
            left.removeAll(reshaping.replaced());
            left.add(reshaping.replacement());
        }

        return left;
    }

    /**
     * @param index an insertion index of {@code run}
     * @param spans the spans over {@code run}
     * @return whether a {@link ElementType#SINGLE_BARLINE} inserted at {@code index} would remove one
     *     of them
     */
    static boolean isBrokenByBarlineAt(LyricRun<?> run, int index, List<Span<?>> spans) {
        var insertion = new ElementChange.Insertion(run, index, ElementType.SINGLE_BARLINE.newInstance());

        return spans.stream().anyMatch(span -> removes(insertion, span));
    }

    /**
     * @param span a span over the run of {@code change}, with both its ends on it
     */
    static boolean removes(ElementChange change, Span<?> span) {
        var range = rangeOn(change.run(), span);

        return takesWhole(change, range) || span.outcomeFor(change, range) instanceof SpanOutcome.Remove;
    }

    /**
     * A deletion that takes every element a span covers takes the span with them without asking it: the
     * user deleted the whole span.
     */
    private static boolean takesWhole(ElementChange change, ElementRange range) {
        return change instanceof ElementChange.Deletion deletion && deletion.range().contains(range);
    }

    private static ElementRange rangeOn(LyricRun<?> run, Span<?> span) {
        return new ElementRange(run.indexOf(span.getAnchorElement()), run.indexOf(span.getEndElement()));
    }

    /** @param range over the projection of {@code change} */
    private static Span<?> copyOver(Span<?> span, ElementRange range, ElementChange change) {
        return span.copyTo(change.endpointAt(range.begin()), change.endpointAt(range.end()));
    }

    /**
     * Runs of one whose endpoints both survive are left out, so a deletion that misses a hairpin
     * changes no hairpin.
     * <p>
     * A run ends before a hairpin that would make the joined range share more than one element
     * with a range in {@code oppositeRanges} ({@link Span#overlappingBeyondEndpoint}). A
     * crescendo on {@code [0, 2]}, a diminuendo on {@code [2, 3]} and a crescendo on
     * {@code [3, 5]} stay three hairpins, since the joined crescendo would hold the whole
     * diminuendo.
     */
    private static List<Reshaping> joinAdjacent(
        List<SpanAt<Hairpin>> hairpins,
        List<ElementRange> oppositeRanges,
        ElementChange change
    ) {
        hairpins.sort(Comparator.comparingInt((SpanAt<Hairpin> span) -> span.range().begin()));

        var reshaped = new ArrayList<Reshaping>();
        var run = new ArrayList<Hairpin>();

        // The run's range after the deletion; null exactly when the run is empty.
        @Nullable RunRange runRange = null;

        for (var hairpin : hairpins) {
            var range = hairpin.range();

            if (runRange != null && !runRange.admits(range, oppositeRanges)) {
                addJoined(reshaped, run, runRange.range(), change);
                run.clear();
                runRange = null;
            }

            run.add(hairpin.span());
            runRange = runRange == null ? new RunRange(range) : runRange.joinedWith(range);
        }

        if (runRange != null) {
            addJoined(reshaped, run, runRange.range(), change);
        }

        return reshaped;
    }

    private record RunRange(ElementRange range) {

        /**
         * @param later it begins at or after this run's begin
         */
        boolean admits(ElementRange later, List<ElementRange> oppositeRanges) {
            // One surviving element between two hairpins is still a break in the gesture.
            if (later.begin() > range.end() + LineSpans.SPAN_ADJACENCY_REACH) {
                return false;
            }

            var overlapsBeyondEndpoint = Span.overlappingBeyondEndpoint(joinedWith(later).range());

            return oppositeRanges.stream().noneMatch(overlapsBeyondEndpoint::test);
        }

        /**
         * @param later a range that begins at or after this run's begin
         */
        RunRange joinedWith(ElementRange later) {
            return new RunRange(new ElementRange(range.begin(), Math.max(range.end(), later.end())));
        }
    }

    /**
     * The first hairpin is reshaped and every other one in the run is absorbed into it.
     *
     * @param run the hairpins to replace, ordered by their start after the deletion
     */
    private static void addJoined(
        List<Reshaping> reshaped, List<Hairpin> run, ElementRange runRange, ElementChange change) {

        var first = run.getFirst();
        var isUnchanged = run.size() == 1
            && first.getAnchorElement() == change.endpointAt(runRange.begin())
            && first.getEndElement() == change.endpointAt(runRange.end());

        if (!isUnchanged) {
            reshaped.add(new Reshaping(List.copyOf(run), copyOver(first, runRange, change)));
        }
    }
}
