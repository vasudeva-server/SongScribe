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
import java.util.function.Function;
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
import songscribe.dom.StaffElement;
import songscribe.dom.ViewPx;
import songscribe.layout.ElementColumn;
import songscribe.layout.InsertionSpacingCalculator;
import songscribe.layout.LayoutResult;
import songscribe.message.notification.GraceModeStateDidChangeNotification;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.score.AcceptedInsertion;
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

    /** How far the mouse may move on screen before a release stops counting as a click. */
    private static final ViewPx CLICK_SLOP = new ViewPx(4);

    /** How far past the grace note's column the cancel and connect thresholds sit. */
    private static final DocPx THRESHOLD_SLOP = new DocPx(4);
    public static final long MIN_DRAG_MILLIS = 500;

    @Nullable
    private static GraceModeManager instance = null;

    private final SelectionCoordinator selectionCoordinator;

    /** A grace note entry in progress. Each phase of the entry is a type of its own. */
    private sealed interface ActiveGrace {

        LineComponent component();

        NoteElement note();
    }

    /** A phase in which the grace note is on the line provisionally, so the entry can be aborted. */
    private sealed interface Unpaired extends ActiveGrace {

        ProvisionalInsertion insertion();

        @Override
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

        /** Null when the layout or the grace note's column in it is not available. */
        default @Nullable ElementColumn column() {
            var layout = component().getLayoutResult();
            return layout == null ? null : layout.getElementColumn(note());
        }
    }

    /** The button that placed the grace note is still down. */
    private record ButtonHeld(ProvisionalInsertion insertion, LineComponent component) implements Unpaired {}

    /** The grace note waits for a click that places its host. */
    private record AwaitingHost(ProvisionalInsertion insertion, LineComponent component, HostPlace hostPlace)
        implements Unpaired {

        AwaitingHost(ButtonHeld held) {
            this(held.insertion(), held.component(), new HostPlace());
        }

        boolean canPlaceHost() {
            return EditModeManager.hasPreviewElement() && column() != null;
        }

        /** Null when {@link #canPlaceHost} is false. */
        InsertionSpacingCalculator.@Nullable InsertionResult hostInsertion() {
            var previewElement = EditModeManager.getPreviewElement();

            if (previewElement == null || !canPlaceHost()) {
                return null;
            }

            return hostPlace.on(
                component.requireLayoutResult(),
                layout -> InsertionSpacingCalculator.calculateInsertion(
                    insertion.projectedPairing(previewElement), layout
                )
            );
        }
    }

    /**
     * The pair is being recorded. The insertion is committed, so nothing may project the pair from it
     * or abort it.
     */
    private record Pairing(LineComponent component, NoteElement note) implements ActiveGrace {}

    /** The measured place of the host, for one layout of the line and one state of the preview. */
    private static final class HostPlace {

        private record Measured(LayoutResult layout, InsertionSpacingCalculator.InsertionResult insertion) {}

        /** Null when the preview has changed since the last measurement. */
        private @Nullable Measured measured = null;

        InsertionSpacingCalculator.InsertionResult on(
            LayoutResult layout,
            Function<? super LayoutResult, InsertionSpacingCalculator.InsertionResult> measure
        ) {
            var current = measured;

            if (current == null || current.layout() != layout) {
                current = new Measured(layout, measure.apply(layout));
                measured = current;
            }

            return current.insertion();
        }

        void previewDidChange() {
            measured = null;
        }
    }

    /** A grace note that waits for its host, with the place that the host gets on the same line. */
    public record HostPreview(int graceIndex, double hostXSs) {}

    /** Where the host that the grace note joins comes from. */
    private enum HostSource { ON_LINE, NEW }

    /** Null when no grace note entry is in progress. */
    @Nullable
    private ActiveGrace activeGrace = null;

    @Nullable
    private Point mouseDownPoint;

    private long mouseDownTime;

    private boolean pressedWhileAwaitingHost = false;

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
        return activeGrace != null;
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

    /**
     * The X the host note gets when it is inserted as the preview element now stands. It does not
     * follow the mouse horizontally, but it changes with the pitch of the preview element, because
     * the flag of the grace note takes room only from a host that is level with it.
     *
     * @return null when no grace note awaits its host (the button that placed it is still held, or the
     *     host is already placed), when there is no preview element, or when the layout or the grace
     *     note's column in it is not available
     */
    public @Nullable Double getLockedInsertionXSs() {
        var hostInsertion = getHostInsertionPreview();

        return hostInsertion == null ? null : hostInsertion.insertedElementXSs();
    }

    /** False under the conditions in which {@link #getLockedInsertionXSs} is null. Measures nothing. */
    public boolean canPlaceHost() {
        return activeGrace instanceof AwaitingHost waiting && waiting.canPlaceHost();
    }

    /**
     * Call after each change of the preview element, a change in place included, and before anything
     * reads the place of the host. Otherwise the host's place stays that of the old preview.
     */
    public void previewDidChange() {
        if (activeGrace instanceof AwaitingHost waiting) {
            waiting.hostPlace().previewDidChange();
        }
    }

    /** Null if not in progress. */
    public @Nullable LineComponent getGraceLineComponent() {
        return activeGrace != null ? activeGrace.component() : null;
    }

    /**
     * The single definition of the host slot; callers must not recompute it from the grace
     * note's index. Call it only while {@link #canPlaceHost} is true.
     */
    public int getHostInsertionIndex() {
        if (!(activeGrace instanceof AwaitingHost waiting)) {
            throw new IllegalStateException("no grace note awaits its host");
        }

        return waiting.hostIndex();
    }

    /** Null when no grace note on {@code lineComponent} awaits a host that can be placed. */
    public @Nullable HostPreview hostPreviewOn(LineComponent lineComponent) {
        if (!(activeGrace instanceof AwaitingHost waiting) || lineComponent != waiting.component()) {
            return null;
        }

        var hostXSs = getLockedInsertionXSs();

        return hostXSs == null ? null : new HostPreview(waiting.index(), hostXSs);
    }

    /** Null under the conditions of {@link #getLockedInsertionXSs}. */
    public InsertionSpacingCalculator.@Nullable InsertionResult getHostInsertionPreview() {
        return activeGrace instanceof AwaitingHost waiting ? waiting.hostInsertion() : null;
    }

    public boolean mousePressed(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> pressToPlaceGraceNote(lineComponent, e);
            case ButtonHeld _ -> false;
            case AwaitingHost _ -> {
                pressedWhileAwaitingHost = true;
                yield true;
            }
            case Pairing _ -> true;
        };
    }

    /** @return true when the press is consumed */
    private boolean pressToPlaceGraceNote(LineComponent lineComponent, MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON1) {
            return false;
        }

        if (!(EditModeManager.getPreviewElement() instanceof NoteElement previewNote)
            || previewNote.getType() != ElementType.GRACE_QUAVER) {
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
                line, xIndex, lineComponent.requireLayoutResult())) {
            OptionDialogs.showErrorMessage(
                SwingUtilities.getWindowAncestor(lineComponent),
                Strings.ALERT_TITLE_GRACE_NOTE_ERROR,
                LocalizedMessage.of(Strings.ERROR_GRACE_NOTE_NO_ROOM)
            );
            return true;
        }

        enterGraceNote(lineComponent, previewNote, e);
        return true;
    }

    public boolean mouseReleased(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> false;
            case ButtonHeld held -> {
                releaseHeldButton(held, lineComponent, e);
                yield true;
            }
            case AwaitingHost _, Pairing _ -> true;
        };
    }

    private void releaseHeldButton(ButtonHeld grace, LineComponent lineComponent, MouseEvent e) {
        if (mouseDownPoint == null) {
            abort(grace);
            return;
        }

        var dx = e.getXOnScreen() - mouseDownPoint.x;
        var dy = e.getYOnScreen() - mouseDownPoint.y;
        var isDrag = isHeldForDrag(e);
        var clickSlop = CLICK_SLOP.value();

        if (!isDrag || (Math.abs(dx) < clickSlop && Math.abs(dy) < clickSlop)) {
            enterGraceNoteInsert(grace);
            return;
        }

        if (pendingCancel) {
            abort(grace);
            return;
        }

        if (pendingConnect) {
            enterGraceNotePaired(grace, HostSource.ON_LINE, lineComponent);
            return;
        }

        enterGraceNoteInsert(grace);
    }

    public boolean mouseMoved(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> false;
            case ButtonHeld _ -> {
                PreviewElementManager.hidePreviewElement();
                yield true;
            }
            case AwaitingHost _ -> false;
            case Pairing _ -> true;
        };
    }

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
        PreviewElementManager.hidePreviewElement();

        var wasPendingCancel = pendingCancel;
        var wasPendingConnect = pendingConnect;
        var isDrag = isHeldForDrag(e);
        pendingCancel = isDrag && isMouseLeftOfGraceNote(grace, e);
        pendingConnect = isDrag && !pendingCancel
            && isMouseRightOfGraceNote(grace, e) && hasEligibleHostNote(grace);

        // The pending glissando is drawn from this flag by LineRenderer — the grace note's
        // slide state must not be touched here: an untracked mid-drag mutation would leak
        // into the before-state clone of the commit path's tracked SLIDE modification,
        // making undo of the connect step leave the glissando behind.
        if (pendingCancel != wasPendingCancel || pendingConnect != wasPendingConnect) {
            grace.component().repaint();
        }
    }

    public boolean mouseClicked(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> false;
            case AwaitingHost waiting -> {
                clickToPlaceHost(waiting, lineComponent, e);
                yield true;
            }
            case ButtonHeld _, Pairing _ -> true;
        };
    }

    private void clickToPlaceHost(AwaitingHost grace, LineComponent lineComponent, MouseEvent e) {
        // The platform can send a click event for the press that placed the grace note. macOS sends
        // none when the mouse moved during that press (LWWindowPeer.notifyMouseEvent in the JDK).
        if (!pressedWhileAwaitingHost) {
            return;
        }

        if (e.getButton() != MouseEvent.BUTTON1) {
            return;
        }

        if (lineComponent != grace.component() || isMouseLeftOfGraceNote(grace, e)) {
            abort(grace);
            return;
        }

        enterGraceNotePaired(grace, HostSource.NEW, lineComponent);
    }

    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            cancel();
        }
    }

    /**
     * Removes a grace note that waits for its host, with no undo step. A pair that is being recorded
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
        selectionCoordinator.getActionReflector().saveActionStates();

        var accepted = PreviewElementManager.acceptGraceNote(lineComponent, previewNote);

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

        // Deselect all embellishment actions. This must precede the duration selection
        // below: that selection synchronously rebuilds the preview element, decorating it
        // from whatever toggles are selected at that moment. Clearing afterwards would
        // leave the already-built preview — the very object handleClick inserts as the
        // host — carrying the grace note's decorations.
        Actions.clearNoteDecorations();

        // Select crotchet duration for the host note via the action group so the
        // grace note button is properly deselected.
        Actions.DURATION_ACTION_GROUP.select(Actions.QUARTER_NOTE_ACTION, this);

        // Grace mode must be in progress before the message is posted, so that
        // enableFromGraceModeState() disables the actions lacking ENABLED_IN_GRACE_MODE.
        activeGrace = new ButtonHeld(provisional, lineComponent);

        post(new GraceModeStateDidChangeNotification(true));

        // Hide the preview element that was shown by the DurationSelectedMessage
        // handler triggered by perform() above. It will be re-shown at the correct
        // locked x-position when the grace note starts to await its host.
        PreviewElementManager.hidePreviewElement();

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

    private void enterGraceNoteInsert(ButtonHeld held) {
        var grace = new AwaitingHost(held);
        activeGrace = grace;
        pressedWhileAwaitingHost = false;

        var hostInsertion = grace.hostInsertion();

        if (hostInsertion == null) {
            abort(grace);
            return;
        }

        if (!hostInsertion.measuredLine().fits()) {
            abort(grace);
            OptionDialogs.showErrorMessage(
                SwingUtilities.getWindowAncestor(grace.component()),
                Strings.ALERT_TITLE_INSERT_ERROR,
                LocalizedMessage.of(Strings.ERROR_GRACE_NOTE_HOST_NO_ROOM)
            );
            return;
        }

        PreviewElementManager.restorePreviewElement(grace.component());
    }

    private void enterGraceNotePaired(Unpaired grace, HostSource hostSource, LineComponent lineComponent) {
        var note = grace.note();
        var line = grace.line();
        var component = grace.component();
        var graceNoteIndex = grace.index();
        var hostNoteIndex = grace.hostIndex();

        // Checking the host's pitch before the modification bracket opens refuses a same-pitch
        // pairing leaving no undo step. For a drag-right connection the host already exists on
        // the line; for a host-note insertion it is the preview element about to be inserted.
        boolean samePitch;
        @Nullable NoteElement previewNote = null;

        if (hostSource == HostSource.ON_LINE) {
            if (hostNoteIndex >= line.elementCount()
                || !(line.getElement(hostNoteIndex) instanceof NoteElement)) {
                abort(grace);
                return;
            }

            samePitch = grace.insertion().soundsPitchOfNextNote();
        } else {
            if (!(EditModeManager.getPreviewElement() instanceof NoteElement hostPreview)) {
                abort(grace);
                return;
            }

            previewNote = hostPreview;
            samePitch = grace.insertion().soundsPitchOfHostToInsert(previewNote);
        }

        if (samePitch) {
            // abort() removes the grace note before showErrorMessage pumps the EDT, so no
            // intervening repaint renders its (never-added) connecting slide.
            abort(grace);

            OptionDialogs.showErrorMessage(
                SwingUtilities.getWindowAncestor(component),
                Strings.ALERT_TITLE_GRACE_NOTE_ERROR,
                LocalizedMessage.of(Strings.ERROR_GRACE_NOTE_SAME_PITCH)
            );

            return;
        }

        // A host note to insert passes its gate before the bracket opens, with its pitch now
        // known, so its accidental is measured. A host the line has no room for leaves nothing
        // recorded: the gate has told the user, and the grace note goes with the interaction.
        var hostInsertion = previewNote == null
            ? null
            : PreviewElementManager.acceptHost(lineComponent, grace.insertion(), previewNote);

        if (previewNote != null && hostInsertion == null) {
            abort(grace);
            return;
        }

        // The song change that the bracket posts places the preview while grace mode is in progress.
        activeGrace = new Pairing(component, note);

        line.getSong().withModification(() -> {
            // Before the host insertion below, while the element after the grace note is still
            // the one the grace note was inserted in front of.
            grace.insertion().commit();

            // The preview element was built undecorated on entry to grace mode (see
            // enterGraceNote), so the host carries only what the user chose while the mode
            // was in progress. A drag-right connection's host is already there.
            var hostNote = hostInsertion != null ? hostInsertion.land() : line.getElement(hostNoteIndex);

            line.write(note, new ElementWrite.SetSlide(Slide.GLISSANDO));

            // Runs after the glissando: the pair must be established for the sync to converge.
            line.normalizeGracePair(graceNoteIndex);

            line.getSong().whenAccepted(() -> selectionCoordinator.getActionReflector().reflectElement(hostNote));
        });

        commit();
    }

    /** Leaves no undo step: a cancelled operation must not appear in the undo history. */
    private void abort(Unpaired grace) {
        grace.insertion().abort();

        // No SongDidChangeNotification fires for an aborted provisional insertion, so
        // invalidate the line's layout directly to reflect the removal.
        grace.component().invalidateLayout();

        resetState();
    }

    /** The edit must already be recorded, because this method records nothing. */
    private void commit() {
        resetState();
    }

    private void resetState() {
        selectionCoordinator.getActionReflector().restoreEnabledStatesLackingFlag(UIAction.Flag.ENABLED_IN_GRACE_MODE);

        // Grace mode must be over before the message is posted, so that
        // enableFromGraceModeState() enables the actions lacking ENABLED_IN_GRACE_MODE again.
        activeGrace = null;
        mouseDownPoint = null;
        mouseDownTime = 0;
        pressedWhileAwaitingHost = false;
        pendingCancel = false;
        pendingConnect = false;

        post(new GraceModeStateDidChangeNotification(false));

        // Re-enable the grace note action (it was deselected when entering grace mode
        // and the GraceModeStateChangedMessage handler may have left it disabled).
        // Use invokeLater to ensure the setEnabled call (which can trigger button
        // repaints via property change listeners) always runs on the EDT.
        SwingUtilities.invokeLater(() -> Actions.GRACE_EIGHTH_NOTE_ACTION.setEnabled(true));

        // An abort posts no song change. A commit posts one while grace mode is still in
        // progress, when the preview has no position. The host preview's connecting glissando
        // also shows only while a grace note awaits its host, and nothing else takes its overlay
        // down.
        PreviewElementManager.reanchorPreviewElement();
    }

    private static boolean isMouseLeftOfGraceNote(Unpaired grace, MouseEvent e) {
        var threshold = cancelThresholdDocPx(grace);
        return threshold != null && mouseXDocPx(grace, e) <= threshold;
    }

    private static boolean isMouseRightOfGraceNote(Unpaired grace, MouseEvent e) {
        var threshold = connectThresholdDocPx(grace);
        return threshold != null && mouseXDocPx(grace, e) >= threshold;
    }

    private static int mouseXDocPx(ActiveGrace grace, MouseEvent e) {
        return grace.component().getScoreView().getViewScale().toDocPx(new ViewPx(e.getX())).positionPx();
    }

    /** Null when {@link Unpaired#column()} is null. */
    private static @Nullable Integer cancelThresholdDocPx(Unpaired grace) {
        var graceColumn = grace.column();

        if (graceColumn == null) {
            return null;
        }

        return DocumentScale.ssToDocPx(graceColumn.getXSs()).positionPx() - THRESHOLD_SLOP.positionPx();
    }

    /** Null when {@link Unpaired#column()} is null. */
    private static @Nullable Integer connectThresholdDocPx(Unpaired grace) {
        var graceColumn = grace.column();

        if (graceColumn == null) {
            return null;
        }

        var rightEdgeSs = graceColumn.getXSs() + graceColumn.getRightExtentSs();
        return DocumentScale.ssToDocPx(rightEdgeSs).positionPx() + THRESHOLD_SLOP.positionPx();
    }

    private static boolean hasEligibleHostNote(Unpaired grace) {
        var line = grace.line();
        var nextIndex = grace.hostIndex();
        return nextIndex < line.elementCount()
            && line.getElement(nextIndex).getType().isPitchedNote();
    }
}
