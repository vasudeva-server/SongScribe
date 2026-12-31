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
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.error.RuntimeError;

/**
 * A first or second ending bracket above a repeated section. Each bracket is at most one
 * measure, so the whole ending is at most two.
 *
 * <p>
 * Every attached ending meets all the invariants below. An ending for a line is made only by
 * {@link #spanning} or {@link #spanningContentOf}, and each enforces every invariant below.
 * <p>
 * Two endings may sit back to back on a line; when no repeat opens between them, the section
 * rule refuses the later one.
 *
 * @invariant the anchor is a note or a rest ({@link ElementType#isDuration()}) or a
 *            {@link ElementType#SINGLE_BARLINE}; any other bar refuses the ending
 * @invariant in front of a note or rest anchor, the first element that is not
 *            {@link ElementType#isNonContentElement() non-content} is a
 *            {@code SINGLE_BARLINE}, a note or a rest, or there is none on the line; any other
 *            bar there closes or opens a repeated section, and an ending does not start
 *            immediately after one
 * @invariant exactly one bar stands strictly inside the range: the split, where the two
 *            brackets part, and it is a {@link ElementType#REPEAT_RIGHT}; a
 *            {@link ElementType#REPEAT_LEFT_RIGHT} there is refused with
 *            {@link ChangeReason.General#ENDING_SPLIT_NOT_RIGHT_REPEAT}
 * @invariant the end is a note, a rest, a {@link ElementType#SINGLE_BARLINE}, a
 *            {@link ElementType#DOUBLE_BARLINE}, a {@link ElementType#FINAL_DOUBLE_BARLINE} or a
 *            {@link ElementType#REPEAT_LEFT}
 * @invariant when the ending has an end bar ({@link #getEndBar}), the first element after it
 *            on the line that is not {@link ElementType#isNonContentElement() non-content} is
 *            not a bar; the first element of the next line is not read
 * @invariant each bracket (the first, {@link #firstBracket}, and the second) holds no bar and at
 *            least one note or rest; a grace note, a breath mark or a key change is not content
 * @invariant the split closes an open repeat section: {@link RepeatSections#sectionStart} at
 *            the split is not {@code null}, which reads across lines
 * @invariant the ranges of two endings on a line do not overlap
 */
public final class Ending extends Span<StaffElement> {

    private static final ChangeHeading REPORT_HEADING = ChangeHeading.ENDINGS_REMOVED;

    private Ending(StaffElement anchorElement, StaffElement endElement) {
        super(StaffElement.class, anchorElement, endElement);
    }

    /**
     * Returns an ending over {@code range} of {@code line} when the class invariant allows one
     * there, or the reason it does not.
     * <p>
     * The ending is built, not added: {@code line}'s span registry is unchanged.
     *
     * @param line the line the ending would be on, one of its song's lines
     * @param range the range the ending would cover; both of its indices are indices of
     *     {@code line}
     * @return {@link Spanning.Spanned} with an ending anchored on the element at
     *     {@code range.begin()} and ending on the element at {@code range.end()}, absorbing
     *     nothing; or
     *     {@link Spanning.Refused} with {@link Spanning.Cause#RANGE} when the range is ill formed,
     *     with the reason of the invariant it breaks:
     *     {@link ChangeReason.General#ENDING_SPLIT_NOT_RIGHT_REPEAT},
     *     {@link ChangeReason.General#ENDING_BAR_AFTER_END}, or
     *     {@link ChangeReason.General#ENDING_NOT_VALID} for any other; with
     *     {@link Spanning.Cause#OTHER_SPAN} and {@link ChangeReason.General#ENDING_OVERLAP}
     *     when it overlaps an ending already on {@code line}; or with {@link Spanning.Cause#RANGE}
     *     and {@link ChangeReason.General#ENDING_NO_OPEN_SECTION} when its split closes no
     *     open repeat section. Every refusal carries {@link ChangeHeading#ENDINGS_REMOVED}
     *     as its heading.
     * @throws IllegalStateException if the range is well formed and overlaps no ending, and
     *     {@code line} is not one of its song's lines
     */
    public static Spanning<Ending> spanning(Line line, ElementRange range) {
        return spanning(line, range, RepeatSections.from(line.getSong()));
    }

