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
import java.util.TreeMap;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Direction;
import songscribe.dom.EditOutcome;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.LineStartToggle;
import songscribe.dom.LineStarts;
import songscribe.dom.LyricPosition;
import songscribe.dom.OpName;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProvisionalPitchShift;
import songscribe.dom.Slide;
import songscribe.dom.Spanning;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.StemGroup;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.dom.TupletValidator;
import songscribe.engraving.StaffPosition;
import songscribe.error.RuntimeError;
import songscribe.layout.EditFitGate;
import songscribe.layout.LyricMeasurement;
import songscribe.ui.edit.Insertion;
import songscribe.ui.playback.NoteFeedback;
import songscribe.ui.selection.RangeQueries;
import songscribe.ui.selection.SelectionCoordinator;
import songscribe.ui.selection.TupletMenuState;
import songscribe.undo.OpNames;

/**
 * The music editing operations over the current selection.
 *
 * <p>An instance edit acts on the selected range. The caller must have one selected, and the
 * edit's matching {@code can…} question, where it has one, must hold for it. A static edit acts on
 * the elements or the last insertion that the caller gives it.
 */
public final class MusicEditOperations {

    private final SelectionCoordinator coordinator;

    public MusicEditOperations(SelectionCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    private ElementRangeInLine requireSelectedRange() {
        return coordinator.requireRange().elementRange();
    }

    /** False when no range is selected. */
    private boolean selectedRangeSatisfies(Predicate<? super ElementRangeInLine> question) {
        var range = coordinator.getRangeInLine();
        return range != null && question.test(range);
    }

    private static void exitWhenRefused(EditResult result, String message) {
        if (result == EditResult.REFUSED) {
            throw RuntimeError.exit(message);
        }
    }

    /**
     * The notes of the range move one staff position in {@code direction}. When one of them, or a
     * note tied to one, is already at {@link StaffPosition#MIN} or {@link StaffPosition#MAX} in that
     * direction, or the range holds no note, nothing changes, nothing sounds and there is no undo
     * step.
     *
     * <p>The move can delete a grace note, when it leaves that note at the pitch of its host.
     * Nothing sounds when the song refuses the move.
     */
    public static void shiftPitch(ElementRangeInLine elementRange, Direction direction) {
        var notes = elementRange.line().notesIn(elementRange.range());

        if (notes.isEmpty()) {
            return;
        }

        var shift = ProvisionalPitchShift.of(notes);

        if (!shift.moveBy(direction.ySign())) {
            return;
        }

        if (shift.commit() == EditOutcome.ACCEPTED) {
            NoteFeedback.SELECTED.play(notes.getFirst());
        }
    }

    public boolean canToggleBeaming() {
        return selectedRangeSatisfies(RangeQueries::canToggleBeaming);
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
            case RangeQueries.BeamToggle.Add(var beam) ->
                song.withModification(OpNames.toggleBeamName(), beam::addTo);
            case RangeQueries.BeamToggle.Remove(var beam) ->
                song.withModification(OpNames.toggleBeamName(), beam::removeFrom);
            case RangeQueries.BeamToggle.Ineligible() -> throw RuntimeError.exit("the selection cannot be beamed");
        }
    }

    /**
     * Grace notes are transparent. Unlike the select-mode toggle, a beam joining both elements
     * is broken <em>between</em> them, and each part is kept only when it is still a valid beam;
     * grace notes between the two belong to neither part.
     * Adding a beam absorbs every beam it overlaps, as in {@link #toggleBeaming}.
     */
    public static EditResult toggleBeamWithPredecessor(Insertion insertion) {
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
                song.withModification(OpNames.toggleBeamName(), beam::addTo);
                yield EditResult.MODIFIED;
            }

            case RangeQueries.BeamToggle.Remove(var beam) -> {
                song.withModification(OpNames.toggleBeamName(), () -> beam.breakBetween(joined));
                yield EditResult.MODIFIED;
            }

