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
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;

/**
 * The spans drawn over one line's elements — beams, trills, hairpins, tuplets and endings —
 * and everything that concerns them as a collection.
 * <p>
 * The only writer of the list it holds: a span enters or leaves only through {@link #add} and
 * {@link #remove} here.
 * <p>
 * Every span lies in one line and sits in that line's registry only. Every endpoint of a span in
 * this registry sits in this line, so {@link Span#range} and every {@link Span.RangePredicate}
 * are total over this registry.
 */
public final class LineSpans {

    /**
     * How far past a span's endpoint a same-type span may sit and still count as touching it,
     * in elements; adding or reshaping either one merges them.
     * <p>
     * Every place that decides "are these two spans adjacent?" must read this, or the menu would
     * offer to extend a hairpin the model then declines to merge.
     */
    public static final int SPAN_ADJACENCY_REACH = 1;

    private final Line line;

    private final List<Span<?>> spans = new ArrayList<>();

    private final List<Span<?>> spansView = Collections.unmodifiableList(spans);

    LineSpans(Line line) {
        this.line = line;
    }

    /**
     * A live view, not a copy: a span added or removed while a caller iterates it throws
     * {@link java.util.ConcurrentModificationException}, so a caller that removes spans as it
     * walks them copies the list first.
     *
     * @return in no defined order
     */
    public List<Span<?>> getSpans() {
        return spansView;
    }

    /**
     * Call from inside an applyChange mutator lambda,
     * so the list write moves with the recorded change.
     */
    private void appendChild(Span<?> element) {
        spans.add(element);
    }

    /**
     * Call from inside an applyChange mutator lambda, so the list write moves with the recorded
     * change.
     */
    private void removeChild(int index) {
        spans.remove(index);
    }

    /**
     * Runs inside the {@link Line#replace} mutator, on replay too: it is self-inverting, and the
     * recorded batch carries no record of it.
     */
    void repoint(StaffElement oldElement, StaffElement newElement) {
        for (var span : spans) {
            repointEndpoints(span, oldElement, newElement);
        }
    }

    private static <E extends StaffElement> void repointEndpoints(
        Span<E> span,
        StaffElement oldElement,
        StaffElement newElement
    ) {
        if (span.getAnchorElement() == oldElement) {
            span.setAnchorElement(span.narrowEndpoint(newElement));
        }

        if (span.getEndElement() == oldElement) {
            span.setEndElement(span.narrowEndpoint(newElement));
        }
    }

    void add(Span<?> span) {
        line.applyChange(new SpanAddition(line, span), () -> appendChild(span));
    }

    /**
     * A second removal of the same span finds nothing left to remove and records nothing.
     */
    void remove(Span<?> span) {
        var index = spans.indexOf(span);

        if (index < 0) {
            return;
        }

        line.applyChange(new SpanRemoval(line, span), () -> removeChild(index));
    }

    record SpanAt<S extends Span<?>>(S span, ElementRange range) {
    }

    /**
     * Called <b>before</b> the change is applied, so each span is judged against the projection
     * and the companion span mutations are recorded before the primary element mutation: undo
     * replays a step in reverse and has to restore the element before the spans that point at it.
     * <p>
     * Does nothing while the song is replaying undo or redo, because the recorded step already
     * carries its companion span changes, and because replay passes through states no edit made
     * that a span's rule would wrongly judge: undoing the deletion of several elements puts them
     * back one at a time, and a sweep after the first could remove an ending the step's own
     * later insertions restore.
     * <p>
     * A span a deletion takes whole is removed with {@link Span#removeFrom}, and so is one that a
     * reshaped span takes the place of; each other span the change removes is removed with
     * {@link Span#removeReported}, so the user is told why.
     */
    void sweep(ElementChange change) {
        if (spans.isEmpty() || line.getSong().isReplaying()) {
            return;
        }

        var sweep = SpanSweep.of(change, spans);

        sweep.deleted().forEach(Span::removeFrom);
        sweep.removed().forEach(removal -> removal.span().removeReported(removal.reason()));

        for (var reshaping : sweep.reshaped()) {
            // The removals precede the addition, so that undo, which runs in reverse, drops the
            // reshaped span before it restores the ones that it took the place of.
            reshaping.replaced().forEach(Span::removeFrom);

            // With no displacement: Span.addTo would merge again over the line as it stands before the
            // change, and could absorb a hairpin across one of the opposite kind.
            add(reshaping.replacement());
        }
    }

