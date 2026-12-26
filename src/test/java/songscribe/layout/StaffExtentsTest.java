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
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/** What the skyline of a line answers after reservations. */
class StaffExtentsTest extends UnitTest {

    private static final double LINE_WIDTH_SS = 100;
    private static final Footprint LINE = new Footprint(0, LINE_WIDTH_SS);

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
    void testHowFarOutTheReservationsOverAFootprintReach(ReachCase reachCase) {
        var extents = new StaffExtents(LINE);
        reachCase.reservations().accept(extents);

        var ySs = extents.yGet(reachCase.side(), reachCase.footprint(), reachCase.limitYSs());

        assertThat(ySs).isCloseTo(reachCase.expectedYSs(), within(TOLERANCE_SS));
    }

    static Stream<ReachCase> reachCases() {
        Consumer<StaffExtents> nothing = extents -> {
        };
        var steps = reserve(
            flat(Direction.UP, 0, 4, -5), flat(Direction.UP, 2, 4, -7), flat(Direction.UP, 3, 4, -6));
        var apart = reserve(flat(Direction.UP, 0, 4, -5), flat(Direction.UP, 4.001, 4, -5));
        Consumer<StaffExtents> slopedDown =
            extents -> extents.ySetSloped(Direction.DOWN, new Chord(10, 20, 4, 8));
        Consumer<StaffExtents> overStart =
            extents -> extents.ySetSloped(Direction.DOWN, new Chord(-1, 1, 0, 2));
        Consumer<StaffExtents> beforeStart =
            extents -> extents.ySetSloped(Direction.UP, new Chord(-3, -2, -9, -6));
        Consumer<StaffExtents> afterEnd =
            extents -> extents.ySetSloped(
                Direction.UP, new Chord(LINE_WIDTH_SS + 2, LINE_WIDTH_SS + 3, -6, -9));
        var outline = new StaffExtents.OuterProfile(List.of(
            new StaffExtents.Segment(0, 2, 0, 0), new StaffExtents.Segment(4, 6, 2, 3)));
        Consumer<StaffExtents> outlineAbove =
            extents -> extents.ySetProfile(Direction.UP, 10, outline, -10);
        Consumer<StaffExtents> outlineBelow =
            extents -> extents.ySetProfile(Direction.DOWN, 10, outline, 10);

        return Stream.of(
            new ReachCase("nothing reserved above", nothing, Direction.UP, new Footprint(0, 4), -2, -2),
            new ReachCase("nothing reserved below", nothing, Direction.DOWN, new Footprint(0, 4), 2, 2),
            new ReachCase("the farthest of several above",
                steps, Direction.UP, new Footprint(0, 8), NEAR_ABOVE_SS, -7),
            new ReachCase("a limit farther out than every reservation",
                steps, Direction.UP, new Footprint(0, 8), -9, -9),
            new ReachCase("the other side is not reached",
                steps, Direction.DOWN, new Footprint(0, 8), 2, 2),
            new ReachCase("a reservation that only touches an end of the footprint",
                steps, Direction.UP, new Footprint(7, 2), NEAR_ABOVE_SS, -6),
            new ReachCase("a narrow gap stays open",
                apart, Direction.UP, new Footprint(4.0002, 0.0005), NEAR_ABOVE_SS, NEAR_ABOVE_SS),
            new ReachCase("a sloped reservation counts by its Y within the footprint",
                slopedDown, Direction.DOWN, new Footprint(12, 3), 0, 6),
            new ReachCase("a sloped reservation over the start of the line keeps its slope",
                overStart, Direction.DOWN, new Footprint(0, 0), 0, 1),
            new ReachCase("a reservation before the line is taken at its start, at its nearer end",
                beforeStart, Direction.UP, new Footprint(0, 1), NEAR_ABOVE_SS, -6),
            new ReachCase("a reservation after the line is taken at its end, at its nearer end",
                afterEnd, Direction.UP, new Footprint(LINE_WIDTH_SS - 1, 1), NEAR_ABOVE_SS, -6),
            new ReachCase("a query beyond the line meets what is at its end",
                reserve(flat(Direction.UP, LINE_WIDTH_SS - 1, 1, -5)), Direction.UP,
                new Footprint(LINE_WIDTH_SS + 5, 1), NEAR_ABOVE_SS, -5),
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
    @MethodSource("clearanceCases")
    void testWhereAnElementClearsTheReservationsUnderItsEdge(ClearanceCase clearanceCase) {
        var extents = new StaffExtents(LINE);
        clearanceCase.reservations().accept(extents);

        var ySs = extents.clearance(clearanceCase.side(), clearanceCase.element(),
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
        Consumer<StaffExtents> slopedBefore =
            extents -> extents.ySetSloped(Direction.UP, new Chord(8, 9, -5, -6));
        Consumer<StaffExtents> slopedAfter =
            extents -> extents.ySetSloped(Direction.UP, new Chord(15, 16, -6, -5));
        Consumer<StaffExtents> slopedUnder =
            extents -> extents.ySetSloped(Direction.UP, new Chord(1, 2, -5, -6));

        return Stream.of(
            new ClearanceCase("nothing reserved",
                extents -> {
                }, Direction.UP, flatElement, padded, -2, -2),
            new ClearanceCase("padding outward of a support above",
                above, Direction.UP, flatElement, padded, NEAR_ABOVE_SS, -5.5),
            new ClearanceCase("padding outward of a support below",
                below, Direction.DOWN, flatElement, padded, 0, 5.5),
            new ClearanceCase("a support under the raised part of the edge lets the element come closer",
                underTheOffset, Direction.UP, steppedElement, padded, NEAR_ABOVE_SS, -4.5),
            new ClearanceCase("a support out of horizon reach",
                pastTheElement, Direction.UP, flatElement, new SupportPadding(0, 0.5), -2, -2),
            new ClearanceCase("a support that the horizon padding brings to the edge",
                pastTheElement, Direction.UP, flatElement, new SupportPadding(0, 1), -2, -5),
            new ClearanceCase("a support under a gap in the edge",
                inTheGap, Direction.UP, gappedElement, NO_PADDING, -2, -2),
            new ClearanceCase("a support widened to the right keeps the Y of its right end",
                slopedBefore, Direction.UP, flatElement, new SupportPadding(0, 2), NEAR_ABOVE_SS, -6),
            new ClearanceCase("a support widened to the left keeps the Y of its left end",
                slopedAfter, Direction.UP, flatElement, new SupportPadding(0, 2), NEAR_ABOVE_SS, -6),
            new ClearanceCase("a sloped support against a sloped edge binds where the support ends",
                slopedUnder, Direction.UP, slopedElement, new SupportPadding(0, 2), NEAR_ABOVE_SS, -5.5));
    }

    @Test
    void testCopyingTheTopReplacesTheReservationsAboveAndLeavesTheLayersApart() {
        var footprint = new Footprint(0, 4);
        var source = new StaffExtents(LINE);
        source.ySet(Direction.UP, footprint, -5);
        source.ySet(Direction.DOWN, footprint, 5);
        var copy = new StaffExtents(LINE);
        copy.ySet(Direction.UP, footprint, -9);
        copy.ySet(Direction.DOWN, footprint, 3);

        copy.copyTopFrom(source);

        assertThat(copy.yGet(Direction.UP, footprint, NEAR_ABOVE_SS)).isEqualTo(-5);
        assertThat(copy.yGet(Direction.DOWN, footprint, 0)).isEqualTo(3);

        source.ySet(Direction.UP, footprint, -7);
        copy.ySet(Direction.UP, footprint, -6);

        assertThat(copy.yGet(Direction.UP, footprint, NEAR_ABOVE_SS)).isEqualTo(-6);
        assertThat(source.yGet(Direction.UP, footprint, NEAR_ABOVE_SS)).isEqualTo(-7);
    }

    private static Consumer<StaffExtents> flat(Direction side, double xSs, double widthSs, double ySs) {
        return extents -> extents.ySet(side, new Footprint(xSs, widthSs), ySs);
    }

    @SafeVarargs
    private static Consumer<StaffExtents> reserve(Consumer<StaffExtents>... reservations) {
        return extents -> Arrays.stream(reservations).forEach(reservation -> reservation.accept(extents));
    }

    private static StaffExtents.PlacedProfile placed(double xSs, StaffExtents.Segment... segments) {
        return new StaffExtents.PlacedProfile(xSs, new StaffExtents.InnerProfile(List.of(segments)));
    }

    @Test
    void testWithoutAnswersForWhatLayUnderARemovedReservation() {
        var lower = -3.0;
        var higher = -5.0;
        var extents = new StaffExtents(LINE);
        var removed = new StaffExtents(LINE);
        removed.ySet(Direction.UP, LINE, higher);
        extents.ySet(Direction.UP, LINE, lower);
        extents.add(removed);

        var remaining = extents.without(removed);

        assertThat(remaining.yGet(Direction.UP, LINE, NEAR_ABOVE_SS)).isEqualTo(lower);
        assertThat(extents.yGet(Direction.UP, LINE, NEAR_ABOVE_SS)).isEqualTo(higher);
    }
}