    /**
     * {@link #spanning(Line, ElementRange)}, with the section rule judged against
     * {@code sections}. A caller that creates many endings in one song passes them all one model.
     *
     * @param sections the repeat sections of {@code line}'s song, built after the last change to
     *     the song's elements
     */
    public static Spanning<Ending> spanning(Line line, ElementRange range, RepeatSections sections) {
        var elements = line.getElements();
        var illFormed = illFormedReason(elements, range);

        if (illFormed != null) {
            return refused(illFormed, Spanning.Cause.RANGE);
        }

        if (line.spanRegistry().hasSpan(Ending.class, Span.overlapping(range))) {
            return refused(ChangeReason.General.ENDING_OVERLAP, Spanning.Cause.OTHER_SPAN);
        }

        var splitIndex = requireSplitIndex(elements, range);

        if (!closesOpenSection(sections, line, splitIndex)) {
            return refused(ChangeReason.General.ENDING_NO_OPEN_SECTION, Spanning.Cause.RANGE);
        }

        return new Spanning.Spanned<>(new Ending(elements.get(range.begin()), elements.get(range.end())), List.of());
    }

    /**
     * The ending over the elements a user selected, whose first and last need not be ones an
     * ending may start or end on.
     *
     * @param line the line the ending would be on, one of its song's lines
     * @param selected the selected elements; both of its indices are indices of {@code line}
     * @return {@link Spanning.Spanned} with the ending, not added to {@code line}; or
     *     {@link Spanning.Refused} with {@link ChangeReason.General#ENDING_NOT_VALID} and
     *     {@link Spanning.Cause#RANGE} when {@code selected} holds only breath marks, grace notes
     *     and key changes. Every other refusal is that of {@link #spanning(Line, ElementRange)}.
     * @invariant the ending covers {@code selected} without the breath marks, grace notes and key
     *     changes at its two ends
     * @invariant when the first element it covers of {@code selected} is a note or a rest, and a
     *     {@link ElementType#SINGLE_BARLINE} stands in front of that with nothing but breath
     *     marks, grace notes and key changes between, the ending starts on that barline
     * @invariant when nothing but a breath mark stands between the last selected note or rest and
     *     the song's final bar, the ending ends on that bar, because a selection of several
     *     elements never reaches the final bar
     * @throws IllegalStateException when {@link #spanning(Line, ElementRange)} throws it
     */
    public static Spanning<Ending> spanningContentOf(Line line, ElementRange selected) {
        var elements = line.getElements();
        var content = contentRangeOf(elements, selected);

        if (content == null) {
            return refused(ChangeReason.General.ENDING_NOT_VALID, Spanning.Cause.RANGE);
        }

        var anchorIndex = openingElementIndex(elements, content.begin());
        var endBarIndex = endBarIndexOf(elements, content.end());
        var endIndex = endBarIndex != null && line.isTerminalAt(endBarIndex) ? endBarIndex : content.end();

        return spanning(line, new ElementRange(anchorIndex, endIndex));
    }

    /**
     * @return {@code null} when {@code range} holds only non-content elements
     */
    private static @Nullable ElementRange contentRangeOf(List<StaffElement> elements, ElementRange range) {
        var first = StaffElementRun.firstIndexFrom(elements, range.begin(), type -> !type.isNonContentElement());
        var last = precedingContentIndex(elements, range.end() + 1);

        // With no content inside the range, each walk leaves it, so the two cross.
        return first != null && last != null && first <= last ? new ElementRange(first, last) : null;
    }

    private static Spanning<Ending> refused(ChangeReason reason, Spanning.Cause cause) {
        return new Spanning.Refused<>(reason, cause, REPORT_HEADING);
    }

    /**
     * In {@code |: |: :| :|} a split at the last {@code :|} closes the outer section, so an
     * ending there is legal. The nested {@code |:} is an error of the song's repeats, not of the
     * ending.
     */
    static boolean closesOpenSection(RepeatSections sections, Line line, int splitIndex) {
        return sections.sectionStart(new ElementLocation(line.index(), splitIndex)) != null;
    }

