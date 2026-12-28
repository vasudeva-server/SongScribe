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
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.Accidental;
import songscribe.dom.ArticulationType;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Slide;
import songscribe.dom.StaffElement;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.TitleKind;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.GraceEntry;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;
import static org.assertj.swing.core.MouseButton.RIGHT_BUTTON;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;

/**
 * Grace entry from the press that places a grace note to the click that places its host, with
 * real mouse events. A grace note whose entry ends without a host never stays on the line, and a
 * grace note pressed in front of an existing pair forms a second pair in front of it. A grace note is
 * entered only from a gap: on a note, no preview shows and a click enters nothing. Once a host
 * is placed, the toolbar shows the duration that is current. A change of the song ends the entry.
 * A click to the right of the grace note where no preview of the host shows removes the grace note
 * with no alert and no undo step.
 * A bare host placed at the grace note's staff position, which would sound its pitch, is refused
 * with the same-pitch error and leaves the song as it was; which hosts sound that pitch is
 * unit-tested on {@link songscribe.dom.ProvisionalInsertion}. While a grace note waits for its host, a
 * double-click on the title opens no dialog.
 */
class GraceEntryTest extends E2ETest {

    /** A staff position other than the middle line, so a host never sounds its grace note's pitch. */
    private static final StaffPosition HOST_STAFF_POSITION = new StaffPosition(2);

    /** A staff position for the second pair's host, distinct from both other positions. */
    private static final StaffPosition SECOND_HOST_STAFF_POSITION = new StaffPosition(-2);

    private static final int FIRST_LINE = ScoreDriver.FIRST_LINE;

    /** Where the pair of {@link SongFixture#GRACE_PAIR} starts once a grace note is placed in front of it. */
    private static final ElementLocation PAIR_BEHIND_A_NEW_GRACE_NOTE = new ElementLocation(FIRST_LINE, 1);

    /** How far left of the press a drag ends, enough to leave the slot it pressed in. */
    private static final int DRAG_LEFT_VIEW_PX = 40;

    /** How far right of the next note's center a drag ends, to connect to that note. */
    private static final int DRAG_PAST_THE_NEXT_NOTE_VIEW_PX = 10;

    /** How far the mouse moves during a press that still counts as a click. */
    private static final int MOVE_WITHIN_A_CLICK_VIEW_PX = 1;

    private static final int NOTES_IN_A_PAIR = 2;

    /** How many pixel rows of a line's ink, from the top, hold the stroke of an ending's bracket. */
    private static final int BRACKET_STROKE_VIEW_PX = 2;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(app);
    private final PlaybackDriver playback = new PlaybackDriver();

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testAGraceNotePressedAndDraggedAwayIsRemovedOnRelease() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var before = score.elementsOf(FIRST_LINE);

        score.selectDuration(AppDriver.graceEighthNoteAction());
        var press = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
        app.robot().pressMouse(press, LEFT_BUTTON);
        holdForADrag();
        assertAGraceNoteWasPlaced(before.size());
        app.robot().moveMouse(new Point(press.x - DRAG_LEFT_VIEW_PX, press.y));
        app.pause();
        app.robot().releaseMouseButtons();
        app.pause();

