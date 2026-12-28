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
import java.util.function.Predicate;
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
import songscribe.dom.ElementType;
import songscribe.dom.Hairpin;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.dom.Stem;
import songscribe.dom.TupletGrade;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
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
 * reads its own check mark from the song. A click on the checked Triplet item changes nothing, and
 * the item stays checked.
 * <p>
 * The Undo command names the command that edited the song, and names nothing after a new song
 * replaces it. It names each of these by its own name: a tie, a beam, a first/second ending, a
 * trill, a new tuplet, a tuplet changed to another number, and the two stem commands.
 */
class CommandUndoTest extends E2ETest {

    private final UndoDriver undo = new UndoDriver(app);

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
     * One command on the selected note.
     *
     * @param action answers the action, which exists only once the frame is built
     */
    private record ActionCase(
        String description, Control control, OtherNotes otherNotes, Supplier<UIAction> action) {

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
        var unchanged = OtherNotes.UNCHANGED;

        return Stream.of(
            new ActionCase(
                "a sharp", Control.TOOLBAR_BUTTON, OtherNotes.SIGNS_FOLLOW, () -> AppDriver.actions().sharpAction),
            new ActionCase("an accent", Control.MENU_ITEM, unchanged, () -> AppDriver.actions().accentAction),
            new ActionCase("a fall added", Control.MENU_ITEM, unchanged, () -> AppDriver.actions().fallAction),
            new ActionCase(
                "a flipped stem", Control.MENU_ITEM, unchanged, () -> AppDriver.actions().flipStemDirectionAction));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actionCases")
    void testOneUndoTakesBackTheChangeToTheNoteAndRedoMakesItAgain(ActionCase actionCase) {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var note = fixture.at(Place.FIRST_NOTE);
        var index = note.elementIndex();
        score.selectNote(note);
        var action = actionCase.action().get();
        assertThat(app.isEnabled(action)).as("the selected note takes the command %s", action).isTrue();
        var start = looks();

        click(actionCase.control(), action);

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

    private void click(Control control, UIAction action) {
        switch (control) {
            case TOOLBAR_BUTTON -> app.clickToolbarButton(action);
            case MENU_ITEM -> app.clickMenuItem(action);
        }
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

        app.clickMenuItem(AppDriver.halfNoteAction());

        assertThat(score.elementTypes(FIRST_LINE)).as("the selected note is a half note")
            .isEqualTo(expected);

        undo.undo();
        assertThat(score.elementTypes(FIRST_LINE)).as("one Undo takes back exactly the change")
            .isEqualTo(start);
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    /**
     * One command that adds a mark over a range of notes.
     *
     * @param action  answers the action, which exists only once the frame is built
     * @param hasMark whether the score of the test that it is given shows the mark
     */
    private record AddedMarkCase(
        String description, SongFixture fixture, Place from, Place to, Control control,
        Supplier<UIAction> action, Predicate<CommandUndoTest> hasMark) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<AddedMarkCase> addedMarkCases() {
        var three = SongFixture.THREE_NOTES;
        var ending = SongFixture.NOTE_BETWEEN_REPEATS;
        var eighths = SongFixture.TWO_EIGHTH_NOTES;

        return Stream.of(
            new AddedMarkCase(
                "a tie", three, Place.FIRST_NOTE, Place.SECOND_NOTE, Control.TOOLBAR_BUTTON,
                () -> AppDriver.actions().toggleTieAction, test -> test.score.isTiedToNext(three.at(Place.FIRST_NOTE))),
            new AddedMarkCase(
                "a first/second ending", ending, Place.FIRST_NOTE, Place.FIRST_NOTE_AFTER_REPEAT, Control.MENU_ITEM,
                () -> AppDriver.actions().makeEndingAction, test -> test.endingCount() == 1),
            new AddedMarkCase(
                "a crescendo", three, Place.FIRST_NOTE, Place.THIRD_NOTE, Control.MENU_ITEM,
                () -> AppDriver.actions().hairpinCrescendoAction, test -> test.hasHairpinOf(Hairpin.Kind.CRESCENDO)),
            new AddedMarkCase(
                "a beam", eighths, Place.FIRST_NOTE, Place.SECOND_NOTE, Control.TOOLBAR_BUTTON,
                () -> AppDriver.actions().toggleBeamAction,
                test -> test.score.isOneBeamOver(eighths.at(Place.FIRST_NOTE), eighths.at(Place.SECOND_NOTE))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("addedMarkCases")
    void testTheCommandAddsItsMarkOverTheSelectionAndOneUndoRemovesIt(AddedMarkCase markCase) {
        var fixture = markCase.fixture();
        score.loadFixture(fixture);
        score.selectRange(fixture.at(markCase.from()), fixture.at(markCase.to()));
        var action = markCase.action().get();
        var hasMark = markCase.hasMark();
        assertThat(app.isEnabled(action)).as("the selection takes the command %s", action).isTrue();
        assertThat(hasMark.test(this)).as("before the command").isFalse();

        click(markCase.control(), action);

        assertThat(hasMark.test(this)).as("the command adds its mark").isTrue();

        undo.undo();

        assertThat(hasMark.test(this)).as("one Undo removes the mark").isFalse();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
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
            new ToggleCase("trill", () -> AppDriver.actions().trillAction),
            new ToggleCase("triplet", () -> AppDriver.actions().tupletAction(TupletGrade.TRIPLET))
        );
    }

    @Test
    void testUndoAndRedoMoveTheToolbarButtonOfAMarkOnTheSameRun() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.selectRange(fixture.at(Place.FIRST_NOTE), fixture.at(Place.THIRD_NOTE));
        var button = app.requireButtonOf(AppDriver.actions().accentAction);

        app.clickToolbarButton(AppDriver.actions().accentAction);
        assertThat(AppDriver.readOnEventThread(button::isSelected)).as("after the command").isTrue();

        undo.undo();
        assertThat(AppDriver.readOnEventThread(button::isSelected)).as("after Undo").isFalse();

        undo.redo();
        assertThat(AppDriver.readOnEventThread(button::isSelected)).as("after Redo").isTrue();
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

    @Test
    void testAClickOnTheCheckedTripletItemKeepsItsCheckMarkAndAddsNoUndoStep() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.selectRange(fixture.at(Place.FIRST_NOTE), fixture.at(Place.THIRD_NOTE));
        var triplet = AppDriver.actions().tupletAction(TupletGrade.TRIPLET);
        app.fillMenu(Strings.get(Strings.MENU_NOTATION_TUPLET));
        app.clickMenuItem(triplet);
        assertThat(app.isMenuItemChecked(triplet)).as("after the first click").isTrue();
        assertThat(app.isEnabled(triplet)).as("the checked item takes a click").isTrue();

        app.clickMenuItem(triplet);

        assertThat(app.isMenuItemChecked(triplet)).as("after the second click").isTrue();

        undo.undo();
        assertThat(undo.canUndo()).as("the second click adds no undo step").isFalse();
    }

    @Test
    void testUndoNamesTheCommandThatEditedTheSongAndNamesNothingInTheNextSong() {
        score.newSong();

        var addLine = Strings.get(Strings.MENU_EDIT_INSERT_LINE_AT_END);
        app.clickMenuItem(addLine, item -> addLine.equals(item.getText()));

        assertThat(undoCommandText()).as("after the command")
            .isEqualTo(UndoDriver.undoLabelOf(Strings.ACTION_EDIT_OP_INSERT_LINE));

        score.newSong();

        assertThat(undoCommandText()).as("in the next song").isEqualTo(Strings.get(Strings.ACTION_EDIT_UNDO));
        assertThat(undo.canUndo()).as("the next song has an undo step").isFalse();
    }

    /**
     * Commands on a selection, and the name of the step that the last of them leaves.
     *
     * @param description names the parameterized case
     * @param commands    answers the actions in the order of the clicks
     * @param opKey       the {@link Strings} key of the step's name
     */
    private record NamedStepCase(
        String description, SongFixture fixture, Place from, Place to,
        Supplier<List<UIAction>> commands, String opKey) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NamedStepCase> namedStepCases() {
        var three = SongFixture.THREE_NOTES;
        var first = Place.FIRST_NOTE;
        var third = Place.THIRD_NOTE;

        return Stream.of(
            new NamedStepCase(
                "a tie", three, first, Place.SECOND_NOTE,
                () -> List.of(AppDriver.actions().toggleTieAction), Strings.ACTION_EDIT_OP_TOGGLE_TIE),
            new NamedStepCase(
                "a beam", SongFixture.TWO_EIGHTH_NOTES, first, Place.SECOND_NOTE,
                () -> List.of(AppDriver.actions().toggleBeamAction), Strings.ACTION_EDIT_OP_TOGGLE_BEAM),
            new NamedStepCase(
                "a first/second ending", SongFixture.NOTE_BETWEEN_REPEATS, first, Place.FIRST_NOTE_AFTER_REPEAT,
                () -> List.of(AppDriver.actions().makeEndingAction), Strings.ACTION_EDIT_OP_MAKE_ENDING),
            new NamedStepCase(
                "a trill", three, first, third,
                () -> List.of(AppDriver.actions().trillAction), Strings.ACTION_EDIT_OP_TOGGLE_TRILL),
            new NamedStepCase(
                "a new triplet", three, first, third,
                () -> List.of(AppDriver.actions().tupletAction(TupletGrade.TRIPLET)), Strings.ACTION_EDIT_OP_ADD_TRIPLET),
            new NamedStepCase(
                "a triplet made a sextuplet", three, first, third,
                () -> List.of(
                    AppDriver.actions().tupletAction(TupletGrade.TRIPLET), AppDriver.actions().tupletAction(TupletGrade.SEXTUPLET)),
                Strings.ACTION_EDIT_OP_CHANGE_TUPLET_GRADE),
            new NamedStepCase(
                "a flipped stem", three, first, first,
                () -> List.of(AppDriver.actions().flipStemDirectionAction), Strings.ACTION_EDIT_OP_FLIP_STEM),
            new NamedStepCase(
                "an automatic stem", three, first, first,
                () -> List.of(AppDriver.actions().flipStemDirectionAction, AppDriver.actions().autoStemDirectionAction),
                Strings.ACTION_EDIT_OP_AUTO_STEM));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("namedStepCases")
    void testUndoNamesTheCommandOnTheSelection(NamedStepCase stepCase) {
        var fixture = stepCase.fixture();
        score.loadFixture(fixture);

        if (stepCase.from() == stepCase.to()) {
            score.selectNote(fixture.at(stepCase.from()));
        } else {
            score.selectRange(fixture.at(stepCase.from()), fixture.at(stepCase.to()));
        }

        for (var action : stepCase.commands().get()) {
            // The tuplet items exist only after their menu is filled for the selection.
            app.fillMenu(Strings.get(Strings.MENU_NOTATION_TUPLET));
            assertThat(app.isEnabled(action)).as("the selection takes the command %s", action).isTrue();
            app.clickMenuItem(action);
        }

        assertThat(undoCommandText()).as("the Undo command")
            .isEqualTo(UndoDriver.undoLabelOf(stepCase.opKey()));
    }

    /** @return null when the call on the event thread answers nothing, which fails the assertion */
    private static @Nullable String undoCommandText() {
        return GuiActionRunner.execute(() -> (String) AppDriver.actions().undoAction.getValue(Action.NAME));
    }
}
