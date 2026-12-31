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

package songscribe.ui.component.score;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Dots;
import songscribe.dom.DottableElement;
import songscribe.dom.ElementSubstitution;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.OpName;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProvisionalInsertion;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;
import songscribe.dom.StartingMark;
import songscribe.engraving.StaffPosition;
import songscribe.layout.EditFitGate;
import songscribe.ui.FitRefusals;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.component.StartingMarkPrompt;
import songscribe.ui.edit.EditModeManager;
import songscribe.undo.OpNames;

/**
 * Turns a click on the hover preview into an edit: an append, an insert, or a replacement.
 */
final class PreviewElementInserter {

    private PreviewElementInserter() {
    }

    /**
     * A grace-note preview is refused: a grace note enters a line only through a grace note entry,
     * via {@link #acceptGraceNote}.
     */
    static void handleClick(LineComponent lineComponent, PreviewElementManager.PreviewClick click) {
        var previewElement = click.previewElement();

        if (previewElement.getType().isGraceNote()) {
            return;
        }

        var opLabel = OpNames.addName(previewElement.getType());

        switch (click.effect()) {
            case BLOCKED_ON_FINAL_BAR, NO_INSERTION, REFUSED -> {
            }
            case REPLACES_FINAL_BAR -> replaceFinalBar(lineComponent, click, opLabel);
            case REPLACES -> replaceElement(lineComponent, click, opLabel);
            case INSERTS -> insertElement(lineComponent, click, opLabel);
        }
    }

    private static void replaceFinalBar(
        LineComponent lineComponent, PreviewElementManager.PreviewClick click, OpName opLabel) {

        var line = click.line();
        var insertionIndex = click.insertionIndex();
        var replacement =
            StaffElement.convertedFrom(click.previewElement().getType(), line.getElement(insertionIndex));
        var edit = ProjectedEdit.substituting(line, new TreeMap<>(Map.of(insertionIndex, replacement))).settled();

        if (!fits(lineComponent, edit, FitRefusals.elementDoesNotFitAlert(replacement.getType().kind()))) {
            return;
        }

        editClearingSelection(lineComponent, opLabel, () -> line.setElement(insertionIndex, replacement));
    }

    private static void replaceElement(
        LineComponent lineComponent, PreviewElementManager.PreviewClick click, OpName opLabel) {

        var line = click.line();
        var insertionIndex = click.insertionIndex();

        // The replacement is built and gated before the bracket opens, so a refusal leaves
        // nothing recorded and no undo step.
        var existing = line.getElement(insertionIndex);
        var replacement = replacementFor(click, existing);
        var substitution = new ElementSubstitution(line, insertionIndex, replacement);
        var edit = substitution.projectedEdit();

        if (!fits(lineComponent, edit, FitRefusals.elementDoesNotFitAlert(replacement.getType().kind()))) {
            return;
        }

        var startingMarkStep = StartingMarkPrompt.ask(StartingMark.ofEdit(edit));

        if (startingMarkStep == null) {
            return;
        }

        editClearingSelection(lineComponent, opLabel, () -> {
            lineComponent.getScoreView().editMode().elementWasPlaced(line, substitution.make());
            startingMarkStep.run();
        });
    }

    private static void insertElement(
        LineComponent lineComponent, PreviewElementManager.PreviewClick click, OpName opLabel) {

        var line = click.line();
        var insertionIndex = click.insertionIndex();
        var previewElement = click.previewElement();
        var inserting = ProjectedEdit.inserting(line, insertionIndex, List.of(previewElement)).settled();
        var projectedLine = inserting.projectedLine();
        var joinedRepeatIndex = projectedLine.joinedRepeatIndex(inserting.settledIndex());

        if (joinedRepeatIndex != null) {
            var neighborIndex = line.getElementIndex(projectedLine.getElement(joinedRepeatIndex));
            editClearingSelection(lineComponent, opLabel, () ->
                joinRepeatInto(lineComponent.getScoreView().editMode(), line, neighborIndex));
            return;
        }

        var accepted = accept(
            lineComponent, inserting, previewElement,
            FitRefusals.elementDoesNotFitAlert(previewElement.getType().kind()));

        if (accepted != null) {
            editClearingSelection(lineComponent, opLabel, accepted::land);
        }
    }

    /**
     * A refused edit keeps the selection.
     */
    private static void editClearingSelection(LineComponent lineComponent, OpName opLabel, Runnable body) {
        var song = lineComponent.getLine().getSong();

        song.withModification(opLabel, () -> {
            song.whenAccepted(lineComponent.getScoreView().getSelectionCoordinator()::clearSelection);
            body.run();
        });
    }

