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

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Which of the Tempo Change and Beat Change commands the selected note enables. A note holds at
 * most one of the two marks, so the mark it holds disables the command for the other, and the
 * song's first element takes neither.
 */
class MetronomeCommandsTest extends AttachmentDialogE2ETest {

    private static final int FIRST_NOTE = 0;

    static Stream<Arguments> addedAndOther() {
        return Stream.of(arguments(TEMPO_CHANGE, BEAT_CHANGE), arguments(BEAT_CHANGE, TEMPO_CHANGE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("addedAndOther")
    void testAddingOneMarkDisablesTheOthersCommandAtOnceAndUndoEnablesIt(DialogCase added, DialogCase other) {
        buildThreeNotes();
        selectNote(LINE, BARE_NOTE);
        assertThat(isEnabled(added.action().get())).as("a bare note enables " + added).isTrue();
        assertThat(isEnabled(other.action().get())).as("a bare note enables " + other).isTrue();

        pressButton(openDialog(added, BARE_NOTE), Strings.get(Strings.LABEL_BUTTON_ADD));

        assertThat(valueAt(added, BARE_NOTE)).as("the note holds the " + added).isNotNull();
        assertThat(isEnabled(added.action().get())).as("the command that edits the mark stays enabled").isTrue();
        assertThat(isEnabled(other.action().get())).as("the mark disables " + other).isFalse();

        clickAction(Actions.UNDO_ACTION);

        assertThat(valueAt(added, BARE_NOTE)).as("Undo takes the " + added + " away").isNull();
        assertThat(isEnabled(other.action().get())).as("Undo enables " + other).isTrue();
    }

    @Test
    void testTheFirstNoteOfTheSongDisablesBothCommands() {
        buildThreeNotes();

        selectNote(LINE, FIRST_NOTE);

        assertThat(isEnabled(Actions.ANNOTATION_ACTION)).as("the first note is selected").isTrue();
        assertThat(isEnabled(Actions.TEMPO_CHANGE_ACTION)).as("tempo change").isFalse();
        assertThat(isEnabled(Actions.BEAT_CHANGE_ACTION)).as("beat change").isFalse();
    }
}
