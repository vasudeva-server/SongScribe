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
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * A trill marking over one or more notes; a single-note trill has the same anchor and end.
 * <p>
 * Both endpoints are pitched notes, never grace notes. No element from the anchor to the end is
 * a rest or a breath mark.
 */
public final class Trill extends Span<NoteElement> implements IntrinsicHeight {

    private static final double TRILL_GLYPH_HEIGHT_SS =
        SMuFLMetadata.bboxSs(SMuFLGlyph.ORNAMENT_TRILL).heightSs();

    private static final ChangeHeading REPORT_HEADING = ChangeHeading.TRILLS_REMOVED;

    private Trill(NoteElement anchorElement, NoteElement endElement) {
        super(NoteElement.class, anchorElement, endElement);
    }

    /**
     * Returns a trill over {@code range} of {@code line} when the class invariant allows one
     * there, or the reason it does not. With {@link #createCopy}, this is the one way to make a
     * trill.
     * <p>
     * The trill is built, not added: {@code line}'s span registry is unchanged. A trill that
     * overlaps it is not a refusal, because {@link #addTo} replaces it
     * ({@link Displacement#REPLACE_OVERLAPPING}).
     *
     * @param line  the line the trill would be on
     * @param range the range the trill would cover; both of its indices are indices of
     *              {@code line}
     * @return {@link Spanning.Spanned} with a new trill anchored on the element at
     *     {@code range.begin()} and ending on the element at {@code range.end()}, absorbing
     *     nothing; or {@link Spanning.Refused} with {@link Spanning.Cause#RANGE}, under
     *     {@link ChangeHeading#TRILLS_REMOVED}, and the reason
     *     {@link ChangeReason.General#TRILL_ENDPOINT_UNUSABLE} when the element at either end
     *     is not a pitched note or is a grace note, or otherwise
     *     {@link ChangeReason.General#TRILL_REST_OR_BREATH_MARK} when {@code range} holds a
     *     rest or a breath mark
     */
    public static Spanning<Trill> spanning(Line line, ElementRange range) {
        var illFormed = illFormedReason(line.getElements(), range);

        if (illFormed != null) {
            return new Spanning.Refused<>(illFormed, Spanning.Cause.RANGE, REPORT_HEADING);
        }

        return new Spanning.Spanned<>(new Trill(line.noteAt(range.begin()), line.noteAt(range.end())), List.of());
    }

    /**
     * The trill over the elements a user selected. Rests and barlines before the first pitched note
     * or after the last do not refuse it.
     *
     * @param line     the line the trill would be on
     * @param selected the selected elements; both of its indices are indices of {@code line}
     * @return what {@link #spanning(Line, ElementRange)} answers for the range from the first
     * pitched note of {@code selected} to the last; a selection with no pitched note is refused
     */
    public static Spanning<Trill> spanningContentOf(Line line, ElementRange selected) {
        var begin = selected.begin();
        var end = selected.end();

        while (begin < end && !line.getElement(begin).getType().isPitchedNote()) {
            begin++;
        }

        while (end > begin && !line.getElement(end).getType().isPitchedNote()) {
            end--;
        }

        return spanning(line, new ElementRange(begin, end));
    }

    /**
     * The class invariant, judged over {@code elements}.
     *
     * @param range indices of {@code elements}
     * @return {@code null} when a trill may cover {@code range};
     *     {@link ChangeReason.General#TRILL_ENDPOINT_UNUSABLE} when the element at either end
     *     is not a pitched note or is a grace note; otherwise
     *     {@link ChangeReason.General#TRILL_REST_OR_BREATH_MARK} when an element of
     *     {@code range} is a rest or a breath mark
     */
    private static @Nullable ChangeReason illFormedReason(List<? extends StaffElement> elements, ElementRange range) {
        var anchorType = elements.get(range.begin()).getType();
        var endType = elements.get(range.end()).getType();

        if (!anchorType.isPitchedNote() || !endType.isPitchedNote()) {
            return ChangeReason.General.TRILL_ENDPOINT_UNUSABLE;
        }

        for (var index = range.begin(); index <= range.end(); index++) {
            var type = elements.get(index).getType();

            if (type.isRest() || type.isBreathMark()) {
                return ChangeReason.General.TRILL_REST_OR_BREATH_MARK;
            }
        }

        return null;
    }

    /**
     * Decides what happens to this trill when {@code change} lands. A replaced endpoint counts
     * as its replacement ({@link ElementChange#projectedEndpointIndexOf}). The rule is the same
     * for every kind of change.
     *
     * @param change the pending change, not yet applied to {@code change.line()}
     * @return a {@link SpanOutcome.Remove} with
     *     {@link ChangeReason.General#ENDPOINT_DELETED} when an endpoint is gone after the
     *     change, with {@link ChangeReason.General#TRILL_ENDPOINT_UNUSABLE} when an end is not
     *     a pitched note or is a grace note, and with
     *     {@link ChangeReason.General#TRILL_REST_OR_BREATH_MARK} when the range holds a rest or
     *     a breath mark; otherwise {@link SpanOutcome.Keep#INSTANCE}
     */
    @Override
    public SpanOutcome outcomeFor(ElementChange change) {
        var anchorIndex = change.projectedEndpointIndexOf(getAnchorElement());
        var endIndex = change.projectedEndpointIndexOf(getEndElement());

        if (anchorIndex == null || endIndex == null) {
            return new SpanOutcome.Remove(ChangeReason.General.ENDPOINT_DELETED);
        }

        var reason = illFormedReason(change.projectedElements(), new ElementRange(anchorIndex, endIndex));

        return reason == null ? SpanOutcome.Keep.INSTANCE : new SpanOutcome.Remove(reason);
    }

    @Override
    protected Displacement displacement() {
        return Displacement.REPLACE_OVERLAPPING;
    }

    @Override
    protected ChangeHeading reportHeading() {
        return REPORT_HEADING;
    }

    @Override
    protected Trill createCopy(NoteElement newAnchor, NoteElement newEnd) {
        return new Trill(newAnchor, newEnd);
    }

    public boolean isSingleNote() {
        return getAnchorElement() == getEndElement();
    }

    @Override
    public double intrinsicHeightSs() {
        return TRILL_GLYPH_HEIGHT_SS;
    }
}
