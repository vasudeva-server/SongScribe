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

import java.util.List;
import java.util.Objects;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.SyllableText;
import songscribe.e2e.SongFixture.Place;
import songscribe.layout.LyricConnectorLayout;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A syllable and a hyphen on a line's last note, where the line has little room left. When the
 * line can close up, a hyphen shows after the syllable inside the staff. When it cannot,
 * committing the syllable, with a key or with a switch to another application, shows the alert one
 * time, keeps the line as it was and leaves the editor open.
 */
class LyricEditorLineFitTest extends E2ETest {

    private static final int LINE = ScoreDriver.FIRST_LINE;

    private static final String WIDEST_LETTER = "W";

    /**
     * Reaches almost to the end of the staff on the last note of the first line of
     * {@link SongFixture#LONG_LAST_SYLLABLE}.
     */
    private static final String LONG_SYLLABLE = "swell";

    /** The rounding that a position collects from the sum of the gaps of a line, and nothing more. */
    private static final double TOLERANCE_SS = 1.0e-9;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @Test
    void testALongSyllableOnALinesLastNoteClosesTheLineUpSoAHyphenShowsInsideTheStaff() {
        score.loadFixture(SongFixture.LONG_LAST_SYLLABLE);
        var lastNote = AppDriver.readOnEventThread(() -> new ElementLocation(LINE, score.song().getLine(LINE).elementCount() - 1));
        var lastNoteXSsBefore = elementXSs(lastNote);

        lyrics.openLyricEditorOn(lastNote);
        lyrics.type(LONG_SYLLABLE);
        typeExpectingNoAlert('-');
        lyrics.assertEditorOn(
            SongFixture.LONG_LAST_SYLLABLE.at(Place.FIRST_NOTE_OF_SECOND_LINE),
            "the hyphen fits, so the editor moves on to the next line's first note");
        lyrics.closeEditor();

        assertThat(elementXSs(lastNote))
            .as("the line closes up: the last note moves left to make room for the syllable and its hyphen")
            .isLessThan(lastNoteXSsBefore);

        var layout = score.layoutResultOf(LINE);
        var lineWidthSs = AppDriver.readOnEventThread(() -> score.song().getLineWidthSs().value());
        var hyphenWidthSs = AppDriver.readOnEventThread(() -> score.scoreView().getLyricFontMetrics().widths().hyphenWidthSs());
        assertThat(layout.overflowsStaffWidth()).as("the line closes up to fit inside the staff").isFalse();
        assertThat(layout.getLyricConnectors())
            .as("at least one hyphen shows after the syllable, inside the staff")
            .anySatisfy(connector -> {
                assertThat(connector.kind()).isEqualTo(LyricConnectorLayout.Kind.HYPHEN);
                assertThat(connector.sourceElementIndex()).isEqualTo(lastNote.elementIndex());
                assertThat(connector.endXSs()).isLessThanOrEqualTo(lineWidthSs);
                assertThat(connector.endXSs() - connector.startXSs())
                    .isGreaterThanOrEqualTo(hyphenWidthSs - TOLERANCE_SS);
            });
    }

    @Test
    void testASyllableTheLineCannotHoldShowsTheAlertAndLeavesTheEditorOpen() {
        var syllable = pasteASyllableTheLineCannotHold();
        var before = lyrics.lyricNotationOfLine(LINE);

        closeLineFullAlert(dialogs.awaitAlert(() -> lyrics.typeNow('-')));

        assertTheSyllableIsRefused(syllable, before);
    }

    @Test
    void testASwitchToAnotherApplicationWithASyllableTheLineCannotHoldShowsOneAlertAndLeavesTheEditorOpen() {
        var syllable = pasteASyllableTheLineCannotHold();
        var before = lyrics.lyricNotationOfLine(LINE);

        app.switchToOtherApplicationAndBack();

        var alert = dialogs.awaitAlert();
        assertThat(dialogs.showingAlerts()).as("the switch and the return show one alert").hasSize(1);
        closeLineFullAlert(alert);
        assertNoAlertShows("no second alert shows after OK");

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
        alert.requireMessage(Strings.get(Strings.ERROR_LINE_FULL_LYRIC));
        alert.okButton().click();
        app.robot().waitForIdle();
        app.pause();
    }

    /** Closes the editor, so that the syllable opens no alert later. */
    private void assertTheSyllableIsRefused(String syllable, List<String> lyricsBefore) {
        lyrics.assertEditorOn(
            SongFixture.TWO_LINES_OF_TWO_NOTES.at(Place.LAST_NOTE_OF_FIRST_LINE),
            "the editor stays open on the note");
        assertEditorHolds(syllable, "the editor keeps the refused syllable");
        assertThat(lyrics.lyricNotationOfLine(LINE)).as("the refused syllable leaves the line's lyrics as they were")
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

    /**
     * Queues the key on the event thread, because a key that opens the modal alert holds that
     * thread, and asserts that no alert shows.
     */
    private void typeExpectingNoAlert(char character) {
        SwingUtilities.invokeLater(() -> lyrics.typeNow(character));
        app.robot().waitForIdle();
        app.pause();

        assertNoAlertShows("'" + character + "' shows no alert that the line is too full");
    }

    /**
     * An alert that does show is closed first, so that no dialog stays open for the next class.
     */
    private void assertNoAlertShows(String promise) {
        var alerts = dialogs.showingAlerts();
        alerts.forEach(alert -> new JOptionPaneFixture(app.robot(), alert).okButton().click());
        assertThat(alerts).as(promise).isEmpty();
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
            var metrics = score.scoreView().getLyricFontMetrics();
            var halfStaffWidthSs = score.song().getLineWidthSs().value() / 2;
            var syllable = WIDEST_LETTER;

            while (metrics.lyricBoxWidthSs(Objects.requireNonNull(SyllableText.from(syllable)))
                <= halfStaffWidthSs) {
                syllable += WIDEST_LETTER;
            }

            return syllable;
        });
    }
}
