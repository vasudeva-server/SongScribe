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

import javax.swing.SwingUtilities;

import net.engio.mbassy.listener.Handler;

import songscribe.binding.Bindings;
import songscribe.message.HandlerPriority;
import songscribe.message.MessageCenter;
import songscribe.message.notification.ApplicationDidEnterBackgroundNotification;
import songscribe.message.notification.DialogVisibilityDidChangeNotification;
import songscribe.message.notification.DialogVisibilityDidChangeNotification.Dialogs;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.InsertionPointModeDidChangeNotification;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.message.notification.MouseInputDidBecomeAvailableNotification;
import songscribe.message.notification.PlaybackStateDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.ui.component.ScoreView;

/**
 * Keeps the preview element of one score view in step with the application.
 *
 * <p>Process-lifetime; never disposed. Construct one for each score view, and only for the view of a
 * main window. The subscription cannot be ended, so a second one runs each update twice. The handlers
 * ask for the pointer position, which a process with no display cannot answer.
 */
public final class PreviewFollower {

    /**
     * A handler of a song change at this priority runs after that of {@code ScoreViewRefresh},
     * so the preview is placed on the new layout. A handler of a song change or of a load runs after
     * {@code LintCalloutController}, which hides the callout: while a callout is under the pointer,
     * the score view answers no mouse position.
     */
    private static final int AFTER_LAYOUT_AND_CALLOUT_PRIORITY = HandlerPriority.BELOW_LOW;

    private final PreviewElementManager previewManager;

    // Never disposed: the follower lives for the process.
    private final Bindings bindings = new Bindings();

    public PreviewFollower(ScoreView scoreView, MessageCenter messageCenter) {
        previewManager = scoreView.getPreviewManager();
        messageCenter.addProcessListener(this);

        // A keyboard/menu zoom shifts which document location sits under a stationary mouse; the
        // PreviewHover tracks document position, so without this it stays pinned to the pre-zoom
        // location.
        bindings.onNotify(
            scoreView.zoomPercent(),
            () -> previewManager.findMouseLineAndRefreshPreview(PointerLookup.BLOCKED_BY_ANY_WINDOW)
        );
    }

    @Handler
    public void modeDidChange(ModeDidChangeNotification message) {
        if (message.getMode() != Mode.EDIT) {
            previewManager.clearPreviewElement();
        } else {
            previewManager.refreshPreview();
        }
    }

    @Handler
    public void playbackStateDidChange(PlaybackStateDidChangeNotification message) {
        previewManager.refreshPreview();
    }

    /**
     * A modal window delivers no mouse-moved events to the score, so the tracked state is stale
     * when it closes.
     */
    @Handler
    public void dialogVisibilityDidChange(DialogVisibilityDidChangeNotification message) {
        if (message.dialogs() == Dialogs.ON_SCREEN) {
            return;
        }

        // Later, because work that follows the close in the same event, such as the edit that a
        // prompt confirms or the end of a paste, places the preview by the other lookup, which can
        // still find the closed window and take the preview down.
        SwingUtilities.invokeLater(
            () -> previewManager.findMouseLineAndRefreshPreview(PointerLookup.BLOCKED_BY_APP_WINDOWS));
    }

    /**
     * Nothing tracks the pointer in the background, so nothing may still claim an insertion
     * position.
     */
    @Handler
    public void applicationDidEnterBackground(ApplicationDidEnterBackgroundNotification message) {
        previewManager.takeDownPreview();
    }

    /**
     * See {@link MouseInputDidBecomeAvailableNotification} for why this is later than window
     * activation.
     */
    @Handler
    public void mouseInputDidBecomeAvailable(MouseInputDidBecomeAvailableNotification message) {
        var lookup = switch (message.getCause()) {
            case OVERLAY_CLOSED, APPLICATION_RETURNED -> PointerLookup.BLOCKED_BY_APP_WINDOWS;
            case RAISED_WITH_NO_BACKGROUND -> PointerLookup.BLOCKED_BY_ANY_WINDOW;
        };

        previewManager.findMouseLineAndRefreshPreview(lookup);
    }

    @Handler(priority = AFTER_LAYOUT_AND_CALLOUT_PRIORITY)
    public void songDidChange(SongDidChangeNotification message) {
        previewManager.reanchorPreviewElement();
    }

    @Handler(priority = AFTER_LAYOUT_AND_CALLOUT_PRIORITY)
    public void documentDidLoad(DocumentDidLoadNotification message) {
        previewManager.reanchorPreviewElement();
    }

    @Handler
    public void insertionPointModeDidChange(InsertionPointModeDidChangeNotification message) {
        previewManager.refreshPreview();
    }
}
