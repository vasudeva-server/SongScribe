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
import javax.swing.JDialog;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.WindowFinder;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.ProvisionalInsertion;
import songscribe.dom.StaffElement;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The path from grace mode's host click to its refusal: a real click places a grace note, a
 * second click places a bare host at the same staff position, which would sound the grace note's
 * pitch, and grace mode shows the same-pitch error and leaves the song as it was. Which hosts
 * sound the grace note's pitch is unit-tested on {@link ProvisionalInsertion}.
 */
class GraceNoteSamePitchHostTest extends E2ETest {

    private static final int MIDDLE_STAFF_LINE = 0;

    private static final int DIALOG_TIMEOUT_MS = 10_000;

    @Test
    void testABareHostOnTheGraceNotesPitchIsRefusedWithTheSamePitchErrorAndLeavesNoStep() {
        resetSong();

        var before = lineElements();

        selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);
        clickAt(insertionPoint(0, MIDDLE_STAFF_LINE));
        performLayout(0);

        assertThat(lineElements())
            .as("the first click places the grace note")
            .anyMatch(element -> element.getType() == ElementType.GRACE_QUAVER)
            .hasSize(before.size() + 1);

        clickAt(insertionPoint(0, MIDDLE_STAFF_LINE));

        var dialog = WindowFinder.findDialog(new GenericTypeMatcher<JDialog>(JDialog.class) {
                @Override
                protected boolean isMatching(JDialog candidate) {
                    return candidate.isShowing()
                        && Strings.get(Strings.ALERT_TITLE_GRACE_NOTE_ERROR).equals(candidate.getTitle());
                }
            })
            .withTimeout(DIALOG_TIMEOUT_MS)
            .using(robot);

        var optionPane = dialog.optionPane();
        optionPane.requireMessage(Strings.get(Strings.ERROR_GRACE_NOTE_SAME_PITCH));
        optionPane.okButton().click();

        robot.waitForIdle();
        pause();

        assertThat(lineElements())
            .as("neither the grace note nor the host is on the line")
            .containsExactlyElementsOf(before);
        assertThat(GuiActionRunner.execute(() -> song().isModified()))
            .as("the refused pairing leaves no undo step")
            .isFalse();
    }

    private List<StaffElement> lineElements() {
        var elements = GuiActionRunner.execute(() -> List.copyOf(song().getLine(0).getElements()));
        assertThat(elements).isNotNull();

        return elements;
    }
}
