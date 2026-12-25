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

import java.awt.geom.AffineTransform;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.layout.BeamEnds;
import songscribe.layout.Footprint;
import songscribe.layout.LayoutResult;

/**
 * The horizontal map of a mark whose two ends move by different distances: it takes the extent that the
 * layout gave the mark to the extent that the mark is drawn over, and keeps straight lines straight.
 */
record SpanStretch(Footprint laidOut, Footprint drawn) {

    /** How far each end of a mark is drawn from where the layout put it. */
    record EndShifts(double startSs, double endSs) {
    }

    static SpanStretch between(Footprint laidOut, EndShifts shifts) {
        var drawn = Footprint.spanning(laidOut.xSs() + shifts.startSs(), laidOut.rightXSs() + shifts.endSs());

        return new SpanStretch(laidOut, drawn);
    }

    /**
     * The stretch of a beam, whose ends are the outer edges of its outer stems.
     *
     * @param direction the direction that the beam's stems are drawn in
     */
    static SpanStretch ofBeam(
        Beam beam, Direction direction, LineInvariants invariants, @Nullable PreviewShift previewShift
    ) {
        var members = beam.members();
        var first = members.getFirst().note();
        var last = members.getLast().note();
        var line = invariants.line();

        return between(
            new BeamEnds(first, last).inkFootprint(direction, invariants.layoutResult()),
            new EndShifts(
                PreviewShift.shiftSsAt(previewShift, line.getElementIndex(first)),
                PreviewShift.shiftSsAt(previewShift, line.getElementIndex(last))));
    }

    /**
     * @param line a beam line of the layout, whose two ends this stretch takes to where they are drawn
     * @return the Y of the drawn beam line at {@code drawnXSs}
     */
    double beamYSs(LayoutResult.BeamLine line, double drawnXSs) {
        return line.yAtSs(laidOutXSs(drawnXSs));
    }

    /** @return the X in the layout of what is drawn at {@code drawnXSs} */
    double laidOutXSs(double drawnXSs) {
        return map(drawnXSs, drawn, laidOut);
    }

    /** The map from a shape in the layout to the shape that is drawn. */
    AffineTransform transform() {
        var transform = AffineTransform.getTranslateInstance(drawn.xSs(), 0);
        transform.scale(scale(laidOut, drawn), 1);
        transform.translate(-laidOut.xSs(), 0);

        return transform;
    }

    private static double map(double xSs, Footprint from, Footprint to) {
        return to.xSs() + (xSs - from.xSs()) * scale(from, to);
    }

    private static double scale(Footprint from, Footprint to) {
        return from.widthSs() == 0 ? 1 : to.widthSs() / from.widthSs();
    }
}
