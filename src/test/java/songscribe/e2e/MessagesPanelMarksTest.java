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
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.e2e.SongFixture.Place;
import songscribe.lint.LintMark;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.PreviewElementManager;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;

/**
 * What a lint finding does in the score and to the window: the marks it draws, what the
 * Messages panel does while it stands.
 */
class MessagesPanelMarksTest extends E2ETest {

    private static final int LINE = ScoreDriver.FIRST_LINE;

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testAMissingLyricMarkTakesNoHorizontalSpace() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        var middleNote = SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC);
        panel.missingLyricScreenPoint(middleNote);
        var withTheMark = elementXs();

        giveLyric(middleNote);
        assertThat(panel.findings()).as("the lyric removes the mark").isEmpty();

        assertThat(elementXs()).as("the notes do not move when the mark goes").isEqualTo(withTheMark);
    }

    @Test
    void testADoubleClickOnTheMarkOpensTheLyricEditorOnThatNote() {
        score.loadFixture(SongFixture.THREE_NOTES);

        var note = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        app.doubleClickAt(panel.missingLyricScreenPoint(note));

        lyrics.assertEditorOn(note, "a double-click on the \"?\" opens the editor on its note");
        lyrics.closeEditor();
    }

    @Test
    void testALintRowShowsTheHeadingThePlaceAndTheDescriptionOfItsFinding() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        var row = panel.lintRowOf(MessagesPanelDriver::isMissingLyricMark);
        var listed = panel.rowAt(row);
        var expected = AppDriver.readOnEventThread(() -> List.of(
            listed.heading(),
            Objects.requireNonNull(listed.location()),
            listed.description()));

        assertThat(panel.drawnTexts(row)).as("the cell draws the texts its row gives").isEqualTo(expected);
    }

    @Test
    void testAChangeRowWithNoPlaceDrawsNoPlaceLine() {
        score.loadFixture(SongFixture.RETIRED_ACCIDENTAL);
        var changeRow = panel.changeRows().getFirst();
        assertThat(GuiActionRunner.execute(changeRow::location)).as("the change has no place").isNull();
        var expected = AppDriver.readOnEventThread(() -> List.of(changeRow.heading(), changeRow.description()));
        var lintRow = panel.lintRowOf(MessagesPanelDriver::isMissingLyricMark);
        assertThat(panel.drawnTexts(lintRow)).as("the shared cell component last drew a place line").hasSize(3);

        assertThat(panel.drawnChangeRows().getFirst())
            .as("the cell draws only the heading and the description of its row").isEqualTo(expected);
    }

    @Test
    void testOpeningAFileWithFindingsShowsTheHiddenPanel()throws Exception {
        score.newSong();
        panel.hideMessagesPanel();

        app.openFile(Fixtures.file(SongFixture.ACCIDENTAL_LOAD.fileName()));

        assertThat(panel.changeRowCount()).as("the load reports no change, so only a finding can open the panel").isZero();
        assertThat(panel.isMessagesPanelVisible()).as("opening the file shows the panel").isTrue();
        assertThat(panel.rowCount()).as("the panel lists a finding").isGreaterThan(panel.changeRowCount());
    }

    @Test
    void testALintedRepeatBarIsDrawnInTheLintColor() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);

        assertThat(barHasColor(ScoreView.getLintColor())).as("the repeat with a finding is drawn in the lint color")
            .isTrue();
    }

    @Test
    void testASelectedRepeatBarIsDrawnInTheSelectionColor() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);

        score.selectNote(SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT));

        assertThat(barHasColor(ScoreView.getSelectionColor())).as("the selected repeat is drawn in the selection color")
            .isTrue();
        assertThat(barHasColor(ScoreView.getLintColor())).as("the selected repeat is not drawn in the lint color")
            .isFalse();
    }

    @Test
    void testAHoveredRepeatBarIsNotDrawnInTheLintColor() {
        score.loadFixture(SongFixture.NOTE_OPEN_REPEAT_REST);

        score.enterEditMode();
        score.selectRepeat(ElementType.REPEAT_LEFT_RIGHT);
        var repeat = SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT);
        app.robot().moveMouse(score.elementScreenPoint(repeat));
        app.pause();

        var hovered = GuiActionRunner.execute(PreviewElementManager::getHoveredElementLocation);
        assertThat(hovered).as("the pointer hovers the repeat").isEqualTo(repeat);
        assertThat(barIsDrawn()).as("the hovered repeat is drawn").isTrue();
        assertThat(barHasColor(ScoreView.getLintColor())).as("the hovered repeat is not drawn in the lint color")
            .isFalse();
    }

    @Test
    void testTheMissingLyricAndTheAnnotationMarksAreDrawnInTheLintColor() {
        score.loadFixture(SongFixture.LINT_MARK_OF_EACH_KIND);
        var view = AppDriver.readOnEventThread(() -> score.scoreView().getLocationOnScreen());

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

        assertThat(panel.findings().stream().map(finding -> (Object) finding.mark().getClass()))
            .as("one finding of each kind of mark")
            .containsExactlyInAnyOrder((Object[]) LintMark.class.getPermittedSubclasses());
    }

    private void giveLyric(ElementLocation noteLocation) {
        lyrics.openLyricEditorOn(noteLocation);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
    }

    private List<Double> elementXs() {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(LINE);
            var layoutResult = lineComponent.requireLayoutResult();
            var line = lineComponent.getLine();

            return IntStream.range(0, line.effectiveElementCount())
                .mapToObj(index -> layoutResult.getElementXSs(line.getElement(index)))
                .toList();
        });
    }

    /**
     * Whether the line paints a pixel of {@code color} on the repeat of {@link SongFixture#NOTE_OPEN_REPEAT_REST}. The
     * line is captured rather than the score view, because the preview of the hovered repeat lies over that repeat in
     * the score view.
     */
    private boolean barHasColor(Color color) {
        return containsColor(capture(repeatLine()), barBounds(), color);
    }

    /**
     * Whether a column of the repeat's area is painted from its top to its bottom in the line. The line is captured
     * rather than the score view, because the preview of the hovered repeat lies over that repeat in the score view and
     * is itself a full-height bar. Staff lines cross only some rows, so only the barline of the repeat paints such a
     * column.
     */
    private boolean barIsDrawn() {
        var image = capture(repeatLine());
        var bar = barBounds().intersection(new Rectangle(image.getWidth(), image.getHeight()));

        return IntStream.range(bar.x, bar.x + bar.width)
            .anyMatch(x -> IntStream.range(bar.y, bar.y + bar.height).allMatch(y -> image.getRGB(x, y) != 0));
    }

    private LineComponent repeatLine() {
        var repeat = SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT);

        return AppDriver.readOnEventThread(() -> score.lineComponentOf(repeat.lineIndex()));
    }

    private Rectangle barBounds() {
        var repeat = SongFixture.NOTE_OPEN_REPEAT_REST.at(Place.REPEAT);

        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(repeat.lineIndex());
            var layoutResult = lineComponent.requireLayoutResult();
            var rectSs = layoutResult.elementHitRectSs(score.song().elementAt(repeat));

            return score.layoutRectInLine(lineComponent, rectSs);
        });
    }
}
