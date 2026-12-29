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

package songscribe.ui.edit;

import java.awt.Point;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.ProvisionalInsertion;
import songscribe.dom.Slide;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.ViewPx;
import songscribe.error.RuntimeError;
import songscribe.layout.ElementColumn;
import songscribe.layout.InsertionPlacement;
import songscribe.layout.LayoutElementMemo;
import songscribe.message.MessageCenter;
import songscribe.message.notification.GraceEntryDidChangeNotification;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.action.ActionReflector;
import songscribe.ui.component.score.AcceptedInsertion;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.PointerLookup;
import songscribe.ui.component.score.Press;
import songscribe.ui.component.score.PreviewElementManager;


/**
 * The entry of a grace note and its host, from the press that places the grace note until the grace
 * note has a host: either the next note that it is dragged to, or a note that a later click places.
 * A grace note whose entry ends without a host does not stay on the line.
 *
 * <p>A press held for less than {@value #MIN_DRAG_MILLIS} ms is a click, however far the mouse
 * moves. Only a press held for at least that time can remove or connect the grace note.
 *
 * <p>Placing the grace note resets the toolbar to a quarter note with no dot, accidental or
 * articulation. The host carries only what the user chooses after that.
 */
public final class GraceEntry {

    /** How far the mouse may move on screen before a release stops counting as a click. */
    private static final ViewPx CLICK_SLOP = new ViewPx(4);

    /** How far past the grace note's column the cancel and connect thresholds sit. */
    private static final Ss THRESHOLD_SLOP_SS = DocumentScale.toSs(new DocPx(4));

    public static final long MIN_DRAG_MILLIS = 500;

    private final ActionReflector actionReflector;

    /** A grace note entry in progress. */
    private sealed interface ActiveGrace {}

    /** A phase in which the grace note is on the line provisionally, so the entry can be aborted. */
    private sealed interface Unpaired extends ActiveGrace {

        ProvisionalInsertion insertion();

        LineComponent component();

        default NoteElement note() {
            return insertion().note();
        }

        default Line line() {
            return insertion().line();
        }

        default int index() {
            return insertion().index();
        }

        default int hostIndex() {
            return index() + 1;
        }

        /** Null when the grace note's column is not in the layout. */
        default @Nullable ElementColumn column() {
            return component().requireLayoutResult().getElementColumn(note());
        }
    }

    /** The press that placed the grace note. */
    private record PlacingPress(Point screenPoint, long when) {

        PlacingPress(MouseEvent e) {
            this(new Point(e.getXOnScreen(), e.getYOnScreen()), e.getWhen());
        }

        /**
         * Measured by the time each event carries, not the clock at handling, so a busy event
         * thread between two events does not turn a quick click into a drag.
         */
        boolean isHeldForDrag(MouseEvent e) {
            return e.getWhen() - when >= MIN_DRAG_MILLIS;
        }

        boolean isWithinClickSlop(MouseEvent e) {
            var clickSlop = CLICK_SLOP.value();

            return Math.abs(e.getXOnScreen() - screenPoint.x) < clickSlop
                && Math.abs(e.getYOnScreen() - screenPoint.y) < clickSlop;
        }
    }

    /** What a release of the held button does, unless it counts as a click. */
    private sealed interface DragOutcome {

        record Undecided() implements DragOutcome {}

        record Cancel() implements DragOutcome {}

        /** @param host a pitched note */
        record Connect(NoteElement host) implements DragOutcome {}
    }

    /** The button that placed the grace note is still down. */
    private record ButtonHeld(
        ProvisionalInsertion insertion, LineComponent component, PlacingPress press, DragOutcome outcome)
        implements Unpaired {

        ButtonHeld withOutcome(DragOutcome newOutcome) {
            return new ButtonHeld(insertion, component, press, newOutcome);
        }
    }

    /** The grace note waits for a click that places its host. */
    private record AwaitingHost(
        ProvisionalInsertion insertion, LineComponent component, LayoutElementMemo<InsertionPlacement> hostPlace)
        implements Unpaired {

        AwaitingHost(ButtonHeld held) {
            this(held.insertion(), held.component(), new LayoutElementMemo<>());
        }

        /** Null when {@code previewElement} is null, or when {@link #column()} is null. */
        @Nullable InsertionPlacement hostInsertion(@Nullable StaffElement previewElement) {
            if (previewElement == null || column() == null) {
                return null;
            }

            return hostPlace.on(
                component.requireLayoutResult(),
                previewElement,
                (layout, element) -> InsertionPlacement.ofHost(layout, insertion, element)
            );
        }
    }

    /**
     * The pair is being recorded. The insertion is committed, so nothing may project the pair from it
     * or abort it.
     */
    private record Pairing() implements ActiveGrace {}

