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
import java.util.EnumSet;
import java.util.List;

/**
 * Decides which spans survive a paste: the spans of the line that the paste lands inside of, and
 * the copied spans.
 *
 * <p>A reconciliation is for one paste into one line: {@link #reconcile} reads the line before the
 * paste changes it, and {@link #settle} reads it after the fragment's elements are in.
 *
 * <p>A paste never stops because of a span, and every span that it leaves out is in the paste's
 * report.
 *
 * <p>A paste lands inside a span that begins before the paste and ends after it. A replaced range
 * that only clips a group at its edge does not count. What such a span and the copied spans become
 * depends on the kind:
 *
 * <table border="1">
 *   <caption>What a paste inside a span leaves, by the kind of the span</caption>
 *   <tr><th>Kind</th><th>Span of the line</th><th>Copied spans of the kind</th></tr>
 *   <tr><td>{@link Tuplet}</td><td>removed</td><td>tuplets dropped</td></tr>
 *   <tr><td>{@link Beam}</td><td>removed</td><td>beams dropped</td></tr>
 *   <tr><td>{@link Trill}</td><td>removed</td><td>kept</td></tr>
 *   <tr><td>{@link Hairpin}</td><td colspan="2">by type — see below</td></tr>
 *   <tr><td>{@link Ending}</td><td>kept</td><td>endings dropped</td></tr>
 * </table>
 *
 * <p><b>Hairpins go by type.</b> A hairpin of the line stays, and is widened by the insertion,
 * unless the fragment holds a hairpin of a different type. Then the hairpin of the line is removed
 * and the copied ones stay, because a diminuendo inside a crescendo is a contradiction that no
 * widening can fix. Otherwise the copied hairpin is dropped as redundant. A paste that only meets a
 * hairpin at its edge is not refused: hairpins of one type join, as when the user draws one flush
 * against another, and different types stand side by side.
 *
 * <p>An ending of the line is not removed here, and the copied one is dropped, because an ending
 * inside another is never valid.
 *
 * <p>A tuplet is judged with its own ratio, not with one worked out again from the destination's
 * beat. A tie is not a span.
 */
final class PasteSpanReconciliation {

    /**
     * The copied spans, by what a span of the line that the paste lands inside of leaves of them.
     */
    private record CopiedSpans(List<Span<?>> kept, List<Span<?>> dropped) {

        CopiedSpans {
            kept = List.copyOf(kept);
            dropped = List.copyOf(dropped);
        }
    }

    private final Line line;
    private final List<Span<?>> targetSpansToRemove;
    private final CopiedSpans copiedSpans;

    private PasteSpanReconciliation(Line line, List<Span<?>> targetSpansToRemove, CopiedSpans copiedSpans) {
        this.line = line;
        this.targetSpansToRemove = List.copyOf(targetSpansToRemove);
        this.copiedSpans = copiedSpans;
    }

    List<Span<?>> targetSpansToRemove() {
        return targetSpansToRemove;
    }

    /**
     * The copied spans that no span of the line keeps out. {@link #settle} can still refuse one of them
     * at its place.
     */
    List<Span<?>> copiedSpansToLand() {
        return copiedSpans.kept();
    }

    /**
     * What becomes of the fragment's spans.
     *
     * @param spansToAdd in the fragment's order; none of them is on a line yet
     */
    public record Settlement(List<Span<?>> spansToAdd, List<RecordedChange> reports) {

        public Settlement {
            spansToAdd = List.copyOf(spansToAdd);
            reports = List.copyOf(reports);
        }
    }

    /**
     * For a paste with no element to land: it lands inside no span, and it has no copied span.
     */
    static PasteSpanReconciliation ofDeletion(Line line) {
        return new PasteSpanReconciliation(line, List.of(), new CopiedSpans(List.of(), List.of()));
    }

