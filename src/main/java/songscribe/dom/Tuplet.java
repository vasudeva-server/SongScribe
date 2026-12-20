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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.ElementField;

/**
 * A tuplet grouping (triplet, quintuplet, etc.): notes played in the time normally occupied by a
 * different number of notes.
 */
public final class Tuplet extends Span<StaffElement> {

    /**
     * The fewest pitched notes a tuplet holds; a tuplet of rests alone is refused. A grace note
     * does not count, and a rest may stand at any position of the tuplet.
     */
    public static final int MIN_PITCHED_NOTES = 1;

    // The grade and the ratio are set by the constructor and never change afterwards. Changing
    // the grade alone would leave the tuplet printing one ratio and playing another, so there is
    // no setter: a grade change is a remove plus an add, which re-derives both.
    private final TupletGrade grade;
    private final TupletNormalTime ratio;

    private static final ChangeHeading REPORT_HEADING = ChangeHeading.TUPLETS_REMOVED;

    private Tuplet(StaffElement anchorElement, StaffElement endElement, TupletGrade grade, TupletNormalTime ratio) {
        super(StaffElement.class, anchorElement, endElement);
        this.grade = grade;
        this.ratio = ratio;
    }

    /**
     * The map travels with the range because the beat at the anchor is read from it, and building it
     * walks every element of the song. Sites that share a song share one map.
     *
     * @param line     one of its song's lines
     * @param range    both of its indices are indices of {@code line}
     * @param tempoMap the map of {@code line}'s song, as the song is now
     */
    public record Site(Line line, ElementRange range, TempoMap tempoMap) {

        public static Site at(Line line, ElementRange range) {
            return new Site(line, range, TempoMap.from(line.getSong()));
        }
    }

    /**
     * A tempo change or a beat change never stands on a tuplet after its first element. On the first
     * element it takes effect where the tuplet starts, so a section can open with a tuplet at a new
     * tempo. An older file can hold a tuplet that breaks this rule.
     */
    static boolean forbidsMetronomeMarkAt(ElementRange tupletRange, int elementIndex) {
        return tupletRange.contains(elementIndex) && elementIndex != tupletRange.begin();
    }

    /**
     * For a tuplet whose ratio nobody stated. Built, not added: the line's span registry is
     * unchanged.
     */
    public static Spanning<Tuplet> spanning(Site site, TupletGrade grade, TupletValidator.Strictness strictness) {
        var context = TupletValidator.measure(site);

        return spanningFor(site, grade, TupletValidator.validate(context, grade, strictness));
    }

    /**
     * This is the form for a tuplet that already carries a ratio: one a file states, and one on
     * the clipboard.
     * <p>
     * The tuplet is built, not added: the line's span registry is unchanged. Adding it replaces
     * every tuplet it overlaps ({@link Displacement#REPLACE_OVERLAPPING}), and reports each.
     */
    public static Spanning<Tuplet> spanningStated(
        Site site, TupletGrade grade, TupletNormalTime stated, TupletValidator.Strictness strictness
    ) {
        var context = TupletValidator.measure(site);

        return spanningFor(site, grade, TupletValidator.validateStated(context, grade, stated, strictness));
    }

    private static Spanning<Tuplet> spanningFor(Site site, TupletGrade grade, TupletValidator.Result verdict) {
        return switch (verdict) {
            case TupletValidator.Result.Valid(var ratio) -> {
                var line = site.line();
                var range = site.range();
                var tuplet = new Tuplet(line.getElement(range.begin()), line.getElement(range.end()), grade, ratio);

                yield new Spanning.Spanned<>(tuplet, List.of());
            }

            case TupletValidator.Result.Invalid(var reason) ->
                new Spanning.Refused<>(reason, Spanning.Cause.RANGE, REPORT_HEADING);
        };
    }

    @Override
    protected Span<StaffElement> createCopy(StaffElement newAnchor, StaffElement newEnd) {
        return new Tuplet(newAnchor, newEnd, grade, ratio);
    }

