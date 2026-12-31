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

package songscribe.ui.component;

import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeReport;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.Ss;
import songscribe.dom.StaffElementFactory;
import songscribe.message.notification.ActiveScriptDidChangeNotification;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.SongWasEditedNotification;
import songscribe.ui.action.MockEnvHelper;
import songscribe.undo.SongUndo;
import songscribe.undo.UndoHistory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static songscribe.dom.ReportedChanges.ONE_CHANGE;

/**
 * The status that {@link ReportPanel} publishes across a sequence of edits.
 */
class ReportPanelStatusTest extends UnitTest {

    /**
     * A panel that lists the change of one edit.
     *
     * @param panel           the panel
     * @param history         the history of the edited song
     * @param editWithChange  the edit that the panel heard, which reports a change
     * @param editWithNothing the same edit with no change to report
     */
    private record ChangesListed(
        ReportPanel panel,
        UndoHistory history,
        SongWasEditedNotification editWithChange,
        SongWasEditedNotification editWithNothing
    ) {
    }

    private record NextEventCase(String description, Consumer<ChangesListed> event, ReportStatus expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NextEventCase> nextEventCases() {
        return Stream.of(
            new NextEventCase("an edit with no change removes them",
                listed -> listed.panel().lintInputsDidChange(listed.editWithNothing()),
                ReportStatus.EMPTY),
            new NextEventCase("an undo removes them",
                listed -> listed.history().undo(),
                ReportStatus.EMPTY),
            new NextEventCase("a redo removes them",
                listed -> {
                    listed.history().undo();
                    listed.panel().lintInputsDidChange(listed.editWithChange());
                    listed.history().redo();
                },
                ReportStatus.EMPTY),
            new NextEventCase("a load with no change removes them",
                listed -> listed.panel().lintInputsDidChange(new DocumentDidLoadNotification(ChangeReport.EMPTY)),
                ReportStatus.EMPTY),
            new NextEventCase("a change of the script keeps them",
                listed -> listed.panel().lintInputsDidChange(new ActiveScriptDidChangeNotification()),
                ReportStatus.CHANGES)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nextEventCases")
    void testTheListedChangesLastUntilTheNextEditLoadUndoOrRedo(NextEventCase testCase) {
        // Made before the panel, which would also hear the edits that they are made from.
        var song = songToEdit();
        // Open until the test ends, so that the song announces the undo and the redo too.
        try (var undo = new SongUndo(song, messageCenter)) {
            song.withModification(() -> song.setRowHeightAdjustmentSs(new Ss(1)));
            assertStatusAfter(testCase, undo.edits().getFirst(), undo.history());
        }
    }

    private void assertStatusAfter(NextEventCase testCase, SongWasEditedNotification edit, UndoHistory history) {
        var scoreView = MockEnvHelper.setupMockEnv(messageCenter).frame().getScoreView();
        var panel = new ReportPanel(mock(MessagesSplit.class), scoreView, messageCenter);
        var editWithChange = withOneChange(edit);
        panel.lintInputsDidChange(editWithChange);
        assertThat(panel.status().get()).as("the status after the edit").isEqualTo(ReportStatus.CHANGES);

        testCase.event().accept(new ChangesListed(panel, history, editWithChange, edit));

        assertThat(panel.status().get()).isEqualTo(testCase.expected());
    }

    private static Song songToEdit() {
        return SongFactory.buildSong(line -> line.append(StaffElementFactory.crotchetRest()));
    }

    /**
     * The notification of a real edit, because only a song delivers one, with {@link #ONE_CHANGE} in
     * place of that edit's own report.
     */
    private static SongWasEditedNotification withOneChange(SongWasEditedNotification edit) {
        return new SongWasEditedNotification(edit.getSong(), edit.getBatch(), ONE_CHANGE, edit.lostLineStart());
    }
}
