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
import songscribe.layout.PreviewSlot;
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

    private record PreviewClick(Line line, PreviewElementManager.PreviewHover hover, StaffElement previewElement) {

        int insertionIndex() {
            return hover.slot().index();
        }

        boolean overElement() {
            return hover.slot() instanceof PreviewSlot.OnElement;
        }

        boolean appends() {
            return insertionIndex() == line.elementCount();
        }
    }

    /**
     * {@code null} when the preview element owns no click there.
     */
    private static @Nullable PreviewClick resolveClick(LineComponent lc) {
        if (!PreviewElementManager.isPreviewClickTarget(lc)) {
            return null;
        }

        var line = lc.getLine();
        var hover = PreviewElementManager.hover();
        var previewElement = PreviewElementManager.getPreviewElement();

        if (hover == null || previewElement == null) {
            return null;
        }

        // Belt-and-braces: block a click on a terminal that the preview element cannot replace.
        // trackMouse already clears the preview there.
        if (PreviewElementManager.isPositionBlockedByTerminal(line, hover.slot())) {
            return null;
        }

        return new PreviewClick(line, hover, previewElement);
    }

    /**
     * A grace-note preview is refused: a grace note enters a line only through a grace note entry,
     * via {@link #acceptGraceNote}.
     */
    static void handleClick(LineComponent lc) {
        var click = resolveClick(lc);

        if (click == null) {
            return;
        }

        var line = click.line();
        var hover = click.hover();
        var previewElement = click.previewElement();
        var insertionIndex = click.insertionIndex();
        var overElement = click.overElement();
        var song = line.getSong();

        if (previewElement.getType().isGraceNote()) {
            return;
        }

        var opLabel = OpNames.addName(previewElement.getType());

        // A direct click on the terminal replaces it, when the active preview element can legally
        // take that place. This bypasses the normal insertion path entirely.
        if (overElement && isDirectClickOnTerminal(line, insertionIndex)) {
            var terminalType = previewElement.getType().terminalType();

            if (terminalType != null && song.canReplaceTerminal(terminalType)) {
                var replacement =
                    StaffElement.convertedFrom(previewElement.getType(), line.getElement(insertionIndex));
                var edit = ProjectedEdit.substituting(
                    line, new TreeMap<>(Map.of(insertionIndex, replacement)));

                if (!fits(lc, edit, FitRefusals.elementDoesNotFitAlert(replacement.getType().kind()))) {
                    return;
                }

                editClearingSelection(lc, opLabel, () -> line.setElement(insertionIndex, replacement));
                return;
            }
        }

        if (PreviewElementManager.isBreathMarkInsertionBlocked(previewElement, line, hover.slot())) {
            return;
        }

        // A grace note, a key change and the barline a key change sits behind may never be
        // replaced, and a barline may not take the first place in the song — ignore the click.
        if (overElement && !line.canReplaceElementAt(insertionIndex, previewElement.getType())) {
            return;
        }

        // Every gap slot trackMouse hides the ghost for is refused here on the same rule —
        // ignore the click.
        if (!overElement && !line.canInsertRunAt(insertionIndex, List.of(previewElement))) {
            return;
        }

        // Decided once and used both to gate and to act, so the gate never judges a different
        // edit from the one the click then makes.
        var appends = click.appends();
        var replacesExisting = !appends && overElement;

        if (replacesExisting) {
            // The replacement is built and gated before the bracket opens, so a refusal leaves
            // nothing recorded and no undo step.
            var existing = line.getElement(insertionIndex);
            var replacement = replacementFor(previewElement, existing, hover.staffPosition());
            var substitution = new ElementSubstitution(line, insertionIndex, replacement);
            var edit = substitution.projectedEdit();

            if (!fits(lc, edit, FitRefusals.elementDoesNotFitAlert(replacement.getType().kind()))) {
                return;
            }

            var startingMarkStep = StartingMarkPrompt.ask(StartingMark.ofEdit(edit));

            if (startingMarkStep == null) {
                return;
            }

            editClearingSelection(lc, opLabel, () -> {
                EditModeManager.elementWasPlaced(line, substitution.make());
                startingMarkStep.run();
            });
            return;
        }

        var inserting = ProjectedEdit.inserting(line, insertionIndex, List.of(previewElement));
        var projectedLine = inserting.projectedLine();
        var joinedRepeatIndex = projectedLine.joinedRepeatIndex(insertionIndex);

        if (joinedRepeatIndex != null) {
            var neighborIndex = line.getElementIndex(projectedLine.getElement(joinedRepeatIndex));
            editClearingSelection(lc, opLabel, () -> joinRepeatInto(line, neighborIndex));
            return;
        }

        var accepted = accept(
            lc, inserting, previewElement, FitRefusals.elementDoesNotFitAlert(previewElement.getType().kind()));

        if (accepted != null) {
            editClearingSelection(lc, opLabel, accepted::land);
        }
    }

    /**
     * A refused edit keeps the selection.
     */
    private static void editClearingSelection(LineComponent lc, OpName opLabel, Runnable body) {
        var song = lc.getLine().getSong();

        song.withModification(opLabel, () -> {
            song.whenAccepted(lc.getScoreView()::clearSelection);
            body.run();
        });
    }

    /**
     * Nothing is inserted here; the caller lands the result.
     *
     * @return {@code null} when the insertion may not go ahead: the preview owns no click on
     *     {@code lc}, the slot is refused, or {@link #accept} refused it for want of room
     * @param previewNote the note that is the current preview element
     */
    static @Nullable AcceptedInsertion<NoteElement> acceptGraceNote(LineComponent lc, NoteElement previewNote) {
        var click = insertionClick(lc);

        if (click == null) {
            return null;
        }

        var noRoom = new FitRefusals.EditedLineFullAlert(
            Strings.ALERT_TITLE_GRACE_NOTE_ERROR, LocalizedMessage.of(Strings.ERROR_GRACE_NOTE_NO_ROOM));

        return accept(
            lc, ProjectedEdit.inserting(click.line(), click.insertionIndex(), List.of(previewNote)), previewNote,
            noRoom);
    }

    /**
     * For the host of the grace note that {@code graceInsertion} put on the line. Call it only while
     * {@link PreviewElementManager#isPreviewClickTarget} holds for {@code lc}.
     *
     * @return {@code null} when the line, or another line that the edit changes, has no room; the
     *     user has then seen the alert
     */
    static @Nullable AcceptedInsertion<NoteElement> acceptHost(
        LineComponent lc, ProvisionalInsertion graceInsertion, NoteElement previewNote) {

        return accept(
            lc, graceInsertion.projectedPairing(previewNote), previewNote,
            FitRefusals.elementDoesNotFitAlert(previewNote.getType().kind()));
    }

    /**
     * {@code null} when the preview element owns no click there, or when nothing may be inserted
     * there.
     */
    private static @Nullable PreviewClick insertionClick(LineComponent lc) {
        var click = resolveClick(lc);

        return click != null && click.line().canInsertElementAt(click.insertionIndex()) ? click : null;
    }

    /**
     * Mutates nothing on the line.
     *
     * @param edit inserts {@code element} alone, and is not made yet
     * @return {@code null} when the edited line or another line that the edit changes has no room
     */
    private static <E extends StaffElement> @Nullable AcceptedInsertion<E> accept(
        LineComponent lc, ProjectedEdit edit, E element, FitRefusals.EditedLineFullAlert editedLineFull) {

        if (!fits(lc, edit, editedLineFull)) {
            return null;
        }

        return new AcceptedInsertion<>(edit.line(), edit.index(), element);
    }

    /**
     * The caller must hold a modification bracket.
     *
     * @param neighborIndex the index of the repeat on the line that the clicked one joins
     */
    private static void joinRepeatInto(Line line, int neighborIndex) {
        line.setElement(neighborIndex, line.joinedRepeatFrom(neighborIndex));
        EditModeManager.elementWasPlaced(line, neighborIndex);
    }

    /**
     * @return a detached element, in no line, whose accidental state is the preview's;
     *     {@code previewElement} and {@code existing} are untouched
     */
    private static StaffElement replacementFor(
        StaffElement previewElement, StaffElement existing, StaffPosition hoverStaffPosition) {

        // The replacement and the preview are of the same type, so they are the same leaf: the
        // note-entry attributes the preview carries are exactly the ones the replacement takes.
        var replacement = StaffElement.convertedFrom(previewElement.getType(), existing);
        var dots = DottableElement.dotsOf(previewElement);

        switch (replacement) {
            case NoteElement note when previewElement instanceof NoteElement previewNote ->
                ElementWrite.writeDetached(note, noteEntryWrites(previewNote, dots, hoverStaffPosition));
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
        LineComponent lc, ProjectedEdit edit, FitRefusals.EditedLineFullAlert editedLineFull) {

        return FitRefusals.fitsOrTellsUser(
            EditFitGate.judge(edit, lc.getLyricMeasurement()), null, editedLineFull);
    }

    private static boolean isDirectClickOnTerminal(Line line, int xIndex) {
        return line.isTerminalAt(xIndex);
    }
}
