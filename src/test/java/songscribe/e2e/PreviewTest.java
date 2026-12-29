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

import java.awt.Cursor;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import javax.swing.JLabel;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.Strings;
import songscribe.dom.Accidental;
import songscribe.dom.DiatonicPitch;
import songscribe.dom.Dots;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.e2e.SongFixture.Place;
import songscribe.engraving.StaffPosition;
import songscribe.hit.HitTarget;
import songscribe.layout.PreviewSlot;
import songscribe.ui.Mode;
import songscribe.ui.ZoomStop;
import songscribe.ui.action.ToggleNotationAction;
import songscribe.ui.component.BarlinePopupButton;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.StatusBar;
import songscribe.ui.component.score.LineOverlayComponent;
import songscribe.ui.component.score.PreviewElementManager.PreviewHover;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;
import static songscribe.e2e.ScoreDriver.MIDDLE_STAFF_LINE;
import static songscribe.e2e.ScoreDriver.SECOND_LINE;
import static songscribe.e2e.ScoreDriver.THIRD_LINE;

/**
 * The preview element of note input.
 * <p>
 * It follows the pointer up and down the staff with the dot and the accidental that are chosen, and
 * the status bar names the duration and each new pitch once, without being cleared between two
 * pitches. The pointer reaches every staff position of a line, also where the staves are as near to
 * each other as they can be, and it reaches the outer half of the highest and the lowest position.
 * After a change of the song, the preview stands where the pointer is on the new layout, although
 * the mouse does not move after the click that makes the change. After a zoom from the keyboard, it
 * stands where the pointer is on the zoomed staff. After a dialog or the About window closes, it
 * stands where the pointer is, although the score heard nothing of the pointer while the window was
 * up. It also stands there when the application comes back from another one with no click, and after a
 * new document opens under a pointer at rest.
 * The pointer that is hidden at rest over the preview shows again when select mode takes the preview away.
 * After a zoom from the keyboard puts another line under the pointer, the preview still shows when the
 * mouse then moves by one pixel. While Alt is held, no preview shows, also after a change of the song,
 * and it shows again when Alt is released, or after a visit to another application that takes the
 * release. No preview shows during playback or while a paste waits for its place. A breath mark
 * clicked between two notes of a glissando is entered and removes the glissando.
 */
class PreviewTest extends E2ETest {

    /** How far right of the usual insertion point a click lands, so that the new note is not under it. */
    private static final int CLEAR_OF_NEW_NOTE_X_VIEW_PX = 60;

    /** A point this far outside the center of a position is still nearer to it than to the next one. */
    private static final int INTO_OUTER_HALF_VIEW_PX = 1;

    private static final StaffPosition BOTTOM_STAFF_LINE = new StaffPosition(StaffPosition.OUTERMOST_STAFF_LINE_SP);

    private static final StaffPosition FIRST_STEP= new StaffPosition(-1);
    private static final StaffPosition SECOND_STEP = new StaffPosition(-2);
    private static final StaffPosition THIRD_STEP = new StaffPosition(-3);

    /** Each position is one step from the one before, so each one names another pitch class. */
    private static final List<StaffPosition> HOVERED = List.of(
        FIRST_STEP, SECOND_STEP, THIRD_STEP, SECOND_STEP);

    /** The property that a label reports when its text changes. */
    private static final String TEXT_PROPERTY = "text";

    /** Far longer than the rest after which the app hides the pointer. */
    private static final int CURSOR_CHANGE_TIMEOUT_MS = 3_000;

    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final UndoDriver undo = new UndoDriver(app);
    private final DialogDriver dialogs = new DialogDriver(app);
    private final PlaybackDriver playback = new PlaybackDriver();

    @AfterEach
    void turnTheDotAndTheSignOff() {
        for (var action : List.of(AppDriver.actions().dotAction, AppDriver.actions().sharpAction)) {
            if (AppDriver.readOnEventThread(action::isSelected)) {
                app.clickToolbarButton(action);
            }
        }
    }

    @Test
    void testAPointerAtRestOverThePreviewIsHiddenUntilItMoves() {
        score.newSong();
        // Two places, so that the pointer moves wherever an earlier method left it.
        hoverAt(FIRST_STEP);
        hoverAt(MIDDLE_STAFF_LINE);
        awaitHiddenPointer();

        var points = List.of(
            score.insertionPoint(FIRST_LINE, SECOND_STEP),
            score.insertionPoint(FIRST_LINE, THIRD_STEP));

        Pause.pause(new Condition("a move shows the pointer again") {
            private int moveCount = 0;

            @Override
            public boolean test() {
                // Each check moves the mouse, because the app hides the pointer again after a short rest.
                app.robot().moveMouse(points.get(moveCount++ % points.size()));
                app.robot().waitForIdle();

                return !isPointerHiddenOverAnOverlay();
            }
        }, Timeout.timeout(CURSOR_CHANGE_TIMEOUT_MS));
    }

