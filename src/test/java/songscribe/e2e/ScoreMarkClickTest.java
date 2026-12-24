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

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.Script;
import songscribe.e2e.SongFixture.Place;
import songscribe.hit.HitTarget;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;
import static songscribe.e2e.ScoreDriver.MIDDLE_STAFF_LINE;

/**
 * What a click or the pointer on a mark of the score does, for the marks that differ from an
 * ordinary decoration: a tie is drawn by two lines, a grace note's glissando refuses a selection,
 * and a lyric takes a click in note input.
 */
class ScoreMarkClickTest extends E2ETest {

    private static final int SECOND_LINE = FIRST_LINE + 1;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);

    @Test
    void testATieAcrossALineBreakSelectedFromOneHalfIsDrawnSelectedByBothLines() {
        score.loadFixture(SongFixture.TIE_ACROSS_LINE_BREAK);
        var tie = hitRegions.tieTarget(SongFixture.TIE_ACROSS_LINE_BREAK.at(Place.LAST_NOTE_OF_FIRST_LINE));

        hitRegions.selectDecoration(SECOND_LINE, tie);

        assertThat(hitRegions.selectedTarget()).as("the click selects the tie").isEqualTo(tie);
        assertThat(hasSelectionColor(FIRST_LINE)).as("the first line draws its half selected").isTrue();
        assertThat(hasSelectionColor(SECOND_LINE)).as("the second line draws its half selected").isTrue();

        score.deselectAll();

        assertThat(hasSelectionColor(FIRST_LINE)).as("nothing else of the first line has the color").isFalse();
        assertThat(hasSelectionColor(SECOND_LINE)).as("nothing else of the second line has the color").isFalse();
    }

    @Test
    void testAClickOnAFallDrawsItInTheSelectionColor() {
        score.loadFixture(SongFixture.DECORATED_NOTES);

        var fallNote = SongFixture.DECORATED_NOTES.at(Place.FALL_NOTE);
        var fall = hitRegions.slideTarget(fallNote);

        hitRegions.selectDecoration(FIRST_LINE, fall);

        assertThat(hitRegions.selectedTarget()).as("the click selects the fall").isEqualTo(fall);
        assertThat(hasSelectionColor(FIRST_LINE, hitRegions.fallBoundsInLine(fallNote)))
            .as("the fall's own box is drawn selected").isTrue();
    }

    @Test
    void testAClickOnAGraceNotesGlissandoWarnsAndSelectsNothing() {
        score.loadFixture(SongFixture.GRACE_PAIR);
        score.enterSelectMode();

        app.clickAt(hitRegions.screenPointOf(FIRST_LINE, new HitTarget.GraceGlissando()));

        var alert = dialogs.awaitAlert();
        assertThat(dialogs.messageOf(alert)).as("the alert gives the reason")
            .contains(Strings.get(Strings.WARNING_GRACE_GLISSANDO_NOT_SELECTABLE));
        alert.okButton().click();
        app.pause();

        assertThat(hitRegions.selectedTarget()).as("nothing is selected").isNull();
        assertThat(hasSelectionColor(FIRST_LINE)).as("nothing is drawn selected").isFalse();
    }

    @Test
    void testInNoteInputThePointerOverALyricShowsNoPreviewAndAClickSelectsTheLyric() {
        score.loadFixture(SongFixture.BELOW_STAFF_ANNOTATION);
        var elementsBefore = score.elementCount(FIRST_LINE);
        var lyric = hitRegions.lyricTarget(
            SongFixture.BELOW_STAFF_ANNOTATION.at(Place.FIRST_NOTE), Script.LATIN);
        score.enterEditMode();
        app.robot().moveMouse(score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));
        app.pause();
        assertThat(score.previewHover()).as("the staff shows the preview").isNotNull();

        var lyricPoint = hitRegions.screenPointOf(FIRST_LINE, lyric);
        app.robot().moveMouse(lyricPoint);
        app.pause();
        assertThat(score.previewHover()).as("the lyric shows no preview").isNull();

        app.clickAt(lyricPoint);
        assertThat(hitRegions.selectedTarget()).as("the click selects the lyric").isEqualTo(lyric);
        assertThat(score.elementCount(FIRST_LINE)).as("the click enters no note").isEqualTo(elementsBefore);
    }

    private boolean hasSelectionColor(int lineIndex) {
        var lineComponent = AppDriver.readOnEventThread(() -> score.lineComponentOf(lineIndex));
        var image = capture(lineComponent);

        return containsColor(
            image, new Rectangle(image.getWidth(), image.getHeight()), ScoreColors.getSelectionColor());
    }

    private boolean hasSelectionColor(int lineIndex, Rectangle boundsInLine) {
        var lineComponent = AppDriver.readOnEventThread(() -> score.lineComponentOf(lineIndex));

        return containsColor(capture(lineComponent), boundsInLine, ScoreColors.getSelectionColor());
    }
}
