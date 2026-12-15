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

import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.dom.ElementLocation;
import songscribe.e2e.SongFixture.Place;
import songscribe.layout.LyricConnectorLayout;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.renderer.LineInvariants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * The lyric editor across a line break, with real key events on the editor and a real repaint:
 * {@code -} on a line's last note opens the editor on the next line and scrolls it into view, and
 * {@code _} in an empty editor on a line's first note extends a melisma back from the line before
 * and redraws that line. A word or a melisma that crosses the break is drawn on both lines, and
 * playback highlights it on both lines. Where each key's chain lands is unit-tested in
 * {@code LyricChainTest} and {@code LyricPositionTest}; the geometry of each connector, from the
 * line edges it is given, in {@code LyricLayoutBuilderTest}.
 */
class LyricEditorAcrossLineBreakTest extends E2ETest {

    private static final int FIRST_LINE = ScoreDriver.FIRST_LINE;

    private static final int SECOND_LINE = 1;

    /** The index of the last note on each line of {@link SongFixture#MANY_LINES}. */
    private static final int LAST_OF_TWO = 1;

    /** What {@link songscribe.dom.LyricNotes#notation} writes after a syllable that starts a melisma. */
    private static final String MELISMA_MARK = "_";

    /** What {@link songscribe.dom.LyricNotes#notation} writes for a carrier that stops a melisma. */
    private static final String STOPS_MARK = "|";

    /** How long a note of the test songs may take to start sounding after Play. */
    private static final long PLAYBACK_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(10);

