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

package songscribe.ui.component;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.time.Year;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;

import org.jspecify.annotations.Nullable;

import songscribe.Version;
import songscribe.ui.BundledImages;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.util.RenderingQuality;

/**
 * The window that covers the wait while the application starts.
 *
 * <p>EDT only.
 */
public class SplashWindow extends JWindow {

    private static @Nullable BufferedImage cachedSplashImage = null;
    private static final Color bg = FlatLafKey.SPLASH_WINDOW_BACKGROUND.get();

    private final JPanel contentPanel = createContentPanel(null);

    public SplashWindow() {
        super((Frame) null);
        init();
    }

    private static BufferedImage splashImage() {
        // The About window rebuilds the content panel on every open; the image never changes.
        if (cachedSplashImage == null) {
            cachedSplashImage = BundledImages.read("/images/splash.jpg");
        }

        return cachedSplashImage;
    }

    /** @param extraContent shown below the version; {@code null} for a panel with no extra content */
    public static JPanel createContentPanel(@Nullable JComponent extraContent) {
        var image = splashImage();
        var content = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);

                // FlatLaf leaves AATextInfo null, so this window's default Graphics
                // paints text with no antialiasing and integer metrics, making it wider
                // than Swing measured the labels — clipping the last glyph. Apply the
                // project's unified hints (same as the score) so painted text matches
                // measurement; child labels inherit these hints from this Graphics.
                if (g instanceof Graphics2D g2) {
                    RenderingQuality.apply(g2);
                }

                var x = (getWidth() - image.getWidth()) / 2;
                var y = (getHeight() - image.getHeight()) / 2;
                g.drawImage(image, x, y, this);
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(image.getWidth(), image.getHeight());
            }
        };

        content.setBackground(bg);
        content.setOpaque(true);

        var infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setBackground(bg);
        infoPanel.setBorder(UIUtils.spacingBorder(FlatLafKey.SPLASH_WINDOW_PADDING));
        content.add(infoPanel, BorderLayout.SOUTH);

        var versionRow = new JPanel(new BorderLayout());
        versionRow.setOpaque(false);
        versionRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        versionRow.add(
            createLabel("SongScribe Writer " + Version.PUBLIC_VERSION),
            BorderLayout.WEST
        );
        versionRow.add(
            createLabel("©" + Year.now().getValue() + " Sri Chinmoy Centres International"),
            BorderLayout.EAST
        );
        infoPanel.add(versionRow);

        if (extraContent != null) {
            infoPanel.add(extraContent);
        }

        return content;
    }

    public void showSplash() {
        setVisible(true);

        // Paint now, because the event thread goes on to build the main window.
        contentPanel.paintImmediately(0, 0, contentPanel.getWidth(), contentPanel.getHeight());
        Toolkit.getDefaultToolkit().sync();
    }

    public void closeSplash() {
        setVisible(false);
        dispose();
    }

    private void init() {
        setContentPane(contentPanel);
        setBackground(bg);
        pack();
        setLocationRelativeTo(null);
    }

    private static JLabel createLabel(String text) {
        var label = new JLabel(text);
        label.setForeground(FlatLafKey.SPLASH_WINDOW_FOREGROUND.get());
        return label;
    }
}
