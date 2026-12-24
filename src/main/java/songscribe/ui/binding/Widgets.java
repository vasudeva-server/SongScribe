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
package songscribe.ui.binding;

import java.awt.Color;
import java.awt.Font;
import javax.swing.JComponent;
import javax.swing.JLabel;

import songscribe.binding.WritableValue;

/**
 * Writable views over the presentation state of a component. Each is a {@link WritableValue} and
 * not a property because Swing offers no notification for this state, so a binding that took one
 * as its source would never run.
 */
public final class Widgets {

    private Widgets() {}

    public static WritableValue<Boolean> enabled(JComponent component) {
        return component::setEnabled;
    }

    public static WritableValue<Boolean> visible(JComponent component) {
        return component::setVisible;
    }

    public static WritableValue<Color> background(JComponent component) {
        return component::setBackground;
    }

    public static WritableValue<Font> font(JComponent component) {
        return font -> {
            component.setFont(font);
            component.revalidate();
            component.repaint();
        };
    }

    public static WritableValue<String> labelText(JLabel label) {
        return label::setText;
    }
}
