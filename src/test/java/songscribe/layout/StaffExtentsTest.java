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

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/** What the skyline of a line answers after reservations. */
class StaffExtentsTest extends UnitTest {

    /** A limit that every reservation above the staff in these cases is farther out than. */
    private static final double NEAR_ABOVE_SS = 0;

    private static final SupportPadding NO_PADDING = new SupportPadding(0, 0);

    private record ReachCase(
        String description, Consumer<StaffExtents> reservations, Direction side, Footprint footprint,
        double limitYSs, double expectedYSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** A query over a whole side of the staff. */
    private record WholeSideCase(
        String description, Consumer<StaffExtents> reservations, Direction side, double limitYSs,
        double expectedYSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record ClearanceCase(
        String description, Consumer<StaffExtents> reservations, Direction side,
        StaffExtents.PlacedProfile element, SupportPadding padding, double limitYSs,
        double expectedYSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reachCases")
    void testTheOutermostOfTheReservationsOverAFootprintAndTheLimitWins(ReachCase reachCase) {
        var extents = new StaffExtents();
        reachCase.reservations().accept(extents);

        var ySs = extents.outermostYSs(
            reachCase.side(), reachCase.footprint(), reachCase.limitYSs());

        assertThat(ySs).isCloseTo(reachCase.expectedYSs(), within(TOLERANCE_SS));
    }

    static Stream<ReachCase> reachCases() {
        Consumer<StaffExtents> nothing = extents -> {
        };
        var steps = reserve(
            flat(Direction.UP, 0, 4, -5), flat(Direction.UP, 2, 4, -7), flat(Direction.UP, 3, 4, -6));
        var apart = reserve(flat(Direction.UP, 0, 4, -5), flat(Direction.UP, 4.001, 4, -5));
        var slopedDown = sloped(Direction.DOWN, new Chord(10, 20, 4, 8));
        var outline = new StaffExtents.OuterProfile(List.of(
            new StaffExtents.Segment(0, 2, 0, 0), new StaffExtents.Segment(4, 6, 2, 3)));
        Consumer<StaffExtents> outlineAbove =
            extents -> extents.reserveProfile(Direction.UP, 10, outline, -10);
        Consumer<StaffExtents> outlineBelow =
            extents -> extents.reserveProfile(Direction.DOWN, 10, outline, 10);

        return Stream.of(
            new ReachCase("nothing reserved above leaves the limit",
                nothing, Direction.UP, new Footprint(0, 4), -2, -2),
            new ReachCase("nothing reserved below leaves the limit",
                nothing, Direction.DOWN, new Footprint(0, 4), 2, 2),
            new ReachCase("the farthest of several reservations above wins",
                steps, Direction.UP, new Footprint(0, 8), NEAR_ABOVE_SS, -7),
            new ReachCase("a limit farther out than every reservation wins",
                steps, Direction.UP, new Footprint(0, 8), -9, -9),
            new ReachCase("a reservation above does not reach a query below",
                steps, Direction.DOWN, new Footprint(0, 8), -9, -9),
            new ReachCase("a reservation below does not reach a query above",
                flat(Direction.DOWN, 0, 4, 5), Direction.UP, new Footprint(0, 8), 9, 9),
            new ReachCase("a reservation that only touches an end of the footprint counts",
                steps, Direction.UP, new Footprint(7, 2), NEAR_ABOVE_SS, -6),
            new ReachCase("a narrow gap stays open",
                apart, Direction.UP, new Footprint(4.0002, 0.0005), NEAR_ABOVE_SS, NEAR_ABOVE_SS),
            new ReachCase("a sloped reservation counts by its Y within the footprint",
                slopedDown, Direction.DOWN, new Footprint(12, 3), 0, 6),
            new ReachCase("a chord of no width above counts its more outward end",
                sloped(Direction.UP, new Chord(5, 5, -3, -8)),
                Direction.UP, new Footprint(4, 2), NEAR_ABOVE_SS, -8),
            new ReachCase("a chord of no width above counts its more outward start",
                sloped(Direction.UP, new Chord(5, 5, -8, -3)),
                Direction.UP, new Footprint(4, 2), NEAR_ABOVE_SS, -8),
            new ReachCase("a chord of no width below counts its more outward end",
                sloped(Direction.DOWN, new Chord(5, 5, 3, 8)),
                Direction.DOWN, new Footprint(4, 2), 0, 8),
            new ReachCase("a chord of no width below counts its more outward start",
                sloped(Direction.DOWN, new Chord(5, 5, 8, 3)),
                Direction.DOWN, new Footprint(4, 2), 0, 8),
            new ReachCase("an outline above reserves its edge",
                outlineAbove, Direction.UP, new Footprint(10.5, 1), NEAR_ABOVE_SS, -10),
            new ReachCase("an outline above gives back the space under its offset",
                outlineAbove, Direction.UP, new Footprint(14, 2), NEAR_ABOVE_SS, -8),
            new ReachCase("an outline below gives back the space under its offset",
                outlineBelow, Direction.DOWN, new Footprint(14, 2), 0, 8),
            new ReachCase("a gap in an outline reserves nothing",
                outlineAbove, Direction.UP, new Footprint(12.5, 1), NEAR_ABOVE_SS, NEAR_ABOVE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wholeSideCases")
    void testTheOutermostOfEveryReservationOnASideAndTheLimitWins(WholeSideCase wholeSideCase) {
        var extents = new StaffExtents();
        wholeSideCase.reservations().accept(extents);

        var ySs = extents.outermostYSs(wholeSideCase.side(), wholeSideCase.limitYSs());

        assertThat(ySs).isCloseTo(wholeSideCase.expectedYSs(), within(TOLERANCE_SS));
    }

    static Stream<WholeSideCase> wholeSideCases() {
        // The farthest reservation above is reached at its start, and the farthest below at its end.
        var bothSides = reserve(
            flat(Direction.UP, 0, 4, -5),
            sloped(Direction.UP, new Chord(20, 24, -7, -3)),
            flat(Direction.UP, 40, 4, -6),
            flat(Direction.DOWN, 0, 4, 4),
            sloped(Direction.DOWN, new Chord(20, 24, 3, 8)),
            flat(Direction.DOWN, 40, 4, 5));

        return Stream.of(
            new WholeSideCase("the farthest of several reservations apart above wins",
                bothSides, Direction.UP, NEAR_ABOVE_SS, -7),
            new WholeSideCase("the farthest of several reservations apart below wins",
                bothSides, Direction.DOWN, 0, 8),
            new WholeSideCase("a limit farther out than every reservation above wins",
                bothSides, Direction.UP, -9, -9),
            new WholeSideCase("a limit farther out than every reservation below wins",
                bothSides, Direction.DOWN, 9, 9));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clearanceCases")
    void testTheElementClearsEachSupportUnderItsEdgeByThePadding(ClearanceCase clearanceCase) {
        var extents = new StaffExtents();
        clearanceCase.reservations().accept(extents);

        var ySs = extents.innerEdgeYSs(clearanceCase.side(), clearanceCase.element(),
            clearanceCase.padding(), clearanceCase.limitYSs());

        assertThat(ySs).isCloseTo(clearanceCase.expectedYSs(), within(TOLERANCE_SS));
    }

    static Stream<ClearanceCase> clearanceCases() {
        var flatElement = placed(10, new StaffExtents.Segment(0, 4, 0, 0));
        var steppedElement = placed(10,
            new StaffExtents.Segment(0, 2, 1, 1), new StaffExtents.Segment(2, 4, 0, 0));
        var gappedElement = placed(10,
            new StaffExtents.Segment(0, 1, 0, 0), new StaffExtents.Segment(3, 4, 0, 0));
        var slopedElement = placed(0, new StaffExtents.Segment(0, 4, 0, 1));
        var padded = new SupportPadding(0.5, 0);
        var above = reserve(flat(Direction.UP, 10, 4, -5));
        var below = reserve(flat(Direction.DOWN, 10, 4, 5));
        var underTheOffset = reserve(flat(Direction.UP, 10, 1, -5));
        var pastTheElement = reserve(flat(Direction.UP, 15, 1, -5));
        var inTheGap = reserve(flat(Direction.UP, 11.5, 1, -5));
        var slopedBefore = sloped(Direction.UP, new Chord(8, 9, -5, -6));
        var slopedAfter = sloped(Direction.UP, new Chord(15, 16, -6, -5));
        var slopedUnder = sloped(Direction.UP, new Chord(1, 2, -5, -6));

        return Stream.of(
            new ClearanceCase("nothing reserved leaves the element at the limit",
                extents -> {
                }, Direction.UP, flatElement, padded, -2, -2),
            new ClearanceCase("the padding holds the element above a support above the staff",
                above, Direction.UP, flatElement, padded, NEAR_ABOVE_SS, -5.5),
            new ClearanceCase("the padding holds the element below a support below the staff",
                below, Direction.DOWN, flatElement, padded, 0, 5.5),
            new ClearanceCase("a support under the raised part of the edge lets the element come closer",
                underTheOffset, Direction.UP, steppedElement, padded, NEAR_ABOVE_SS, -4.5),
            new ClearanceCase("a support out of horizon reach leaves the element at the limit",
                pastTheElement, Direction.UP, flatElement, new SupportPadding(0, 0.5), -2, -2),
            new ClearanceCase("a support that the horizon padding brings to the edge holds the element out",
                pastTheElement, Direction.UP, flatElement, new SupportPadding(0, 1), -2, -5),
            new ClearanceCase("a support under a gap in the edge leaves the element at the limit",
                inTheGap, Direction.UP, gappedElement, NO_PADDING, -2, -2),
            new ClearanceCase("the horizontal padding widens the reservation and not the element",
                flat(Direction.UP, 1, 1, -5), Direction.UP, slopedElement, new SupportPadding(0, 1),
                NEAR_ABOVE_SS, -5),
            new ClearanceCase("a support widened to the right keeps the Y of its right end",
                slopedBefore, Direction.UP, flatElement, new SupportPadding(0, 2), NEAR_ABOVE_SS, -6),
            new ClearanceCase("a support widened to the left keeps the Y of its left end",
                slopedAfter, Direction.UP, flatElement, new SupportPadding(0, 2), NEAR_ABOVE_SS, -6),
            new ClearanceCase("a sloped support against a sloped edge binds where the support ends",
                slopedUnder, Direction.UP, slopedElement, new SupportPadding(0, 2), NEAR_ABOVE_SS, -5.5));
    }

    @Test
    void testCopyingTheReservationsAboveReplacesThemAndLeavesTheLayersApart() {
        var footprint = new Footprint(0, 4);
        var source = new StaffExtents();
        source.reserve(Direction.UP, footprint, -5);
        source.reserve(Direction.DOWN, footprint, 5);
        var copy = new StaffExtents();
        copy.reserve(Direction.UP, footprint, -9);
        copy.reserve(Direction.DOWN, footprint, 3);

        copy.copyAboveFrom(source);

        assertThat(copy.outermostYSs(Direction.UP, footprint, NEAR_ABOVE_SS)).isEqualTo(-5);
        assertThat(copy.outermostYSs(Direction.DOWN, footprint, 0)).isEqualTo(3);

        source.reserve(Direction.UP, footprint, -7);
        copy.reserve(Direction.UP, footprint, -6);

        assertThat(copy.outermostYSs(Direction.UP, footprint, NEAR_ABOVE_SS)).isEqualTo(-6);
        assertThat(source.outermostYSs(Direction.UP, footprint, NEAR_ABOVE_SS)).isEqualTo(-7);
    }

    private static Consumer<StaffExtents> flat(Direction side, double xSs, double widthSs, double ySs) {
        return extents -> extents.reserve(side, new Footprint(xSs, widthSs), ySs);
    }

    private static Consumer<StaffExtents> sloped(Direction side, Chord chord) {
        return extents -> extents.reserveSloped(side, chord);
    }

    @SafeVarargs
    private static Consumer<StaffExtents> reserve(Consumer<StaffExtents>... reservations) {
        return extents -> Arrays.stream(reservations).forEach(reservation -> reservation.accept(extents));
    }

    private static StaffExtents.PlacedProfile placed(double xSs, StaffExtents.Segment... segments) {
        return new StaffExtents.PlacedProfile(xSs, new StaffExtents.InnerProfile(List.of(segments)));
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void testWithoutKeepsWhatTheExcludedReservationsDoNotAccountFor(Direction side) {
        var kept = side.ySign() * 3.0;
        var farther = side.ySign() * 5.0;
        var neverTaken = side.ySign() * 7.0;
        var footprint = new Footprint(0, 4);
        var extents = new StaffExtents();
        var excluded = new StaffExtents();
        extents.reserve(side, footprint, kept);
        excluded.reserve(side, footprint, kept);
        excluded.reserve(side, footprint, farther);
        extents.reserveAll(excluded);
        excluded.reserve(side, footprint, neverTaken);

        var remaining = extents.without(excluded);

        assertThat(remaining.outermostYSs(side, footprint, 0)).isEqualTo(kept);
        assertThat(extents.outermostYSs(side, footprint, 0)).isEqualTo(farther);
    }
}