    /**
     * Judged over {@code elements} alone, so not the section rule or the overlap rule.
     *
     * @return {@code null} when the ending is well formed
     */
    private static @Nullable ChangeReason illFormedReason(List<StaffElement> elements, ElementRange span) {
        var anchorIndex = span.begin();
        var endIndex = span.end();
        var anchorType = elements.get(anchorIndex).getType();

        if (!isAnchorType(anchorType) || !hasOpeningPredecessor(elements, anchorIndex)) {
            return ChangeReason.General.ENDING_NOT_VALID;
        }

        var splitIndex = splitIndexOf(elements, span);

        if (splitIndex == null) {
            return ChangeReason.General.ENDING_NOT_VALID;
        }

        if (elements.get(splitIndex).getType() != ElementType.REPEAT_RIGHT) {
            return ChangeReason.General.ENDING_SPLIT_NOT_RIGHT_REPEAT;
        }

        var endType = elements.get(endIndex).getType();

        if (!isValidEnd(endType)) {
            return ChangeReason.General.ENDING_NOT_VALID;
        }

        var first = firstBracketOf(elements, span, splitIndex);
        var second = secondBracketOf(elements, span, splitIndex);
        var bracketsWellFormed = first != null && second != null
            && isWellFormedBracket(elements, first) && isWellFormedBracket(elements, second);

        if (!bracketsWellFormed) {
            return ChangeReason.General.ENDING_NOT_VALID;
        }

        return barFollowsEndBar(elements, endIndex)
            ? ChangeReason.General.ENDING_BAR_AFTER_END
            : null;
    }

    /**
     * A bar on the next line does not count.
     */
    private static boolean barFollowsEndBar(List<StaffElement> elements, int endIndex) {
        var endBarIndex = endBarIndexOf(elements, endIndex);

        if (endBarIndex == null) {
            return false;
        }

        var following = followingContentIndex(elements, endBarIndex);

        return following != null && elements.get(following).getType().isBar();
    }

    private static boolean isAnchorType(ElementType type) {
        return type.isDuration() || opensOnItsOwn(type);
    }

    private static boolean hasOpeningPredecessor(List<StaffElement> elements, int anchorIndex) {
        if (!elements.get(anchorIndex).getType().isDuration()) {
            return true;
        }

        var preceding = precedingContentIndex(elements, anchorIndex);

        if (preceding == null) {
            return true;
        }

        var type = elements.get(preceding).getType();

        return type.isDuration() || opensOnItsOwn(type);
    }

    private static @Nullable Integer precedingContentIndex(List<StaffElement> elements, int index) {
        return StaffElementRun.lastIndexBefore(elements, index, type -> !type.isNonContentElement());
    }

    private static @Nullable Integer followingContentIndex(List<StaffElement> elements, int index) {
        return StaffElementRun.firstIndexFrom(elements, index + 1, type -> !type.isNonContentElement());
    }

    public ElementRange firstBracket() {
        return requireBracket(firstBracketOf(line().getElements(), range(), getSplitIndex()));
    }

    private static @Nullable ElementRange firstBracketOf(
        List<StaffElement> elements, ElementRange span, int splitIndex
    ) {
        var anchorIndex = span.begin();
        var before = elements.get(anchorIndex).getType().isDuration() ? anchorIndex - 1 : anchorIndex;

        return elementsBetween(before, splitIndex);
    }

    /**
     * Layout draws the bracket over an end note, so the bracket holds it.
     */
    private static @Nullable ElementRange secondBracketOf(
        List<StaffElement> elements, ElementRange span, int splitIndex
    ) {
        var endIndex = span.end();
        var after = elements.get(endIndex).getType().isDuration() ? endIndex + 1 : endIndex;

        return elementsBetween(splitIndex, after);
    }

    /**
     * The bounds stay two ints because a bracket bound of {@code -1}, a note anchor at
     * index 0, is not an {@link ElementRange}.
     */
    private static @Nullable ElementRange elementsBetween(int before, int after) {
        var begin = before + 1;
        var end = after - 1;

        return begin <= end ? new ElementRange(begin, end) : null;
    }

