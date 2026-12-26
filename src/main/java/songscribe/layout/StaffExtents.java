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
import songscribe.smufl.BBox;

/**
 * A skyline of a line: for each side of the staff, how far out from the staff the
 * reservations reach at each horizontal position. Values are in staff spaces, X along the line
 * and Y down, so farther out is a smaller Y above the staff and a larger Y below it.
 * <ul>
 * <li>The two sides are independent.</li>
 * <li>A reservation never takes back what another one reserved.</li>
 * <li>A gap between reservations stays open, however narrow.</li>
 * </ul>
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
         * @param segments at least one, left to right: {@link #innerEdgeYSs} stops at the first
         *                 one that starts beyond a reservation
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

    /**
     * One straight piece of a profile: X from the element's left edge, and offsets in the sense of
     * the profile that holds it. {@code xStartSs} is at most {@code xEndSs}.
     */
    record Segment(double xStartSs, double xEndSs, double yOffsetStartSs, double yOffsetEndSs) {

        static Segment flat(double widthSs) {
            return new Segment(0.0, widthSs, 0.0, 0.0);
        }

        boolean isFlat() {
            return run().isFlat();
        }

        /** @return the offset at {@code localXSs}; beyond an end, the offset of that end */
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

    /**
     * @param ySs the outer edge of what is reserved
     * @effects reserves, on side {@code direction}, the span of {@code footprint} out to
     *     {@code ySs}
     */
    public void reserve(Direction direction, Footprint footprint, double ySs) {
        reserveSloped(direction, new Chord(footprint.xSs(), footprint.rightXSs(), ySs, ySs));
    }

    /**
     * @effects reserves the span of {@code footprint} above the staff out to the top of
     *     {@code band}, and below it out to the bottom
     */
    public void reserveBothSides(Footprint footprint, VerticalBand band) {
        reserve(Direction.UP, footprint, band.topSs());
        reserve(Direction.DOWN, footprint, band.bottomSs());
    }

    /**
     * @param boundsSs absolute on the line, its Y from the middle staff line
     */
    public void reserveInk(BBox boundsSs) {
        reserveBothSides(
            new Footprint(boundsSs.leftSs(), boundsSs.widthSs()),
            new VerticalBand(boundsSs.topSs(), boundsSs.bottomSs())
        );
    }

    /**
     * @effects reserves, on side {@code direction}, the span of {@code chord}, at each X out to
     *     the Y of the chord there; a chord of no width reserves its X out to the more outward of
     *     its two ends
     */
    public void reserveSloped(Direction direction, Chord chord) {
        buildingsOn(direction).add(chord);
    }

    /**
     * @param xSs    the line position of the profile's left edge
     * @param edgeYSs the Y of the element's outer edge
     * @invariant nothing is reserved farther out than {@code edgeYSs}
     * @effects reserves, on side {@code direction}, each part of the width that the profile has an
     *     edge for, out to {@code edgeYSs} moved toward the staff by the offset there
     */
    public void reserveProfile(
        Direction direction, double xSs, OuterProfile profile, double edgeYSs) {

        for (var chord : profile.chordsAt(xSs, direction, edgeYSs)) {
            reserveSloped(direction, chord);
        }
    }

    /**
     * @param limitYSs the result when nothing reaches farther out
     * @return the more outward of {@code limitYSs} and every reservation on side
     *     {@code direction}
     */
    public double outermostYSs(Direction direction, double limitYSs) {
        var outermost = outermost(direction);
        var extremeYSs = limitYSs;

        for (var building : buildingsOn(direction)) {
            extremeYSs = outermost.applyAsDouble(extremeYSs, building.yStartSs());
            extremeYSs = outermost.applyAsDouble(extremeYSs, building.yEndSs());
        }

        return extremeYSs;
    }

    /**
     * @param limitYSs the result when nothing that overlaps reaches farther out
     * @return the more outward of {@code limitYSs} and every reservation on side
     *     {@code direction} over the span of {@code footprint}. A reservation that only touches an
     *     end of the span counts, and a sloped one counts by its Y within the span.
     */
    public double outermostYSs(Direction direction, Footprint footprint, double limitYSs) {
        var flat = new PlacedProfile(footprint.xSs(), InnerProfile.flat(footprint.widthSs()));

        return innerEdgeYSs(direction, flat, NO_PADDING, limitYSs);
    }

    /**
     * The horizon padding widens each reservation at both ends, never the element's profile.
     * Widening the profile instead would let an element whose inner edge slopes away from a
     * support it fully covers slip closer than its bounding box would seat it. Unlike LilyPond's
     * {@code Side_position_interface::aligned_side}, the widened part keeps the Y of the
     * reservation's end rather than tapering back.
     *
     * @param limitYSs the result when no reservation demands a place farther out
     * @return the Y of the element's inner bounding edge: the least outward one that is at or
     *     beyond {@code limitYSs} and keeps the inner edge at least the padding outward of every
     *     widened reservation on side {@code direction}. A reservation that only touches the edge
     *     counts, and a part of the element's width with no edge clears nothing.
     */
    public double innerEdgeYSs(
        Direction direction, PlacedProfile element, SupportPadding padding, double limitYSs) {

        var buildings = buildingsOn(direction);
        var outermost = outermost(direction);
        var horizonPaddingSs = padding.horizonPaddingSs();
        var outwardPaddingSs = direction.ySign() * padding.paddingSs();
        var xSs = element.xSs();
        var segments = element.profile().segments();
        var profileStartSs = xSs + segments.getFirst().xStartSs();
        var profileEndSs = xSs + segments.getLast().xEndSs();
        var extremeYSs = limitYSs;

        for (var building : buildings) {
            var paddedStartSs = building.xStartSs() - horizonPaddingSs;
            var paddedEndSs = building.xEndSs() + horizonPaddingSs;

            // Reject a distant building against the profile's whole span before walking its
            // segments. A line holds hundreds of reservations and a script's footprint covers a
            // handful; without this, a profile's segment count would multiply the entire line.
            if (paddedStartSs > profileEndSs || profileStartSs > paddedEndSs) {
                continue;
            }

            for (var segment : segments) {
                var segmentStartSs = xSs + segment.xStartSs();

                // Segments run left to right, so once one starts beyond the building, so do the rest.
                if (segmentStartSs > paddedEndSs) {
                    break;
                }

                var segmentEndSs = xSs + segment.xEndSs();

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

            // Each end counts by its own Y: valueAt gives one Y at the X of a chord of no width.
            var buildingStartSs = building.xStartSs();

            if (buildingStartSs >= overlapStartSs && buildingStartSs <= overlapEndSs) {
                extremeYSs = outermost.applyAsDouble(
                    extremeYSs, demandOf(direction, building.yStartSs(), buildingStartSs));
            }

            var buildingEndSs = building.xEndSs();

            if (buildingEndSs >= overlapStartSs && buildingEndSs <= overlapEndSs) {
                extremeYSs = outermost.applyAsDouble(
                    extremeYSs, demandOf(direction, building.yEndSs(), buildingEndSs));
            }

            return extremeYSs;
        }

        private double demandAt(Direction direction, double xSs) {
            return demandOf(direction, building.valueAt(xSs), xSs);
        }

        private double demandOf(Direction direction, double buildingYSs, double xSs) {
            var offsetSs = segment.offsetSs(xSs - profileOriginXSs);
            return buildingYSs - direction.ySign() * offsetSs;
        }
    }

    private List<Chord> buildingsOn(Direction direction) {
        return direction.isUp() ? aboveBuildings : belowBuildings;
    }

    private static DoubleBinaryOperator outermost(Direction direction) {
        return direction.isUp() ? Math::min : Math::max;
    }

    /**
     * @effects reserves here, on both sides, what {@code source} holds now. A later reservation in
     *     {@code source} does not reach these extents.
     */
    public void reserveAll(StaffExtents source) {
        aboveBuildings.addAll(source.aboveBuildings);
        belowBuildings.addAll(source.belowBuildings);
    }

    /**
     * @return new extents with the reservations of these, less one for each equal reservation that
     *     {@code excluded} holds. One of {@code excluded} that these do not hold is ignored.
     * @invariant the result answers every query as if only the reservations that it keeps had been
     *     made, so what lay under an excluded one is still reserved
     */
    public StaffExtents without(StaffExtents excluded) {
        var remaining = new StaffExtents();
        remaining.reserveAll(this);
        excluded.aboveBuildings.forEach(remaining.aboveBuildings::remove);
        excluded.belowBuildings.forEach(remaining.belowBuildings::remove);

        return remaining;
    }

    /**
     * @effects the reservations above the staff become those that {@code source} holds there now,
     *     and those below are unchanged. A later reservation in either does not reach the other.
     */
    public void copyAboveFrom(StaffExtents source) {
        aboveBuildings.clear();
        aboveBuildings.addAll(source.aboveBuildings);
    }}
