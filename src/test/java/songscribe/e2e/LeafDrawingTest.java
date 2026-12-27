/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.e2e;

import java.awt.Color;
import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.ListCellRenderer;

import org.junit.jupiter.api.Test;

import songscribe.dom.BeatUnit;
import songscribe.dom.Key;
import songscribe.ui.Appearance;
import songscribe.ui.FlatLafKey;
import songscribe.ui.KeyCellRenderer;
import songscribe.ui.component.BeatUnitCellRenderer;
import songscribe.ui.component.ListCellLabel.CellColors;
import songscribe.ui.component.StatusBar;
import songscribe.ui.component.toolbar.MainToolbarPanel;
import songscribe.ui.dialog.KeyChangeDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The drawing of the widgets that are not part of the page: the separator lines of the bars, the
 * glyphs and the colors of the items of the key and beat unit lists, and the colors of the closed key
 * combo.
 */
class LeafDrawingTest extends E2ETest {

    private static final int CAPTURE_MARGIN_VIEW_PX = 20;

    /** How many times its preferred width a row is, so that its center is far from its edge. */
    private static final int WIDE_ROW_FACTOR = 4;

    /** The space between the origin of a note and its ink, with its anti-aliasing. */
    private static final int NOTE_BEARING_TOLERANCE_VIEW_PX = 2;

    /** Far enough from an edge of a combo box to be clear of its border and focus ring. */
    private static final int COMBO_BLANK_INSET_VIEW_PX = 6;

    private static final CellColors LIST_COLORS = new CellColors(Color.YELLOW, Color.BLUE);
    private static final CellColors SELECTION_COLORS = new CellColors(Color.GREEN, Color.RED);
    private static final CellColors OVERWRITTEN_COLORS = new CellColors(Color.CYAN, Color.MAGENTA);
    private static final CellColors SCORE_COLORS = new CellColors(Color.WHITE, Color.BLACK);

    private final AppearanceDriver appearance = new AppearanceDriver(app);
    private final DialogDriver dialogs = new DialogDriver(app);
    private final KeyChangeDriver keys = new KeyChangeDriver(score, dialogs);

    @Test
    void testTheStatusBarAndTheToolbarDrawTheirSeparatorLines() {
        score.newSong();
        var statusBar = app.robot().finder().findByType(StatusBar.class);
        var toolbar = app.robot().finder().findByType(MainToolbarPanel.class);

        var statusBarImage = PixelCapture.capture(statusBar);
        var toolbarImage = PixelCapture.capture(toolbar);

        assertRowIsSeparator(statusBarImage, 0, "the top of the status bar");
        assertRowIsSeparator(toolbarImage, 0, "the top of the toolbar");
        assertRowIsSeparator(toolbarImage, toolbarImage.getHeight() - 1, "the bottom of the toolbar");
    }

    @Test
    void testTheKeyItemsAreNotCutOff() {
        var renderer = rendererOf(KeyCellRenderer::createCombo);

        for (var key : Key.allKeys()) {
            assertNotCutOff(cellAtPreferredSize(renderer, key), "the item of the key " + key);
        }
    }

    @Test
    void testTheBeatUnitItemsAreNotCutOff() {
        var renderer = rendererOf(BeatUnitCellRenderer::createCombo);

        for (var unit : BeatUnit.values()) {
            assertNotCutOff(cellAtPreferredSize(renderer, unit), "the item of the beat unit " + unit);
        }
    }

    @Test
    void testTheStaffOfEveryKeyItemIsAtTheSameHeight() {
        var renderer = rendererOf(KeyCellRenderer::createCombo);
        var staffBottoms = new EnumMap<Key, Double>(Key.class);

        for (var key : Key.allKeys()) {
            var image = PixelCapture.capture(cellAtPreferredSize(renderer, key));
            var whole = new Rectangle(image.getWidth(), image.getHeight());
            var ink = PixelCapture.inkBounds(image, whole);
            assertThat(ink.isEmpty()).as("the item of the key %s paints nothing", key).isFalse();

            // The picture of every key ends at the bottom of its staff, below the name of the key.
            staffBottoms.put(key, ink.getMaxY());
        }

        assertThat(new HashSet<>(staffBottoms.values()))
            .as("the bottom line of the staff in each item: %s", staffBottoms)
            .hasSize(1);
    }

    @Test
    void testAKeyItemTakesItsColorsEachTimeItIsUsed() {
        assertTakesItsColorsEachTimeItIsUsed(
            rendererOf(KeyCellRenderer::createCombo), Key.NO_ACCIDENTALS, SCORE_COLORS);
    }

    @Test
    void testABeatUnitItemTakesItsColorsEachTimeItIsUsed() {
        assertTakesItsColorsEachTimeItIsUsed(
            rendererOf(BeatUnitCellRenderer::createCombo), BeatUnit.CROTCHET, LIST_COLORS);
    }

