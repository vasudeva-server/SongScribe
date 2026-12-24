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

import java.awt.geom.Point2D;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * Where the glissando from one note to another is drawn, and when it is too short to draw, as
 * {@link SlideLayout.NoteAnchors#glissandoTo} promises.
 */
class SlideLayoutTest extends UnitTest {

    /** Far enough from a limit that rounding does not decide which side of it a case is on. */
    private static final double LIMIT_MARGIN_SS = 0.001;

    /** The shortest distance between the two attachment points that leaves a segment to draw. */
    private static final double SHORTEST_DRAWABLE_SS =
        SlideLayout.Glissando.MIN_DRAWN_LENGTH_SS + 2 * SlideLayout.Glissando.DRAWN_GAP_SS;

    private static final double SOURCE_INK_RIGHT_SS = 10.0;

    private static final double SOURCE_Y_SS = 1.0;

    private static final double INK_WIDTH_SS = 1.2;

    /** How far the ink of the second note starts right of the end of the ink of the first one. */
    private static final double[] INK_SPACES_SS = {
        0.1,
        0.5,
        1.0,
        SHORTEST_DRAWABLE_SS - LIMIT_MARGIN_SS,
        SHORTEST_DRAWABLE_SS + LIMIT_MARGIN_SS,
        SlideLayout.Glissando.MIN_RESERVATION_SS,
        8.0
    };

    /** How far the second note stands below the first one; negative is above. */
    private static final double[] RISES_SS = {-6.0, -1.5, 0.0, 0.5, 3.0};

    private record Placement(double inkSpaceSs, double riseSs) {}

    static Stream<Placement> placements() {
        return DoubleStream.of(INK_SPACES_SS).boxed().flatMap(inkSpaceSs ->
            DoubleStream.of(RISES_SS).mapToObj(riseSs -> new Placement(inkSpaceSs, riseSs)));
    }

    @ParameterizedTest
    @MethodSource("placements")
    void testAGlissandoRunsBetweenTheTwoInksShortOfEachOrIsNotDrawn(Placement placement) {
        var targetInkLeftSs = SOURCE_INK_RIGHT_SS + placement.inkSpaceSs();
        var targetYSs = SOURCE_Y_SS + placement.riseSs();
        var source = new SlideLayout.NoteAnchors(
            Footprint.spanning(SOURCE_INK_RIGHT_SS - INK_WIDTH_SS, SOURCE_INK_RIGHT_SS), SOURCE_Y_SS);
        var target = new SlideLayout.NoteAnchors(
            Footprint.spanning(targetInkLeftSs, targetInkLeftSs + INK_WIDTH_SS), targetYSs);
        var from = new Point2D.Double(SOURCE_INK_RIGHT_SS, SOURCE_Y_SS);
        var to = new Point2D.Double(targetInkLeftSs, targetYSs);

        var glissando = source.glissandoTo(target);

        if (from.distance(to) < SHORTEST_DRAWABLE_SS) {
            assertThat(placement.inkSpaceSs())
                .as("inks with the reserved space between them")
                .isLessThan(SlideLayout.Glissando.MIN_RESERVATION_SS);
            assertThat(glissando).isNull();
            return;
        }

        assertThat(glissando).isNotNull();

        var start = new Point2D.Double(glissando.startXSs(), glissando.startYSs());
        var end = new Point2D.Double(glissando.endXSs(), glissando.endYSs());

        assertThat(from.distance(start)).as("short of the first note")
            .isCloseTo(SlideLayout.Glissando.DRAWN_GAP_SS, within(TOLERANCE_SS));
        assertThat(end.distance(to)).as("short of the second note")
            .isCloseTo(SlideLayout.Glissando.DRAWN_GAP_SS, within(TOLERANCE_SS));
        // The lengths add up only when both ends are on the straight line, in order.
        assertThat(from.distance(start) + start.distance(end) + end.distance(to)).as("on the straight line")
            .isCloseTo(from.distance(to), within(TOLERANCE_SS));
        assertThat(start.distance(end)).as("never shorter than the least length")
            .isGreaterThanOrEqualTo(SlideLayout.Glissando.MIN_DRAWN_LENGTH_SS);
    }
}
