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
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.LyricNotes;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.e2e.SongFixture.Place;
import songscribe.layout.LyricConnectorLayout;
import songscribe.layout.LyricLayoutBuilder;
import songscribe.ui.action.LineStartAction;
import songscribe.ui.action.NewAction;
import songscribe.ui.renderer.LineHighlights;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.assertj.core.api.Assertions.within;

/**
 * The lyric editor, with real key events on the editor and a real repaint.
 * <p>
 * Across a line break, {@code -} on a line's last note opens the editor on the next line and scrolls
 * it into view, and {@code _} in an empty editor on a line's first note extends a melisma back from
 * the line before and redraws that line. A word or a melisma that crosses the break is drawn on both
 * lines, and playback highlights it on both lines. Where each key's chain lands is unit-tested in
 * {@code LyricChainTest} and {@code LyricPositionTest}; the geometry of each connector, from the line
 * edges it is given, in {@code LyricLayoutBuilderTest}.
 * <p>
 * At a repeat, the keys that continue a word or a melisma stop: on the last note before one, and in
 * an empty editor on the first note after one, each leaves the editor on the note and changes no
 * lyric. Where a chain stops is unit-tested in {@code LyricChainTest}; this proves the editor's
 * refusal reaches the user, with one beep.
 * <p>
 * The tests also cover what happens to the typed text when a command replaces or prints the song,
 * when the editor loses the focus and when the user clicks on the score, and a syllable on a line's
 * last note where the line has little room left. When the line can close up, a hyphen shows after the
 * syllable inside the staff. When it cannot, committing the syllable, with a key or with a switch to
 * another application, shows the alert one time, keeps the line as it was and leaves the editor open.
 * A click on the score or in the Messages panel shows the same alert and then closes the editor.
 * <p>
 * Tab moves the editor to the next note and Shift-Tab moves it back, keeping the word and the melisma
 * that each note is in. Escape writes nothing that was typed.
 * <p>
 * Slash stops and starts a line of the lyrics while the editor stays open, moves the start of a line
 * that begins at a rest, and is refused with one beep. After a key or a click deletes a line start, an
 * alert says so one time.
 */
class LyricEditorTest extends E2ETest {

    /** The keys that continue a word, a melisma and a compound word onto the next note. */
    private static final List<Character> CHAIN_KEYS = List.of('-', '_', '=');

    /** The key that, in an empty editor, extends a melisma back from the lyric before. */
    private static final char EXTEND_BACK_KEY = '_';

    /** The key that starts and stops a line of the lyrics, as {@link LyricEditorDriver#type} takes it. */
    private static final String LINE_START_KEY = String.valueOf(LineStartAction.KEY);

    private static final String WIDEST_LETTER = "W";

    /**
     * Reaches almost to the end of the staff on the last note of the first line of
     * {@link SongFixture#LONG_LAST_SYLLABLE}.
     */
    private static final String LONG_SYLLABLE = "swell";

    /** The index of the last note on each line of {@link SongFixture#MANY_LINES}. */
    private static final int LAST_OF_TWO = 1;

    /** What {@link LyricNotes#notation} writes after a syllable that starts a melisma. */
    private static final String MELISMA_MARK = "_";

    /** What {@link LyricNotes#notation} writes for a carrier that stops a melisma. */
    private static final String STOPS_MARK = "|";

    /** How far apart two positions in staff spaces can be and still be the same. */
    private static final double TOLERANCE_SS = 0.0001;

    /** How far two distances can differ when each comes from bounds that are rounded to pixels. */
    private static final double ROUNDING_VIEW_PX = 2;

    /** How many notes {@link SongFixture#THREE_NOTES} holds. */
    private static final int NOTES_OF_THREE_NOTES = 3;

    /** More letters than any syllable may hold. */
    private static final int MORE_LETTERS_THAN_A_SYLLABLE_HOLDS = 40;

    /**
     * With {@link #LAST_SYLLABLE_WIDE_LETTERS}, syllables on the two notes of a line of
     * {@link SongFixture#TWO_LINES_OF_TWO_NOTES} that fit, and leave no room for a melisma to run on
     * to the next line. They depend on the line width and the lyrics font of the fixture.
     */
    private static final int FIRST_SYLLABLE_LETTERS = 16;

    private static final int LAST_SYLLABLE_WIDE_LETTERS = 28;

    private static final String NARROW_LETTER = "i";

