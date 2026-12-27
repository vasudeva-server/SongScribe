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

package songscribe.ui;

import java.awt.Rectangle;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class UsableAreaTest extends UnitTest {

    // Away from the origin, so that a bound measured from zero shows up.
    private static final Rectangle MAIN_SCREEN = new Rectangle(100, 200, 800, 600);

    /** On a monitor to the left of the main one and higher, so that both positions are negative. */
    private static final Rectangle LEFT_SCREEN = new Rectangle(-1200, -300, 1000, 700);

    /** Less than half of each side of each screen, so that a small rectangle this far inside an edge crosses none. */
    private static final int GAP = 10;

    /** More than two, so that a rectangle centered on an edge of the screen also crosses the opposite edge. */
    private static final int LARGER_FACTOR = 3;

    /** A rectangle or an area on one axis. */
    private record Span(int start, int length) {

        static Span horizontal(Rectangle rectangle) {
            return new Span(rectangle.x, rectangle.width);
        }

        static Span vertical(Rectangle rectangle) {
            return new Span(rectangle.y, rectangle.height);
        }

        int end() {
            return start + length;
        }

        /** Every length and position that relates differently to the edges of this span. */
        List<Span> spansAround() {
            return Stream.of(length / 2, length, length * LARGER_FACTOR)
                .flatMap(otherLength -> Stream.of(
                        start - otherLength - GAP,
                        start - otherLength / 2,
                        start,
                        start + GAP,
                        end() - otherLength,
                        end() - otherLength / 2,
                        end() + GAP)
                    .map(otherStart -> new Span(otherStart, otherLength)))
                .toList();
        }
    }

    private record ClampCase(Rectangle area, Rectangle bounds) {
    }

    static Stream<ClampCase> clampCases() {
        return Stream.of(MAIN_SCREEN, LEFT_SCREEN)
            .flatMap(area -> Span.horizontal(area).spansAround().stream()
                .flatMap(horizontal -> Span.vertical(area).spansAround().stream()
                    .map(vertical -> new ClampCase(
                        area,
                        new Rectangle(
                            horizontal.start(), vertical.start(), horizontal.length(), vertical.length())))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clampCases")
    void testClampMovesAndShrinksOnlyAsFarAsNeeded(ClampCase testCase) {
        var area = testCase.area();
        var bounds = testCase.bounds();

        var clamped = new UsableArea(area).clamp(bounds);

        assertThat(area.contains(clamped)).as("%s lies inside the area", clamped).isTrue();
        assertChangedOnlyAsNeeded(Span.horizontal(area), Span.horizontal(bounds), Span.horizontal(clamped));
        assertChangedOnlyAsNeeded(Span.vertical(area), Span.vertical(bounds), Span.vertical(clamped));
    }

    private static void assertChangedOnlyAsNeeded(Span area, Span original, Span clamped) {
        var expectedLength = original.length() > area.length() ? area.length() : original.length();
        assertThat(clamped.length()).as("length").isEqualTo(expectedLength);

        if (clamped.start() == original.start()) {
            return;
        }

        var touchesCrossedStart = original.start() < area.start() && clamped.start() == area.start();
        var touchesCrossedEnd = original.end() > area.end() && clamped.end() == area.end();

        assertThat(touchesCrossedStart || touchesCrossedEnd)
            .as("%s, moved from %s, touches an edge of %s that it crossed", clamped, original, area)
            .isTrue();
    }
}
