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
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.dom.TupletGrade;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The toolbar actions follow the selection: each is enabled for the elements that are selected now,
 * and the duration that the user chose comes back when a selection goes. A fermata is not offered
 * on a note of a tuplet, and a new tuplet removes the fermata that it covers.
 */
class SelectionActionStatesTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testAnAccidentalIsEnabledForANoteSelectedAfterARest() {
        var fixture = SongFixture.REST_AND_HALF_NOTES;
        score.loadFixture(fixture);

        score.selectNote(fixture.at(SongFixture.Place.REST));
        assertThat(app.isEnabled(Actions.SHARP_ACTION)).as("the sharp is enabled for the rest").isFalse();

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));
        assertThat(app.isEnabled(Actions.SHARP_ACTION)).as("the sharp is enabled for the note").isTrue();
    }

    @Test
    void testTheChosenDurationComesBackWhenASelectedEmptyLineIsDeselected() {
        score.loadFixture(SongFixture.THREE_EMPTY_LINES);
        score.selectDuration(Actions.EIGHTH_NOTE_ACTION);

        score.selectLine(ScoreDriver.FIRST_LINE);
        assertThat(isEighthNoteChosen()).as("no duration is chosen while the line is selected").isFalse();

        score.deselectAll();
        assertThat(isEighthNoteChosen()).as("the eighth note is chosen again").isTrue();
    }

    @Test
    void testARefusedDotLeavesItsButtonShowingWhatTheSelectedNotesHave() {
        var fixture = SongFixture.FULL_LINE;
        score.loadFixture(fixture);
        score.selectNote(fixture.at(SongFixture.Place.FIRST_NOTE));
        app.clickMenuItem(Actions.SELECT_ALL_ELEMENTS_ACTION);
        assertThat(app.isEnabled(Actions.DOUBLE_DOT_ACTION)).as("the double dot is enabled for the notes").isTrue();

        dialogs.dismissAlert(dialogs.awaitAlertFromMenu(Actions.DOUBLE_DOT_ACTION));
        app.pause();

        assertThat(app.isMenuItemChecked(Actions.DOUBLE_DOT_ACTION))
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

        var optionPane = dialogs.awaitAlertFromMenu(Actions.FALL_ACTION);
        optionPane.requireMessage(Strings.get(Strings.ERROR_LINE_FULL_FALL));
        dialogs.dismissAlert(optionPane);
        app.pause();

        assertThat(hasFall(fixture.at(SongFixture.Place.FIRST_NOTE))).as("the refused fall is added").isFalse();
        assertThat(undo.isModified()).as("the refusal leaves an undo step").isFalse();
    }

    @Test
    void testATripletOverAFermataRemovesItDisablesTheFermataAndOneUndoRestoresIt() {
        var fixture = SongFixture.DECORATED_NOTES;
        score.loadFixture(fixture);
        var fermataNote = fixture.at(SongFixture.Place.FERMATA_NOTE);
        var triplet = Actions.TUPLET_ACTIONS.stream()
            .filter(action -> action.getGrade() == TupletGrade.TRIPLET)
            .findFirst()
            .orElseThrow();
        score.selectRange(fermataNote, fixture.at(SongFixture.Place.FALL_NOTE));

        app.fillMenu(Strings.get(Strings.MENU_NOTATION_TUPLET));
        app.clickMenuItem(triplet);

        assertThat(hasFermata(fermataNote)).as("the new triplet removes the fermata").isFalse();
        score.selectNote(fermataNote);
        assertThat(app.isEnabled(Actions.FERMATA_ACTION)).as("the fermata inside a triplet").isFalse();

        undo.undo();

        assertThat(hasFermata(fermataNote)).as("one Undo restores the fermata").isTrue();
        score.selectNote(fermataNote);
        assertThat(app.isEnabled(Actions.FERMATA_ACTION)).as("the fermata outside a tuplet").isTrue();
    }

    private boolean hasFermata(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> score.song().elementAt(location)
            .findAttachment(AttachmentKind.FERMATA) != null);
    }

    private boolean hasFall(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> ((NoteElement) score.song().elementAt(location)).hasFall());
    }

    private static boolean isEighthNoteChosen() {
        return AppDriver.readOnEventThread(Actions.EIGHTH_NOTE_ACTION::isSelected);
    }
}
