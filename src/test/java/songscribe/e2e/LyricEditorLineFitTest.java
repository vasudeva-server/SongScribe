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
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.layout.LyricConnectorLayout;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A syllable and a hyphen on a line's last note, where the line has little room left. When the
 * line can close up, a hyphen shows after the syllable inside the staff. When it cannot,
 * committing the syllable shows the alert, keeps the line as it was and leaves the editor open.
 */
class LyricEditorLineFitTest extends LyricEditorE2ETest {

    private static final int LINE = 0;

    private static final int NEXT_LINE = 1;

    private static final int LAST_OF_TWO = 1;

    private static final String WIDEST_LETTER = "W";

    /**
     * A full first line whose last note has no lyric, and a second line whose one note holds
     * {@code ing}.
     */
    private static final String LONG_LAST_SYLLABLE_FIXTURE = "long-last-syllable";

    /** Reaches almost to the end of the staff on the fixture's last note. */
    private static final String LONG_SYLLABLE = "swell";

    @Test
    void testALongSyllableOnALinesLastNoteClosesTheLineUpSoAHyphenShowsInsideTheStaff() {
        loadFixture(LONG_LAST_SYLLABLE_FIXTURE);
        var lastNote = Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(LINE).elementCount() - 1));
        var lastNoteXSsBefore = elementXSs(LINE, lastNote);

        openLyricEditorOn(LINE, lastNote);
        type(LONG_SYLLABLE);
        typeExpectingNoAlert('-');
        assertEditorOn(NEXT_LINE, 0, "the hyphen fits, so the editor moves on to the next line's first note");
        closeEditor();

        assertThat(elementXSs(LINE, lastNote))
            .as("the line closes up: the last note moves left to make room for the syllable and its hyphen")
            .isLessThan(lastNoteXSsBefore);

        var layout = freshLayoutOf(LINE);
        var lineWidthSs = Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLineWidthSs().value()));
        var hyphenWidthSs = Objects.requireNonNull(
            GuiActionRunner.execute(() -> scoreView().getLyricRenderMetrics().hyphenWidthSs()));
        assertThat(layout.overflowsStaffWidth()).as("the line closes up to fit inside the staff").isFalse();
        assertThat(layout.getLyricConnectors())
            .as("at least one hyphen shows after the syllable, inside the staff")
            .anySatisfy(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.HYPHEN);
                assertThat(connector.sourceElementIndex()).isEqualTo(lastNote);
                assertThat(connector.endXSs()).isLessThanOrEqualTo(lineWidthSs);
                assertThat(connector.endXSs() - connector.startXSs()).isGreaterThanOrEqualTo(hyphenWidthSs);
            });
    }

    @Test
    void testASyllableTheLineCannotHoldShowsTheAlertAndLeavesTheEditorOpen() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        addLineAtEnd();
        buildNotes(NEXT_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);

        var syllable = syllableWiderThanHalfTheStaff();
        openLyricEditorOn(LINE, 0);
        paste(syllable);
        type(" ");
        assertEditorOn(LINE, LAST_OF_TWO, "one syllable wider than half the staff fits, and Space moves on");
        var before = notationOf(LINE);

        paste(syllable);
        var dialog = awaitDialog(() -> typeNow('-'), Strings.get(Strings.ALERT_TITLE_LINE_TOO_FULL));
        var optionPane = dialog.optionPane();
        optionPane.requireMessage(Strings.get(Strings.ERROR_LINE_FULL_LYRIC));
        optionPane.okButton().click();
        robot.waitForIdle();
        pause();

        assertEditorOn(LINE, LAST_OF_TWO, "the editor stays open on the note");
        assertThat(notationOf(LINE)).as("the refused syllable leaves the line's lyrics as they were").isEqualTo(before);
        closeEditor();
    }

    /**
     * The element's x in a fresh layout of its line. The element is read again on each call,
     * because a lyric edit can replace it.
     */
    private double elementXSs(int lineIndex, int elementIndex) {
        var layout = freshLayoutOf(lineIndex);

        return Objects.requireNonNull(GuiActionRunner.execute(() ->
            layout.requireElementColumn(song().getLine(lineIndex).getElement(elementIndex)).getXSs()));
    }

    /**
     * Queues the key on the event thread, because a key that opens the modal alert holds that
     * thread, and asserts that no alert shows. An alert that does show is closed first, so that no
     * dialog stays open for the next class.
     */
    private void typeExpectingNoAlert(char character) {
        SwingUtilities.invokeLater(() -> typeNow(character));
        robot.waitForIdle();
        pause();

        var alerts = robot.finder().findAll(showingDialogTitled(Strings.get(Strings.ALERT_TITLE_LINE_TOO_FULL)));
        alerts.forEach(alert -> new DialogFixture(robot, alert).optionPane().okButton().click());
        assertThat(alerts).as("'" + character + "' shows no alert that the line is too full").isEmpty();
    }

    private void paste(String syllable) {
        GuiActionRunner.execute(() -> activeEditor().replaceSelection(syllable));
        assertThat(GuiActionRunner.execute(() -> activeEditor().getText()))
            .as("the editor takes the whole pasted syllable")
            .isEqualTo(syllable);
    }

    /**
     * The shortest run of the widest letter that is wider than half the staff, so a line holds one
     * and never two. No syllable the editor takes is wider than the whole staff.
     */
    private String syllableWiderThanHalfTheStaff() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var metrics = scoreView().getLyricRenderMetrics();
            var halfStaffWidthSs = song().getLineWidthSs().value() / 2;
            var syllable = WIDEST_LETTER;

            while (metrics.lyricBoxWidthSs(syllable) <= halfStaffWidthSs) {
                syllable += WIDEST_LETTER;
            }

            return syllable;
        }));
    }
}