    /**
     * Whether this tuplet's anchor draws an upward stem: a stemmed note whose stem points up.
     * An anchor with no stem to draw — a whole note, a rest — never does, whatever direction it
     * would answer. The one statement of the test every bracket edge and the number-only rule
     * read, so the drawn bracket, its reserved room and its hit region agree on which side of
     * the anchor the arm sits.
     *
     * @return {@code true} when the anchor is a stemmed note whose stem points up
     */
    public boolean anchorStemUp() {
        return getAnchorElement() instanceof NoteElement note
            && note.getType().isNoteWithStem()
            && note.direction().isUp();
    }

    /**
     * Returns true when only the number is drawn (no bracket): one beam covers the whole tuplet
     * and its anchor draws an upward stem ({@link #anchorStemUp}). A beam is a contiguous range,
     * so one beam that holds both the anchor and the end covers the tuplet; a tuplet under two
     * beams, one at each end, draws its bracket.
     *
     * @return {@code true} when the bracket is omitted and only the number is drawn
     */
    public boolean isNumberOnly() {
        return line().spanRegistry().sameBeamAt(requireAnchorElementIndex(), requireEndElementIndex())
            && anchorStemUp();
    }

    /**
     * Decides what happens to this tuplet when {@code change} lands. A tuplet is a rhythmic
     * claim about exactly the elements between its endpoints, so a change inside its bracket
     * that alters the group's time removes it, and every other change keeps it:
     * <ul>
     *   <li>An insertion after the anchor and no later than the end element removes it, unless
     *       the inserted element is a grace note, which adds no time. An insertion at the
     *       anchor's own index, or just past the end element, keeps it.</li>
     *   <li>A deletion that overlaps the bracket removes it, unless every element it deletes is
     *       a grace note strictly inside the bracket.</li>
     *   <li>A replacement removes it when a pair inside the bracket changes the group's time:
     *       one element of the pair is a duration element and the other is not, or the two
     *       differ in note value or in dot count. A note swapped for a rest of the same value
     *       and dots, or a rest for a note, keeps it, unless the bracket holds fewer than
     *       {@value #MIN_PITCHED_NOTES} pitched note once every pair of the replacement is
     *       applied.</li>
     *   <li>A modification of an element inside the bracket, endpoints included, removes it when
     *       it writes {@link ElementField#FERMATA}, because a fermata leaves the group's timing
     *       indefinite, or a field for which {@link ElementField#affectsDuration} holds.</li>
     * </ul>
     *
     * @param change the pending change, not yet applied to {@code change.line()}
     * @return a {@link SpanOutcome.Remove} whose reason is
     *     {@link TupletValidator.Reason#FERMATA} for a fermata written inside the group,
     *     {@link TupletValidator.Reason#ONLY_RESTS} for a replacement that leaves the bracket
     *     too few pitched notes, or {@link ChangeReason.General#TUPLET_INTERIOR_CHANGED} when
     *     {@code change}
     *     otherwise invalidates it; otherwise {@link SpanOutcome.Keep#INSTANCE}
     */
    @Override
    public SpanOutcome outcomeFor(ElementChange change) {
        var range = range();

        return switch (change) {
            case ElementChange.Insertion insertion -> interiorChangedWhen(
                range.begin() < insertion.index()
                    && insertion.index() <= range.end()
                    && !insertion.inserted().getType().isGraceNote());

            case ElementChange.Deletion deletion -> interiorChangedWhen(
                range.overlaps(deletion.range()) && !deletesOnlyInteriorGraceNotes(deletion, range));

            case ElementChange.Replacement replacement -> outcomeForReplacement(replacement, range);

            case ElementChange.Modification modification -> outcomeForModification(modification, range);
        };
    }