    private static ElementRange requireBracket(@Nullable ElementRange bracket) {
        if (bracket == null) {
            throw RuntimeError.exit("an attached ending has an empty bracket");
        }

        return bracket;
    }

    private static boolean isWellFormedBracket(List<StaffElement> elements, ElementRange bracket) {
        var bracketElements = elementsIn(elements, bracket);

        return bracketElements.stream().noneMatch(element -> element.getType().isBar())
            && holdsContent(bracketElements);
    }

    private static boolean holdsContent(List<StaffElement> elements) {
        return elements.stream().anyMatch(element -> element.getType().isDuration());
    }

    private static List<StaffElement> elementsIn(List<StaffElement> elements, ElementRange range) {
        return elements.subList(range.begin(), range.end() + 1);
    }

    @Override
    protected Span<StaffElement> createCopy(StaffElement newAnchor, StaffElement newEnd) {
        return new Ending(newAnchor, newEnd);
    }

    public int getSplitIndex() {
        return requireSplitIndex(line().getElements(), range());
    }

    /**
     * @return the elements that sound on the first pass only: the first bracket and the right
     *     repeat after it
     */
    ElementRange firstPassRange() {
        return new ElementRange(firstBracket().begin(), getSplitIndex());
    }

    public BarElement getSplitElement() {
        // Only a bar's type closes a repeat, and a bar's type makes its element a BarElement.
        return (BarElement) line().getElement(getSplitIndex());
    }

    /**
     * @return {@code null} when no such element stands inside {@code span}
     */
    private static @Nullable Integer splitIndexOf(List<StaffElement> elements, ElementRange span) {
        // The view ends just before span.end() and starts at 0, so its indices are elements' own.
        return StaffElementRun.firstIndexFrom(
            elements.subList(0, span.end()), span.begin() + 1, ElementType::closesRepeat);
    }

    private static int requireSplitIndex(List<StaffElement> elements, ElementRange span) {
        var splitIndex = splitIndexOf(elements, span);

        if (splitIndex == null) {
            throw RuntimeError.exit("a well-formed ending has no split");
        }

        return splitIndex;
    }

    /**
     * The opening element of an ending anchored on its opening element is that same element.
     */
    public int getOpeningElementIndex() {
        return openingElementIndex(line().getElements(), requireAnchorElementIndex());
    }

    private static int openingElementIndex(List<StaffElement> elements, int anchorIndex) {
        if (!elements.get(anchorIndex).getType().isDuration()) {
            return anchorIndex;
        }

        var preceding = precedingContentIndex(elements, anchorIndex);

        return preceding != null && opensOnItsOwn(elements.get(preceding).getType())
            ? preceding
            : anchorIndex;
    }

    /**
     * Every other bar begins or closes a repeated section or ends the piece, and no ending opens
     * on one of those.
     */
    private static boolean opensOnItsOwn(ElementType type) {
        return type == ElementType.SINGLE_BARLINE;
    }

    /**
     * @return the end when it is a bar, or the bar that follows an end note or rest, with or without
     *     a breath mark between them; {@code null} when the end is a note or a rest and no bar
     *     follows it, directly or after its breath mark
     */
    public @Nullable BarElement getEndBar() {
        // The closing element is a bar exactly when there is an end bar.
        return line().getElement(getClosingElementIndex()) instanceof BarElement bar ? bar : null;
    }

    /**
     * @return the index of the element that the second bracket closes at: that of {@link #getEndBar} when
     *     there is one, and of the end element otherwise
     */
    public int getClosingElementIndex() {
        var endIndex = requireEndElementIndex();
        var endBarIndex = endBarIndexOf(line().getElements(), endIndex);

        return endBarIndex == null ? endIndex : endBarIndex;
    }

    private static @Nullable Integer endBarIndexOf(List<StaffElement> elements, int endIndex) {
        if (elements.get(endIndex).getType().isBar()) {
            return endIndex;
        }

        var next = StaffElementRun.firstIndexFrom(elements, endIndex + 1, type -> !type.isBreathMark());

        return next != null && elements.get(next).getType().isBar() ? next : null;
    }

