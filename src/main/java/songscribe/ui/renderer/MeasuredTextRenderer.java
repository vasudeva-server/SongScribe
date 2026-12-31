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

package songscribe.ui.renderer;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;

import songscribe.layout.ScorePages.Content;
import songscribe.ui.OutputScale;
import songscribe.util.GraphicsState;

/**
 * Draws the text above and below the staves.
 * <p>
 * Text that does not fit takes the overflow color, the same as that of a staff line holding more
 * than the staff can show, because both mean the page shows less than the document holds.
 */
public final class MeasuredTextRenderer {

    private MeasuredTextRenderer() {
    }

    /**
     * @param g2 has no staff-space transform: its unit is an output pixel of {@code scale}
     * @param topLeft in output pixels
     */
    public static void render(Content.Text content, Graphics2D g2, Point2D.Double topLeft, OutputScale scale) {
        var pxPerSs = scale.pxPerSs();

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(switch (content.fit()) {
                case FITS -> ScoreColors.ELEMENT_COLOR;
                case CUT -> ScoreColors.getOverflowColor();
            });

            for (var line : content.text().lines()) {
                g2.setFont(scale.toOutputFont(line.font()));

                // From the measured baseline of each line, never from a sum of line heights in pixels:
                // the rounding of a height, times the number of lines, departs from the measured text.
                g2.drawString(
                    line.text(),
                    (float) (topLeft.x + line.x().value() * pxPerSs),
                    (float) (topLeft.y + scale.textPosition(line.baseline())));
            }
        }
    }
}
