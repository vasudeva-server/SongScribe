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

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import com.formdev.flatlaf.ui.FlatUIUtils;
import com.formdev.flatlaf.util.UIScale;

/**
 * A square button with no text, showing a down chevron like the arrow of a combo box. A click
 * opens a popup menu of labels below the button, and choosing one hands its label to the
 * consumer.
 *
 * <p>The button is as wide as it is tall, and as tall as a one-row text field, so it sits level
 * with one.
 */
public class ChevronMenuButton extends JButton {

    private static final int CHEVRON_SIZE = 9;
    private static final float CHEVRON_THICKNESS = 1f;
    private static final float NO_OFFSET = 0f;
    private static final int ICON_SIZE = 12;
    private static final String ARROW_COLOR_KEY = "ComboBox.buttonArrowColor";
    private static final String DISABLED_ARROW_COLOR_KEY = "ComboBox.buttonDisabledArrowColor";

    // JButton's constructor calls updateUI, which sets this, before this class's field
    // initializers run, so an initializer here would overwrite the measured side with 0.
    private int sideViewPx;

    /**
     * @param labels   the popup's items, in order
     * @param onChosen receives the label of the item the user chose
     */
    public ChevronMenuButton(List<String> labels, Consumer<String> onChosen) {
        super(new ChevronIcon());
        var menu = new JPopupMenu();

        for (var label : labels) {
            var item = new JMenuItem(label);
            item.addActionListener(_ -> onChosen.accept(label));
            menu.add(item);
        }

        setFocusable(false);
        addActionListener(_ -> menu.show(this, 0, getHeight()));
    }

    /**
     * The side of the square is the height of a one-row text field, which the look and feel
     * decides.
     */
    @Override
    public void updateUI() {
        super.updateUI();
        sideViewPx = new JTextField().getPreferredSize().height;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(sideViewPx, sideViewPx);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    private static final class ChevronIcon implements Icon {

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            var graphics2d = (Graphics2D) graphics.create();

            try {
                var colorKey = component.isEnabled() ? ARROW_COLOR_KEY : DISABLED_ARROW_COLOR_KEY;
                graphics2d.setColor(UIManager.getColor(colorKey));
                FlatUIUtils.setRenderingHints(graphics2d);
                FlatUIUtils.paintArrow(
                    graphics2d,
                    x,
                    y,
                    getIconWidth(),
                    getIconHeight(),
                    SwingConstants.SOUTH,
                    true,
                    CHEVRON_SIZE,
                    CHEVRON_THICKNESS,
                    NO_OFFSET,
                    NO_OFFSET
                );
            } finally {
                graphics2d.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return UIScale.scale(ICON_SIZE);
        }

        @Override
        public int getIconHeight() {
            return UIScale.scale(ICON_SIZE);
        }
    }
}