    /**
     * @param span   a span of this registry
     * @param change a change to this line, not yet applied
     * @return false also when the change leaves the span with new ends
     */
    public boolean isRemovedBy(Span<?> span, ElementChange change) {
        return SpanSweep.removes(change, span);
    }

    /**
     * Whether a {@link ElementType#SINGLE_BARLINE} inserted at {@code index} would remove a span.
     */
    boolean breaksWithBarlineAt(int index) {
        return SpanSweep.isBrokenByBarlineAt(line, index, spans);
    }

    /**
     * The widened span covers every span it absorbs, so a merge loses nothing and reports
     * nothing. The tracked removals are emitted before the widened span's addition so undo
     * restores the original spans after removing the merged one.
     *
     * @param span the span about to be added, whose endpoints both sit in this line
     */
    <E extends StaffElement> void mergeOverlapping(Span<E> span, int reach) {
        var own = span.range();

        // Decided in full before the setters below move the very indices it compares.
        var absorption = absorption(span, reach);
        var merged = absorption.range();

        if (merged.begin() != own.begin()) {
            span.setAnchorElement(span.narrowEndpoint(line.getElement(merged.begin())));
        }

        if (merged.end() != own.end()) {
            span.setEndElement(span.narrowEndpoint(line.getElement(merged.end())));
        }

        absorption.absorbed()
            .forEach(Span::removeFrom);
    }

    /**
     * @param range   the widened range, which holds the span's own range
     * @param absorbed every same-kind span whose range lies inside {@code range}, in no defined
     *                 order; empty when none does
     */
    record Absorption(ElementRange range, List<Span<?>> absorbed) {

        /**
         * @param kind the class of every absorbed span: the same-kind test admits only spans of
         *             this class
         */
        <S extends Span<?>> List<S> absorbedAs(Class<S> kind) {
            return absorbed.stream().map(kind::cast).toList();
        }
    }

    /**
     * @param span a span whose endpoints both sit in this line, not in this registry
     */
    Absorption absorption(Span<?> span, int reach) {
        return absorption(span.range(), span::isSameKindAs, reach);
    }

    /**
     * {@link Hairpin#spanning} and {@link Beam#spanning} ask this before the span exists, so the
     * range a span is judged over is the range adding it produces.
     *
     * @param sameKind it must agree with {@link Span#isSameKindAs} for the span that would be
     *                 added
     */
    Absorption absorption(ElementRange own, Predicate<Span<?>> sameKind, int reach) {
        var placed = spans.stream()
            .filter(sameKind)
            .map(existing -> new SpanAt<Span<?>>(existing, existing.range()))
            .toList();
        var range = own;

        while (true) {
            var window = new ElementRange(Math.max(0, range.begin() - reach), range.end() + reach);
            var begin = range.begin();
            var end = range.end();

            for (var candidate : placed) {
                if (candidate.range().overlaps(window)) {
                    begin = Math.min(begin, candidate.range().begin());
                    end = Math.max(end, candidate.range().end());
                }
            }

            if (begin == range.begin() && end == range.end()) {
                break;
            }

            range = new ElementRange(begin, end);
        }

        var widened = range;
        var absorbed = placed.stream()
            .filter(candidate -> widened.contains(candidate.range()))
            .<Span<?>>map(SpanAt::span)
            .toList();

        return new Absorption(widened, absorbed);
    }

    /**
     * A copy, safe to hold while spans are removed.
     */
    private List<Span<?>> sameKindSpans(Span<?> span) {
        return spans.stream()
            .filter(span::isSameKindAs)
            .toList();
    }

    /**
     * @param span the span about to be added, whose endpoints both sit in this line
     */
    void removeOverlappingSameKind(Span<?> span) {
        var overlapsSpan = Span.overlapping(span.range());

        sameKindSpans(span).stream()
            .filter(existing -> overlapsSpan.test(existing.range()))
            .forEach(existing -> existing.removeReported(ChangeReason.General.REPLACED));
    }