            case RangeQueries.BeamToggle.Ineligible() -> EditResult.REFUSED;
        };
    }

    public boolean canToggleTie() {
        return selectedRangeSatisfies(RangeQueries::canToggleTie);
    }

    public void toggleTie() {
        exitWhenRefused(
            applyTieToggle(RangeQueries.tieToggle(requireSelectedRange())), "the selection cannot be tied");
    }

    /** The tie is one that ends on the inserted element. */
    public static EditResult toggleTieWithPredecessor(Insertion insertion) {
        return applyTieToggle(
            RangeQueries.tieToggleWithPredecessor(insertion.line(), insertion.elementIndex()));
    }

    private static EditResult applyTieToggle(RangeQueries.TieToggle toggle) {
        return switch (toggle) {
            case RangeQueries.TieToggle.Add(var anchor) -> {
                var line = anchor.requireParentLine();
                line.getSong().withModification(OpNames.toggleTieName(), () -> line.addTie(anchor));
                yield EditResult.MODIFIED;
            }

            case RangeQueries.TieToggle.Remove(var anchor) -> {
                var line = anchor.requireParentLine();
                line.getSong().withModification(OpNames.toggleTieName(), () -> line.removeTie(anchor));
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
        return selectedRangeSatisfies(RangeQueries::canToggleGlissando);
    }

    public void toggleGlissando(LyricMeasurement lyricMeasurement) {
        exitWhenRefused(
            toggleGlissandoInRange(requireSelectedRange(), lyricMeasurement),
            "the selection cannot take a glissando");
    }

    /**
     * The inserted element is the note that the glissando ends on, not its source, which is the
     * note before it. A second call with the same insertion removes the glissando.
     */
    public static EditResult toggleGlissandoWithPredecessor(
        Insertion insertion, LyricMeasurement lyricMeasurement) {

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
        return selectedRangeSatisfies(RangeQueries::canToggleFall);
    }

    /** A mixed selection always adds; it never clears. */
    public void toggleFall(LyricMeasurement lyricMeasurement) {
        exitWhenRefused(
            toggleFallInRange(requireSelectedRange(), lyricMeasurement), "the selection cannot take a fall");
    }

    public static EditResult toggleFallOnLastInsertion(
        Insertion insertion, LyricMeasurement lyricMeasurement) {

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

    private static EditResult applySlides(
        Line line, int[] indices, Slide slide, LyricMeasurement lyricMeasurement) {

        var song = line.getSong();
        var addedIndices = Arrays.stream(indices)
            .filter(index -> line.noteAt(index).getSlide() != slide)
            .toArray();

        // Whether the batch is removed here or added below, one bracket makes it one undo step.
        if (addedIndices.length == 0) {
            song.withModification(OpNames.removeSlideName(slide), () -> {
                for (var index : indices) {
                    line.removeSlide(index);
                }
            });

            return EditResult.MODIFIED;
        }

        // One call for the whole batch, because the claims accumulate: a check of each note alone
        // would accept a batch that overruns the line.
        var write = new ElementWrite.SetSlide(slide);
        var standIns = new TreeMap<Integer, StaffElement>();

        for (var index : addedIndices) {
            standIns.put(index, write.applied(line.noteAt(index)));
        }

        var verdict = EditFitGate.judge(ProjectedEdit.substituting(line, standIns).settled(), lyricMeasurement);
        var editedLineFull = new FitRefusals.EditedLineFullAlert(
            Strings.ALERT_TITLE_INSERT_ERROR, LocalizedMessage.of(lineFullMessage(slide)));

        if (!FitRefusals.fitsOrTellsUser(verdict, null, editedLineFull)) {
            return EditResult.REPORTED;
        }

        song.withModification(OpNames.addSlideName(slide), () -> {
            for (var index : addedIndices) {
                line.write(line.noteAt(index), write);
            }
        });

        return EditResult.MODIFIED;
    }

    private static Strings.PlainKey lineFullMessage(Slide slide) {
        return switch (slide) {
            case FALL -> Strings.ERROR_LINE_FULL_FALL;
            case GLISSANDO -> Strings.ERROR_LINE_FULL_GLISSANDO;
        };
    }

    /**
     * Call it with no edit of the song open.
     *
     * @return {@link EditResult#REFUSED} when a line of the lyric text can neither start nor stop
     *     starting at the element ({@link LineStarts#toggleAt}); {@link EditResult#REPORTED} when the
     *     barline that a new or a moved line start needs has no room
     */
    public static EditResult toggleLineStart(LyricPosition<Line> position, LyricMeasurement lyricMeasurement) {
        var toggle = new LineStartToggle(position);

        if (toggle.effect() == LineStarts.Toggle.REFUSED) {
            return EditResult.REFUSED;
        }

        if (toggle.addsBarline() && !barlineFitsOrTellsUser(toggle, lyricMeasurement)) {
            return EditResult.REPORTED;
        }

        toggle.line().getSong().withModification(
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_LINE_START), toggle::make);

        return EditResult.MODIFIED;
    }

    private static boolean barlineFitsOrTellsUser(LineStartToggle toggle, LyricMeasurement lyricMeasurement) {
        return FitRefusals.fitsOrTellsUser(
            EditFitGate.judge(toggle, lyricMeasurement), null,
            FitRefusals.elementDoesNotFitAlert(ElementType.SINGLE_BARLINE.kind()));
    }

    public TupletMenuState tupletMenuState() {
        return coordinator.tupletMenuState();
    }

    /**
     * The caller must have {@link #tupletMenuState()} offer {@code grade} among its valid grades,
     * or have a selection that is, grace notes at its ends aside, exactly a tuplet of
     * {@code grade}.
     *
     * @effects the new tuplet replaces each tuplet that shares an element with the selection
     * @effects a tuplet that is exactly the selection is replaced without a report; each other one
     *     is reported with {@link songscribe.dom.ChangeReason.General#REPLACED}
     * @effects each fermata on an element of the new tuplet is removed, without a report
     * @effects when the selection is exactly a tuplet of {@code grade}, nothing changes: this never
     *     deletes a tuplet
     */
    public void makeTuplet(TupletGrade grade) {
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

        var opName = replaced != null ? OpNames.changeTupletGradeName() : OpNames.addTupletName(grade);

        site.line().getSong().withModification(opName, () -> {
            // Removed before the add, which would otherwise displace it with a report entry.
            if (replaced != null) {
                replaced.removeFrom();
            }

            tuplet.addTo();

            // Removed here, ahead of the rule that would report them: making a tuplet removes the
            // fermatas inside it without a report.
            tuplet.removeFermatas();
        });
    }

    /**
     * The caller must have {@link #resolveHairpinAction} answer
     * {@link RangeQueries.HairpinResolution.Applicable} for {@code kind}.
     *
     * @effects each text dynamic strictly between the two ends of the hairpin is removed, and one
     *     on either end stays
     * @effects no dynamic removed is reported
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
        return selectedRangeSatisfies(
            range -> RangeQueries.firstSecondEnding(range) instanceof Spanning.Spanned<Ending>);
    }

    public void makeFirstSecondEnding() {
        var elementRange = requireSelectedRange();

        if (!(RangeQueries.firstSecondEnding(elementRange) instanceof Spanning.Spanned<Ending>(var ending, var _))) {
            throw RuntimeError.exit("the selection cannot form an ending");
        }

        elementRange.line().getSong().withModification(OpNames.makeEndingName(), ending::addTo);
    }


    private enum StemDirectionChange {
        FLIP,
        AUTO
    }

    public boolean canModifyStemDirection() {
        return selectedRangeSatisfies(RangeQueries::canModifyStemDirection);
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
        return selectedRangeSatisfies(RangeQueries::canToggleTrill);
    }

    /** True when {@link #toggleTrill} would remove a trill. */
    public boolean selectionHasTrill() {
        return selectedRangeSatisfies(
            range -> RangeQueries.trillToggle(range) instanceof RangeQueries.TrillToggle.Remove);
    }

    public void toggleTrill() {
        var elementRange = requireSelectedRange();
        var line = elementRange.line();
        var song = line.getSong();

        switch (RangeQueries.trillToggle(elementRange)) {
            case RangeQueries.TrillToggle.Add(var trill) ->
                song.withModification(OpNames.toggleTrillName(), trill::addTo);
            case RangeQueries.TrillToggle.Remove() -> song.withModification(
                OpNames.toggleTrillName(),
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

        elementRange.line().getSong().withModification(
            stemName(change), () -> newStems.forEach(MusicEditOperations::writeStem));
    }

    private static OpName stemName(StemDirectionChange change) {
        return switch (change) {
            case FLIP -> OpNames.flipStemName();
            case AUTO -> OpNames.autoStemName();
        };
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
        return selectedRangeSatisfies(RangeQueries::canChangeTempo);
    }

    public boolean canChangeBeat() {
        return selectedRangeSatisfies(RangeQueries::canChangeBeat);
    }
}
