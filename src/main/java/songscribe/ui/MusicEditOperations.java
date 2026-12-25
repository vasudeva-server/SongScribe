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

package songscribe.ui;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.dom.EditAnswer;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementWrite;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.OpName;
import songscribe.dom.Spanning;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.dom.TupletValidator;
import songscribe.error.RuntimeError;
import songscribe.layout.LyricMeasurement;
import songscribe.ui.selection.RangeQueries;
import songscribe.ui.selection.SelectionCoordinator;
import songscribe.ui.selection.TupletToggleInfo;

/**
 * The music editing operations over the current selection, and the queries that enable them.
 *
 * <p>An edit that takes no line and element index acts on the selected range. The caller must
 * have one selected, and the edit's matching {@code can…} question must hold for it.
 */
public final class MusicEditOperations {

    private final SelectionCoordinator coordinator;

    public MusicEditOperations(SelectionCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    private ElementRangeInLine requireSelectedRange() {
        return coordinator.requireRange().elementRange();
    }

    public boolean canToggleBeaming() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canToggleBeaming(range);
    }

    /**
     * A selection inside a beam removes the whole beam, unlike
     * {@link #toggleBeamWithPredecessor}, which breaks it.
     */
    public void toggleBeaming() {
        var elementRange = requireSelectedRange();
        var song = elementRange.line().getSong();

        switch (RangeQueries.beamToggle(elementRange)) {
            case RangeQueries.BeamToggle.Add(var beam) -> song.withModification(beam::addTo);
            case RangeQueries.BeamToggle.Remove(var beam) -> song.withModification(beam::removeFrom);
            case RangeQueries.BeamToggle.Ineligible() -> throw RuntimeError.exit("the selection cannot be beamed");
        }
    }

    /**
     * Grace notes are transparent. Unlike the select-mode toggle, a beam joining both elements
     * is broken <em>between</em> them and its parts are kept, each only when
     * {@link Beam#spanning} accepts it; grace notes between the two belong to neither part.
     * Adding a beam absorbs every beam it overlaps, as in {@link #toggleBeaming}.
     */
    public static boolean toggleBeamWithPredecessor(Line line, int elementIndex) {
        if (!line.hasIndex(elementIndex)) {
            return false;
        }

        var predecessorIndex = line.previousNonGraceIndex(elementIndex);

        if (predecessorIndex == null) {
            return false;
        }

        var pair = new ElementRangeInLine(line, new ElementRange(predecessorIndex, elementIndex));
        var song = line.getSong();

        return switch (RangeQueries.beamToggle(pair)) {
            case RangeQueries.BeamToggle.Add(var beam) -> {
                song.withModification(beam::addTo);
                yield true;
            }

            case RangeQueries.BeamToggle.Remove(var beam) -> {
                var left = new ElementRange(beam.requireAnchorElementIndex(), predecessorIndex);
                var right = new ElementRange(elementIndex, beam.requireEndElementIndex());

                song.withModification(() -> {
                    // The parts are judged once the beam is gone, or the factory would widen
                    // each of them back over it.
                    beam.removeFrom();
                    addBeamOver(line, left);
                    addBeamOver(line, right);
                });

                yield true;
            }

            case RangeQueries.BeamToggle.Ineligible() -> false;
        };
    }

    private static void addBeamOver(Line line, ElementRange range) {
        if (Beam.spanning(line, range) instanceof Spanning.Spanned<Beam>(var beam, var _)) {
            beam.addTo();
        }
    }

