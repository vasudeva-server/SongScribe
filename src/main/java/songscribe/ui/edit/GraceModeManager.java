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
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.DocumentScale;
import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProvisionalInsertion;
import songscribe.dom.Slide;
import songscribe.dom.StaffElement;
import songscribe.dom.ViewPx;
import songscribe.layout.ElementColumnBuilder;
import songscribe.layout.HorizontalSpacingCalculator;
import songscribe.layout.InsertionSpacingCalculator;
import songscribe.message.mutation.ElementField;
import songscribe.message.notification.GraceModeStateDidChangeNotification;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.selection.SelectionCoordinator;

import static songscribe.message.MessageCenter.post;

/**
 * Manages the grace note pairing state machine.
 *
 * <p>A press held for less than {@value #MIN_DRAG_MILLIS} ms is a click, however far the mouse
 * moves. Only a press held for at least that time can remove or connect the grace note.
 */
public final class GraceModeManager {

    public enum State {
        INACTIVE,
        GRACE_NOTE,
        GRACE_NOTE_INSERT,
        GRACE_NOTE_PAIRED,
        FINISH
    }

    private static final int GRACE_SLOP_PX = 4;
    public static final long MIN_DRAG_MILLIS = 500;

    @Nullable
    private static GraceModeManager instance = null;

    private final SelectionCoordinator selectionCoordinator;

    private State state = State.INACTIVE;

    /** Present whenever {@link #state} is not {@link State#INACTIVE}. */
    private record ActiveGrace(ProvisionalInsertion insertion, NoteElement note, LineComponent component) {

        Line line() {
            return insertion.line();
        }

        int index() {
            return insertion.index();
        }
    }

    @Nullable
    private ActiveGrace activeGrace = null;

    // The locked x, grace index, preview element and layout are all fixed from entry to
    // GRACE_NOTE_INSERT until the user clicks or cancels, so this is not recomputed per paint frame.
    private InsertionSpacingCalculator.@Nullable InsertionResult cachedHostInsertion;

    @Nullable
    private Point mouseDownPoint;

    private long mouseDownTime;

    private boolean justEnteredInsert = false;

    private boolean pendingCancel = false;

    private boolean pendingConnect = false;

    public GraceModeManager(SelectionCoordinator selectionCoordinator) {
        this.selectionCoordinator = selectionCoordinator;
        instance = this;
    }

    public static boolean isActive() {
        return instance != null && instance.isInProgress();
    }

    public boolean isInProgress() {
        return state != State.INACTIVE;
    }

    public static boolean isPendingCancel(StaffElement element) {
        return instance != null && instance.pendingCancel && instance.isGraceNote(element);
    }

    /** Render-only state: the drag never mutates the element's slide. */
    public static boolean isPendingConnect(StaffElement element) {
        return instance != null && instance.pendingConnect && instance.isGraceNote(element);
    }

    private boolean isGraceNote(StaffElement element) {
        return activeGrace != null && element == activeGrace.note();
    }

    public static boolean hasPendingConnect() {
        return instance != null && instance.pendingConnect;
    }

    /** Returns 0 if grace mode is not in progress or the layout is unavailable. */
    public double getLockedInsertionXSs() {
        var grace = activeGrace;

        if (grace == null) {
            return 0;
        }

        var layout = grace.component().getLayoutResult();

        if (layout == null) {
            return 0;
        }

        var graceColumn = layout.getElementColumn(grace.note());

        if (graceColumn == null) {
            return 0;
        }

        var previewElement = EditModeManager.getPreviewElement();
        var hostLeftExtentSs = previewElement != null
            ? ElementColumnBuilder.calculateLeftExtentSs(previewElement)
            : 0;

        return graceColumn.getXSs()
            + graceColumn.getRightExtentSs()
            + HorizontalSpacingCalculator.GRACE_HOST_REST_SS
            + Math.abs(hostLeftExtentSs);
    }

    /** Null if not in progress. */
    public @Nullable LineComponent getGraceLineComponent() {
        return activeGrace != null ? activeGrace.component() : null;
    }

