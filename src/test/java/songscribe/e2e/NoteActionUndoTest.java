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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.dom.Accidental;
import songscribe.dom.Dots;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.dom.Stem;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;

/**
 * A command on a selected note, whether it adds a sign, a dot, a mark, a dynamic, a fermata, a slide
 * or a forced stem, or takes a slide away, changes that note and, for a sign, the signs of the later
 * notes at its position; one Undo takes back exactly that change, and Redo makes it again.
 */
class NoteActionUndoTest extends E2ETest {

    private final UndoDriver undo = new UndoDriver(score);

    private enum Control {
        TOOLBAR_BUTTON,
        MENU_ITEM
    }

    /** What a command may change on the notes other than the one it acts on. */
    private enum OtherNotes {
        UNCHANGED,
        /**
         * A new sign changes the accidental in force for the later notes at that position, so the
         * signs that they show may change, and nothing else of them.
         */
        SIGNS_FOLLOW
    }

    /**
     * @param action answers the action, which exists only once the frame is built
     * @param place  the note that the command acts on
     */
    private record ActionCase(
        String description, SongFixture fixture, Place place, Control control, OtherNotes otherNotes,
        Supplier<UIAction> action) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** What the score shows of one note and what it carries. */
    private record NoteLook(
        StaffPosition position,
        Dots dots,
        @Nullable Accidental sign,
        @Nullable Slide slide,
        Stem stem,
        List<String> marks) {}

    static Stream<ActionCase> actionCases() {
        var three = SongFixture.THREE_NOTES;
        var decorated = SongFixture.DECORATED_NOTES;

        var unchanged = OtherNotes.UNCHANGED;

        return Stream.of(
            new ActionCase(
                "a sharp", three, Place.FIRST_NOTE, Control.TOOLBAR_BUTTON, OtherNotes.SIGNS_FOLLOW,
                () -> Actions.SHARP_ACTION),
            new ActionCase(
                "a dot", three, Place.FIRST_NOTE, Control.TOOLBAR_BUTTON, unchanged, () -> Actions.DOT_ACTION),
            new ActionCase(
                "an accent", three, Place.FIRST_NOTE, Control.MENU_ITEM, unchanged, () -> Actions.ACCENT_ACTION),
            new ActionCase(
                "a dynamic", three, Place.FIRST_NOTE, Control.MENU_ITEM, unchanged, () -> Actions.DYNAMIC_P_ACTION),
            new ActionCase(
                "a fermata", three, Place.FIRST_NOTE, Control.MENU_ITEM, unchanged, () -> Actions.FERMATA_ACTION),
            new ActionCase(
                "a fall added", three, Place.FIRST_NOTE, Control.MENU_ITEM, unchanged, () -> Actions.FALL_ACTION),
            new ActionCase(
                "a fall removed", decorated, Place.FALL_NOTE, Control.MENU_ITEM, unchanged,
                () -> Actions.FALL_ACTION),
            new ActionCase(
                "a flipped stem", three, Place.FIRST_NOTE, Control.MENU_ITEM, unchanged,
                () -> Actions.FLIP_STEM_DIRECTION_ACTION));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actionCases")
    void testOneUndoTakesBackTheChangeToTheNoteAndRedoMakesItAgain(ActionCase actionCase) {
        score.loadFixture(actionCase.fixture());
        var index = actionCase.fixture().at(actionCase.place()).elementIndex();
        score.selectNote(actionCase.fixture().at(actionCase.place()));
        var action = actionCase.action().get();
        assertThat(app.isEnabled(action)).as("the selected note takes the command").isTrue();
        var start = looks();

        switch (actionCase.control()) {
            case TOOLBAR_BUTTON -> app.clickToolbarButton(action);
            case MENU_ITEM -> app.clickMenuItem(action);
        }

        var end = looks();
        assertThat(end.get(index)).as("the command changes the note").isNotEqualTo(start.get(index));
        var otherNotes = actionCase.otherNotes();
        assertThat(others(end, index, otherNotes))
            .as("the command changes nothing else of the other notes")
            .isEqualTo(others(start, index, otherNotes));

        undo.undo();
        assertThat(looks()).as("one Undo takes back exactly the change").isEqualTo(start);
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();

        undo.redo();
        assertThat(looks()).as("Redo makes the change again").isEqualTo(end);
    }

    /**
     * The notes of the line, in order. The fixtures hold nothing but notes before the final
     * barline, so a note's index here is its element index.
     */
    private List<NoteLook> looks() {
        return AppDriver.readOnEventThread(() -> score.song().getLine(FIRST_LINE).getElements().stream()
            .filter(NoteElement.class::isInstance)
            .map(NoteElement.class::cast)
            .map(NoteActionUndoTest::lookAt)
            .toList());
    }

    private static NoteLook lookAt(NoteElement note) {
        var marks = new ArrayList<String>();
        note.getArticulations().forEach(articulation -> marks.add(articulation.getType().toString()));
        note.getAttachments().forEach(attachment -> marks.add(attachment.getClass().getSimpleName()));
        marks.sort(null);

        return new NoteLook(
            note.getStaffPosition(),
            note.dots(),
            note.accidentalState().drawn(),
            note.getSlide(),
            note.stem(),
            marks);
    }

    /** The looks of every note but the one at {@code index}, without the signs that may follow. */
    private static List<NoteLook> others(List<NoteLook> looks, int index, OtherNotes otherNotes) {
        var others = new ArrayList<NoteLook>();

        for (var i = 0; i < looks.size(); i++) {
            if (i != index) {
                var look = looks.get(i);
                others.add(switch (otherNotes) {
                    case UNCHANGED -> look;
                    case SIGNS_FOLLOW -> new NoteLook(
                        look.position(), look.dots(), null, look.slide(), look.stem(), look.marks());
                });
            }
        }

        return others;
    }
}
