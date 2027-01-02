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

import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JComponent;

import songscribe.dom.Ss;
import songscribe.dom.ViewPx;
import songscribe.ui.FlatLafKey;
import songscribe.ui.ViewScale;

/**
 * One score line wide plus a gap at each end, so a preview that wraps does so at an edge the user can
 * see. A sample that is wider than the line does not make the dialog wider: with
 * {@link SongSettingsPreviewRow.Placement#LEFT} the row cuts it at the right. The height is the
 * preview's own, so an empty preview collapses the row instead of leaving a colored band.
 */
final class FixedWidthPreviewRow extends SongSettingsPreviewRow {

    private final int horizontalPaddingViewPx = FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP.get();

    private ViewPx lineWidth = new ViewPx(0);

    FixedWidthPreviewRow(JComponent preview, Placement placement) {
        super(preview, placement);
        setBorder(BorderFactory.createEmptyBorder(
            0,
            horizontalPaddingViewPx,
            0,
            horizontalPaddingViewPx
        ));
    }

    private int paddedWidthViewPx() {
        return lineWidth.sizePx() + 2 * horizontalPaddingViewPx;
    }

    void setLineWidth(Ss lineWidthSs) {
        lineWidth = ViewScale.NATURAL.toViewPx(lineWidthSs);
        revalidate();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(paddedWidthViewPx(), super.getPreferredSize().height);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(paddedWidthViewPx(), super.getMinimumSize().height);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(paddedWidthViewPx(), super.getMaximumSize().height);
    }
}
