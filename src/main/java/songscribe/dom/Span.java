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
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;

/**
 * Abstract base class for elements that span multiple elements.
 */
public abstract sealed class Span<E extends StaffElement> extends OffsetMark implements LineContent
    permits Beam, Hairpin, Tuplet, Trill, Ending {

    private final Class<E> endpointType;

    private E anchorElement;

    private E endElement;

    protected Span(Class<E> endpointType, E anchorElement, E endElement) {
        this.endpointType = endpointType;
        this.anchorElement = anchorElement;
        this.endElement = endElement;
    }

    public final E getAnchorElement() {
        return anchorElement;
    }

    /**
     * @param anchorElement an element of this span's line
     */
    void setAnchorElement(E anchorElement) {
        this.anchorElement = anchorElement;
    }

    public final E getEndElement() {
        return endElement;
    }

    /**
     * @param endElement an element of this span's line
     */
    void setEndElement(E endElement) {
        this.endElement = endElement;
    }

    public final E narrowEndpoint(StaffElement element) {
        if (!endpointType.isInstance(element)) {
            throw new IllegalArgumentException(
                getClass().getSimpleName() + " cannot end on " + element);
        }

        return endpointType.cast(element);
    }

    /**
     * @return this span's copy on the elements that {@code originalToClone} gives for its two
     *     endpoints, or {@code null} when either endpoint has no clone there
     */
    final @Nullable Span<E> copyOnto(Map<StaffElement, ? extends StaffElement> originalToClone) {
        var clonedAnchor = originalToClone.get(getAnchorElement());
        var clonedEnd = originalToClone.get(getEndElement());

        if (clonedAnchor == null || clonedEnd == null) {
            return null;
        }

        return copyTo(clonedAnchor, clonedEnd);
    }

    /**
     * {@link #copy} for ends that this span's kind can stand on, which the caller knows and the type
     * does not say.
     */
    final Span<E> copyTo(StaffElement newAnchor, StaffElement newEnd) {
        return copy(narrowEndpoint(newAnchor), narrowEndpoint(newEnd));
    }

    private @Nullable Line getAnchorLine() {
        return anchorElement.getParentLine();
    }

    protected final Line line() {
        var line = getAnchorLine();

        if (line == null) {
            throw new IllegalStateException(getClass().getSimpleName() + " anchor is in no line: " + this);
        }

        return line;
    }

    /**
     * Adds this span to its line, removing whatever same-kind spans this kind's
     * {@link #displacement()} says it may not coexist with.
     * <p>
     * Undo of the addition restores the displaced spans. While {@link Song#isReplaying()},
     * nothing is displaced: the recorded batch already carries the companion mutations, and
     * re-deriving them would apply them twice.
     * <p>
     * A merge widens this span over the spans it absorbs.
     *
     * @effects records one {@link SpanRemoval} per displaced span, then a {@link SpanAddition}
     *     for this span; afterwards the line holds this span and none of the displaced ones;
     *     under {@link Displacement#REPLACE_OVERLAPPING}, each displaced span is also reported
     *     with {@link ChangeReason.General#REPLACED}; what is recorded, and what is thrown
     *     outside a bracket, is {@link Song#applyChange}'s promise
     * @throws IllegalStateException under the conditions {@link #line} throws
     */
    public final void addTo() {
        var line = line();
        var spans = line.spanRegistry();

        if (!line.getSong().isReplaying()) {
            var displacement = displacement();

            switch (displacement) {
                case COEXIST -> { }
                case REPLACE_OVERLAPPING -> spans.removeOverlappingSameKind(this);
                case ABSORB_OVERLAPPING -> spans.mergeOverlapping(this, 0);
                case ABSORB_ADJACENT -> spans.mergeOverlapping(this, LineSpans.SPAN_ADJACENCY_REACH);
            }
        }

        spans.add(this);
    }

    protected abstract Displacement displacement();

    /**
     * An override may narrow the test but must still require the same concrete class.
     */
    boolean isSameKindAs(Span<?> other) {
        return other.getClass() == getClass();
    }

    /**
     * This span's anchor is in a line. When this span is not on that line, the call does nothing
     * and records nothing.
     *
     * @effects when this span is on its line, records a {@link SpanRemoval} and removes the span
     *     from the line; otherwise nothing. What is recorded, and what is thrown outside a
     *     bracket, is {@link Song#applyChange}'s promise
     */
    public final void removeFrom() {
        line().spanRegistry().remove(this);
    }

    /**
     * Judge from {@code change} and {@code range} alone, and never through this span's line, because
     * the span can be judged on the projection of an edit, where it is on no line.
     *
     * @param change not yet applied to {@code change.run()}, so judge against the change's own
     *     terms or {@link ElementChange#projectedElements}, never the run as though it landed
     * @param range  this span's place on {@code change.run()} before the change
     */
    abstract SpanOutcome outcomeFor(ElementChange change, ElementRange range);

    protected static SpanOutcome outcomeWhen(boolean invalidated, ChangeReason reason) {
        return invalidated ? new SpanOutcome.Remove(reason) : SpanOutcome.Keep.INSTANCE;
    }

    protected abstract ChangeHeading reportHeading();

    private ChangeLines changeLines() {
        return ChangeLines.on(line());
    }

    public RecordedChange entry(ChangeReason reason) {
        return entryAt(reason, changeLines());
    }

    /**
     * For a span whose anchor is not in a line, where {@link #entry} cannot name its line.
     */
    public RecordedChange entryAt(ChangeReason reason, ChangeLines where) {
        return new RecordedChange(reportHeading(), reason, where);
    }

    /**
     * This span is on its line.
     */
    public final void removeReported(ChangeReason reason) {
        line().getSong().report(entry(reason));
        removeFrom();
    }

    /**
     * A modification bracket is open or the song is in a load. Nothing is reported, so the caller
     * reports a removal that the user did not ask for.
     *
     * @param elements elements of this span's line, in line order
     * @return the attachments removed, in line order
     */
    protected final List<Attachment> removeAttachments(
        List<? extends StaffElement> elements, AttachmentKind<?> kind
    ) {
        var line = line();
        var removed = new ArrayList<Attachment>();

        for (var element : elements) {
            var attachment = element.findAttachment(kind);

            // Line.write, not StaffElement.removeAttachment, which records no mutation.
            if (attachment != null) {
                line.write(element, new ElementWrite.RemoveAttachment(kind));
                removed.add(attachment);
            }
        }

        return removed;
    }

    private int requireIndexInLine(StaffElement element) {
        var line = element.getParentLine();

        if (line == null) {
            throw new IllegalStateException(
                getClass().getSimpleName() + " endpoint " + element + " is in no line");
        }

        return line.getElementIndex(element);
    }

    public int requireAnchorElementIndex() {
        return requireIndexInLine(anchorElement);
    }

    public int requireEndElementIndex() {
        return requireIndexInLine(endElement);
    }

    /**
     * An edit to the line can change the answer.
     */
    public final ElementRange range() {
        return new ElementRange(requireAnchorElementIndex(), requireEndElementIndex());
    }

    /**
     * A grace note and a rest do not count, so a grace note and its host count once.
     */
    static int pitchedNoteCount(List<? extends StaffElement> elements, ElementRange range) {
        var count = 0;

        for (var index = range.begin(); index <= range.end(); index++) {
            if (elements.get(index).getType().isPitchedNote()) {
                count++;
            }
        }

        return count;
    }

    @FunctionalInterface
    public interface RangePredicate {

        boolean test(ElementRange spanRange);
    }

    /**
     * Both ends of the span count.
     */
    public static RangePredicate containing(int elementIndex) {
        return spanRange -> spanRange.contains(elementIndex);
    }

    /**
     * One shared element is enough.
     */
    public static RangePredicate overlapping(ElementRange range) {
        return spanRange -> spanRange.overlaps(range);
    }

    /**
     * One shared endpoint does not count, because two hairpins may meet: one ends on the element
     * the next begins on, and the wedges back away from that shared column (LilyPond's
     * back-to-back rule).
     */
    public static RangePredicate overlappingBeyondEndpoint(ElementRange range) {
        return spanRange ->
            spanRange.overlaps(range)
                && spanRange.end() != range.begin()
                && spanRange.begin() != range.end();
    }

    /**
     * The ends of the span do not count, because a text dynamic may sit on the end of a hairpin,
     * where the wedge pads away from it, but never under the wedge.
     */
    public static RangePredicate strictlyContaining(int elementIndex) {
        return spanRange -> spanRange.containsExcludingBounds(elementIndex);
    }

    public static RangePredicate exactly(ElementRange range) {
        return spanRange -> spanRange.equals(range);
    }

    public static RangePredicate anchoredAt(int elementIndex) {
        return spanRange -> spanRange.begin() == elementIndex;
    }

    public static RangePredicate endingAt(int elementIndex) {
        return spanRange -> spanRange.end() == elementIndex;
    }

    /**
     * The span begins before the insertion index and ends at or after
     * {@link StaffElementRun.InsertionTarget#successorIndex}.
     *
     * @param target indices of the line before the insertion
     */
    public static RangePredicate straddling(StaffElementRun.InsertionTarget target) {
        var insertIndex = target.insertIndex();
        var successorIndex = target.successorIndex();

        return spanRange -> spanRange.begin() < insertIndex && spanRange.end() >= successorIndex;
    }

    /**
     * The result has this span's user state.
     */
    public final Span<E> copy(E newAnchor, E newEnd) {
        var copy = createCopy(newAnchor, newEnd);
        copy.copyBaseStateFrom(this);
        return copy;
    }

    /**
     * Set no user state on the new instance.
     */
    protected abstract Span<E> createCopy(E newAnchor, E newEnd);
}
