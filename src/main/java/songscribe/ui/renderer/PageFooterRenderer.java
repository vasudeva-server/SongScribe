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
import java.awt.geom.Rectangle2D;
import java.util.stream.Stream;

import songscribe.layout.PageFooter;
import songscribe.ui.OutputScale;
import songscribe.util.GraphicsState;

/** Draws the footer row of a page. */
public final class PageFooterRenderer {

    public enum CopyrightLine {
        SHOWN,
        HIDDEN
    }

    /** The number of the row, when it has one, is drawn also while the copyright line is hidden. */
    public record Footer(PageFooter.Row row, CopyrightLine copyrightLine) {

        private Stream<PageFooter.Label> drawnLabels() {
            var number = Stream.ofNullable(row.number());

            return switch (copyrightLine) {
                case SHOWN -> Stream.concat(Stream.of(row.copyrightLine()), number);
                case HIDDEN -> number;
            };
        }
    }

    private PageFooterRenderer() {
    }

    /**
     * @param page the whole page with its margins, in output pixels of {@code scale}
     * @param g2 has no staff-space transform: its unit is an output pixel of {@code scale}
     */
    public static void render(Footer footer, Rectangle2D page, Graphics2D g2, OutputScale scale) {
        var baseline = (float) (page.getY() + scale.textPosition(footer.row().baseline()));

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.ELEMENT_COLOR);

            footer.drawnLabels().forEach(label -> {
                g2.setFont(scale.toOutputFont(label.font()));
                g2.drawString(
                    label.text(), (float) (page.getX() + scale.textPosition(label.originX())), baseline);
            });
        }
    }
}
