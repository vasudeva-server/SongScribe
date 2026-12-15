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

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.Script;
import songscribe.lint.LintMark;
import songscribe.lint.LintReport;
import songscribe.report.ReportRows;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ReportStatus;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.score.PreviewElementManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;

/**
 * What a lint finding does in the score and to the window: the marks it draws, what the
 * Messages panel does while it stands, and what the song does to a barline left first in it.
 */
class MessagesPanelMarksTest extends E2ETest {

    /** A fixture whose notes have no lyric, so its load gives findings. */
    private static final String FIXTURE_WITH_FINDINGS = "accidental-load";

    /** Three notes, the middle one with no lyric. */
    private static final String MIDDLE_NOTE_FIXTURE = "middle-note-without-lyric";

    /** A note with no lyric, a single barline, and a note with a lyric. */
    private static final String BARLINE_FIXTURE = "barline-between-notes";

    /** A note with no lyric, a left repeat with no right repeat, and a rest. */
    private static final String OPEN_REPEAT_FIXTURE = "note-open-repeat-rest";

    /** A note with no lyric, a left repeat with no right repeat, and a note annotated "D.C. al Fine". */
    private static final String EACH_KIND_FIXTURE = "lint-mark-of-each-kind";

    private static final int LINE = ScoreDriver.FIRST_LINE;

    private static final int BARLINE = 1;

    private static final int REPEAT = 1;

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testAMissingLyricMarkTakesNoHorizontalSpace() {
        score.loadFixture(MIDDLE_NOTE_FIXTURE);
        panel.missingLyricScreenPoint(LINE, 1);
        var withTheMark = elementXs();

        giveLyric(1);
        assertThat(panel.findings()).as("the lyric removes the mark").isEmpty();

        assertThat(elementXs()).as("the notes do not move when the mark goes").isEqualTo(withTheMark);
    }

    @Test
    void testADoubleClickOnTheMarkOpensTheLyricEditorOnThatNote() {
        score.loadFixture(ScoreDriver.THREE_NOTES);

        app.robot().click(panel.missingLyricScreenPoint(LINE, 0), LEFT_BUTTON, AppDriver.DOUBLE_CLICK);
        app.pause();

        lyrics.assertEditorOn(LINE, 0, "a double-click on the \"?\" opens the editor on its note");
        lyrics.closeEditor();
    }

    @Test
    void testOpeningAFileWithFindingsShowsTheHiddenPanel() throws Exception {
        score.newSong();
        var loadedStatus = GuiActionRunner.execute(() -> {
            var loaded = Fixtures.load(FIXTURE_WITH_FINDINGS);
            var song = loaded.song();
            var lintReport = LintReport.of(song, Script.LATIN);

            return ReportStatus.of(ReportRows.of(song, lintReport, loaded.report()));
        });
        assertThat(loadedStatus).as("the fixture's load gives findings").isNotEqualTo(ReportStatus.EMPTY);
        panel.hideMessagesPanel();

        app.openFile(Fixtures.file(FIXTURE_WITH_FINDINGS));

        assertThat(MessagesPanelDriver.isMessagesPanelVisible()).as("opening the file shows the panel").isTrue();
    }

    @Test
    void testABarlineLeftFirstIsRemovedAndOneUndoRestoresIt() {
        score.loadFixture(BARLINE_FIXTURE);
        var before = elementTypes();
        assertThat(before.get(BARLINE)).isEqualTo(ElementType.SINGLE_BARLINE);

        score.selectNote(LINE, 0);
        app.clickAction(Actions.DELETE_ACTION);

        assertThat(elementTypes()).as("deleting the first note removes the barline left first")
            .containsExactly(ElementType.CROTCHET);
        assertThat(panel.changeRowCount()).as("the panel lists the removal").isEqualTo(1);
        assertThat(panel.findings()).as("no finding marks a barline")
            .noneMatch(finding -> finding.mark().element().getType().isBarLine());

        app.clickMenuItem(Actions.UNDO_ACTION);

        assertThat(elementTypes()).as("one Undo restores the note and the barline").isEqualTo(before);
        assertThat(panel.changeRowCount()).as("the Undo leaves no change row").isZero();
    }

