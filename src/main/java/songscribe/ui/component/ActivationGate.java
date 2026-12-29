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
import java.time.Duration;
import javax.swing.JPanel;
import javax.swing.JRootPane;

import songscribe.message.MessageCenter;
import songscribe.message.notification.ApplicationDidEnterBackgroundNotification;
import songscribe.message.notification.MouseInputDidBecomeAvailableNotification;
import songscribe.message.notification.MouseInputDidBecomeAvailableNotification.Cause;
import songscribe.util.Debounce;

/**
 * Keeps the mouse press that brings the application back from reaching the window, and tells the
 * application when it moves to the background, and when the window takes mouse input again. An
 * overlay can hold presses back in the same way.
 *
 * <p>EDT only. Every other method can be called before {@link #install}.
 *
 * @invariant From {@link #install} on, the glass pane of the root pane takes every mouse press
 *     while the application is in the background or an overlay is armed, and none otherwise.
 * @invariant {@link MouseInputDidBecomeAvailableNotification} is posted when an overlay is disarmed,
 *     when the background state ends, and when the application comes to the foreground with no
 *     background state, if the glass pane then takes no more presses. Its cause is
 *     {@link Cause#OVERLAY_CLOSED}, {@link Cause#APPLICATION_RETURNED} and
 *     {@link Cause#RAISED_WITH_NO_BACKGROUND}, in that order.
 */
public final class ActivationGate {
    private static final Duration RAISE_WITHOUT_PRESS_DELAY = Duration.ofMillis(300);
    private final MessageCenter messageCenter;
    private final JPanel glassPane;
    private final Debounce raiseWithoutPressDebounce;
    private boolean backgrounded;
    private boolean overlayArmed;

    public ActivationGate(MessageCenter messageCenter) {
        this.messageCenter = messageCenter;
        glassPane = new JPanel(null);
        glassPane.setOpaque(false);
        glassPane.setVisible(false);
        glassPane.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                // Having a listener at all is what makes the pane take the press. A press can
                // arrive with no background state, because an overlay that closes on a press
                // disarms before the pane gets that press.
                if (backgrounded) {
                    endBackgroundState();
                }
            }
        });

        // A raise, for example by Cmd+Tab, can come with no press to end the background state.
        raiseWithoutPressDebounce = Debounce.rescheduling(RAISE_WITHOUT_PRESS_DELAY, this::endBackgroundState);
    }

    /** Call after the frame is visible and its content is fully initialized. */
    void install(JRootPane rootPane) {
        rootPane.setGlassPane(glassPane);

        // setGlassPane gives the new pane the visibility of the pane that it replaces.
        updateGlassPane();
    }

    /**
     * @effects the application is in the background, and
     *     {@link ApplicationDidEnterBackgroundNotification} is posted
     */
    void appMovedToBackground() {
        // A raise still waiting out its delay would otherwise end this background state.
        raiseWithoutPressDebounce.cancel();

        backgrounded = true;
        updateGlassPane();

        messageCenter.post(new ApplicationDidEnterBackgroundNotification());
    }

    /**
     * At most one overlay is armed at a time. The caller must pair this with
     * {@link #disarmForOverlay()} on every path that takes the overlay down.
     */
    public void armForOverlay() {
        overlayArmed = true;
        updateGlassPane();
    }

    /**
     * Call this after the window of the overlay is gone. A handler of
     * {@link MouseInputDidBecomeAvailableNotification} reads the mouse position, which is null in
     * the main window while another window of the application shows over the pointer.
     */
    public void disarmForOverlay() {
        overlayArmed = false;
        releaseMouseInput(Cause.OVERLAY_CLOSED);
    }

    /**
     * Call this only when the application came to the foreground, not when another window of it was
     * already in front.
     *
     * <p>The application stays in the background for a short delay, so that a click that brought it
     * back does not act. A call of {@link #appMovedToBackground()} before the end of the delay keeps
     * it in the background.
     *
     * <p>After the delay, {@link MouseInputDidBecomeAvailableNotification} is posted if the glass
     * pane then takes no presses, also when the application was not in the background before, as at
     * launch.
     */
    void appRaisedToForeground() {
        raiseWithoutPressDebounce.trigger();
    }

    boolean isBackgrounded() {
        return backgrounded;
    }

    private void endBackgroundState() {
        // After a return by a click, the raise still waiting out its delay would otherwise post
        // the message a second time.
        raiseWithoutPressDebounce.cancel();

        var cause = backgrounded ? Cause.APPLICATION_RETURNED : Cause.RAISED_WITH_NO_BACKGROUND;
        backgrounded = false;
        releaseMouseInput(cause);
    }

    private void releaseMouseInput(Cause cause) {
        updateGlassPane();

        if (!holdsMouseInput()) {
            messageCenter.post(new MouseInputDidBecomeAvailableNotification(cause));
        }
    }

    private void updateGlassPane() {
        glassPane.setVisible(holdsMouseInput());
    }

    private boolean holdsMouseInput() {
        return backgrounded || overlayArmed;
    }
}
