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

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Beam;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Spanning;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Tie;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.dom.TupletValidator;

/**
 * What a run of elements on a line may become.
 * <p>
 * Every answer is a pure function of {@code (line, begin, end)}; none reads or writes what is
 * currently selected.
 */
public final class RangeQueries {

    private static final int TIE_SELECTION_SIZE_BOUNDARY = 1;

    private static final int TIE_SELECTION_SIZE_WITHOUT_SEPARATOR = 2;

    private static final int TIE_SELECTION_SIZE_WITH_SEPARATOR = 3;

    private static final int GLISSANDO_SELECTION_SIZE_SOURCE_AND_TARGET = 2;

    private static final int GLISSANDO_SELECTION_SIZE_TARGET_ONLY = 1;

    private RangeQueries() {}

    public static boolean canChangeTempo(ElementRangeInLine range) {
        return range.range().size() == 1 && range.line().takesTempoChangeAt(range.range().begin());
    }

    public static boolean canChangeBeat(ElementRangeInLine range) {
        return range.range().size() == 1 && range.line().takesBeatChangeAt(range.range().begin());
    }

    /**
     * The tie across an edge of {@code line} that the note at {@code index} can take part in. The
     * tie in from the previous line comes first: it is the answer when {@code index} is the line's
     * first element that is not a legal tie separator, and that tie holds. Otherwise the answer is
     * the tie out to the next line, when {@code index} is the line's last such element and that
     * tie holds. A tie holds when {@link Tie#judge} gives {@link Tie.Judgment.Holds} for its
     * anchor.
     *
     * @return {@code null} when the element at {@code index} is not a note, or neither tie holds
     */
    public static @Nullable Tie boundaryTieAt(Line line, int index) {
        if (!(line.getElement(index) instanceof NoteElement note)) {
            return null;
        }

        var entryIndex = line.firstNonTieSeparatorIndexFrom(0);
        var exitIndex = line.lastNonTieSeparatorIndexBefore(line.elementCount());

        // On a one-note line the note is both entry and exit, so a refused incoming tie still
        // leaves the outgoing one to try.
        if (entryIndex != null && index == entryIndex && !line.isFirst()) {
            var incoming = holdingTie(Tie.endingOn(note));

            if (incoming != null) {
                return incoming;
            }
        }

        if (exitIndex != null && index == exitIndex && !line.isLast()) {
            return holdingTie(Tie.startingOn(note));
        }

        return null;
    }

    /** @return {@code null} when {@code candidate} is null or its tie does not hold */
    private static @Nullable Tie holdingTie(@Nullable Tie candidate) {
        return candidate != null && Tie.judge(candidate.anchor()) instanceof Tie.Judgment.Holds ? candidate : null;
    }

    public sealed interface BeamToggle {

        /** @param beam built by {@link Beam#spanning}, not yet added to its line */
        record Add(Beam beam) implements BeamToggle {}

        record Remove(Beam beam) implements BeamToggle {}

        record Ineligible() implements BeamToggle {}
    }

    public static BeamToggle beamToggle(ElementRangeInLine range) {
        var line = range.line();
        var joined = line.nonGraceRange(range.range());

        if (joined == null || !(Beam.spanning(line, joined) instanceof Spanning.Spanned<Beam>(var beam, var _))) {
            return new BeamToggle.Ineligible();
        }

        // Looked up rather than asked via LineSpans.sameBeamAt: the removal needs the beam
        // itself.
        var spans = line.spanRegistry();
        var beginBeam = spans.findBeamAt(joined.begin());

        //noinspection ObjectEquality
        if (beginBeam != null && beginBeam == spans.findBeamAt(joined.end())) {
            return new BeamToggle.Remove(beginBeam);
        }

        return new BeamToggle.Add(beam);
    }

    public static boolean canToggleBeaming(ElementRangeInLine elementRange) {
        return !(beamToggle(elementRange) instanceof BeamToggle.Ineligible);
    }

