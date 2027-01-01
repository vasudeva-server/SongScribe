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

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.DocPx;
import songscribe.dom.Ss;
import songscribe.engraving.Staff;
import songscribe.ui.renderer.LineContentRenderer;
import songscribe.ui.renderer.LineHighlights;
import songscribe.ui.renderer.LineInvariants;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/** Draws one {@link LineComponent} in its current state of editing, and the selection band over it. */
class LineRenderer {

    private static final DocPx SELECTION_RECT_STROKE_WIDTH = new DocPx(2.0);

    private static final DocPx SELECTION_RECT_ARC = new DocPx(2.0);

    /** So a zero-width band still renders. */
    private static final double MIN_BAND_WIDTH_VIEW_PX = 1.0;

    private final LineComponent lineComponent;

    LineRenderer(LineComponent lineComponent) {
        this.lineComponent = lineComponent;
    }

    /** @param g2 scaled so that one unit is one staff space */
    void render(Graphics2D g2) {
        LineContentRenderer.render(buildInvariants(), g2);
    }

    LineInvariants buildInvariants() {
        var line = lineComponent.getLine();
        var score = lineComponent.getScoreView();
        var activeEditor = score.getActiveLyricEditor();
        var editedLyric = activeEditor == null ? null : activeEditor.editedLyric();

        var lintReport = score.getLintReport();
        var highlights = LineHighlights
            .builder(line, line.index(), lintReport, score.getSelectionCoordinator())
            .setPendingReplacement(pendingReplacement(score.getPreviewManager()))
            .setPlaying(lineComponent.getPlayingNote())
            .setPendingGrace(score.editMode().getGraceEntry().pendingGraceOn(line))
            .build();

        return new LineInvariants(
            highlights,
            lineComponent.getMiddleLine(),
            lineComponent.drawnLayoutResult(),
            lineComponent.staffLineFit(),
            score.getLyricFontMetrics(),
            score.getViewScale(),
            editedLyric,
            LineInvariants.EditingMarks.SHOWN
        );
    }

    /** Null when a click would replace no element. */
    private static LineHighlights.@Nullable PendingReplacement pendingReplacement(PreviewElementManager previewManager) {
        var target = previewManager.replacementTargetLocation();
        var newElement = previewManager.getPreviewElement();

        return target == null || newElement == null
            ? null
            : new LineHighlights.PendingReplacement(target, newElement);
    }

    /** @param g2 in view pixels, with no staff-space scale */
    void renderSelectionBand(Graphics2D g2) {
        var band = lineComponent.getSelectionHandler().getSelectionBand();

        if (band == null) {
            return;
        }

        // This rectangle is a pixel-space overlay drawn outside the Ss transform (see
        // LineComponent.render), so the border must be scaled by the zoom factor explicitly
        // rather than relying on the transform to do it, unlike Ss-space engraved lines.
        var viewScale = lineComponent.getViewScale();
        var arcViewPx = viewScale.toViewPx(SELECTION_RECT_ARC).value();
        var strokeWidthViewPx = viewScale.toViewPx(SELECTION_RECT_STROKE_WIDTH).value();
        var halfStrokeWidthViewPx = strokeWidthViewPx / 2;

        // The stroke is centered on the rectangle's path, so it extends halfStrokeWidthViewPx
        // beyond each edge. Swing clips painting at the line's own bounds, so a drag that
        // reaches the left or right of the line would otherwise have its
        // border cut off there. Keep the drawn path inset horizontally by that half-width so
        // the full stroke always lands inside the line.
        var minXViewPx = halfStrokeWidthViewPx;
        var maxXViewPx = lineComponent.getWidth() - 1 - halfStrokeWidthViewPx;

        // Sub-pixel on purpose: the shape drawn is a RoundRectangle2D.Double, and rounding the
        // edges would make the band's two axes disagree about where they sit.
        var leftViewPx = Math.max(viewScale.toViewPx(band.leftSs()).value(), minXViewPx);
        var rightViewPx = Math.min(viewScale.toViewPx(band.rightSs()).value(), maxXViewPx);
        var widthViewPx = Math.max(MIN_BAND_WIDTH_VIEW_PX, rightViewPx - leftViewPx);

        // The band's vertical extent is the staff's own, not the drag's: it straddles the top
        // and bottom staff lines however the mouse moves. Unlike the horizontal edges, those
        // are well inside the component, so no inset is needed to keep the stroke from clipping.
        var middleLine = lineComponent.getMiddleLine();
        var topViewPx = viewScale.toViewPx(new Ss(middleLine.toComponentYSs(-Staff.STAFF_HALF_SS))).value();
        var bottomViewPx = viewScale.toViewPx(new Ss(middleLine.toComponentYSs(Staff.STAFF_HALF_SS))).value();

        var roundRect = new RoundRectangle2D.Double(
                leftViewPx, topViewPx, widthViewPx, bottomViewPx - topViewPx, arcViewPx, arcViewPx);

        try (var _ = GraphicsState.save(g2)) {
            g2.setStroke(new BasicStroke((float) strokeWidthViewPx));
            g2.setColor(ScoreColors.getSelectionColor());
            g2.draw(roundRect);
        }
    }
}
