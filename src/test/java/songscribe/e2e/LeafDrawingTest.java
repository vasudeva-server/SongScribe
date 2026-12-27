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

import java.awt.Component;
import java.awt.image.BufferedImage;
import javax.swing.JList;

import org.junit.jupiter.api.Test;

import songscribe.dom.BeatUnit;
import songscribe.dom.Key;
import songscribe.ui.FlatLafKey;
import songscribe.ui.KeyCellRenderer;
import songscribe.ui.component.DurationListCellRenderer;
import songscribe.ui.component.StatusBar;
import songscribe.ui.component.toolbar.MainToolbarPanel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The drawing of the widgets that are not part of the page: the separator lines of the bars, and the
 * glyphs in the items of the key and beat unit lists.
 */
class LeafDrawingTest extends E2ETest {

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
    void testTheGlyphsOfTheKeyAndBeatUnitItemsAreNotCutOff() {
        var keys = AppDriver.readOnEventThread(() -> KeyCellRenderer.createCombo().getRenderer());

        for (var key : Key.allKeys()) {
            var cell = AppDriver.readOnEventThread(
                () -> sized(keys.getListCellRendererComponent(new JList<>(), key, 0, false, false)));

            assertInkIsInside(PixelCapture.capture(cell), "the item of the key " + key);
        }

        var durations = AppDriver.readOnEventThread(
            () -> DurationListCellRenderer.createCombo().getRenderer());

        for (var duration : BeatUnit.values()) {
            var cell = AppDriver.readOnEventThread(() -> sized(
                durations.getListCellRendererComponent(new JList<>(), duration, 0, false, false)));
            var image = PixelCapture.capture(cell);
            var item = "the item of the beat unit " + duration;

            assertInkIsInside(image, item);
            assertRightColumnIsBackground(image, item);
        }
    }

    private static void assertRightColumnIsBackground(BufferedImage image, String item) {
        var background = image.getRGB(0, 0);

        for (var y = 0; y < image.getHeight(); y++) {
            assertThat(image.getRGB(image.getWidth() - 1, y))
                .as("the right column of %s", item)
                .isEqualTo(background);
        }
    }

    private static Component sized(Component component) {
        component.setSize(component.getPreferredSize());

        return component;
    }

    private static void assertRowIsSeparator(BufferedImage image, int y, String place) {
        var separator = AppDriver.readOnEventThread(FlatLafKey.TOOLBAR_SEPARATOR_COLOR::get);

        for (var x = 0; x < image.getWidth(); x++) {
            assertThat(image.getRGB(x, y)).as("%s at x %d", place, x).isEqualTo(separator.getRGB());
        }
    }

    /** The top and bottom rows hold only the background, and some pixel between them does not. */
    private static void assertInkIsInside(BufferedImage image, String item) {
        var background = image.getRGB(0, 0);
        var lastRow = image.getHeight() - 1;
        var hasInk = false;

        for (var x = 0; x < image.getWidth(); x++) {
            assertThat(image.getRGB(x, 0)).as("the top row of %s", item).isEqualTo(background);
            assertThat(image.getRGB(x, lastRow)).as("the bottom row of %s", item).isEqualTo(background);

            for (var y = 1; y < lastRow; y++) {
                hasInk |= image.getRGB(x, y) != background;
            }
        }

        assertThat(hasInk).as("%s paints a glyph", item).isTrue();
    }
}
