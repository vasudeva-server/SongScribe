/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.e2e;

import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatUnit;
import songscribe.dom.ElementType;
import songscribe.dom.Tempo;
import songscribe.report.ReportRow.ChangeRow;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An attachment that its element cannot hold is taken, and the Messages panel tells the user: on
 * an edit that turns its note into a barline, and on the load of an old file. Which element holds
 * which attachment is unit-tested.
 */
class AttachmentNotHeldReportTest extends AttachmentDialogE2ETest {

    /**
     * An old-format file of one line: a tempo change stands on a barline, and a fermata on a
     * breath mark.
     */
    private static final String MISPLACED_ATTACHMENTS = "attachments-on-bar-and-breath-mark";

    /** Not the first note, where no tempo change can stand. */
    private static final int DECORATED_INDEX = 1;

    /** Not the song's own speed, which would make the tempo change redundant. */
    private static final int TEMPO_CHANGE_BPM = Tempo.DEFAULT.beatsPerMinute().value() / 2;

    @Test
    void testANoteThatBecomesABarlineLosesItsMarksAndOneUndoRestoresThem() {
        buildThreeNotes();
        selectNote(LINE, DECORATED_INDEX);
        clickAction(Actions.FERMATA_ACTION);
        addTempoChange(DECORATED_INDEX, BeatUnit.CROTCHET, TEMPO_CHANGE_BPM);
        var tempoChange = valueAt(TEMPO_CHANGE, DECORATED_INDEX);
        assertThat(tempoChange).as("the note holds a tempo change").isNotNull();
        assertThat(hasFermata()).as("the note holds a fermata").isTrue();

        enterEditMode();
        selectDuration(actionFor(Actions.BARLINE_ACTIONS, ElementType.SINGLE_BARLINE));
        performLayout(LINE);
        clickAt(noteScreenPosition(LINE, DECORATED_INDEX));

        assertThat(decoratedType()).as("the note becomes a barline").isEqualTo(ElementType.SINGLE_BARLINE);
        assertThat(changeRows()).containsExactlyInAnyOrder(
            firstLineRow(Strings.REPORT_FERMATAS_REMOVED, Strings.REPORT_REASON_BAR_CANNOT_HOLD),
            firstLineRow(Strings.REPORT_TEMPO_CHANGES_REMOVED, Strings.REPORT_REASON_BAR_CANNOT_HOLD));

        clickAction(Actions.UNDO_ACTION);

        assertThat(decoratedType()).as("one Undo restores the note").isEqualTo(ElementType.CROTCHET);
        assertThat(valueAt(TEMPO_CHANGE, DECORATED_INDEX)).as("one Undo restores the tempo change")
            .isEqualTo(tempoChange);
        assertThat(hasFermata()).as("one Undo restores the fermata").isTrue();
    }

    @Test
    void testOpeningAnOldFileListsTheMarksThatTheLoadTook() throws Exception {
        resetSong();

        openFile(Fixtures.legacyFile(MISPLACED_ATTACHMENTS));

        assertThat(isMessagesPanelVisible()).as("opening the file shows the panel").isTrue();
        assertThat(changeRows()).containsExactlyInAnyOrder(
            firstLineRow(Strings.REPORT_TEMPO_CHANGES_REMOVED, Strings.REPORT_REASON_BAR_CANNOT_HOLD),
            firstLineRow(Strings.REPORT_FERMATAS_REMOVED, Strings.REPORT_REASON_DAMAGED_WRONG_ELEMENT));
    }

    private static ChangeRow firstLineRow(String headingKey, String reasonKey) {
        return new ChangeRow(
            Strings.get(headingKey), Strings.get(Strings.REPORT_LOCATION_LINE, LINE + 1), Strings.get(reasonKey));
    }

    private ElementType decoratedType() {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> song().getLine(LINE).getElement(DECORATED_INDEX).getType()));
    }

    private boolean hasFermata() {
        return Boolean.TRUE.equals(GuiActionRunner.execute(
            () -> song().getLine(LINE).getElement(DECORATED_INDEX).findAttachment(AttachmentKind.FERMATA) != null));
    }
}
