/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.ui.renderer;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

import songscribe.util.GraphicsState;

/** Strokes whose round ends stay within their end points. */
public final class RoundStrokes {

    private RoundStrokes() {}

    /**
     * The rounded ends are contained within the endpoints: the line spans exactly
     * {@code [start, end]}, at any angle. Connected multi-segment paths use {@link #drawPath};
     * butt-capped lines must use neither.
     */
    public static void drawRoundedLine(Graphics2D g2, Line2D line, double thicknessSs) {
        var dxSs = line.getX2() - line.getX1();
        var dySs = line.getY2() - line.getY1();
        var lengthSs = Math.hypot(dxSs, dySs);
        var lineShape = new RoundRectangle2D.Double(
            0, -thicknessSs / 2.0, lengthSs, thicknessSs, thicknessSs, thicknessSs);

        try (var _ = GraphicsState.save(g2)) {
            g2.translate(line.getX1(), line.getY1());
            g2.rotate(Math.atan2(dySs, dxSs));
            g2.fill(lineShape);
        }
    }

    /**
     * The path begins and ends exactly at the first and last points. A gap in the path needs
     * separate calls.
     *
     * @param points at least two points, open path. The first two and the last two should
     *               differ, or that end's round cap bulges half a width past the endpoint.
     */
    public static void drawPath(Graphics2D g2, Point2D[] points, double thicknessSs) {
        var halfWidthSs = thicknessSs / 2.0;
        var lastIndex = points.length - 1;
        var startSs = capInset(new Line2D.Double(points[0], points[1]), halfWidthSs);
        var endSs = capInset(
            new Line2D.Double(points[lastIndex], points[lastIndex - 1]), halfWidthSs);

        var path = new Path2D.Double();
        path.moveTo(startSs.getX(), startSs.getY());

        for (var i = 1; i < lastIndex; i++) {
            path.lineTo(points[i].getX(), points[i].getY());
        }

        path.lineTo(endSs.getX(), endSs.getY());

        try (var _ = GraphicsState.save(g2)) {
            g2.setStroke(new BasicStroke(
                (float) thicknessSs, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(path);
        }
    }

    private static Point2D capInset(Line2D endToNeighbor, double halfWidthSs) {
        var dxSs = endToNeighbor.getX2() - endToNeighbor.getX1();
        var dySs = endToNeighbor.getY2() - endToNeighbor.getY1();
        var lengthSs = Math.hypot(dxSs, dySs);

        if (lengthSs == 0) {
            return endToNeighbor.getP1();
        }

        return new Point2D.Double(
            endToNeighbor.getX1() + dxSs / lengthSs * halfWidthSs,
            endToNeighbor.getY1() + dySs / lengthSs * halfWidthSs);
    }
}