    /**
     * The preview of the host of a grace note, on the line of that grace note.
     *
     * @param hostIndex the single definition of the host's slot; never work it out from
     *     {@code graceIndex}
     * @param hostXSs the X the host gets when it is inserted as the preview element now stands. It
     *     does not follow the mouse horizontally, but it changes with the pitch of the preview
     *     element.
     * @param shiftForSubsequentElementsSs how far right the elements after the grace note go;
     *     always >= 0
     */
    public record HostPreview(
        int graceIndex, int hostIndex, double hostXSs, double shiftForSubsequentElementsSs) {}

    /** Null when no grace note entry is in progress. */
    @Nullable
    private ActiveGrace activeGrace = null;

    private final PreviewElementManager previewManager;

    private final EntryState entryState;

    private final MessageCenter messageCenter;

    public GraceEntry(
        ActionReflector actionReflector,
        PreviewElementManager previewManager,
        EntryState entryState,
        MessageCenter messageCenter
    ) {
        this.messageCenter = messageCenter;
        this.actionReflector = actionReflector;
        this.previewManager = previewManager;
        this.entryState = entryState;
    }

    public boolean isInProgress() {
        return activeGrace != null;
    }

    public boolean isPendingCancel(StaffElement element) {
        return activeGrace instanceof ButtonHeld held
            && held.outcome() instanceof DragOutcome.Cancel
            && element == held.note();
    }

    /**
     * The pending glissando is not on the note: the note's slide stays as it was until the
     * release.
     *
     * @return the grace note of {@code line} that a release would connect to its host, or null when
     *     there is none
     */
    public @Nullable NoteElement pendingConnectNoteOn(Line line) {
        return activeGrace instanceof ButtonHeld held
            && held.outcome() instanceof DragOutcome.Connect
            && held.line() == line
            ? held.note()
            : null;
    }

    /**
     * Call after each change of the preview element, a change in place included, and before anything
     * reads the place of the host. Otherwise the host's place stays that of the old preview.
     */
    public void previewDidChange() {
        if (activeGrace instanceof AwaitingHost waiting) {
            waiting.hostPlace().invalidate();
        }
    }

    /**
     * @return null when no grace note on {@code lineComponent} waits for its host (the button that
     *     placed it is still held, the host is already placed, or the grace note is on another line),
     *     when there is no preview element, or when the grace note's column is not in the layout of
     *     the line
     */
    public @Nullable HostPreview hostPreviewOn(LineComponent lineComponent) {
        if (!(activeGrace instanceof AwaitingHost waiting) || lineComponent != waiting.component()) {
            return null;
        }

        var hostInsertion = waiting.hostInsertion(previewManager.getPreviewElement());

        if (hostInsertion == null) {
            return null;
        }

        return new HostPreview(
            waiting.index(),
            waiting.hostIndex(),
            hostInsertion.xSs(),
            hostInsertion.shiftForSubsequentElementsSs());
    }

