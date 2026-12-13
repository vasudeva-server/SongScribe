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

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementType;
import songscribe.report.ReportRow.ChangeRow;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;

/**
 * An attachment that its element cannot hold is taken, and the Messages panel tells the user: on
 * an edit that turns its note into a barline, and on the load of an old file. Which element holds
 * which attachment is unit-tested.
 */
class AttachmentNotHeldReportTest extends E2ETest {

    /**
     * An old-format file of one line: a tempo change stands on a barline, and a fermata on a
     * breath mark.
     */
    private static final String MISPLACED_ATTACHMENTS = "attachments-on-bar-and-breath-mark";

    /** The song whose second note holds a fermata and a tempo change. */
    private static final String FERMATA_AND_TEMPO_CHANGE = "fermata-and-tempo-change-on-second-note";

    /** The note of {@value #FERMATA_AND_TEMPO_CHANGE} that holds the marks. */
    private static final int DECORATED_INDEX = 1;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final MessagesPanelDriver messages = new MessagesPanelDriver(score);
    private final UndoDriver undo = new UndoDriver(app, score);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testANoteThatBecomesABarlineLosesItsMarksAndOneUndoRestoresThem() {
        score.loadFixture(FERMATA_AND_TEMPO_CHANGE);
        var tempoChange = attachments.valueAt(TEMPO_CHANGE, DECORATED_INDEX);
        assertThat(tempoChange).as("the note holds a tempo change").isNotNull();

        score.enterEditMode();
        score.selectDuration(ScoreDriver.actionFor(Actions.BARLINE_ACTIONS, ElementType.SINGLE_BARLINE));
        score.performLayout(ScoreDriver.FIRST_LINE);
        app.clickAt(score.noteScreenPosition(ScoreDriver.FIRST_LINE, DECORATED_INDEX));

        assertThat(decoratedType()).as("the note becomes a barline").isEqualTo(ElementType.SINGLE_BARLINE);
        assertThat(messages.changeRows()).containsExactlyInAnyOrder(
            firstLineRow(Strings.REPORT_FERMATAS_REMOVED, Strings.REPORT_REASON_BAR_CANNOT_HOLD),
            firstLineRow(Strings.REPORT_TEMPO_CHANGES_REMOVED, Strings.REPORT_REASON_BAR_CANNOT_HOLD));

        undo.undo();

        assertThat(decoratedType()).as("one Undo restores the note").isEqualTo(ElementType.CROTCHET);
        assertThat(attachments.valueAt(TEMPO_CHANGE, DECORATED_INDEX)).as("one Undo restores the tempo change")
            .isEqualTo(tempoChange);
        assertThat(hasFermata()).as("one Undo restores the fermata").isTrue();
    }

    @Test
    void testOpeningAnOldFileListsTheMarksThatTheLoadTook() throws Exception {
        score.newSong();

        app.openFile(Fixtures.legacyFile(MISPLACED_ATTACHMENTS));

        assertThat(MessagesPanelDriver.isMessagesPanelVisible()).as("opening the file shows the panel").isTrue();
        assertThat(messages.changeRows()).containsExactlyInAnyOrder(
            firstLineRow(Strings.REPORT_TEMPO_CHANGES_REMOVED, Strings.REPORT_REASON_DAMAGED_WRONG_ELEMENT),
            firstLineRow(Strings.REPORT_FERMATAS_REMOVED, Strings.REPORT_REASON_DAMAGED_WRONG_ELEMENT));
    }

    private static ChangeRow firstLineRow(String headingKey, String reasonKey) {
        return new ChangeRow(
            Strings.get(headingKey),
            Strings.get(Strings.REPORT_LOCATION_LINE, ScoreDriver.FIRST_LINE + 1),
            Strings.get(reasonKey));
    }

    private ElementType decoratedType() {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> score.song().getLine(ScoreDriver.FIRST_LINE).getElement(DECORATED_INDEX).getType()));
    }

    private boolean hasFermata() {
        return Boolean.TRUE.equals(GuiActionRunner.execute(
            () -> score.song().getLine(ScoreDriver.FIRST_LINE).getElement(DECORATED_INDEX)
                .findAttachment(AttachmentKind.FERMATA) != null));
    }
}
