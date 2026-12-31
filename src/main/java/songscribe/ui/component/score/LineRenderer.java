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
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.DocPx;
import songscribe.dom.NoteElement;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.Staff;
import songscribe.ui.renderer.ArticulationRenderer;
import songscribe.ui.renderer.AttachmentRenderer;
import songscribe.ui.renderer.AttributionRenderer;
import songscribe.ui.renderer.BeamGroupRenderer;
import songscribe.ui.renderer.ElementFrame;
import songscribe.ui.renderer.EndingRenderer;
import songscribe.ui.renderer.HairpinRenderer;
import songscribe.ui.renderer.KeySignatureRenderer;
import songscribe.ui.renderer.LineHighlights;
import songscribe.ui.renderer.LineInvariants;
import songscribe.ui.renderer.LyricConnectorRenderer;
import songscribe.ui.renderer.LyricLineBarIconRenderer;
import songscribe.ui.renderer.LyricTextRenderer;
import songscribe.ui.renderer.RoundStrokes;
import songscribe.ui.renderer.ScoreColors;
import songscribe.ui.renderer.SlideRenderer;
import songscribe.ui.renderer.SongTempoMarkRenderer;
import songscribe.ui.renderer.StaffElementRenderer;
import songscribe.ui.renderer.StaffHeaderRenderer;
import songscribe.ui.renderer.TieRenderer;
import songscribe.ui.renderer.TrillRenderer;
import songscribe.ui.renderer.TupletRenderer;
import songscribe.util.GraphicsState;

