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

import songscribe.dom.Beam;
import songscribe.dom.DocPx;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.engraving.EngravingConstants;
import songscribe.error.RuntimeError;
import songscribe.hit.HitTarget;
import songscribe.ui.edit.GraceModeManager;
import songscribe.ui.renderer.ArticulationRenderer;
import songscribe.ui.renderer.AttachmentRenderer;
import songscribe.ui.renderer.AttributionRenderer;
import songscribe.ui.renderer.BeamGroupRenderer;
import songscribe.ui.renderer.ElementFrame;
import songscribe.ui.renderer.ElementPass;
import songscribe.ui.renderer.EndingRenderer;
import songscribe.ui.renderer.HairpinRenderer;
import songscribe.ui.renderer.KeySignatureRenderer;
import songscribe.ui.renderer.LineHighlights;
import songscribe.ui.renderer.LineInvariants;
import songscribe.ui.renderer.LyricConnectorRenderer;
import songscribe.ui.renderer.LyricTextRenderer;
import songscribe.ui.renderer.PreviewShift;
import songscribe.ui.renderer.ScoreColors;
import songscribe.ui.renderer.SlideRenderer;
import songscribe.ui.renderer.SongTempoMarkRenderer;
import songscribe.ui.renderer.StaffElementRenderer;
import songscribe.ui.renderer.StaffHeaderRenderer;
import songscribe.ui.renderer.TieRenderer;
import songscribe.ui.renderer.TrillRenderer;
import songscribe.ui.renderer.TupletRenderer;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

/**
 * Handles all rendering for a single staff line.
 * <p>
 * Reads state from the owning LineComponent but does not mutate it.
 */
class LineRenderer {

    private static final DocPx SELECTION_RECT_STROKE_WIDTH = new DocPx(2.0);

    private static final DocPx SELECTION_RECT_ARC = new DocPx(2.0);

    /** So a zero-width band still renders. */
    private static final double MIN_BAND_WIDTH_VIEW_PX = 1.0;

    private final LineComponent lc;

    LineRenderer(LineComponent lineComponent) {
        lc = lineComponent;
    }

    void render(Graphics2D g2) {
        var invariants = buildInvariants();

        var previewShift = lc.previewShift(invariants.layoutResult());

        // Render in proper order (back to front)
        drawStaffLines(g2, invariants);
        renderLineBeginning(g2, invariants);
        renderElements(g2, invariants, previewShift);
        renderSlides(g2, invariants, previewShift);
        renderBeams(g2, invariants, previewShift);
        renderTies(g2, invariants, previewShift);
        renderTuplets(g2, invariants, previewShift);
        renderKeyChanges(g2, invariants);
        renderDynamics(g2, invariants, previewShift);
        renderEndings(g2, invariants, previewShift);
        renderAttachments(g2, invariants, previewShift);
        renderAttribution(g2, invariants);
    }

