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

import java.awt.MouseInfo;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.MouseEvent;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.ViewPx;
import songscribe.layout.LayoutHitTester;
import songscribe.message.MessageCenter;
import songscribe.message.notification.InsertionPointModeDidChangeNotification;
import songscribe.ui.UIUtils;
import songscribe.ui.component.InsertionPointOverlay;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.score.EntryGesture;
import songscribe.ui.component.score.InsertionMarkerOverlay;
import songscribe.ui.component.score.LineComponent;

/**
 * The "pick a spot on a line" interaction, independent of what is put there.
 *
 * <h2>What a client is entitled to</h2>
 * A client that enters the mode is called back exactly once on
 * {@link Client#insertionPointModeDidEnd}, with an {@link Outcome.Placed} or
 * {@link Outcome.Cancelled}; the mode is already inactive when the call arrives.
 *
 * <p>{@link Client#insertionPointChosen} may run more than once before that: answering
 * {@link Placement#DECLINED} refuses that point and keeps the mode live. Every index handed to
 * a client is one its own {@link Client#acceptsInsertionIndex} accepted.
 *
 * <p>While the mode is active, presses on a line are inert. A click at a tracked point offers it to
 * the client. A click anywhere else on a line does nothing, and the placement stays pending. A click
 * that chooses a point takes the {@link EntryGesture}, whether the client accepts the point or
 * declines it.
 */
public final class InsertionPointMode {

    public interface Client {

        /** Asked once, on entry. */
        InsertionPointOverlay.Text overlayText();

        /**
         * Consulted on every mouse move, so it must be cheap and must not mutate anything.
         *
         * @param index the insertion index under the pointer, {@code 0} through
         *     {@code line.effectiveElementCount()}
         */
        boolean acceptsInsertionIndex(Line line, int index);

        /**
         * The banner and marker are still on screen, because a {@link Placement#DECLINED} answer
         * keeps placing. An error the user can retry from belongs here; a dialog that takes over
         * the operation belongs in {@link #insertionPointModeDidEnd}, after the banner is gone.
         */
        Placement insertionPointChosen(Line line, int index);

        /**
         * Called after the mode is inactive and the banner is down, so a client can undo what it
         * did to enter and run any part of the operation that must not share the screen with the
         * banner.
         */
        void insertionPointModeDidEnd(Outcome outcome);
    }

    public enum Placement {
        COMPLETED,
        DECLINED
    }

    public sealed interface Outcome {

        /** @param index the element the placement lands in front of */
        record Placed(Line line, int index) implements Outcome {}

        record Cancelled() implements Outcome {}
    }

    /** @param index the element the placement lands in front of */
    private record Target(LineComponent lineComponent, int index) {}

    private static final class PendingPlacement {

        private final Client client;

        private final InsertionPointOverlay overlay;

        private final ComponentListener overlayBoundsListener;

        /** Null means the mouse has not reached a position the client accepts. */
        private @Nullable Target target = null;

        private PendingPlacement(
            Client client, InsertionPointOverlay overlay, ComponentListener overlayBoundsListener) {
            this.client = client;
            this.overlay = overlay;
            this.overlayBoundsListener = overlayBoundsListener;
        }
    }

    private final ScoreView scoreView;

    // Null means the mode is not active.
    @Nullable
    private PendingPlacement pending = null;

    private final InsertionMarkerOverlay insertionMarkerOverlay;

    /** @param scoreView already has its border layout and its main panel */
    public InsertionPointMode(ScoreView scoreView) {
        this.scoreView = scoreView;
        insertionMarkerOverlay = new InsertionMarkerOverlay(scoreView);
        scoreView.addOverlay(insertionMarkerOverlay);
    }

    public boolean isInProgress() {
        return pending != null;
    }

    /** Call only while no placement is pending. */
    public void enter(Client client) {
        var placement = preparePlacement(client);
        pending = placement;
        MessageCenter.post(new InsertionPointModeDidChangeNotification());
        syncTargetToMouse(placement);

        // The banner goes up after the target sync: a full-bleed overlay added first would hide
        // the score from the lookup in syncTargetToMouse.
        raiseOverlay(placement);
    }

