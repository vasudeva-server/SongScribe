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
import java.awt.FlowLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;

import songscribe.ui.FlatLafKey;

/** A page-colored row carrying one preview. */
class SongSettingsPreviewRow extends JPanel {

    /** Where the preview stands in its row. */
    enum Placement {

        /** For a preview that is never wider than the row: a wider one is cut at both ends. */
        CENTERED(FlowLayout.CENTER),

        /** A preview that is wider than the row is cut at the right only. */
        LEFT(FlowLayout.LEFT);

        private final int flowAlignment;

        Placement(int flowAlignment) {
            this.flowAlignment = flowAlignment;
        }
    }

    SongSettingsPreviewRow(JComponent preview, Placement placement) {
        super(new FlowLayout(placement.flowAlignment, 0, 0));
        setOpaque(true);
        setBackground(FlatLafKey.SCORE_PAGE_SCREEN_BACKGROUND.get());
        setAlignmentX(Component.LEFT_ALIGNMENT);
        add(preview);
    }
}
