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

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.MarkDamage;
import songscribe.e2e.SongFixture.Place;
import songscribe.report.ReportRow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;

/**
 * An attachment that its element cannot hold is taken, and the Messages panel tells the user: on
 * an edit that turns its note into a barline, and on the load of an old file. Which element holds
 * which attachment is unit-tested.
 */
class AttachmentNotHeldReportTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final MessagesPanelDriver messages = new MessagesPanelDriver(score);
    private final UndoDriver undo = new UndoDriver(score);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testANoteThatBecomesABarlineLosesItsMarksAndOneUndoRestoresThem() {
        score.loadFixture(SongFixture.FERMATA_AND_TEMPO_CHANGE_ON_SECOND_NOTE);
        var markedNote = SongFixture.FERMATA_AND_TEMPO_CHANGE_ON_SECOND_NOTE.at(Place.MARKED_NOTE);
        var tempoChange = attachments.valueAt(TEMPO_CHANGE, markedNote);
        assertThat(tempoChange).as("the note holds a tempo change").isNotNull();

        score.enterEditMode();
        score.selectBarline(ElementType.SINGLE_BARLINE);
        app.clickAt(score.elementScreenPoint(markedNote));

        assertThat(typeAt(markedNote)).as("the note becomes a barline").isEqualTo(ElementType.SINGLE_BARLINE);
        assertThat(messages.changeRows()).extracting(ReportRow::heading, ReportRow::location, ReportRow::description)
            .containsExactlyInAnyOrder(
            firstLineRow(ChangeHeading.FERMATAS_REMOVED, ChangeReason.General.BAR_CANNOT_HOLD),
            firstLineRow(ChangeHeading.TEMPO_CHANGES_REMOVED, ChangeReason.General.BAR_CANNOT_HOLD));

        undo.undo();

        assertThat(typeAt(markedNote)).as("one Undo restores the note").isEqualTo(ElementType.CROTCHET);
        assertThat(attachments.valueAt(TEMPO_CHANGE, markedNote)).as("one Undo restores the tempo change")
            .isEqualTo(tempoChange);
        assertThat(hasFermata(markedNote)).as("one Undo restores the fermata").isTrue();
    }

    @Test
    void testOpeningAnOldFileListsTheMarksThatTheLoadTook() throws Exception {
        score.newSong();

        app.openFile(Fixtures.legacyFile(SongFixture.ATTACHMENTS_ON_BAR_AND_BREATH_MARK.fileName()));

        assertThat(messages.isMessagesPanelVisible()).as("opening the file shows the panel").isTrue();
        assertThat(messages.changeRows()).extracting(ReportRow::heading, ReportRow::location, ReportRow::description)
            .containsExactlyInAnyOrder(
            firstLineRow(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.WRONG_ELEMENT),
            firstLineRow(ChangeHeading.FERMATAS_REMOVED, MarkDamage.WRONG_ELEMENT));
    }

    private static Tuple firstLineRow(ChangeHeading heading, ChangeReason reason) {
        return tuple(heading.text(), Strings.get(Strings.REPORT_LOCATION_LINE, ScoreDriver.FIRST_LINE + 1),
            reason.text());
    }

    private ElementType typeAt(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> score.song().elementAt(location).getType());
    }

    private boolean hasFermata(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> score.song().elementAt(location)
                .findAttachment(AttachmentKind.FERMATA) != null);
    }
}
