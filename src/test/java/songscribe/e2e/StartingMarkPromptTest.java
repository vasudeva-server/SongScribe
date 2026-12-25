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

import java.util.Objects;
import java.util.function.BinaryOperator;
import java.util.stream.Stream;

import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.Tempo;
import songscribe.e2e.AttachmentDialogDriver.DialogCase;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.BEAT_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;

/**
 * An edit that would leave a tempo change or a beat change on the song's first element asks first,
 * and names the mark. Update moves the mark's effect to the song's tempo, Remove only drops the
 * mark, and Cancel changes nothing.
 */
class StartingMarkPromptTest extends E2ETest {

    private static final int NOTE_COUNT = 3;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

    /**
     * One kind of mark.
     *
     * @param dialogCase  the kind of attachment that the mark is
     * @param fixture     the song whose second note carries the mark
     * @param markNameKey the string key of the word that names the mark in the question
     * @param updated     the song's tempo after Update, from its tempo before and the tempo that a
     *                    tempo change states
     */
    private record MarkCase(
        DialogCase dialogCase,
        SongFixture fixture,
        String markNameKey,
        BinaryOperator<Tempo> updated
    ) {

        @Override
        public String toString() {
            return dialogCase.description();
        }
    }

    static Stream<MarkCase> markCases() {
        return Stream.of(
            new MarkCase(
                TEMPO_CHANGE,
                SongFixture.TEMPO_CHANGE_ON_SECOND_NOTE,
                Strings.CONFIRM_STARTING_TEMPO_TEMPO,
                (_, stated) -> stated),
            // "Minim = crotchet" halves the speed of a song that counts in crotchets.
            new MarkCase(
                BEAT_CHANGE,
                SongFixture.BEAT_CHANGE_ON_SECOND_NOTE,
                Strings.CONFIRM_STARTING_TEMPO_BEAT,
                (before, _) -> new Tempo(
                    BeatUnit.CROTCHET, new BeatsPerMinute(before.beatsPerMinute().value() / 2), before.marking()))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testRemoveDropsTheMarkAndLeavesTheSongTempo(MarkCase testCase) {
        score.loadFixture(testCase.fixture());
        var before = markedSong(testCase);

        dialogs.pressButtonWithKey(deleteTheFirstNote(testCase), Strings.LABEL_BUTTON_REMOVE);

        assertThat(score.elementCount(ScoreDriver.FIRST_LINE)).as("the first note is deleted")
            .isEqualTo(NOTE_COUNT - 1);
        assertThat(attachments.valueAt(testCase.dialogCase(), testCase.fixture().at(Place.FIRST_NOTE))).as("the mark is dropped").isNull();
        assertThat(score.songTempo()).as("the song's tempo stays").isEqualTo(before.songTempo());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testUpdateMovesTheMarkToTheSongTempoInOneUndoStep(MarkCase testCase) {
        score.loadFixture(testCase.fixture());
        var cleanTitle = undo.cleanTitle();
        var before = markedSong(testCase);
        var statedTempo = before.mark() instanceof Tempo tempo ? tempo : before.songTempo();
        var expected = testCase.updated().apply(before.songTempo(), statedTempo);
        assertThat(expected).as("Update has a tempo to change").isNotEqualTo(before.songTempo());

        dialogs.pressButtonWithKey(deleteTheFirstNote(testCase), Strings.BUTTON_UPDATE);

        assertThat(score.elementCount(ScoreDriver.FIRST_LINE)).as("the first note is deleted")
            .isEqualTo(NOTE_COUNT - 1);
        assertThat(attachments.valueAt(testCase.dialogCase(), testCase.fixture().at(Place.FIRST_NOTE))).as("the mark is dropped").isNull();
        assertThat(score.songTempo()).as("the song starts at the tempo of the mark").isEqualTo(expected);

        undo.undo();

        assertUnchanged(testCase, before, cleanTitle, "after one Undo");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testCancelChangesNothing(MarkCase testCase) {
        score.loadFixture(testCase.fixture());
        var cleanTitle = undo.cleanTitle();
        var before = markedSong(testCase);

        dialogs.pressCancel(deleteTheFirstNote(testCase));

        assertUnchanged(testCase, before, cleanTitle, "after Cancel");
    }

    /** macOS shows the buttons in the reverse of their stated order, with Cancel leftmost. */
    @Test
    void testThePromptShowsCancelThenRemoveThenUpdateFromTheLeft() {
        var testCase = markCases().findFirst().orElseThrow();
        score.loadFixture(testCase.fixture());

        var prompt = deleteTheFirstNote(testCase);
        var cancel = buttonLeft(prompt, Strings.BUTTON_CANCEL);
        var remove = buttonLeft(prompt, Strings.LABEL_BUTTON_REMOVE);
        var update = buttonLeft(prompt, Strings.BUTTON_UPDATE);
        dialogs.pressCancel(prompt);

        assertThat(cancel).as("Cancel is left of Remove").isLessThan(remove);
        assertThat(remove).as("Remove is left of Update").isLessThan(update);
    }

    private static int buttonLeft(JOptionPaneFixture prompt, String buttonKey) {
        var button = prompt.buttonWithText(Strings.get(buttonKey)).target();

        return AppDriver.readOnEventThread(() -> button.getLocationOnScreen().x);
    }

    private record Before(Tempo songTempo, Object mark) {
    }

    private Before markedSong(MarkCase testCase) {
        var mark = attachments.valueAt(testCase.dialogCase(), testCase.fixture().at(Place.MARKED_NOTE));
        assertThat(mark).as("the mark is on the second note").isNotNull();

        return new Before(score.songTempo(), Objects.requireNonNull(mark));
    }

    private void assertUnchanged(MarkCase testCase, Before before, CleanTitle cleanTitle, String when) {
        assertThat(score.elementCount(ScoreDriver.FIRST_LINE)).as(when + ": every note stands").isEqualTo(NOTE_COUNT);
        assertThat(attachments.valueAt(testCase.dialogCase(), testCase.fixture().at(Place.MARKED_NOTE))).as(when + ": the mark stands")
            .isEqualTo(before.mark());
        assertThat(score.songTempo()).as(when + ": the song's tempo is as it was").isEqualTo(before.songTempo());
        undo.assertUnmodified(cleanTitle, when);
    }

    /** Deletes the first note, which would leave the mark on the first element, and answers the prompt that shows. */
    private JOptionPaneFixture deleteTheFirstNote(MarkCase testCase) {
        score.selectNote(testCase.fixture().at(Place.FIRST_NOTE));

        var prompt = dialogs.awaitAlertFromMenu(Actions.DELETE_ACTION);
        assertThat(dialogs.messageOf(prompt))
            .as("the prompt names the mark")
            .contains(Strings.get(Strings.CONFIRM_STARTING_TEMPO, Strings.get(testCase.markNameKey())));

        return prompt;
    }
}