    private ActiveGrace requireActiveGrace() {
        var grace = activeGrace;

        if (grace == null) {
            throw new IllegalStateException("grace mode is not in progress");
        }

        return grace;
    }

    /**
     * The single definition of the host slot; callers must not recompute it from the grace
     * note's index. Valid whenever {@link #isInProgress()} is true.
     */
    public int getHostInsertionIndex() {
        return requireActiveGrace().index() + 1;
    }

    /** Null when no host preview is showing on {@code lineComponent}. */
    public @Nullable Integer hostPreviewGraceIndexOn(LineComponent lineComponent) {
        return isShowingHostPreviewOn(lineComponent) ? requireActiveGrace().index() : null;
    }

    boolean isShowingHostPreviewOn(LineComponent lineComponent) {
        return state == State.GRACE_NOTE_INSERT && lineComponent == getGraceLineComponent();
    }

    /** Null if not in {@link State#GRACE_NOTE_INSERT} or the host note would not fit on the line. */
    public InsertionSpacingCalculator.@Nullable InsertionResult getHostInsertionPreview() {
        return cachedHostInsertion;
    }

    /** Null if no preview element is showing or the host note would not fit on the line. */
    private InsertionSpacingCalculator.@Nullable InsertionResult computeHostInsertion(ActiveGrace grace) {
        var previewElement = EditModeManager.getPreviewElement();

        if (previewElement == null) {
            return null;
        }

        var line = grace.line();
        var component = grace.component();

        var result = InsertionSpacingCalculator.calculateInsertion(
            ProjectedEdit.inserting(line, getHostInsertionIndex(), List.of(previewElement)),
            component.requireLayoutResult(), component.getLyricMeasurement()
        );

        if (!result.measuredLine().fits()) {
            return null;
        }

        return result;
    }

    public boolean mousePressed(LineComponent lineComponent, MouseEvent e) {
        if (state == State.GRACE_NOTE_INSERT) {
            return true;
        }

        if (state != State.INACTIVE) {
            return false;
        }

        if (e.getButton() != MouseEvent.BUTTON1) {
            return false;
        }

        var previewElement = EditModeManager.getPreviewElement();

        if (previewElement == null || previewElement.getType() != ElementType.GRACE_QUAVER) {
            return false;
        }

        var line = lineComponent.getLine();
        var hover = PreviewElementManager.hover();

        if (hover == null) {
            return false;
        }

        var xIndex = hover.insertionIndex();

        // The grace note and its host land as a pair that ends in a note, so only the slots
        // inside an existing pair are refused — the same rule the insertion itself applies.
        if (!line.canInsertElementAt(xIndex)) {
            return true;
        }

        if (!InsertionSpacingCalculator.hasRoomForGraceNote(
                line, xIndex, lineComponent.requireLayoutResult(),
                lineComponent.getLyricMeasurement())) {
            OptionDialogs.showErrorMessage(
                SwingUtilities.getWindowAncestor(lineComponent),
                Strings.ALERT_TITLE_GRACE_NOTE_ERROR,
                new LocalizedMessage(Strings.ERROR_GRACE_NOTE_NO_ROOM)
            );
            return true;
        }

        enterGraceNote(lineComponent, e);
        return true;
    }

    public boolean mouseReleased(LineComponent lineComponent, MouseEvent e) {
        if (state == State.GRACE_NOTE_INSERT) {
            return true;
        }

        if (state != State.GRACE_NOTE) {
            return false;
        }

        if (mouseDownPoint == null) {
            abort();
            return true;
        }

        var dx = e.getXOnScreen() - mouseDownPoint.x;
        var dy = e.getYOnScreen() - mouseDownPoint.y;
        var isDrag = isHeldForDrag(e);

        // Swing fires mouseClicked in the same click cycle, so the transition suppresses it.
        if (!isDrag || (Math.abs(dx) < GRACE_SLOP_PX && Math.abs(dy) < GRACE_SLOP_PX)) {
            enterGraceNoteInsert(true);
            return true;
        }

        if (pendingCancel) {
            abort();
            return true;
        }

        if (pendingConnect) {
            enterGraceNotePaired(true, lineComponent);
            return true;
        }

        // No mouseClicked follows a drag, so there is none to suppress.
        enterGraceNoteInsert(false);
        return true;
    }