    /**
     * Whether the tie toggle can add or remove a tie for {@code range}. A selection of two or
     * three elements is accepted when its first element is the anchor of a tie that holds
     * ({@link Tie#judge} gives {@link Tie.Judgment.Holds}), that tie ends on its last element, and
     * no beam holds both notes of that tie. A single selected element is accepted when
     * {@link #boundaryTieAt} gives a tie for it. Every other selection is refused.
     */
    public static boolean canToggleTie(ElementRangeInLine range) {
        return !(tieToggle(range) instanceof TieToggle.Ineligible);
    }

    /** What the tie toggle does. */
    public sealed interface TieToggle {

        /**
         * @param anchor the note that the new tie starts on; its line can be the line before the
         *               selected one
         */
        record Add(NoteElement anchor) implements TieToggle {}

        /**
         * @param anchor the note whose tie goes; its line can be the line before the selected one
         */
        record Remove(NoteElement anchor) implements TieToggle {}

        record Ineligible() implements TieToggle {}
    }

    /** What the tie toggle does for {@code range}, which {@link #canToggleTie} describes. */
    public static TieToggle tieToggle(ElementRangeInLine range) {
        var line = range.line();
        var bounds = range.range();
        var selectionSize = bounds.size();

        if (selectionSize == TIE_SELECTION_SIZE_BOUNDARY) {
            var boundaryTie = boundaryTieAt(line, bounds.begin());

            return boundaryTie != null ? toggleOf(boundaryTie) : new TieToggle.Ineligible();
        }

        if (selectionSize != TIE_SELECTION_SIZE_WITHOUT_SEPARATOR
            && selectionSize != TIE_SELECTION_SIZE_WITH_SEPARATOR) {
            return new TieToggle.Ineligible();
        }

        if (!(line.getElement(bounds.begin()) instanceof NoteElement anchorNote)) {
            return new TieToggle.Ineligible();
        }

        //noinspection ObjectEquality
        if (!(Tie.judge(anchorNote) instanceof Tie.Judgment.Holds(var tie))
            || tie.end() != line.getElement(bounds.end())
            || tie.beamHoldingBoth() != null) {
            return new TieToggle.Ineligible();
        }

        return toggleOf(tie);
    }

    /**
     * The toggle of the tie that ends on the element at {@code index}. Grace notes are not
     * transparent here, unlike for beams: they are refused at either endpoint and are not a legal
     * separator. A tie into the next line is never taken.
     *
     * @param index an index of {@code line}
     */
    public static TieToggle tieToggleWithPredecessor(Line line, int index) {
        var adjacent = tieToggleEndingAt(line, index, TIE_SELECTION_SIZE_WITHOUT_SEPARATOR);

        if (!(adjacent instanceof TieToggle.Ineligible)) {
            return adjacent;
        }

        var separated = tieToggleEndingAt(line, index, TIE_SELECTION_SIZE_WITH_SEPARATOR);

        if (!(separated instanceof TieToggle.Ineligible)) {
            return separated;
        }

        var boundaryTie = boundaryTieAt(line, index);

        //noinspection ObjectEquality
        return boundaryTie != null && boundaryTie.end() == line.getElement(index)
            ? toggleOf(boundaryTie)
            : new TieToggle.Ineligible();
    }

    private static TieToggle tieToggleEndingAt(Line line, int index, int size) {
        var begin = index - (size - 1);

        if (begin < 0) {
            return new TieToggle.Ineligible();
        }

        return tieToggle(new ElementRangeInLine(line, new ElementRange(begin, index)));
    }

    /** Decided over the two notes, so a chained same-line tie is never mistaken for a boundary tie. */
    private static TieToggle toggleOf(Tie tie) {
        var anchor = tie.anchor();

        return anchor.isTiedTo(tie.end()) ? new TieToggle.Remove(anchor) : new TieToggle.Add(anchor);
    }

