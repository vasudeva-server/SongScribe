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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.util.List;

import songscribe.dom.Beam;
import songscribe.dom.BeamLevel;
import songscribe.engraving.BeamMetrics;
import songscribe.hit.HitTarget;
import songscribe.layout.BeamEnds;
import songscribe.layout.Footprint;
import songscribe.layout.LayoutResult;
import songscribe.util.ClipScope;
import songscribe.util.GraphicsState;

/** Draws the beams of a staff line. */
public final class BeamGroupRenderer {

    private static final double CLIP_SLOP_SS = 0.25;

    /** The fewest unhighlighted notes that keep a beam in place once its highlighted notes go. */
    private static final int MIN_REMAINING_BEAMED_NOTES = 2;

    private static final int BEAM_SHAPE_CORNERS = 4;

    // The round pen that rounds a drawn beam's corners (see beamShape).  Immutable
    // and built from constants, so it is shared rather than rebuilt per repaint.
    private static final BasicStroke BLOT_STROKE = new BasicStroke(
        (float) BeamMetrics.BEAM_BLOT_DIAMETER_SS,
        BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND
    );

    private BeamGroupRenderer() {
    }

    /** @param g2 scaled to staff spaces */
    public static void render(LineInvariants invariants, Graphics2D g2) {
        for (var beam : invariants.line().spanRegistry().findSpans(Beam.class)) {
            renderBeam(invariants, beam, g2);
        }
    }

    private static void renderBeam(LineInvariants invariants, Beam beam, Graphics2D g2) {
        var layoutResult = invariants.layoutResult();
        var members = beam.members();

        try (var _ = GraphicsState.save(g2)) {
            // The beam layout is in layout space.
            g2.translate(0, invariants.middleLineYSs());

            var group = new BeamDrawing(
                g2,
                layoutResult,
                members,
                layoutResult.requireBeamLayout(beam),
                beamColor(invariants, beam));

            group.drawRun(new Beam.MemberRun(0, members.size() - 1), BeamLevel.EIGHTH);
        }
    }

    /**
     * A beam is highlighted when removing the highlighted notes would leave fewer than
     * {@value #MIN_REMAINING_BEAMED_NOTES} beamable notes.
     */
    private static Color beamColor(LineInvariants invariants, Beam beam) {
        var highlights = invariants.highlights();
        var ownColor = highlights.highlightFor(new HitTarget.Beam(beam));

        if (ownColor != null) {
            return ownColor;
        }

        var line = invariants.line();
        var anySelected = false;
        var anyHovered = false;
        var remainingBeamableNotes = 0;

        for (var i = beam.requireAnchorElementIndex(); i <= beam.requireEndElementIndex(); i++) {
            if (highlights.isElementSelected(i)) {
                anySelected = true;
            } else if (highlights.isElementHovered(i)) {
                anyHovered = true;
            } else if (line.getElement(i).getType().isBeamable()) {
                remainingBeamableNotes++;
            }
        }

        if (remainingBeamableNotes >= MIN_REMAINING_BEAMED_NOTES) {
            return ScoreColors.ELEMENT_COLOR;
        }

        if (anySelected) {
            return LineHighlights.colorOf(ColorPriority.SELECTED);
        }

        if (anyHovered) {
            return LineHighlights.colorOf(ColorPriority.HOVERED);
        }

        return ScoreColors.ELEMENT_COLOR;
    }

    /**
     * What every part of one beam group is painted with.
     *
     * @param members the beam's {@link Beam#members}, which every {@link Beam.MemberRun} here indexes
     */
    private record BeamDrawing(
        Graphics2D g2,
        LayoutResult layoutResult,
        List<Beam.Member> members,
        LayoutResult.BeamLayout beamLayout,
        Color color
    ) {

        void drawRun(Beam.MemberRun run, BeamLevel level) {
            if (run.isSingle()) {
                drawStub(members.get(run.first()), level);
            } else {
                var ends = new BeamEnds(members.get(run.first()).note(), members.get(run.last()).note());
                paintBeam(beamShape(inkFootprint(ends), level));
            }

            var innerLevel = level.next();

            if (innerLevel == null) {
                return;
            }

            var position = run.first();

            while (position <= run.last()) {
                var innerRun = members.get(position).runAt(innerLevel);

                if (innerRun == null) {
                    position++;
                } else {
                    drawRun(innerRun, innerLevel);
                    position = innerRun.last() + 1;
                }
            }
        }

        private void drawStub(Beam.Member member, BeamLevel level) {
            switch (member.stub()) {
                case LEFT -> {
                    var footprint = inkFootprint(new BeamEnds(members.getFirst().note(), member.note()));
                    paintStub(beamShape(footprint, level), footprint.rightXSs() - BeamMetrics.BEAM_STUB_SS);
                }
                case RIGHT -> {
                    var footprint = inkFootprint(new BeamEnds(member.note(), members.getLast().note()));
                    paintStub(beamShape(footprint, level), footprint.xSs() - CLIP_SLOP_SS);
                }
                case NONE -> throw new IllegalStateException("a member alone in a run always has a stub");
            }
        }

        private Footprint inkFootprint(BeamEnds ends) {
            return ends.inkFootprint(beamLayout.direction(), layoutResult);
        }

        private Shape beamShape(Footprint footprint, BeamLevel level) {
            var depthSs = beamLayout.depthSs();

            var firstXSs = footprint.xSs();
            var firstOuterYSs = beamLayout.outerEdgeYSs(level, firstXSs);
            var firstInnerYSs = firstOuterYSs + depthSs;

            var lastXSs = footprint.rightXSs();
            var lastOuterYSs = beamLayout.outerEdgeYSs(level, lastXSs);
            var lastInnerYSs = lastOuterYSs + depthSs;

            // LilyPond's Lookup::beam pulls every corner half a blot diameter toward
            // the beam's interior, then strokes the result with a round pen of one
            // full blot diameter. Fill plus stroke restores the original extent, so
            // the beam measures BEAM_THICKNESS_SS and only its corners round off.
            // Insetting without stroking would draw a beam one blot too thin.
            var blotRadiusSs = BeamMetrics.BEAM_BLOT_DIAMETER_SS / 2.0;
            var towardInnerSs = Math.copySign(blotRadiusSs, depthSs);

            var beamShape = new Path2D.Double(Path2D.WIND_NON_ZERO, BEAM_SHAPE_CORNERS);
            beamShape.moveTo(firstXSs + blotRadiusSs, firstOuterYSs + towardInnerSs);
            beamShape.lineTo(lastXSs - blotRadiusSs, lastOuterYSs + towardInnerSs);
            beamShape.lineTo(lastXSs - blotRadiusSs, lastInnerYSs - towardInnerSs);
            beamShape.lineTo(firstXSs + blotRadiusSs, firstInnerYSs - towardInnerSs);
            beamShape.closePath();

            return beamShape;
        }

        private void paintStub(Shape beamShape, double clipLeftXSs) {
            var clipSs = beamShape.getBounds2D();
            clipSs.setRect(
                clipLeftXSs,
                clipSs.getMinY() - CLIP_SLOP_SS,
                BeamMetrics.BEAM_STUB_SS + CLIP_SLOP_SS,
                clipSs.getHeight() + CLIP_SLOP_SS * 2);

            try (var _ = ClipScope.narrow(g2, clipSs)) {
                paintBeam(beamShape);
            }
        }

        private void paintBeam(Shape beamShape) {
            try (var _ = GraphicsState.save(g2)) {
                g2.setColor(color);
                g2.setStroke(BLOT_STROKE);
                g2.fill(beamShape);
                g2.draw(beamShape);
            }
        }
    }
}
