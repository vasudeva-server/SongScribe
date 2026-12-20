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
import java.util.EnumSet;
import java.util.List;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.StaffElementRun.ElementRange;

/**
 * Decides whether a span of elements can carry a tuplet of a given printed number, and
 * derives the ratio that number stands for.
 *
 * <p>A tuplet means <em>N</em> notes in the time of <em>M</em> notes of written value <em>V</em>.
 * Only <em>N</em> comes from outside; <em>V</em> is {@code S / N} for the span's summed written
 * duration <em>S</em>, never the gcd of the durations (which would renumber a quarter plus two
 * eighths under a 3 into a sextuplet), and <em>M</em> is derived from <em>V</em> and the beat.
 *
 * <p>Written duration comes from {@link StaffElement#writtenDuration()}, never
 * {@code getDuration()}, which inflates a fermata; a span with a fermata is excluded outright, so
 * playback and validation sum the same values.
 *
 * <p>A power-of-two <em>N</em>/<em>M</em> is redundancy, a renotation rather than a re-timing.
 * Redundancy is a property of the derivation: a derived <em>M</em> that says nothing drops the
 * tuplet, while a stated <em>M</em> that is otherwise valid is kept even if unconventional.
 * {@link #validateStated} is the path for a stated ratio, {@link #validate} for a derived one.
 *
 * <p>A {@link TempoMap} is built for one song, so judging many tuplets of one song goes through
 * {@link #sitesFrom}, which gives one map to every site of the run.
 */
public final class TupletValidator {

    private static final int MAX_BEAT_MULTIPLE = 8;

    private static final int SHORTEST_SPAN_TICKS = NoteValue.THIRTY_SECOND.ticks();

    private TupletValidator() {
    }

    /**
     * The rules on a tempo change or a beat change, and on a bar or a breath mark inside the span,
     * hold under {@link #STRICT} only. A span begins and ends on a note or a rest, never a grace
     * note, under either.
     */
    public enum Strictness {

        STRICT,

        /** For loading: an existing document is not improved by dropping a tuplet. */
        LENIENT
    }

    public enum Reason implements ChangeReason {
        EMPTY_SPAN(Strings.REPORT_REASON_EMPTY_SPAN),
        NOT_DIVISIBLE(Strings.REPORT_REASON_NOT_DIVISIBLE),
        SHARE_NOT_NOTATABLE(Strings.REPORT_REASON_NOT_NOTATABLE),
        STATED_VALUE_MISMATCH(Strings.REPORT_REASON_STATED_VALUE_MISMATCH),
        NUMBER_EQUALS_NORMAL_NOTES(Strings.REPORT_REASON_NUMBER_EQUALS_NORMAL_NOTES),
        NO_CONVENTIONAL_SPAN(Strings.REPORT_REASON_NO_CONVENTIONAL_SPAN),
        POWER_OF_TWO_RATIO(Strings.REPORT_REASON_POWER_OF_TWO),
        FERMATA(Strings.REPORT_REASON_FERMATA),
        METRONOME_MARK(Strings.REPORT_REASON_TUPLET_METRONOME_MARK),
        BAR_OR_BREATH_MARK(Strings.REPORT_REASON_TUPLET_BAR_OR_BREATH_MARK),
        EDGE_IS_NOT_A_NOTE_OR_REST(Strings.REPORT_REASON_TUPLET_EDGE_NOT_NOTE_OR_REST),
        ONLY_RESTS(Strings.REPORT_REASON_TUPLET_ONLY_RESTS);

        private final String key;

        Reason(String key) {
            this.key = key;
        }

        @Override
        public String text() {
            return Strings.get(key);
        }
    }

    enum PlacementFault {
        FERMATA,
        METRONOME_MARK,
        BAR_OR_BREATH_MARK,

        /**
         * A tuplet begins and ends on a note or a rest, never a grace note, under either
         * strictness, because a tuplet's two brackets are written on the notes and rests that
         * it re-times.
         */
        EDGE_IS_NOT_A_NOTE_OR_REST;

