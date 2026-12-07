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
import java.util.stream.Stream;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.Tuplet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cancel, and an OK after a change that is reverted, on the two dialogs that define a beat. The
 * fixture's triplets each hold a beat change or a tempo change after their anchor, so a load keeps
 * them and a strict re-validation drops them. Neither route changes the song, so no triplet goes
 * and the Messages panel gains no row.
 */
class UnchangedCommitKeepsTupletsTest extends AttachmentDialogE2ETest {

    /** The two triplets of {@value #LENIENT_TUPLETS}. */
    private static final int FIXTURE_TUPLETS = 2;

    static Stream<DialogCase> beatDefiningCases() {
        return Stream.of(BEAT_CHANGE, TEMPO_CHANGE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beatDefiningCases")
    void testCancelAndARevertedOkKeepEveryTupletAndReportNoChange(DialogCase dialogCase) {
        loadFixture(LENIENT_TUPLETS);
        showMessagesPanel();

        var rows = rowCount();
        assertThat(tupletCount()).as("the load keeps both triplets").isEqualTo(FIXTURE_TUPLETS);

        var cancelled = openDialog(dialogCase, dialogCase.carrierIndex());
        dialogCase.change().apply(cancelled);
        pressButton(cancelled, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
        assertUnchanged(rows, "Cancel after a change");

        var reverted = openDialog(dialogCase, dialogCase.carrierIndex());
        dialogCase.change().apply(reverted).run();
        pressButton(reverted, modifyLabel());
        assertUnchanged(rows, "OK after a change and its revert");
    }

    private void assertUnchanged(int rows, String route) {
        assertThat(tupletCount()).as(route + " keeps every triplet").isEqualTo(FIXTURE_TUPLETS);
        assertThat(rowCount()).as(route + " adds no row to the Messages panel").isEqualTo(rows);
        assertThat(canUndo()).as(route + " adds no undo step").isFalse();
    }

    private int tupletCount() {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> song().getLine(LINE).spanRegistry().findSpans(Tuplet.class).size()));
    }
}
