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

package songscribe.layout;

import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

import songscribe.engraving.LedgerLine;

/**
 * One ledger line of a note as drawn: a level stroke of thickness {@link LedgerLine#THICKNESS_SS} with
 * round ends, which lie inside {@code leftSs} and {@code rightSs}.
 *
 * @param ySs of the middle of the stroke
 */
public record DrawnLedgerLine(double leftSs, double rightSs, double ySs) {

    /** @return the line from {@code leftSs} to {@code rightSs}, the round ends included */
    public Line2D.Double centerLineSs() {
        return new Line2D.Double(leftSs, ySs, rightSs, ySs);
    }

    /**
     * This line must be measured from the origin of its note.
     *
     * @return the line measured from the origin that {@code noteOriginSs} is measured from
     */
    DrawnLedgerLine placedAt(Point2D.Double noteOriginSs) {
        return new DrawnLedgerLine(leftSs + noteOriginSs.x, rightSs + noteOriginSs.x, ySs + noteOriginSs.y);
    }

    /** @return every point no farther than {@code distanceSs} from the drawn line */
    RoundRectangle2D.Double zoneWithinSs(double distanceSs) {
        var heightSs = LedgerLine.THICKNESS_SS + 2 * distanceSs;

        return new RoundRectangle2D.Double(
            leftSs - distanceSs,
            ySs - heightSs / 2,
            rightSs - leftSs + 2 * distanceSs,
            heightSs,
            heightSs,
            heightSs);
    }
}