        private Reason reason() {
            return switch (this) {
                case FERMATA -> Reason.FERMATA;
                case METRONOME_MARK -> Reason.METRONOME_MARK;
                case BAR_OR_BREATH_MARK -> Reason.BAR_OR_BREATH_MARK;
                case EDGE_IS_NOT_A_NOTE_OR_REST -> Reason.EDGE_IS_NOT_A_NOTE_OR_REST;
            };
        }
    }

    sealed interface Result {

        record Valid(TupletNormalTime ratio) implements Result {
        }

        record Invalid(Reason reason) implements Result {
        }
    }

    /**
     * @param writtenTicks S, the summed written duration of the span's non-grace elements
     * @param beat         B, the beat in effect at the span's anchor, including a beat the
     *                     anchor itself defines
     */
    record SpanContext(
        int writtenTicks, BeatUnit beat, boolean holdsPitchedNote, Set<PlacementFault> placementFaults
    ) {

        SpanContext {
            placementFaults = Set.copyOf(placementFaults);
        }
    }

    static SpanContext measure(Tuplet.Site site) {
        var line = site.line();
        var range = site.range();
        var beat = site.tempoMap().beatAt(new ElementLocation(line.index(), range.begin()));
        var measure = new SpanMeasure(range, beat);

        for (var index = range.begin(); index <= range.end(); index++) {
            measure.add(line.getElement(index), index);
        }

        return measure.context(Span.pitchedNoteCount(line.getElements(), range) >= Tuplet.MIN_PITCHED_NOTES);
    }

    /**
     * Judges a span for a tuplet of {@code grade} whose ratio is derived here.
     *
     * <p>The checks run in this order, and the first that fails is the answer: the span holds
     * some written duration; it divides into N equal parts; the share is a notatable value; no
     * element carries a fermata; each end of the span is a note or a rest, not a grace note;
     * the span holds at least {@value Tuplet#MIN_PITCHED_NOTES} pitched note; under
     * {@link Strictness#STRICT} only, no tempo change or beat change stands after the anchor, and
     * no bar or breath mark stands strictly inside the span; the beat offers a conventional span
     * for M; and N / M is not a power of two.
     *
     * <p>The conventional span and the power of two hold under both strictnesses, because a
     * derived M that lands nowhere conventional, or on a power-of-two ratio, means the printed
     * number states nothing to preserve. A ratio a file states is judged by
     * {@link #validateStated}, which applies neither.
     *
     * @param context    the span as measured by {@link #measure}
     * @param grade      N, the printed tuplet number
     * @param strictness how much of the rule set to enforce
     * @return a valid result carrying the derived M and V, or the reason of the first check
     *     that failed
     */
    static Result validate(SpanContext context, TupletGrade grade, Strictness strictness) {
        var divisionFailure = divisionFailure(context.writtenTicks(), grade);

        if (divisionFailure != null) {
            return invalid(divisionFailure);
        }

        var noteValueTicks = context.writtenTicks() / grade.number();
        var noteValue = NotatableValue.withTicks(noteValueTicks);

        if (noteValue == null) {
            return invalid(Reason.SHARE_NOT_NOTATABLE);
        }

        var contentFailure = contentFailure(context, strictness);

        if (contentFailure != null) {
            return invalid(contentFailure);
        }

        var beat = context.beat();
        var spans = conventionalSpans(noteValue, beat);
        var normalNotes = chooseNormalNotes(spans, grade, beat);

        if (normalNotes == null) {
            return invalid(Reason.NO_CONVENTIONAL_SPAN);
        }

        var actualNotes = grade.number();

        if (actualNotes % normalNotes == 0 && isPowerOfTwo(actualNotes / normalNotes)) {
            return invalid(Reason.POWER_OF_TWO_RATIO);
        }

        return new Result.Valid(new TupletNormalTime(normalNotes, noteValue));
    }

