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
package songscribe.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.font.GlyphVector;
import java.awt.font.TextLayout;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import com.formdev.flatlaf.FlatClientProperties;

import songscribe.dom.Key;
import songscribe.error.RuntimeError;
import songscribe.font.InkBounds;
import songscribe.font.MusescoreIconFont;
import songscribe.font.TextMeasurement;
import songscribe.ui.component.ListCellLabel;

/**
 * The renderer of a key combo item: the key signature beside the name of its key. The staff is at the
 * same height in the item of every key. At its preferred size, an item shows all of the key signature
 * and the name.
 */
public final class KeyCellRenderer implements ListCellRenderer<Key> {

    private static final float FONT_SIZE_PT = 120f;

    private static final Font FONT = MusescoreIconFont.font()
        .deriveFont(FONT_SIZE_PT);

    /** A key signature is shown as on the page, in every theme. */
    private static final ListCellLabel.CellColors SCORE_COLORS =
        new ListCellLabel.CellColors(Color.WHITE, Color.BLACK);

    // Written as escapes, not as the characters themselves: these are Private Use Area
    // codepoints that render as tofu or nothing outside the MusescoreIcon font, so an editor,
    // terminal or diff shows a literal here as an invisible or broken glyph. The escape is the
    // only form that stays readable and greppable everywhere.
    private static final String NO_ACCIDENTALS_GLYPH = "\uF377";

    private static final String[] FLAT_GLYPHS = {
        "\uF37F", "\uF380", "\uF381", "\uF382", "\uF383", "\uF384", "\uF385"
    };

    private static final String[] SHARP_GLYPHS = {
        "\uF378", "\uF379", "\uF37A", "\uF37B", "\uF37C", "\uF37D", "\uF37E"
    };

    private final Map<Key, KeyLabel> cells = new EnumMap<>(Key.class);

    private KeyCellRenderer() {
        KeyLabel.CONTENTS.forEach((key, content) -> cells.put(key, new KeyLabel(content)));
    }

    /**
     * The renderer of the combo must not be replaced: the colors of the combo are chosen to match
     * the rows that this renderer paints.
     */
    public static JComboBox<Key> createCombo() {
        var combo = new JComboBox<>(Key.allKeys().toArray(Key[]::new));
        combo.setRenderer(new KeyCellRenderer());
        applyScoreColors(combo);

        // A key cell is a staff-height glyph, so eight of them — Swing's fixed default — overflow
        // a short display and under-fill a tall one.
        fitPopupToScreen(combo, KeyLabel.CELL_SIZE.height);
        return combo;
    }

