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

import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.KeyStroke;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.Accidental;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.action.Actions;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;

/**
 * A move of notes to another pitch, by a drag or by an arrow key, leaves every accidental sign as
 * it was until the move ends; then the song decides the signs once, and one Undo takes the whole
 * move back. The score draws a sign from the note's stored accidental state alone (see the
 * Accidentals guide), so the test reads the signs from that state.
 *
 * <p>In every row the first F♯ leaves its staff position, so the second F♯, which wrote no sign,
 * must write the sharp at the end of the move, and the moved notes write none.
 *
 * <p>A command that the user gives during a drag does nothing, and the drag goes on.
 */
class PitchMoveSignsTest extends E2ETest {

    private static final SongFixture SONG = SongFixture.SHARP_CHAIN_AROUND_G;

    private final DialogDriver dialogs = new DialogDriver(app);

    /** A staff position's value falls as the pitch rises. */
    private static final int ONE_POSITION_UP = -1;

    private static final int ONE_POSITION_DOWN = 1;

    private static final List<@Nullable Accidental> SIGNS_ONCE_THE_FIRST_SHARP_HAS_LEFT =
        Arrays.asList(null, null, Accidental.SHARP);

    private final UndoDriver undo = new UndoDriver(score);

    private enum Gesture {
        DRAG,
        ARROW_KEY
    }

    /**
     * @param movedNotes the notes the move takes; a drag grabs the last of them
     * @param delta      how far the move takes them, in staff positions
     */
    private record MoveCase(String description, Gesture gesture, List<Place> movedNotes, int delta) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** What the score shows of one note. */
    private record NoteLook(StaffPosition position, @Nullable Accidental sign) {}

    static Stream<MoveCase> moveCases() {
        var firstNote = List.of(Place.FIRST_NOTE);

        return Stream.of(
            new MoveCase("one note dragged up", Gesture.DRAG, firstNote, ONE_POSITION_UP),
            new MoveCase(
                "a selection dragged up", Gesture.DRAG, List.of(Place.FIRST_NOTE, Place.SECOND_NOTE), ONE_POSITION_UP),
            new MoveCase("one note moved up by the arrow key", Gesture.ARROW_KEY, firstNote, ONE_POSITION_UP),
            new MoveCase("one note moved down by the arrow key", Gesture.ARROW_KEY, firstNote, ONE_POSITION_DOWN));
    }