    @Test
    void testALintedRepeatBarIsDrawnInTheLintColor() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);

        assertThat(barHasColor(ScoreView.getLintColor())).as("the repeat with a finding is drawn in the lint color")
            .isTrue();
    }

    @Test
    void testASelectedRepeatBarIsDrawnInTheSelectionColor() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);

        score.selectNote(LINE, REPEAT);

        assertThat(barHasColor(ScoreView.getSelectionColor())).as("the selected repeat is drawn in the selection color")
            .isTrue();
        assertThat(barHasColor(ScoreView.getLintColor())).as("the selected repeat is not drawn in the lint color")
            .isFalse();
    }

    @Test
    void testAHoveredRepeatBarIsNotDrawnInTheLintColor() {
        score.loadFixture(OPEN_REPEAT_FIXTURE);

        score.enterEditMode();
        score.selectDuration(ScoreDriver.actionFor(Actions.REPEAT_ACTIONS, ElementType.REPEAT_LEFT_RIGHT));
        app.robot().moveMouse(score.noteScreenPosition(LINE, REPEAT));
        app.pause();

        var hovered = GuiActionRunner.execute(PreviewElementManager::getHoveredElementLocation);
        assertThat(hovered).as("the pointer hovers the repeat").isEqualTo(new ElementLocation(LINE, REPEAT));
        assertThat(barHasColor(ScoreView.getLintColor())).as("the hovered repeat is not drawn in the lint color")
            .isFalse();
    }

    @Test
    void testTheMissingLyricAndTheAnnotationMarksAreDrawnInTheLintColor() {
        score.loadFixture(EACH_KIND_FIXTURE);
        score.performLayout(LINE);
        var view = Objects.requireNonNull(GuiActionRunner.execute(() -> score.scoreView().getLocationOnScreen()));

        for (var finding : panel.findings()) {
            var mark = finding.mark();

            if (mark instanceof LintMark.Flagged) {
                continue;
            }

            var bounds = panel.markBoundsOnScreen(LINE, mark);
            bounds.translate(-view.x, -view.y);
            // The squiggle of a flagged annotation lies under the text's ink.
            bounds.height *= 2;

            assertThat(containsColor(capture(score.scoreView()), bounds, ScoreView.getLintColor()))
                .as(mark + " is drawn in the lint color").isTrue();
        }

        assertThat(panel.findings()).as("one finding of each kind").hasSize(3);
    }

    private void giveLyric(int elementIndex) {
        lyrics.openLyricEditorOn(LINE, elementIndex);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.pressEditorKey(KeyEvent.VK_ENTER, 0);
        score.performLayout(LINE);
    }

    private List<Double> elementXs() {
        score.performLayout(LINE);

        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = score.lineComponentOf(LINE);
            var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());
            var line = lineComponent.getLine();

            return IntStream.range(0, line.effectiveElementCount())
                .mapToObj(index -> layoutResult.getElementXSs(line.getElement(index)))
                .toList();
        }));
    }

    private List<ElementType> elementTypes() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var line = score.song().getLine(LINE);

            return IntStream.range(0, line.effectiveElementCount())
                .mapToObj(index -> line.getElement(index).getType())
                .toList();
        }));
    }

    /** Whether the score view paints a pixel of {@code color} on the repeat. */
    private boolean barHasColor(Color color) {
        score.performLayout(LINE);
        var bar = Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = score.lineComponentOf(LINE);
            var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());
            var rectSs = layoutResult.elementHitRectSs(lineComponent.getLine().getElement(REPEAT));

            return SwingUtilities.convertRectangle(
                lineComponent, score.layoutRectInLine(lineComponent, rectSs), score.scoreView());
        }));

        return containsColor(capture(score.scoreView()), bar, color);
    }
}
