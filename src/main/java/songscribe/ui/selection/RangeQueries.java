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
 * No answer depends on what is selected. An answer holds for the song as it is when asked, so do
 * not keep one across an edit.
 */
public final class RangeQueries {

    private static final int TIE_SELECTION_SIZE_BOUNDARY = 1;

    private static final int TIE_SELECTION_SIZE_WITHOUT_SEPARATOR = 2;

    private static final int TIE_SELECTION_SIZE_WITH_SEPARATOR = 3;

    private static final int TIE_DISTANCE_ACROSS_SEPARATOR = 2;

    private static final int GLISSANDO_SELECTION_SIZE_SOURCE_AND_TARGET = 2;

    private static final int GLISSANDO_SELECTION_SIZE_TARGET_ONLY = 1;

    private RangeQueries() {}

    public static boolean canChangeTempo(ElementRangeInLine range) {
        return range.range().size() == 1 && range.line().takesTempoChangeAt(range.range().begin());
    }

    public static boolean canChangeBeat(ElementRangeInLine range) {
        return range.range().size() == 1 && range.line().takesBeatChangeAt(range.range().begin());
    }

    /** @return {@code null} when no tie that holds across an edge of {@code line} is at {@code index} */
    private static @Nullable Tie boundaryTieAt(Line line, int index) {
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

        /** @param beam not yet added to its line */
        record Add(Beam beam) implements BeamToggle {}

        record Remove(Beam beam) implements BeamToggle {}

        record Ineligible() implements BeamToggle {}
    }

    /**
     * @return {@link BeamToggle.Ineligible} when the selection cannot carry a beam;
     *     {@link BeamToggle.Remove} when it can, and one beam holds both the first and the last
     *     element of the selection that is not a grace note; {@link BeamToggle.Add} otherwise, also
     *     when the selection only crosses an end of a beam
     */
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

    /**
     * A tie holds when {@link Tie#judge} gives {@link Tie.Judgment.Holds} for its anchor.
     * <p>
     * A selection of two or three elements names the tie that holds on its first element, when
     * that tie ends on its last element and no beam holds both of its notes. A single selected
     * element names the tie in from the previous line, when the element is the line's first that
     * is not a legal tie separator and that tie holds. Otherwise it names the tie out to the next
     * line, when the element is the line's last such element and that tie holds. Every other
     * selection names no tie.
     *
     * @return {@link TieToggle.Remove} when the two notes of the named tie are tied,
     *     {@link TieToggle.Add} when they are not, and {@link TieToggle.Ineligible} when the
     *     selection names no tie
     */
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

