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

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleBinaryOperator;

import songscribe.dom.Direction;

/**
 * Exact-interval y-extent skyline for above/below-staff collision detection. Each reservation is
 * kept as an exact {@code [xStart, xEnd]} <em>building</em> rather than rasterized into steps, so
 * horizontal gaps can never be aliased away. All values are in staff-space units with Y-down
 * orientation (smaller Y = higher on the page).
 */
public class StaffExtents {

    /**
     * An element's inner edge — the boundary nearest the staff — as a piecewise-linear offset from
     * its own inner bounding edge, with x measured from the element's left edge. Offsets are
     * {@code >= 0} and grow outward, away from the staff. Parts of the element's width can have no
     * edge.
     */
    public static final class InnerProfile {

        private final List<Segment> segments;

        /**
         * @param segments at least one, left to right: {@link #clearance} stops at the first one
         *                 that starts beyond a reservation
         */
        InnerProfile(List<Segment> segments) {
            this.segments = List.copyOf(segments);
        }

        public static InnerProfile flat(double widthSs) {
            return new InnerProfile(List.of(Segment.flat(widthSs)));
        }

        List<Segment> segments() {
            return segments;
        }
    }

    /**
     * An element's outer edge — the boundary facing away from the staff — as a piecewise-linear
     * offset from its own outer bounding edge, with x measured from the element's left edge.
     * Offsets are {@code >= 0} and grow inward, toward the staff. Parts of the element's width can
     * have no edge.
     */
    public static final class OuterProfile {

        private final List<Segment> segments;

        /** @param segments at least one, left to right */
        OuterProfile(List<Segment> segments) {
            this.segments = List.copyOf(segments);
        }

        public static OuterProfile flat(double widthSs) {
            return new OuterProfile(List.of(Segment.flat(widthSs)));
        }

        /**
         * The edge as runs on the line, not clamped to it.
         *
         * @param originXSs the line position of the profile's left edge
         * @param direction the side of the staff the element is on
         * @param edgeYSs   the line position of the element's edge that the offsets are from
         */
        List<Chord> chordsAt(double originXSs, Direction direction, double edgeYSs) {
            var towardStaff = -direction.ySign();

            return segments.stream()
                .map(segment -> new Chord(
                    originXSs + segment.xStartSs(),
                    originXSs + segment.xEndSs(),
                    edgeYSs + towardStaff * segment.yOffsetStartSs(),
                    edgeYSs + towardStaff * segment.yOffsetEndSs()))
                .toList();
        }
    }

    record Segment(double xStartSs, double xEndSs, double yOffsetStartSs, double yOffsetEndSs) {

        static Segment flat(double widthSs) {
            return new Segment(0.0, widthSs, 0.0, 0.0);
        }

        boolean isFlat() {
            return run().isFlat();
        }

        double offsetSs(double localXSs) {
            return run().valueAt(localXSs);
        }

        private LinearRun run() {
            return new LinearRun(xStartSs, xEndSs, yOffsetStartSs, yOffsetEndSs);
        }
    }

    /**
     * An inner edge at its place on the line.
     *
     * @param xSs the line position of the profile's left edge
     */
    public record PlacedProfile(double xSs, InnerProfile profile) {}

    private static final SupportPadding NO_PADDING = new SupportPadding(0.0, 0.0);

    private final List<Chord> aboveBuildings = new ArrayList<>();
    private final List<Chord> belowBuildings = new ArrayList<>();
    private final Footprint lineFootprint;

    /** @param lineFootprint every X outside it is moved onto its nearer edge */
    public StaffExtents(Footprint lineFootprint) {
        this.lineFootprint = lineFootprint;
    }

    public void ySet(Direction direction, Footprint footprint, double ySs) {
        addBuilding(direction, new Chord(
            clampToLine(footprint.xSs()), clampToLine(footprint.rightXSs()), ySs, ySs));
    }

    public void ySetSloped(Direction direction, Chord chord) {
        var startXSs = clampToLine(chord.xStartSs());
        var endXSs = clampToLine(chord.xEndSs());

        addBuilding(direction,
            new Chord(startXSs, endXSs, chord.valueAt(startXSs), chord.valueAt(endXSs)));
    }

    /**
     * A non-rectangular element reserves its outline rather than its box. The profile's offsets
     * grow <em>inward</em>, so every chord lies at or inside the flat {@link #ySet} rectangle:
     * reserving a profile can only give space back, never take more.
     */
    public void ySetProfile(Direction direction, double xSs, OuterProfile profile, double edgeYSs) {
        for (var chord : profile.chordsAt(xSs, direction, edgeYSs)) {
            ySetSloped(direction, chord);
        }
    }

    private void addBuilding(Direction direction, Chord building) {
        if (direction.isUp()) {
            aboveBuildings.add(building);
        }
        else {
            belowBuildings.add(building);
        }
    }

    /**
     * @return the more outward of {@code limitYSs} and every reservation that overlaps
     *     {@code footprint}
     */
    public double yGet(Direction direction, Footprint footprint, double limitYSs) {
        var flat = new PlacedProfile(footprint.xSs(), InnerProfile.flat(footprint.widthSs()));

        return clearance(direction, flat, NO_PADDING, limitYSs);
    }

