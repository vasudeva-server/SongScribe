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
import java.awt.event.KeyEvent;
import java.util.List;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.dom.ArticulationType;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.component.score.GraceGlissandoPreviewOverlay;
import songscribe.ui.component.score.InsertionMarkerOverlay;
import songscribe.ui.component.score.LineOverlayComponent;
import songscribe.ui.component.score.PreviewElementOverlay;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.e2e.PixelCapture.captureWithMargin;
import static songscribe.e2e.PixelCapture.containsColor;
import static songscribe.e2e.PixelCapture.inkBounds;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;
import static songscribe.e2e.ScoreDriver.MIDDLE_STAFF_LINE;

/**
 * What lies over a line while the pointer moves, namely the preview element, the glissando to the
 * host that a grace note waits for, and the insertion marker of a paste, is painted in the preview
 * color at its place. Its component covers all of its ink, so none of the ink is cut off.
 */
class LineOverlayTest extends E2ETest {

    private static final SongFixture SONG = SongFixture.THREE_NOTES;

    /**
     * A note there has its stem up, so its flag stands right of the head, and the glissando to it from a
     * grace note on the middle line runs downward.
     */
    private static final StaffPosition BELOW_MIDDLE_LINE = new StaffPosition(2);

    /** Wide enough to show ink that an overlay paints outside its size. */
    private static final int CAPTURE_MARGIN_VIEW_PX = 50;

    /** How far two edges of one mark can differ, as each is rounded to pixels on its own. */
    private static final int PIXEL_ROUNDING_PX = 2;

    private final HitRegionDriver hitRegions = new HitRegionDriver(score);

    @Test
    void testThePreviewElementIsPaintedOverTheNoteUnderThePointer() {
        score.loadFixture(SONG);
        score.selectDuration(AppDriver.actions().quarterNoteAction);

        for (var place : List.of(Place.FIRST_NOTE, Place.BARE_NOTE)) {
            var point = score.elementScreenPoint(SONG.at(place));
            moveTo(point);

            assertThat(paintedBoundsOf(PreviewElementOverlay.class))
                .as("the preview is over the note at " + place)
                .matches(bounds -> bounds.contains(point), "contains " + point);
        }
    }

    @Test
    void testThePreviewOfAnEighthNoteCarriesItsFlag() {
        score.newSong();
        var pointer = score.insertionPoint(FIRST_LINE, BELOW_MIDDLE_LINE);
        score.selectDuration(AppDriver.actions().quarterNoteAction);
        moveTo(pointer);
        var quarter = paintedBoundsOf(PreviewElementOverlay.class);

        score.selectDuration(AppDriver.actions().eighthNoteAction);
        moveTo(pointer);
        var eighth = paintedBoundsOf(PreviewElementOverlay.class);

        assertThat(eighth.getMaxX())
            .as("the flag of the eighth note reaches past the head of the quarter note")
            .isGreaterThan(quarter.getMaxX() + PIXEL_ROUNDING_PX);
    }

    @Test
    void testThePreviewArticulationsStandWhereTheInsertedNoteDrawsThem() {
        score.newSong();
        score.selectDuration(AppDriver.actions().quarterNoteAction);
        app.clickMenuItem(AppDriver.actions().accentAction);
        app.clickMenuItem(AppDriver.actions().staccatoAction);
        var pointer = score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE);
        moveTo(pointer);
        var preview = paintedBoundsOf(PreviewElementOverlay.class);

        app.clickAt(pointer);
        app.pause();

        var noteLocation = new ElementLocation(FIRST_LINE, 0);
        assertThat(AppDriver.readOnEventThread(
            () -> ((NoteElement) score.song().elementAt(noteLocation)).direction().isDown()))
            .as("the stem is down, so the accent is the topmost ink of the note").isTrue();