    private static void fitPopupToScreen(JComboBox<?> combo, int cellHeightViewPx) {
        combo.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                var window = SwingUtilities.getWindowAncestor(combo);
                var usableHeight = UsableArea.ofScreenOf(window).area().height;
                combo.setMaximumRowCount(Math.max(1, usableHeight / cellHeightViewPx));
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                // The next opening measures again, so a closing popup leaves nothing to undo.
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
                // The next opening measures again, so a cancelled popup leaves nothing to undo.
            }
        });
    }

    @Override
    public Component getListCellRendererComponent(
        JList<? extends Key> list,
        Key value,
        int index,
        boolean isSelected,
        boolean cellHasFocus
    ) {
        var cell = cells.get(value);

        if (cell == null) {
            throw RuntimeError.exit("No render cell for key: " + value);
        }

        cell.applySelectionColors(list, isSelected);
        return cell;
    }

    private static void applyScoreColors(JComboBox<?> combo) {
        var background = UIUtils.hexRgb(SCORE_COLORS.background());
        var foreground = UIUtils.hexRgb(SCORE_COLORS.foreground());

        combo.setOpaque(true);

        // These properties do not reach the popup rows, whose cells take their own colors.
        combo.putClientProperty(
            FlatClientProperties.STYLE,
            "popupBackground: " + background + "; " +
                "foreground: " + foreground + "; " +
                "background: " + background + "; " +
                "editableBackground: " + background
        );
    }

    private static String glyphFor(Key key) {
        if (key == Key.NO_ACCIDENTALS) {
            return NO_ACCIDENTALS_GLYPH;
        }

        var accidentalGlyphs = key.isFlatKey() ? FLAT_GLYPHS : SHARP_GLYPHS;
        return accidentalGlyphs[key.accidentalCount() - 1];
    }

    private static final class KeyLabel extends ListCellLabel {

        private static final int CELL_PADDING_Y_VIEW_PX = 10;
        private static final int GLYPH_BOX_WIDTH_VIEW_PX;
        private static final int GLYPH_BOX_HEIGHT_VIEW_PX;
        private static final int LABEL_GAP_VIEW_PX;
        private static final int LABEL_WIDTH_VIEW_PX;
        private static final double BASELINE_Y_VIEW_PX;
        private static final Dimension CELL_SIZE;

        // GlyphVector and TextLayout cannot change, so one set serves every combo box.
        private record CellContent(
            GlyphVector glyphVector,
            InkBounds glyphInk,
            TextLayout labelLayout
        ) {}

        private static final Map<Key, CellContent> CONTENTS;

        static {
            var contents = new EnumMap<Key, CellContent>(Key.class);

            var maxGlyphWidth = 0.0;
            var maxAboveBaseline = 0.0;
            var maxBelowBaseline = 0.0;
            var maxLabelWidth = 0;

            for (var key : Key.allKeys()) {
                var glyph = glyphFor(key);
                var glyphVector = TextMeasurement.glyphVector(glyph, FONT);
                var glyphInk = TextMeasurement.inkBounds(glyph, FONT);
                maxGlyphWidth = Math.max(maxGlyphWidth, glyphInk.width());
                maxAboveBaseline = Math.max(maxAboveBaseline, glyphInk.aboveBaseline());
                maxBelowBaseline = Math.max(maxBelowBaseline, glyphInk.belowBaseline());

                var textLayout = TextMeasurement.textLayout(KeyDisplay.getDisplayName(key));
                maxLabelWidth = Math.max(
                    maxLabelWidth,
                    (int) Math.ceil(textLayout.getAdvance())
                );

                contents.put(key, new CellContent(glyphVector, glyphInk, textLayout));
            }

            CONTENTS = Map.copyOf(contents);

            // Font metrics for icon fonts include large built-in whitespace that
            // doesn't reflect the actual ink. Use the ink bounds so the cell
            // tightly wraps the rendered image.
            GLYPH_BOX_WIDTH_VIEW_PX = (int) Math.ceil(maxGlyphWidth);
            GLYPH_BOX_HEIGHT_VIEW_PX = (int) Math.ceil(maxAboveBaseline + maxBelowBaseline);
            BASELINE_Y_VIEW_PX = CELL_PADDING_Y_VIEW_PX + maxAboveBaseline;
            LABEL_GAP_VIEW_PX = FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP.get();
            LABEL_WIDTH_VIEW_PX = maxLabelWidth;

            var cellWidth = GLYPH_BOX_WIDTH_VIEW_PX + LABEL_GAP_VIEW_PX + LABEL_WIDTH_VIEW_PX;
            var cellHeight = GLYPH_BOX_HEIGHT_VIEW_PX + 2 * CELL_PADDING_Y_VIEW_PX;
            CELL_SIZE = new Dimension(cellWidth, cellHeight);
        }

        private final CellContent content;

        private KeyLabel(CellContent content) {
            this.content = content;
            setPreferredSize(CELL_SIZE);
        }

        @Override
        protected CellColors unselectedColors(JList<?> list) {
            return SCORE_COLORS;
        }

        @Override
        public void paintComponent(Graphics g) {
            super.paintComponent(g);
            var g2 = (Graphics2D) g;
            var glyphInk = content.glyphInk();
            var labelLayout = content.labelLayout();
            // Use the glyph's ink (not advance width) for centering, since
            // the MusescoreIcon font has a large advance width unrelated to ink size.
            var contentXOffset = Math.max(0, (getWidth() - CELL_SIZE.width) / 2);
            var glyphX = (float) (contentXOffset
                + (GLYPH_BOX_WIDTH_VIEW_PX - glyphInk.width()) / 2
                - glyphInk.leftBearing());
            g2.drawGlyphVector(content.glyphVector(), glyphX, (float) BASELINE_Y_VIEW_PX);

            var labelX = (float) (contentXOffset + GLYPH_BOX_WIDTH_VIEW_PX + LABEL_GAP_VIEW_PX);
            var labelY = (getHeight() + labelLayout.getAscent()
                - labelLayout.getDescent()) / 2f;
            labelLayout.draw(g2, labelX, labelY);
        }
    }
}
