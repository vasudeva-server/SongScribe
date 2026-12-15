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

import java.util.Objects;

import org.junit.jupiter.api.Test;

import songscribe.dom.ElementType;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.hit.HitTarget;
import songscribe.ui.action.Actions;
import songscribe.ui.component.score.PreviewElementManager.PreviewHover;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * After a change of the song, the preview element stands where the pointer is on the new layout,
 * although the mouse does not move after the click that makes the change.
 */
class PreviewAfterSongChangeTest extends E2ETest {

    private static final int FIRST_LINE = ScoreDriver.FIRST_LINE;

    private static final int SECOND_LINE = 1;

    private static final int THIRD_LINE = 2;

    /** How far right of the usual insertion point a click lands, so that the new note is not under it. */
    private static final int CLEAR_OF_NEW_NOTE_X_VIEW_PX = 60;

    /**
     * How far below the highest staff position a click on the third line lands. That position is the
     * top pixel of a line with no high note, and the height of the line above, which rounds up, can
     * cover it. The click still enters a note at the highest position.
     */
    private static final int CLEAR_OF_LINE_ABOVE_Y_VIEW_PX = 1;

    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testAfterAnInsertionInAGapThePreviewStaysInThatGap() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var firstNote = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        var gapIndex = firstNote.elementIndex() + 1;

        score.selectBarline(ElementType.SINGLE_BARLINE);
        app.clickAt(score.insertionPointAfter(firstNote, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementsOf(FIRST_LINE).get(gapIndex).getType())
            .as("the click enters a barline in the gap")
            .isEqualTo(ElementType.SINGLE_BARLINE);
        var hover = requirePreviewHover();
        assertThat(hover.insertionIndex()).as("the preview stays after the first note").isEqualTo(gapIndex);
        assertThat(hover.overElementX()).as("the pointer is over no element").isFalse();
    }

    @Test
    void testAfterAnAppendThePreviewIsOverTheNewNote() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var newNoteIndex = score.elementCount(FIRST_LINE);

        score.buildNotes(Actions.QUARTER_NOTE_ACTION, ScoreDriver.MIDDLE_STAFF_LINE);

        assertOneElementEntered(FIRST_LINE, newNoteIndex);
        var hover = requirePreviewHover();
        assertThat(hover.insertionIndex()).as("the preview is at the new note").isEqualTo(newNoteIndex);
        assertThat(hover.overElementX()).as("the pointer is over the new note").isTrue();
    }

    @Test
    void testAnUndoPlacesThePreviewAgain() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        var point = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
        point.translate(CLEAR_OF_NEW_NOTE_X_VIEW_PX, 0);
        app.clickAt(point);
        assertOneElementEntered(FIRST_LINE, notesBefore);

        undo.undo();

        assertThat(score.elementCount(FIRST_LINE)).as("Undo removes the note").isEqualTo(notesBefore);
        assertThat(requirePreviewHover().insertionIndex())
            .as("the preview is after the last note that is left")
            .isEqualTo(notesBefore);
    }

    @Test
    void testANoteThatPushesTheStaffDownTakesThePreviewOffTheStaff() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        app.clickAt(hitRegions.screenPointOf(FIRST_LINE, new HitTarget.SongTempo()));

        assertOneElementEntered(FIRST_LINE, notesBefore);
        assertThat(score.previewHover())
            .as("the staff moved down, and the pointer is now above the highest position")
            .isNull();
    }

    @Test
    void testANoteThatRaisesTheTopOfALowerLineLeavesThePreviewOnIt() {
        score.loadFixture(SongFixture.MANY_LINES);
        var newNoteIndex = score.elementCount(SECOND_LINE);
        var thirdLineCount = score.elementCount(THIRD_LINE);

        // The room that this note needs also holds the next one, so the second staff stays in place.
        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        var pointOnThirdLine = score.insertionPoint(THIRD_LINE, StaffPosition.MIN);
        pointOnThirdLine.translate(0, CLEAR_OF_LINE_ABOVE_Y_VIEW_PX);
        app.clickAt(pointOnThirdLine);
        assertOneElementEntered(THIRD_LINE, thirdLineCount);
        score.buildNotes(SECOND_LINE, Actions.QUARTER_NOTE_ACTION, StaffPosition.MIN);

        assertOneElementEntered(SECOND_LINE, newNoteIndex);
        var hover = requirePreviewHover();
        assertThat(hover.line()).as("the preview is on the second line").isSameAs(score.lineComponentOf(SECOND_LINE));
        assertThat(hover.staffPosition()).as("the preview keeps the position of the click").isEqualTo(StaffPosition.MIN);
        assertThat(hover.insertionIndex()).as("the preview is at the new note").isEqualTo(newNoteIndex);
        assertThat(hover.overElementX()).as("the pointer is over the new note").isTrue();
    }

    private void assertOneElementEntered(int lineIndex, int countBefore) {
        assertThat(score.elementCount(lineIndex)).as("the click enters one element").isEqualTo(countBefore + 1);
    }

    private PreviewHover requirePreviewHover() {
        var hover = score.previewHover();
        assertThat(hover).as("a line shows the preview").isNotNull();

        return Objects.requireNonNull(hover);
    }
}