    /** @return what the press and its click belong to, or null when the press is not for the entry */
    public @Nullable Press mousePressed(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> pressToPlaceGraceNote(lineComponent, e);
            case ButtonHeld _ -> new Press.GraceNote();
            case AwaitingHost _, Pairing _ -> new Press.Host();
        };
    }

    /**
     * @return null when the press is not one with the grace note tool at a place that the preview
     *     owns. A press that the entry owns enters a grace note only in a gap that accepts one.
     */
    private @Nullable Press pressToPlaceGraceNote(LineComponent lineComponent, MouseEvent e) {
        if (!(previewManager.getPreviewElement() instanceof NoteElement previewNote)
            || previewNote.getType() != ElementType.GRACE_QUAVER) {
            return null;
        }

        if (!previewManager.isPreviewClickTarget(lineComponent)) {
            return null;
        }

        if (previewManager.clickInserts(lineComponent)) {
            enterGraceNote(lineComponent, previewNote, e);
        }

        return new Press.GraceNote();
    }

    /** @return true when the event is consumed */
    public boolean mouseReleased(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> false;
            case ButtonHeld held -> {
                releaseHeldButton(held, e);
                yield true;
            }
            case AwaitingHost _, Pairing _ -> true;
        };
    }

    private void releaseHeldButton(ButtonHeld grace, MouseEvent e) {
        if (grace.press().isWithinClickSlop(e)) {
            awaitHost(grace);
            return;
        }

        // Not the outcome that the last drag event stored: a mouse that then holds still sends no
        // other drag event, although the press can by now be long enough to be a drag.
        switch (dragOutcome(grace, e)) {
            case DragOutcome.Cancel _ -> abort(grace);
            case DragOutcome.Connect connect -> joinToNextNote(grace, connect);
            case DragOutcome.Undecided _ -> awaitHost(grace);
        }
    }

    /** @return true when the event is consumed */
    public boolean mouseMoved(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> false;
            case AwaitingHost _ -> false;
            case ButtonHeld _, Pairing _ -> true;
        };
    }

    /** @return true when the event is consumed */
    public boolean mouseDragged(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> false;
            case ButtonHeld held -> {
                dragFromGraceNote(held, e);
                yield true;
            }
            case AwaitingHost _, Pairing _ -> true;
        };
    }

    private void dragFromGraceNote(ButtonHeld grace, MouseEvent e) {
        var outcome = dragOutcome(grace, e);

        // The pending glissando is drawn from this value by LineRenderer — the grace note's
        // slide state must not be touched here: an untracked mid-drag mutation would leak
        // into the before-state clone of the commit path's tracked SLIDE modification,
        // making undo of the connect step leave the glissando behind.
        if (!outcome.equals(grace.outcome())) {
            activeGrace = grace.withOutcome(outcome);
            grace.component().repaint();
        }
    }

    private static DragOutcome dragOutcome(ButtonHeld grace, MouseEvent e) {
        if (!grace.press().isHeldForDrag(e)) {
            return new DragOutcome.Undecided();
        }

        var mouseXSs = mouseXSs(grace, e);

        if (isLeftOfGraceNote(grace, mouseXSs)) {
            return new DragOutcome.Cancel();
        }

        var line = grace.line();
        var hostIndex = grace.hostIndex();

        if (isRightOfGraceNote(grace, mouseXSs)
            && hostIndex < line.elementCount()
            && line.getElement(hostIndex) instanceof NoteElement host
            && host.getType().isPitchedNote()) {
            return new DragOutcome.Connect(host);
        }

        return new DragOutcome.Undecided();
    }

    /**
     * For a click whose press {@link #mousePressed} gave to {@link Press.Host}. Does
     * nothing when no grace note waits for its host.
     */
    public void mouseClicked(LineComponent lineComponent, MouseEvent e) {
        if (!(activeGrace instanceof AwaitingHost grace)) {
            return;
        }

        if (lineComponent != grace.component()
            || isLeftOfGraceNote(grace, mouseXSs(grace, e))
            || !previewManager.isPreviewClickTarget(lineComponent)) {

            abort(grace);
            return;
        }

        placeHost(grace);
    }

    /**
     * Removes a grace note that has no host yet, with no undo step. A pair that is being recorded
     * stays. Call it while the grace note's song is still the one that the score shows, because the
     * removal changes that song.
     */
    public void cancel() {
        if (activeGrace instanceof Unpaired grace) {
            abort(grace);
        }
    }

    private void enterGraceNote(
        LineComponent lineComponent,
        NoteElement previewNote,
        MouseEvent e
    ) {
        var accepted = previewManager.acceptGraceNote(lineComponent, previewNote);

        if (accepted == null) {
            resetState();
            return;
        }

        // A lone grace note is not undoable: it becomes part of an undo step only once it is
        // paired with a host note, whose bracket commits the provisional insertion.
        var provisional = AcceptedInsertion.landProvisionally(accepted);

        // No SongDidChangeNotification fires for a provisional insertion, so invalidate
        // the line's layout directly to lay out and render the new grace note.
        lineComponent.invalidateLayout();

        entryState.reset();

        // The entry must be in progress before the message is posted, so that
        // UIAction.enableFromGraceEntry disables the actions lacking ENABLED_DURING_GRACE_ENTRY.
        activeGrace = new ButtonHeld(provisional, lineComponent, new PlacingPress(e), new DragOutcome.Undecided());

        messageCenter.post(new GraceEntryDidChangeNotification());

        // The reset of the entry state above placed a preview under the pointer, and none may show
        // until the grace note waits for its host.
        previewManager.refreshPreview();
    }

    private void awaitHost(ButtonHeld held) {
        var grace = new AwaitingHost(held);
        activeGrace = grace;

        // The line can still show the outcome of a drag that ended as a click.
        grace.component().repaint();

        var hostInsertion = grace.hostInsertion(previewManager.getPreviewElement());

        if (hostInsertion == null) {
            abort(grace);
            return;
        }

        if (!hostInsertion.fits()) {
            abort(grace);
            OptionDialogs.showErrorMessage(
                SwingUtilities.getWindowAncestor(grace.component()),
                Strings.ALERT_TITLE_INSERT_ERROR,
                LocalizedMessage.of(Strings.ERROR_GRACE_NOTE_HOST_NO_ROOM)
            );
            return;
        }

        // After a drag, the pointer can be on another line than the one that the last mouse event was for.
        previewManager.findMouseLineAndRefreshPreview(PointerLookup.BLOCKED_BY_ANY_WINDOW);
    }

    private void joinToNextNote(ButtonHeld grace, DragOutcome.Connect connect) {
        // Checking the host's pitch before the modification bracket opens refuses a same-pitch
        // pairing leaving no undo step.
        if (grace.insertion().soundsPitchOfNextNote()) {
            refuseSamePitch(grace);
            return;
        }

        pair(grace, connect::host);
    }

    private void placeHost(AwaitingHost grace) {
        if (!(previewManager.getPreviewElement() instanceof NoteElement previewNote)) {
            throw RuntimeError.exit("the preview element of the host of a grace note is not a note");
        }

        // Checking the host's pitch before the modification bracket opens refuses a same-pitch
        // pairing leaving no undo step.
        if (grace.insertion().soundsPitchOfHostToInsert(previewNote)) {
            refuseSamePitch(grace);
            return;
        }

        // A host note to insert passes its gate before the bracket opens, with its pitch now
        // known, so its accidental is measured. The answer is null for a host that the line has no
        // room for, after the gate has shown its alert. It records nothing, and the grace note goes
        // with the entry.
        var hostInsertion = previewManager.acceptHost(grace.component(), grace.insertion(), previewNote);

        if (hostInsertion == null) {
            abort(grace);
            return;
        }

        pair(grace, hostInsertion::land);
    }

    private void refuseSamePitch(Unpaired grace) {
        var window = SwingUtilities.getWindowAncestor(grace.component());

        // abort() removes the grace note before showErrorMessage pumps the EDT, so no
        // intervening repaint renders its (never-added) connecting slide.
        abort(grace);

        OptionDialogs.showErrorMessage(
            window,
            Strings.ALERT_TITLE_GRACE_NOTE_ERROR,
            LocalizedMessage.of(Strings.ERROR_GRACE_NOTE_SAME_PITCH)
        );
    }

    /** @param landHost gives the host note, and is run inside the modification bracket */
    private void pair(Unpaired grace, Supplier<? extends StaffElement> landHost) {
        var note = grace.note();
        var line = grace.line();
        var graceNoteIndex = grace.index();

        // The song change that the bracket posts places the preview while the entry is in progress.
        activeGrace = new Pairing();

        line.getSong().withModification(() -> {
            // Before the host lands, while the element after the grace note is still the one the
            // grace note was inserted in front of.
            grace.insertion().commit();

            var hostNote = landHost.get();

            line.write(note, new ElementWrite.SetSlide(Slide.GLISSANDO));

            // Runs after the glissando: the pair must be established for the sync to converge.
            line.normalizeGracePair(graceNoteIndex);

            // The entry must still be a Pairing when this runs: the layout of the line is stale then,
            // and only an entry in progress keeps the new preview element from being placed on it.
            line.getSong().whenAccepted(() -> actionReflector.takeChoicesFrom(hostNote));
        });

        resetState();
    }

    /** Leaves no undo step: a cancelled operation must not appear in the undo history. */
    private void abort(Unpaired grace) {
        grace.insertion().abort();

        // No SongDidChangeNotification fires for an aborted provisional insertion, so
        // invalidate the line's layout directly to reflect the removal.
        grace.component().invalidateLayout();

        resetState();
    }

    private void resetState() {
        // The entry must be over before the message is posted, so that
        // UIAction.enableFromGraceEntry enables the actions lacking ENABLED_DURING_GRACE_ENTRY again.
        activeGrace = null;

        messageCenter.post(new GraceEntryDidChangeNotification());

        // An abort posts no song change. A pairing posts one while the entry is still in
        // progress, when the preview has no position. The host preview's connecting glissando
        // also shows only while a grace note awaits its host, and nothing else takes its overlay
        // down.
        previewManager.reanchorPreviewElement();
    }

    /** False when {@link Unpaired#column()} is null. */
    private static boolean isLeftOfGraceNote(Unpaired grace, double xSs) {
        var graceColumn = grace.column();
        return graceColumn != null && xSs <= graceColumn.getXSs() - THRESHOLD_SLOP_SS.value();
    }

    /** False when {@link Unpaired#column()} is null. */
    private static boolean isRightOfGraceNote(Unpaired grace, double xSs) {
        var graceColumn = grace.column();
        return graceColumn != null && xSs >= graceColumn.getRightEdgeXSs() + THRESHOLD_SLOP_SS.value();
    }

    private static double mouseXSs(Unpaired grace, MouseEvent e) {
        return grace.component().layoutXSs(e.getX());
    }
}