    /**
     * {@code null} when the range is ineligible. A single selected element is read as the
     * glissando's target (its source is the element before it), a pair as source and target in
     * order. Removing an existing glissando is never blocked.
     */
    public static @Nullable Integer glissandoSourceIndex(ElementRangeInLine range) {
        var line = range.line();
        var bounds = range.range();
        int sourceIndex;

        if (bounds.size() == GLISSANDO_SELECTION_SIZE_TARGET_ONLY) {
            sourceIndex = bounds.begin() - 1;
        } else if (bounds.size() == GLISSANDO_SELECTION_SIZE_SOURCE_AND_TARGET) {
            sourceIndex = bounds.begin();
        } else {
            return null;
        }

        if (sourceIndex < 0) {
            return null;
        }

        var sourceElement = line.getElement(sourceIndex);

        // Removal answers before any add-only gate runs.
        if (sourceElement instanceof NoteElement sourceNote && sourceNote.hasGlissando()) {
            return sourceIndex;
        }

        if (!sourceElement.getType().isPitchedNote()
            || !line.getElement(sourceIndex + 1).getType().isPitchedNote()) {
            return null;
        }

        return line.isSamePitchAsFollower(sourceIndex) ? null : sourceIndex;
    }

    public static boolean canToggleGlissando(ElementRangeInLine range) {
        return glissandoSourceIndex(range) != null;
    }

    /**
     * Includes any element that already carries a fall, whatever its type, so one from a
     * MusicXML import can still be toggled off.
     */
    public static int[] fallIndices(ElementRangeInLine range) {
        var line = range.line();
        var bounds = range.range();

        return IntStream.rangeClosed(bounds.begin(), bounds.end())
            .filter(i -> line.getElement(i) instanceof NoteElement note
                && (note.hasFall() || note.getType().isPitchedNote()))
            .toArray();
    }

    public static boolean canToggleFall(ElementRangeInLine range) {
        return fallIndices(range).length > 0;
    }

    /**
     * How the site of a new tuplet meets the tuplets already there. A tuplet never begins or
     * ends on a grace note, so the site spans the first to the last non-grace element of the
     * selection.
     */
    public sealed interface TupletOverlap {

        /** Every selected element is a grace note. */
        record NoSite() implements TupletOverlap {}

        record NoTuplet(Tuplet.Site site) implements TupletOverlap {}

        record Covers(Tuplet.Site site, Tuplet tuplet) implements TupletOverlap {}

        /** @param tuplet the tuplet of the first range element that belongs to one */
        record PartlyInside(Tuplet tuplet) implements TupletOverlap {}
    }

    public static TupletOverlap tupletOverlap(ElementRangeInLine elementRange) {
        var line = elementRange.line();
        var grouped = line.nonGraceRange(elementRange.range());

        return (grouped != null) ? overlapAt(Tuplet.Site.at(line, grouped)) : new TupletOverlap.NoSite();
    }

    private static TupletOverlap overlapAt(Tuplet.Site site) {
        var line = site.line();
        var range = site.range();
        var spans = line.spanRegistry();

        for (var i = range.begin(); i <= range.end(); i++) {
            if (line.getElement(i).getType().isGraceNote()) {
                continue;
            }

            var tuplet = spans.findTupletAt(i);

            if (tuplet != null) {
                return tuplet.range().equals(range)
                    ? new TupletOverlap.Covers(site, tuplet)
                    : new TupletOverlap.PartlyInside(tuplet);
            }
        }

        return new TupletOverlap.NoTuplet(site);
    }

    /**
     * A grade is offered only when {@link Tuplet#spanning} accepts it under
     * {@link TupletValidator.Strictness#STRICT}, the judgment the edit applies. A selection
     * holding part of a tuplet offers none, since a new tuplet would destroy it.
     */
    public static TupletToggleInfo tupletToggleInfo(ElementRangeInLine elementRange) {
        return switch (tupletOverlap(elementRange)) {
            case TupletOverlap.NoSite() -> TupletToggleInfo.NONE;
            case TupletOverlap.NoTuplet(var site) -> new TupletToggleInfo(validGradesAt(site), null);
            case TupletOverlap.Covers(var site, var tuplet) ->
                new TupletToggleInfo(validGradesAt(site), tuplet.getGrade());
            case TupletOverlap.PartlyInside(var tuplet) -> new TupletToggleInfo(Set.of(), tuplet.getGrade());
        };
    }

