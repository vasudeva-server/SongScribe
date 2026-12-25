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

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.dom.ElementLocation;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.action.Actions;
import songscribe.ui.component.score.GraceGlissandoPreviewOverlay;
import songscribe.ui.component.score.InsertionMarkerOverlay;
import songscribe.ui.component.score.LineOverlayComponent;
import songscribe.ui.component.score.PreviewElementOverlay;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;
import static songscribe.e2e.PixelCapture.inkBounds;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;
import static songscribe.e2e.ScoreDriver.MIDDLE_STAFF_LINE;

/**
 * What lies over a line while the pointer moves, namely the preview element, the glissando to the
 * host that a grace note waits for, and the insertion marker of a paste, is painted in the preview
 * color at its place. Its ink reaches each edge of its component, so none of the ink is cut off.
 */
class LineOverlayTest extends E2ETest {

    private static final SongFixture SONG = SongFixture.THREE_NOTES;

    /** Not the middle line, so that the glissando from a grace note there has a slope. */
    private static final StaffPosition HOST_STAFF_POSITION = new StaffPosition(2);

    /** The pad of an overlay, and the rounding of its bounds and of its ink to whole pixels. */
    private static final int MAX_EDGE_GAP_VIEW_PX = 3;

    @Test
    void testThePreviewElementIsPaintedOverTheNoteUnderThePointer() {
        score.loadFixture(SONG);
        score.selectDuration(Actions.QUARTER_NOTE_ACTION);

        for (var place : List.of(Place.FIRST_NOTE, Place.BARE_NOTE)) {
            var point = score.elementScreenPoint(SONG.at(place));
            moveTo(point);

            assertThat(paintedBoundsOf(PreviewElementOverlay.class).contains(point))
                .as("the preview is over the note at " + place).isTrue();
        }
    }

    @Test
    void testTheGlissandoToTheWaitedForHostIsPaintedPastTheGraceNote() {
        score.newSong();
        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        app.clickAt(score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));
        assertThat(score.isGraceEntryInProgress()).as("the grace note waits for its host").isTrue();

        moveTo(score.insertionPoint(FIRST_LINE, HOST_STAFF_POSITION));

        var graceNote = score.elementScreenPoint(new ElementLocation(FIRST_LINE, 0));
        var glissando = paintedBoundsOf(GraceGlissandoPreviewOverlay.class);
        var host = paintedBoundsOf(PreviewElementOverlay.class);
        assertThat(glissando.getMinX()).as("the glissando starts past the grace note").isGreaterThan(graceNote.x);
        assertThat(glissando.getCenterX()).as("the glissando leads to the host").isLessThan(host.getCenterX());
    }

    @Test
    void testTheMarkerOfAPasteIsPaintedInTheGapUnderThePointer() {
        score.loadFixture(SONG);
        score.copyWithShortcut(SONG.at(Place.FIRST_NOTE));

        try {
            score.startPaste();
            moveTo(score.insertionPointBefore(SONG.at(Place.BARE_NOTE), MIDDLE_STAFF_LINE));

            var marker = paintedBoundsOf(InsertionMarkerOverlay.class);
            assertThat(marker.getCenterX())
                .as("the marker is in front of the note that the pointer is in front of")
                .isBetween(
                    (double) score.elementScreenPoint(SONG.at(Place.SECOND_NOTE)).x,
                    (double) score.elementScreenPoint(SONG.at(Place.BARE_NOTE)).x);
        } finally {
            score.cancelPendingPlacement();
        }

        assertThat(app.showingComponentsOf(InsertionMarkerOverlay.class)).as("no marker shows after Escape").isEmpty();
    }

    private void moveTo(Point screenPoint) {
        app.robot().moveMouse(screenPoint);
        app.pause();
    }

    /** The bounds on the screen of the one overlay of {@code type} that shows, once its pixels are checked. */
    private Rectangle paintedBoundsOf(Class<? extends LineOverlayComponent> type) {
        var showing = app.showingComponentsOf(type);
        assertThat(showing).as("one " + type.getSimpleName() + " shows").hasSize(1);
        var overlay = showing.iterator().next();

        var image = capture(overlay);
        var whole = new Rectangle(image.getWidth(), image.getHeight());
        assertThat(containsColor(image, whole, ScoreColors.getPreviewElementColor()))
            .as("the overlay is painted in the preview color").isTrue();

        var ink = inkBounds(image);
        assertThat(List.of(
            ink.x,
            ink.y,
            whole.width - ink.x - ink.width,
            whole.height - ink.y - ink.height))
            .as("the ink reaches the left, top, right and bottom edge of its component")
            .allSatisfy(gap -> assertThat(gap).isLessThanOrEqualTo(MAX_EDGE_GAP_VIEW_PX));

        return AppDriver.readOnEventThread(() -> new Rectangle(overlay.getLocationOnScreen(), overlay.getSize()));
    }
}
