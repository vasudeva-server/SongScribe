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
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Hairpin;
import songscribe.engraving.EngravingConstants;
import songscribe.hit.HitTarget;
import songscribe.layout.LayoutResult;
import songscribe.shape.HairpinShape;
import songscribe.util.GraphicsState;

/** Draws the hairpins of a staff line. */
public final class HairpinRenderer {

    /** The hairpin stroke width as a multiple of the LilyPond base thickness. */
    private static final double HAIRPIN_MULTIPLIER = 1.0;

    private static final double HAIRPIN_SS = EngravingConstants.LILYPOND_BASE_THICKNESS_SS * HAIRPIN_MULTIPLIER;

    private static final HairpinRenderer INSTANCE = new HairpinRenderer();

    private HairpinRenderer() {
    }

    public static HairpinRenderer getInstance() {
        return INSTANCE;
    }

    private static Line2D.Double[] computeHairpinLines(
        LayoutResult.DecorationLayout layout,
        Hairpin hairpin,
        LineInvariants invariants,
        @Nullable PreviewShift previewShift
    ) {
        var startShiftSs = PreviewShift.shiftSsAt(previewShift, hairpin.requireAnchorElementIndex());
        var endShiftSs = PreviewShift.shiftSsAt(previewShift, hairpin.requireEndElementIndex());
        var boundsSs = new Rectangle2D.Double(
            layout.xSs() + startShiftSs,
            invariants.layoutYToComponentYSs(layout.ySs()),
            layout.widthSs() + endShiftSs - startShiftSs,
            layout.heightSs());

        return HairpinShape.lines(boundsSs, hairpin.getKind().closedTip());
    }

    private void renderSingleHairpin(
        Hairpin hairpin,
        LayoutResult.DecorationLayout layout,
        Graphics2D g2,
        LineInvariants invariants,
        @Nullable PreviewShift previewShift
    ) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(invariants.highlights().decorationColor(new HitTarget.Hairpin(hairpin)));
            // CAP_ROUND is intentional: its cap extends past the endpoint, so both lines
            // overlap at the narrow tip and fill it solidly. GraphicUtils.drawRoundedLine
            // keeps ends within endpoints, which leaves the tip visually unclosed.
            g2.setStroke(new BasicStroke(
                (float) HAIRPIN_SS,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
            ));

            for (var line : computeHairpinLines(layout, hairpin, invariants, previewShift)) {
                g2.draw(line);
            }
        }
    }

    public void renderHairpinsFromLine(
        Graphics2D g2,
        LineInvariants invariants,
        @Nullable PreviewShift previewShift
    ) {
        var decorationLayouts = invariants.layoutResult().decorationLayouts();

        for (var entry : decorationLayouts.getDecorationLayoutsByType(Hairpin.class)) {
            renderSingleHairpin(entry.getKey(), entry.getValue(), g2, invariants, previewShift);
        }
    }

}
