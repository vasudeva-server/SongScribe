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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.hit.HitTarget;
import songscribe.layout.Footprint;
import songscribe.layout.TieLayout;
import songscribe.util.GraphicsState;

/** Draws a tie, or the half of a broken tie that is on one line. */
public final class TieRenderer {

    private static final TieRenderer INSTANCE = new TieRenderer();

    private static final BasicStroke TIE_OUTLINE_STROKE = new BasicStroke(
        (float) TieLayout.OUTLINE_THICKNESS_SS,
        BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND
    );

    private TieRenderer() {
    }

    public static TieRenderer getInstance() {
        return INSTANCE;
    }

    /** @param g2 scaled to staff spaces */
    public void renderTie(
        Graphics2D g2, TieLayout layout, LineInvariants invariants, @Nullable PreviewShift previewShift
    ) {
        try (var _ = GraphicsState.save(g2)) {
            g2.translate(0, invariants.middleLineYSs());
            g2.setColor(determineTieColor(layout.placement(), invariants));

            var tiePath = drawnPath(layout, previewShift);
            g2.fill(tiePath);

            // Round the tapered ends: LilyPond outlines the bezier sandwich with a round pen of
            // line-thickness, which blunts the otherwise-sharp cusps where the two curves meet.
            g2.setStroke(TIE_OUTLINE_STROKE);
            g2.draw(tiePath);
        }
    }

    private static Shape drawnPath(TieLayout layout, @Nullable PreviewShift previewShift) {
        var lens = layout.lensSs();

        if (previewShift == null) {
            return lens;
        }

        var placement = layout.placement();
        var range = placement.range();

        // An open end is at the edge of the staff and not on a note.
        var startShiftSs = PreviewShift.shiftSsAt(previewShift, placement.holdsAnchor() ? range.begin() : null);
        var endShiftSs = PreviewShift.shiftSsAt(previewShift, placement.holdsEnd() ? range.end() : null);

        var bounds = lens.getBounds2D();
        var stretch = SpanStretch.between(
            new Footprint(bounds.getX(), bounds.getWidth()), new SpanStretch.EndShifts(startShiftSs, endShiftSs));

        return stretch.transform().createTransformedShape(lens);
    }

    /**
     * The color of a note that the tie joins comes before the tie's own, so that a selected range of
     * notes colors the ties inside it.
     */
    private static Color determineTieColor(Line.TiePlacement placement, LineInvariants invariants) {
        var range = placement.range();
        var highlights = invariants.highlights();

        if (placement.holdsAnchor()) {
            var anchorColor = highlights.getElementColor(range.begin());

            if (anchorColor != null) {
                return anchorColor;
            }
        }

        if (placement.holdsEnd()) {
            var endColor = highlights.getElementColor(range.end());

            if (endColor != null) {
                return endColor;
            }
        }

        var tieColor = highlights.colorFor(new HitTarget.Tie(placement.tie()));

        return Objects.requireNonNullElse(tieColor, ScoreColors.ELEMENT_COLOR);
    }
}