    private static Set<TupletGrade> validGradesAt(Tuplet.Site site) {
        var grades = EnumSet.noneOf(TupletGrade.class);

        for (var grade : TupletGrade.values()) {
            if (Tuplet.spanning(site, grade, TupletValidator.Strictness.STRICT) instanceof Spanning.Spanned<Tuplet>) {
                grades.add(grade);
            }
        }

        return grades;
    }

    /**
     * What one hairpin menu item does for a selection; the crescendo and diminuendo items are
     * resolved separately and may disagree. {@link Ineligible}: the selection itself cannot
     * carry a hairpin. {@link Blocked}: another hairpin is in the way.
     */
    public sealed interface HairpinResolution {

        Hairpin.Kind kind();

        /** Also names the undo entry of an applied hairpin. */
        default String nameKey() {
            return switch (kind()) {
                case CRESCENDO -> Strings.ACTION_HAIRPIN_CRESCENDO;
                case DIMINUENDO -> Strings.ACTION_HAIRPIN_DIMINUENDO;
            };
        }

        default String tooltipKey() {
            return switch (kind()) {
                case CRESCENDO -> Strings.ACTION_HAIRPIN_CRESCENDO_TOOLTIP;
                case DIMINUENDO -> Strings.ACTION_HAIRPIN_DIMINUENDO_TOOLTIP;
            };
        }

        sealed interface Applicable extends HairpinResolution {

            /** Not yet added to its line; adding it absorbs the same-kind hairpins it reaches. */
            Hairpin hairpin();

            @Override
            default Hairpin.Kind kind() {
                return hairpin().getKind();
            }
        }

        record Add(Hairpin hairpin) implements Applicable {}

        record Extend(Hairpin hairpin) implements Applicable {

            @Override
            public String nameKey() {
                return switch (kind()) {
                    case CRESCENDO -> Strings.ACTION_HAIRPIN_CRESCENDO_EXTEND;
                    case DIMINUENDO -> Strings.ACTION_HAIRPIN_DIMINUENDO_EXTEND;
                };
            }

            @Override
            public String tooltipKey() {
                return switch (kind()) {
                    case CRESCENDO -> Strings.ACTION_HAIRPIN_CRESCENDO_EXTEND_TOOLTIP;
                    case DIMINUENDO -> Strings.ACTION_HAIRPIN_DIMINUENDO_EXTEND_TOOLTIP;
                };
            }
        }

        record Ineligible(Hairpin.Kind kind) implements HairpinResolution {}

        record Blocked(Hairpin.Kind kind) implements HairpinResolution {}
    }

