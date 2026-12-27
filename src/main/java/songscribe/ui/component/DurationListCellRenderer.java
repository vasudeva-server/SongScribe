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
import java.awt.Font;
import java.awt.Graphics;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.ListCellRenderer;

import songscribe.dom.BeatUnit;
import songscribe.dom.NoteValue;
import songscribe.error.RuntimeError;
import songscribe.font.TextMeasurement;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;

/**
 * A {@link ListCellRenderer} for {@link BeatUnit} values that paints SMuFL music glyphs.
 * Use {@link #createCombo(BeatUnit[])} to build a fully configured combo box.
 */
public final class DurationListCellRenderer implements ListCellRenderer<BeatUnit> {

    private static final Font FONT = BravuraFont.font().deriveFont(24f);
    private static final int VERTICAL_PADDING_VIEW_PX = 8;
    private static final Dimension CELL_SIZE;
    private static final int BASELINE_Y_VIEW_PX;

    static {
        var ink = TextMeasurement.inkBounds(SMuFLGlyph.NOTE_QUARTER_UP.asString(), FONT);
        var cellWidth = (int) Math.ceil(ink.width()) * 2;
        var cellHeight = (int) Math.ceil(ink.height()) + VERTICAL_PADDING_VIEW_PX * 2;
        CELL_SIZE = new Dimension(cellWidth, cellHeight);
        BASELINE_Y_VIEW_PX = VERTICAL_PADDING_VIEW_PX + (int) Math.ceil(ink.aboveBaseline());
    }

    private final Map<BeatUnit, NoteLabel> cells = new EnumMap<>(BeatUnit.class);

    public DurationListCellRenderer() {
        for (var duration : BeatUnit.values()) {
            cells.put(duration, new NoteLabel(duration));
        }
    }

    public static JComboBox<BeatUnit> createCombo(BeatUnit[] values) {
        var combo = new JComboBox<>(values);
        combo.setRenderer(new DurationListCellRenderer());
        combo.setEditable(false);
        return combo;
    }

    @Override
    public Component getListCellRendererComponent(
        JList<? extends BeatUnit> list,
        BeatUnit value,
        int index,
        boolean isSelected,
        boolean cellHasFocus
    ) {
        var cell = cells.get(value);

        if (cell == null) {
            throw RuntimeError.exit("No render cell for beat unit: " + value);
        }

        cell.applySelectionColors(list, isSelected);
        return cell;
    }

    private static final class NoteLabel extends BaseLabel {

        private static final String DOT = SMuFLGlyph.AUGMENTATION_DOT.asString();
        private static final int DOT_OFFSET_VIEW_PX = 3;
        private static final int EIGHTH_DOT_OFFSET_VIEW_PX = 1;

        private final BeatUnit duration;

        private NoteLabel(BeatUnit duration) {
            this.duration = duration;
            setPreferredSize(CELL_SIZE);
            setMinimumSize(CELL_SIZE);
        }

        @Override
        public void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setFont(FONT);

            var text = duration.noteGlyph().asString();
            var x = getWidth() / 2;
            var y = (duration == BeatUnit.SEMI_BREVE) ? (getHeight() / 2) : BASELINE_Y_VIEW_PX;

            g.drawString(text, x, y);

            if (duration.dotted()) {
                var metrics = g.getFontMetrics();
                var width = metrics.stringWidth(text);

                var dotOffset = (duration.noteValue() == NoteValue.EIGHTH)
                    ? EIGHTH_DOT_OFFSET_VIEW_PX
                    : DOT_OFFSET_VIEW_PX;

                g.drawString(DOT, x + width + dotOffset, y);
            }
        }
    }
}
