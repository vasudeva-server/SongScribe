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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.AbstractContainerFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.e2e.SongFixture.Place;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.Actions;
import songscribe.ui.action.NewAction;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.DialogGeometry;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * When the first click of a double-click or a triple-click enters a note, a grace note or a paste,
 * the later clicks do nothing. The click that brings the application back from another one does
 * nothing else either, and the next click acts as usual. The click that closes a dialog, an alert or
 * the About window over the staff does nothing else, and the second click of the same double-click
 * acts as usual, also after an earlier click entered a note. A Shift pressed after the mouse button
 * does not turn a click into a Shift-click.
 */
class ClickGestureTest extends E2ETest {

    private static final int FIRST_LINE = ScoreDriver.FIRST_LINE;

    private static final KeyStroke ESCAPE = KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0);

    private static final int DOUBLE_CLICK = 2;

    /** Room for what a window holds below its bottom buttons. */
    private static final int SPACE_BELOW_LOW_POINT = 100;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private Map<String, DialogGeometry> storedDialogGeometries = Map.of();

    @BeforeEach
    void rememberDialogGeometries() {
        storedDialogGeometries = AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.DIALOG_GEOMETRY));
    }

    @AfterEach
    void restoreDialogGeometries() {
        GuiActionRunner.execute(() -> Prefs.put(PrefsKey.DIALOG_GEOMETRY, storedDialogGeometries));
    }

    @Test
    void testATripleClickEntersOneNoteAsOneUndoStep() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var cleanTitle = undo.cleanTitle();
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        app.tripleClickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementCount(FIRST_LINE)).as("the three clicks enter one note").isEqualTo(notesBefore + 1);
        undo.undo();
        undo.assertUnmodified(cleanTitle, "one Undo takes the three clicks back");
        assertThat(score.elementCount(FIRST_LINE)).as("Undo removes the note").isEqualTo(notesBefore);
    }

    @Test
    void testADoubleClickWithTheGraceNoteEntersOneGraceNoteThatWaitsForItsHost() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(Actions.GRACE_EIGHTH_NOTE_ACTION);

        try {
            app.doubleClickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

            assertThat(dialogs.showingAlerts()).as("no alert shows").isEmpty();
            assertThat(score.elementCount(FIRST_LINE)).as("the two clicks enter one element").isEqualTo(notesBefore + 1);
            assertThat(score.elementsOf(FIRST_LINE).get(notesBefore).getType())
                .as("the element is the grace note")
                .isEqualTo(ElementType.GRACE_QUAVER);
            score.awaitHostCanBePlaced();
        } finally {
            app.pressKey(ESCAPE);
        }
    }

    @Test
    void testADoubleClickThatPlacesAPasteOnlyPastes() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var cleanTitle = undo.cleanTitle();
        var notesBefore = score.elementCount(FIRST_LINE);
        score.copyWithShortcut(SongFixture.THREE_NOTES.at(Place.FIRST_NOTE));
        score.enterEditMode();

        try {
            score.startPaste();

            app.doubleClickAt(score.insertionPointBefore(
                SongFixture.THREE_NOTES.at(Place.BARE_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));

            assertThat(score.elementCount(FIRST_LINE)).as("the two clicks paste one note").isEqualTo(notesBefore + 1);
            assertThat(score.isPlacementPending()).as("paste mode is over").isFalse();
            undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_PASTE, cleanTitle);
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne() {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        var notesBefore = score.elementCount(FIRST_LINE);
        var point = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);

        app.returnFromOtherApplicationWithClickAt(point);
        assertThat(score.elementCount(FIRST_LINE)).as("the click that brings the application back enters no note")
            .isEqualTo(notesBefore);

        app.clickAt(point);
        assertThat(score.elementCount(FIRST_LINE)).as("the next click at the same point enters a note")
            .isEqualTo(notesBefore + 1);
    }

    @Test
    void testTheClickThatClosesTheAboutWindowEntersNoNoteAndTheSecondClickOfTheDoubleClickEntersOne() {
        enterOneNote();
        var about = dialogs.openAbout();

        try {
            var point = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
            dialogs.assertOutside(about, point);

            assertFirstClickClosesAndSecondEntersANote(about, point);
        } finally {
            dialogs.closeAboutIfShowing(about);
        }
    }

    /** @param open opens a window with a Cancel button, over a song that has a change */
    private record CancelableWindow(String description, Supplier<? extends AbstractContainerFixture<?, ?, ?>> open) {

        @Override
        public String toString() {
            return description;
        }
    }

    private Stream<CancelableWindow> cancelableWindows() {
        return Stream.of(
            new CancelableWindow("a dialog", dialogs::openSongSettings),
            new CancelableWindow("an alert",
                () -> dialogs.awaitAlertFromMenu("File > New", item -> item.getAction() instanceof NewAction)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cancelableWindows")
    void testTheSecondClickOfADoubleClickThatClosesADialogOrAnAlertEntersANote(CancelableWindow closed) {
        enterOneNote();

        try {
            moveMainWindowToPutLowOnScreen(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
            var point = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
            var window = closed.open().get();

            try {
                dialogs.moveWindowToPutButtonAt(dialogs.cancelButton(window), point);

                assertFirstClickClosesAndSecondEntersANote(window, point);
            } finally {
                dialogs.cancelIfShowing(window);
            }
        } finally {
            app.restoreWindow();
        }
    }

    /**
     * Moves the main window down until the point is near the bottom of the screen. The system keeps
     * the title bar of a window below the menu bar, so a tall window can put its bottom buttons only
     * at a point that is low enough.
     */
    private void moveMainWindowToPutLowOnScreen(Point screenPoint) {
        GuiActionRunner.execute(() -> {
            var frame = MainFrame.getInstance();
            var usable = AppDriver.usableScreenBounds(frame.getGraphicsConfiguration());
            var down = (int) usable.getMaxY() - SPACE_BELOW_LOW_POINT - screenPoint.y;
            frame.setLocation(frame.getX(), frame.getY() + down);
        });
        app.robot().waitForIdle();
        app.pause();
    }

    /** The gesture must forget this entry, so a test of that proves nothing without it. */
    private void enterOneNote() {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.selectDuration(Actions.QUARTER_NOTE_ACTION);
        var notesBefore = score.elementCount(FIRST_LINE);

        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementCount(FIRST_LINE)).as("the click before the window opens enters a note")
            .isEqualTo(notesBefore + 1);
    }

    /** @param point where a click closes the window, and where a click on the score enters a note */
    private void assertFirstClickClosesAndSecondEntersANote(AbstractContainerFixture<?, ?, ?> window, Point point) {
        var notesBefore = score.elementCount(FIRST_LINE);

        var clickCount = clickCountOfLastPressOnLineDuring(() -> app.doubleClickInPresentStateAt(point));

        assertThat(dialogs.isShowing(window)).as("the window still shows").isFalse();
        assertThat(clickCount)
            .as("the click count of the last press on the score; with 1, the test proves nothing")
            .isEqualTo(DOUBLE_CLICK);
        assertThat(score.elementCount(FIRST_LINE)).as("only the second click enters a note")
            .isEqualTo(notesBefore + 1);
    }

    /** Answers 0 when the first line gets no press. */
    private int clickCountOfLastPressOnLineDuring(Runnable clicks) {
        var lineComponent = AppDriver.readOnEventThread(() -> score.lineComponentOf(FIRST_LINE));
        var clickCount = new AtomicInteger();
        var listener = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                clickCount.set(e.getClickCount());
            }
        };

        GuiActionRunner.execute(() -> lineComponent.addMouseListener(listener));

        try {
            clicks.run();
        } finally {
            GuiActionRunner.execute(() -> lineComponent.removeMouseListener(listener));
        }

        return clickCount.get();
    }

    @Test
    void testAClickOnANoteOfASelectedRangeSelectsOnlyThatNote() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var firstNote = fixture.at(Place.FIRST_NOTE);
        score.selectRange(firstNote, fixture.at(Place.SECOND_NOTE));

        app.clickAt(score.elementScreenPoint(firstNote));

        assertSelected("only the clicked note is selected", ElementRange.single(firstNote.elementIndex()));
    }

    @Test
    void testAShiftPressedAfterTheMouseButtonDoesNotExtendTheSelection() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var firstNote = fixture.at(Place.FIRST_NOTE);
        var secondNote = fixture.at(Place.SECOND_NOTE);
        var thirdNote = fixture.at(Place.THIRD_NOTE);
        score.selectRange(firstNote, secondNote);
        assertSelected("the Shift-click extends the selection",
            new ElementRange(firstNote.elementIndex(), secondNote.elementIndex()));

        app.clickWithShiftAfterPressAt(score.elementScreenPoint(thirdNote));

        assertSelected("only the third note is selected", ElementRange.single(thirdNote.elementIndex()));
    }

    private void assertSelected(String description, ElementRange expected) {
        var selection = score.selection();
        assertThat(selection).as(description).isNotNull();
        assertThat(selection.range()).as(description).isEqualTo(expected);
    }
}
