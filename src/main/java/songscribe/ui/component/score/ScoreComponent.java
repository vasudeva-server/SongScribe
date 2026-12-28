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

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;

import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.dom.ViewPx;
import songscribe.ui.UIUtils;
import songscribe.ui.ViewScale;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.dialog.SongSettingsDialog;
import songscribe.util.GraphicUtils;

/**
 * Abstract base class for the components that draw the score view's song.
 * <p>
 * A subclass handles the left button through {@link #pressed}, {@link #released} and
 * {@link #clicked}. A mouse listener of its own would also get the presses and clicks that a taken
 * {@link EntryGesture} withholds.
 */
public abstract class ScoreComponent extends JComponent {

    private final MouseAdapter mouseAdapter = new MouseAdapter() {
        @Override
        public void mouseClicked(MouseEvent e) {
            if (UIUtils.isLeftButton(e) && !EntryGesture.swallows(e)) {
                clicked(e);
            }
        }

        @Override
        public void mousePressed(MouseEvent e) {
            if (!UIUtils.isLeftButton(e)) {
                return;
            }

            scoreView.takeFocus();

            if (!EntryGesture.swallows(e)) {
                pressed(e);
            }
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            if (UIUtils.isLeftButton(e)) {
                released(e);
            }
        }

        @Override
        public void mouseEntered(MouseEvent e) {
            entered(e);
        }

        @Override
        public void mouseExited(MouseEvent e) {
            exited(e);
        }
    };

    private final ScoreView scoreView;

    protected ScoreComponent(ScoreView scoreView) {
        this.scoreView = scoreView;
        setOpaque(false);
        addMouseListener(mouseAdapter);
    }

    public ScoreView getScoreView() {
        return scoreView;
    }

    protected ViewScale getViewScale() {
        return scoreView.getViewScale();
    }

    protected ViewPx toViewPx(Ss ss) {
        return getViewScale().toViewPx(ss);
    }

    protected Song getSong() {
        return scoreView.getSong();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        var g2 = (Graphics2D) g;
        GraphicUtils.setRenderingHints(g2);
        render(g2);
    }

    protected abstract void render(Graphics2D g2);

    /** Call after the part of the song that this component shows changes. */
    final void contentDidChange() {
        revalidate();
        repaint();
    }

    /**
     * Score text is drawn with no zoom transform on the {@code Graphics2D}, so the zoom must be
     * baked into the font.
     */
    protected Font toViewFont(Font documentFont) {
        return getViewScale().toViewFont(documentFont);
    }

    /** Prevents BoxLayout from expanding components beyond their natural size. */
    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    /**
     * Called on a double-click. Its first click has already canceled a pending placement and
     * cleared the selection.
     *
     * @return true when an editor opened; false lets the second click cancel and deselect as the
     *         first did
     */
    protected boolean openEditor() {
        return false;
    }

    /** @return {@code false} when the command is unavailable, and then nothing opens */
    protected final boolean openSongSettingsAt(SongSettingsDialog.Section section) {
        // Looked up at each call, because the score is built before the commands exist.
        return MainFrame.getInstance().getActions().songSettingsAction.openAt(section);
    }

    /**
     * Reached only for a click of the left button. Not called for the later clicks of a taken
     * {@link EntryGesture}.
     */
    protected void clicked(MouseEvent e) {
        if (UIUtils.isLeftDoubleClick(e) && openEditor()) {
            return;
        }

        scoreView.cancelPlacementAndDeselect();
    }

    /**
     * Reached only for a left press, after the score view takes the focus. Not called for the later
     * clicks of a taken {@link EntryGesture}.
     */
    protected void pressed(MouseEvent e) {
    }

    /**
     * Reached only for the release of the left button. Unlike {@link #clicked} and
     * {@link #pressed}, also called for the later clicks of a taken {@link EntryGesture}, so a
     * release can arrive with no {@link #pressed} before it.
     */
    protected void released(MouseEvent e) {
    }

    /** Not filtered by button. */
    protected void entered(MouseEvent e) {
    }

    /** Not filtered by button. */
    protected void exited(MouseEvent e) {
    }

}