    /** The two tied notes are on different lines. */
    @Test
    void testADragOfATiedNoteMovesBothLinesAndOneUndoTakesItBack() {
        var fixture = SongFixture.TIE_ACROSS_LINE_BREAK;
        score.loadFixture(fixture);
        var dragged = fixture.at(Place.LAST_NOTE_OF_FIRST_LINE);
        var tied = fixture.at(Place.FIRST_NOTE_OF_SECOND_LINE);
        var draggedStart = positionOf(dragged);
        var tiedStart = positionOf(tied);
        var tiedStartY = yInItsLine(tied);
        score.enterSelectMode();

        whileHolding(score.elementScreenPoint(dragged), press -> {
            moveMouseFrom(press, ONE_POSITION_UP);
            assertThat(positionOf(tied)).as("the tied note follows the mouse").isEqualTo(oneUpFrom(tiedStart));
            assertThat(yInItsLine(tied)).as("the other line is laid out again").isLessThan(tiedStartY);
        });

        assertThat(positionOf(dragged)).isEqualTo(oneUpFrom(draggedStart));
        assertThat(positionOf(tied)).isEqualTo(oneUpFrom(tiedStart));

        undo.undo();
        assertThat(positionOf(dragged)).isEqualTo(draggedStart);
        assertThat(positionOf(tied)).isEqualTo(tiedStart);
        assertThat(undo.canUndo()).as("both lines are one undo step").isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("moveCases")
    void testTheSignsStayUntilTheMoveEndsAndOneUndoTakesItBack(MoveCase moveCase) {
        score.loadFixture(SONG);
        var start = looks();
        var end = moved(
            start, moveCase.movedNotes(), moveCase.delta(), SIGNS_ONCE_THE_FIRST_SHARP_HAS_LEFT);

        switch (moveCase.gesture()) {
            case DRAG -> drag(moveCase, start);
            case ARROW_KEY -> pressArrowKey(moveCase);
        }

        assertThat(looks()).as("at the end of the move the notes land and the song decides the signs")
            .isEqualTo(end);
        assertThat(undo.undoLabel()).as("the move is an undo step")
            .isEqualTo(UndoDriver.undoLabelOf(Strings.ACTION_EDIT_OP_MOVE_NOTE));

        undo.undo();
        assertThat(looks()).as("one Undo takes back the pitches and the signs").isEqualTo(start);
        assertThat(undo.canUndo()).as("the whole move is one undo step").isFalse();

        undo.redo();
        assertThat(looks()).as("Redo makes the move again").isEqualTo(end);
    }

    @Test
    void testACommandDuringADragDoesNothingAndTheDragGoesOn() {
        score.loadFixture(SONG);
        var start = looks();
        var startSigns = signsOf(start);
        var draggedNote = List.of(Place.FIRST_NOTE);
        var oneUp = moved(start, draggedNote, ONE_POSITION_UP, startSigns);
        score.enterSelectMode();

        whileHolding(screenPointOf(Place.FIRST_NOTE), press -> {
            moveMouseFrom(press, ONE_POSITION_UP);
            assertThat(looks()).as("the note follows the mouse").isEqualTo(oneUp);

            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0));
            assertThat(looks()).as("the down arrow does nothing during the drag").isEqualTo(oneUp);

            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
            assertThat(looks()).as("the Delete key does nothing during the drag").isEqualTo(oneUp);

            app.clickMenuItem(Actions.DELETE_ACTION);
            assertThat(looks()).as("Delete in the menu does nothing during the drag").isEqualTo(oneUp);

            moveMouseFrom(press, 2 * ONE_POSITION_UP);
            assertThat(looks()).as("the drag goes on after the commands")
                .isEqualTo(moved(start, draggedNote, 2 * ONE_POSITION_UP, startSigns));

            moveMouseFrom(press, ONE_POSITION_UP);
        });

        assertThat(looks()).as("the release lands the note where the mouse left it")
            .isEqualTo(moved(start, draggedNote, ONE_POSITION_UP, SIGNS_ONCE_THE_FIRST_SHARP_HAS_LEFT));

