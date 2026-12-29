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

import java.awt.Dimension;
import java.awt.Insets;
import javax.swing.AbstractButton;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.UIScale;

/** A row of toolbar buttons that stays in its place, and the look of a button of such a row. */
public final class Toolbar extends JToolBar {

    static final Dimension BUTTON_DIMENSION = new Dimension(36, 36);

    private static final String FACE_INSETS_KEY = "Button.toolbar.spacingInsets";

    public Toolbar() {
        super(null, SwingConstants.HORIZONTAL);
        setFloatable(false);
        setRollover(true);
        setMargin(new Insets(0, 0, 0, 0));
    }

    static void showAsToolbarButtonOfSize(AbstractButton button, Dimension size) {
        showAsToolbarButton(button);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setPreferredSize(size);
        button.setMaximumSize(size);
        button.setMinimumSize(size);
    }

    /** The button never takes the focus, so the score keeps it. */
    static void showAsToolbarButton(AbstractButton button) {
        button.setFocusable(false);
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
    }

    /**
     * The left edge of the visible face of {@code button}, in its own coordinates. A button with
     * the toolbar look draws its face inside its edge.
     */
    static int faceLeftViewPx(AbstractButton button) {
        var buttonType = button.getClientProperty(FlatClientProperties.BUTTON_TYPE);

        if (!FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON.equals(buttonType)) {
            return 0;
        }

        return UIScale.scale(UIManager.getInsets(FACE_INSETS_KEY).left);
    }
}
