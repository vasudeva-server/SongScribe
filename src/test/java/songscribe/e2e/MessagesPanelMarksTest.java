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

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.report.ReportRows;
import songscribe.ui.action.Actions;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ReportStatus;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.score.PreviewElementManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;

/**
 * What a lint finding does in the score and to the window: the marks it draws, what the
 * Messages panel does while it stands, and what the song does to a barline left first in it.
 */
class MessagesPanelMarksTest extends MessagesPanelE2ETest {

    /** A fixture whose notes have no lyric, so its load gives findings. */
    private static final String FIXTURE_WITH_FINDINGS = "accidental-load";

    private static final int BARLINE = 1;

    private static final int DOUBLE_CLICK = 2;

    private @Nullable File openedFile = null;

    @AfterAll
    void forgetTheOpenedFile() {
        var file = openedFile;

        if (file != null) {
            GuiActionRunner.execute(() -> {
                RecentDocumentsManager.remove(file.toPath().toAbsolutePath());
                MainFrame.getInstance().setCurrentFile(null);
            });
        }
    }

    @Test
    void testAMissingLyricMarkTakesNoHorizontalSpace() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        giveLyric(0);
        giveLyric(2);
        missingLyricScreenPoint(LINE, 1);
        var withTheMark = elementXs();

        giveLyric(1);
        assertThat(findings()).as("the lyric removes the mark").isEmpty();

        assertThat(elementXs()).as("the notes do not move when the mark goes").isEqualTo(withTheMark);
    }

    @Test
    void testADoubleClickOnTheMarkOpensTheLyricEditorOnThatNote() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);

        robot.click(missingLyricScreenPoint(LINE, 0), LEFT_BUTTON, DOUBLE_CLICK);
        pause();

        assertEditorOn(LINE, 0, "a double-click on the \"?\" opens the editor on its note");
        closeEditor();
    }

    @Test
    void testOpeningAFileWithFindingsShowsTheHiddenPanel() throws Exception {
        var file = Fixtures.file(FIXTURE_WITH_FINDINGS);
        var loadedStatus = GuiActionRunner.execute(() -> {
            var loaded = Fixtures.load(FIXTURE_WITH_FINDINGS);
            var song = loaded.song();
            song.getLinter().lint();

            return ReportStatus.of(ReportRows.of(song, loaded.report()));
        });
        assertThat(loadedStatus).as("the fixture's load gives findings").isNotEqualTo(ReportStatus.EMPTY);

        resetSong();
        hideMessagesPanel();

        openedFile = file;
        GuiActionRunner.execute(() -> MainFrame.getInstance().handleOpenFile(file));
        pause();

        assertThat(isMessagesPanelVisible()).as("opening the file shows the panel").isTrue();
    }

    @Test
    void testABarlineLeftFirstIsRemovedAndOneUndoRestoresIt() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        selectDuration(actionFor(Actions.BARLINE_ACTIONS, ElementType.SINGLE_BARLINE));
        clickAt(insertionPoint(LINE, MIDDLE_STAFF_LINE));
        performLayout(LINE);
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        var before = elementTypes();
        assertThat(before.get(BARLINE)).isEqualTo(ElementType.SINGLE_BARLINE);

        selectNote(LINE, 0);
        clickAction(Actions.DELETE_ACTION);

        assertThat(elementTypes()).as("deleting the first note removes the barline left first")
            .containsExactly(ElementType.CROTCHET);
        assertThat(changeRowCount()).as("the panel lists the removal").isEqualTo(1);
        assertThat(findings()).as("no finding marks a barline")
            .noneMatch(finding -> finding.mark().element().getType().isBarLine());

        clickMenuItem(Actions.UNDO_ACTION);

        assertThat(elementTypes()).as("one Undo restores the note and the barline").isEqualTo(before);
        assertThat(changeRowCount()).as("the Undo leaves no change row").isZero();
    }

    @Test
    void testALintedRepeatBarIsDrawnInTheLintColorAndInTheSelectionColorWhileSelected() {
        buildANoteAnOpenRepeatAndARest();

        assertThat(barHasColor(ScoreView.getLintColor())).as("the repeat with a finding is drawn in the lint color")
            .isTrue();

        selectNote(LINE, REPEAT);
        assertThat(barHasColor(ScoreView.getSelectionColor())).as("the selected repeat is drawn in the selection color")
            .isTrue();
        assertThat(barHasColor(ScoreView.getLintColor())).as("the selected repeat is not drawn in the lint color")
            .isFalse();

        deselectSelection();
        enterEditMode();
        selectDuration(actionFor(Actions.REPEAT_ACTIONS, ElementType.REPEAT_LEFT_RIGHT));
        robot.moveMouse(noteScreenPosition(LINE, REPEAT));
        pause();

        try {
            var hovered = GuiActionRunner.execute(PreviewElementManager::getHoveredElementLocation);
            assertThat(hovered).as("the pointer hovers the repeat").isEqualTo(new ElementLocation(LINE, REPEAT));
            assertThat(barHasColor(ScoreView.getLintColor())).as("the hovered repeat is not drawn in the lint color")
                .isFalse();
        } finally {
            selectDuration(Actions.QUARTER_NOTE_ACTION);
        }
    }

    private void giveLyric(int elementIndex) {
        openLyricEditorOn(LINE, elementIndex);
        type(SYLLABLE);
        pressEditorKey(KeyEvent.VK_ENTER, 0);
        performLayout(LINE);
    }

    private List<Double> elementXs() {
        performLayout(LINE);

        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(LINE);
            var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());
            var line = lineComponent.getLine();

            return IntStream.range(0, line.effectiveElementCount())
                .mapToObj(index -> layoutResult.getElementXSs(line.getElement(index)))
                .toList();
        }));
    }

    private List<ElementType> elementTypes() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var line = song().getLine(LINE);

            return IntStream.range(0, line.effectiveElementCount())
                .mapToObj(index -> line.getElement(index).getType())
                .toList();
        }));
    }

    /** Whether the score view paints a pixel of {@code color} on the repeat. */
    private boolean barHasColor(Color color) {
        performLayout(LINE);
        var bar = Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(LINE);
            var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());
            var rectSs = layoutResult.elementHitRectSs(lineComponent.getLine().getElement(REPEAT));

            return SwingUtilities.convertRectangle(lineComponent, layoutRectInLine(lineComponent, rectSs), scoreView());
        }));

        return containsColor(capture(scoreView()), bar, color);
    }
}
