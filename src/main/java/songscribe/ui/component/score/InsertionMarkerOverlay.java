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

package songscribe.ui.component.score;

import java.awt.Graphics2D;
import java.awt.geom.Line2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementType;
import songscribe.dom.StaffElement;
import songscribe.engraving.StaffPosition;
import songscribe.layout.LayoutElementMemo;
import songscribe.layout.PreviewPlacement;
import songscribe.smufl.BBox;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

/**
 * The insertion-point marker: a rounded vertical line that spans every staff position a note could
 * occupy, at the place where a pending placement would go.
 */
public final class InsertionMarkerOverlay extends LineOverlayComponent {

    private static final double INSERTION_POINT_THICKNESS_SS = 0.25;

    /**
     * Ranges from 0 to elementCount inclusive; null when nothing is tracked. Meaningless while
     * {@link #getTargetLine()} is null.
     */
    private @Nullable Integer targetIndex = null;

    /** The element whose place the marker shows. */
    private final StaffElement markedElement = ElementType.CROTCHET.newInstance();

    private final LayoutElementMemo<PreviewPlacement> placement = new LayoutElementMemo<>();

    public InsertionMarkerOverlay(OverlayHost host) {
        super(host);
    }

    /**
     * Safe to call every time the tracked insertion point changes, including when only the index
     * changes on the same line.
     */
    public void setTarget(LineComponent line, int index) {
        targetIndex = index;
        showOn(line);
    }

    public void clearTarget() {
        targetIndex = null;
        showOn(null);
    }

    @Override
    protected @Nullable PlacedInk placedInk(LineComponent line) {
        if (targetIndex == null) {
            return null;
        }

        var layoutResult = line.getLayoutResult();

        if (layoutResult == null) {
            return null;
        }

        // Center the marker on the head the insertion X was computed for, measured per type rather
        // than with the black-notehead constant.
        var xSs = placement.on(layoutResult, markedElement, PreviewPlacement::new).insertionMarkerXSs(targetIndex)
            + markedElement.getGlyphWidthSs() / 2;

        var middleLineYSs = line.getMiddleLineYSs();

        return new MarkerInk(
            xSs, middleLineYSs + StaffPosition.MIN.toSs(), middleLineYSs + StaffPosition.MAX.toSs());
    }

    private record MarkerInk(double xSs, double topYSs, double bottomYSs) implements PlacedInk {

        @Override
        public BBox boundsSs() {
            var halfThicknessSs = INSERTION_POINT_THICKNESS_SS / 2;

            return new BBox(xSs - halfThicknessSs, topYSs, xSs + halfThicknessSs, bottomYSs);
        }

        @Override
        public void paint(Graphics2D g2) {
            try (var _ = GraphicsState.save(g2)) {
                g2.setColor(ScoreColors.getPreviewElementColor());
                var line = new Line2D.Double(xSs, topYSs, xSs, bottomYSs);
                GraphicUtils.drawRoundedLine(g2, line, INSERTION_POINT_THICKNESS_SS);
            }
        }
    }
}