    /**
     * Judges a span for a tuplet of {@code grade} that already carries a ratio — read from a
     * file that stated one, or travelling on the clipboard — rather than one to be derived here.
     *
     * <p>The stated M is accepted without the conventional-span or redundancy test: a
     * document that explicitly says 3:2 is asking for a real re-timing, and redundancy is a
     * property of the derivation rather than of the tuplet. What is still checked is that
     * the ratio is self-consistent — the stated V must equal {@code S / N} — and that the
     * span's contents and placement do not break it. Under {@link Strictness#STRICT} the placement
     * check includes the metronome mark and the bar or breath mark, which is what makes a
     * paste drop a tuplet the destination genuinely splits while leaving one it merely would
     * not have derived alone.
     *
     * <p>The checks run in this order, and the first that fails is the answer: N differs from
     * the stated M; the span holds some written duration; it divides into N equal parts; the
     * share equals the stated V; no element carries a fermata; each end of the span is a note or a
     * rest, not a grace note; the span holds at least {@value Tuplet#MIN_PITCHED_NOTES} pitched
     * note; and under {@link Strictness#STRICT} only, no tempo change or beat change stands after
     * the anchor, and no bar or breath mark stands strictly inside the span.
     *
     * @param context    the span as measured by {@link #measure}
     * @param grade      N, as stated
     * @param stated     M and V, as stated
     * @param strictness how much of the placement rule set to enforce
     * @return a valid result echoing the stated ratio, or the reason of the first check that
     *     failed
     */
    static Result validateStated(
        SpanContext context, TupletGrade grade, TupletNormalTime stated, Strictness strictness
    ) {
        if (grade.number() == stated.normalNotes()) {
            return invalid(Reason.NUMBER_EQUALS_NORMAL_NOTES);
        }

        var divisionFailure = divisionFailure(context.writtenTicks(), grade);

        if (divisionFailure != null) {
            return invalid(divisionFailure);
        }

        if (context.writtenTicks() / grade.number() != stated.noteValue().ticks()) {
            return invalid(Reason.STATED_VALUE_MISMATCH);
        }

        var contentFailure = contentFailure(context, strictness);

        if (contentFailure != null) {
            return invalid(contentFailure);
        }

        return new Result.Valid(stated);
    }

    private static @Nullable Reason divisionFailure(int writtenTicks, TupletGrade grade) {
        if (writtenTicks == 0) {
            return Reason.EMPTY_SPAN;
        }

        if (writtenTicks % grade.number() != 0) {
            return Reason.NOT_DIVISIBLE;
        }

        return null;
    }

    private static @Nullable Reason contentFailure(SpanContext context, Strictness strictness) {
        var faults = context.placementFaults();

        if (faults.contains(PlacementFault.FERMATA)) {
            return PlacementFault.FERMATA.reason();
        }

        if (faults.contains(PlacementFault.EDGE_IS_NOT_A_NOTE_OR_REST)) {
            return PlacementFault.EDGE_IS_NOT_A_NOTE_OR_REST.reason();
        }

        if (!context.holdsPitchedNote()) {
            return Reason.ONLY_RESTS;
        }

        if (strictness != Strictness.STRICT) {
            return null;
        }

        if (faults.contains(PlacementFault.METRONOME_MARK)) {
            return PlacementFault.METRONOME_MARK.reason();
        }

        if (faults.contains(PlacementFault.BAR_OR_BREATH_MARK)) {
            return PlacementFault.BAR_OR_BREATH_MARK.reason();
        }

        return null;
    }

    /**
     * @param endIndex in the anchor's line, at or after the anchor
     */
    public record Anchored<T>(T tuplet, int endIndex) {}

    @FunctionalInterface
    public interface AnchoredTuplets<T> {

        /**
         * @return every tuplet anchored at that element, in the order in which {@link #sitesFrom}
         *     is to give their sites; empty when there is none
         */
        List<Anchored<T>> anchoredAt(Line line, int index);
    }

    public record Sited<T>(T tuplet, Tuplet.Site site) {}