        undo.undo();
        assertThat(looks()).as("one Undo takes back the move").isEqualTo(start);
        assertThat(undo.canUndo()).as("the commands made no undo step").isFalse();
    }

    /** A quit is the one command that acts during a drag. */
    @Test
    void testClosingTheWindowDuringADragRecordsTheMoveBeforeItAsksToSave() {
        score.loadFixture(SONG);
        var start = looks();
        var landed = moved(
            start, List.of(Place.FIRST_NOTE), ONE_POSITION_UP, SIGNS_ONCE_THE_FIRST_SHARP_HAS_LEFT);
        score.enterSelectMode();
        var frame = MainFrame.getInstance();

        whileHolding(screenPointOf(Place.FIRST_NOTE), press -> {
            moveMouseFrom(press, ONE_POSITION_UP);
            var saveChanges = dialogs.awaitAlert(
                () -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
            saveChanges.requireTitle(Strings.get(Strings.CONFIRM_TITLE_SAVE_CHANGES));
            assertThat(looks()).as("the move is recorded before the question").isEqualTo(landed);

            app.robot().releaseMouseButtons();
            dialogs.pressCancel(saveChanges);
        });

        undo.undo();
        assertThat(looks()).as("one Undo takes back the move").isEqualTo(start);
    }

    /**
     * The drag goes past the landing pitch, back across the starting pitch, and ends on the landing
     * pitch, so the signs are read at pitches on both sides of the start.
     */
    private void drag(MoveCase moveCase, List<NoteLook> start) {
        var movedNotes = moveCase.movedNotes();

        if (movedNotes.size() > 1) {
            select(movedNotes);
        } else {
            score.enterSelectMode();
        }

        var delta = moveCase.delta();
        var startSigns = signsOf(start);

        whileHolding(screenPointOf(movedNotes.getLast()), press -> {
            for (var stepDelta : List.of(delta, 2 * delta, -delta, delta)) {
                moveMouseFrom(press, stepDelta);

                assertThat(looks())
                    .as("dragged %d staff positions, the notes follow and no sign changes", stepDelta)
                    .isEqualTo(moved(start, movedNotes, stepDelta, startSigns));
            }
        });
    }

    /**
     * Releases the button also when {@code gesture} fails, so the button is not down for the next
     * test.
     *
     * @param gesture receives the screen point of the press
     */
    private void whileHolding(Point press, Consumer<Point> gesture) {
        try {
            app.robot().pressMouse(press, LEFT_BUTTON);
            app.pause();
            gesture.accept(press);
        } finally {
            app.robot().releaseMouseButtons();
            app.pause();
        }
    }

    private Point screenPointOf(Place note) {
        return score.elementScreenPoint(SONG.at(note));
    }

    private StaffPosition positionOf(ElementLocation location) {
        return AppDriver.readOnEventThread(
            () -> ((NoteElement) score.song().elementAt(location)).getStaffPosition());
    }

    private int yInItsLine(ElementLocation location) {
        var point = score.elementScreenPoint(location);

        return AppDriver.readOnEventThread(
            () -> point.y - score.lineComponentOf(location.lineIndex()).getLocationOnScreen().y);
    }

    private static StaffPosition oneUpFrom(StaffPosition position) {
        return new StaffPosition(position.value() + ONE_POSITION_UP);
    }

    /** @param delta how far from {@code press} the mouse goes, in staff positions */
    private void moveMouseFrom(Point press, int delta) {
        app.robot().moveMouse(score.pointStaffPositionsAway(press, delta));
        app.pause();
    }

    private static List<@Nullable Accidental> signsOf(List<NoteLook> looks) {
        return looks.stream().<@Nullable Accidental>map(NoteLook::sign).toList();
    }

    private void pressArrowKey(MoveCase moveCase) {
        select(moveCase.movedNotes());

        var keyCode = moveCase.delta() == ONE_POSITION_UP ? KeyEvent.VK_UP : KeyEvent.VK_DOWN;
        app.pressKey(KeyStroke.getKeyStroke(keyCode, 0));
    }

    /**
     * The first note is clicked and every other one shift-clicked, so a later press on the last of
     * them is not a second click on the first.
     */
    private void select(List<Place> notes) {
        score.selectNote(SONG.at(notes.getFirst()));

        for (var place : notes.subList(1, notes.size())) {
            app.shiftClickAt(score.elementScreenPoint(SONG.at(place)));
        }
    }

    /**
     * The notes of the line, in order. The song holds nothing but notes before its final barline,
     * so a note's index here is its element index.
     */
    private List<NoteLook> looks() {
        return AppDriver.readOnEventThread(() -> score.song().getLine(FIRST_LINE).getElements().stream()
            .filter(NoteElement.class::isInstance)
            .map(NoteElement.class::cast)
            .map(note -> new NoteLook(note.getStaffPosition(), note.accidentalState().drawn()))
            .toList());
    }

    /**
     * @param signs the sign of each note, in order
     * @return {@code start} with each moved note {@code delta} staff positions away, and with
     *     {@code signs}
     */
    private static List<NoteLook> moved(
        List<NoteLook> start, List<Place> movedNotes, int delta, List<@Nullable Accidental> signs) {
        var looks = new ArrayList<NoteLook>(start.size());

        for (var i = 0; i < start.size(); i++) {
            looks.add(new NoteLook(start.get(i).position(), signs.get(i)));
        }

        for (var place : movedNotes) {
            var index = SONG.at(place).elementIndex();
            var position = looks.get(index).position();
            looks.set(index, new NoteLook(new StaffPosition(position.value() + delta), signs.get(index)));
        }

        return looks;
    }
}