    @Test
    void testABeatUnitNoteStartsAtTheCenterOfItsRow() {
        var renderer = rendererOf(BeatUnitCellRenderer::createCombo);

        for (var unit : BeatUnit.values()) {
            var cell = cellAtPreferredSize(renderer, unit);
            AppDriver.readOnEventThread(() -> {
                cell.setSize(cell.getWidth() * WIDE_ROW_FACTOR, cell.getHeight());

                return cell;
            });
            var image = PixelCapture.capture(cell);
            var ink = PixelCapture.inkBounds(image, new Rectangle(image.getWidth(), image.getHeight()));

            assertThat(ink.x)
                .as("the left edge of the note of the beat unit %s in a row %d wide", unit, image.getWidth())
                .isCloseTo(image.getWidth() / 2, within(NOTE_BEARING_TOLERANCE_VIEW_PX));
        }
    }

    @Test
    void testTheClosedKeyComboIsBlackOnWhiteInTheDarkTheme() {
        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.DARK);
            score.loadFixture(SongFixture.REDUNDANT_KEY_CHANGES);
            var header = keys.openOnHeader(ScoreDriver.SECOND_LINE);
            var combo = header.comboBox(KeyChangeDialog.KEYS_COMBO).target();
            var image = PixelCapture.capture(combo);

            // Inside the border and above the cell's glyph, so nothing but the background is there.
            assertThat(new Color(image.getRGB(image.getWidth() / 2, COMBO_BLANK_INSET_VIEW_PX)))
                .as("the background of the closed combo").isEqualTo(SCORE_COLORS.background());

            // The arrow button is as wide as the combo is high, and is not part of the value.
            var value = new Rectangle(
                COMBO_BLANK_INSET_VIEW_PX,
                COMBO_BLANK_INSET_VIEW_PX,
                image.getWidth() - image.getHeight(),
                image.getHeight() - 2 * COMBO_BLANK_INSET_VIEW_PX);
            assertThat(PixelCapture.containsColor(image, value, SCORE_COLORS.foreground()))
                .as("the key signature and the name are drawn in the score's ink").isTrue();
            dialogs.pressCancel(header);
        });
    }

    private static <T> ListCellRenderer<? super T> rendererOf(Supplier<? extends JComboBox<T>> comboFactory) {
        return AppDriver.readOnEventThread(() -> comboFactory.get().getRenderer());
    }

    private static <T> Component cellAtPreferredSize(ListCellRenderer<? super T> renderer, T value) {
        return AppDriver.readOnEventThread(() -> {
            var cell = renderer.getListCellRendererComponent(new JList<T>(), value, 0, false, false);
            cell.setSize(cell.getPreferredSize());

            return cell;
        });
    }

    private static <T> void assertTakesItsColorsEachTimeItIsUsed(
        ListCellRenderer<? super T> renderer,
        T value,
        CellColors unselectedColors
    ) {
        var shownColors = AppDriver.readOnEventThread(() -> {
            var list = new JList<T>();
            list.setBackground(LIST_COLORS.background());
            list.setForeground(LIST_COLORS.foreground());
            list.setSelectionBackground(SELECTION_COLORS.background());
            list.setSelectionForeground(SELECTION_COLORS.foreground());

            var selected = colorsOf(renderer.getListCellRendererComponent(list, value, 0, true, false));

            var cell = renderer.getListCellRendererComponent(list, value, 0, false, false);
            var unselected = colorsOf(cell);

            // A combo box does this to the cell that it paints as its closed value.
            cell.setBackground(OVERWRITTEN_COLORS.background());
            cell.setForeground(OVERWRITTEN_COLORS.foreground());
            var unselectedAgain = colorsOf(
                renderer.getListCellRendererComponent(list, value, 0, false, false));

            return List.of(selected, unselected, unselectedAgain);
        });

        assertThat(shownColors)
            .as("the colors when selected, when not selected, and after a combo box overwrote them")
            .containsExactly(SELECTION_COLORS, unselectedColors, unselectedColors);
    }

    private static CellColors colorsOf(Component cell) {
        return new CellColors(cell.getBackground(), cell.getForeground());
    }

    private static void assertRowIsSeparator(BufferedImage image, int y, String place) {
        var separator = AppDriver.readOnEventThread(FlatLafKey.TOOLBAR_SEPARATOR_COLOR::get);

        for (var x = 0; x < image.getWidth(); x++) {
            assertThat(image.getRGB(x, y)).as("%s at x %d", place, x).isEqualTo(separator.getRGB());
        }
    }

    private static void assertNotCutOff(Component cell, String item) {
        var image = PixelCapture.captureWithMargin(cell, CAPTURE_MARGIN_VIEW_PX);
        var cellBounds = AppDriver.readOnEventThread(() -> new Rectangle(
            new Point(CAPTURE_MARGIN_VIEW_PX, CAPTURE_MARGIN_VIEW_PX), cell.getSize()));

        // The cell fills its own rectangle, so any paint outside it is a part that a list cuts off.
        var painted = PixelCapture.inkBounds(image);
        assertThat(cellBounds.contains(painted))
            .as("%s at %s covers all of its paint at %s", item, cellBounds, painted)
            .isTrue();
        assertThat(PixelCapture.inkBounds(image, cellBounds).isEmpty()).as("%s paints a glyph", item).isFalse();
    }
}
