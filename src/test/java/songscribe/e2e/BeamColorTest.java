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

import java.awt.Color;

import org.junit.jupiter.api.Test;

import songscribe.dom.ElementLocation;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.ElementTypeAction;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;

/**
 * The selection and the element at the pointer reach the color of a beam. {@code LineHighlightsTest}
 * holds the rule for the color.
 */
class BeamColorTest extends E2ETest {

    private static final SongFixture FIXTURE = SongFixture.BEAMS_ABOVE_THE_STAFF;

    /** The first note of a beam of two eighth notes. */
    private static final ElementLocation FIRST_NOTE = FIXTURE.at(Place.FIRST_NOTE);

    private final HitRegionDriver hitRegions = new HitRegionDriver(score);

    @Test
    void testTheBeamUnderThePointerIsRedOnlyWhenTheClickRemovesIt() {
        score.loadFixture(FIXTURE);
        score.enterEditMode();

        pointAtFirstNoteWith(AppDriver.eighthNoteAction());

        assertThat(beamHasColor(ScoreColors.ELEMENT_COLOR))
            .as("the beam is black while a click would put an eighth note in the place of its first note")
            .isTrue();

        pointAtFirstNoteWith(AppDriver.quarterNoteAction());

        assertThat(beamHasColor(ScoreColors.ELEMENT_COLOR))
            .as("the beam is black while a click would put a quarter note in the place of its first note")
            .isFalse();
    }

    @Test
    void testABeamOfTwoNotesHasTheSelectionColorWhenOneOfThemIsSelected() {
        score.loadFixture(FIXTURE);
        var selectionColor = AppDriver.readOnEventThread(ScoreColors::getSelectionColor);

        assertThat(beamHasColor(selectionColor)).as("the beam has the selection color before the click").isFalse();

        score.selectNote(FIRST_NOTE);
        app.pause();

        assertThat(beamHasColor(selectionColor)).as("the beam has the selection color").isTrue();
    }

    private void pointAtFirstNoteWith(ElementTypeAction action) {
        score.selectDuration(action);
        app.robot().moveMouse(score.elementScreenPoint(FIRST_NOTE));
        app.pause();

        assertThat(AppDriver.readOnEventThread(() -> ScoreDriver.previewManager().replacementTargetLocation()))
            .as("the element that a click would replace")
            .isEqualTo(FIRST_NOTE);
    }

    /**
     * Whether the beam of the first note has a pixel of {@code color} between its stems. The capture
     * of the line does not hold the preview at the pointer, which is an overlay.
     */
    private boolean beamHasColor(Color color) {
        double viewPxPerSs = AppDriver.readOnEventThread(
            () -> ScoreDriver.scoreView().getViewScale().viewPxPerSs());
        var betweenStems = hitRegions.beamBoundsInLine(FIRST_NOTE);
        betweenStems.grow(-(int) Math.ceil(HitRegionDriver.STEM_CLEARANCE_SS * viewPxPerSs), 0);

        return containsColor(capture(score.lineComponentOf(FIRST_NOTE.lineIndex())), betweenStems, color);
    }
}
