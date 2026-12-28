/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.e2e;

import java.util.Collection;
import java.util.stream.Stream;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.component.InsertionPointBanner;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;

/**
 * When Paste is offered, what a paste asks or refuses before it changes the song, that a switch to
 * another application cancels a waiting paste, and that a paste cancelled between a press and its
 * release changes nothing.
 */
class PasteTest extends E2ETest {

    /** The window can grow by all of this, but its minimum size leaves it little room to shrink. */
    private static final int WINDOW_WIDENING_PX = 120;

    /** Each center is rounded down from a width that can be odd. */
    private static final int CENTERING_TOLERANCE_PX = 1;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testCopyingALonePairedGraceNoteLeavesNothingToPaste() {
        var fixture = SongFixture.GRACE_PAIR;
        score.loadFixture(fixture);
        score.copyWithShortcut(fixture.at(Place.HOST_NOTE));
        assertThat(isPasteEnabled()).as("Paste is offered after a note is copied").isTrue();

        score.selectNote(fixture.at(Place.GRACE_NOTE));
        var selection = score.selection();
        assertThat(selection).isNotNull();
        assertThat(selection.range()).as("the grace note alone is selected")
            .isEqualTo(ElementRange.single(fixture.at(Place.GRACE_NOTE).elementIndex()));

        app.pressShortcut(AppDriver.actions().copyAction);

        assertThat(isPasteEnabled()).as("the clipboard is empty").isFalse();
    }

