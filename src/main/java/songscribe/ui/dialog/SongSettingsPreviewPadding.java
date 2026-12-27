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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;

/** A preview padded in its own background color. */
final class SongSettingsPreviewPadding extends JPanel {

    /**
     * @param preview the padding takes the background color that the preview has at this call
     */
    SongSettingsPreviewPadding(JComponent preview, Insets padding) {
        super(new BorderLayout());
        var backgroundColor = preview.getBackground();
        setOpaque(true);
        setBackground(backgroundColor);
        setBorder(BorderFactory.createMatteBorder(
            padding.top, padding.left, padding.bottom, padding.right, backgroundColor
        ));
        setAlignmentX(Component.LEFT_ALIGNMENT);
        add(preview, BorderLayout.CENTER);
    }
}