    /** The banner of the result is not on the screen yet. */
    private PendingPlacement preparePlacement(Client client) {
        var layeredPane = MainFrame.getInstance().getLayeredPane();
        var overlay = new InsertionPointOverlay(scoreView, client.overlayText());

        var overlayBoundsListener = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                overlay.setBounds(0, 0, layeredPane.getWidth(), layeredPane.getHeight());
            }
        };

        return new PendingPlacement(client, overlay, overlayBoundsListener);
    }

    private void raiseOverlay(PendingPlacement placement) {
        var layeredPane = MainFrame.getInstance().getLayeredPane();
        var overlay = placement.overlay;

        layeredPane.addComponentListener(placement.overlayBoundsListener);
        overlay.setBounds(0, 0, layeredPane.getWidth(), layeredPane.getHeight());
        layeredPane.add(overlay, JLayeredPane.PALETTE_LAYER);

        layeredPane.revalidate();
        layeredPane.repaint();
    }

    private void dropOverlay(PendingPlacement placement) {
        var layeredPane = MainFrame.getInstance().getLayeredPane();

        layeredPane.removeComponentListener(placement.overlayBoundsListener);
        layeredPane.remove(placement.overlay);
        layeredPane.revalidate();
        layeredPane.repaint();
    }

    private void syncTargetToMouse(PendingPlacement placement) {
        var mainFrame = MainFrame.getInstance();
        var pointerInfo = MouseInfo.getPointerInfo();

        // AWT answers no pointer info when the pointer is on no screen that it knows.
        if (!mainFrame.isFocused() || pointerInfo == null) {
            return;
        }

        var mousePosition = pointerInfo.getLocation();
        var component = UIUtils.deepestComponentAtScreenPoint(mainFrame.getRootPane(), mousePosition);

        if (!(component instanceof LineComponent lineComponent)) {
            return;
        }

        SwingUtilities.convertPointFromScreen(mousePosition, lineComponent);

        updateTarget(placement, lineComponent, new ViewPx(mousePosition.x));
    }

    /** Does nothing when no placement is pending. */
    public void cancel() {
        var placement = pending;

        if (placement != null) {
            exit(placement, new Outcome.Cancelled());
        }
    }

    private void exit(PendingPlacement placement, Outcome outcome) {
        pending = null;
        MessageCenter.post(new InsertionPointModeDidChangeNotification());
        clearTarget(placement);
        dropOverlay(placement);

        // The mode is idle first, so that a client can start a new placement from its callback.
        placement.client.insertionPointModeDidEnd(outcome);
    }

    /** @return true when the event is consumed, which is whenever a placement is pending */
    public boolean mouseMoved(LineComponent lineComponent, MouseEvent e) {
        var placement = pending;

        if (placement == null) {
            return false;
        }

        updateTarget(placement, lineComponent, new ViewPx(e.getX()));
        return true;
    }

    public void mouseExited(LineComponent lineComponent) {
        var placement = pending;

        if (placement == null) {
            return;
        }

        var target = placement.target;

        // Guarded on identity: the next line's mouseMoved may arrive first.
        if (target != null && lineComponent == target.lineComponent()) {
            clearTarget(placement);
        }
    }

    /**
     * For a click whose press belonged to {@link EntryGesture.Owner#PLACEMENT}. Does nothing when no
     * placement is pending.
     */
    public void mouseClicked(LineComponent lineComponent, MouseEvent e) {
        var placement = pending;

        if (placement == null) {
            return;
        }

        updateTarget(placement, lineComponent, new ViewPx(e.getX()));

        if (placement.target != null) {
            EntryGesture.take();
        }

        place();
    }

    /** Does nothing when no point is tracked. */
    public void place() {
        var placement = pending;

        if (placement == null) {
            return;
        }

        var target = placement.target;

        if (target == null) {
            return;
        }

        var line = target.lineComponent().getLine();
        var chosenIndex = target.index();

        // A client can show a dialog while it answers. The user can switch to another application
        // while it is open, which cancels the placement, and the client has then had its callback.
        if (placement.client.insertionPointChosen(line, chosenIndex) == Placement.COMPLETED
            && pending == placement) {
            exit(placement, new Outcome.Placed(line, chosenIndex));
        }
    }

    private void clearTarget(PendingPlacement placement) {
        placement.target = null;
        insertionMarkerOverlay.clearTarget();
    }

    private void updateTarget(PendingPlacement placement, LineComponent lineComponent, ViewPx mouseX) {
        var line = lineComponent.getLine();
        var layoutResult = lineComponent.requireLayoutResult();
        var mouseXSs = lineComponent.getScoreView().getViewScale().toSs(mouseX).value();

        // Nothing can be inserted into the staff header or past the staff's right edge,
        // whatever is being placed, so outside that span there is no insertion point to show.
        if (layoutResult.staffHeader().containsXSs(mouseXSs)
            || mouseXSs > line.getSong().getLineWidthSs().value()) {
            clearTarget(placement);
            return;
        }

        // findInsertionIndex over an element head returns that element's index — never
        // on an element, always before N — and every return path is bounded by
        // effectiveElementCount(), so no clamping is needed.
        var index = new LayoutHitTester(layoutResult).findInsertionIndex(mouseXSs);

        // A slot inside a pair — between a key change and its barline, or between a grace
        // note and its host — is not an insertion point for anyone, whoever is placing.
        if (!line.canInsertElementAt(index)) {
            clearTarget(placement);
            return;
        }

        // An index this client will not take is not a tracked point: hiding the marker is
        // what tells the user the position is unavailable, and it is what keeps place()
        // from ever handing the client an index it rejected.
        if (!placement.client.acceptsInsertionIndex(line, index)) {
            clearTarget(placement);
            return;
        }

        var newTarget = new Target(lineComponent, index);

        if (!newTarget.equals(placement.target)) {
            placement.target = newTarget;
            insertionMarkerOverlay.setTarget(lineComponent, index);
        }
    }
}