    @Test
    void testAPasteThatDoesNotFitShowsAnAlertAndKeepsPasteMode() {
        var fixture = SongFixture.FULL_LINE;
        score.loadFixture(fixture);
        var cleanTitle = undo.cleanTitle();
        var elementsBefore = score.elementsOf(ScoreDriver.FIRST_LINE);
        // The line has room for one more note, so the paste takes two.
        score.selectRange(fixture.at(Place.FIRST_NOTE), fixture.at(Place.SECOND_NOTE));
        app.pressShortcut(AppDriver.actions().copyAction);

        try {
            score.startPaste();
            app.clickAt(score.insertionPointBefore(fixture.at(Place.FIRST_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));

            var alert = dialogs.awaitAlert();
            alert.requireTitle(Strings.get(Strings.ALERT_TITLE_INSERT_ERROR));
            assertThat(dialogs.messageOf(alert)).isEqualTo(Strings.get(Strings.ERROR_LINE_FULL_PASTE));
            dialogs.dismissAlert(alert);

            assertThat(score.isPlacementPending()).as("the user can pick another point").isTrue();
            assertThat(score.elementsOf(ScoreDriver.FIRST_LINE)).as("nothing is pasted").isEqualTo(elementsBefore);
            undo.assertUnmodified(cleanTitle, "after the alert");
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testATempoChangePastedBeforeTheFirstNoteAsksAboutTheStartingTempo() {
        var fixture = SongFixture.TEMPO_CHANGE_ON_SECOND_NOTE;
        score.loadFixture(fixture);
        var cleanTitle = undo.cleanTitle();
        var elementCount = score.elementCount(ScoreDriver.FIRST_LINE);
        score.copyWithShortcut(fixture.at(Place.MARKED_NOTE));

        try {
            score.startPaste();
            app.clickAt(score.insertionPointBefore(fixture.at(Place.FIRST_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));

            var prompt = dialogs.awaitAlert();
            prompt.requireTitle(Strings.get(Strings.CONFIRM_TITLE_STARTING_TEMPO));
            dialogs.pressButtonWithKey(prompt, Strings.BUTTON_UPDATE);

            assertThat(score.elementCount(ScoreDriver.FIRST_LINE)).as("the note is pasted")
                .isEqualTo(elementCount + 1);
            undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_PASTE, cleanTitle);
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testABarlinePastedAtTheStartOfTheSongIsLeftOut() {
        var fixture = SongFixture.BREATH_MARK_BEFORE_BARLINE;
        score.loadFixture(fixture);
        var cleanTitle = undo.cleanTitle();
        var typesBefore = score.elementTypes(ScoreDriver.FIRST_LINE);
        var lastNote = fixture.at(Place.LAST_NOTE);
        var typesAfterPaste = Stream.concat(Stream.of(typesBefore.get(lastNote.elementIndex())), typesBefore.stream())
            .toList();
        score.selectRange(fixture.at(Place.BARLINE), lastNote);
        app.pressShortcut(AppDriver.actions().copyAction);
        score.deselectAll();

        try {
            score.startPaste();
            app.clickAt(score.insertionPointBefore(fixture.at(Place.FIRST_NOTE), ScoreDriver.MIDDLE_STAFF_LINE));

            assertThat(score.elementTypes(ScoreDriver.FIRST_LINE)).as("the note is pasted, the barline is not")
                .isEqualTo(typesAfterPaste);
            undo.assertOneUndoStep(Strings.ACTION_EDIT_OP_PASTE, cleanTitle);
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testAReleaseAfterEscapeCancelsAPasteEntersNothingInEditMode() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        var cleanTitle = undo.cleanTitle();
        var elementsBefore = score.elementsOf(ScoreDriver.FIRST_LINE);
        score.copyWithShortcut(fixture.at(Place.FIRST_NOTE));
        score.enterEditMode();

        try {
            score.startPaste();
            app.robot().pressMouse(
                score.insertionPoint(ScoreDriver.FIRST_LINE, ScoreDriver.MIDDLE_STAFF_LINE), LEFT_BUTTON);
            app.pause();
        } finally {
            score.cancelPendingPlacement();
            app.robot().releaseMouseButtons();
            app.pause();
        }

        assertThat(score.isPlacementPending()).as("Escape cancels the paste").isFalse();
        assertThat(score.elementsOf(ScoreDriver.FIRST_LINE)).as("the release enters no note")
            .isEqualTo(elementsBefore);
        undo.assertUnmodified(cleanTitle, "after the release");
    }

    @Test
    void testASwitchToAnotherApplicationCancelsAPasteThatWaitsForItsPlace() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.copyWithShortcut(fixture.at(Place.FIRST_NOTE));

        try {
            score.startPaste();
            assertThat(score.isPlacementPending()).as("the paste waits for its place").isTrue();

            app.switchToOtherApplicationAndBack();

            assertThat(score.isPlacementPending()).as("the switch cancels the paste").isFalse();
        } finally {
            score.cancelPendingPlacement();
        }
    }

    @Test
    void testTheModeButtonIsDisabledWhileAPasteWaitsForItsPlace() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.copyWithShortcut(fixture.at(Place.FIRST_NOTE));

        try {
            score.startPaste();

            assertThat(score.isModeCycleButtonEnabled()).as("the mode button while the paste waits").isFalse();
        } finally {
            score.cancelPendingPlacement();
        }

        assertThat(score.isModeCycleButtonEnabled()).as("the mode button after the paste is cancelled").isTrue();
    }

    @Test
    void testThePasteMessageLeavesWhenThePasteIsCancelled() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.copyWithShortcut(fixture.at(Place.FIRST_NOTE));

        try {
            score.startPaste();
            assertThat(showingBanners()).as("the message shows while the paste waits").hasSize(1);
        } finally {
            score.cancelPendingPlacement();
        }

        assertThat(showingBanners()).as("the message leaves with the paste").isEmpty();
    }

    @Test
    void testThePasteMessageStaysCenteredOverTheScoreWhenTheWindowIsResized() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.copyWithShortcut(fixture.at(Place.FIRST_NOTE));

        try {
            score.startPaste();
            var widthBefore = scoreViewportWidth();

            GuiActionRunner.execute(() -> {
                var frame = MainFrame.getInstance();
                frame.setSize(frame.getWidth() + WINDOW_WIDENING_PX, frame.getHeight());
            });
            app.robot().waitForIdle();
            app.pause();

            assertThat(scoreViewportWidth()).as("the view of the score is wider").isGreaterThan(widthBefore);
            assertThat(bannerOffsetFromScoreCenter()).as("the message is centered over the score")
                .isBetween(-CENTERING_TOLERANCE_PX, CENTERING_TOLERANCE_PX);
        } finally {
            score.cancelPendingPlacement();
            app.restoreWindow();
        }
    }

    private Collection<InsertionPointBanner> showingBanners() {
        return AppDriver.readOnEventThread(() -> app.showingComponentsOf(InsertionPointBanner.class));
    }

    private int scoreViewportWidth() {
        return AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getScrollPane().getViewport().getWidth());
    }

    /** The distance from the center of the score's view to the center of what the banner draws. */
    private int bannerOffsetFromScoreCenter() {
        var banner = showingBanners().iterator().next();

        return AppDriver.readOnEventThread(() -> {
            var message = banner.getComponent(0);
            var viewport = ScoreDriver.scoreView().getScrollPane().getViewport();

            return (message.getLocationOnScreen().x + message.getWidth() / 2)
                - (viewport.getLocationOnScreen().x + viewport.getWidth() / 2);
        });
    }

    private static boolean isPasteEnabled() {
        return AppDriver.readOnEventThread(AppDriver.actions().pasteAction::isEnabled);
    }
}
