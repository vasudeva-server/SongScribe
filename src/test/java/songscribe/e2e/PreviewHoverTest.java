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

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.swing.JLabel;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.Accidental;
import songscribe.dom.Dots;
import songscribe.dom.NoteElement;
import songscribe.engraving.StaffPosition;
import songscribe.ui.action.Actions;
import songscribe.ui.component.StatusBar;
import songscribe.ui.edit.EditModeManager;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;
import static songscribe.e2e.ScoreDriver.MIDDLE_STAFF_LINE;

/**
 * In note input, the preview note follows the pointer up and down the staff with the dot and the
 * accidental that are chosen, and the status bar names the duration and each new pitch once,
 * without being cleared between two pitches.
 */
class PreviewHoverTest extends E2ETest {

    private static final StaffPosition FIRST_STEP = new StaffPosition(-1);
    private static final StaffPosition SECOND_STEP = new StaffPosition(-2);
    private static final StaffPosition THIRD_STEP = new StaffPosition(-3);

    /** Each position is one step from the one before, so each one names another pitch class. */
    private static final List<StaffPosition> HOVERED = List.of(
        FIRST_STEP, SECOND_STEP, THIRD_STEP, SECOND_STEP);

    @AfterEach
    void turnTheDotAndTheSignOff() {
        for (var action : List.of(Actions.DOT_ACTION, Actions.SHARP_ACTION)) {
            if (AppDriver.readOnEventThread(action::isSelected)) {
                app.clickToolbarButton(action);
            }
        }
    }

    @Test
    void testThePreviewFollowsThePointerWithItsDotAndSignAndTheStatusBarNamesEachPitchOnce() {
        score.newSong();
        app.clickToolbarButton(Actions.DOT_ACTION);
        app.clickToolbarButton(Actions.SHARP_ACTION);
        hoverAt(MIDDLE_STAFF_LINE);

        var statusBar = app.robot().finder().findByType(app.window().target(), StatusBar.class, true);
        var shownNames = new CopyOnWriteArrayList<String>();
        var listener = new TextListener(shownNames);
        GuiActionRunner.execute(() -> statusBar.addPitchTextListener(listener));

        try {
            for (var staffPosition : HOVERED) {
                hoverAt(staffPosition);

                var preview = (NoteElement) AppDriver.readOnEventThread(EditModeManager::getPreviewElement);
                assertThat(AppDriver.readOnEventThread(preview::getStaffPosition))
                    .as("the preview follows the pointer")
                    .isEqualTo(staffPosition);
                assertThat(AppDriver.readOnEventThread(preview::dots))
                    .as("the preview keeps its dot")
                    .isEqualTo(Dots.ONE);
                assertThat(AppDriver.readOnEventThread(() -> preview.accidentalState().drawn()))
                    .as("the preview keeps its sign")
                    .isEqualTo(Accidental.SHARP);
                assertThat(score.previewHover()).as("the score shows the hover").isNotNull();
                assertThat(score.previewHover().staffPosition()).isEqualTo(staffPosition);
                var dotted = Strings.get(Strings.STATUS_BAR_DURATION_DOTTED);
                var duration = dotted.substring(0, 1).toUpperCase() + dotted.substring(1)
                    + ' ' + preview.getType().label();
                assertThat(shownTextsOf(statusBar))
                    .as("the status bar names the dot and the duration, with a capital")
                    .anySatisfy(text -> assertThat(text).endsWith(duration));
            }
        } finally {
            GuiActionRunner.execute(() -> statusBar.removePitchTextListener(listener));
        }

        assertThat(shownNames)
            .as("the status bar names each new pitch once and is never cleared between two")
            .hasSize(HOVERED.size())
            .allSatisfy(name -> assertThat(name).isNotBlank());
    }

    private List<String> shownTextsOf(StatusBar statusBar) {
        var labels = app.robot().finder().findAll(statusBar, label -> label instanceof JLabel && label.isShowing());

        return AppDriver.readOnEventThread(() -> labels.stream().map(label -> ((JLabel) label).getText()).toList());
    }

    private void hoverAt(StaffPosition staffPosition) {
        app.robot().moveMouse(score.insertionPoint(FIRST_LINE, staffPosition));
        app.pause();
    }

    /** Records the text a label takes, in order. */
    private record TextListener(List<String> texts) implements PropertyChangeListener {

        @Override
        public void propertyChange(PropertyChangeEvent event) {
            texts.add((String) event.getNewValue());
        }
    }
}