    /**
     * The menu item of each {@code kind} gets its own answer.
     * <p>
     * The <em>joined range</em> is the selection together with every hairpin of {@code kind}
     * that overlaps it or touches it, within {@link songscribe.dom.LineSpans#SPAN_ADJACENCY_REACH}
     * elements, and with every one that touches the range so widened, until no further one is
     * reached. The item is:
     * <ul>
     *   <li>{@link HairpinResolution.Ineligible} when the joined range cannot carry a hairpin,
     *       for example when it ends on a rest. This holds even when a hairpin of the other kind
     *       is also in the way.</li>
     *   <li>{@link HairpinResolution.Blocked} when a hairpin of the other kind shares more than
     *       one end note with the joined range, or a hairpin of {@code kind} already covers the
     *       whole selection.</li>
     *   <li>{@link HairpinResolution.Extend} when a hairpin of {@code kind} touches or overlaps
     *       the selection without covering it. Its hairpin covers the joined range.</li>
     *   <li>{@link HairpinResolution.Add} otherwise. Its hairpin covers the selection.</li>
     * </ul>
     * So a selection that could not carry a hairpin alone, such as a single note, is extended
     * when a hairpin of {@code kind} touching it makes the joined range one that can.
     * <p>
     * Do not cache the result: a hairpin added or undone without the selection moving changes it.
     * <p>
     * <b>Worked examples.</b>
     * <ul>
     *   <li>Crescendo on {@code [0, 4]}, selection {@code [4, 8]}: {@code CRESCENDO} resolves
     *       to {@link HairpinResolution.Extend} over {@code [0, 8]}, {@code DIMINUENDO} to
     *       {@link HairpinResolution.Add} over {@code [4, 8]}.</li>
     *   <li>Crescendo on {@code [0, 4]}, selection {@code [2, 8]}: {@code DIMINUENDO} is
     *       {@link HairpinResolution.Blocked}, since the overlap is more than the one shared
     *       endpoint.</li>
     *   <li>One note plus the rest after it, no hairpin nearby:
     *       {@link HairpinResolution.Ineligible}, since a hairpin never ends on a rest.</li>
     * </ul>
     *
     * @param elementRange the elements the hairpin would cover
     * @param kind      the hairpin kind the menu item adds
     */
    public static HairpinResolution resolveHairpin(ElementRangeInLine elementRange, Hairpin.Kind kind) {
        var range = elementRange.range();

        return switch (Hairpin.spanning(elementRange.line(), kind, range)) {
            case Spanning.Spanned<Hairpin>(var hairpin, var absorbed) -> {
                if (absorbed.isEmpty()) {
                    yield new HairpinResolution.Add(hairpin);
                }

                if (absorbed.stream().anyMatch(existing -> existing.range().contains(range))) {
                    yield new HairpinResolution.Blocked(kind);
                }

                yield new HairpinResolution.Extend(hairpin);
            }

            case Spanning.Refused<Hairpin> refused -> switch (refused.cause()) {
                case RANGE -> new HairpinResolution.Ineligible(kind);
                case OTHER_SPAN -> new HairpinResolution.Blocked(kind);
            };
        };
    }

    public static Spanning<Ending> firstSecondEnding(ElementRangeInLine elementRange) {
        return Ending.spanningContentOf(elementRange.line(), elementRange.range());
    }

    /**
     * Rests and barlines before the first pitched note or after the last do not refuse the trill. A
     * run with no pitched note is refused.
     */
    public static Spanning<Trill> trillOver(ElementRangeInLine elementRange) {
        return Trill.spanningContentOf(elementRange.line(), elementRange.range());
    }

    /** What the trill toggle does. */
    public sealed interface TrillToggle {

        /** @param trill not yet added to its line */
        record Add(Trill trill) implements TrillToggle {}

        /** Every trill that overlaps the selection goes. */
        record Remove() implements TrillToggle {}

        record Ineligible() implements TrillToggle {}
    }

    public static TrillToggle trillToggle(ElementRangeInLine elementRange) {
        if (elementRange.line().spanRegistry().hasTrillOverlapping(elementRange.range())) {
            return new TrillToggle.Remove();
        }

        return trillOver(elementRange) instanceof Spanning.Spanned<Trill>(var trill, var _)
            ? new TrillToggle.Add(trill)
            : new TrillToggle.Ineligible();
    }

    /**
     * True also for a selection {@link #trillOver} refuses that overlaps a trill, because the
     * toggle must still remove that trill.
     */
    public static boolean canToggleTrill(ElementRangeInLine elementRange) {
        return !(trillToggle(elementRange) instanceof TrillToggle.Ineligible);
    }

    public static boolean canModifyStemDirection(ElementRangeInLine range) {
        return range.elements().stream()
            .anyMatch(element -> element instanceof NoteElement note && note.acceptsStemDirection());
    }
}
