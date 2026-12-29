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

package songscribe.ui.component.score;

import javax.swing.ToolTipManager;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.lint.LintMark;
import songscribe.message.MessageCenter;
import songscribe.message.notification.LintCalloutWasDismissedNotification;
import songscribe.message.notification.LintInputsDidChangeNotification;
import songscribe.message.notification.LintMarkSelectionDidChangeNotification;
import songscribe.message.notification.LintMarkWasHoveredNotification;
import songscribe.message.notification.ZoomWillChangeNotification;
import songscribe.ui.component.ScoreView;

/**
 * Decides when the score's lint tooltips show and hide: the callout of the mark selected in the
 * Messages panel, and the tooltip the tooltip manager shows on a hover over a mark. At most one
 * shows: the callout hides the hover tooltip, and a hover onto a mark dismisses the callout.
 * <p>
 * A callout hidden for any reason but a change of the selection is dismissed: this posts a
 * {@link LintCalloutWasDismissedNotification}.
 *
 * <h2>Lifecycle</h2>
 * Process-lifetime; never disposed.
 */
public final class LintCalloutController {

    private final ScoreView scoreView;

    /** {@code null} while no callout shows. */
    private @Nullable LintCallout callout = null;

    private final MessageCenter messageCenter;

    public LintCalloutController(ScoreView scoreView, MessageCenter messageCenter) {
        this.scoreView = scoreView;
        this.messageCenter = messageCenter;

        scoreView.getScrollPane().getViewport().addChangeListener(_ -> hideAll());
        messageCenter.addProcessListener(this);
    }

    @Handler
    public void lintMarkSelectionDidChange(LintMarkSelectionDidChangeNotification message) {
        var mark = message.getMark();

        if (mark == null) {
            hideCallout();
        } else {
            showCallout(mark);
        }
    }

    /** Both tooltips must hide before the zoom moves the items that they point at. */
    @Handler
    public void zoomWillChange(ZoomWillChangeNotification message) {
        hideAll();
    }

    /**
     * Both tooltips hide when the findings can change, because the tooltip manager asks for a new
     * hover tooltip only when the pointer moves.
     */
    @Handler
    public void lintInputsDidChange(LintInputsDidChangeNotification message) {
        hideAll();
    }

    @Handler
    public void lintMarkWasHovered(LintMarkWasHoveredNotification message) {
        dismissCallout();
    }

    private void showCallout(LintMark mark) {
        hideCallout();
        hideHoverToolTip();

        // The callout scrolls its item into view, which reaches the viewport listener. The field
        // must hold no callout then, or that listener dismisses the one being shown.
        callout = LintCallout.show(scoreView, mark, this::dismissCallout);
    }

    /** Posts no notification: whoever changed the selection knows. */
    private void hideCallout() {
        var shown = callout;

        if (shown != null) {
            callout = null;
            shown.hide();
        }
    }

    private void dismissCallout() {
        if (callout == null) {
            return;
        }

        hideCallout();
        messageCenter.post(new LintCalloutWasDismissedNotification());
    }

    private void hideAll() {
        dismissCallout();
        hideHoverToolTip();
    }

    private static void hideHoverToolTip() {
        var toolTipManager = ToolTipManager.sharedInstance();

        toolTipManager.setEnabled(false);
        toolTipManager.setEnabled(true);
    }
}