    private static final long PLAYBACK_POLL_MILLIS = 10;

    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);
    private final PlaybackDriver playback = new PlaybackDriver();

    @Test
    void testAMelismaExtendedBackAcrossALineBreakRedrawsTheLineBefore() {
        score.loadFixture(SongFixture.TWO_LINES_OF_TWO_NOTES);
        var lastNoteOfFirstLine = SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.LAST_NOTE_OF_FIRST_LINE);

        lyrics.openLyricEditorOn(lastNoteOfFirstLine);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("-");
        assertThat(extendersIntoNextLineFrom(lastNoteOfFirstLine))
            .as("before the underscore, the first line holds no extender from its last note")
            .isEmpty();

        lyrics.type("_");
        assertThat(lyrics.lyricNotationOfElement(lastNoteOfFirstLine))
            .as("an underscore in an empty editor on a line's first note extends a melisma from the line before")
            .isEqualTo(LyricEditorDriver.SYLLABLE + MELISMA_MARK);
        app.robot().waitForIdle();
        assertThat(extendersIntoNextLineFrom(lastNoteOfFirstLine))
            .as("the line the melisma now starts on is drawn with its extender, from that line's last note")
            .hasSize(1);
    }

    private List<LyricConnectorLayout> extendersIntoNextLineFrom(ElementLocation note) {
        return score.layoutResultOf(note.lineIndex()).getLyricConnectors().stream()
            .filter(connector -> connector.kind() == LyricConnectorLayout.Kind.DANGLING_EXTENDER)
            .filter(connector -> Objects.equals(connector.sourceElementIndex(), note.elementIndex()))
            .toList();
    }

    @Test
    void testAHyphenOnALinesLastNoteOpensTheNextLineAndScrollsItIntoView() {
        score.loadFixture(SongFixture.MANY_LINES);
        var lineIndex = lastFullyVisibleLineBeforeAHiddenOne();
        var nextLine = lineIndex + 1;

        lyrics.openLyricEditorOn(new ElementLocation(lineIndex, LAST_OF_TWO));
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("-");

        lyrics.assertEditorOn(
            new ElementLocation(nextLine, 0), "a hyphen on a line's last note opens the next line's first note");
        app.robot().waitForIdle();
        assertThat(isFullyVisible(nextLine))
            .as("the score scrolls to show the whole next line")
            .isTrue();
    }

    @Test
    void testAWordTypedAcrossTheBreakDrawsItsHyphenToTheLineEndAndInFrontOfTheNextSyllable() {
        score.loadFixture(SongFixture.TWO_LINES_OF_TWO_NOTES);
        var lastNoteOfFirstLine = SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.LAST_NOTE_OF_FIRST_LINE);

        lyrics.openLyricEditorOn(lastNoteOfFirstLine);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("-");
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));

        var lineWidthSs = AppDriver.readOnEventThread(() -> score.song().getLineWidthSs().value());
        assertThat(score.layoutResultOf(FIRST_LINE).getLyricConnectors())
            .as("the hyphen runs from the syllable to the end of a line that ends with a note")
            .anySatisfy(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.HYPHEN);
                assertThat(connector.sourceElementIndex()).isEqualTo(lastNoteOfFirstLine.elementIndex());
                assertThat(connector.endXSs()).isEqualTo(lineWidthSs);
            });
        var nextLineLayout = score.layoutResultOf(SECOND_LINE);
        var firstSyllable = GuiActionRunner.execute(
            () -> nextLineLayout.getLyricBoxes(score.song().getLine(SECOND_LINE).getElement(0)));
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
    void testAnUnderscoreOnTheLastNoteCrossesTheBreakAndIsDrawnFromWhereTheContinuedTieStarts() {
        score.loadFixture(SongFixture.TIE_ACROSS_LINE_BREAK);
        var lastNoteOfFirstLine = SongFixture.TIE_ACROSS_LINE_BREAK.at(Place.LAST_NOTE_OF_FIRST_LINE);

        lyrics.openLyricEditorOn(lastNoteOfFirstLine);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("_");
        assertThat(lyrics.lyricNotationOfElement(SongFixture.TIE_ACROSS_LINE_BREAK.at(Place.FIRST_NOTE_OF_SECOND_LINE)))
            .as("the melisma crosses the break and stops on the next line's first note")
            .isEqualTo(STOPS_MARK);
        lyrics.closeEditor();

        var secondLineLayout = score.layoutResultOf(SECOND_LINE);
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
    }

    @Test
    void testBothLinesHighlightEachNoteOfAMelismaAcrossTheBreakWhilePlaying() {
        score.loadFixture(SongFixture.MELISMA_ACROSS_LINE_BREAK);

        score.deselectAll();
        app.clickToolbarButton(PlaybackController.PLAY_STOP_ACTION);

        try {
            assertBothLinesHighlightWhilePlaying(
                SongFixture.MELISMA_ACROSS_LINE_BREAK.at(Place.LAST_NOTE_OF_FIRST_LINE), "the syllable that starts the melisma");
            assertBothLinesHighlightWhilePlaying(
                SongFixture.MELISMA_ACROSS_LINE_BREAK.at(Place.FIRST_NOTE_OF_SECOND_LINE), "the note that stops the melisma");
        } finally {
            playback.stopPlayback();
        }
    }

    /** The last line wholly in the score view whose next line is not. */
    private int lastFullyVisibleLineBeforeAHiddenOne() {
        var lineCount = AppDriver.readOnEventThread(() -> score.song().lineCount());

        for (var index = 0; index < lineCount - 1; index++) {
            if (isFullyVisible(index) && !isFullyVisible(index + 1)) {
                return index;
            }
        }

        return fail("the fixture has more lines than the score view shows, so one line's next line is hidden");
    }

    private boolean isFullyVisible(int lineIndex) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(lineIndex);

            return lineComponent.getVisibleRect().getSize().equals(lineComponent.getSize());
        });
    }

    /**
     * Waits until playback reaches the note, then asserts that both lines show that note as the
     * one playing, read together on the event thread.
     */
    private void assertBothLinesHighlightWhilePlaying(ElementLocation noteLocation, String note) {
        var lineIndex = noteLocation.lineIndex();
        var deadline = System.nanoTime() + PLAYBACK_TIMEOUT_NANOS;

        while (System.nanoTime() < deadline) {
            var highlights = GuiActionRunner.execute(() -> new LineInvariants.Playing[]{
                score.lineComponentOf(FIRST_LINE).getPlaying(),
                score.lineComponentOf(SECOND_LINE).getPlaying()
            });
            assertThat(highlights).isNotNull();
            var ownLine = highlights[lineIndex];

            if (ownLine != null && ownLine.noteIndex() == noteLocation.elementIndex() && isLine(ownLine, lineIndex)) {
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
        return AppDriver.readOnEventThread(() -> playing.line() == score.song().getLine(lineIndex));
    }
}