    /** A character that macOS types for an Option key press, as Option-A types this one. */
    private static final String MAC_OPTION_CHARACTER = "\u00E5";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);
    private final PlaybackDriver playback = new PlaybackDriver();
    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);

    private record LeaveCase(String description, BiConsumer<AppDriver, ScoreDriver> leave) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LeaveCase> leaveCases() {
        return Stream.of(
            new LeaveCase("a Focus Score command",
                (driver, scoreDriver) -> driver.clickMenuItem(AppDriver.actions().focusScoreAction)),
            new LeaveCase("a switch to another application",
                (driver, scoreDriver) -> driver.switchToOtherApplicationAndBack()),
            new LeaveCase("a click on another note", (driver, scoreDriver) ->
                scoreDriver.selectNote(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.FIRST_NOTE))));
    }

    static Stream<Character> chainKeys() {
        return CHAIN_KEYS.stream();
    }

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
        var layout = score.layoutResultOf(note.lineIndex());

        if (layout.getLyricMarkIntoNextLine() != LyricLayoutBuilder.EnteringMark.EXTENDER) {
            return List.of();
        }

        return layout.getLyricConnectors().stream()
            .filter(connector -> connector.kind() == LyricConnectorLayout.Kind.EXTENDER)
            .filter(connector -> connector.anchor().equals(syllableAt(note)))
            .toList();
    }

    /** The syllable of a note, as the anchor of a connector on that note's line. */
    private static LyricConnectorLayout.AnchorSyllable syllableAt(ElementLocation note) {
        return new LyricConnectorLayout.OnThisLine(note.elementIndex());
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
        assertThat(score.layoutResultOf(ScoreDriver.FIRST_LINE).getLyricConnectors())
            .as("the hyphen runs from the syllable to the end of a line that ends with a note")
            .anySatisfy(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.HYPHEN);
                assertThat(connector.anchor()).isEqualTo(syllableAt(lastNoteOfFirstLine));
                assertThat(connector.extent().rightXSs()).isCloseTo(lineWidthSs, within(TOLERANCE_SS));
            });
        var nextLineLayout = score.layoutResultOf(ScoreDriver.SECOND_LINE);
        var firstSyllable = GuiActionRunner.execute(
            () -> nextLineLayout.getLyricBox(score.song().getLine(ScoreDriver.SECOND_LINE).getElement(0)));
        assertThat(firstSyllable).as("the box of the syllable on the next line's first note").isNotNull();
        var firstSyllableXSs = firstSyllable.xSs();
        assertThat(nextLineLayout.getLyricConnectors())
            .as("one hyphen stands in front of the next line's first syllable")
            .singleElement()
            .satisfies(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.HYPHEN);
                assertThat(connector.extent().rightXSs()).isCloseTo(firstSyllableXSs, within(TOLERANCE_SS));
            });
    }

    @Test
    void testAnUnderscoreOnTheLastNoteDrawsAMelismaOnTheNextLine() {
        score.loadFixture(SongFixture.TIE_ACROSS_LINE_BREAK);
        var lastNoteOfFirstLine = SongFixture.TIE_ACROSS_LINE_BREAK.at(Place.LAST_NOTE_OF_FIRST_LINE);

        lyrics.openLyricEditorOn(lastNoteOfFirstLine);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("_");
        assertThat(lyrics.lyricNotationOfElement(SongFixture.TIE_ACROSS_LINE_BREAK.at(Place.FIRST_NOTE_OF_SECOND_LINE)))
            .as("the melisma crosses the break and stops on the next line's first note")
            .isEqualTo(STOPS_MARK);
        lyrics.closeEditor();

        assertThat(score.layoutResultOf(ScoreDriver.SECOND_LINE).getLyricConnectors())
            .as("one melisma line enters the next line")
            .filteredOn(connector -> connector.anchor() instanceof LyricConnectorLayout.OnEarlierLine)
            .singleElement()
            .satisfies(connector -> assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.EXTENDER));
    }

    @Test
    void testBothLinesHighlightEachNoteOfAMelismaAcrossTheBreakWhilePlaying() {
        score.loadFixture(SongFixture.MELISMA_ACROSS_LINE_BREAK);

        score.deselectAll();
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        try {
            assertBothLinesHighlightWhilePlaying(
                SongFixture.MELISMA_ACROSS_LINE_BREAK.at(Place.LAST_NOTE_OF_FIRST_LINE), "the syllable that starts the melisma");
            assertBothLinesHighlightWhilePlaying(
                SongFixture.MELISMA_ACROSS_LINE_BREAK.at(Place.FIRST_NOTE_OF_SECOND_LINE), "the note that stops the melisma");
        } finally {
            playback.stopPlayback();
        }
    }

    @Test
    void testTheHyphenThatEntersALineLightsWithTheSyllableOnTheLineAbove() {
        score.loadFixture(SongFixture.WORD_ACROSS_LINE_BREAK);
        var syllableAbove = SongFixture.WORD_ACROSS_LINE_BREAK.at(Place.LAST_NOTE_OF_FIRST_LINE);

        score.deselectAll();
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        try {
            var secondLine = playback.readWhilePlaying(score, syllableAbove, "the syllable before the break",
                () -> PixelCapture.capture(score.lineComponentOf(ScoreDriver.SECOND_LINE)));

            // No note of the second line plays yet, so only the hyphen can have this color there.
            assertThat(PixelCapture.containsColor(secondLine,
                new Rectangle(secondLine.getWidth(), secondLine.getHeight()), playingColor()))
                .as("the hyphen that enters the second line is lit").isTrue();
        } finally {
            playback.stopPlayback();
        }
    }

    @Test
    void testTheSyllableStaysLitWhileATiedNoteOnTheNextLinePlaysAndItsFirstNoteDoesNot() {
        score.loadFixture(SongFixture.MELISMA_ACROSS_LINE_BREAK);
        var firstNote = SongFixture.MELISMA_ACROSS_LINE_BREAK.at(Place.LAST_NOTE_OF_FIRST_LINE);

        score.deselectAll();
        var noteBox = score.elementBoundsInLine(firstNote);
        app.clickToolbarButton(PlaybackDriver.actions().playStop());

        try {
            var firstLine = playback.readWhilePlaying(
                score,
                SongFixture.MELISMA_ACROSS_LINE_BREAK.at(Place.FIRST_NOTE_OF_SECOND_LINE), "the tied note",
                () -> PixelCapture.capture(score.lineComponentOf(ScoreDriver.FIRST_LINE)));
            var belowTheNote = new Rectangle(
                noteBox.x, noteBox.y + noteBox.height, noteBox.width, firstLine.getHeight());

            assertThat(PixelCapture.containsColor(firstLine, belowTheNote, playingColor()))
                .as("the syllable under the first note of the tie is lit").isTrue();
            assertThat(PixelCapture.containsColor(firstLine, noteBox, playingColor()))
                .as("the first note of the tie is lit").isFalse();
        } finally {
            playback.stopPlayback();
        }
    }

    private static Color playingColor() {
        return AppDriver.readOnEventThread(ScoreColors::getPlayingNoteColor);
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
        var highlights = playback.readWhilePlaying(score, noteLocation, note, () -> new LineHighlights.Playing[]{
            score.lineComponentOf(ScoreDriver.FIRST_LINE).getPlayingNote(),
            score.lineComponentOf(ScoreDriver.SECOND_LINE).getPlayingNote()
        });

        assertThat(highlights)
            .as("while " + note + " plays, both lines highlight it")
            .containsOnly(highlights[noteLocation.lineIndex()]);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainKeys")
    void testAKeyThatContinuesAChainChangesNothingOnTheLastNoteBeforeARepeat(char key) {
        score.loadFixture(SongFixture.REPEAT_BETWEEN_NOTE_PAIRS);

        openAndAssertRefused(key, SongFixture.REPEAT_BETWEEN_NOTE_PAIRS.at(Place.LAST_NOTE_BEFORE_REPEAT),
            "on the last note before a repeat");
    }

    @Test
    void testTheKeyThatExtendsAMelismaBackChangesNothingOnTheFirstNoteAfterARepeat() {
        score.loadFixture(SongFixture.REPEAT_BETWEEN_NOTE_PAIRS);

        openAndAssertRefused(EXTEND_BACK_KEY, SongFixture.REPEAT_BETWEEN_NOTE_PAIRS.at(Place.FIRST_NOTE_AFTER_REPEAT),
            "in an empty editor on the first note after a repeat");
    }

    private void openAndAssertRefused(char key, ElementLocation noteLocation, String where) {
        var before = songNotation();

        lyrics.openLyricEditorOn(noteLocation);
        lyrics.typeRefused(key);

        lyrics.assertEditorOn(noteLocation, key + " " + where + " leaves the editor on the note");
        assertThat(songNotation()).as(key + " " + where + " changes no lyric").isEqualTo(before);
        lyrics.closeEditor();
    }

    private List<List<String>> songNotation() {
        return AppDriver.readOnEventThread(() -> LyricNotes.notation(score.song()));
    }

    @Test
    void testADoubleClickOnANoteOpensTheLyricEditorOnIt() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        var note = SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC);
        score.enterSelectMode();

        app.doubleClickAt(score.elementScreenPoint(note));

        lyrics.assertEditorOn(note, "a double-click on a note opens the editor on it");
        lyrics.closeEditor();
    }

    @Test
    void testAnUnderscoreThatWouldOverfillTheLineBeforeShowsTheAlertAndChangesNothing() {
        score.loadFixture(SongFixture.TWO_LINES_OF_TWO_NOTES);
        var lastNoteOfFirstLine = SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.LAST_NOTE_OF_FIRST_LINE);
        var firstNoteOfSecondLine = SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.FIRST_NOTE_OF_SECOND_LINE);
        lyrics.openLyricEditorOn(SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.FIRST_NOTE));
        paste(WIDEST_LETTER.repeat(FIRST_SYLLABLE_LETTERS));
        lyrics.type(" ");
        lyrics.assertEditorOn(lastNoteOfFirstLine, "the first syllable fits, and Space moves on");
        // The second syllable fills the line so far that a melisma line out of it has no room.
        paste(WIDEST_LETTER.repeat(LAST_SYLLABLE_WIDE_LETTERS) + NARROW_LETTER);
        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
        var before = songNotation();
        lyrics.openLyricEditorOn(firstNoteOfSecondLine);

        var alert = dialogs.awaitAlert(() -> lyrics.typeNow('_'));

        alert.requireMessage(Strings.ERROR_LINE_FULL_OTHER_LINE.get());
        dialogs.dismissAlert(alert);
        app.pause();
        lyrics.assertEditorOn(firstNoteOfSecondLine, "the editor stays open on the note");
        assertThat(songNotation()).as("the refused melisma changes no lyric").isEqualTo(before);
        lyrics.closeEditor();
    }

    @Test
    void testAClickOnAnotherNoteWithASyllableTheLineCannotHoldShowsOneAlertDropsItAndSelectsThatNote() {
        pasteASyllableTheLineCannotHold();
        var before = lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE);
        var clicked = SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.FIRST_NOTE);

        score.selectNote(clicked);
        closeLineFullAlert(dialogs.awaitAlert());

        assertTheSyllableIsDropped(before);
        var selection = score.selection();
        assertThat(selection).as("the click selects the note").isNotNull();
        assertThat(selection.range().begin()).as("the clicked note").isEqualTo(clicked.elementIndex());
        assertThat(selection.range().end()).as("the clicked note alone").isEqualTo(clicked.elementIndex());
        assertThat(AppDriver.readOnEventThread(AppDriver.actions().editLyricAction::isEnabled))
            .as("the edit is over, so Edit Lyric is enabled for the note")
            .isTrue();
        assertThat(AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getNoteDragHandler().isDragActive()))
            .as("the release of the press ends its drag")
            .isFalse();
    }

    @Test
    void testAClickInTheMessagesPanelWithASyllableTheLineCannotHoldShowsOneAlertAndDropsIt() {
        pasteASyllableTheLineCannotHold();
        var before = lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE);
        // The notes with no lyric give the panel its rows.
        panel.showMessagesPanel();

        panel.clickRow(panel.lintRowOf(MessagesPanelDriver::isMissingLyricMark));
        closeLineFullAlert(dialogs.awaitAlert());

        assertTheSyllableIsDropped(before);
        // A row acts when its press is released. The callout that it then shows closes as the alert
        // takes the focus, so the state of the list is what is left of the click.
        assertThat(AppDriver.readOnEventThread(() -> panel.reportList().getValueIsAdjusting()))
            .as("the list gets the release of the press")
            .isFalse();
    }

    private void assertTheSyllableIsDropped(List<String> lyricsBefore) {
        dialogs.assertNoAlertShows("one refused click shows one alert");
        assertThat(GuiActionRunner.execute(() -> ScoreDriver.scoreView().getActiveLyricEditor()))
            .as("the refused click closes the editor")
            .isNull();
        assertThat(lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE))
            .as("the refused syllable leaves the line's lyrics as they were")
            .isEqualTo(lyricsBefore);
    }

    @Test
    void testAPasteKeepsOnlyItsFirstWord() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        lyrics.openLyricEditorOn(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC));

        GuiActionRunner.execute(() -> lyrics.activeEditor().replaceSelection("  sri chinmoy"));

        assertThat(editorText()).isEqualTo("sri");
        lyrics.closeEditor();
    }

    @Test
    void testAltWithAOrNInsertsTheAccentedLetterAndShiftMakesItACapital() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        lyrics.openLyricEditorOn(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC));

        for (var keyCode : new int[]{KeyEvent.VK_A, KeyEvent.VK_N}) {
            lyrics.pressEditorKey(KeyStroke.getKeyStroke(keyCode, InputEvent.ALT_DOWN_MASK));
            lyrics.type(MAC_OPTION_CHARACTER);
            lyrics.pressEditorKey(
                KeyStroke.getKeyStroke(keyCode, InputEvent.ALT_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK));
            lyrics.type(MAC_OPTION_CHARACTER);
        }

        assertThat(editorText()).isEqualTo("\u0101\u0100\u00F1\u00D1");
        lyrics.closeEditor();
    }

    @Test
    void testTabMovesTheEditorToTheNextNoteAndShiftTabMovesItBack() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        var first = SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.FIRST_NOTE);
        lyrics.openLyricEditorOn(first);

        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0));
        lyrics.assertEditorOn(
            SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC), "Tab moves to the next note");

        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK));
        lyrics.assertEditorOn(first, "Shift-Tab moves back");
        lyrics.closeEditor();
    }

    @Test
    void testTabKeepsTheWordAndTheMelismaOfEachNote() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var first = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        lyrics.openLyricEditorOn(first);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("-");
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("_");

        lyrics.openLyricEditorOn(first);
        lyrics.type("lo");

        // Over the edited syllable, the untouched one and the melisma's stand-in, and off the end.
        for (var press = 0; press < NOTES_OF_THREE_NOTES; press++) {
            lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0));
        }

        assertThat(lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE))
            .as("Tab keeps the hyphen of the edited syllable, the melisma and its last carrier")
            .containsExactly("lo-", LyricEditorDriver.SYLLABLE + MELISMA_MARK, STOPS_MARK, "");
    }

    @Test
    void testALoneHyphenContinuesTheWordBeforeOntoTheNoteAndMovesOn() {
        score.loadFixture(SongFixture.THREE_NOTES);
        lyrics.openLyricEditorOn(SongFixture.THREE_NOTES.at(Place.FIRST_NOTE));
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("-");
        lyrics.assertEditorOn(
            SongFixture.THREE_NOTES.at(Place.SECOND_NOTE), "a hyphen after a syllable opens the next note");

        lyrics.type("-");

        lyrics.assertEditorOn(SongFixture.THREE_NOTES.at(Place.THIRD_NOTE), "a lone hyphen moves to the next note");
        assertThat(lyrics.lyricNotationOfElement(SongFixture.THREE_NOTES.at(Place.FIRST_NOTE)))
            .as("the word before continues")
            .isEqualTo(LyricEditorDriver.SYLLABLE + "-");
        assertThat(lyrics.lyricNotationOfElement(SongFixture.THREE_NOTES.at(Place.SECOND_NOTE)))
            .as("the note carries the word's hyphen")
            .isEqualTo("-");
        lyrics.closeEditor();
    }

    @Test
    void testSpaceOverAMelismaStandInErasesTheCarrierAndMovesOn() {
        score.loadFixture(SongFixture.THREE_NOTES);
        lyrics.openLyricEditorOn(SongFixture.THREE_NOTES.at(Place.FIRST_NOTE));
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("_");
        lyrics.closeEditor();
        lyrics.openLyricEditorOn(SongFixture.THREE_NOTES.at(Place.SECOND_NOTE));

        lyrics.type(" ");

        lyrics.assertEditorOn(SongFixture.THREE_NOTES.at(Place.THIRD_NOTE), "Space moves to the next note");
        assertThat(lyrics.lyricNotationOfElement(SongFixture.THREE_NOTES.at(Place.SECOND_NOTE)))
            .as("Space over the stand-in erases the carrier")
            .isEmpty();
        lyrics.closeEditor();
    }

    @Test
    void testEscapeWritesNothingThatWasTyped() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        var before = lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE);

        lyrics.openLyricEditorOn(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.FIRST_NOTE));
        lyrics.type("x");
        lyrics.closeEditor();

        assertThat(lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE)).as("Escape writes nothing typed")
            .isEqualTo(before);
    }

    @Test
    void testEscapeOnANoteWithNoLyricEndsTheWordThatTheSyllableBeforeLeftOpen() {
        score.loadFixture(SongFixture.THREE_NOTES);
        lyrics.openLyricEditorOn(SongFixture.THREE_NOTES.at(Place.FIRST_NOTE));
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.type("-");
        lyrics.assertEditorOn(
            SongFixture.THREE_NOTES.at(Place.SECOND_NOTE), "a hyphen opens the next note");

        lyrics.closeEditor();

        assertThat(lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE))
            .as("no syllable follows, so Escape ends the word at the syllable before")
            .containsExactly(LyricEditorDriver.SYLLABLE, "", "", "");
    }

    @Test
    void testASyllableStopsGrowingAtItsLimitWhereASelectedLetterCanStillBeReplaced() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        lyrics.openLyricEditorOn(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC));

        lyrics.type("a".repeat(MORE_LETTERS_THAN_A_SYLLABLE_HOLDS));
        var full = editorText();
        assertThat(full.length()).as("the syllable stops growing").isLessThan(MORE_LETTERS_THAN_A_SYLLABLE_HOLDS);

        GuiActionRunner.execute(() -> lyrics.activeEditor().select(0, 1));
        lyrics.type("b");

        assertThat(editorText()).as("a selected letter is replaced").isEqualTo('b' + full.substring(1));
        lyrics.closeEditor();
    }

    @Test
    void testSlashStopsAndStartsALineWithTheEditorOpenOverItsNote() {
        var fixture = SongFixture.LYRIC_LINE_STARTS;
        score.loadFixture(fixture);
        var before = lyrics.lineStartNotation();
        var note = fixture.at(Place.LINE_START_NOTE);
        lyrics.openLyricEditorOn(note);
        var text = editorText();
        var noteCenterX = score.elementBoundsInView(note).getCenterX();
        var editorOffset = editorCenterXInView() - noteCenterX;
        assertThat(editorShowsLineStartMark()).as("the open editor shows the mark").isTrue();

        lyrics.type(LINE_START_KEY);

        assertThat(lyrics.lineStartNotation()).as("the line start goes, and its barline with it")
            .containsExactly("*N=one N=two N=three N=four", before.getLast());
        var noteWithoutBarline = new ElementLocation(note.lineIndex(), note.elementIndex() - 1);
        assertTheEditorStands(noteWithoutBarline, text, editorOffset);
        assertThat(score.elementBoundsInView(noteWithoutBarline).getCenterX())
            .as("the note moves, so the editor had to follow it").isLessThan(noteCenterX - ROUNDING_VIEW_PX);
        assertThat(editorShowsLineStartMark()).as("the open editor shows no mark").isFalse();

        lyrics.type(LINE_START_KEY);

        assertThat(lyrics.lineStartNotation()).as("the line start and its barline are back").isEqualTo(before);
        assertTheEditorStands(note, text, editorOffset);
        assertThat(editorShowsLineStartMark()).as("the open editor shows the mark again").isTrue();
        lyrics.closeEditor();
    }

    @Test
    void testSlashOnTheSyllableBehindAStartingRestMovesTheLineStartToItAndASecondSlashStopsTheLine() {
        var fixture = SongFixture.LYRIC_LINE_START_AT_REST;
        score.loadFixture(fixture);
        var note = fixture.at(Place.NOTE_AFTER_LINE_START_REST);
        lyrics.openLyricEditorOn(note);
        assertThat(editorShowsLineStartMark()).as("the mark is under the rest, not in the open editor").isFalse();

        lyrics.type(LINE_START_KEY);

        assertThat(lyrics.lineStartNotation()).as("the line starts at the syllable, behind a barline of its own")
            .containsExactly("*R N=one N=two | R | *N=strengths R N=stretched F");
        lyrics.assertEditorOn(
            new ElementLocation(note.lineIndex(), note.elementIndex() + 1), "the editor stays open on its note");
        assertThat(editorShowsLineStartMark()).as("the open editor shows the mark").isTrue();

        lyrics.type(LINE_START_KEY);

        assertThat(lyrics.lineStartNotation()).as("the line stops, and only the barline of the start goes")
            .containsExactly("*R N=one N=two | R N=strengths R N=stretched F");
        lyrics.assertEditorOn(note, "the editor stays open on its note");
        assertThat(editorShowsLineStartMark()).as("the mark goes").isFalse();
        lyrics.closeEditor();
    }

    @Test
    void testSlashOnASyllableNextToALineStartBeepsOneTimeAndChangesNothing() {
        var fixture = SongFixture.LYRIC_LINE_STARTS;
        score.loadFixture(fixture);
        var before = lyrics.lineStartNotation();
        var note = fixture.at(Place.LAST_NOTE_OF_FIRST_LINE);
        lyrics.openLyricEditorOn(note);
        var text = editorText();

        lyrics.typeRefused(LineStartAction.KEY);

        lyrics.assertEditorOn(note, "the editor stays open on its note");
        assertEditorHolds(text, "the text stays");
        assertThat(lyrics.lineStartNotation()).as("no line starts").isEqualTo(before);
        lyrics.closeEditor();
    }

    private void assertTheEditorStands(ElementLocation note, String text, double offsetFromNote) {
        lyrics.assertEditorOn(note, "the editor stays open on its note");
        assertEditorHolds(text, "the text stays");
        assertThat(editorCenterXInView() - score.elementBoundsInView(note).getCenterX())
            .as("the editor stands over its note").isCloseTo(offsetFromNote, within(ROUNDING_VIEW_PX));
    }

    private double editorCenterXInView() {
        return AppDriver.readOnEventThread(() -> {
            var editor = lyrics.activeEditor();

            return SwingUtilities.convertRectangle(
                editor.getParent(), editor.getBounds(), score.viewport().getView()).getCenterX();
        });
    }

    private boolean editorShowsLineStartMark() {
        var image = PixelCapture.capture(AppDriver.readOnEventThread(lyrics::activeEditor));

        return PixelCapture.containsColor(
            image,
            new Rectangle(image.getWidth(), image.getHeight()),
            AppDriver.readOnEventThread(ScoreColors::getLineStartMarkColor));
    }

    @Test
    void testEnterInAClearedEditorOnALineStartWarnsOneTimeAndErasesTheLyric() {
        openAndClearTheLineStart();

        var alert = dialogs.awaitAlert(
            () -> app.sendKey(lyrics.activeEditor(), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)));

        assertTheLineStartIsErasedWhileTheAlertIsOpen();
        dialogs.dismissLineStartAlert(alert);
    }

    @Test
    void testAClickOnAnotherNoteWithALineStartClearedSelectsThatNoteAndThenWarnsOneTime() {
        openAndClearTheLineStart();
        var clicked = SongFixture.LYRIC_LINE_STARTS.at(Place.FIRST_NOTE);

        score.selectNote(clicked);

        var alert = dialogs.awaitAlert();
        var selection = score.selection();
        assertThat(selection).as("the click selects a note before the alert closes").isNotNull();
        assertThat(selection.range()).as("the clicked note alone")
            .isEqualTo(ElementRange.single(clicked.elementIndex()));
        assertTheLineStartIsErasedWhileTheAlertIsOpen();
        dialogs.dismissLineStartAlert(alert);
    }

    private void openAndClearTheLineStart() {
        score.loadFixture(SongFixture.LYRIC_LINE_STARTS);
        lyrics.openLyricEditorOn(SongFixture.LYRIC_LINE_STARTS.at(Place.LINE_START_NOTE));
        GuiActionRunner.execute(() -> {
            var editor = lyrics.activeEditor();
            editor.selectAll();
            editor.replaceSelection("");
        });
        assertEditorHolds("", "the editor is cleared");
    }

    private void assertTheLineStartIsErasedWhileTheAlertIsOpen() {
        assertThat(GuiActionRunner.execute(() -> ScoreDriver.scoreView().getActiveLyricEditor()))
            .as("the edit is over").isNull();
        assertThat(lyrics.lineStartNotation().getFirst())
            .as("the lyric goes, with its line start and its barline")
            .isEqualTo("*N=one N=two N N=four");
    }

    private String editorText() {
        return AppDriver.readOnEventThread(() -> lyrics.activeEditor().getText());
    }

    @Test
    void testNewAsksToSaveASyllableThatIsStillInTheEditor() {
        typeASyllableOnTheNoteWithoutOne();
        assertThat(GuiActionRunner.execute(() -> ScoreDriver.scoreView().getUndoHistory().isModified()))
            .as("the song has no other change")
            .isFalse();

        var question = dialogs.awaitAlertFromMenu("File > New", item -> item.getAction() instanceof NewAction);
        question.requireTitle(Strings.CONFIRM_TITLE_SAVE_CHANGES.get());
        dialogs.pressButton(question, Strings.BUTTON_DONT_SAVE.get());
    }

    @Test
    void testPrintJudgesTheSongWithTheEditThatIsStillInTheEditor() {
        // Print refuses this song in both cases, so no case opens the native print dialog.
        score.loadFixture(SongFixture.TITLE_THAT_DOES_NOT_FIT);
        lyrics.openLyricEditorOn(SongFixture.TITLE_THAT_DOES_NOT_FIT.at(Place.FIRST_NOTE));
        GuiActionRunner.execute(() -> lyrics.activeEditor().selectAll());
        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0));
        assertThat(editorText()).as("the editor holds no syllable").isEmpty();

        var alert = dialogs.awaitAlertFromMenu(AppDriver.actions().printAction);

        assertThat(dialogs.messageOf(alert))
            .as("the erased syllable leaves a note with no lyric, so the song has an error")
            .isEqualTo(Strings.ALERT_OUTPUT_WITH_ERRORS.format(Strings.ALERT_OUTPUT_PRINT.get()));
        dialogs.dismissAlert(alert);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("leaveCases")
    void testLeavingTheEditorWritesTheSyllableAndTheScoreKeysWork(LeaveCase testCase) {
        typeASyllableOnTheNoteWithoutOne();

        testCase.leave().accept(app, score);

        assertTheEditIsOverAndTheScoreKeysWork();
    }

    private void typeASyllableOnTheNoteWithoutOne() {
        score.loadFixture(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC);
        lyrics.openLyricEditorOn(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC));
        lyrics.type(LyricEditorDriver.SYLLABLE);
    }

    private void assertTheEditIsOverAndTheScoreKeysWork() {
        var note = SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.NOTE_WITHOUT_LYRIC);
        assertThat(GuiActionRunner.execute(() -> ScoreDriver.scoreView().getActiveLyricEditor()))
            .as("leaving the editor closes it")
            .isNull();
        assertThat(lyrics.lyricNotationOfElement(note)).as("leaving the editor writes the syllable")
            .isEqualTo(LyricEditorDriver.SYLLABLE);

        score.selectNote(SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC.at(Place.FIRST_NOTE));
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));

        GuiActionRunner.execute(() -> {
            var expected = score.song().elementAt(note);
            assertThat(ScoreDriver.scoreView().getSelectionCoordinator().getSingleSelectedElement())
                .as("the Right arrow key selects the next note")
                .isSameAs(expected);
        });
    }

    @Test
    void testALongSyllableOnALinesLastNoteClosesTheLineUpSoAHyphenShowsInsideTheStaff() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var lastNote = new ElementLocation(ScoreDriver.FIRST_LINE, score.elementCount(ScoreDriver.FIRST_LINE) - 1);
        var lastNoteXSsBefore = elementXSs(lastNote);

        lyrics.openLyricEditorOn(lastNote);
        lyrics.type(LONG_SYLLABLE);
        // The hyphen joins the next line's first syllable, which starts a line of the lyrics, to the word.
        dialogs.dismissLineStartAlert(dialogs.awaitAlert(() -> lyrics.typeNow('-')));
        lyrics.assertEditorOn(
            SongFixture.LONG_LAST_SYLLABLE.at(Place.FIRST_NOTE_OF_SECOND_LINE),
            "the hyphen fits, so the editor moves on to the next line's first note and stays open under the alert");
        lyrics.closeEditor();

        assertThat(elementXSs(lastNote))
            .as("the line closes up: the last note moves left to make room for the syllable and its hyphen")
            .isLessThan(lastNoteXSsBefore);

        var layout = score.layoutResultOf(ScoreDriver.FIRST_LINE);
        var lineWidthSs = AppDriver.readOnEventThread(() -> score.song().getLineWidthSs().value());
        assertThat(layout.overflowsStaffWidth()).as("the line closes up to fit inside the staff").isFalse();
        assertThat(layout.getLyricConnectors())
            .as("at least one hyphen shows after the syllable, inside the staff")
            .anySatisfy(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.HYPHEN);
                assertThat(connector.anchor()).isEqualTo(syllableAt(lastNote));
                assertThat(connector.extent().rightXSs()).isLessThanOrEqualTo(lineWidthSs + TOLERANCE_SS);
            });
    }

    @Test
    void testASyllableTheLineCannotHoldShowsTheAlertAndLeavesTheEditorOpen() {
        var syllable = pasteASyllableTheLineCannotHold();
        var before = lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE);

        closeLineFullAlert(dialogs.awaitAlert(() -> lyrics.typeNow('-')));

        assertTheSyllableIsRefused(syllable, before);
    }

    @Test
    void testASwitchToAnotherApplicationWithASyllableTheLineCannotHoldShowsOneAlertAndLeavesTheEditorOpen() {
        var syllable = pasteASyllableTheLineCannotHold();
        var before = lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE);

        app.switchToOtherApplicationAndBack();

        var alert = dialogs.awaitAlert();
        assertThat(dialogs.showingAlerts()).as("the switch and the return show one alert").hasSize(1);
        closeLineFullAlert(alert);
        dialogs.assertNoAlertShows("no second alert shows after OK");

        assertTheSyllableIsRefused(syllable, before);
    }

    /**
     * Leaves the editor open on the last note of the first line of
     * {@link SongFixture#TWO_LINES_OF_TWO_NOTES}, with the syllable in it and not in the song.
     */
    private String pasteASyllableTheLineCannotHold() {
        score.loadFixture(SongFixture.TWO_LINES_OF_TWO_NOTES);

        var syllable = syllableWiderThanHalfTheStaff();
        lyrics.openLyricEditorOn(SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.FIRST_NOTE));
        paste(syllable);
        lyrics.type(" ");
        lyrics.assertEditorOn(
            SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.LAST_NOTE_OF_FIRST_LINE),
            "one syllable wider than half the staff fits, and Space moves on");
        paste(syllable);

        return syllable;
    }

    private void closeLineFullAlert(JOptionPaneFixture alert) {
        alert.requireMessage(Strings.ERROR_LINE_FULL_LYRIC.get());
        dialogs.dismissAlert(alert);
        app.pause();
    }

    /** Closes the editor, so that the syllable opens no alert later. */
    private void assertTheSyllableIsRefused(String syllable, List<String> lyricsBefore) {
        lyrics.assertEditorOn(
            SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.LAST_NOTE_OF_FIRST_LINE),
            "the editor stays open on the note");
        assertEditorHolds(syllable, "the editor keeps the refused syllable");
        assertThat(lyrics.lyricNotationOfLine(ScoreDriver.FIRST_LINE))
            .as("the refused syllable leaves the line's lyrics as they were")
            .isEqualTo(lyricsBefore);
        lyrics.closeEditor();
    }

    /**
     * The element's x in the layout of its line. The element is read again on each call, because a
     * lyric edit can replace it.
     */
    private double elementXSs(ElementLocation location) {
        var layout = score.layoutResultOf(location.lineIndex());

        return AppDriver.readOnEventThread(() -> layout.requireElementColumn(score.song().elementAt(location)).getXSs());
    }

    private void paste(String syllable) {
        GuiActionRunner.execute(() -> lyrics.activeEditor().replaceSelection(syllable));
        assertEditorHolds(syllable, "the editor takes the whole pasted syllable");
    }

    private void assertEditorHolds(String text, String promise) {
        assertThat(GuiActionRunner.execute(() -> lyrics.activeEditor().getText())).as(promise).isEqualTo(text);
    }

    /**
     * The shortest run of the widest letter that is wider than half the staff, so a line holds one
     * and never two. No syllable the editor takes is wider than the whole staff.
     */
    private String syllableWiderThanHalfTheStaff() {
        return AppDriver.readOnEventThread(() -> {
            var metrics = ScoreDriver.scoreView().getLyricFontMetrics();
            var halfStaffWidthSs = score.song().getLineWidthSs().value() / 2;
            var syllable = WIDEST_LETTER;

            while (metrics.syllableWidthSs(LyricNotes.text(syllable)) <= halfStaffWidthSs) {
                syllable += WIDEST_LETTER;
            }

            return syllable;
        });
    }
}