    public void removeOverlapping(Class<? extends Span<?>> type, ElementRange range) {
        for (var span : findSpans(type, Span.overlapping(range))) {
            span.removeFrom();
        }
    }

    public <T extends Span<?>> List<T> findSpans(Class<T> type, Span.RangePredicate matches) {
        var result = new ArrayList<T>();

        for (var span : spans) {
            if (isMatch(span, type, matches)) {
                result.add(type.cast(span));
            }
        }

        return result;
    }

    /**
     * When several spans match, which one is returned is not defined.
     *
     * @return {@code null} when none matches
     */
    public <T extends Span<?>> @Nullable T findFirstSpan(Class<T> type, Span.RangePredicate matches) {
        for (var span : spans) {
            if (isMatch(span, type, matches)) {
                return type.cast(span);
            }
        }

        return null;
    }

    private boolean isMatch(Span<?> span, Class<? extends Span<?>> type, Span.RangePredicate matches) {
        return type.isInstance(span) && matches.test(span.range());
    }

    /**
     * Resolves no endpoint positions, unlike {@link #findSpans(Class, Span.RangePredicate)} with
     * an always-true predicate.
     */
    public <T extends Span<?>> List<T> findSpans(Class<T> type) {
        var result = new ArrayList<T>();

        for (var span : spans) {
            if (type.isInstance(span)) {
                result.add(type.cast(span));
            }
        }

        return result;
    }

    public List<Span<?>> findSpans(Span.RangePredicate matches) {
        return spans.stream().filter(span -> matches.test(span.range())).toList();
    }

    public boolean hasSpan(Class<? extends Span<?>> type, Span.RangePredicate matches) {
        return findFirstSpan(type, matches) != null;
    }

    /**
     * Containment is not membership: a grace note strictly inside a span is covered by the beam
     * without joining it. To ask which beam an element belongs to, use {@link #findBeamJoining}.
     *
     * @return {@code null} when no beam in this line contains {@code elementIndex}
     */
    public @Nullable Beam findBeamAt(int elementIndex) {
        return findFirstSpan(Beam.class, Span.containing(elementIndex));
    }

    /**
     * {@code null} when the element belongs to no beam. Agrees with {@link Beam#members()}: both
     * apply the same membership rule.
     */
    public @Nullable Beam findBeamJoining(int elementIndex) {
        var beam = findBeamAt(elementIndex);

        if (beam == null || !Beam.joinsWithinSpan(line.getElement(elementIndex))) {
            return null;
        }

        return beam;
    }

    public boolean sameBeamAt(int firstIndex, int secondIndex) {
        var beamAtFirst = findBeamAt(firstIndex);

        return beamAtFirst != null && beamAtFirst == findBeamAt(secondIndex);
    }

    /**
     * @return {@code null} when no tuplet in this line contains {@code elementIndex}
     */
    public @Nullable Tuplet findTupletAt(int elementIndex) {
        return findFirstSpan(Tuplet.class, Span.containing(elementIndex));
    }

    /**
     * The editor's rule for where a tempo change or a beat change may go: not on a tuplet after its
     * first element.
     */
    boolean forbidsMetronomeMarkAt(int elementIndex) {
        return hasSpan(Tuplet.class, range -> Tuplet.forbidsMetronomeMarkAt(range, elementIndex));
    }

    /**
     * The editor's rule for where a text dynamic may go: on a hairpin's anchor or end element,
     * never under the wedge. The rule covers the bound, not only an element two hairpins share,
     * so deleting one of two back-to-back hairpins leaves a legal dynamic and nothing needs
     * cleaning up.
     */
    public boolean isInsideHairpin(int noteIndex) {
        return hasSpan(Hairpin.class, Span.strictlyContaining(noteIndex));
    }

    public boolean hasHairpin(Hairpin.Kind kind, Span.RangePredicate matches) {
        for (var span : spans) {
            if (kind.matches(span) && matches.test(span.range())) {
                return true;
            }
        }

        return false;
    }

    public boolean hasTrillOverlapping(ElementRange range) {
        return hasSpan(Trill.class, Span.overlapping(range));
    }

    public List<Ending> findEndings() {
        return findSpans(Ending.class);
    }
}
