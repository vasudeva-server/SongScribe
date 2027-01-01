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

import java.awt.geom.Rectangle2D;
import java.util.List;

import songscribe.dom.Direction;
import songscribe.dom.UserOffset;

/**
 * The positioned bounds of a single decoration: {@link #xSs} and {@link #ySs} are the left and the top
 * of its box.
 */
public sealed interface DecorationLayout
    permits DecorationLayout.Cleared, DecorationLayout.Typeset, TupletGeometry.PlacedMark {

    double xSs();

    double ySs();

    double widthSs();

    double heightSs();

    /**
     * The drawn box of the decoration, with nothing added. For a tuplet's
     * {@link TupletGeometry.PlacedMark} it is not the drawn box: it spans the run of the bracket at
     * the height of its left end, so it neither follows the tilt nor reaches the arms.
     */
    default Rectangle2D.Double inkRectSs() {
        return new Rectangle2D.Double(xSs(), ySs(), widthSs(), heightSs());
    }

    /** The top edge of the room that the decoration takes, in pieces. */
    default List<Chord> topEdge() {
        return List.of(Chord.flat(new Footprint(xSs(), widthSs()), ySs()));
    }

    default double lowestYSs() {
        return ySs() + heightSs();
    }

    DecorationLayout shiftedBy(UserOffset offset);

    /**
     * The gap that stacking left between a mark and what the mark stands clear of.
     *
     * @param side the side of the mark on which the gap lies
     */
    record Clearance(Direction side, double depthSs) {}

    /** The layout of a mark that has one gap, on one side, to what it stands clear of. */
    sealed interface Cleared extends DecorationLayout permits Plain, Volta {

        Clearance clearance();

        /** @return a new rectangle, the drawn box together with the gap of {@link #clearance} */
        default Rectangle2D.Double clearedRectSs() {
            var rectSs = inkRectSs();
            var clearance = clearance();
            var depthSs = clearance.depthSs();

            if (clearance.side().isUp()) {
                rectSs.y -= depthSs;
            }

            rectSs.height += depthSs;

            return rectSs;
        }
    }

    /** The box of a mark that has an intrinsic height. */
    record Plain(Footprint footprint, VerticalBand band, Clearance clearance) implements Cleared {

        @Override
        public double xSs() {
            return footprint.xSs();
        }

        @Override
        public double ySs() {
            return band.topSs();
        }

        @Override
        public double widthSs() {
            return footprint.widthSs();
        }

        @Override
        public double heightSs() {
            return band.bottomSs() - band.topSs();
        }

        @Override
        public Plain shiftedBy(UserOffset offset) {
            return new Plain(
                footprint.shiftedBy(offset.xSs().value()), band.shiftedBy(offset.ySs().value()), clearance);
        }

        /** The vertical values stay. */
        public Plain movedTo(Footprint movedFootprint) {
            return new Plain(movedFootprint, band, clearance);
        }
    }

    /**
     * A decoration drawn from typeset content.
     *
     * @param <C> the kind of content laid out
     */
    record Typeset<C extends DecorationContent>(double xSs, double ySs, C content) implements DecorationLayout {

        @Override
        public double widthSs() {
            return content.regions().widthSs();
        }

        @Override
        public double heightSs() {
            return content.regions().heightSs();
        }

        @Override
        public List<Chord> topEdge() {
            return content.regions().all().stream()
                .map(region -> Chord.flat(region.footprintAt(xSs), ySs + region.yOffsetSs()))
                .toList();
        }

        @Override
        public Typeset<C> shiftedBy(UserOffset offset) {
            return new Typeset<>(xSs + offset.xSs().value(), ySs + offset.ySs().value(), content);
        }

        /** The vertical values stay. */
        public Typeset<C> movedTo(double leftXSs) {
            return new Typeset<>(leftXSs, ySs, content);
        }
    }

    /**
     * The layout of an ending. The horizontal bounds are the outer edges of the brackets' ink.
     *
     * @param brackets the ending's two brackets, in the line's layout space
     */
    record Volta(double ySs, Clearance clearance, BracketRange.Pair brackets) implements Cleared {

        @Override
        public double xSs() {
            return brackets.inkFootprint().xSs();
        }

        @Override
        public double widthSs() {
            return brackets.inkFootprint().widthSs();
        }

        @Override
        public double heightSs() {
            return brackets.collisionRegions().heightSs();
        }

        @Override
        public Volta shiftedBy(UserOffset offset) {
            return new Volta(ySs + offset.ySs().value(), clearance, brackets.shiftedBy(offset.xSs().value()));
        }

        /** @return the Y of the path of the brackets' arms */
        public double armPathYSs() {
            return ySs + EndingBracketGeometry.HALF_STROKE_SS;
        }

        /** The vertical values stay. */
        public Volta movedTo(BracketRange.Pair movedBrackets) {
            return new Volta(ySs, clearance, movedBrackets);
        }
    }
}