    /**
     * @return {@code true} when the second bracket ends at an end bar other than a single barline;
     *     {@code false} when it is drawn open
     */
    public boolean isSecondBracketClosed() {
        var endBar = getEndBar();
        return endBar != null && endBar.getType() != ElementType.SINGLE_BARLINE;
    }

    /**
     * The split closes the repeated section, so the second bracket ends wherever a section may
     * end: on a note or a rest, or on a bar that {@link ElementType#isEndingTerminal() ends an
     * ending}.
     */
    private static boolean isValidEnd(ElementType endType) {
        return endType.isDuration() || endType.isEndingTerminal();
    }

    @Override
    protected Displacement displacement() {
        return Displacement.COEXIST;
    }

    /**
     * An ending whose {@link ElementType#SINGLE_BARLINE} is deleted moves to the nearest note or rest of
     * its bracket: one that started on the barline starts on the first note or rest that is left of its
     * first bracket, and one that ended on the barline ends on the last note or rest that is left of its
     * second. It is removed exactly when it is then not well formed, as when no note or rest is left
     * there. The deletion of an end of any other kind removes the ending.
     * <p>
     * Every other change removes the ending exactly when it would not be well formed afterwards. A
     * replaced endpoint is read as its replacement.
     * <p>
     * The rule about the open section is not judged here, because {@link EndingSectionRule}
     * judges it when the edit is over.
     *
     * @return a {@link SpanOutcome.Reshape} when an end moves; a {@link SpanOutcome.Remove} with
     *     {@link ChangeReason.General#ENDPOINT_DELETED} when the change deletes an end and the ending
     *     cannot stay; a {@link SpanOutcome.Remove} carrying the reason the ending would not be well
     *     formed after any other change; otherwise {@link SpanOutcome.Keep#INSTANCE}
     */
    @Override
    SpanOutcome outcomeFor(ElementChange change, ElementRange range) {
        var anchorIndex = change.projectedIndexOf(range.begin());
        var endIndex = change.projectedIndexOf(range.end());

        if (anchorIndex == null || endIndex == null) {
            return outcomeOfDeletedEnd(change, range);
        }

        var reason = illFormedReason(change.projectedElements(), new ElementRange(anchorIndex, endIndex));

        return reason == null ? SpanOutcome.Keep.INSTANCE : new SpanOutcome.Remove(reason);
    }

    private SpanOutcome outcomeOfDeletedEnd(ElementChange change, ElementRange range) {
        var begin = range.begin();
        var end = range.end();

        // A walk that finds nothing in its own bracket goes on into the other one, and the range that
        // this gives holds no split, so it is ill formed.
        var anchorIndex = endIndexAfter(change, begin, IntStream.rangeClosed(begin, end));
        var endIndex = endIndexAfter(change, end, IntStream.iterate(end, index -> index >= begin, index -> index - 1));

        if (anchorIndex == null || endIndex == null || anchorIndex >= endIndex) {
            return new SpanOutcome.Remove(ChangeReason.General.ENDPOINT_DELETED);
        }

        var moved = new ElementRange(anchorIndex, endIndex);

        return illFormedReason(change.projectedElements(), moved) == null
            ? new SpanOutcome.Reshape(this, moved)
            : new SpanOutcome.Remove(ChangeReason.General.ENDPOINT_DELETED);
    }

    /**
     * @param endpointIndex where one end of the ending stands before the change
     * @param bracket       the indices before the change that the end can move to, the nearest first
     * @return where the end stands after the change; {@code null} when the change deletes it and it has
     *     no note or rest to move to
     */
    private static @Nullable Integer endIndexAfter(ElementChange change, int endpointIndex, IntStream bracket) {
        var kept = change.projectedIndexOf(endpointIndex);
        var run = change.run();

        if (kept != null || run.getElement(endpointIndex).getType() != ElementType.SINGLE_BARLINE) {
            return kept;
        }

        var nearest = bracket
            .filter(index -> run.getElement(index).getType().isDuration())
            .filter(index -> change.projectedIndexOf(index) != null)
            .findFirst();

        return nearest.isPresent() ? change.projectedIndexOf(nearest.getAsInt()) : null;
    }

    @Override
    protected ChangeHeading reportHeading() {
        return REPORT_HEADING;
    }
}
