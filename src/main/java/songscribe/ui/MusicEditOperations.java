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

import java.util.Arrays;
import java.util.LinkedHashMap;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Beam;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementWrite;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.OpName;
import songscribe.dom.Slide;
import songscribe.dom.Spanning;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.StemGroup;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.dom.TupletValidator;
import songscribe.error.RuntimeError;
import songscribe.layout.InsertionSpacingCalculator;
import songscribe.layout.LyricMeasurement;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.selection.RangeQueries;
import songscribe.ui.selection.SelectionCoordinator;
import songscribe.ui.selection.TupletToggleInfo;
import songscribe.undo.OpNames;

/**
 * The music editing operations over the current selection, and the queries that enable them.
 *
 * <p>An instance edit acts on the selected range. The caller must have one selected, and the
 * edit's matching {@code can…} question must hold for it. A static edit acts on the last insertion.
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
     * {@link #toggleBeamWithPredecessor}, which breaks it. Adding a beam absorbs every beam it
     * overlaps.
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
    public static EditResult toggleBeamWithPredecessor(EditModeManager.Insertion insertion) {
        var line = insertion.line();
        var elementIndex = insertion.elementIndex();
        var predecessorIndex = line.previousNonGraceIndex(elementIndex);

        if (predecessorIndex == null) {
            return EditResult.REFUSED;
        }

        var joined = new ElementRange(predecessorIndex, elementIndex);
        var song = line.getSong();

        return switch (RangeQueries.beamToggle(new ElementRangeInLine(line, joined))) {
            case RangeQueries.BeamToggle.Add(var beam) -> {
                song.withModification(beam::addTo);
                yield EditResult.MODIFIED;
            }

            case RangeQueries.BeamToggle.Remove(var beam) -> {
                song.withModification(() -> beam.breakBetween(joined));
                yield EditResult.MODIFIED;
            }

            case RangeQueries.BeamToggle.Ineligible() -> EditResult.REFUSED;
        };
    }

    public boolean canToggleTie() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canToggleTie(range);
    }

    public void toggleTie() {
        if (makeTieToggle(RangeQueries.tieToggle(requireSelectedRange())) == EditResult.REFUSED) {
            throw RuntimeError.exit("the selection cannot be tied");
        }
    }

    /**
     * The tie is one that ends on the inserted element, as
     * {@link RangeQueries#tieToggleWithPredecessor} chooses it.
     */
    public static EditResult toggleTieWithPredecessor(EditModeManager.Insertion insertion) {
        return makeTieToggle(
            RangeQueries.tieToggleWithPredecessor(insertion.line(), insertion.elementIndex()));
    }

    private static EditResult makeTieToggle(RangeQueries.TieToggle toggle) {
        return switch (toggle) {
            case RangeQueries.TieToggle.Add(var anchor) -> {
                var line = anchor.requireParentLine();
                line.getSong().withModification(() -> line.addTie(anchor));
                yield EditResult.MODIFIED;
            }

            case RangeQueries.TieToggle.Remove(var anchor) -> {
                var line = anchor.requireParentLine();
                line.getSong().withModification(() -> line.removeTie(anchor));
                yield EditResult.MODIFIED;
            }

            case RangeQueries.TieToggle.Ineligible() -> EditResult.REFUSED;
        };
    }

    /**
     * True also when the line has no room for the glissando; the toggle then shows an error and
     * changes nothing.
     */
    public boolean canToggleGlissando() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canToggleGlissando(range);
    }

    public void toggleGlissando(LyricMeasurement lyricMeasurement) {
        if (toggleGlissandoInRange(requireSelectedRange(), lyricMeasurement) == EditResult.REFUSED) {
            throw RuntimeError.exit("the selection cannot take a glissando");
        }
    }

    /**
     * The inserted element is the note that the glissando ends on, not its source, which is the
     * note before it. A second call with the same insertion removes the glissando.
     */
    public static EditResult toggleGlissandoWithPredecessor(
        EditModeManager.Insertion insertion, LyricMeasurement lyricMeasurement) {

        return toggleGlissandoInRange(
            ElementRangeInLine.single(insertion.line(), insertion.elementIndex()), lyricMeasurement);
    }

    private static EditResult toggleGlissandoInRange(
        ElementRangeInLine range, LyricMeasurement lyricMeasurement) {

        var sourceIndex = RangeQueries.glissandoSourceIndex(range);

        if (sourceIndex == null) {
            return EditResult.REFUSED;
        }

        return applySlides(range.line(), new int[] { sourceIndex }, Slide.GLISSANDO, lyricMeasurement);
    }

    /**
     * True also when the line has no room for the falls; the toggle then shows an error and
     * changes nothing.
     */
    public boolean canToggleFall() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canToggleFall(range);
    }

    /** A mixed selection always adds; it never clears. */
    public void toggleFall(LyricMeasurement lyricMeasurement) {
        if (toggleFallInRange(requireSelectedRange(), lyricMeasurement) == EditResult.REFUSED) {
            throw RuntimeError.exit("the selection cannot take a fall");
        }
    }

    public static EditResult toggleFallOnLastInsertion(
        EditModeManager.Insertion insertion, LyricMeasurement lyricMeasurement) {

        return toggleFallInRange(
            ElementRangeInLine.single(insertion.line(), insertion.elementIndex()), lyricMeasurement);
    }

    private static EditResult toggleFallInRange(
        ElementRangeInLine range, LyricMeasurement lyricMeasurement) {

        var indices = RangeQueries.fallIndices(range);

        if (indices.length == 0) {
            return EditResult.REFUSED;
        }

        return applySlides(range.line(), indices, Slide.FALL, lyricMeasurement);
    }

    /**
     * The one bracket makes the whole batch a single undo step. The fit check is one batched
     * call, because the claims accumulate: asking about each candidate alone would accept a batch
     * that jointly overruns the line.
     */
    private static EditResult applySlides(
        Line line, int[] indices, Slide slide, LyricMeasurement lyricMeasurement) {

        // No index left to add to means every index already carries the slide, so this is the
        // remove branch and nothing claims further space. Anything less adds, mixed or not.
        var addedIndices = Arrays.stream(indices)
            .filter(index -> line.noteAt(index).getSlide() != slide)
            .toArray();
        var removing = addedIndices.length == 0;
        OpName label;

        if (removing) {
            label = OpNames.removeSlideName(slide);
        } else {
            if (!InsertionSpacingCalculator.hasRoomForSlides(line, addedIndices, slide, lyricMeasurement)) {
                OptionDialogs.showErrorMessage(
                    null, Strings.ALERT_TITLE_INSERT_ERROR, LocalizedMessage.of(lineFullMessage(slide))
                );

                return EditResult.REPORTED;
            }

            label = OpNames.addSlideName(slide);
        }

        line.getSong().withModification(label, () -> {
            for (var index : indices) {
                var element = line.noteAt(index);

                if (removing) {
                    line.removeSlide(index);
                } else if (element.getSlide() != slide) {
                    line.write(element, new ElementWrite.SetSlide(slide));
                }
            }
        });

        return EditResult.MODIFIED;
    }

    private static String lineFullMessage(Slide slide) {
        return switch (slide) {
            case FALL -> Strings.ERROR_LINE_FULL_FALL;
            case GLISSANDO -> Strings.ERROR_LINE_FULL_GLISSANDO;
        };
    }

    public TupletToggleInfo tupletToggleInfo() {
        var elementRange = coordinator.getRangeInLine();
        return (elementRange != null) ? RangeQueries.tupletToggleInfo(elementRange) : TupletToggleInfo.NONE;
    }

    /**
     * The caller must have {@link #tupletToggleInfo()} offer {@code grade} among its valid grades,
     * or have a selection that is, grace notes at its ends aside, exactly a tuplet of
     * {@code grade}. In the second case this does nothing: it never deletes a tuplet.
     * <p>
     * The new tuplet replaces each tuplet that shares an element with the selection. A tuplet
     * that is exactly the selection is replaced without a report; any other is reported with
     * {@link songscribe.dom.ChangeReason.General#REPLACED}.
     */
    public void toggleTuplet(TupletGrade grade) {
        switch (RangeQueries.tupletOverlap(requireSelectedRange())) {
            case RangeQueries.TupletOverlap.NoSite() ->
                throw RuntimeError.exit("the selection cannot hold a tuplet");
            case RangeQueries.TupletOverlap.NoTuplet(var site) -> placeTuplet(site, grade, null);
            case RangeQueries.TupletOverlap.Matches(var site, var existing) when existing.getGrade() != grade ->
                placeTuplet(site, grade, existing);
            case RangeQueries.TupletOverlap.Matches _ -> {
            }
            case RangeQueries.TupletOverlap.Overlaps(var site) -> placeTuplet(site, grade, null);
            case RangeQueries.TupletOverlap.Inside _ ->
                throw RuntimeError.exit("the selection is only a part of a tuplet");
        }
    }

    /**
     * @param replaced the tuplet at exactly the site, which is removed without a report;
     *                 {@code null} when there is none
     */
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

    /**
     * The caller must have {@link #resolveHairpinAction} answer
     * {@link RangeQueries.HairpinResolution.Applicable} for {@code kind}. Each text dynamic
     * between the two ends of the hairpin is removed, without a report; one on either end note
     * stays.
     */
    public void addHairpinToSelection(Hairpin.Kind kind) {
        var elementRange = requireSelectedRange();

        if (!(RangeQueries.resolveHairpin(elementRange, kind) instanceof RangeQueries.HairpinResolution.Applicable applicable)) {
            throw RuntimeError.exit("the selection cannot take a hairpin");
        }

        var hairpin = applicable.hairpin();

        elementRange.line().getSong().withModification(OpName.of(applicable.nameKey()), () -> {
            hairpin.addTo();

            // Removed here, ahead of the rule that would report them: adding a hairpin removes
            // the dynamics under it without a report.
            hairpin.removeInteriorDynamics();
        });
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

    /**
     * Notes outside the selection turn too when a {@link StemGroup} of a selected note holds them.
     * {@link #autoStemDirection} has the same reach.
     */
    public void flipStemDirection() {
        modifyStemDirection(StemDirectionChange.FLIP);
    }

    public void autoStemDirection() {
        modifyStemDirection(StemDirectionChange.AUTO);
    }

    public boolean canToggleTrill() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.canToggleTrill(range);
    }

    /** True when {@link #toggleTrill} would remove a trill. */
    public boolean selectionHasTrill() {
        var range = coordinator.getRangeInLine();
        return (range != null) && RangeQueries.trillToggle(range) instanceof RangeQueries.TrillToggle.Remove;
    }

    public void toggleTrill() {
        var elementRange = requireSelectedRange();
        var line = elementRange.line();
        var song = line.getSong();

        switch (RangeQueries.trillToggle(elementRange)) {
            case RangeQueries.TrillToggle.Add(var trill) -> song.withModification(trill::addTo);
            case RangeQueries.TrillToggle.Remove() -> song.withModification(
                () -> line.spanRegistry().removeOverlapping(Trill.class, elementRange.range()));
            case RangeQueries.TrillToggle.Ineligible() ->
                throw RuntimeError.exit("the selection cannot take a trill");
        }
    }

    private void modifyStemDirection(StemDirectionChange change) {
        var elementRange = requireSelectedRange();
        var newStems = new LinkedHashMap<StemGroup, Stem>();

        for (var group : StemGroup.groupsOf(elementRange.elements())) {
            newStems.put(group, changedStem(group, change));
        }

        elementRange.line().getSong().withModification(() -> newStems.forEach(MusicEditOperations::writeStem));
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