    /**
     * LilyPond's {@code Side_position_interface::aligned_side} distance query, evaluated exactly.
     * <p>
     * <strong>The horizon padding widens the buildings, never the profile.</strong> Widening the
     * profile instead would let an element whose inner edge slopes away from a support it fully
     * covers slip closer than its bounding box would seat it. Unlike LilyPond, the widened
     * building keeps its endpoint height rather than tapering back.
     *
     * @return the more outward of {@code limitYSs} and the padded demand of every reservation
     *     under the horizon-padded profile
     */
    public double clearance(
        Direction direction, PlacedProfile element, SupportPadding padding, double limitYSs) {

        var buildings = buildingsOn(direction);
        var outermost = outermost(direction);
        var horizonPaddingSs = padding.horizonPaddingSs();
        var outwardPaddingSs = direction.ySign() * padding.paddingSs();
        var xSs = element.xSs();
        var segments = element.profile().segments();
        var profileStartSs = clampToLine(xSs + segments.getFirst().xStartSs());
        var profileEndSs = clampToLine(xSs + segments.getLast().xEndSs());
        var extremeYSs = limitYSs;

        for (var building : buildings) {
            var paddedStartSs = clampToLine(building.xStartSs() - horizonPaddingSs);
            var paddedEndSs = clampToLine(building.xEndSs() + horizonPaddingSs);

            // Reject a distant building against the profile's whole span before walking its
            // segments. A line holds hundreds of reservations and a script's footprint covers a
            // handful; without this, a profile's segment count would multiply the entire line.
            if (paddedStartSs > profileEndSs || profileStartSs > paddedEndSs) {
                continue;
            }

            for (var segment : segments) {
                var segmentStartSs = clampToLine(xSs + segment.xStartSs());

                // Segments run left to right, so once one starts beyond the building, so do the rest.
                if (segmentStartSs > paddedEndSs) {
                    break;
                }

                var segmentEndSs = clampToLine(xSs + segment.xEndSs());

                if (segmentEndSs < paddedStartSs) {
                    continue;
                }

                var contact = new Contact(building, segment, xSs,
                    Math.max(paddedStartSs, segmentStartSs), Math.min(paddedEndSs, segmentEndSs));

                extremeYSs = outermost.applyAsDouble(
                    extremeYSs, contact.extremeYSs(direction) + outwardPaddingSs);
            }
        }

        return extremeYSs;
    }

    private record Contact(
        Chord building, Segment segment, double profileOriginXSs,
        double overlapStartSs, double overlapEndSs) {

        double extremeYSs(Direction direction) {
            if (building.isFlat() && segment.isFlat()) {
                return building.yStartSs() - direction.ySign() * segment.yOffsetStartSs();
            }

            var outermost = outermost(direction);
            var extremeYSs = demandAt(direction, overlapStartSs);
            extremeYSs = outermost.applyAsDouble(extremeYSs, demandAt(direction, overlapEndSs));

            // A flat building holds one height across the whole overlap, so the sum is linear
            // there and the two ends already bound it. Only a sloped building — a tie chord — kinks
            // the sum where its own ends interrupt the flat extension the horizon padding added.
            if (building.isFlat()) {
                return extremeYSs;
            }

            var buildingStartSs = building.xStartSs();

            if (buildingStartSs > overlapStartSs && buildingStartSs < overlapEndSs) {
                extremeYSs =
                    outermost.applyAsDouble(extremeYSs, demandAt(direction, buildingStartSs));
            }

            var buildingEndSs = building.xEndSs();

            if (buildingEndSs > overlapStartSs && buildingEndSs < overlapEndSs) {
                extremeYSs =
                    outermost.applyAsDouble(extremeYSs, demandAt(direction, buildingEndSs));
            }

            return extremeYSs;
        }

        private double demandAt(Direction direction, double xSs) {
            var offsetSs = segment.offsetSs(xSs - profileOriginXSs);
            return building.valueAt(xSs) - direction.ySign() * offsetSs;
        }
    }

    private List<Chord> buildingsOn(Direction direction) {
        return direction.isUp() ? aboveBuildings : belowBuildings;
    }

    private static DoubleBinaryOperator outermost(Direction direction) {
        return direction.isUp() ? Math::min : Math::max;
    }

    /** @param source holds reservations made on the same line footprint */
    public void add(StaffExtents source) {
        aboveBuildings.addAll(source.aboveBuildings);
        belowBuildings.addAll(source.belowBuildings);
    }

    /**
     * @return a new skyline of these reservations, less one occurrence of each reservation of
     *     {@code added}; one that these extents do not hold is ignored
     * @invariant where a removed reservation lay over another one, the result answers for the other one
     *     as if the removed one had never been made
     */
    public StaffExtents without(StaffExtents added) {
        var remaining = new StaffExtents(lineFootprint);
        remaining.add(this);
        added.aboveBuildings.forEach(remaining.aboveBuildings::remove);
        added.belowBuildings.forEach(remaining.belowBuildings::remove);

        return remaining;
    }

    public void copyTopFrom(StaffExtents source) {
        aboveBuildings.clear();
        aboveBuildings.addAll(source.aboveBuildings);
    }

    private double clampToLine(double xSs) {
        return Math.clamp(xSs, lineFootprint.xSs(), lineFootprint.rightXSs());
    }
}