    @Test
    void testAPreviewThatGoesAwayUnderAPointerAtRestShowsThePointer() {
        score.newSong();
        // Two places, so that the pointer moves wherever an earlier method left it.
        hoverAt(FIRST_STEP);
        hoverAt(MIDDLE_STAFF_LINE);
        awaitHiddenPointer();

        app.pressShortcut(AppDriver.actions().cycleModeAction);

        assertThat(isPointerHiddenOverTheScore()).as("the pointer is hidden in select mode").isFalse();
    }

    private void awaitHiddenPointer() {
        Pause.pause(new Condition("the pointer at rest is hidden") {
            @Override
            public boolean test() {
                return isPointerHiddenOverTheScore();
            }
        }, Timeout.timeout(CURSOR_CHANGE_TIMEOUT_MS));
    }

    private boolean isPointerHiddenOverTheScore() {
        return AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getCursor().getType() == Cursor.CUSTOM_CURSOR);
    }

    private boolean isPointerHiddenOverAnOverlay() {
        return AppDriver.readOnEventThread(() -> app.showingComponentsOf(LineOverlayComponent.class)
            .stream()
            .anyMatch(overlay -> overlay.getCursor().getType() == Cursor.CUSTOM_CURSOR));
    }

    @Test
    void testAClickOnALineWithNoRoomShowsAnAlertAndEntersNothing() {
        score.loadFixture(SongFixture.OVERFULL_LINE);
        dialogs.dismissOverflowWarning();
        score.enterEditMode();
        var filled = score.elementsOf(FIRST_LINE);
        score.selectDuration(AppDriver.quarterNoteAction());

        app.clickAt(score.insertionPointBefore(
            SongFixture.OVERFULL_LINE.at(Place.FIRST_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));
        var alert = dialogs.awaitAlert();
        alert.requireTitle(Strings.get(Strings.ALERT_TITLE_INSERT_ERROR));
        dialogs.dismissAlert(alert);
        app.pause();

        assertThat(score.elementsOf(FIRST_LINE))
            .as("the refused note is not entered")
            .containsExactlyElementsOf(filled);
        assertThat(undo.isModified()).as("the refusal leaves an undo step").isFalse();
    }

    @Test
    void testAfterAnInsertionInAGapThePreviewStaysInThatGap() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var firstNote = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        var gapIndex = firstNote.elementIndex() + 1;

        score.selectBarline(ElementType.SINGLE_BARLINE);
        app.clickAt(score.insertionPointAfter(firstNote, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementsOf(FIRST_LINE).get(gapIndex).getType())
            .as("the click enters a barline in the gap")
            .isEqualTo(ElementType.SINGLE_BARLINE);
        var hover = requirePreviewHover();
        assertThat(hover.slot().index()).as("the preview stays after the first note").isEqualTo(gapIndex);
        assertThat(hover.slot()).as("the pointer is over no element").isInstanceOf(PreviewSlot.Beside.class);
    }

    @Test
    void testAClickOnANoteThatAnOffsetMovedAnotherNotePastReplacesThatNote() {
        var fixture = SongFixture.BEAMED_TRIPLETS_NUDGED_PAST_NEIGHBORS;
        score.loadFixture(fixture);
        var secondNoteIndex = fixture.at(Place.FIRST_NOTE).elementIndex() + 1;
        var secondNote = new ElementLocation(FIRST_LINE, secondNoteIndex);
        var elementsBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(AppDriver.quarterNoteAction());
        app.clickAt(score.elementScreenPoint(secondNote));

        assertThat(score.elementCount(FIRST_LINE)).as("the click enters no new note").isEqualTo(elementsBefore);
        assertThat(score.elementsOf(FIRST_LINE).get(secondNoteIndex).getType())
            .as("the click replaces the note under the pointer")
            .isEqualTo(ElementType.CROTCHET);
    }

    @Test
    void testAfterAnAppendThePreviewIsOverTheNewNote() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var newNoteIndex = score.elementCount(FIRST_LINE);

        score.buildNotes(AppDriver.quarterNoteAction(), ScoreDriver.MIDDLE_STAFF_LINE);

        assertOneElementEntered(FIRST_LINE, newNoteIndex);
        var hover = requirePreviewHover();
        assertThat(hover.slot().index()).as("the preview is at the new note").isEqualTo(newNoteIndex);
        assertThat(hover.slot()).as("the pointer is over the new note").isInstanceOf(PreviewSlot.OnElement.class);
    }

    @Test
    void testAnUndoPlacesThePreviewAgain() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(AppDriver.quarterNoteAction());
        var point = score.insertionPoint(FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE);
        point.translate(CLEAR_OF_NEW_NOTE_X_VIEW_PX, 0);
        app.clickAt(point);
        assertOneElementEntered(FIRST_LINE, notesBefore);

        undo.undo();

        assertThat(score.elementCount(FIRST_LINE)).as("Undo removes the note").isEqualTo(notesBefore);
        assertThat(requirePreviewHover().slot().index())
            .as("the preview is after the last note that is left")
            .isEqualTo(notesBefore);
    }

    @Test
    void testANoteThatPushesTheStaffDownTakesThePreviewOffTheStaff() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var notesBefore = score.elementCount(FIRST_LINE);

        score.selectDuration(AppDriver.quarterNoteAction());
        app.clickAt(hitRegions.screenPointOf(FIRST_LINE, new HitTarget.SongTempo()));

        assertOneElementEntered(FIRST_LINE, notesBefore);
        assertThat(score.previewHover())
            .as("the staff moved down, and the pointer is now above the highest position")
            .isNull();
    }

    @Test
    void testANoteThatRaisesTheTopOfALowerLineLeavesThePreviewOnIt() {
        score.loadFixture(SongFixture.MANY_LINES);
        var newNoteIndex = score.elementCount(SECOND_LINE);
        var thirdLineCount = score.elementCount(THIRD_LINE);

        // The room that this note needs also holds the next one, so the second staff stays in place.
        score.buildNotes(THIRD_LINE, AppDriver.quarterNoteAction(), StaffPosition.MIN);
        assertOneElementEntered(THIRD_LINE, thirdLineCount);
        score.buildNotes(SECOND_LINE, AppDriver.quarterNoteAction(), StaffPosition.MIN);

        assertOneElementEntered(SECOND_LINE, newNoteIndex);
        var hover = requirePreviewHover();
        assertThat(hover.line()).as("the preview is on the second line").isSameAs(score.lineComponentOf(SECOND_LINE));
        assertThat(hover.staffPosition()).as("the preview keeps the position of the click").isEqualTo(StaffPosition.MIN);
        assertThat(hover.slot().index()).as("the preview is at the new note").isEqualTo(newNoteIndex);
        assertThat(hover.slot()).as("the pointer is over the new note").isInstanceOf(PreviewSlot.OnElement.class);
    }

    @Test
    void testAZoomPlacesThePreviewWhereThePointerIsOnTheZoomedStaff() {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.selectDuration(AppDriver.quarterNoteAction());

        // A zoom from the keyboard keeps the top edge of the view in place. With the line at that edge,
        // the pointer moves up by a few positions only and is still on the staff after the zoom.
        score.zoomTo(ZoomStop.PERCENT_300);
        var lastNoteBounds = score.elementBoundsInView(SongFixture.THREE_NOTES.at(Place.THIRD_NOTE));
        score.scrollViewTo(new Point(
            Math.max(0, (int) lastNoteBounds.getCenterX() - score.viewRect().width / 2),
            score.lineBoundsInView(FIRST_LINE).y));

        var pointer = score.insertionPoint(FIRST_LINE, BOTTOM_STAFF_LINE);
        pointer.translate(CLEAR_OF_NEW_NOTE_X_VIEW_PX, 0);
        app.robot().moveMouse(pointer);
        app.pause();
        assertThat(requirePreviewHover().staffPosition()).as("the preview before the zoom").isEqualTo(BOTTOM_STAFF_LINE);

        app.pressShortcut(AppDriver.actions().zoomInAction);

        var positionAfterZoom = score.staffPositionAt(FIRST_LINE, pointer);
        assertThat(positionAfterZoom).as("the zoom moves the staff under the pointer").isNotEqualTo(BOTTOM_STAFF_LINE);
        assertThat(requirePreviewHover().staffPosition())
            .as("the preview is where the pointer is on the zoomed staff")
            .isEqualTo(positionAfterZoom);
    }

    @Test
    void testAfterAZoomPutsAnotherLineUnderThePointerThePreviewShowsWhenTheMouseMoves() {
        score.loadFixture(SongFixture.MANY_LINES);
        score.selectDuration(AppDriver.quarterNoteAction());

        // A zoom from the keyboard keeps the top edge of the view in place, so the line above the
        // pointer grows down to it.
        score.scrollViewTo(new Point(0, score.lineBoundsInView(FIRST_LINE).y));
        var pointer = score.insertionPoint(SECOND_LINE, StaffPosition.MIN);
        app.robot().moveMouse(pointer);
        app.pause();
        assertThat(requirePreviewHover().line())
            .as("the preview is on the second line before the zoom")
            .isSameAs(score.lineComponentOf(SECOND_LINE));

        app.pressShortcut(AppDriver.actions().zoomInAction);

        assertThat(requirePreviewHover().line())
            .as("the zoom puts the first line under the pointer")
            .isSameAs(score.lineComponentOf(FIRST_LINE));

        pointer.translate(1, 0);
        app.robot().moveMouse(pointer);
        app.pause();

        assertThat(score.isGhostShowing()).as("the preview shows after the mouse moves").isTrue();

        app.restoreWindow();
    }

    @Test
    void testNoPreviewShowsWhileAltIsHeldAlsoAfterAChangeOfTheSong() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var notesBefore = score.elementCount(FIRST_LINE);
        score.buildNotes(AppDriver.quarterNoteAction(), MIDDLE_STAFF_LINE);
        assertOneElementEntered(FIRST_LINE, notesBefore);
        hoverAt(FIRST_STEP);
        assertThat(score.isGhostShowing()).as("the preview shows before Alt is pressed").isTrue();

        sendAlt(KeyEvent.KEY_PRESSED, InputEvent.ALT_DOWN_MASK);

        try {
            assertThat(score.isGhostShowing()).as("the preview shows while Alt is held").isFalse();

            undo.undo();

            assertThat(score.elementCount(FIRST_LINE)).as("Undo removes the note").isEqualTo(notesBefore);
            assertThat(score.isGhostShowing()).as("the preview shows after Undo while Alt is held").isFalse();
        } finally {
            sendAlt(KeyEvent.KEY_RELEASED, 0);
        }

        assertThat(score.isGhostShowing()).as("the preview shows when Alt is released").isTrue();
    }

    /** Not {@link AppDriver#pressKey}, which also releases the key. */
    private void sendAlt(int id, int modifiers) {
        GuiActionRunner.execute(() -> {
            var view = ScoreDriver.scoreView();
            view.requestFocusInWindow();
            view.dispatchEvent(new KeyEvent(
                view, id, System.currentTimeMillis(), modifiers, KeyEvent.VK_ALT, KeyEvent.CHAR_UNDEFINED));
        });
        app.pause();
    }

    @Test
    void testThePreviewShowsAgainWhenTheReleaseOfAltGoesToAnotherApplication() {
        score.newSong();
        hoverAt(THIRD_STEP);
        sendAlt(KeyEvent.KEY_PRESSED, InputEvent.ALT_DOWN_MASK);
        assertThat(score.isGhostShowing()).as("the preview shows while Alt is held").isFalse();

        app.switchToOtherApplicationAndBack();

        assertThat(requirePreviewHover().staffPosition())
            .as("the preview stands where the pointer is")
            .isEqualTo(THIRD_STEP);
    }

    @Test
    void testNoPreviewShowsDuringPlaybackAndItShowsAgainAfterTheStop() {
        score.loadFixture(SongFixture.MANY_LINES);
        score.selectDuration(AppDriver.quarterNoteAction());
        hoverAt(FIRST_STEP);
        assertThat(score.isGhostShowing()).as("the preview shows before playback").isTrue();
        assertThat(score.previewHover()).as("the preview position before playback").isNotNull();

        // The key leaves the pointer on the staff, which a click on the button would not.
        app.pressShortcut(PlaybackDriver.actions().playStop());

        try {
            playback.awaitPlaybackStart();
            app.robot().waitForIdle();
            assertThat(score.isGhostShowing()).as("the preview shows during playback").isFalse();
            assertThat(score.previewHover()).as("the preview position during playback").isNull();
        } finally {
            playback.stopPlayback();
        }

        playback.awaitPlaybackStop();
        app.robot().waitForIdle();
        assertThat(score.isGhostShowing()).as("the preview shows after playback").isTrue();
        assertThat(score.previewHover()).as("the preview position after playback").isNotNull();
    }

    @Test
    void testNoPreviewShowsWhileAPasteWaitsAndItShowsAgainAfterEscape() {
        score.loadFixture(SongFixture.THREE_NOTES);
        score.copyWithShortcut(SongFixture.THREE_NOTES.at(Place.SECOND_NOTE));
        score.enterEditMode();
        score.selectDuration(AppDriver.quarterNoteAction());
        hoverAt(FIRST_STEP);
        assertThat(score.isGhostShowing()).as("the preview shows before the paste").isTrue();

        try {
            app.pressShortcut(AppDriver.actions().pasteAction);
            assertThat(score.isPlacementPending()).as("the paste waits for its place").isTrue();
            assertThat(score.isGhostShowing()).as("the preview shows while the paste waits").isFalse();
        } finally {
            score.cancelPendingPlacement();
        }

        assertThat(score.isGhostShowing()).as("the preview shows after Escape").isTrue();
    }

    @Test
    void testABreathMarkClickedBetweenTwoNotesOfAGlissandoEntersItAndRemovesTheGlissando() {
        score.newSong();
        score.buildNotes(AppDriver.quarterNoteAction(), FIRST_STEP, THIRD_STEP);
        var first = new ElementLocation(FIRST_LINE, 0);
        var second = new ElementLocation(FIRST_LINE, 1);
        // A glissando made on one selected note runs to it from the note before.
        score.selectNote(second);
        app.pressKey(ToggleNotationAction.GLISSANDO_KEYSTROKE);
        assertThat(slideOf(first)).as("the key joins the two notes").isEqualTo(Slide.GLISSANDO);
        score.deselectAll();
        score.enterEditMode();
        app.clickMenuItem(AppDriver.actions().breathMarkAction);
        var gap = score.insertionPointBefore(second, MIDDLE_STAFF_LINE);

        app.robot().moveMouse(gap);
        app.pause();
        assertThat(score.isGhostShowing()).as("the gap shows the preview").isTrue();
        app.clickAt(gap);

        assertThat(score.elementTypes(FIRST_LINE))
            .as("the breath mark stands between the notes")
            .containsExactly(ElementType.CROTCHET, ElementType.BREATH_MARK, ElementType.CROTCHET);
        assertThat(slideOf(first)).as("the glissando is removed").isNull();

        undo.undo();

        assertThat(score.elementTypes(FIRST_LINE))
            .as("one Undo removes the breath mark")
            .containsExactly(ElementType.CROTCHET, ElementType.CROTCHET);
        assertThat(slideOf(first)).as("and restores the glissando").isEqualTo(Slide.GLISSANDO);
    }

    private @Nullable Slide slideOf(ElementLocation location) {
        return GuiActionRunner.execute(() -> ((NoteElement) score.song().elementAt(location)).getSlide());
    }

    private void assertOneElementEntered(int lineIndex, int countBefore) {
        assertThat(score.elementCount(lineIndex)).as("the click enters one element").isEqualTo(countBefore + 1);
    }

    private PreviewHover requirePreviewHover() {
        var hover = score.previewHover();
        assertThat(hover).as("the preview has a place").isNotNull();
        assertThat(score.isGhostShowing()).as("a line shows the preview").isTrue();

        return Objects.requireNonNull(hover);
    }

    @Test
    void testThePreviewFollowsThePointerWithItsDotAndSignAndTheStatusBarNamesEachPitchOnce() {
        score.newSong();
        app.clickToolbarButton(AppDriver.actions().dotAction);
        app.clickToolbarButton(AppDriver.actions().sharpAction);
        hoverAt(MIDDLE_STAFF_LINE);

        var statusBar = app.robot().finder().findByType(app.window().target(), StatusBar.class, true);
        var pitchLabel = labelShowing(statusBar, DiatonicPitch.at(MIDDLE_STAFF_LINE.value()).pitchClass().name());
        var shownNames = new CopyOnWriteArrayList<String>();
        var listener = new TextListener(shownNames);
        GuiActionRunner.execute(() -> pitchLabel.addPropertyChangeListener(TEXT_PROPERTY, listener));

        var durationWords = String.join(
            " ",
            Strings.get(Strings.LABEL_ELEMENT_DOTTED),
            Strings.get(Strings.LABEL_NOTE_VALUE_QUARTER),
            Strings.get(Strings.LABEL_ELEMENT_CATEGORY_NOTE));

        try {
            for (var staffPosition : HOVERED) {
                hoverAt(staffPosition);

                var preview = (NoteElement) AppDriver.readOnEventThread(
                    () -> ScoreDriver.previewManager().getPreviewElement());
                assertThat(AppDriver.readOnEventThread(preview::getStaffPosition))
                    .as("the preview follows the pointer")
                    .isEqualTo(staffPosition);
                assertThat(AppDriver.readOnEventThread(preview::dots))
                    .as("the preview keeps its dot")
                    .isEqualTo(Dots.ONE);
                assertThat(AppDriver.readOnEventThread(() -> preview.accidentalState().drawn()))
                    .as("the preview keeps its sign")
                    .isEqualTo(Accidental.SHARP);
                assertThat(score.isGhostShowing()).as("the score shows the preview").isTrue();
                assertThat(score.previewHover()).as("the preview has a place").isNotNull();
                assertThat(score.previewHover().staffPosition()).isEqualTo(staffPosition);
                assertThat(shownTextsOf(statusBar))
                    .as("the status bar names the dot and the duration, with a capital")
                    .anySatisfy(text -> {
                        assertThat(text).endsWithIgnoringCase(durationWords);
                        assertThat(text.charAt(text.length() - durationWords.length())).isUpperCase();
                    });
            }
        } finally {
            GuiActionRunner.execute(() -> pitchLabel.removePropertyChangeListener(TEXT_PROPERTY, listener));
        }

        var hoveredLetters = HOVERED.stream()
            .map(position -> DiatonicPitch.at(position.value()).pitchClass().name())
            .toList();
        assertThat(shownNames)
            .as("the status bar names each new pitch once and is never cleared between two")
            .containsExactlyElementsOf(hoveredLetters);
    }

    @Test
    void testThePreviewStandsUnderThePointerAfterAPromptThatAPasteFollows() {
        var fixture = SongFixture.TEMPO_CHANGE_ON_SECOND_NOTE;
        score.loadFixture(fixture);
        score.copyWithShortcut(fixture.at(Place.MARKED_NOTE));
        score.enterEditMode();
        score.selectDuration(AppDriver.quarterNoteAction());
        var elementsBefore = score.elementCount(FIRST_LINE);
        var pointer = score.insertionPointBefore(fixture.at(Place.FIRST_NOTE), MIDDLE_STAFF_LINE);

        try {
            score.startPaste();
            app.clickAt(pointer);
            var prompt = dialogs.awaitAlert();
            // Answers with no move of the pointer, which a click on the button would be.
            dialogs.pressButtonByKeyboard(prompt, Strings.BUTTON_UPDATE);

            assertOneElementEntered(FIRST_LINE, elementsBefore);
            assertPreviewHasPlace(pointer);
            var positionAfterPaste = score.staffPositionAt(FIRST_LINE, pointer);
            assertThat(positionAfterPaste)
                .as("the paste moves the staff under the pointer")
                .isNotEqualTo(MIDDLE_STAFF_LINE);
            assertThat(requirePreviewHover().staffPosition())
                .as("the preview is where the pointer is on the staff after the paste")
                .isEqualTo(positionAfterPaste);
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testThePreviewStandsUnderThePointerAfterADialogCloses() {
        score.newSong();
        hoverAt(FIRST_STEP);
        var dialog = dialogs.openSongSettings();

        // The dialog is modal, so the score hears nothing of this move.
        var pointer = score.insertionPoint(FIRST_LINE, THIRD_STEP);
        app.robot().moveMouse(pointer);
        app.pause();
        // Closes the window without a move of the pointer, which a click on Cancel would be.
        app.robot().close(dialog.target());
        app.robot().waitForIdle();
        app.pause();

        assertThat(dialogs.isShowing(dialog)).as("the dialog closes").isFalse();
        assertPreviewHasPlace(pointer);
        assertThat(requirePreviewHover().staffPosition())
            .as("the preview stands where the pointer is now")
            .isEqualTo(THIRD_STEP);
    }

    @Test
    void testThePreviewStandsUnderThePointerAfterANewDocumentOpens() {
        score.newSong();
        var pointer = score.insertionPoint(FIRST_LINE, FIRST_STEP);
        hoverAt(FIRST_STEP);

        score.newSong();

        assertPreviewHasPlace(pointer);
        var hover = requirePreviewHover();
        assertThat(hover.line())
            .as("the preview is on the first line of the new song")
            .isSameAs(score.lineComponentOf(FIRST_LINE));
        assertThat(hover.staffPosition()).as("the preview stands where the pointer is").isEqualTo(FIRST_STEP);
    }

    @Test
    void testThePreviewStandsUnderThePointerAfterTheApplicationComesBackWithoutAClick() {
        score.newSong();
        hoverAt(THIRD_STEP);

        app.switchToOtherApplicationAndBack();

        assertThat(requirePreviewHover().staffPosition())
            .as("the preview stands where the pointer is")
            .isEqualTo(THIRD_STEP);
    }

    @Test
    void testThePreviewStandsUnderThePointerAfterAKeyClosesTheAboutWindow() {
        assertPreviewUnderPointerAfterAboutCloses(_ -> pressEscape());
    }

    @Test
    void testThePreviewStandsUnderThePointerAfterAClickOnTheMainWindowClosesTheAboutWindow() {
        assertPreviewUnderPointerAfterAboutCloses(about -> {
            var pointer = score.insertionPoint(FIRST_LINE, THIRD_STEP);
            dialogs.assertOutside(about, pointer);
            var elementsBefore = score.elementCount(FIRST_LINE);

            app.clickOutsideAboutAt(pointer);

            assertThat(score.elementCount(FIRST_LINE))
                .as("the click that closes the About window enters no note")
                .isEqualTo(elementsBefore);
        });
    }

    private void assertPreviewUnderPointerAfterAboutCloses(Consumer<DialogFixture> closeAbout) {
        score.newSong();
        hoverAt(FIRST_STEP);
        var about = dialogs.openAbout();

        try {
            // The score hears nothing of the pointer while the About window is up, so this move takes the preview down.
            hoverAt(THIRD_STEP);
            closeAbout.accept(about);
            app.robot().waitForIdle();

            assertThat(dialogs.isShowing(about)).as("the About window still shows").isFalse();
            assertThat(requirePreviewHover().staffPosition())
                .as("the preview stands where the pointer is now")
                .isEqualTo(THIRD_STEP);
        } finally {
            dialogs.closeAboutIfShowing(about);
        }
    }

    private void pressEscape() {
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
    }

    @Test
    void testAChoiceMadeByKeyShowsInThePreviewUnderThePointer() {
        score.newSong();
        hoverAt(MIDDLE_STAFF_LINE);

        app.pressShortcut(AppDriver.eighthNoteAction());
        app.pressShortcut(AppDriver.actions().dotAction);

        var preview = (NoteElement) AppDriver.readOnEventThread(() -> ScoreDriver.previewManager().getPreviewElement());
        assertThat(AppDriver.readOnEventThread(preview::getType))
            .as("the preview takes the duration")
            .isEqualTo(ElementType.QUAVER);
        assertThat(AppDriver.readOnEventThread(preview::dots)).as("the preview takes the dot").isEqualTo(Dots.ONE);
        assertThat(requirePreviewHover().staffPosition())
            .as("the preview stays under the pointer")
            .isEqualTo(MIDDLE_STAFF_LINE);
    }

    @Test
    void testANewDocumentPutsTheToolbarAndThePreviewBackToTheirStartState() {
        score.newSong();
        score.selectDuration(AppDriver.eighthNoteAction());
        app.pressShortcut(AppDriver.actions().dotAction);
        score.enterSelectMode();

        score.newSong();

        assertThat(AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getMode()))
            .as("a new document starts in edit mode")
            .isEqualTo(Mode.EDIT);
        assertThat(app.isButtonSelected(AppDriver.quarterNoteAction())).as("the quarter note is chosen").isTrue();
        assertThat(app.isButtonSelected(AppDriver.eighthNoteAction())).as("the eighth note is not").isFalse();
        assertThat(app.isButtonSelected(AppDriver.actions().dotAction)).as("no dot is chosen").isFalse();
        var preview = (NoteElement) AppDriver.readOnEventThread(() -> ScoreDriver.previewManager().getPreviewElement());
        assertThat(AppDriver.readOnEventThread(preview::getType))
            .as("the preview takes the start duration")
            .isEqualTo(ElementType.CROTCHET);
        assertThat(AppDriver.readOnEventThread(preview::dots)).as("the preview drops the dot").isEqualTo(Dots.NONE);
    }

    @Test
    void testADurationARestAndABarlineChosenInTurnShowInTheToolbarAndThePreview() {
        score.newSong();
        score.selectDuration(AppDriver.eighthNoteAction());
        score.enterRestMode();

        assertThat(previewType()).as("the preview is the eighth rest").isEqualTo(ElementType.QUAVER.toRest());
        var barlineButton = app.robot().finder().findByType(BarlinePopupButton.class);
        assertThat(AppDriver.readOnEventThread(barlineButton::isEnabled))
            .as("rest mode offers no barline")
            .isFalse();

        score.leaveRestMode();
        score.selectBarline(ElementType.SINGLE_BARLINE);

        assertThat(app.isButtonSelected(AppDriver.eighthNoteAction())).as("the barline takes the place of the duration").isFalse();
        assertThat(previewType()).as("the preview is the barline").isEqualTo(ElementType.SINGLE_BARLINE);
        assertThat(app.isEnabled(AppDriver.actions().restAction)).as("a barline has no rest").isFalse();

        score.selectDuration(AppDriver.eighthNoteAction());

        assertThat(app.isButtonSelected(AppDriver.actions().restAction)).as("rest mode stays off").isFalse();
        assertThat(previewType()).as("the preview is the eighth note").isEqualTo(ElementType.QUAVER);
    }

    private static ElementType previewType() {
        return AppDriver.readOnEventThread(
            () -> Objects.requireNonNull(ScoreDriver.previewManager().getPreviewElement()).getType());
    }

    @Test
    void testTheStatusBarNamesNoPitchOnceThePointerEntersTheHeader() {
        score.newSong();
        hoverAt(MIDDLE_STAFF_LINE);
        var statusBar = app.robot().finder().findByType(app.window().target(), StatusBar.class, true);
        var pitchLabel = labelShowing(statusBar, DiatonicPitch.at(MIDDLE_STAFF_LINE.value()).pitchClass().name());

        app.robot().moveMouse(score.staffHeaderPoint(FIRST_LINE));
        app.pause();

        assertThat(AppDriver.readOnEventThread(pitchLabel::getText)).as("the pitch name").isBlank();
    }

    private JLabel labelShowing(StatusBar statusBar, String text) {
        return (JLabel) app.robot().finder().find(
            statusBar, component -> component instanceof JLabel label && label.isShowing() && text.equals(label.getText()));
    }

    private List<String> shownTextsOf(StatusBar statusBar) {
        var labels = app.robot().finder().findAll(statusBar, label -> label instanceof JLabel && label.isShowing());

        return AppDriver.readOnEventThread(() -> labels.stream().map(label -> ((JLabel) label).getText()).toList());
    }

    /**
     * The failure message tells why the preview has no place. With the pointer at
     * {@code pointerOnScreen} and a mouse position in the score view, the app asked for that
     * position too early. With the pointer elsewhere, the real mouse moved it.
     */
    private void assertPreviewHasPlace(Point pointerOnScreen) {
        var read = AppDriver.readOnEventThread(() -> {
            var hover = ScoreDriver.previewManager().hover();
            var pointerInfo = MouseInfo.getPointerInfo();
            var pointerNow = pointerInfo == null ? null : pointerInfo.getLocation();
            var otherWindowAtPointer = pointerNow != null && Arrays.stream(Window.getWindows())
                .anyMatch(window -> window != MainFrame.getInstance()
                    && window.isShowing()
                    && window.getBounds().contains(pointerNow));
            var description = ("the preview has a place; mouse position in the score view: %s, pointer: %s,"
                + " pointer put at: %s, another window shows at the pointer: %s").formatted(
                    ScoreDriver.scoreView().getMousePosition(), pointerNow, pointerOnScreen, otherWindowAtPointer);

            return new PlaceRead(hover != null, description);
        });

        assertThat(read.hasPlace()).as(read.description()).isTrue();
    }

    private record PlaceRead(boolean hasPlace, String description) {}

    private void hoverAt(StaffPosition staffPosition) {
        app.robot().moveMouse(score.insertionPoint(FIRST_LINE, staffPosition));
        app.pause();
    }

    /** Records the text a label takes, in order. */
    private record TextListener(List<String> texts) implements PropertyChangeListener {

        @Override
        public void propertyChange(PropertyChangeEvent event) {
            texts.add((String) event.getNewValue());
        }
    }

    @ParameterizedTest(name = "line {0}")
    @ValueSource(ints = {0, 1, 2})
    void testEveryPositionOfALineShowsThePreviewOnThatLine(int lineIndex) {
        score.loadFixture(SongFixture.THREE_EMPTY_LINES);

        for (var value = StaffPosition.MIN.value(); value <= StaffPosition.MAX.value(); value++) {
            assertPreviewAt(lineIndex, new StaffPosition(value), 0);
        }

        assertPreviewAt(lineIndex, StaffPosition.MIN, -INTO_OUTER_HALF_VIEW_PX);
        assertPreviewAt(lineIndex, StaffPosition.MAX, INTO_OUTER_HALF_VIEW_PX);
    }

    private void assertPreviewAt(int lineIndex, StaffPosition staffPosition, int offsetYViewPx) {
        var point = score.insertionPoint(lineIndex, staffPosition);
        point.translate(0, offsetYViewPx);
        app.robot().moveMouse(point);
        app.pause();

        var where = "%d px from the center of position %d".formatted(offsetYViewPx, staffPosition.value());
        var hover = score.previewHover();
        assertThat(hover).as("the preview has a place " + where).isNotNull();
        assertThat(score.isGhostShowing()).as("a line shows the preview " + where).isTrue();
        assertThat(hover.line()).as("the line under the pointer shows the preview " + where)
            .isSameAs(score.lineComponentOf(lineIndex));
        assertThat(hover.staffPosition()).as("the preview has the position under the pointer " + where)
            .isEqualTo(staffPosition);
    }
}
