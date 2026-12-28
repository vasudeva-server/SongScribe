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

import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import javax.swing.Popup;
import javax.swing.PopupFactory;
import javax.swing.SwingUtilities;

import songscribe.error.RuntimeError;
import songscribe.lint.LintMark;
import songscribe.ui.component.ScoreView;

/**
 * One showing of the tooltip of a lint mark on request rather than by the pointer. An instance is on
 * the screen from {@link #show} until {@link #hide}. The tooltip manager shows a tooltip only for a
 * mouse event, so this owns its own popup.
 */
final class LintCallout {

    private final Popup popup;
    private final Window window;
    private final WindowFocusListener focusListener;

    private LintCallout(Popup popup, Window window, WindowFocusListener focusListener) {
        this.popup = popup;
        this.window = window;
        this.focusListener = focusListener;
    }

    /**
     * Scrolls the score to show the mark's item.
     *
     * @param mark a mark of the score view's current lint report
     */
    static LintCallout show(ScoreView scoreView, LintMark mark, Runnable onWindowLostFocus) {
        var window = SwingUtilities.getWindowAncestor(scoreView);

        if (window == null) {
            throw RuntimeError.exit("score view is in no window");
        }

        var lineComponent = scoreView.requireLineComponent(mark.element().requireParentLine());
        var placed = lineComponent.revealLintMark(mark);
        var location = placed.locationOnScreenViewPx();
        var popup = PopupFactory.getSharedInstance().getPopup(lineComponent, placed.toolTip(), location.x, location.y);
        popup.show();

        var focusListener = new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                onWindowLostFocus.run();
            }
        };
        window.addWindowFocusListener(focusListener);

        return new LintCallout(popup, window, focusListener);
    }

    /** Call at most once: a hidden {@link Popup} may be reused for another tooltip. */
    void hide() {
        window.removeWindowFocusListener(focusListener);
        popup.hide();
    }
}
