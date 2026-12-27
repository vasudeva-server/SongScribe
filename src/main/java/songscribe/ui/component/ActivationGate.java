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

package songscribe.ui.component;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JFrame;
import javax.swing.JPanel;

import songscribe.message.MessageCenter;
import songscribe.message.notification.ApplicationDidBecomeActiveNotification;
import songscribe.message.notification.ApplicationDidEnterBackgroundNotification;
import songscribe.util.Debounce;

/**
 * Tells the application when it moves to the background and when it is back, and keeps the mouse
 * press that brings it back from reaching the window. An overlay can hold presses back in the same
 * way.
 *
 * <p>EDT only. Every other method can be called before {@link #install}.
 *
 * @invariant From {@link #install} on, the frame's glass pane takes every mouse press while the
 *     application is in the background or an overlay is armed, and none otherwise.
 */
public final class ActivationGate {
    private static final int CMD_TAB_DELAY_MS = 300;
    private final JPanel glassPane;
    private final Debounce cmdTabDebounce;
    private boolean backgrounded;
    private boolean overlayArmed;

    public ActivationGate() {
        glassPane = new JPanel(null);
        glassPane.setOpaque(false);
        glassPane.setVisible(false);
        glassPane.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                // Having a listener at all is what swallows the press. When an overlay armed
                // the pane, the overlay is the one that lowers it — the app never left the
                // foreground, so there is no reactivation to report.
                if (overlayArmed) {
                    return;
                }

                becomeActive();
            }
        });

        // Cmd+Tab brings the application back with no press to end the background state.
        cmdTabDebounce = Debounce.rescheduling(CMD_TAB_DELAY_MS, this::becomeActive);
    }

    /** Call after the frame is visible and its content is fully initialized. */
    public void install(JFrame frame) {
        frame.setGlassPane(glassPane);

        // setGlassPane gives the new pane the visibility of the pane that it replaces.
        updateGlassPane();
    }

    /**
     * @effects the application is in the background, and
     *     {@link ApplicationDidEnterBackgroundNotification} is posted. It stays in the background
     *     until the first press on the glass pane while no overlay is armed, or until a short delay
     *     after a call of {@link #appRaisedToForeground()} that follows this one; then
     *     {@link ApplicationDidBecomeActiveNotification} is posted.
     */
    public void appMovedToBackground() {
        // A raise still waiting out its delay would otherwise end this background state.
        cmdTabDebounce.cancel();

        backgrounded = true;
        updateGlassPane();

        MessageCenter.post(new ApplicationDidEnterBackgroundNotification());
    }

    /**
     * The caller must pair this with {@link #disarmForOverlay()} on every path that takes the
     * overlay down.
     *
     * @effects until then, a press on the glass pane does not end the background state, and posts
     *     nothing
     */
    public void armForOverlay() {
        overlayArmed = true;
        updateGlassPane();
    }

    public void disarmForOverlay() {
        overlayArmed = false;
        updateGlassPane();
    }

    /**
     * Call this when the system reports that the application came to the foreground. The
     * application can still be in the background when this returns, so that a click that brought
     * it back does not act.
     *
     * @effects {@link ApplicationDidBecomeActiveNotification} is posted after a short delay, unless
     *     a press on the glass pane posts it first. The delayed post does not happen if
     *     {@link #appMovedToBackground()} is called before the delay ends.
     */
    public void appRaisedToForeground() {
        cmdTabDebounce.trigger();
    }

    boolean isBackgrounded() {
        return backgrounded;
    }

    private void becomeActive() {
        cmdTabDebounce.cancel();

        backgrounded = false;
        updateGlassPane();

        MessageCenter.post(new ApplicationDidBecomeActiveNotification());
    }

    private void updateGlassPane() {
        glassPane.setVisible(backgrounded || overlayArmed);
    }
}
