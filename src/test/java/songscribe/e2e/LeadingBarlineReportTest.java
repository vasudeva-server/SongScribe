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

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.dom.ElementType;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A barline left first in a line is removed by the song, and the Messages panel tells the user.
 * One Undo restores it.
 */
class LeadingBarlineReportTest extends E2ETest {

    private static final int LINE = ScoreDriver.FIRST_LINE;

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testABarlineLeftFirstIsRemovedAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
        var before = elementTypes();
        assertThat(before.get(SongFixture.BARLINE_BETWEEN_NOTES.at(Place.BARLINE).elementIndex()))
            .isEqualTo(ElementType.SINGLE_BARLINE);

        score.selectNote(SongFixture.BARLINE_BETWEEN_NOTES.at(Place.FIRST_NOTE));
        app.clickMenuItem(Actions.DELETE_ACTION);

        assertThat(elementTypes()).as("deleting the first note removes the barline left first")
            .containsExactly(ElementType.CROTCHET);
        assertThat(panel.changeRowCount()).as("the panel lists the removal").isEqualTo(1);
        assertThat(panel.findings()).as("the note that is left has a lyric, so there are no findings").isEmpty();

        app.clickMenuItem(Actions.UNDO_ACTION);

        assertThat(elementTypes()).as("one Undo restores the note and the barline").isEqualTo(before);
        assertThat(panel.changeRowCount()).as("the Undo leaves no change row").isZero();
    }

    private List<ElementType> elementTypes() {
        return AppDriver.readOnEventThread(() -> {
            var line = score.song().getLine(LINE);

            return IntStream.range(0, line.effectiveElementCount())
                .mapToObj(index -> line.getElement(index).getType())
                .toList();
        });
    }
}