    public boolean mouseMoved(LineComponent lineComponent, MouseEvent e) {
        if (state != State.GRACE_NOTE) {
            return false;
        }

        PreviewElementManager.hidePreviewElement(false);
        return true;
    }

    public boolean mouseDragged(LineComponent lineComponent, MouseEvent e) {
        if (state == State.GRACE_NOTE_INSERT) {
            return true;
        }

        if (state != State.GRACE_NOTE) {
            return false;
        }

        PreviewElementManager.hidePreviewElement(false);

        var wasPendingCancel = pendingCancel;
        var wasPendingConnect = pendingConnect;
        var isDrag = isHeldForDrag(e);
        pendingCancel = isDrag && isMouseLeftOfGraceNote(e);
        pendingConnect = isDrag && !pendingCancel
            && isMouseRightOfGraceNote(e) && hasEligibleHostNote();

        // The pending glissando is drawn from this flag by LineRenderer — the grace note's
        // slide state must not be touched here: an untracked mid-drag mutation would leak
        // into the before-state clone of the commit path's tracked SLIDE modification,
        // making undo of the connect step leave the glissando behind.
        if (pendingCancel != wasPendingCancel || pendingConnect != wasPendingConnect) {
            requireActiveGrace().component().repaint();
        }

        return true;
    }

