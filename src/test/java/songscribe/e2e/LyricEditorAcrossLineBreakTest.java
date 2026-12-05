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

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import songscribe.dom.Song;
import songscribe.layout.LyricConnectorLayout;
import songscribe.ui.action.Actions;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.renderer.LineInvariants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * The lyric editor's keys across a line break, with real key events on the editor and a real
 * repaint: {@code -} and {@code _} on a line's last note open the editor on the next line, Tab
 * and Shift-Tab move it between lines, {@code _} in an empty editor on a line's first note
 * extends a melisma back from the line before and redraws that line, and a pasted space committed
 * with Enter erases the lyric. A word or a melisma that crosses the break is drawn on both lines
 * and scrolled into view, and playback highlights it on both lines. Where each key's chain lands
 * is unit-tested in {@code LyricChainTest} and {@code LyricPositionTest}; the geometry of each
 * connector, from the line edges it is given, in {@code LyricLayoutBuilderTest}.
 */
class LyricEditorAcrossLineBreakTest extends LyricEditorE2ETest {

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    private static final int THIRD_LINE = 2;

    private static final int LAST_OF_TWO = 1;

    /** Two notes on each of more lines than the score view shows at once, with no lyric. */
    private static final String MANY_LINES_FIXTURE = "many-lines";

    /** What {@link songscribe.dom.LyricNotes#notation} writes after a syllable that starts a melisma. */
    private static final String MELISMA_MARK = "_";

    /** What {@link songscribe.dom.LyricNotes#notation} writes for a carrier that stops a melisma. */
    private static final String STOPS_MARK = "|";

    /** How long a note of the test songs may take to start sounding after Play. */
    private static final long PLAYBACK_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(10);

    private static final long PLAYBACK_POLL_MILLIS = 10;

    /** How long opening the synthesizer and the sequencer may take. */
    private static final long MIDI_OPEN_TIMEOUT_SECONDS = 30;