    /**
     * Pass the song's first element to cover the whole song.
     *
     * @param from must exist in {@code song}
     */
    public static <T> List<Sited<T>> sitesFrom(
        Song song, ElementLocation from, AnchoredTuplets<T> tuplets
    ) {
        var sited = new ArrayList<Sited<T>>();
        var tempoMap = TempoMap.from(song);
        var firstIndex = from.elementIndex();

        for (var lineIndex = from.lineIndex(); lineIndex < song.lineCount(); lineIndex++) {
            var line = song.getLine(lineIndex);

            for (var index = firstIndex; index < line.elementCount(); index++) {
                for (var anchored : tuplets.anchoredAt(line, index)) {
                    var range = new ElementRange(index, anchored.endIndex());
                    var site = new Tuplet.Site(line, range, tempoMap);
                    sited.add(new Sited<>(anchored.tuplet(), site));
                }
            }

            firstIndex = 0;
        }

        return sited;
    }

    private static final class SpanMeasure {

        private final ElementRange span;
        private final BeatUnit beat;
        private final EnumSet<PlacementFault> placementFaults = EnumSet.noneOf(PlacementFault.class);
        private int writtenTicks = 0;

        private SpanMeasure(ElementRange span, BeatUnit beat) {
            this.span = span;
            this.beat = beat;
        }

        private void add(StaffElement element, int index) {
            if (Tuplet.forbidsMetronomeMarkAt(span, index)
                && element.findAttachment(AttachmentKind.METRONOME) != null) {
                placementFaults.add(PlacementFault.METRONOME_MARK);
            }

            var type = element.getType();

            if (!type.isGraceNote()) {
                writtenTicks += element.writtenDuration();
            }

            if (element.findAttachment(AttachmentKind.FERMATA) != null) {
                placementFaults.add(PlacementFault.FERMATA);
            }

            var isAtEnd = index == span.begin() || index == span.end();

            if (isAtEnd && !type.isDuration()) {
                placementFaults.add(PlacementFault.EDGE_IS_NOT_A_NOTE_OR_REST);
            } else if (type.isBar() || type.isBreathMark()) {
                placementFaults.add(PlacementFault.BAR_OR_BREATH_MARK);
            }
        }

        private SpanContext context(boolean holdsPitchedNote) {
            return new SpanContext(writtenTicks, beat, holdsPitchedNote, placementFaults);
        }
    }

    /**
     * A span of a single V-unit is excluded, which makes a compound duplet infer 2:3 rather than
     * the meaningless 2:1.
     */
    private static NavigableSet<Integer> conventionalSpans(NotatableValue noteValue, BeatUnit beat) {
        var spans = new TreeSet<Integer>();
        var beatTicks = beat.ticks();

        for (var ticks = beat.binaryDivisionRootTicks(); ticks >= SHORTEST_SPAN_TICKS; ticks /= 2) {
            addSpan(spans, ticks, noteValue);
        }

        for (var multiple = 1; multiple <= MAX_BEAT_MULTIPLE; multiple *= 2) {
            addSpan(spans, beatTicks * multiple, noteValue);
        }

        return spans;
    }

    private static void addSpan(NavigableSet<? super Integer> spans, int spanTicks, NotatableValue noteValue) {
        var noteValueTicks = noteValue.ticks();

        if (spanTicks % noteValueTicks != 0) {
            return;
        }

        var units = spanTicks / noteValueTicks;

        if (units > 1) {
            spans.add(units);
        }
    }

    /**
     * The fallback to the smallest span above N, for a compound-beat duplet, is deliberately not
     * widened under {@link Strictness#LENIENT}: widening would invent a re-timing nobody wrote
     * (three quavers under a dotted-crotchet beat would load as 3:6 and play at half speed).
     *
     * @return null when the beat offers no span at all
     */
    private static @Nullable Integer chooseNormalNotes(
        NavigableSet<Integer> spans, TupletGrade grade, BeatUnit beat
    ) {
        var below = spans.lower(grade.number());

        if (below != null) {
            return below;
        }

        if (beat.dotted() && grade == TupletGrade.DUPLET) {
            return spans.higher(grade.number());
        }

        return null;
    }

    private static boolean isPowerOfTwo(int value) {
        return value > 0 && (value & (value - 1)) == 0;
    }

    private static Result invalid(Reason reason) {
        return new Result.Invalid(reason);
    }
}