    /**
     * Nothing is inserted here; the caller lands the result.
     *
     * @return {@code null} when the line, or another line that the edit changes, has no room; the
     *     user has then seen the alert
     */
    static @Nullable AcceptedInsertion<NoteElement> acceptGraceNote(
        LineComponent lineComponent, PreviewElementManager.PreviewClick click, NoteElement previewNote) {

        var noRoom = new FitRefusals.EditedLineFullAlert(
            Strings.ALERT_TITLE_GRACE_NOTE_ERROR, LocalizedMessage.of(Strings.ERROR_GRACE_NOTE_NO_ROOM));

        var edit = ProjectedEdit.inserting(click.line(), click.insertionIndex(), List.of(previewNote)).settled();

        return accept(lineComponent, edit, previewNote, noRoom);
    }

    static @Nullable AcceptedInsertion<NoteElement> acceptHost(
        LineComponent lineComponent, ProvisionalInsertion graceInsertion, NoteElement previewNote) {

        return accept(
            lineComponent, graceInsertion.projectedPairing(previewNote), previewNote,
            FitRefusals.elementDoesNotFitAlert(previewNote.getType().kind()));
    }

    /**
     * Mutates nothing on the line.
     *
     * @param edit inserts {@code element} alone, and is not made yet
     * @return {@code null} when the edited line or another line that the edit changes has no room
     */
    private static <E extends StaffElement> @Nullable AcceptedInsertion<E> accept(
        LineComponent lineComponent, ProjectedEdit edit, E element, FitRefusals.EditedLineFullAlert editedLineFull) {

        if (!fits(lineComponent, edit, editedLineFull)) {
            return null;
        }

        return new AcceptedInsertion<>(
            lineComponent.getScoreView().editMode(), edit.line(), edit.landingIndex(), element);
    }

    /**
     * The caller must hold a modification bracket.
     *
     * @param neighborIndex the index of the repeat on the line that the clicked one joins
     */
    private static void joinRepeatInto(EditModeManager editMode, Line line, int neighborIndex) {
        line.setElement(neighborIndex, line.joinedRepeatFrom(neighborIndex));
        editMode.elementWasPlaced(line, neighborIndex);
    }

    /**
     * @return a detached element, in no line, whose accidental state is the preview's; the preview
     *     element of {@code click} and {@code existing} are untouched
     */
    private static StaffElement replacementFor(PreviewElementManager.PreviewClick click, StaffElement existing) {
        var previewElement = click.previewElement();

        // The replacement and the preview are of the same type, so they are the same leaf: the
        // note-entry attributes the preview carries are exactly the ones the replacement takes.
        var replacement = StaffElement.convertedFrom(previewElement.getType(), existing);
        var dots = DottableElement.dotsOf(previewElement);

        switch (replacement) {
            case NoteElement note when previewElement instanceof NoteElement previewNote ->
                ElementWrite.writeDetached(note, noteEntryWrites(previewNote, dots, click.hover().staffPosition()));
            case RestElement rest -> ElementWrite.writeDetached(rest, new ElementWrite.SetDots(dots));
            default -> {
            }
        }

        return replacement;
    }

    private static List<ElementWrite<? super NoteElement>> noteEntryWrites(
        NoteElement previewNote, Dots dots, StaffPosition hoverStaffPosition) {

        // The preview note is Chosen or Adopting; the walk in the fit gate decides what the
        // replacement sounds and stamps it before the replacement lands.
        //
        // Articulations are a note-entry decoration the user sets on the preview element via
        // the toolbar/menu, exactly like the accidental. They are carried over from the
        // preview, overriding any inherited from the existing element. Other attachments
        // (dynamics, annotations, trills, fermata) are not preview-settable, so they remain
        // copied from the existing element by the conversion.
        return List.of(
            new ElementWrite.SetDots(dots),
            ElementWrite.accidentalIntentOf(previewNote),
            new ElementWrite.CopyArticulations(previewNote),
            new ElementWrite.SetStaffPosition(hoverStaffPosition),
            new ElementWrite.SetStem(previewNote.stem())
        );
    }

    /** @param edit not made yet */
    private static boolean fits(
        LineComponent lineComponent, ProjectedEdit edit, FitRefusals.EditedLineFullAlert editedLineFull) {

        return FitRefusals.fitsOrTellsUser(
            EditFitGate.judge(edit, lineComponent.getScoreView().getLyricMeasurement()), null, editedLineFull);
    }
}
