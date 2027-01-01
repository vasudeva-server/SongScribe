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
package songscribe.ui.dialog;

import java.awt.Component;
import java.awt.Insets;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;

import songscribe.ui.FlatLafKey;

/** A titled section of a dialog, which stacks its controls vertically. */
class TitledSection extends JPanel {

    TitledSection(String title) {
        this(title, FlatLafKey.DIALOG_TITLED_BORDER_PADDING.get());
    }

    /**
     * @param insets the space from each edge of the section to its controls, the title included,
     *               in place of the standard padding
     */
    TitledSection(String title, Insets insets) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(new StandardTitledBorder(title, insets));
        setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    /** The space between two sections, one above the other. */
    static Component gap() {
        return Box.createVerticalStrut(FlatLafKey.DIALOG_SECTION_GAP.get());
    }
}