    public boolean canToggleTie() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canToggleTie(range);
    }

    public void toggleTie() {
        toggleTieInRange(requireSelectedRange());
    }

    /** Applies no eligibility rule: the caller has consulted {@link RangeQueries#canToggleTie}. */
    private static boolean toggleTieInRange(ElementRangeInLine range) {
        var line = range.line();

        // A tie joins the two notes the selection begins and ends on, and any separator
        // between them stays outside the tie.
        var bounds = range.range();
        var beginIndex = bounds.begin();
        var endIndex = bounds.end();

        var answer = line.getSong().editForResult(() -> {
            if (bounds.size() == 1) {
                return toggleBoundaryTie(line, beginIndex);
            }

            toggleTieBetween(line.noteAt(beginIndex), line.noteAt(endIndex));

            return true;
        });

        return answer instanceof EditAnswer.Accepted<Boolean>(var changed) && changed;
    }

    private static void toggleTieBetween(NoteElement anchor, NoteElement end) {
        var anchorLine = anchor.requireParentLine();

        if (anchor.isTiedTo(end)) {
            anchorLine.removeTie(anchor);
        } else {
            anchorLine.addTie(anchor);
        }
    }

    public static boolean toggleTieWithPredecessor(Line line, int elementIndex) {
        var range = RangeQueries.tieCandidateWithPredecessor(line, elementIndex);

        return (range != null) && toggleTieInRange(range);
    }

    /** Add-versus-remove is decided over the two notes, so a chained same-line tie is never mistaken for the boundary tie. */
    private static boolean toggleBoundaryTie(Line line, int index) {
        var boundaryTie = RangeQueries.boundaryTieAt(line, index);

        if (boundaryTie == null) {
            return false;
        }

        toggleTieBetween(boundaryTie.anchor(), boundaryTie.end());

        return true;
    }

    public boolean canToggleGlissando() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canToggleGlissando(range);
    }

    public void toggleGlissando(LyricMeasurement lyricMeasurement) {
        SlideOperations.toggleGlissando(requireSelectedRange(), lyricMeasurement);
    }

    /** True also when the line has no room for the falls; the toggle then refuses. */
    public boolean canToggleFall() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canToggleFall(range);
    }

    public void toggleFall(LyricMeasurement lyricMeasurement) {
        SlideOperations.toggleFall(requireSelectedRange(), lyricMeasurement);
    }

    public TupletToggleInfo tupletToggleInfo() {
        var elementRange = coordinator.getRangeInLine();
        return (elementRange != null) ? RangeQueries.tupletToggleInfo(elementRange) : TupletToggleInfo.NONE;
    }

    /**
     * Does nothing when the selection is exactly a tuplet of {@code grade}. Deleting a tuplet is
     * not a toggle. The removal of a replaced tuplet is not reported.
     */
    public void toggleTuplet(TupletGrade grade) {
        var site = RangeQueries.tupletSite(requireSelectedRange());

        if (site == null) {
            throw RuntimeError.exit("the selection cannot hold a tuplet");
        }

        switch (RangeQueries.tupletOverlap(site.line(), site.range())) {
            case RangeQueries.TupletOverlap.NoTuplet() -> placeTuplet(site, grade, null);
            case RangeQueries.TupletOverlap.Covers(var existing) when existing.getGrade() != grade ->
                placeTuplet(site, grade, existing);
            case RangeQueries.TupletOverlap.Covers _ -> {
            }
            case RangeQueries.TupletOverlap.PartlyInside _ ->
                throw RuntimeError.exit("the selection holds part of a tuplet");
        }
    }

    /** @param replaced {@code null} when the new tuplet replaces none */
    private static void placeTuplet(Tuplet.Site site, TupletGrade grade, @Nullable Tuplet replaced) {
        if (!(Tuplet.spanning(site, grade, TupletValidator.Strictness.STRICT)
                instanceof Spanning.Spanned<Tuplet>(var tuplet, var _))) {
            throw RuntimeError.exit("the selection cannot hold a tuplet of this grade");
        }

        site.line().getSong().withModification(() -> {
            // Removed before the add, which would otherwise displace it with a report entry.
            if (replaced != null) {
                replaced.removeFrom();
            }

            tuplet.addTo();
        });
    }

    public void addHairpinToSelection(Hairpin.Kind kind) {
        var elementRange = requireSelectedRange();

        if (!(RangeQueries.resolveHairpin(elementRange, kind) instanceof RangeQueries.HairpinResolution.Applicable applicable)) {
            throw RuntimeError.exit("the selection cannot take a hairpin");
        }

        var line = elementRange.line();
        var hairpin = applicable.hairpin();

        line.getSong().withModification(OpName.of(applicable.nameKey()), () -> {
            hairpin.addTo();

            // The hairpin is built over the range it holds once it has absorbed the
            // same-kind hairpins in reach, so its range is the one to strip. A point dynamic
            // on its anchor or end element survives — the wedge pads away from it — but one
            // stranded strictly inside breaks the invariant
            // DynamicMarkingAction.updateEnabledState() relies on.
            stripInteriorPointDynamics(line, hairpin.range());
        });
    }

    /**
     * A text dynamic may sit on a hairpin's anchor or end element; only the interior is off
     * limits. Removal goes through {@link Line#write}, not
     * {@code StaffElement.removeAttachment}, which records no mutation: one undo then reverses
     * both the hairpin and the strip.
     */
    private void stripInteriorPointDynamics(Line line, ElementRange hairpin) {
        // Not line.isInsideHairpin(index): that asks about *any* hairpin, so with two
        // back-to-back hairpins it would strip dynamics outside the one being added.
        for (var index = hairpin.begin() + 1; index < hairpin.end(); index++) {
            var element = line.getElement(index);
            var existing = element.findAttachment(AttachmentKind.DYNAMIC);

            if (existing != null) {
                line.write(element, new ElementWrite.RemoveAttachment(AttachmentKind.DYNAMIC));
            }
        }
    }

    public RangeQueries.HairpinResolution resolveHairpinAction(Hairpin.Kind kind) {
        var elementRange = coordinator.getRangeInLine();

        return (elementRange != null)
            ? RangeQueries.resolveHairpin(elementRange, kind)
            : new RangeQueries.HairpinResolution.Ineligible(kind);
    }

    public boolean canMakeFirstSecondEnding() {
        var elementRange = coordinator.getRangeInLine();

        return (elementRange != null)
            && RangeQueries.firstSecondEnding(elementRange) instanceof Spanning.Spanned<Ending>;
    }

    public void makeFirstSecondEnding() {
        var elementRange = requireSelectedRange();

        if (!(RangeQueries.firstSecondEnding(elementRange) instanceof Spanning.Spanned<Ending>(var ending, var _))) {
            throw RuntimeError.exit("the selection cannot form an ending");
        }

        elementRange.line().getSong().withModification(ending::addTo);
    }


    private enum StemDirectionChange {
        FLIP,
        AUTO
    }

    public boolean canModifyStemDirection() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canModifyStemDirection(range);
    }

    public void flipStemDirection() {
        modifyStemDirection(StemDirectionChange.FLIP);
    }

    public void autoStemDirection() {
        modifyStemDirection(StemDirectionChange.AUTO);
    }

    /** The notes that turn together, because one beam joins them or because no beam joins the one note. */
    private sealed interface StemGroup {

        record WholeBeam(Beam beam) implements StemGroup {}

        record SingleNote(NoteElement note) implements StemGroup {}

        /** @param note a note in a line that accepts a stem direction */
        static StemGroup of(NoteElement note) {
            var line = note.requireParentLine();
            var beam = line.spanRegistry().findBeamJoining(line.getElementIndex(note));

            return beam != null ? new WholeBeam(beam) : new SingleNote(note);
        }

        /**
         * A tie turns two notes together only when neither is in a beam.
         *
         * @param tied the group of a note that a tie joins to a note of this group
         */
        default boolean turnsWith(StemGroup tied) {
            return this instanceof SingleNote && tied instanceof SingleNote;
        }

        default Direction direction() {
            return switch (this) {
                case WholeBeam(var beam) -> beam.direction();
                case SingleNote(var note) -> note.direction();
            };
        }

        default List<NoteElement> notes() {
            return switch (this) {
                case WholeBeam(var beam) -> beam.members().stream().map(Beam.Member::note).toList();
                case SingleNote(var note) -> List.of(note);
            };
        }
    }

    private void modifyStemDirection(StemDirectionChange change) {
        var elementRange = requireSelectedRange();
        var newStems = new LinkedHashMap<StemGroup, Stem>();

        for (var group : stemGroupsOf(elementRange)) {
            newStems.put(group, changedStem(group, change));
        }

        elementRange.line().getSong().withModification(() -> newStems.forEach(MusicEditOperations::writeStem));
    }

    /**
     * The groups of the selected notes and of the notes that turn with them. The ties of the other
     * notes of a beam are not followed: they turn only because the beam turns as a whole.
     */
    private static Set<StemGroup> stemGroupsOf(ElementRangeInLine elementRange) {
        var groups = new LinkedHashSet<StemGroup>();

        for (var element : elementRange.elements()) {
            if (element instanceof NoteElement selected && selected.acceptsStemDirection()) {
                groups.addAll(tiedGroupsTurningWith(selected));
            }
        }

        return groups;
    }

    /**
     * The group of the note, and each group that its ties reach before the first one that does not
     * turn with it.
     *
     * @param selected a note in a line that accepts a stem direction
     */
    private static List<StemGroup> tiedGroupsTurningWith(NoteElement selected) {
        var tiedNotes = selected.tieChain().stream().filter(NoteElement::acceptsStemDirection).toList();
        var groups = tiedNotes.stream().map(StemGroup::of).toList();
        var selectedIndex = tiedNotes.indexOf(selected);
        var selectedGroup = groups.get(selectedIndex);
        var first = selectedIndex;
        var last = selectedIndex;

        while (first > 0 && selectedGroup.turnsWith(groups.get(first - 1))) {
            first--;
        }

        while (last < groups.size() - 1 && selectedGroup.turnsWith(groups.get(last + 1))) {
            last++;
        }

        return groups.subList(first, last + 1);
    }

    private static Stem changedStem(StemGroup group, StemDirectionChange change) {
        return switch (change) {
            case FLIP -> new Stem.Forced(group.direction().opposite());
            case AUTO -> Stem.AUTO;
        };
    }

    private static void writeStem(StemGroup group, Stem stem) {
        for (var note : group.notes()) {
            // A write of the stem the note already has would mark the song modified and push an
            // empty entry onto the undo stack.
            if (!note.stem().equals(stem)) {
                note.requireParentLine().write(note, new ElementWrite.SetStem(stem));
            }
        }
    }

    public boolean canChangeTempo() {
        var range = coordinator.getRangeInLine();
        return range != null && RangeQueries.canChangeTempo(range);
    }

    public boolean canChangeBeat() {
        var range = coordinator.getRangeInLine();
        return range != null && RangeQueries.canChangeBeat(range);
    }
}
