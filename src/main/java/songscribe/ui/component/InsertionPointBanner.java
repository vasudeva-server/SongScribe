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

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatClientProperties;

import songscribe.ui.FlatLafKey;

/**
 * Pill shown over the score while the user is picking an insertion point. It looks the same in the
 * light and the dark theme, because the score page under it is light in both.
 *
 * <p>Add no mouse listener to it or to its children: a listener-free component is never an AWT
 * mouse-event target, so clicks over the pill fall through to the score underneath, as placement
 * requires.
 */
public final class InsertionPointBanner extends JComponent {

    /**
     * @param title localized text, not a string key
     * @param hint  localized text, not a string key
     */
    public record Text(String title, String hint) {}

    private static final int TOP_MARGIN_VIEW_PX = 10;

    private final ScoreView scoreView;
    private final Pill pill;

    private final ComponentListener boundsListener = new ComponentAdapter() {
        @Override
        public void componentResized(ComponentEvent e) {
            cover((JLayeredPane) e.getComponent());
        }
    };

    /** Puts nothing on the screen; {@link #raise} does. */
    public InsertionPointBanner(ScoreView scoreView, Text text) {
        this.scoreView = scoreView;
        setOpaque(false);
        setLayout(null);

        pill = new Pill(text);
        add(pill);
    }

    /**
     * The banner covers the whole frame, so from here on a lookup of the component under the mouse
     * finds the banner and not the score. End each call with one {@link #drop}. The score view must
     * be in a window.
     */
    public void raise() {
        var layeredPane = scoreView.getRootPane().getLayeredPane();

        layeredPane.addComponentListener(boundsListener);
        cover(layeredPane);
        // Never use the glass pane, because ActivationGate owns it exclusively.
        layeredPane.add(this, JLayeredPane.PALETTE_LAYER);

        layeredPane.revalidate();
        layeredPane.repaint();
    }

    public void drop() {
        var layeredPane = scoreView.getRootPane().getLayeredPane();

        layeredPane.removeComponentListener(boundsListener);
        layeredPane.remove(this);
        layeredPane.revalidate();
        layeredPane.repaint();
    }

    private void cover(JLayeredPane layeredPane) {
        setBounds(0, 0, layeredPane.getWidth(), layeredPane.getHeight());
        // Swing's setBounds marks the banner invalid and schedules no layout, so the pill would stay
        // where the old size put it.
        revalidate();
    }

    @Override
    public void doLayout() {
        var scrollPane = scoreView.getScrollPane();
        var viewportBoundsViewPx = SwingUtilities.convertRectangle(
            scrollPane, scrollPane.getViewport().getBounds(), this);

        var pillSizeViewPx = pill.getPreferredSize();
        var pillXViewPx = viewportBoundsViewPx.x + (viewportBoundsViewPx.width - pillSizeViewPx.width) / 2;
        var pillYViewPx = viewportBoundsViewPx.y + TOP_MARGIN_VIEW_PX;

        pill.setBounds(pillXViewPx, pillYViewPx, pillSizeViewPx.width, pillSizeViewPx.height);
    }

    private static final class Pill extends JPanel {

        private static final int HORIZONTAL_PADDING_VIEW_PX = 16;
        private static final int VERTICAL_PADDING_VIEW_PX = 8;
        private static final int LINE_GAP_VIEW_PX = 4;

        Pill(Text text) {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(BorderFactory.createEmptyBorder(
                VERTICAL_PADDING_VIEW_PX, HORIZONTAL_PADDING_VIEW_PX, VERTICAL_PADDING_VIEW_PX, HORIZONTAL_PADDING_VIEW_PX));

            var foreground = FlatLafKey.INSERTION_POINT_BANNER_FOREGROUND.get();

            var titleLabel = new JLabel(text.title());
            // A style and not setFont, because a theme change applies the style again and drops a font set by hand.
            titleLabel.putClientProperty(FlatClientProperties.STYLE, "font: bold $medium.font");
            titleLabel.setForeground(foreground);
            titleLabel.setAlignmentX(CENTER_ALIGNMENT);

            var hintLabel = new JLabel(text.hint());
            hintLabel.putClientProperty(FlatClientProperties.STYLE_CLASS, "small");
            hintLabel.setForeground(foreground);
            hintLabel.setAlignmentX(CENTER_ALIGNMENT);

            add(titleLabel);
            add(Box.createVerticalStrut(LINE_GAP_VIEW_PX));
            add(hintLabel);
        }

        @Override
        protected void paintComponent(Graphics g) {
            var g2 = (Graphics2D) g.create();

            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                var arcViewPx = FlatLafKey.INSERTION_POINT_BANNER_ARC.get();
                g2.setColor(FlatLafKey.INSERTION_POINT_BANNER_BACKGROUND.get());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arcViewPx, arcViewPx);
            } finally {
                g2.dispose();
            }

            super.paintComponent(g);
        }
    }
}