    public boolean mouseClicked(LineComponent lineComponent, MouseEvent e) {
        if (!isInProgress()) {
            return false;
        }

        if (state != State.GRACE_NOTE_INSERT) {
            return true;
        }

        // Suppress the mouseClicked that fires as part of the same click cycle
        // that triggered the GRACE_NOTE -> GRACE_NOTE_INSERT transition.
        if (justEnteredInsert) {
            justEnteredInsert = false;
            return true;
        }

        if (e.getButton() != MouseEvent.BUTTON1) {
            return true;
        }

        if (lineComponent != getGraceLineComponent()) {
            abort();
            return true;
        }

        if (isMouseLeftOfGraceNote(e)) {
            abort();
            return true;
        }

        enterGraceNotePaired(false, lineComponent);
        return true;
    }

    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            cancel();
        }
    }

    /**
     * Removes a grace note that waits for its host, with no undo step. Call it while the grace
     * note's song is still the one that the score shows, because the removal changes that song.
     */
    public void cancel() {
        if (isInProgress()) {
            abort();
        }
    }

    private void enterGraceNote(
        LineComponent lineComponent,
        MouseEvent e
    ) {
        selectionCoordinator.getActionReflector().saveActionStates();

        var line = lineComponent.getLine();
        var accepted = PreviewElementManager.acceptForGraceMode(lineComponent);

        if (accepted == null) {
            abort();
            return;
        }

        // A lone grace note is not undoable: it becomes part of an undo step only once it is
        // paired with a host note, whose bracket commits the provisional insertion.
        var provisional = accepted.landProvisionally();

        // No SongDidChangeNotification fires for a provisional insertion, so invalidate
        // the line's layout directly to lay out and render the new grace note.
        lineComponent.invalidateLayout();

        if (!(provisional.element() instanceof NoteElement insertedGraceNote)) {
            throw new IllegalStateException("grace insertion landed a non-note: " + provisional.element());
        }

        activeGrace = new ActiveGrace(provisional, insertedGraceNote, lineComponent);

        // Deselect all embellishment actions. This must precede the duration selection
        // below: that selection synchronously rebuilds the preview element, decorating it
        // from whatever toggles are selected at that moment. Clearing afterwards would
        // leave the already-built preview — the very object handleClick inserts as the
        // host — carrying the grace note's decorations.
        Actions.clearNoteDecorations();

        // Select crotchet duration for the host note via the action group so the
        // grace note button is properly deselected.
        Actions.DURATION_ACTION_GROUP.select(Actions.QUARTER_NOTE_ACTION, this);

        // Set state before posting the message so that enableFromGraceModeState()
        // sees the correct state when disabling the actions lacking ENABLED_IN_GRACE_MODE.
        state = State.GRACE_NOTE;

        post(new GraceModeStateDidChangeNotification(true));

        // Hide the preview element that was shown by the DurationSelectedMessage
        // handler triggered by perform() above. It will be re-shown at the correct
        // locked x-position when entering GRACE_NOTE_INSERT.
        PreviewElementManager.hidePreviewElement(false);

        mouseDownPoint = new Point(e.getXOnScreen(), e.getYOnScreen());
        mouseDownTime = e.getWhen();
    }

    /**
     * Measured by the time each event carries, not the clock at handling, so a busy event
     * thread between two events does not turn a quick click into a drag.
     */
    private boolean isHeldForDrag(MouseEvent e) {
        return e.getWhen() - mouseDownTime >= MIN_DRAG_MILLIS;
    }

    private void enterGraceNoteInsert(boolean suppressNextClick) {
        state = State.GRACE_NOTE_INSERT;
        justEnteredInsert = suppressNextClick;

        var lockedXSs = getLockedInsertionXSs();

        if (lockedXSs == 0) {
            abort();
            return;
        }

        var grace = requireActiveGrace();

        var hostInsertion = computeHostInsertion(grace);

        if (hostInsertion == null) {
            abort();
            OptionDialogs.showErrorMessage(
                SwingUtilities.getWindowAncestor(grace.component()),
                Strings.ALERT_TITLE_INSERT_ERROR,
                new LocalizedMessage(Strings.ERROR_GRACE_NOTE_HOST_NO_ROOM)
            );
            return;
        }

        cachedHostInsertion = hostInsertion;
        PreviewElementManager.restorePreviewElement(grace.component());
    }

    private void enterGraceNotePaired(boolean connectNext, LineComponent lineComponent) {
        var grace = requireActiveGrace();
        var note = grace.note();
        var line = grace.line();
        var component = grace.component();
        var graceNoteIndex = grace.index();
        var hostNoteIndex = getHostInsertionIndex();

        // Checking the host's pitch before the modification bracket opens refuses a same-pitch
        // pairing leaving no undo step. For a drag-right connection the host already exists on
        // the line; for a host-note insertion it is the preview element about to be inserted.
        boolean samePitch;

        if (connectNext) {
            if (hostNoteIndex >= line.elementCount()
                || !(line.getElement(hostNoteIndex) instanceof NoteElement)) {
                abort();
                return;
            }

            samePitch = grace.insertion().soundsPitchOfNextNote();
        } else {
            if (!(EditModeManager.getPreviewElement() instanceof NoteElement previewNote)) {
                abort();
                return;
            }

            samePitch = grace.insertion().soundsPitchOfHostToInsert(previewNote);
        }

        if (samePitch) {
            // abort() removes the grace note before showErrorMessage pumps the EDT, so no
            // intervening repaint renders its (never-added) connecting slide.
            abort();

            OptionDialogs.showErrorMessage(
                SwingUtilities.getWindowAncestor(component),
                Strings.ALERT_TITLE_GRACE_NOTE_ERROR,
                new LocalizedMessage(Strings.ERROR_GRACE_NOTE_SAME_PITCH)
            );

            return;
        }

        // A host note to insert passes its gate before the bracket opens, with its pitch now
        // known, so its accidental is measured. A host the line has no room for leaves nothing
        // recorded: the gate has told the user, and the grace note goes with the interaction.
        var hostInsertion = connectNext ? null : PreviewElementManager.acceptForGraceMode(lineComponent);

        if (!connectNext && hostInsertion == null) {
            abort();
            return;
        }

        line.getSong().withModification(() -> {
            // Before the host insertion below, while the element after the grace note is still
            // the one the grace note was inserted in front of.
            grace.insertion().commit();

            // The preview element was built undecorated on entry to grace mode (see
            // enterGraceNote), so the host carries only what the user chose while the mode
            // was in progress. A drag-right connection's host is already there.
            var hostNote = hostInsertion != null ? hostInsertion.land() : line.getElement(hostNoteIndex);

            line.modifyElement(graceNoteIndex, ElementField.SLIDE, () -> note.setSlide(Slide.GLISSANDO));

            // Runs after the glissando: the pair must be established for the sync to converge.
            line.normalizeGracePair(graceNoteIndex);

            line.getSong().whenAccepted(() -> selectionCoordinator.getActionReflector().reflectElement(hostNote));
        });

        commit();
    }

    /** Leaves no undo step: a cancelled operation must not appear in the undo history. */
    private void abort() {
        var grace = activeGrace;

        if (grace != null) {
            grace.insertion().abort();

            // No SongDidChangeNotification fires for an aborted provisional insertion, so
            // invalidate the line's layout directly to reflect the removal.
            grace.component().invalidateLayout();
        }

        resetState();
    }

    /** Records nothing: {@link #enterGraceNotePaired}'s modification bracket already did. */
    private void commit() {
        resetState();
    }

    private void resetState() {
        selectionCoordinator.getActionReflector().restoreEnabledStatesLackingFlag(UIAction.Flag.ENABLED_IN_GRACE_MODE);

        // Set INACTIVE before posting the message so that enableFromGraceModeState()
        // sees the correct state when re-enabling the actions lacking ENABLED_IN_GRACE_MODE.
        state = State.INACTIVE;

        post(new GraceModeStateDidChangeNotification(false));

        // Re-enable the grace note action (it was deselected when entering grace mode
        // and the GraceModeStateChangedMessage handler may have left it disabled).
        // Use invokeLater to ensure the setEnabled call (which can trigger button
        // repaints via property change listeners) always runs on the EDT.
        SwingUtilities.invokeLater(() -> Actions.GRACE_EIGHTH_NOTE_ACTION.setEnabled(true));

        activeGrace = null;
        cachedHostInsertion = null;
        mouseDownPoint = null;
        mouseDownTime = 0;
        justEnteredInsert = false;
        pendingCancel = false;
        pendingConnect = false;

        // An abort posts no song change. A commit posts one while the state is still that of
        // grace mode, so the preview it places has the locked position of the host. The host
        // preview's connecting glissando is also gated on the state cleared just above, and
        // nothing else takes its overlay down.
        PreviewElementManager.reanchorPreviewElement();
    }

    private boolean isMouseLeftOfGraceNote(MouseEvent e) {
        var grace = requireActiveGrace();
        var threshold = cancelThresholdPx(grace);
        return threshold != null && mouseXDocPx(grace, e) <= threshold;
    }

    private boolean isMouseRightOfGraceNote(MouseEvent e) {
        var grace = requireActiveGrace();
        var threshold = connectThresholdPx(grace);
        return threshold != null && mouseXDocPx(grace, e) >= threshold;
    }

    private static int mouseXDocPx(ActiveGrace grace, MouseEvent e) {
        return grace.component().getScoreView().getViewScale().toDocPx(new ViewPx(e.getX())).positionPx();
    }

    /** Null when layout is unavailable. */
    private static @Nullable Integer cancelThresholdPx(ActiveGrace grace) {
        var layout = grace.component().getLayoutResult();

        if (layout == null) {
            return null;
        }

        var graceColumn = layout.getElementColumn(grace.note());

        if (graceColumn == null) {
            return null;
        }

        return DocumentScale.ssToPx(graceColumn.getXSs()).positionPx() - GRACE_SLOP_PX;
    }

    /** Null when layout is unavailable. */
    private static @Nullable Integer connectThresholdPx(ActiveGrace grace) {
        var layout = grace.component().getLayoutResult();

        if (layout == null) {
            return null;
        }

        var graceColumn = layout.getElementColumn(grace.note());

        if (graceColumn == null) {
            return null;
        }

        var rightEdgeSs = graceColumn.getXSs() + graceColumn.getRightExtentSs();
        return DocumentScale.ssToPx(rightEdgeSs).positionPx() + GRACE_SLOP_PX;
    }

    private boolean hasEligibleHostNote() {
        var line = requireActiveGrace().line();
        var nextIndex = getHostInsertionIndex();
        return nextIndex < line.elementCount()
            && line.getElement(nextIndex).getType().isPitchedNote();
    }
}
