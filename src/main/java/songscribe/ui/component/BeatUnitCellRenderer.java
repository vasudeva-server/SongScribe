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
 * The renderer of a beat unit combo item: the {@link BeatUnit} as its note. At its preferred size, an
 * item shows all of the note and its dot.
 */
public final class BeatUnitCellRenderer implements ListCellRenderer<BeatUnit> {

    private final Map<BeatUnit, NoteLabel> cells = new EnumMap<>(BeatUnit.class);

    private BeatUnitCellRenderer() {
        for (var unit : BeatUnit.values()) {
            cells.put(unit, new NoteLabel(unit));
        }
    }

    public static JComboBox<BeatUnit> createCombo() {
        var combo = new JComboBox<>(BeatUnit.values());
        combo.setRenderer(new BeatUnitCellRenderer());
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

    private static final class NoteLabel extends ListCellLabel {

        private static final Font FONT = BravuraFont.font().deriveFont(24f);
        private static final String DOT = SMuFLGlyph.AUGMENTATION_DOT.asString();
        private static final int DOT_OFFSET_VIEW_PX = 3;
        private static final int EIGHTH_DOT_OFFSET_VIEW_PX = 1;
        private static final int VERTICAL_PADDING_VIEW_PX = 8;
        private static final int TRAILING_MARGIN_VIEW_PX = 1;
        private static final Dimension CELL_SIZE;
        private static final int BASELINE_Y_VIEW_PX;

        static {
            var ink = TextMeasurement.inkBounds(SMuFLGlyph.NOTE_QUARTER_UP.asString(), FONT);
            var widestNote = 0;

            for (var unit : BeatUnit.values()) {
                widestNote = Math.max(widestNote, measureNoteWidthViewPx(unit));
            }

            var cellHeight = (int) Math.ceil(ink.height()) + VERTICAL_PADDING_VIEW_PX * 2;
            CELL_SIZE = new Dimension(widestNote + TRAILING_MARGIN_VIEW_PX, cellHeight);
            BASELINE_Y_VIEW_PX = VERTICAL_PADDING_VIEW_PX + (int) Math.ceil(ink.aboveBaseline());
        }

        private final BeatUnit unit;
        private final int dotXViewPx;
        private final int noteWidthViewPx;

        private NoteLabel(BeatUnit unit) {
            this.unit = unit;
            dotXViewPx = measureDotXViewPx(unit);
            noteWidthViewPx = measureNoteWidthViewPx(unit);
            setPreferredSize(CELL_SIZE);
            setMinimumSize(CELL_SIZE);
        }

        @Override
        public void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setFont(FONT);

            // The preferred width of a cell is only the widest note and its margin, so a wide note
            // drawn from the center would be cut off.
            var x = Math.min(
                getWidth() / 2,
                getWidth() - TRAILING_MARGIN_VIEW_PX - noteWidthViewPx
            );
            var y = (unit == BeatUnit.SEMI_BREVE) ? (getHeight() / 2) : BASELINE_Y_VIEW_PX;

            g.drawString(unit.noteGlyph().asString(), x, y);

            if (unit.dotted()) {
                g.drawString(DOT, x + dotXViewPx, y);
            }
        }

        /** The distance from the origin of the note to that of its augmentation dot. */
        private static int measureDotXViewPx(BeatUnit unit) {
            var noteAdvance = TextMeasurement.fontMetrics(FONT)
                .stringWidth(unit.noteGlyph().asString());
            var dotOffset = (unit.noteValue() == NoteValue.EIGHTH)
                ? EIGHTH_DOT_OFFSET_VIEW_PX
                : DOT_OFFSET_VIEW_PX;

            return noteAdvance + dotOffset;
        }

        /** The distance from the origin of the note to the end of its ink, the dot included. */
        private static int measureNoteWidthViewPx(BeatUnit unit) {
            var lastGlyph = unit.dotted() ? DOT : unit.noteGlyph().asString();
            var lastGlyphX = unit.dotted() ? measureDotXViewPx(unit) : 0;
            var ink = TextMeasurement.inkBounds(lastGlyph, FONT);

            return lastGlyphX + (int) Math.ceil(ink.leftBearing() + ink.width());
        }
    }
}
