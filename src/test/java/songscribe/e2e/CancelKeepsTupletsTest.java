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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.Tuplet;
import songscribe.e2e.AttachmentDialogDriver.CarriedAttachment;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_BEAT_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_TEMPO_CHANGE;

/**
 * Cancel after a change, on the two dialogs that define a beat. Cancel changes nothing in the song,
 * so no triplet goes and the Messages panel gains no row.
 */
class CancelKeepsTupletsTest extends E2ETest {

    /** The two triplets of {@link SongFixture#LENIENT_TUPLETS}. */
    private static final int FIXTURE_TUPLETS = 2;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final MessagesPanelDriver messages = new MessagesPanelDriver(score);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

    static Stream<CarriedAttachment> beatDefiningCases() {
        return Stream.of(CARRIED_BEAT_CHANGE, CARRIED_TEMPO_CHANGE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beatDefiningCases")
    void testCancelAfterAChangeKeepsEveryTupletAndReportsNoChange(CarriedAttachment attachment) {
        score.loadFixture(attachment.fixture());
        messages.showMessagesPanel();
        var rows = messages.rowCount();

        var dialogCase = attachment.dialogCase();
        var dialog = attachments.openDialog(dialogCase, attachment.carrier());
        dialogCase.change().apply(dialog);
        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));

        assertUnchanged(rows, "Cancel after a change");
    }

    private void assertUnchanged(int rows, String route) {
        assertThat(tupletCount()).as(route + " keeps every triplet").isEqualTo(FIXTURE_TUPLETS);
        assertThat(messages.rowCount()).as(route + " adds no row to the Messages panel").isEqualTo(rows);
        assertThat(undo.canUndo()).as(route + " adds no undo step").isFalse();
    }

    private int tupletCount() {
        return AppDriver.readOnEventThread(() -> score.song().getLine(ScoreDriver.FIRST_LINE).spanRegistry().findSpans(Tuplet.class).size());
    }
}