        assertThat(score.elementsOf(FIRST_LINE))
            .as("a grace note pressed and then dragged away is removed on release")
            .containsExactlyElementsOf(before);
    }

    @Test
    void testAGraceNotePressedAndDraggedOntoTheNextNotePairsWithItOnRelease() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var firstNote = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        var graceIndex = firstNote.elementIndex() + 1;
        var expected = new ArrayList<>(lineNotes());
        var elementCountBefore = score.elementsOf(FIRST_LINE).size();

        dragAGraceNoteOntoTheNextNote(score.insertionPointAfter(firstNote, HOST_STAFF_POSITION), graceIndex);

        assertThat(score.elementsOf(FIRST_LINE)).as("the line gains one element").hasSize(elementCountBefore + 1);
        var notes = lineNotes();
        var graceNote = (NoteElement) notes.get(graceIndex);
        expected.add(graceIndex, graceNote);
        assertThat(notes).as("the release adds the grace note alone").containsExactlyElementsOf(expected);
        assertThat(AppDriver.readOnEventThread(graceNote::getSlide))
            .as("the grace note is paired with the next note")
            .isEqualTo(Slide.GLISSANDO);
    }

    @Test
    void testAGraceNoteHeldOverTheNextNoteShowsTheirGlissando() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var firstNote = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        var graceIndex = firstNote.elementIndex() + 1;
        var elementCountBefore = score.elementsOf(FIRST_LINE).size();
        var press = score.insertionPointAfter(firstNote, HOST_STAFF_POSITION);

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.robot().pressMouse(press, LEFT_BUTTON);

        try {
            holdForADrag();
            assertAGraceNoteWasPlaced(elementCountBefore);
            var graceBounds = score.elementBoundsInLine(new ElementLocation(FIRST_LINE, graceIndex));
            var nextBounds = score.elementBoundsInLine(new ElementLocation(FIRST_LINE, graceIndex + 1));
            assertThat(hasPreviewColorBetween(graceBounds, nextBounds))
                .as("no glissando shows before the drag").isFalse();

            var nextNote = score.elementScreenPoint(new ElementLocation(FIRST_LINE, graceIndex + 1));
            app.robot().moveMouse(new Point(nextNote.x + DRAG_PAST_THE_NEXT_NOTE_VIEW_PX, press.y));
            app.pause();

            assertThat(hasPreviewColorBetween(graceBounds, nextBounds))
                .as("the glissando shows between the two notes while the button is held").isTrue();
        } finally {
            app.robot().releaseMouseButtons();
            app.pause();
        }
    }

    private boolean hasPreviewColorBetween(Rectangle left, Rectangle right) {
        var lineComponent = AppDriver.readOnEventThread(() -> score.lineComponentOf(FIRST_LINE));
        var image = capture(lineComponent);
        var between = new Rectangle(left.x + left.width, 0, right.x - left.x - left.width, image.getHeight());

        return containsColor(image, between, ScoreColors.getPreviewElementColor());
    }

    @Test
    void testAGraceNoteDraggedOntoAnAccentedNoteShowsItsAccentInTheToolbarAndThePreview() {
        var fixture = SongFixture.DECORATED_NOTES;
        score.loadFixture(fixture);
        var accented = fixture.at(Place.ACCENT_NOTE);
        var press = score.insertionPointAfter(fixture.at(Place.FERMATA_NOTE), HOST_STAFF_POSITION);

        dragAGraceNoteOntoTheNextNote(press, accented.elementIndex());

        assertThat(app.isButtonSelected(AppDriver.actions().accentAction)).as("the toolbar shows the accent of the host").isTrue();
        var preview = (NoteElement) AppDriver.readOnEventThread(() -> ScoreDriver.previewManager().getPreviewElement());
        assertThat(AppDriver.readOnEventThread(() -> preview.hasArticulation(ArticulationType.ACCENT)))
            .as("the preview takes the accent before any other choice")
            .isTrue();
    }

    @Test
    void testAGraceNoteDraggedOntoANoteWithAFermataLeavesTheFermataItemUnchecked() {
        var fixture = SongFixture.DECORATED_NOTES;
        score.loadFixture(fixture);
        var marked = fixture.at(Place.FERMATA_NOTE);

        dragAGraceNoteOntoTheNextNote(score.insertionPointBefore(marked, HOST_STAFF_POSITION), marked.elementIndex());

        var graceNote = (NoteElement) lineNotes().get(marked.elementIndex());
        assertThat(AppDriver.readOnEventThread(graceNote::getSlide))
            .as("the grace note is paired with the note that has the fermata")
            .isEqualTo(Slide.GLISSANDO);
        assertThat(app.isMenuItemChecked(AppDriver.actions().fermataAction))
            .as("the Fermata menu item is checked, with nothing selected")
            .isFalse();
    }

    /**
     * Presses a grace note at {@code press} and drags it onto the note that was at
     * {@code graceIndex}, then releases.
     */
    private void dragAGraceNoteOntoTheNextNote(Point press, int graceIndex) {
        var elementCountBefore = score.elementsOf(FIRST_LINE).size();
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.robot().pressMouse(press, LEFT_BUTTON);
        holdForADrag();
        assertAGraceNoteWasPlaced(elementCountBefore);
        var nextNote = score.elementScreenPoint(new ElementLocation(FIRST_LINE, graceIndex + 1));
        app.robot().moveMouse(new Point(nextNote.x + DRAG_PAST_THE_NEXT_NOTE_VIEW_PX, press.y));
        app.pause();
        app.robot().releaseMouseButtons();
        app.pause();
    }

    @Test
    void testAGraceNotePressedBetweenTwoNotesWaitsThereForItsHost() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var firstNote = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        var graceNote = new ElementLocation(FIRST_LINE, firstNote.elementIndex() + 1);
        var hostIndex = graceNote.elementIndex() + 1;
        var expected = new ArrayList<>(lineNotes());

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPointAfter(firstNote, ScoreDriver.MIDDLE_STAFF_LINE));

        var withGraceNote = lineNotes();
        var placedGraceNote = withGraceNote.get(graceNote.elementIndex());
        expected.add(graceNote.elementIndex(), placedGraceNote);
        assertThat(placedGraceNote.getType())
            .as("the click places a grace note after the first note")
            .isEqualTo(ElementType.GRACE_QUAVER);
        assertThat(withGraceNote)
            .as("the grace note stands between the first and the second note")
            .containsExactlyElementsOf(expected);
        score.awaitHostCanBePlaced();

        app.clickAt(score.insertionPointAfter(graceNote, HOST_STAFF_POSITION));

        var withHost = lineNotes();
        var host = (NoteElement) withHost.get(hostIndex);
        expected.add(hostIndex, host);
        assertThat(AppDriver.readOnEventThread(host::getStaffPosition))
            .as("the note directly after the grace note is the host that the click placed")
            .isEqualTo(HOST_STAFF_POSITION);
        assertThat(withHost)
            .as("the host is the only note that the click adds")
            .containsExactlyElementsOf(expected);
    }

    @Test
    void testAGraceNoteTakesThePitchThatTheHoverShowed() {
        score.newSong();
        score.selectDuration(AppDriver.graceEighthNoteAction());

        app.robot().moveMouse(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        app.pause();
        var press = score.insertionPoint(FIRST_LINE, HOST_STAFF_POSITION);
        app.robot().moveMouse(press);
        app.pause();

        var shown = (NoteElement) AppDriver.readOnEventThread(() -> ScoreDriver.previewManager().getPreviewElement());
        assertThat(AppDriver.readOnEventThread(shown::getStaffPosition))
            .as("the preview shows the pitch under the pointer")
            .isEqualTo(HOST_STAFF_POSITION);

        app.clickAt(press);

        var grace = (NoteElement) lineNotes().getFirst();
        assertThat(grace.getType()).as("the click places a grace note").isEqualTo(ElementType.GRACE_QUAVER);
        assertThat(AppDriver.readOnEventThread(grace::getStaffPosition))
            .as("the grace note has the pitch that the preview showed")
            .isEqualTo(HOST_STAFF_POSITION);
    }

    @Test
    void testEscapeBeforeTheHostRemovesTheGraceNoteAndPlacesThePreviewAgain() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var before = score.elementsOf(FIRST_LINE);
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        assertAGraceNoteWasPlaced(before.size());

        pressEscape();

        assertThat(score.elementsOf(FIRST_LINE))
            .as("Escape before the host is placed removes the grace note")
            .containsExactlyElementsOf(before);
        assertThat(score.previewHover())
            .as("the preview is after the last note, where the pointer is")
            .isNotNull()
            .extracting(hover -> hover.slot().index())
            .isEqualTo(notesBefore);
        assertThat(score.isGhostShowing()).as("the preview shows").isTrue();
    }

    @Test
    void testWithTheGraceNoteToolANoteUnderThePointerShowsNoPreviewAndAClickEntersNothing() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var before = score.elementsOf(FIRST_LINE);
        score.selectDuration(AppDriver.graceEighthNoteAction());
        var note = score.elementScreenPoint(SongFixture.THREE_NOTES.at(Place.SECOND_NOTE));

        app.robot().moveMouse(note);
        app.pause();

        assertThat(score.isGhostShowing()).as("the note shows a preview").isFalse();
        assertThat(GuiActionRunner.execute(() -> ScoreDriver.previewManager().replacementTargetLocation()))
            .as("the element that a click would replace")
            .isNull();

        app.clickAt(note);

        assertThat(score.elementsOf(FIRST_LINE)).as("the click enters nothing").containsExactlyElementsOf(before);
        assertThat(score.isGraceEntryInProgress()).as("the click starts a grace entry").isFalse();
    }

    @Test
    void testTheGraceNoteButtonStaysDisabledWhenEscapeEndsGraceEntryDuringPlayback() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        var before = score.elementsOf(FIRST_LINE);
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        try {
            playback.awaitPlaybackStart();

            pressEscape();

            assertThat(score.isGraceEntryInProgress()).as("Escape ends grace entry").isFalse();
            assertThat(score.elementsOf(FIRST_LINE))
                .as("Escape removes the grace note")
                .containsExactlyElementsOf(before);
            assertThat(playback.isPlaying()).as("the song is still playing").isTrue();
            assertThat(app.isEnabled(AppDriver.graceEighthNoteAction()))
                .as("the grace note button is enabled during playback")
                .isFalse();
        } finally {
            playback.stopPlayback();
        }
    }

    @Test
    void testTheModeButtonStaysDisabledWhenPlaybackStopsDuringGraceEntry() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();

        try {
            assertThat(score.isModeCycleButtonEnabled())
                .as("the mode button is disabled while a grace note waits for its host")
                .isFalse();

            app.clickToolbarButton(PlaybackDriver.actions().playStop());

            try {
                playback.awaitPlaybackStart();
            } finally {
                playback.stopPlayback();
            }

            playback.awaitPlaybackStop();
            assertThat(score.isModeCycleButtonEnabled())
                .as("the mode button stays disabled after playback stops")
                .isFalse();
        } finally {
            pressEscape();
        }

        assertThat(score.isModeCycleButtonEnabled()).as("the mode button is enabled after grace entry").isTrue();
    }

    @Test
    void testARightClickWhileTheGraceNoteIsHeldDoesNotReleaseIt() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var before = score.elementsOf(FIRST_LINE);
        score.selectDuration(AppDriver.graceEighthNoteAction());
        var press = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
        app.robot().pressMouse(press, LEFT_BUTTON);

        try {
            app.pause();
            app.robot().pressMouse(RIGHT_BUTTON);
            app.robot().releaseMouse(RIGHT_BUTTON);
            app.pause();
            holdForADrag();
            app.robot().moveMouse(new Point(press.x - DRAG_LEFT_VIEW_PX, press.y));
            app.pause();
        } finally {
            app.robot().releaseMouseButtons();
            app.pause();
        }

        assertThat(score.elementsOf(FIRST_LINE))
            .as("the grace note is still held after the right click, so the drag away removes it")
            .containsExactlyElementsOf(before);
    }

    @Test
    void testAClickDuringPlaybackLeavesTheGraceNoteWaitingForItsHost() {
        score.loadFixture(SongFixture.REST_AND_QUARTER_NOTES);
        var sizeBefore = score.elementsOf(FIRST_LINE).size();
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        try {
            playback.awaitPlaybackStart();

            app.clickAt(score.insertionPoint(FIRST_LINE, HOST_STAFF_POSITION));

            assertThat(playback.isPlaying()).as("the song is still playing").isTrue();
            assertAGraceNoteWasPlaced(sizeBefore);
            assertThat(score.isGraceEntryInProgress()).as("the grace note still waits for its host").isTrue();
        } finally {
            playback.stopPlayback();
            pressEscape();
        }
    }

    @Test
    void testAReleaseAfterEscapeRemovesTheGraceNoteEntersNothing() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var before = score.elementsOf(FIRST_LINE);

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.robot().pressMouse(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE), LEFT_BUTTON);

        try {
            app.pause();
            assertAGraceNoteWasPlaced(before.size());
            pressEscape();
        } finally {
            app.robot().releaseMouseButtons();
            app.pause();
        }

        assertThat(score.elementsOf(FIRST_LINE))
            .as("the line is as it was before the press")
            .containsExactlyElementsOf(before);
    }

    @Test
    void testTheMouseOnAnotherLineShowsNoPreviewWhileTheGraceNoteWaits() {
        score.loadFixture(SongFixture.MANY_LINES);
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();

        try {
            assertThat(score.previewHover()).as("the preview has a place on the line of the grace note").isNotNull();
            assertThat(score.isGhostShowing()).as("the line of the grace note shows the preview").isTrue();

            app.robot().moveMouse(score.insertionPoint(ScoreDriver.SECOND_LINE, HOST_STAFF_POSITION));
            app.pause();

            assertThat(score.previewHover()).as("another line shows no preview").isNull();
            assertThat(score.isGraceEntryInProgress()).as("the grace note still waits for its host").isTrue();
        } finally {
            pressEscape();
        }
    }

    private void pressEscape() {
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
    }

    private void assertAGraceNoteWasPlaced(int sizeBefore) {
        assertThat(score.elementsOf(FIRST_LINE))
            .as("the press or click places a grace note")
            .hasSize(sizeBefore + 1)
            .anyMatch(element -> element.getType() == ElementType.GRACE_QUAVER);
    }

    @Test
    void testAFileOpenedBeforeTheHostEndsGraceEntryAndEnablesTheCommandsThatItDisables() throws URISyntaxException {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();
        assertThat(app.isEnabled(AppDriver.actions().songSettingsAction))
            .as("grace entry disables Song Settings")
            .isFalse();

        app.openFile(Fixtures.file(SongFixture.GRACE_PAIR.fileName()));

        assertThat(score.isGraceEntryInProgress()).as("grace entry is over when the new song shows").isFalse();
        assertThat(app.isEnabled(AppDriver.actions().songSettingsAction))
            .as("Song Settings is enabled on the new song")
            .isTrue();
    }

    @Test
    void testADoubleClickOnTheTitleDuringGraceEntryOpensNoDialog() {
        score.loadFixture(SongFixture.TITLE_AND_SUBTITLE);
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();

        try {
            app.doubleClickAt(score.titleScreenPoint(TitleKind.TITLE));

            assertThat(dialogs.showingDialogs()).as("no dialog opens").isEmpty();
            assertThat(score.isGraceEntryInProgress()).as("the grace note still waits for its host").isTrue();
        } finally {
            pressEscape();
        }
    }

    @Test
    void testAGraceNoteWhoseHostHasNoRoomIsRemovedWithAnAlertAndNoUndoStep() {
        score.loadFixture(SongFixture.FULL_LINE);
        score.enterEditMode();
        var filled = score.elementsOf(FIRST_LINE);
        var undoLabel = undo.undoLabel();

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPointBefore(
            SongFixture.FULL_LINE.at(Place.FIRST_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));
        var optionPane = dialogs.awaitAlert();
        optionPane.requireMessage(Strings.get(Strings.ERROR_GRACE_NOTE_HOST_NO_ROOM));
        dialogs.dismissAlert(optionPane);
        app.pause();

        assertThat(score.elementsOf(FIRST_LINE))
            .as("a grace note whose host has no room is removed")
            .containsExactlyElementsOf(filled);
        assertThat(undo.undoLabel()).as("the refused grace note leaves no undo step").isEqualTo(undoLabel);
    }

    @Test
    void testAPressOnALineWithNoRoomForTheGraceNoteShowsAnAlertAndEntersNothing() {
        score.loadFixture(SongFixture.OVERFULL_LINE);
        dialogs.dismissOverflowWarning();
        score.enterEditMode();
        var filled = score.elementsOf(FIRST_LINE);
        var undoLabel = undo.undoLabel();

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPointBefore(
            SongFixture.OVERFULL_LINE.at(Place.FIRST_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));
        var optionPane = dialogs.awaitAlert();
        optionPane.requireMessage(Strings.get(Strings.ERROR_GRACE_NOTE_NO_ROOM));
        dialogs.dismissAlert(optionPane);
        app.pause();

        assertThat(score.isGraceEntryInProgress()).as("the refused press starts no grace entry").isFalse();
        assertThat(score.elementsOf(FIRST_LINE))
            .as("the refused grace note is not entered")
            .containsExactlyElementsOf(filled);
        assertThat(undo.undoLabel()).as("the refused grace note leaves no undo step").isEqualTo(undoLabel);
    }

    @Test
    void testAPlacedHostFormsAPairAndTheToolbarShowsTheQuarterNote() {
        score.newSong();
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();
        app.clickAt(score.insertionPoint(FIRST_LINE, HOST_STAFF_POSITION));

        var pair = lineNotes();
        assertThat(pair).as("the line holds one grace-host pair").hasSize(NOTES_IN_A_PAIR);
        assertThat(pair.getFirst().getType()).isEqualTo(ElementType.GRACE_QUAVER);
        assertThat(app.isButtonSelected(AppDriver.graceEighthNoteAction()))
            .as("the toolbar does not show the grace eighth once the host is placed")
            .isFalse();
        assertThat(app.isButtonSelected(AppDriver.quarterNoteAction())).as("the toolbar shows the current duration").isTrue();
    }

    @Test
    void testTheHostCarriesNoneOfTheAccidentalChosenForItsGraceNote() {
        score.newSong();
        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickToolbarButton(AppDriver.actions().sharpAction);
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();

        app.clickAt(score.insertionPoint(FIRST_LINE, HOST_STAFF_POSITION));

        var pair = lineNotes();
        assertThat(pair).as("the line holds one grace-host pair").hasSize(NOTES_IN_A_PAIR);
        var graceNote = (NoteElement) pair.getFirst();
        var host = (NoteElement) pair.getLast();
        assertThat(AppDriver.readOnEventThread(() -> graceNote.accidentalState().drawn()))
            .as("the grace note has the sharp that was chosen for it")
            .isEqualTo(Accidental.SHARP);
        // Not readOnEventThread, which takes no null.
        assertThat(GuiActionRunner.execute(() -> host.accidentalState().drawn()))
            .as("the accidental that the host draws")
            .isNull();
    }

    @Test
    void testTheFirstClickPlacesTheHostAfterAPressDuringWhichTheMouseMovedSlightly() {
        score.newSong();
        score.selectDuration(AppDriver.graceEighthNoteAction());
        var press = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
        app.drag(press, new Point(press.x + MOVE_WITHIN_A_CLICK_VIEW_PX, press.y));
        score.awaitHostCanBePlaced();

        app.clickAt(score.insertionPoint(FIRST_LINE, HOST_STAFF_POSITION));

        assertThat(lineNotes())
            .as("one click after the grace note places its host")
            .extracting(StaffElement::getType)
            .containsExactly(ElementType.GRACE_QUAVER, ElementType.CROTCHET);
    }

    @Test
    void testAShortPressLeavesTheGraceNoteWaitingHoweverFarTheMouseMoves() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var sizeBefore = score.elementsOf(FIRST_LINE).size();
        score.selectDuration(AppDriver.graceEighthNoteAction());

        try {
            dragLeftFrom(
                score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE), GraceEntry.MIN_DRAG_MILLIS - 1);

            assertAGraceNoteWasPlaced(sizeBefore);
            score.awaitHostCanBePlaced();
        } finally {
            pressEscape();
        }
    }

    @Test
    void testAReleaseAtTheTimeLimitRemovesTheGraceNoteThatWasDraggedAwayBefore() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var before = score.elementsOf(FIRST_LINE);
        score.selectDuration(AppDriver.graceEighthNoteAction());

        try {
            dragLeftFrom(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE), GraceEntry.MIN_DRAG_MILLIS);

            assertThat(score.elementsOf(FIRST_LINE))
                .as("the release removes the grace note")
                .containsExactlyElementsOf(before);
            assertThat(score.isGraceEntryInProgress()).as("grace entry is over").isFalse();
        } finally {
            pressEscape();
        }
    }

    /**
     * Presses the left button, drags to the left at once, and releases the button there. The events
     * are synthetic, because only then does the test choose their times.
     *
     * @param heldMillis the time from the press to the release
     */
    private void dragLeftFrom(Point press, long heldMillis) {
        // The real mouse shows the preview that the press places.
        app.robot().moveMouse(press);
        app.pause();

        GuiActionRunner.execute(() -> {
            var lineComponent = score.lineComponentOf(FIRST_LINE);
            var pressInLine = new Point(press);
            SwingUtilities.convertPointFromScreen(pressInLine, lineComponent);
            var dragEnd = new Point(pressInLine.x - DRAG_LEFT_VIEW_PX, pressInLine.y);
            var pressedAt = System.currentTimeMillis();

            sendLeftButtonEvent(lineComponent, MouseEvent.MOUSE_PRESSED, pressedAt, pressInLine);
            sendLeftButtonEvent(lineComponent, MouseEvent.MOUSE_DRAGGED, pressedAt, dragEnd);
            sendLeftButtonEvent(lineComponent, MouseEvent.MOUSE_RELEASED, pressedAt + heldMillis, dragEnd);
        });
        app.pause();
    }

    private static void sendLeftButtonEvent(LineComponent lineComponent, int id, long when, Point point) {
        // AWT reports the button as down in a press and a drag only, and names no button in a drag.
        var modifiers = id == MouseEvent.MOUSE_RELEASED ? 0 : InputEvent.BUTTON1_DOWN_MASK;
        var button = id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1;

        lineComponent.dispatchEvent(
            new MouseEvent(lineComponent, id, when, modifiers, point.x, point.y, 1, false, button));
    }

    @Test
    void testNoMarkerShowsInTheSlotInsideAPairAndAMarkerShowsInASlotThatAcceptsAGraceNote() {
        score.loadFixture(SongFixture.GRACE_PAIR);
        score.selectDuration(AppDriver.graceEighthNoteAction());

        var scoreView = ScoreDriver.scoreView();
        app.robot().moveMouse(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));
        app.robot().waitForIdle();
        var withMarker = PixelCapture.capture(scoreView);
        app.robot().moveMouse(app.window().target().getLocationOnScreen());
        app.robot().waitForIdle();
        var withoutMarker = PixelCapture.capture(scoreView);
        assertThat(PixelCapture.samePixels(withMarker, withoutMarker))
            .as("the capture shows the insertion marker of a slot that accepts a grace note")
            .isFalse();

        app.robot().moveMouse(betweenTheNotesOfThePair());
        app.robot().waitForIdle();
        assertThat(PixelCapture.samePixels(PixelCapture.capture(scoreView), withoutMarker))
            .as("no insertion marker shows in the slot between a grace note and its host")
            .isTrue();
    }

    @Test
    void testAPressInsideAPairInsertsNothing() {
        score.loadFixture(SongFixture.GRACE_PAIR);
        var pair = lineNotes();

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(betweenTheNotesOfThePair());

        assertThat(lineNotes()).as("a press inside the pair inserts nothing").containsExactlyElementsOf(pair);
    }

    @Test
    void testAPressInFrontOfAPairFormsASecondPair() {
        score.loadFixture(SongFixture.GRACE_PAIR);
        var firstPair = lineNotes();

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPointBefore(
            SongFixture.GRACE_PAIR.at(Place.GRACE_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));
        assertThat(lineNotes())
            .as("a press in front of the pair places a grace note there")
            .extracting(StaffElement::getType)
            .containsExactly(ElementType.GRACE_QUAVER, ElementType.GRACE_QUAVER, ElementType.CROTCHET);
        score.awaitHostCanBePlaced();
        app.clickAt(score.insertionPointBefore(PAIR_BEHIND_A_NEW_GRACE_NOTE, SECOND_HOST_STAFF_POSITION));

        var elements = lineNotes();
        assertThat(elements)
            .as("the press and the click form a second grace-host pair")
            .extracting(StaffElement::getType)
            .containsExactly(ElementType.GRACE_QUAVER, ElementType.CROTCHET, ElementType.GRACE_QUAVER, ElementType.CROTCHET);
        assertThat(elements.subList(NOTES_IN_A_PAIR, NOTES_IN_A_PAIR * 2))
            .as("the first pair is unchanged, after the second")
            .containsExactlyElementsOf(firstPair);
    }

    @Test
    void testABareHostOnTheGraceNotesPitchIsRefusedWithTheSamePitchErrorAndLeavesNoStep() {
        score.newSong();

        var before = score.elementsOf(FIRST_LINE);

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

        assertAGraceNoteWasPlaced(before.size());
        score.awaitHostCanBePlaced();

        app.clickAt(score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE));

        var optionPane = dialogs.awaitAlert();
        optionPane.requireMessage(Strings.get(Strings.ERROR_GRACE_NOTE_SAME_PITCH));
        dialogs.dismissAlert(optionPane);

        assertThat(score.elementsOf(FIRST_LINE))
            .as("neither the grace note nor the host is on the line")
            .containsExactlyElementsOf(before);
        assertThat(undo.isModified())
            .as("the refused pairing leaves no undo step")
            .isFalse();
    }

    @Test
    void testAClickOnALyricRightOfTheGraceNoteRemovesItWithNoAlertAndNoUndoStep() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        var before = score.elementsOf(FIRST_LINE);
        var firstNote = SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.FIRST_NOTE);
        var graceIndex = firstNote.elementIndex() + 1;

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPointAfter(firstNote, ScoreDriver.MIDDLE_STAFF_LINE));
        assertAGraceNoteWasPlaced(before.size());
        score.awaitHostCanBePlaced();

        var graceNote = (NoteElement) score.elementsOf(FIRST_LINE).get(graceIndex);
        var lastNoteIndex = score.elementsOf(FIRST_LINE).indexOf(lineNotes().getLast());
        var hitRegions = new HitRegionDriver(score);
        var lyricPoint = hitRegions.screenPointOf(
            FIRST_LINE,
            hitRegions.lyricTarget(new ElementLocation(FIRST_LINE, lastNoteIndex), Script.LATIN));
        app.robot().moveMouse(lyricPoint);
        app.pause();

        assertThat(score.previewHover()).as("the lyric shows no preview").isNull();
        var preview = (NoteElement) AppDriver.readOnEventThread(() -> ScoreDriver.previewManager().getPreviewElement());
        assertThat(AppDriver.readOnEventThread(preview::getStaffPosition))
            .as("the preview element still has the pitch of the grace note")
            .isEqualTo(AppDriver.readOnEventThread(graceNote::getStaffPosition));

        app.clickAt(lyricPoint);

        assertThat(dialogs.showingAlerts()).as("no alert shows").isEmpty();
        assertThat(score.elementsOf(FIRST_LINE))
            .as("the click removes the grace note")
            .containsExactlyElementsOf(before);
        assertThat(score.isGraceEntryInProgress()).as("grace entry is over").isFalse();
        assertThat(undo.isModified()).as("the removed grace note leaves no undo step").isFalse();
    }

    @Test
    void testAnEndingFollowsItsNotesWhileTheHostIsPreviewed() {
        score.loadFixture(SongFixture.SPAN_MARKS);
        var endingNote = SongFixture.SPAN_MARKS.at(Place.ENDING_NOTE);
        var lineIndex = endingNote.lineIndex();
        var noteBeforeTheEnding = new ElementLocation(lineIndex, endingNote.elementIndex() - 1);
        GuiActionRunner.execute(() -> {
            var lineComponent = score.lineComponentOf(lineIndex);
            lineComponent.scrollRectToVisible(new Rectangle(lineComponent.getSize()));
        });
        app.pause();

        score.selectDuration(AppDriver.graceEighthNoteAction());
        app.clickAt(score.insertionPointAfter(noteBeforeTheEnding, ScoreDriver.MIDDLE_STAFF_LINE));
        score.awaitHostCanBePlaced();
        // The grace note took the ending note's index, so the ending's first note is one further on.
        var ending = new HitRegionDriver(score).endingTarget(new ElementLocation(lineIndex, endingNote.elementIndex() + 1));
        var committedLeftViewPx = new HitRegionDriver(score).boundsInLine(lineIndex, ending).x;
        app.robot().moveMouse(score.insertionPointAfter(endingNote, HOST_STAFF_POSITION));
        app.pause();

        var shiftViewPx = AppDriver.readOnEventThread(() ->
            Objects.requireNonNull(EditModeManager.getGraceEntry().hostPreviewOn(score.lineComponentOf(lineIndex)))
                .shiftForSubsequentElementsSs() * ScoreDriver.scoreView().getViewScale().viewPxPerSs());
        var image = PixelCapture.capture(AppDriver.readOnEventThread(() -> score.lineComponentOf(lineIndex)));
        var inkTop = PixelCapture.inkBounds(image).y;
        // The ending is the highest mark of the line, so the top rows hold its bracket alone.
        var bracket = PixelCapture.inkBounds(image.getSubimage(0, inkTop, image.getWidth(), BRACKET_STROKE_VIEW_PX));

        assertThat((double) bracket.x)
            .as("the left end of the ending's bracket slides right with its first note")
            .isGreaterThan(committedLeftViewPx + shiftViewPx / 2);
    }

    /** The screen point in the slot between the grace note of the loaded pair and its host. */
    private Point betweenTheNotesOfThePair() {
        return score.midpoint(
            SongFixture.GRACE_PAIR.at(Place.GRACE_NOTE), SongFixture.GRACE_PAIR.at(Place.HOST_NOTE));
    }

    /** Holds the pressed button long enough for the next move to be a drag of the grace note. */
    private void holdForADrag() {
        app.robot().waitForIdle();

        try {
            Thread.sleep(GraceEntry.MIN_DRAG_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private List<StaffElement> lineNotes() {
        return score.elementsOf(FIRST_LINE).stream().filter(NoteElement.class::isInstance).toList();
    }
}