    /**
     * The e2e boot builds the main window without the application's {@code main}, which is what
     * opens MIDI, so playback would return without playing.
     */
    @BeforeAll
    void openMidi() throws InterruptedException {
        if (!MidiController.isAvailable()) {
            assertThat(MidiController.openMidiAsync().await(MIDI_OPEN_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                .as("MIDI initialization ends")
                .isTrue();
        }

        assertThat(MidiController.isAvailable()).as("the sequencer is open, so Play plays").isTrue();
    }

    @Test
    void testTheEditorsKeysCrossALineBreak() {
        buildThreeLines();

        openLyricEditorOn(FIRST_LINE, LAST_OF_TWO);
        type(SYLLABLE);
        type("-");
        assertEditorOn(SECOND_LINE, 0, "a hyphen on a line's last note opens the next line's first note");

        pressEditorKey(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK);
        assertEditorOn(FIRST_LINE, LAST_OF_TWO, "Shift-Tab on a line's first note opens the line before");

        pressEditorKey(KeyEvent.VK_TAB, 0);
        assertEditorOn(SECOND_LINE, 0, "Tab on a line's last note opens the next line");

        performLayout(FIRST_LINE);
        var firstLineLayout = layoutResultOf(FIRST_LINE);
        assertThat(firstLineLayout).as("the line before is laid out before the gesture").isNotNull();
        type("_");
        assertEditorOn(SECOND_LINE, LAST_OF_TWO, "the editor moves on past the carrier it laid");
        assertThat(notationOn(FIRST_LINE, LAST_OF_TWO))
            .as("an underscore in an empty editor on a line's first note extends a melisma from the line before")
            .isEqualTo(SYLLABLE + MELISMA_MARK);
        robot.waitForIdle();
        assertThat(layoutResultOf(FIRST_LINE))
            .as("the line the melisma now starts on is laid out again")
            .isNotSameAs(firstLineLayout);

        type(SYLLABLE);
        type("_");
        assertThat(notationOn(THIRD_LINE, 0))
            .as("an underscore on a line's last note closes the melisma on the next line's first note")
            .isEqualTo(STOPS_MARK);

        openLyricEditorOn(SECOND_LINE, LAST_OF_TWO);
        GuiActionRunner.execute(() -> {
            var editor = activeEditor();
            editor.selectAll();
            editor.replaceSelection(" ");
        });
        pressEditorKey(KeyEvent.VK_ENTER, 0);
        assertThat(GuiActionRunner.execute(
            () -> song().getLine(SECOND_LINE).getElement(LAST_OF_TWO).getLyricForScript(Song.Script.LATIN)))
            .as("a pasted space committed with Enter erases the lyric")
            .isNull();
    }

    @Test
    void testAHyphenOnALinesLastNoteRunsToTheLineEndAndScrollsTheNextLineIntoView() {
        loadFixture(MANY_LINES_FIXTURE);
        var lineIndex = lastFullyVisibleLineBeforeAHiddenOne();
        var nextLine = lineIndex + 1;
        performLayout(lineIndex);

        openLyricEditorOn(lineIndex, LAST_OF_TWO);
        type(SYLLABLE);
        type("-");
        assertEditorOn(nextLine, 0, "a hyphen on a line's last note opens the next line's first note");
        robot.waitForIdle();
        assertThat(isFullyVisible(nextLine))
            .as("the score scrolls to show the whole next line")
            .isTrue();

        type(SYLLABLE);
        pressEditorKey(KeyEvent.VK_ENTER, 0);

        var lineWidthSs = Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLineWidthSs().value()));
        assertThat(freshLayoutOf(lineIndex).getLyricConnectors())
            .as("the hyphen runs from the syllable to the end of a line that ends with a note")
            .anySatisfy(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.HYPHEN);
                assertThat(connector.sourceElementIndex()).isEqualTo(LAST_OF_TWO);
                assertThat(connector.endXSs()).isEqualTo(lineWidthSs);
            });
        var nextLineLayout = freshLayoutOf(nextLine);
        var firstSyllable = GuiActionRunner.execute(() -> nextLineLayout.getLyricBoxes(song().getLine(nextLine).getElement(0)));
        assertThat(firstSyllable).as("the next line's first note shows its syllable").hasSize(1);
        var firstSyllableXSs = firstSyllable.getFirst().xSs();
        assertThat(nextLineLayout.getLyricConnectors())
            .as("one hyphen stands in front of the next line's first syllable")
            .singleElement()
            .satisfies(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.HYPHEN);
                assertThat(connector.endXSs()).isEqualTo(firstSyllableXSs);
            });
    }

    @Test
    void testAMelismaAcrossALineBreakStartsWhereTheContinuedTieStartsAndPlaysHighlightedOnBothLines() {
        buildTwoLinesTiedAcrossTheBreak();

        openLyricEditorOn(FIRST_LINE, LAST_OF_TWO);
        type(SYLLABLE);
        type("_");
        assertThat(notationOn(SECOND_LINE, 0))
            .as("the melisma crosses the break and stops on the next line's first note")
            .isEqualTo(STOPS_MARK);
        closeEditor();

        var secondLineLayout = freshLayoutOf(SECOND_LINE);
        var secondLineTies = secondLineLayout.tieLayouts();
        assertThat(secondLineTies).as("the tie continues on the second line").hasSize(1);
        var tieStartXSs = secondLineTies.getFirst().startXSs();
        assertThat(secondLineLayout.getLyricConnectors())
            .as("the melisma starts on the next line just past the staff header, where the continued tie starts")
            .filteredOn(connector -> connector.sourceElementIndex() == null)
            .singleElement()
            .satisfies(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.EXTENDER);
                assertThat(connector.startXSs()).isEqualTo(tieStartXSs);
            });

        deselectSelection();
        clickAction(PlaybackController.PLAY_STOP_ACTION);

        try {
            assertBothLinesHighlightWhilePlaying(FIRST_LINE, LAST_OF_TWO, "the syllable that starts the melisma");
            assertBothLinesHighlightWhilePlaying(SECOND_LINE, 0, "the note that stops the melisma");
        } finally {
            stopPlayback();
        }
    }

    /** Two notes on the first line, two on the second and one on the third, all with no lyric. */
    private void buildThreeLines() {
        resetSong();
        buildNotes(FIRST_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        addLineAtEnd();
        buildNotes(SECOND_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        addLineAtEnd();
        buildNotes(THIRD_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
    }

    /** Two notes on each of two lines, the first line's last note tied to the second line's first. */
    private void buildTwoLinesTiedAcrossTheBreak() {
        resetSong();
        buildNotes(FIRST_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        addLineAtEnd();
        buildNotes(SECOND_LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);

        selectNote(FIRST_LINE, LAST_OF_TWO);
        clickAction(Actions.TOGGLE_TIE_ACTION);
        performLayout(FIRST_LINE);
    }

    /** The last line wholly in the score view whose next line is not. */
    private int lastFullyVisibleLineBeforeAHiddenOne() {
        var lineCount = Objects.requireNonNull(GuiActionRunner.execute(() -> song().lineCount()));

        for (var index = 0; index < lineCount - 1; index++) {
            if (isFullyVisible(index) && !isFullyVisible(index + 1)) {
                return index;
            }
        }

        return fail("the fixture has more lines than the score view shows, so one line's next line is hidden");
    }

    private boolean isFullyVisible(int lineIndex) {
        return Boolean.TRUE.equals(GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);

            return lineComponent.getVisibleRect().getSize().equals(lineComponent.getSize());
        }));
    }

    /**
     * Waits until playback reaches the note, then asserts that both lines show that note as the
     * one playing, read together on the event thread.
     */
    private void assertBothLinesHighlightWhilePlaying(int lineIndex, int noteIndex, String note) {
        var deadline = System.nanoTime() + PLAYBACK_TIMEOUT_NANOS;

        while (System.nanoTime() < deadline) {
            var highlights = GuiActionRunner.execute(() -> new LineInvariants.Playing[]{
                lineComponentOf(FIRST_LINE).getPlaying(),
                lineComponentOf(SECOND_LINE).getPlaying()
            });
            assertThat(highlights).isNotNull();
            var ownLine = highlights[lineIndex];

            if (ownLine != null && ownLine.noteIndex() == noteIndex && isLine(ownLine, lineIndex)) {
                assertThat(highlights)
                    .as("while " + note + " plays, both lines highlight it")
                    .containsOnly(ownLine);

                return;
            }

            try {
                Thread.sleep(PLAYBACK_POLL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail("interrupted while waiting for playback");
            }
        }

        fail("playback never reached " + note);
    }

    private boolean isLine(LineInvariants.Playing playing, int lineIndex) {
        return Boolean.TRUE.equals(GuiActionRunner.execute(() -> playing.line() == song().getLine(lineIndex)));
    }

    private void stopPlayback() {
        if (Boolean.TRUE.equals(GuiActionRunner.execute(PlaybackController::isPlaying))) {
            clickAction(PlaybackController.PLAY_STOP_ACTION);
        }
    }
}