    /**
     * Call this on the line before the paste changes it, because {@code target} holds indices of
     * that line.
     *
     * @param fragmentSpans the spans of the clones that are to land
     * @invariant {@link #targetSpansToRemove} holds the spans of {@code line} that the paste lands
     *     inside of and whose kind does not survive that, and no other span
     * @effects none; {@code line} and its span registry are unchanged
     */
    static PasteSpanReconciliation reconcile(
        Line line,
        StaffElementRun.InsertionTarget target,
        List<Span<?>> fragmentSpans
    ) {
        var toRemove = new ArrayList<Span<?>>();
        var dropTuplets = false;
        var dropBeams = false;
        var dropEndings = false;

        // Hairpin kinds whose straddled destination hairpin survives, and which the
        // fragment therefore must not also contribute.
        var keptStraddledHairpinKinds = EnumSet.noneOf(Hairpin.Kind.class);

        for (var span : line.spanRegistry().findSpans(Span.straddling(target))) {
            switch (span) {
                case Tuplet tuplet -> {
                    toRemove.add(tuplet);
                    dropTuplets = true;
                }
                case Beam beam -> {
                    toRemove.add(beam);
                    dropBeams = true;
                }
                case Trill trill -> toRemove.add(trill);
                case Hairpin hairpin -> {
                    if (fragmentContradictsHairpin(fragmentSpans, hairpin)) {
                        toRemove.add(hairpin);
                    } else {
                        keptStraddledHairpinKinds.add(hairpin.getKind());
                    }
                }
                case Ending ignored -> dropEndings = true;
            }
        }

        var keptFragmentSpans = new ArrayList<Span<?>>(fragmentSpans.size());
        var droppedFragmentSpans = new ArrayList<Span<?>>();

        for (var span : fragmentSpans) {
            var dropped = switch (span) {
                case Tuplet _ -> dropTuplets;
                case Beam _ -> dropBeams;
                case Ending _ -> dropEndings;
                case Trill _ -> false;
                case Hairpin hairpin -> keptStraddledHairpinKinds.contains(hairpin.getKind());
            };

            if (dropped) {
                droppedFragmentSpans.add(span);
            } else {
                keptFragmentSpans.add(span);
            }
        }

        return new PasteSpanReconciliation(
            line, toRemove, new CopiedSpans(keptFragmentSpans, droppedFragmentSpans));
    }

    /**
     * Call this after the fragment's elements are on the line and before any fragment span is added.
     *
     * @invariant each fragment span given to {@link #reconcile} contributes either one span to
     *     {@link Settlement#spansToAdd} or one entry to {@link Settlement#reports}, never both
     * @invariant each returned span is the one that creating it by hand there would give, with the
     *     adjustments the user made to the copied span
     * @invariant the entry of a span that is dropped because of the span the paste lands inside of
     *     has the reason {@link ChangeReason.General#PASTE_FRAGMENT_DROPPED}
     * @invariant the entry of a refused span has the reason that creating it by hand there would
     *     give
     * @effects none; the line and its span registry are unchanged
     */
    Settlement settle() {
        var kept = copiedSpans.kept();
        var spansToAdd = new ArrayList<Span<?>>(kept.size());
        var reports = new ArrayList<RecordedChange>();
        var song = line.getSong();
        var sections = RepeatSections.from(song);
        var tempoMap = TempoMap.from(song);

        for (var dropped : copiedSpans.dropped()) {
            reports.add(dropped.entry(ChangeReason.General.PASTE_FRAGMENT_DROPPED));
        }

        for (var span : kept) {
            switch (span) {
                case Tuplet tuplet -> settleWith(tuplet, Tuplet.spanningStated(
                    new Tuplet.Site(line, tuplet.range(), tempoMap), tuplet.getGrade(), tuplet.getRatio(),
                    TupletValidator.Strictness.STRICT), spansToAdd, reports);
                case Beam beam -> settleWith(beam, Beam.spanning(line, beam.range()), spansToAdd, reports);
                case Ending ending -> settleWith(
                    ending, Ending.spanning(line, ending.range(), sections), spansToAdd, reports);
                case Hairpin hairpin -> settleWith(
                    hairpin, Hairpin.spanning(line, hairpin.getKind(), hairpin.range()), spansToAdd, reports);
                case Trill trill -> settleWith(trill, Trill.spanning(line, trill.range()), spansToAdd, reports);
            }
        }

        return new Settlement(spansToAdd, reports);
    }

    private static <E extends StaffElement, S extends Span<E>> void settleWith(
        S fragmentSpan,
        Spanning<S> answer,
        List<Span<?>> spansToAdd,
        List<RecordedChange> reports
    ) {
        switch (answer) {
            case Spanning.Spanned<S>(var spanned, var ignored) -> {
                spanned.copyBaseStateFrom(fragmentSpan);
                spansToAdd.add(spanned);
            }
            case Spanning.Refused<S> refused -> reports.add(fragmentSpan.entry(refused.reason()));
        }
    }

    private static boolean fragmentContradictsHairpin(
        List<Span<?>> fragmentSpans,
        Hairpin hairpin
    ) {
        for (var span : fragmentSpans) {
            if (span instanceof Hairpin fragmentHairpin
                    && fragmentHairpin.getKind() != hairpin.getKind()) {
                return true;
            }
        }

        return false;
    }
}
