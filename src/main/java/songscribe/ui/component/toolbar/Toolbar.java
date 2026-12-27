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

package songscribe.ui.component.toolbar;

import java.awt.Dimension;
import java.awt.Insets;
import javax.swing.AbstractButton;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;

import com.formdev.flatlaf.FlatClientProperties;

public class Toolbar extends JToolBar {

    public static final Dimension BUTTON_DIMENSION = new Dimension(36, 36);

    public Toolbar() {
        super(null, SwingConstants.HORIZONTAL);
        setFloatable(false);
        setRollover(true);
        setMargin(new Insets(0, 0, 0, 0));
    }

    /** A toolbar button never takes the focus from the score. */
    public static void initButton(AbstractButton button, Dimension size) {
        button.setFocusable(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setPreferredSize(size);
        button.setMaximumSize(size);
        button.setMinimumSize(size);
    }

    public static void showAsToolbarButton(AbstractButton button) {
        // Outside a JToolBar, FlatLaf draws a button with a filled background; this style draws
        // it flat, with a background on hover and press only, as it is drawn in a toolbar.
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
    }
}
