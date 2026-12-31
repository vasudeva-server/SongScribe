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
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.Script;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.UIAction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The barline before a note where a line of the lyrics starts cannot be deleted or pasted over: an
 * alert says so, and nothing changes. After an edit that deletes a line start, an alert says so one
 * time. Which edits delete a line start is unit-tested in {@code LineStartsTest}.
 */
class LineStartPromptTest extends E2ETest {

    private static final SongFixture FIXTURE = SongFixture.LYRIC_LINE_STARTS;

    private static final String FIRST_LINE_NOTATION = "*N=one N=two | *N=three N=four";
    private static final String SECOND_LINE_NOTATION = "*N=five N=six N=seven N=eight F";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);
    private final UndoDriver undo = new UndoDriver(app);

    /**
     * One deletion of a line start.
     *
     * @param description names the parameterized case
     * @param select      selects what Delete then deletes
     * @param expected    the song after the deletion
     */
    private record DeletionCase(
        String description, Consumer<LineStartPromptTest> select, List<String> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DeletionCase> deletionCases() {
        return Stream.of(
            new DeletionCase(
                "a lyric",
                test -> test.hitRegions.selectDecoration(
                    ScoreDriver.FIRST_LINE,
                    test.hitRegions.lyricTarget(FIXTURE.at(Place.LINE_START_NOTE), Script.LATIN)),
                List.of("*N=one N=two N N=four", SECOND_LINE_NOTATION)),
            new DeletionCase(
                "a range",
                test -> test.score.selectRange(
                    FIXTURE.at(Place.LINE_START_NOTE), FIXTURE.at(Place.LAST_NOTE_OF_FIRST_LINE)),
                List.of("*N=one N=two", SECOND_LINE_NOTATION)),
            new DeletionCase(
                "a line",
                test -> test.score.selectLine(ScoreDriver.SECOND_LINE),
                List.of(FIRST_LINE_NOTATION + " F"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deletionCases")
    void testTheDeletionOfALineStartWarnsOneTimeAndGoesAhead(DeletionCase testCase) {
        score.loadFixture(FIXTURE);
        var cleanTitle = undo.cleanTitle();
        testCase.select().accept(this);

        var alert = dialogs.awaitAlertFromMenu(AppDriver.actions().deleteAction);

        assertThat(lyrics.lineStartNotation()).as("the deletion is made while the alert is open")
            .isEqualTo(testCase.expected());
        dialogs.dismissLineStartAlert(alert);

        undo.undo();

        assertThat(lyrics.lineStartNotation()).as("one Undo restores the song")
            .containsExactly(FIRST_LINE_NOTATION, SECOND_LINE_NOTATION);
        undo.assertUnmodified(cleanTitle, "after one Undo");
    }

    @Test
    void testDeleteOfTheBarlineBeforeALineStartShowsTheAlertAndChangesNothing() {
        score.loadFixture(FIXTURE);

        assertRefusedOnTheBarline(AppDriver.actions().deleteAction);
    }

    @Test
    void testAPasteOverTheBarlineBeforeALineStartShowsTheAlertAndChangesNothing() {
        score.loadFixture(FIXTURE);
        score.copyWithShortcut(FIXTURE.at(Place.FIRST_NOTE));

        assertRefusedOnTheBarline(AppDriver.actions().pasteAction);
    }

    private void assertRefusedOnTheBarline(UIAction action) {
        var cleanTitle = undo.cleanTitle();
        score.selectNote(FIXTURE.at(Place.BARLINE));

        var alert = dialogs.awaitAlertFromMenu(action);

        assertThat(dialogs.messageOf(alert)).isEqualTo(Strings.ALERT_LINE_START_BARLINE.get());
        dialogs.dismissAlert(alert);
        app.pause();
        dialogs.assertNoAlertShows("the refusal is the only alert");
        assertThat(lyrics.lineStartNotation()).as("nothing changes")
            .containsExactly(FIRST_LINE_NOTATION, SECOND_LINE_NOTATION);
        undo.assertUnmodified(cleanTitle, "after the alert");
    }
}
