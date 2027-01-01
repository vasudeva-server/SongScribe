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
package songscribe.ui.dialog;

import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Line;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.dom.TempoChangeAttachment;
import songscribe.hit.HitTarget;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.util.Copyable;

/**
 * The controller of a {@link MarkDialog} that edits an attachment of an element.
 *
 * <p>{@link #read()} answers {@code null} when the element has no attachment of this kind yet, and every
 * gathered value then counts as a change.
 *
 * @param <T> the attachment's value type. Its {@code equals} must compare by value, as
 *            {@link #differFromRead} states
 */
public abstract sealed class AttachmentDialogController<T extends Copyable<T>>
    extends DialogController<@Nullable T, T>
    permits AnnotationController, MetronomeDialogController {

    /** What a write does to the element's attachment. */
    public enum AttachmentOp { ADD, CHANGE, REMOVE }

    private final StaffElement element;

    /**
     * @param element is on a line
     */
    protected AttachmentDialogController(StaffElement element) {
        this.element = element;
    }

    protected final StaffElement element() {
        return element;
    }

    @Override
    protected final boolean wouldChange(T values) {
        return differFromRead(values);
    }

    protected abstract OpName opName(AttachmentOp op);

    protected abstract AttachmentKind<?> kind();

    protected final AfterCommit modifyElement(AttachmentOp op, ElementWrite<StaffElement> write) {
        var line = element.requireParentLine();

        return AfterCommit.from(line.getSong().edit(opName(op), () -> line.write(element, write)));
    }

    protected final AttachmentOp commitOp() {
        return read() == null ? AttachmentOp.ADD : AttachmentOp.CHANGE;
    }

    /**
     * Final, so no subclass can remove an attachment outside a bracket.
     *
     * @return {@code null} when the element carries no mark of this controller's kind
     */
    @Override
    protected final @Nullable Supplier<AfterCommit> removal() {
        return read() == null
            ? null
            : () -> modifyElement(AttachmentOp.REMOVE, new ElementWrite.RemoveAttachment(kind()));
    }

    /**
     * @param target live on its element's line
     * @return false for a fermata and a dynamic, which have no editable properties
     */
    public static boolean edit(
        MainFrame mainFrame, MessageCenter messageCenter, HitTarget.Attachment target
    ) {
        var markedElement = target.element();

        // Exhaustive by sealing: a new attachment kind fails to compile here rather than
        // silently answering "not editable".
        var dialog = switch (target.requireAttachment()) {
            case AnnotationAttachment ignored -> annotationDialog(mainFrame, messageCenter, markedElement);
            case BeatChangeAttachment ignored -> beatChangeDialog(mainFrame, markedElement);
            case TempoChangeAttachment ignored -> tempoChangeDialog(mainFrame, messageCenter, markedElement);
            case FermataAttachment ignored -> null;
            case DynamicAttachment ignored -> null;
        };

        if (dialog == null) {
            return false;
        }

        dialog.show();
        return true;
    }

    /**
     * The selection must meet the precondition of
     * {@link songscribe.ui.selection.SelectionCoordinator#requireSingleSelectedElement}, and the
     * selected element's type must be able to hold an annotation ({@link ElementType#canHold}).
     */
    public static void editAnnotationOnSelection(MainFrame mainFrame, MessageCenter messageCenter) {
        openOnSelection(mainFrame, element -> annotationDialog(mainFrame, messageCenter, element));
    }

    /**
     * The selection must meet the precondition of
     * {@link songscribe.ui.selection.SelectionCoordinator#requireSingleSelectedElement}, the
     * selected element's type must be able to hold a beat change ({@link ElementType#canHold}),
     * and its line must take one there ({@link Line#takesBeatChangeAt}).
     */
    public static void editBeatChangeOnSelection(MainFrame mainFrame) {
        openOnSelection(mainFrame, element -> beatChangeDialog(mainFrame, element));
    }

    /**
     * The selection must meet the precondition of
     * {@link songscribe.ui.selection.SelectionCoordinator#requireSingleSelectedElement}, the
     * selected element's type must be able to hold a tempo change ({@link ElementType#canHold}),
     * and its line must take one there ({@link Line#takesTempoChangeAt}).
     */
    public static void editTempoChangeOnSelection(MainFrame mainFrame, MessageCenter messageCenter) {
        openOnSelection(mainFrame, element -> tempoChangeDialog(mainFrame, messageCenter, element));
    }

    private static void openOnSelection(
        MainFrame mainFrame,
        Function<StaffElement, MarkDialog<?>> dialogFactory
    ) {
        var selectedElement = mainFrame.getScoreView().getSelectionCoordinator().requireSingleSelectedElement();

        dialogFactory.apply(selectedElement).show();
    }

    private static AnnotationDialog annotationDialog(
        MainFrame mainFrame, MessageCenter messageCenter, StaffElement element
    ) {
        return new AnnotationDialog(mainFrame, messageCenter, new AnnotationController(element).ops());
    }

    private static BeatChangeDialog beatChangeDialog(MainFrame mainFrame, StaffElement element) {
        return new BeatChangeDialog(mainFrame, new BeatChangeController(element).ops());
    }

    private static TempoDialog tempoChangeDialog(
        MainFrame mainFrame, MessageCenter messageCenter, StaffElement element
    ) {
        return new TempoDialog(
            mainFrame, messageCenter, TempoDialog.Subject.CHANGE, new TempoChangeController(element).ops());
    }
}
