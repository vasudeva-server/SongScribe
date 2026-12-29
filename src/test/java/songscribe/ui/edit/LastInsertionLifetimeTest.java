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

package songscribe.ui.edit;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeReport;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;

/** How long {@link LastInsertion#get} holds a placed element. */
class LastInsertionLifetimeTest extends UnitTest {

    private final LastInsertion lastInsertion = new LastInsertion(messageCenter);
    private StaffElement placed;
    private Song song;
    private SongUndo songUndo;

    // The checker does not see that closeUndoHistory closes what this opens.
    @SuppressWarnings("MustBeClosedChecker")
    @BeforeEach
    void setUp() {
        placed = crotchet();
        song = songOfLines(List.of(placed, finalDoubleBarline()));
        // A song announces its edits through its undo history.
        songUndo = new SongUndo(song, messageCenter);
    }

    @AfterEach
    void closeUndoHistory() {
        songUndo.close();
    }

    @Test
    void testThePlacedElementIsTheLastInsertionOnceItsEditCommits() {
        place(placed);

        assertThat(lastInsertion.get()).isEqualTo(new Insertion(placed));
    }

    @Test
    void testAPlacedElementThatItsOwnEditDeletesIsNotTheLastInsertion() {
        var line = song.getLine(0);

        song.edit(null, () -> {
            lastInsertion.arm(placed);
            line.deleteElements(line.effectiveRange(ElementRange.single(line.getElementIndex(placed))));
        });

        assertThat(lastInsertion.get()).isNull();
    }

    private record ClearCase(String description, Consumer<Song> change) {

        @Override
        public String toString() {
            return description;
        }
    }

    private Stream<ClearCase> clearCases() {
        return Stream.of(
            new ClearCase("a change of the song that places nothing", LastInsertionLifetimeTest::changeSong),
            new ClearCase("a change of mode",
                _ -> messageCenter.post(new ModeDidChangeNotification(Mode.SELECT))),
            new ClearCase("a change of document",
                _ -> messageCenter.post(new DocumentDidLoadNotification(ChangeReport.EMPTY)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clearCases")
    void testALaterChangeClearsThePlacedElement(ClearCase testCase) {
        place(placed);

        testCase.change().accept(song);

        assertThat(lastInsertion.get()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clearCases")
    void testALaterChangeClearsAKeptInsertion(ClearCase testCase) {
        lastInsertion.keep(new Insertion(placed));
        assertThat(lastInsertion.get()).isEqualTo(new Insertion(placed));

        testCase.change().accept(song);

        assertThat(lastInsertion.get()).isNull();
    }

    private void place(StaffElement element) {
        song.edit(null, () -> {
            lastInsertion.arm(element);
            song.insertEmptyLine(song.lineCount());
        });
    }

    private static void changeSong(Song song) {
        song.edit(null, () -> song.insertEmptyLine(song.lineCount()));
    }
}
