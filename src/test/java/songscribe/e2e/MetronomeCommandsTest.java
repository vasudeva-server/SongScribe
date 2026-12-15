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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.e2e.AttachmentDialogDriver.DialogCase;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.dialog.TempoDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static songscribe.e2e.AttachmentDialogDriver.BEAT_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;

/**
 * The Tempo Change and Beat Change commands follow the mark of the selected note at once: a note
 * holds at most one of the two marks, so the mark it holds disables the command for the other.
 */
class MetronomeCommandsTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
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

    @ParameterizedTest(name = "{0}")
    @MethodSource("addedAndOther")
    void testAddingOneMarkDisablesTheOthersCommandAtOnceAndUndoEnablesIt(
        DialogCase added, DialogCase other, Consumer<DialogFixture> changeTheOpenedValue
    ) {
        score.loadFixture(SongFixture.THREE_NOTES);
        var bareNote = SongFixture.THREE_NOTES.at(Place.BARE_NOTE);
        score.selectNote(bareNote);
        assertThat(app.isEnabled(added.action().get())).as("a bare note enables " + added).isTrue();
        assertThat(app.isEnabled(other.action().get())).as("a bare note enables " + other).isTrue();

        var dialog = attachments.openDialog(added, bareNote);
        changeTheOpenedValue.accept(dialog);
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        assertThat(attachments.valueAt(added, bareNote)).as("the note holds the " + added).isNotNull();
        assertThat(app.isEnabled(added.action().get())).as("the command that edits the mark stays enabled")
            .isTrue();
        assertThat(app.isEnabled(other.action().get())).as("the mark disables " + other).isFalse();

        undo.undo();

        assertThat(attachments.valueAt(added, bareNote)).as("Undo takes the " + added + " away").isNull();
        assertThat(app.isEnabled(other.action().get())).as("Undo enables " + other).isTrue();
    }
}
