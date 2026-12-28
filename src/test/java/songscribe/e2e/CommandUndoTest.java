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
import javax.swing.Action;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.Accidental;
import songscribe.dom.Dots;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.Hairpin;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.dom.Stem;
import songscribe.dom.TupletGrade;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;

/**
 * What a command changes and what one Undo of it takes back.
 * <p>
 * A command on a selected note, through each wiring path (a toolbar or menu action, a slide, a
 * forced stem), changes that note and, for a sign, the signs of the later notes at its position;
 * one Undo takes back exactly that change, and Redo makes it again. Toggle Tie ties the selected
 * notes, and the commands that add a span over the selected range, a first/second ending, a hairpin
 * and a beam, are each enabled by the selection and add their span; one Undo takes it away. The
 * check mark of the Trill and the Triplet menu items follows Undo and Redo of the command on a
 * selection that stays where it is; one row is the trill and one the triplet, because each action
 * refreshes its own check mark. The Undo command names the command that edited the song, and names
 * nothing after a new song replaces it; how each step is named is unit-tested in
 * {@code UndoHistoryTest}.
 */
class CommandUndoTest extends E2ETest {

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

        var unchanged = OtherNotes.UNCHANGED;

        return Stream.of(
            new ActionCase(
                "a sharp", three, Place.FIRST_NOTE, Control.TOOLBAR_BUTTON, OtherNotes.SIGNS_FOLLOW,
                () -> Actions.SHARP_ACTION),
            new ActionCase(
                "an accent", three, Place.FIRST_NOTE, Control.MENU_ITEM, unchanged, () -> Actions.ACCENT_ACTION),
            new ActionCase(
                "a fall added", three, Place.FIRST_NOTE, Control.MENU_ITEM, unchanged, () -> Actions.FALL_ACTION),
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
        assertThat(app.isEnabled(action)).as("the selected note takes the command %s", action).isTrue();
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
            .map(CommandUndoTest::lookAt)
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

    @Test
    void testADurationChosenForASelectedNoteReplacesItAndOneUndoBringsItBack() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var note = fixture.at(Place.FIRST_NOTE);
        var start = score.elementTypes(FIRST_LINE);
        var expected = new ArrayList<>(start);
        expected.set(note.elementIndex(), ElementType.MINIM);
        score.selectNote(note);

        app.clickMenuItem(Actions.HALF_NOTE_ACTION);

        assertThat(score.elementTypes(FIRST_LINE)).as("the selected note is a half note")
            .isEqualTo(expected);

        undo.undo();
        assertThat(score.elementTypes(FIRST_LINE)).as("one Undo takes back exactly the change")
            .isEqualTo(start);
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    @Test
    void testToggleTieOnTwoNotesOfOnePitchTiesThemAndOneUndoRemovesTheTie() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var anchor = fixture.at(Place.FIRST_NOTE);
        score.selectRange(anchor, fixture.at(Place.SECOND_NOTE));
        var action = Actions.TOGGLE_TIE_ACTION;
        assertThat(app.isEnabled(action)).as("two notes on one pitch take a tie").isTrue();
        assertThat(isTiedToNext(anchor)).as("before the command").isFalse();

        app.clickToolbarButton(action);

        assertThat(isTiedToNext(anchor)).as("the command ties the two notes").isTrue();

        undo.undo();

        assertThat(isTiedToNext(anchor)).as("one Undo removes the tie").isFalse();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    private boolean isTiedToNext(ElementLocation location) {
        return AppDriver.readOnEventThread(
            () -> score.song().elementAt(location) instanceof NoteElement note && note.isTiedToNext());
    }

    @Test
    void testMakeFirstSecondEndingAddsTheEndingOverTheSelectionAndOneUndoRemovesIt() {
        var fixture = SongFixture.NOTE_BETWEEN_REPEATS;
        score.loadFixture(fixture);
        score.selectRange(fixture.at(Place.FIRST_NOTE), fixture.at(Place.FIRST_NOTE_AFTER_REPEAT));
        var action = Actions.MAKE_ENDING_ACTION;
        assertThat(app.isEnabled(action)).as("a note, a right repeat and a note take an ending").isTrue();
        assertThat(endingCount()).as("before the command").isZero();

        app.clickMenuItem(action);

        assertThat(endingCount()).as("the command adds the ending").isOne();

        undo.undo();

        assertThat(endingCount()).as("one Undo removes the ending").isZero();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    @Test
    void testACrescendoOverThreeNotesAddsTheHairpinAndOneUndoRemovesIt() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.selectRange(fixture.at(Place.FIRST_NOTE), fixture.at(Place.THIRD_NOTE));
        var action = Actions.HAIRPIN_CRESCENDO_ACTION;
        assertThat(app.isEnabled(action)).as("the three notes take a crescendo").isTrue();
        assertThat(hasHairpinOf(Hairpin.Kind.CRESCENDO)).as("before the command").isFalse();

        app.clickMenuItem(action);

        assertThat(hasHairpinOf(Hairpin.Kind.CRESCENDO)).as("the command adds the hairpin").isTrue();

        undo.undo();

        assertThat(hasHairpinOf(Hairpin.Kind.CRESCENDO)).as("one Undo removes the hairpin").isFalse();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    @Test
    void testToggleBeamOverTwoEighthNotesBeamsThemAndOneUndoRemovesTheBeam() {
        var fixture = SongFixture.TWO_EIGHTH_NOTES;
        score.loadFixture(fixture);
        var first = fixture.at(Place.FIRST_NOTE);
        var second = fixture.at(Place.SECOND_NOTE);
        score.selectRange(first, second);
        var action = Actions.TOGGLE_BEAM_ACTION;
        assertThat(app.isEnabled(action)).as("two eighth notes take a beam").isTrue();
        assertThat(isOneBeamOver(first, second)).as("before the command").isFalse();

        app.clickToolbarButton(action);

        assertThat(isOneBeamOver(first, second)).as("the command beams the two notes").isTrue();

        undo.undo();

        assertThat(isOneBeamOver(first, second)).as("one Undo removes the beam").isFalse();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    private boolean isOneBeamOver(ElementLocation first, ElementLocation last) {
        return AppDriver.readOnEventThread(() -> {
            var spans = score.song().getLine(first.lineIndex()).spanRegistry();
            var beam = spans.findBeamAt(first.elementIndex());

            //noinspection ObjectEquality
            return beam != null && beam == spans.findBeamAt(last.elementIndex());
        });
    }

    private int endingCount() {
        return AppDriver.readOnEventThread(() -> score.song().getLine(FIRST_LINE).spanRegistry().findEndings().size());
    }

    private boolean hasHairpinOf(Hairpin.Kind kind) {
        return AppDriver.readOnEventThread(
            () -> score.song().getLine(FIRST_LINE).spanRegistry().hasHairpin(kind, range -> true));
    }

    /**
     * One checkable command.
     *
     * @param description names the parameterized case
     * @param action      answers the action, which exists only once the frame is built
     */
    private record ToggleCase(String description, Supplier<UIAction> action) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ToggleCase> toggleCases() {
        return Stream.of(
            new ToggleCase("trill", () -> Actions.TRILL_ACTION),
            new ToggleCase("triplet", CommandUndoTest::tripletAction)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toggleCases")
    void testUndoAndRedoOfTheCommandMoveItsCheckMarkOnTheSameSelection(ToggleCase testCase) {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.selectRange(
            SongFixture.THREE_NOTES.at(Place.FIRST_NOTE), SongFixture.THREE_NOTES.at(Place.THIRD_NOTE));
        var action = testCase.action().get();
        assertThat(app.isEnabled(action)).as("the three notes take the command").isTrue();
        app.fillMenu(Strings.get(Strings.MENU_NOTATION_TUPLET));
        assertThat(app.isMenuItemChecked(action)).as("before the command").isFalse();

        app.clickMenuItem(action);
        assertThat(app.isMenuItemChecked(action)).as("after the command").isTrue();

        undo.undo();
        assertThat(app.isMenuItemChecked(action)).as("after Undo").isFalse();

        undo.redo();
        assertThat(app.isMenuItemChecked(action)).as("after Redo").isTrue();
    }

    private static UIAction tripletAction() {
        return Actions.TUPLET_ACTIONS.stream()
            .filter(action -> action.getGrade() == TupletGrade.TRIPLET)
            .findFirst()
            .orElseThrow();
    }

    @Test
    void testUndoNamesTheCommandThatEditedTheSongAndNamesNothingInTheNextSong() {
        score.newSong();

        var addLine = Strings.get(Strings.MENU_SONG_LINE_AT_END);
        app.clickMenuItem(addLine, item -> addLine.equals(item.getText()));

        assertThat(undoCommandText()).as("after the command")
            .isEqualTo(UndoDriver.undoLabelOf(Strings.ACTION_EDIT_OP_INSERT_LINE));

        score.newSong();

        assertThat(undoCommandText()).as("in the next song").isEqualTo(Strings.get(Strings.ACTION_EDIT_UNDO));
        assertThat(undo.canUndo()).as("the next song has an undo step").isFalse();
    }

    /** @return null when the call on the event thread answers nothing, which fails the assertion */
    private static @Nullable String undoCommandText() {
        return GuiActionRunner.execute(() -> (String) Actions.UNDO_ACTION.getValue(Action.NAME));
    }
}
