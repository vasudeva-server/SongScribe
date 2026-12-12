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

import java.util.function.Consumer;
import java.util.stream.Stream;

import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Which of the Tempo Change and Beat Change commands the selected note enables. A note holds at
 * most one of the two marks, so the mark it holds disables the command for the other, and the
 * song's first element takes neither. On a tuplet, only the first note takes a new mark, and a later
 * note that holds one keeps the command that edits it.
 */
class MetronomeCommandsTest extends AttachmentDialogE2ETest {

    private static final int FIRST_NOTE = 0;

    /** The last note of the first triplet of {@value #LENIENT_TUPLETS}, which carries no mark. */
    private static final int BARE_TRIPLET_END = 2;

    /**
     * The Tempo Change dialog opens on the song's tempo, which it refuses to add as a change, so a
     * tempo change is added after the speed moves. The Beat Change dialog opens on a change.
     */
    static Stream<Arguments> addedAndOther() {
        Consumer<DialogFixture> speedUp = dialog -> dialog.spinner(TempoDialog.TEMPO_SPINNER).increment();
        Consumer<DialogFixture> asOpened = dialog -> {};

        return Stream.of(
            arguments(TEMPO_CHANGE, BEAT_CHANGE, speedUp),
            arguments(BEAT_CHANGE, TEMPO_CHANGE, asOpened));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("addedAndOther")
    void testAddingOneMarkDisablesTheOthersCommandAtOnceAndUndoEnablesIt(
        DialogCase added, DialogCase other, Consumer<DialogFixture> changeTheOpenedValue
    ) {
        buildThreeNotes();
        selectNote(LINE, BARE_NOTE);
        assertThat(isEnabled(added.action().get())).as("a bare note enables " + added).isTrue();
        assertThat(isEnabled(other.action().get())).as("a bare note enables " + other).isTrue();

        var dialog = openDialog(added, BARE_NOTE);
        changeTheOpenedValue.accept(dialog);
        pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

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

    @Test
    void testATupletEnablesANewMarkOnItsFirstNoteOnlyAndKeepsTheCommandOfAMarkItHolds() {
        loadFixture(LENIENT_TUPLETS);

        assertCommands(BARE_TRIPLET_START, true, true);
        assertCommands(BARE_TRIPLET_END, false, false);
        assertCommands(TEMPO_CHANGE_NOTE, true, false);
        assertCommands(BEAT_CHANGE_NOTE, false, true);
    }

    private void assertCommands(int noteIndex, boolean tempoChange, boolean beatChange) {
        selectNote(LINE, noteIndex);

        assertThat(isEnabled(Actions.ANNOTATION_ACTION)).as("note %d is selected", noteIndex).isTrue();
        assertThat(isEnabled(Actions.TEMPO_CHANGE_ACTION)).as("tempo change on note %d", noteIndex)
            .isEqualTo(tempoChange);
        assertThat(isEnabled(Actions.BEAT_CHANGE_ACTION)).as("beat change on note %d", noteIndex)
            .isEqualTo(beatChange);
    }
}