/** The paint of one {@link LineComponent}. */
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
        var invariants = buildInvariants();

        // Render in proper order (back to front)
        drawStaffLines(g2, invariants);
        renderLineBeginning(g2, invariants);
        renderElements(g2, invariants);
        renderSlides(g2, invariants);
        renderBeams(g2, invariants);
        renderTies(g2, invariants);
        renderTuplets(g2, invariants);
        renderKeyChanges(g2, invariants);
        renderDynamics(g2, invariants);
        renderEndings(g2, invariants);
        renderAttachments(g2, invariants);
        renderAttribution(g2, invariants);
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
            .build();

        return new LineInvariants(
            highlights,
            lineComponent.getMiddleLine(),
            lineComponent.drawnLayoutResult(),
            score.getLyricFontMetrics(),
            score.getViewScale(),
            editedLyric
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

    private void drawStaffLines(Graphics2D g2, LineInvariants invariants) {
        var staffSelected = invariants.highlights().isStaffLineSelected();
        var layoutResult = invariants.layoutResult();

        try (var _ = GraphicsState.save(g2)) {
            // Red says this line holds more than the staff can show, so the tail of its content is
            // clipped. Selection still wins: it is the transient state the user is
            // acting on, and the red returns the moment the line is deselected.
            if (staffSelected) {
                g2.setColor(ScoreColors.getSelectionColor());
            } else if (layoutResult.overflowsStaffWidth()) {
                g2.setColor(ScoreColors.getOverflowColor());
            } else {
                g2.setColor(ScoreColors.STAFF_LINE_COLOR);
            }

            var lineWidthSs = invariants.getSong().getLineWidthSs().value();
            var middleLine = invariants.middleLine();
            var staffLineThicknessSs = EngravingConstants.STAFF_LINE_THICKNESS_SS;

            for (var staffLineYSs = -Staff.STAFF_HALF_SS;
                 staffLineYSs <= Staff.STAFF_HALF_SS;
                 staffLineYSs += Staff.LINE_SPACING_SS
            ) {
                var centerYSs = middleLine.toComponentYSs(staffLineYSs);
                var staffLine = new Line2D.Double(0, centerYSs, lineWidthSs, centerYSs);
                RoundStrokes.drawRoundedLine(g2, staffLine, staffLineThicknessSs);
            }
        }
    }

    private void renderLineBeginning(Graphics2D g2, LineInvariants invariants) {
        StaffHeaderRenderer.render(invariants, invariants.layoutResult().staffHeader(), g2);
        renderSongTempoMark(g2, invariants);
    }

    private void renderSongTempoMark(Graphics2D g2, LineInvariants invariants) {
        SongTempoMarkRenderer.render(invariants, g2);
    }

    private void renderAttribution(Graphics2D g2, LineInvariants invariants) {
        AttributionRenderer.render(invariants, g2);
    }

    private void renderElements(Graphics2D g2, LineInvariants invariants) {
        var line = invariants.line();

        try (var _ = GraphicsState.save(g2)) {
            for (var i = 0; i < line.elementCount(); i++) {
                var element = line.getElement(i);

                var color = getElementColor(i, invariants);
                g2.setColor(color);

                StaffElementRenderer.render(invariants, new ElementFrame.InLine(i), element, g2);
            }
        }
    }

    private Color getElementColor(int elementIndex, LineInvariants invariants) {
        var color = invariants.highlights().elementHighlight(elementIndex);

        if (color != null) {
            return color;
        }

        var element = lineComponent.getLine().getElement(elementIndex);

        if (lineComponent.getScoreView().editMode().getGraceEntry().isPendingCancel(element)) {
            return ScoreColors.PENDING_CANCEL_COLOR;
        }

        return ScoreColors.ELEMENT_COLOR;
    }

    private void renderSlides(Graphics2D g2, LineInvariants invariants) {
        SlideRenderer.render(invariants, g2);
        renderPendingConnectGlissando(g2, invariants);
    }

    /**
     * The pending connection is render-only state: mutating the grace note's slide during the
     * drag would leak an untracked change into undo's before-state clones.
     */
    private void renderPendingConnectGlissando(Graphics2D g2, LineInvariants invariants) {
        var line = invariants.line();
        var graceEntry = lineComponent.getScoreView().editMode().getGraceEntry();
        var note = graceEntry.pendingConnectNoteOn(line);

        if (note == null) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.getPreviewElementColor());
            SlideRenderer.renderPreviewGlissando(invariants, line.getElementIndex(note), g2);
        }
    }

    private void renderBeams(Graphics2D g2, LineInvariants invariants) {
        BeamGroupRenderer.render(invariants, g2);
    }

    private void renderTies(Graphics2D g2, LineInvariants invariants) {
        TieRenderer.render(invariants, g2);
    }

    private void renderTuplets(Graphics2D g2, LineInvariants invariants) {
        TupletRenderer.render(invariants, g2);
    }

    private void renderKeyChanges(Graphics2D g2, LineInvariants invariants) {
        var cautionaryPlacement = invariants.layoutResult().cautionaryPlacement();

        if (cautionaryPlacement != null) {
            KeySignatureRenderer.renderCautionary(invariants, cautionaryPlacement, g2);
        }
    }

    private void renderDynamics(Graphics2D g2, LineInvariants invariants) {
        HairpinRenderer.render(invariants, g2);
    }

    private void renderEndings(Graphics2D g2, LineInvariants invariants) {
        EndingRenderer.render(invariants, g2);
    }

    private void renderAttachments(Graphics2D g2, LineInvariants invariants) {
        var line = invariants.line();

        for (var i = 0; i < line.elementCount(); i++) {
            renderAttachmentsOf(line.getElement(i), g2, invariants, new ElementFrame.InLine(i));
        }

        TrillRenderer.render(invariants, g2);
        LyricConnectorRenderer.render(invariants, g2);
    }

    private static void renderAttachmentsOf(
        StaffElement element, Graphics2D g2, LineInvariants invariants, ElementFrame.InLine frame) {

        if (element instanceof NoteElement note) {
            ArticulationRenderer.render(invariants, frame, note, g2);
        }

        AttachmentRenderer.render(invariants, frame, g2);
        LyricTextRenderer.render(invariants, frame, g2);
        LyricLineBarIconRenderer.render(invariants, frame, g2);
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
