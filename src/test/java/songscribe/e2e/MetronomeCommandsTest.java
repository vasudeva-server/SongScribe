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

import java.util.function.Consumer;
import java.util.stream.Stream;

import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.e2e.AttachmentDialogDriver.DialogCase;
import songscribe.ui.action.Actions;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static songscribe.e2e.AttachmentDialogDriver.BARE_NOTE;
import static songscribe.e2e.AttachmentDialogDriver.BARE_TRIPLET_START;
import static songscribe.e2e.AttachmentDialogDriver.BEAT_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.BEAT_CHANGE_NOTE;
import static songscribe.e2e.AttachmentDialogDriver.LENIENT_TUPLETS;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE_NOTE;

/**
 * Which of the Tempo Change and Beat Change commands the selected note enables. A note holds at
 * most one of the two marks, so the mark it holds disables the command for the other, and the
 * song's first element takes neither. On a tuplet, only the first note takes a new mark, and a later
 * note that holds one keeps the command that edits it.
 */
class MetronomeCommandsTest extends E2ETest {

    private static final int FIRST_NOTE = 0;

    /** The last note of the first triplet of {@value AttachmentDialogDriver#LENIENT_TUPLETS}, which carries no mark. */
    private static final int BARE_TRIPLET_END = 2;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(app, score);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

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

    /** The note, whether Tempo Change is enabled on it, and whether Beat Change is. */
    static Stream<Arguments> tupletNotes() {
        return Stream.of(
            arguments(BARE_TRIPLET_START, true, true),
            arguments(BARE_TRIPLET_END, false, false),
            arguments(TEMPO_CHANGE_NOTE, true, false),
            arguments(BEAT_CHANGE_NOTE, false, true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("addedAndOther")
    void testAddingOneMarkDisablesTheOthersCommandAtOnceAndUndoEnablesIt(
        DialogCase added, DialogCase other, Consumer<DialogFixture> changeTheOpenedValue
    ) {
        score.loadFixture(ScoreDriver.THREE_NOTES);
        score.selectNote(ScoreDriver.FIRST_LINE, BARE_NOTE);
        assertThat(AppDriver.isEnabled(added.action().get())).as("a bare note enables " + added).isTrue();
        assertThat(AppDriver.isEnabled(other.action().get())).as("a bare note enables " + other).isTrue();

        var dialog = attachments.openDialog(added, BARE_NOTE);
        changeTheOpenedValue.accept(dialog);
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        assertThat(attachments.valueAt(added, BARE_NOTE)).as("the note holds the " + added).isNotNull();
        assertThat(AppDriver.isEnabled(added.action().get())).as("the command that edits the mark stays enabled")
            .isTrue();
        assertThat(AppDriver.isEnabled(other.action().get())).as("the mark disables " + other).isFalse();

        undo.undo();

        assertThat(attachments.valueAt(added, BARE_NOTE)).as("Undo takes the " + added + " away").isNull();
        assertThat(AppDriver.isEnabled(other.action().get())).as("Undo enables " + other).isTrue();
    }

    @Test
    void testTheFirstNoteOfTheSongDisablesBothCommands() {
        score.loadFixture(ScoreDriver.THREE_NOTES);

        score.selectNote(ScoreDriver.FIRST_LINE, FIRST_NOTE);

        assertThat(AppDriver.isEnabled(Actions.ANNOTATION_ACTION)).as("the first note is selected").isTrue();
        assertThat(AppDriver.isEnabled(Actions.TEMPO_CHANGE_ACTION)).as("tempo change").isFalse();
        assertThat(AppDriver.isEnabled(Actions.BEAT_CHANGE_ACTION)).as("beat change").isFalse();
    }

    @ParameterizedTest(name = "note {0}")
    @MethodSource("tupletNotes")
    void testATupletEnablesANewMarkOnItsFirstNoteOnlyAndKeepsTheCommandOfAMarkItHolds(
        int noteIndex, boolean tempoChange, boolean beatChange
    ) {
        score.loadFixture(LENIENT_TUPLETS);

        score.selectNote(ScoreDriver.FIRST_LINE, noteIndex);

        assertThat(AppDriver.isEnabled(Actions.ANNOTATION_ACTION)).as("note %d is selected", noteIndex).isTrue();
        assertThat(AppDriver.isEnabled(Actions.TEMPO_CHANGE_ACTION)).as("tempo change on note %d", noteIndex)
            .isEqualTo(tempoChange);
        assertThat(AppDriver.isEnabled(Actions.BEAT_CHANGE_ACTION)).as("beat change on note %d", noteIndex)
            .isEqualTo(beatChange);
    }
}
