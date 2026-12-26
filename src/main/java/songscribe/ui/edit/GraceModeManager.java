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
import java.util.Objects;
import java.util.function.Function;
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
import songscribe.dom.StaffElement;
import songscribe.dom.ViewPx;
import songscribe.layout.ElementColumn;
import songscribe.layout.InsertionSpacingCalculator;
import songscribe.layout.LayoutResult;
import songscribe.message.notification.GraceModeStateDidChangeNotification;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.action.ActionReflector;
import songscribe.ui.action.Actions;
import songscribe.ui.action.NoteEntrySelection;
import songscribe.ui.component.score.AcceptedInsertion;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.PreviewElementManager;

import static songscribe.message.MessageCenter.post;

/**
 * The entry of a grace note and its host, from the press that places the grace note until the grace
 * note has a host: either the next note that it is dragged to, or a note that a later click places.
 * A grace note whose entry ends without a host does not stay on the line.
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

    private final ActionReflector actionReflector;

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

    /** The press that placed the grace note. */
    private record Press(Point screenPoint, long when) {

        Press(MouseEvent e) {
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
        ProvisionalInsertion insertion, LineComponent component, Press press, DragOutcome outcome)
        implements Unpaired {

        ButtonHeld withOutcome(DragOutcome newOutcome) {
            return new ButtonHeld(insertion, component, press, newOutcome);
        }
    }

    /** The grace note waits for a click that places its host. */
    private record AwaitingHost(
        ProvisionalInsertion insertion, LineComponent component, HostPlace hostPlace, boolean pressFollowed)
        implements Unpaired {

        AwaitingHost(ButtonHeld held) {
            this(held.insertion(), held.component(), new HostPlace(), false);
        }

        AwaitingHost withPress() {
            return new AwaitingHost(insertion, component, hostPlace, true);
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

    /** Null when no grace note entry is in progress. */
    @Nullable
    private ActiveGrace activeGrace = null;

    public GraceModeManager(ActionReflector actionReflector) {
        this.actionReflector = actionReflector;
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
     * The pending glissando is not on the element: the element's slide stays as it was until the
     * release.
     */
    public boolean isPendingConnect(StaffElement element) {
        return activeGrace instanceof ButtonHeld held
            && held.outcome() instanceof DragOutcome.Connect
            && element == held.note();
    }

    public boolean hasPendingConnect() {
        return activeGrace instanceof ButtonHeld held && held.outcome() instanceof DragOutcome.Connect;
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

    /** @return true when the event is consumed */
    public boolean mousePressed(LineComponent lineComponent, MouseEvent e) {
        return switch (activeGrace) {
            case null -> pressToPlaceGraceNote(lineComponent, e);
            case ButtonHeld _ -> false;
            case AwaitingHost waiting -> {
                activeGrace = waiting.withPress();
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
        var press = grace.press();

        if (!press.isHeldForDrag(e) || press.isWithinClickSlop(e)) {
            enterGraceNoteInsert(grace);
            return;
        }

        switch (grace.outcome()) {
            case DragOutcome.Cancel _ -> abort(grace);
            case DragOutcome.Connect connect -> joinToNextNote(grace, connect);
            case DragOutcome.Undecided _ -> enterGraceNoteInsert(grace);
        }
    }

    /** @return true when the event is consumed */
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
        PreviewElementManager.hidePreviewElement();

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

        if (isMouseLeftOfGraceNote(grace, e)) {
            return new DragOutcome.Cancel();
        }

        var line = grace.line();
        var hostIndex = grace.hostIndex();

        if (isMouseRightOfGraceNote(grace, e)
            && hostIndex < line.elementCount()
            && line.getElement(hostIndex) instanceof NoteElement host
            && host.getType().isPitchedNote()) {
            return new DragOutcome.Connect(host);
        }

        return new DragOutcome.Undecided();
    }

    /** @return true when the event is consumed */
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
        if (!grace.pressFollowed()) {
            return;
        }

        if (e.getButton() != MouseEvent.BUTTON1) {
            return;
        }

        if (lineComponent != grace.component() || isMouseLeftOfGraceNote(grace, e)) {
            abort(grace);
            return;
        }

        placeHost(grace);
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
        NoteEntrySelection.clearNoteDecorations();

        // Select crotchet duration for the host note via the action group so the
        // grace note button is properly deselected.
        Actions.DURATION_ACTION_GROUP.select(Actions.QUARTER_NOTE_ACTION, this);

        // Grace mode must be in progress before the message is posted, so that
        // enableFromGraceModeState() disables the actions lacking ENABLED_IN_GRACE_MODE.
        activeGrace = new ButtonHeld(provisional, lineComponent, new Press(e), new DragOutcome.Undecided());

        post(new GraceModeStateDidChangeNotification());

        // Hide the preview element that was shown by the DurationSelectedMessage
        // handler triggered by perform() above. It will be re-shown at the correct
        // locked x-position when the grace note starts to await its host.
        PreviewElementManager.hidePreviewElement();
    }

    private void enterGraceNoteInsert(ButtonHeld held) {
        var grace = new AwaitingHost(held);
        activeGrace = grace;

        // The line can still show the outcome of a drag that ended as a click.
        grace.component().repaint();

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
        var previewNote = (NoteElement) Objects.requireNonNull(EditModeManager.getPreviewElement());

        // Checking the host's pitch before the modification bracket opens refuses a same-pitch
        // pairing leaving no undo step.
        if (grace.insertion().soundsPitchOfHostToInsert(previewNote)) {
            refuseSamePitch(grace);
            return;
        }

        // A host note to insert passes its gate before the bracket opens, with its pitch now
        // known, so its accidental is measured. A host the line has no room for leaves nothing
        // recorded: the gate has told the user, and the grace note goes with the interaction.
        var hostInsertion = PreviewElementManager.acceptHost(grace.component(), grace.insertion(), previewNote);

        if (hostInsertion == null) {
            abort(grace);
            return;
        }

        // The preview element was built undecorated on entry to grace mode (see enterGraceNote),
        // so the host carries only what the user chose while the mode was in progress.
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

        // The song change that the bracket posts places the preview while grace mode is in progress.
        activeGrace = new Pairing(grace.component(), note);

        line.getSong().withModification(() -> {
            // Before the host lands, while the element after the grace note is still the one the
            // grace note was inserted in front of.
            grace.insertion().commit();

            var hostNote = landHost.get();

            line.write(note, new ElementWrite.SetSlide(Slide.GLISSANDO));

            // Runs after the glissando: the pair must be established for the sync to converge.
            line.normalizeGracePair(graceNoteIndex);

            line.getSong().whenAccepted(() -> actionReflector.reflectElement(hostNote));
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
        // Grace mode must be over before the message is posted, so that
        // enableFromGraceModeState() enables the actions lacking ENABLED_IN_GRACE_MODE again.
        activeGrace = null;

        post(new GraceModeStateDidChangeNotification());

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
}
