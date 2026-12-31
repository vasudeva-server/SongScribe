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

package songscribe.e2e;

import java.awt.Rectangle;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.Action;

import org.junit.jupiter.api.Test;

import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.BeamMetrics;
import songscribe.ui.ZoomStop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.withinPercentage;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.inkAmount;

/** The beams as the score draws them. */
class BeamDrawingTest extends E2ETest {

    /** How far above and below a beam's box a measurement reaches, to hold the anti-aliased edges. */
    private static final int EDGE_MARGIN_VIEW_PX = 2;

    private static final double THICKNESS_TOLERANCE_PERCENT = 2;

    private final HitRegionDriver hitRegions = new HitRegionDriver(score);

    private static boolean hasShortcut(ZoomStop stop) {
        return AppDriver.actions().zoomStopAction(stop).getValue(Action.ACCELERATOR_KEY) != null;
    }

    @Test
    void testABeamIsDrawnAtItsThicknessAtEachZoomThatHasAShortcut() {
        var stops = Stream.of(ZoomStop.values()).filter(BeamDrawingTest::hasShortcut).toList();
        assertThat(stops).as("the zooms that have a shortcut").isNotEmpty();

        var fixture = SongFixture.BEAMS_ABOVE_THE_STAFF;
        score.loadFixture(fixture);
        // No preview of a note is drawn in the select mode.
        score.enterSelectMode();
        var notes = List.of(fixture.at(Place.FIRST_NOTE), fixture.at(Place.FIRST_NOTE_OF_SECOND_LINE));

        for (var stop : stops) {
            score.zoomTo(stop);
            app.pause();

            for (var note : notes) {
                var boundsSs = hitRegions.beamBoundsSs(note);
                var box = hitRegions.beamBoundsInLine(note);
                double viewPxPerSs = AppDriver.readOnEventThread(
                    () -> ScoreDriver.scoreView().getViewScale().viewPxPerSs());
                var endInsetViewPx = (int) Math.ceil(HitRegionDriver.STEM_CLEARANCE_SS * viewPxPerSs);
                var measured = new Rectangle(box);
                measured.grow(-endInsetViewPx, EDGE_MARGIN_VIEW_PX);
                var image = capture(score.lineComponentOf(note.lineIndex()));

                var slope = (boundsSs.getHeight() - BeamMetrics.BEAM_THICKNESS_SS)
                    / (boundsSs.getWidth() - BeamMetrics.BEAM_BLOT_DIAMETER_SS);
                // The round pen adds the second term to a sloped beam between its corners.
                var expectedSs = BeamMetrics.BEAM_THICKNESS_SS
                    + BeamMetrics.BEAM_BLOT_DIAMETER_SS * (Math.hypot(1, slope) - 1);

                assertThat(inkAmount(image, measured) / measured.width)
                    .as("the thickness of the beam of line %d at %s", note.lineIndex(), stop)
                    .isCloseTo(expectedSs * viewPxPerSs, withinPercentage(THICKNESS_TOLERANCE_PERCENT));
            }
        }
    }
}
