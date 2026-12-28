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

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.dom.TupletGrade;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The toolbar actions follow the selection: each is enabled for the elements that are selected now,
 * and the duration that the user chose comes back when a selection goes. A fermata is not offered
 * on a note of a tuplet. A mark that the line has no room for is refused, and the song stays as it
 * was.
 */
class SelectionActionStatesTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testAnAccidentalIsEnabledForANoteSelectedAfterARest() {
        var fixture = SongFixture.REST_AND_HALF_NOTES;
        score.loadFixture(fixture);

        score.selectNote(fixture.at(SongFixture.Place.REST));
        assertThat(app.isEnabled(AppDriver.actions().sharpAction)).as("the sharp is enabled for the rest").isFalse();

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));
        assertThat(app.isEnabled(AppDriver.actions().sharpAction)).as("the sharp is enabled for the note").isTrue();
    }

    @Test
    void testTheChosenDurationComesBackWhenASelectedEmptyLineIsDeselected() {
        score.loadFixture(SongFixture.THREE_EMPTY_LINES);
        score.selectDuration(AppDriver.actions().eighthNoteAction);

        score.selectLine(ScoreDriver.FIRST_LINE);
        assertThat(isEighthNoteChosen()).as("no duration is chosen while the line is selected").isFalse();

        score.deselectAll();
        assertThat(isEighthNoteChosen()).as("the eighth note is chosen again").isTrue();
    }

    @Test
    void testARefusedDotLeavesItsCheckMarkShowingWhatTheSelectedNotesHave() {
        var fixture = SongFixture.FULL_LINE;
        score.loadFixture(fixture);
        score.selectNote(fixture.at(SongFixture.Place.FIRST_NOTE));
        app.clickMenuItem(AppDriver.actions().selectAllElementsAction);
        assertThat(app.isEnabled(AppDriver.actions().doubleDotAction)).as("the double dot is enabled for the notes").isTrue();

        dialogs.dismissAlert(dialogs.awaitAlertFromMenu(AppDriver.actions().doubleDotAction));
        app.pause();

        assertThat(app.isMenuItemChecked(AppDriver.actions().doubleDotAction))
            .as("the double dot is lit after the refusal")
            .isFalse();
        assertThat(undo.isModified()).as("the refusal leaves an undo step").isFalse();
    }

    @Test
    void testAFallOnALineWithNoRoomForItShowsAnAlertAndAddsNothing() {
        var fixture = SongFixture.OVERFULL_LINE;
        score.loadFixture(fixture);
        dialogs.dismissOverflowWarning();
        score.selectNote(fixture.at(SongFixture.Place.FIRST_NOTE));

        var optionPane = dialogs.awaitAlertFromMenu(AppDriver.actions().fallAction);
        optionPane.requireMessage(Strings.get(Strings.ERROR_LINE_FULL_FALL));
        dialogs.dismissAlert(optionPane);
        app.pause();

        assertThat(hasFall(fixture.at(SongFixture.Place.FIRST_NOTE))).as("the refused fall is added").isFalse();
        assertThat(undo.isModified()).as("the refusal leaves an undo step").isFalse();
    }

    @Test
    void testTheFermataIsDisabledInsideANewTripletAndEnabledAgainAfterUndo() {
        var fixture = SongFixture.DECORATED_NOTES;
        score.loadFixture(fixture);
        var fermataNote = fixture.at(SongFixture.Place.FERMATA_NOTE);
        var triplet = AppDriver.actions().tupletAction(TupletGrade.TRIPLET);
        score.selectRange(fermataNote, fixture.at(SongFixture.Place.FALL_NOTE));

        app.fillMenu(Strings.get(Strings.MENU_NOTATION_TUPLET));
        app.clickMenuItem(triplet);

        score.selectNote(fermataNote);
        assertThat(app.isEnabled(AppDriver.actions().fermataAction)).as("the fermata inside a triplet").isFalse();

        undo.undo();

        score.selectNote(fermataNote);
        assertThat(app.isEnabled(AppDriver.actions().fermataAction)).as("the fermata outside a tuplet").isTrue();
    }

    private boolean hasFall(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> ((NoteElement) score.song().elementAt(location)).hasFall());
    }

    private static boolean isEighthNoteChosen() {
        return AppDriver.readOnEventThread(AppDriver.actions().eighthNoteAction::isSelected);
    }
}
