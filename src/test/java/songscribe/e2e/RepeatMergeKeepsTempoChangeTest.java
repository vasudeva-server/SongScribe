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

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A click that merges a repeat barline with the opposite one keeps the tempo change the barline
 * carries.
 */
class RepeatMergeKeepsTempoChangeTest extends AttachmentDialogE2ETest {

    /** The note that takes the tempo change, and then the repeat barline in its place. */
    private static final int MARKED_INDEX = 1;

    @Test
    void testAStartRepeatClickedAfterAnEndRepeatMergesThemAndKeepsTheTempoChange() {
        buildThreeNotes();
        var dialog = openDialog(TEMPO_CHANGE, MARKED_INDEX);
        dialog.spinner(TempoDialog.TEMPO_SPINNER).increment();
        pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));
        var tempoChange = valueAt(TEMPO_CHANGE, MARKED_INDEX);
        assertThat(tempoChange).as("the note carries the tempo change").isNotNull();

        enterEditMode();
        selectDuration(actionFor(Actions.REPEAT_ACTIONS, ElementType.REPEAT_RIGHT));
        performLayout(LINE);
        clickAt(noteScreenPosition(LINE, MARKED_INDEX));
        assertThat(typeAt(MARKED_INDEX)).as("the end repeat replaces the note").isEqualTo(ElementType.REPEAT_RIGHT);

        selectDuration(actionFor(Actions.REPEAT_ACTIONS, ElementType.REPEAT_LEFT));
        performLayout(LINE);
        clickAt(insertionPointBefore(LINE, MARKED_INDEX + 1, MIDDLE_STAFF_LINE));

        assertThat(typeAt(MARKED_INDEX)).as("the two repeats merge").isEqualTo(ElementType.REPEAT_LEFT_RIGHT);
        assertThat(valueAt(TEMPO_CHANGE, MARKED_INDEX)).as("the tempo change stays").isEqualTo(tempoChange);
    }

    private ElementType typeAt(int elementIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> song().getLine(LINE).getElement(elementIndex).getType()));
    }
}