    private static SpanOutcome outcomeForReplacement(ElementChange.Replacement replacement, ElementRange range) {
        var line = replacement.line();
        var unbalanced = replacement.newElements().entrySet().stream()
            .anyMatch(pair -> range.contains(pair.getKey())
                && replacementUnbalances(line.getElement(pair.getKey()), pair.getValue()));

        if (unbalanced) {
            return new SpanOutcome.Remove(ChangeReason.General.TUPLET_INTERIOR_CHANGED);
        }

        // A replacement moves no element, so the bracket's range is the same in the projection.
        var holdsTooFewPitchedNotes = pitchedNoteCount(replacement.projectedElements(), range) < MIN_PITCHED_NOTES;

        return outcomeWhen(holdsTooFewPitchedNotes, TupletValidator.Reason.ONLY_RESTS);
    }

    private static SpanOutcome outcomeForModification(ElementChange.Modification modification, ElementRange range) {
        if (!range.contains(modification.index())) {
            return SpanOutcome.Keep.INSTANCE;
        }

        var fields = modification.fields();

        if (fields.contains(ElementField.FERMATA)) {
            return new SpanOutcome.Remove(TupletValidator.Reason.FERMATA);
        }

        return interiorChangedWhen(fields.stream().anyMatch(ElementField::affectsDuration));
    }

    private static SpanOutcome interiorChangedWhen(boolean invalidated) {
        return outcomeWhen(invalidated, ChangeReason.General.TUPLET_INTERIOR_CHANGED);
    }

    @Override
    protected ChangeHeading reportHeading() {
        return REPORT_HEADING;
    }

    private static boolean replacementUnbalances(StaffElement oldElement, StaffElement newElement) {
        var oldType = oldElement.getType();
        var newType = newElement.getType();
        var oldIsDuration = oldType.isDuration();

        if (oldIsDuration != newType.isDuration()) {
            return true;
        }

        return oldIsDuration
            && (oldType.noteValue() != newType.noteValue()
                || Dottable.dotsOf(oldElement) != Dottable.dotsOf(newElement));
    }

    private static boolean deletesOnlyInteriorGraceNotes(ElementChange.Deletion deletion, ElementRange range) {
        var deleted = deletion.range();

        return range.begin() < deleted.begin()
            && deleted.end() < range.end()
            && deletion.deletedElements().stream().allMatch(element -> element.getType().isGraceNote());
    }

    public TupletGrade getGrade() {
        return grade;
    }

    public TupletNormalTime getRatio() {
        return ratio;
    }

    /**
     * Scales a written duration inside this tuplet to the time it is performed in:
     * {@code writtenTicks × normalNotes ÷ grade}, where {@code normalNotes} is
     * {@code getRatio().normalNotes()} and {@code grade} is {@code getGrade().number()}.
     *
     * <p>The two callers need different roundings, which is why the caller names one:
     * <ul>
     *   <li>MusicXML export passes {@link RoundingMode#UNNECESSARY}. Its tick base is chosen so
     *       that every duration the validator accepts scales exactly, so an inexact result means
     *       the tick base is wrong, and the exception surfaces that instead of writing a duration
     *       that is off.</li>
     *   <li>MIDI playback passes {@link RoundingMode#HALF_UP}. Its tick base cannot divide by
     *       every grade, so it scales each offset measured from the tuplet's anchor and rounds it
     *       to the nearest tick; rounding the offset rather than each note's duration keeps every
     *       note within half a tick of its exact time, with no drift across the group.</li>
     * </ul>
     *
     * @param writtenTicks the written duration or offset to scale, at least zero, in any tick base
     * @param rounding     how to round a result that is not a whole number of ticks
     * @return the performed duration, in the same tick base as {@code writtenTicks}
     * @throws ArithmeticException when {@code rounding} is {@link RoundingMode#UNNECESSARY} and the
     *     result is not a whole number of ticks, or when the scaled value does not fit in a
     *     {@code long}
     */
    public long performedTicks(long writtenTicks, RoundingMode rounding) {
        var scaled = BigDecimal.valueOf(writtenTicks).multiply(BigDecimal.valueOf(ratio.normalNotes()));

        return scaled.divide(BigDecimal.valueOf(grade.number()), 0, rounding).longValueExact();
    }

    /**
     * Two groupings cannot both claim the same notes' time.
     */
    @Override
    protected Displacement displacement() {
        return Displacement.REPLACE_OVERLAPPING;
    }
}
