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

// Disambiguates from org.w3c.dom.events.MouseEvent (java.xml module)

/**
 * Suppresses the mouse click that brings the application window to the foreground.
 *
 * <p>Also the single source of {@link ApplicationDidEnterBackgroundNotification} and
 * {@link ApplicationDidBecomeActiveNotification}, posted from {@link #appMovedToBackground()} and
 * {@link #becomeActive()}.
 *
 * <p>{@link #armForOverlay()} raises the same glass pane for an unrelated reason, and posts
 * nothing. The two reasons are tracked separately and the pane is up while either holds.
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

        // Cmd+Tab case: deactivate the glass pane if no click arrives
        cmdTabDebounce = Debounce.rescheduling(CMD_TAB_DELAY_MS, this::becomeActive);
    }

    /** Call after the frame is visible and its content is fully initialized. */
    public void install(JFrame frame) {
        frame.setGlassPane(glassPane);

        // setGlassPane gives the new pane the visibility of the pane that it replaces.
        updateGlassPane();
    }

    public void appMovedToBackground() {
        backgrounded = true;
        updateGlassPane();

        MessageCenter.post(new ApplicationDidEnterBackgroundNotification());
    }

    /**
     * The caller must pair this with {@link #disarmForOverlay()} on every path that takes the
     * overlay down.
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
     * Deactivation is on a timer so that keyboard-based activation (Cmd+Tab) works without
     * suppressing the next click.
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