    LineInvariants buildInvariants() {
        var line = lc.getLine();
        var lineIndex = lc.getLineIndex();

        var layoutResult = lc.getLayoutResult();

        if (layoutResult == null) {
            throw RuntimeError.exit("LineRenderer.render called before layout was performed");
        }

        var score = lc.getScoreView();
        var activeEditor = score.getActiveLyricEditor();
        var editedLyric = activeEditor == null
            ? null
            : new HitTarget.Lyric(activeEditor.getActiveElement(), activeEditor.getActiveScript());

        var highlights = LineHighlights.builder(line, lineIndex, score.getLintReport(), score)
            .setReplacementTarget(PreviewElementManager.getHoveredElementLocation())
            .setPlaying(lc.getPlaying())
            .build();

        return new LineInvariants(
            highlights,
            lc.getMiddleLineYSs(),
            layoutResult,
            score.getLyricFontMetrics(),
            score.getViewScale(),
            editedLyric
        );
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
            var middleLineYSs = invariants.middleLineYSs();
            var staffLineThicknessSs = EngravingConstants.STAFF_LINE_THICKNESS_SS;

            // Staff has 5 lines, middle line (B) is at index 2.
            // Lines are at: middleLineYSs - 2, middleLineYSs - 1, middleLineYSs,
            //               middleLineYSs + 1, middleLineYSs + 2
            for (var i = -2; i <= 2; i++) {
                var centerYSs = middleLineYSs + i;
                var staffLine = new Line2D.Double(0, centerYSs, lineWidthSs, centerYSs);
                GraphicUtils.drawRoundedLine(g2, staffLine, staffLineThicknessSs);
            }
        }
    }

    private void renderLineBeginning(Graphics2D g2, LineInvariants invariants) {
        StaffHeaderRenderer.getInstance().render(invariants, invariants.layoutResult().staffHeader(), g2);
        renderSongTempoMark(g2, invariants);
    }

    private void renderSongTempoMark(Graphics2D g2, LineInvariants invariants) {
        SongTempoMarkRenderer.getInstance().render(invariants, g2);
    }

    private void renderAttribution(Graphics2D g2, LineInvariants invariants) {
        AttributionRenderer.getInstance().render(invariants, g2);
    }

    private void renderElements(
        Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift) {

        var noteRenderer = StaffElementRenderer.getInstance();
        var line = invariants.line();
        var pass = new ElementPass(invariants, previewShift);

        try (var _ = GraphicsState.save(g2)) {
            for (var i = 0; i < line.elementCount(); i++) {
                var element = line.getElement(i);

                var color = getElementColor(i, invariants);
                g2.setColor(color);

                var frame = new ElementFrame.InLine(i);
                renderShifted(
                    g2,
                    PreviewShift.shiftSsAt(previewShift, i),
                    () -> noteRenderer.render(pass, frame, element, g2));
            }
        }
    }

    private Color getElementColor(int elementIndex, LineInvariants invariants) {
        var color = invariants.highlights().getElementColor(elementIndex);

        if (color != null) {
            return color;
        }

        if (lc.isPendingCancelElement(lc.getLine().getElement(elementIndex))) {
            return ScoreColors.PENDING_CANCEL_COLOR;
        }

        return ScoreColors.ELEMENT_COLOR;
    }

    private void renderSlides(Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift) {
        SlideRenderer.getInstance().renderSlidesFromLine(g2, invariants, previewShift);
        renderPendingConnectGlissando(g2, invariants);
    }

    /**
     * The pending connection is render-only state: mutating the grace note's slide during the
     * drag would leak an untracked change into undo's before-state clones.
     */
    private void renderPendingConnectGlissando(Graphics2D g2, LineInvariants invariants) {
        if (!GraceModeManager.hasPendingConnect()) {
            return;
        }

        var line = invariants.line();

        for (var i = 0; i < line.effectiveElementCount(); i++) {
            if (!lc.isPendingConnectElement(line.getElement(i))) {
                continue;
            }

            try (var _ = GraphicsState.save(g2)) {
                g2.setColor(ScoreColors.getPreviewElementColor());
                SlideRenderer.getInstance().renderPreviewGlissando(g2, i, invariants);
            }

            return;
        }
    }

    private void renderBeams(Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift) {
        var beamRenderer = BeamGroupRenderer.getInstance();

        for (var beam : invariants.line().spanRegistry().findSpans(Beam.class)) {
            beamRenderer.renderBeams(g2, invariants, beam, previewShift);
        }
    }

    private void renderTies(Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift) {
        var tieRenderer = TieRenderer.getInstance();

        for (var tieLayout : invariants.layoutResult().tieLayouts()) {
            tieRenderer.renderTie(g2, tieLayout, invariants, previewShift);
        }
    }

    private static void renderShifted(Graphics2D g2, double shiftSs, Runnable render) {
        if (shiftSs == 0) {
            render.run();
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            g2.translate(shiftSs, 0);
            render.run();
        }
    }

    private void renderTuplets(Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift) {
        TupletRenderer.getInstance().renderTupletsFromLine(g2, invariants, previewShift);
    }

    private void renderKeyChanges(Graphics2D g2, LineInvariants invariants) {
        var cautionaryPlacement = invariants.layoutResult().cautionaryPlacement();

        if (cautionaryPlacement != null) {
            KeySignatureRenderer.getInstance().renderCautionary(g2, cautionaryPlacement, invariants);
        }
    }

    private void renderDynamics(Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift) {
        HairpinRenderer.getInstance().renderHairpinsFromLine(g2, invariants, previewShift);
    }

    private void renderEndings(Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift) {
        EndingRenderer.getInstance().renderEndings(g2, invariants, previewShift);
    }

    private void renderAttachments(
        Graphics2D g2, LineInvariants invariants, @Nullable PreviewShift previewShift) {

        var line = invariants.line();

        for (var i = 0; i < line.elementCount(); i++) {
            var frame = new ElementFrame.InLine(i);
            var element = line.getElement(i);

            renderShifted(
                g2,
                PreviewShift.shiftSsAt(previewShift, i),
                () -> renderAttachmentsOf(element, g2, invariants, frame));
        }

        // Tier 2: Trills (rendered separately as they may span multiple notes)
        TrillRenderer.getInstance().renderTrillsFromLine(g2, invariants, previewShift);

        // Tier 5: Lyric span connectors (hyphens, extenders) — line-level
        LyricConnectorRenderer.getInstance().render(g2, invariants, previewShift);
    }

    private static void renderAttachmentsOf(
        StaffElement element, Graphics2D g2, LineInvariants invariants, ElementFrame.InLine frame) {

        // Tier 1: Articulations (near-note)
        if (element instanceof NoteElement note && !note.getArticulations().isEmpty()) {
            ArticulationRenderer.getInstance().render(invariants, frame, note, g2);
        }

        AttachmentRenderer.getInstance().render(invariants, frame, element, g2);

        // Tier 5: Lyric syllable text, or a missing-lyric mark (below staff)
        LyricTextRenderer.getInstance().render(invariants, frame, element, g2);
    }

    void renderSelectionBand(Graphics2D g2) {
        var band = lc.getSelectionBand();

        if (band == null) {
            return;
        }

        // This rectangle is a pixel-space overlay drawn outside the Ss transform (see
        // LineComponent.render), so the border must be scaled by the zoom factor explicitly
        // rather than relying on the transform to do it, unlike Ss-space engraved lines.
        var viewScale = lc.getViewScale();
        var arcViewPx = viewScale.toViewPx(SELECTION_RECT_ARC).value();
        var strokeWidthViewPx = viewScale.toViewPx(SELECTION_RECT_STROKE_WIDTH).value();
        var halfStrokeWidthViewPx = strokeWidthViewPx / 2;

        // The stroke is centered on the rectangle's path, so it extends halfStrokeWidthViewPx
        // beyond each edge. Swing clips painting at the line's own bounds, so a drag that
        // reaches the left or right of the line would otherwise have its
        // border cut off there. Keep the drawn path inset horizontally by that half-width so
        // the full stroke always lands inside the line.
        var minXViewPx = halfStrokeWidthViewPx;
        var maxXViewPx = lc.getWidth() - 1 - halfStrokeWidthViewPx;

        // Sub-pixel on purpose: the shape drawn is a RoundRectangle2D.Double, and rounding the
        // edges would make the band's two axes disagree about where they sit.
        var leftViewPx = Math.max(viewScale.toViewPx(band.leftSs()).value(), minXViewPx);
        var rightViewPx = Math.min(viewScale.toViewPx(band.rightSs()).value(), maxXViewPx);
        var widthViewPx = Math.max(MIN_BAND_WIDTH_VIEW_PX, rightViewPx - leftViewPx);

        // The band's vertical extent is the staff's own, not the drag's: it straddles the top
        // and bottom staff lines however the mouse moves. Unlike the horizontal edges, those
        // are well inside the component, so no inset is needed to keep the stroke from clipping.
        var topViewPx = viewScale.toViewPx(lc.getStaffTopYSs()).value();
        var bottomViewPx = viewScale.toViewPx(lc.getStaffBottomYSs()).value();

        var roundRect = new RoundRectangle2D.Double(
                leftViewPx, topViewPx, widthViewPx, bottomViewPx - topViewPx, arcViewPx, arcViewPx);

        try (var _ = GraphicsState.save(g2)) {
            g2.setStroke(new BasicStroke((float) strokeWidthViewPx));
            g2.setColor(ScoreColors.getSelectionColor());
            g2.draw(roundRect);
        }
    }
}