        return toggleOfTieJoiningEnds(range);
    }

    /** The answer for the tie from the first element of {@code range} to its last. */
    private static TieToggle toggleOfTieJoiningEnds(ElementRangeInLine range) {
        var line = range.line();
        var bounds = range.range();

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
     * A grace note is refused at either end of the tie and as the separator between its notes. A
     * tie into the next line is never taken.
     *
     * @param index an index of {@code line}
     * @return {@link TieToggle.Ineligible} when no tie can end on the element
     */
    public static TieToggle tieToggleWithPredecessor(Line line, int index) {
        var farthestAnchorIndex = Math.max(0, index - TIE_DISTANCE_ACROSS_SEPARATOR);

        for (var anchorIndex = index - 1; anchorIndex >= farthestAnchorIndex; anchorIndex--) {
            var toggle = toggleOfTieJoiningEnds(
                new ElementRangeInLine(line, new ElementRange(anchorIndex, index)));

            if (!(toggle instanceof TieToggle.Ineligible)) {
                return toggle;
            }
        }

        var boundaryTie = boundaryTieAt(line, index);

        //noinspection ObjectEquality
        return boundaryTie != null && boundaryTie.end() == line.getElement(index)
            ? toggleOf(boundaryTie)
            : new TieToggle.Ineligible();
    }

    private static TieToggle toggleOf(Tie tie) {
        var anchor = tie.anchor();

        // Decided over the two notes, so a chained same-line tie is never mistaken for a boundary tie.
        return anchor.isTiedTo(tie.end()) ? new TieToggle.Remove(anchor) : new TieToggle.Add(anchor);
    }

    /**
     * A single selected element is read as the glissando's target (its source is the element
     * before it), a pair as source and target in order. Adding a glissando needs two pitched
     * notes that sound different pitches. Removing an existing glissando is never blocked.
     *
     * @return the index of the glissando's first note, or {@code null} when the range is
     *     ineligible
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
     * @return the indices of the elements of {@code range} that the fall toggle acts on: every
     *     pitched note, and every element that already carries a fall, whatever its type, so that
     *     a fall from a MusicXML file can still be removed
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

        record Matches(Tuplet.Site site, Tuplet tuplet) implements TupletOverlap {}

        /** The site is some, and not all, of the elements of one tuplet. */
        record Inside() implements TupletOverlap {}

        /**
         * The site shares elements with at least one tuplet and is not within its range: it holds
         * that tuplet and more, or crosses one of its ends.
         */
        record Overlaps(Tuplet.Site site) implements TupletOverlap {}
    }

    public static TupletOverlap tupletOverlap(ElementRangeInLine elementRange) {
        var line = elementRange.line();
        var grouped = line.nonGraceRange(elementRange.range());

        if (grouped == null) {
            return new TupletOverlap.NoSite();
        }

        var tuplet = firstTupletSharing(line, grouped);
        var matches = tuplet != null && tuplet.range().equals(grouped);

        if (tuplet != null && !matches && tuplet.range().contains(grouped)) {
            return new TupletOverlap.Inside();
        }

        // Follows the answers that carry no site, because a site walks the whole song for its tempos.
        var site = Tuplet.Site.at(line, grouped);

        if (tuplet == null) {
            return new TupletOverlap.NoTuplet(site);
        }

        return matches ? new TupletOverlap.Matches(site, tuplet) : new TupletOverlap.Overlaps(site);
    }

    /** @return {@code null} when no tuplet of {@code line} shares an element with {@code range} */
    private static @Nullable Tuplet firstTupletSharing(Line line, ElementRange range) {
        var spans = line.spanRegistry();

        for (var i = range.begin(); i <= range.end(); i++) {
            if (line.getElement(i).getType().isGraceNote()) {
                continue;
            }

            var tuplet = spans.findTupletAt(i);

            if (tuplet != null) {
                return tuplet;
            }
        }

        return null;
    }

    /**
     * The edit can apply every grade offered. A selection that holds a tuplet and more, or crosses
     * an end of one, is offered the grades that fit the whole selection. A selection of only a part
     * of a tuplet is offered none. A selection that is exactly a tuplet is also offered the grade of
     * that tuplet, which is judged by its own ratio and not by the beat in force.
     */
    public static TupletMenuState tupletMenuState(ElementRangeInLine elementRange) {
        return switch (tupletOverlap(elementRange)) {
            case TupletOverlap.NoSite _, TupletOverlap.Inside _ -> TupletMenuState.NONE;
            case TupletOverlap.NoTuplet(var site) -> new TupletMenuState(gradesForNewTuplet(site), null);
            case TupletOverlap.Matches(var site, var tuplet) -> {
                var ownGrade = tuplet.getGrade();
                var offered = EnumSet.of(ownGrade);
                offered.addAll(gradesForNewTuplet(site));
                yield new TupletMenuState(offered, ownGrade);
            }
            case TupletOverlap.Overlaps(var site) -> new TupletMenuState(gradesForNewTuplet(site), null);
        };
    }

    private static Set<TupletGrade> gradesForNewTuplet(Tuplet.Site site) {
        return Tuplet.gradesFitting(site, TupletValidator.Strictness.STRICT);
    }

    /**
     * What one hairpin menu item does for a selection; the crescendo and diminuendo items are
     * resolved separately and may disagree. {@link Ineligible}: the selection itself cannot
     * carry a hairpin. {@link Blocked}: another hairpin is in the way.
     */
    public sealed interface HairpinResolution {

        Hairpin.Kind kind();

        default Strings.PlainKey nameKey() {
            return switch (kind()) {
                case CRESCENDO -> Strings.ACTION_HAIRPIN_CRESCENDO;
                case DIMINUENDO -> Strings.ACTION_HAIRPIN_DIMINUENDO;
            };
        }

        default Strings.PlainKey tooltipKey() {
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
            public Strings.PlainKey nameKey() {
                return switch (kind()) {
                    case CRESCENDO -> Strings.ACTION_HAIRPIN_CRESCENDO_EXTEND;
                    case DIMINUENDO -> Strings.ACTION_HAIRPIN_DIMINUENDO_EXTEND;
                };
            }

            @Override
            public Strings.PlainKey tooltipKey() {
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
     * @param kind         the hairpin kind the menu item adds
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

    /** What the trill toggle does. */
    public sealed interface TrillToggle {

        /** @param trill not yet added to its line */
        record Add(Trill trill) implements TrillToggle {}

        /** Every trill that overlaps the selection goes. */
        record Remove() implements TrillToggle {}

        record Ineligible() implements TrillToggle {}
    }

    /**
     * A selection that overlaps a trill removes it, also when the selection could not carry a
     * trill. Otherwise a new trill is judged as {@link Trill#spanningContentOf} judges the
     * selection.
     */
    public static TrillToggle trillToggle(ElementRangeInLine elementRange) {
        var line = elementRange.line();

        if (line.spanRegistry().hasTrillOverlapping(elementRange.range())) {
            return new TrillToggle.Remove();
        }

        return Trill.spanningContentOf(line, elementRange.range()) instanceof Spanning.Spanned<Trill>(var trill, var _)
            ? new TrillToggle.Add(trill)
            : new TrillToggle.Ineligible();
    }

    public static boolean canToggleTrill(ElementRangeInLine elementRange) {
        return !(trillToggle(elementRange) instanceof TrillToggle.Ineligible);
    }

    public static boolean canModifyStemDirection(ElementRangeInLine range) {
        return range.elements().stream()
            .anyMatch(element -> element instanceof NoteElement note && note.acceptsStemDirection());
    }
}