        var accent = hitRegions.boundsInLine(
            FIRST_LINE, hitRegions.articulationTarget(noteLocation, ArticulationType.ACCENT));
        var lineOrigin = AppDriver.readOnEventThread(
            () -> score.lineComponentOf(FIRST_LINE).getLocationOnScreen());
        // The accent raises the top of the line, which can move the staff down on the screen.
        var staffShiftPx = score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE).y - pointer.y;

        assertThat(preview.y + staffShiftPx)
            .as("the top of the preview accent is at the height of the inserted accent")
            .isCloseTo(lineOrigin.y + accent.y, within(PIXEL_ROUNDING_PX));
        assertThat(preview.width)
            .as("the preview accent, the widest mark of the preview, is not cut off")
            .isCloseTo(accent.width, within(PIXEL_ROUNDING_PX));
    }

    @Test
    void testTheGlissandoRunsFromTheGraceNoteToTheHost() {
        score.newSong();
        score.selectDuration(AppDriver.actions().graceEighthNoteAction);
        app.clickAt(score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();

        var pointer = score.insertionPoint(FIRST_LINE, BELOW_MIDDLE_LINE);
        moveTo(pointer);

        var graceNote = score.elementScreenPoint(new ElementLocation(FIRST_LINE, 0));
        var glissando = paintedBoundsOf(GraceGlissandoPreviewOverlay.class);
        var host = paintedBoundsOf(PreviewElementOverlay.class);
        assertThat(glissando.getMinX()).as("the glissando starts past the grace note").isGreaterThan(graceNote.x);
        assertThat(glissando.getMaxX())
            .as("the glissando ends nearer to the host than to the grace note, and not past the host")
            .isBetween((graceNote.x + host.getCenterX()) / 2, host.getCenterX());
        assertThat(glissando.getMaxY())
            .as("the glissando descends toward the pointer")
            .isGreaterThan((graceNote.y + pointer.y) / 2.0);
    }

    @Test
    void testTheMarkerOfAPasteIsPaintedInTheGapUnderThePointer() {
        score.loadFixture(SONG);
        score.copyWithShortcut(SONG.at(Place.FIRST_NOTE));

        try {
            startPasteWithPointerInGap();

            var marker = paintedBoundsOf(InsertionMarkerOverlay.class);
            assertThat(marker.getCenterX())
                .as("the marker is in front of the note that the pointer is in front of")
                .isBetween(
                    (double) score.elementScreenPoint(SONG.at(Place.SECOND_NOTE)).x,
                    (double) score.elementScreenPoint(SONG.at(Place.BARE_NOTE)).x);
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testAPasteStartedWithThePointerAtRestShowsItsMarkerThere() {
        score.loadFixture(SONG);
        score.copyWithShortcut(SONG.at(Place.FIRST_NOTE));
        moveTo(score.insertionPointBefore(SONG.at(Place.BARE_NOTE), MIDDLE_STAFF_LINE));

        try {
            score.startPaste();

            assertThat(app.showingComponentsOf(InsertionMarkerOverlay.class))
                .as("one marker shows with no move of the pointer").hasSize(1);
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testEscapeRemovesTheMarkerOfAPaste() {
        score.loadFixture(SONG);
        score.copyWithShortcut(SONG.at(Place.FIRST_NOTE));

        try {
            startPasteWithPointerInGap();
            assertThat(app.showingComponentsOf(InsertionMarkerOverlay.class)).as("one marker shows").hasSize(1);

            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));

            assertThat(app.showingComponentsOf(InsertionMarkerOverlay.class))
                .as("no marker shows after Escape").isEmpty();
        } finally {
            score.cancelPendingPlacement();
        }
    }

    /** Starts a paste and moves the pointer to the gap in front of the bare note. */
    private void startPasteWithPointerInGap() {
        score.startPaste();
        moveTo(score.insertionPointBefore(SONG.at(Place.BARE_NOTE), MIDDLE_STAFF_LINE));
    }

    private void moveTo(Point screenPoint) {
        app.robot().moveMouse(screenPoint);
        app.pause();
    }

    /** Where the ink of the one overlay of {@code type} that shows is on the screen, once its pixels are checked. */
    private Rectangle paintedBoundsOf(Class<? extends LineOverlayComponent> type) {
        var showing = app.showingComponentsOf(type);
        assertThat(showing).as("one " + type.getSimpleName() + " shows (" + score.describePreview() + ")").hasSize(1);
        var overlay = showing.iterator().next();

        var image = captureWithMargin(overlay, CAPTURE_MARGIN_VIEW_PX);
        var whole = new Rectangle(image.getWidth(), image.getHeight());
        assertThat(containsColor(image, whole, ScoreColors.getPreviewElementColor()))
            .as("the overlay is painted in the preview color").isTrue();

        var ink = inkBounds(image);
        ink.translate(-CAPTURE_MARGIN_VIEW_PX, -CAPTURE_MARGIN_VIEW_PX);

        var overlayOnScreen = AppDriver.readOnEventThread(
            () -> new Rectangle(overlay.getLocationOnScreen(), overlay.getSize()));
        ink.translate(overlayOnScreen.x, overlayOnScreen.y);
        assertThat(overlayOnScreen.contains(ink))
            .as("the overlay at " + overlayOnScreen + " covers all of its ink at " + ink).isTrue();

        return ink;
    }
}
