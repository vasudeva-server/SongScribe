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

package songscribe.dom;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ProjectedWalks.assertWalkAgreesWithLanding;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.keyChangeAt;
import static songscribe.dom.SongFactory.songWithKeyedSecondLine;

/**
 * {@link KeyEdit#walk}'s promise: the accidentals a key edit is measured with are the ones it leaves.
 * Position 3 is the F that every key here with a sharp alters, and position 4 is an E.
 */
class KeyEditTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    private static final int AFTER_FIRST_NOTE = 1;
    private static final int AFTER_FIRST_BARLINE = 2;

    private static final String LINE_LEAVING_FLATS_IN_FORCE = "4f 3f";
    private static final String FOLLOWING_LINE = "4 3 4 3s";

    /**
     * @param song builds the song before the edit
     * @param site where the key is written on the edited line
     * @param key  the key written there
     */
    private record KeyEditCase(
        String description, Supplier<Song> song, int editedLineIndex, Function<Line, KeyChangeSite> site, Key key) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyEditCases")
    void testAProjectedWalkAgreesWithWhatTheKeyEditLeaves(KeyEditCase testCase) {
        var song = testCase.song().get();
        var edit = KeyEdit.of(testCase.site().apply(song.getLine(testCase.editedLineIndex())), testCase.key());
        var walk = edit.walk();

        assertThat(walk)
            .as("the fixture reaches the case only if the edit changes the accidental state of a note")
            .isNotEmpty();
        assertWalkAgreesWithLanding(song, List.of(), walk, edit::apply);
    }

    static Stream<KeyEditCase> keyEditCases() {
        return Stream.of(
            new KeyEditCase("a line key change",
                () -> compactSong(Key.NO_ACCIDENTALS, "4 3 4 3s", FOLLOWING_LINE), FIRST_LINE,
                KeyChangeSite.LineKey::new, Key.ONE_SHARP),
            new KeyEditCase("a line key change that deletes a later key change on its line",
                () -> compactSong(Key.NO_ACCIDENTALS, "4 3n | K:ONE_SHARP 4 3s", FOLLOWING_LINE), FIRST_LINE,
                KeyChangeSite.LineKey::new, Key.ONE_SHARP),
            new KeyEditCase("a line key change that deletes a key change on the following line",
                () -> compactSong(Key.NO_ACCIDENTALS, "4 3n", "4 3n | K:ONE_SHARP 4 3"), FIRST_LINE,
                KeyChangeSite.LineKey::new, Key.ONE_SHARP),
            new KeyEditCase("a line key change that makes the own key of the following line redundant",
                () -> songWithKeyedSecondLine(Key.ONE_SHARP, "4 3n", "4 3"), FIRST_LINE,
                KeyChangeSite.LineKey::new, Key.ONE_SHARP),
            new KeyEditCase("a key change inserted behind the barline it needs",
                () -> compactSong(Key.NO_ACCIDENTALS, "3s 4 3n", FOLLOWING_LINE), FIRST_LINE,
                line -> new KeyChangeSite.NewPosition(line, AFTER_FIRST_NOTE), Key.ONE_SHARP),
            new KeyEditCase("a key change inserted behind a barline that is there",
                () -> compactSong(Key.NO_ACCIDENTALS, "3s | 4 3n", FOLLOWING_LINE), FIRST_LINE,
                line -> new KeyChangeSite.NewPosition(line, AFTER_FIRST_BARLINE), Key.ONE_SHARP),
            new KeyEditCase("an inserted key change that deletes a later key change",
                () -> compactSong(Key.NO_ACCIDENTALS, "3s 4 3n | K:ONE_SHARP 4 3", FOLLOWING_LINE), FIRST_LINE,
                line -> new KeyChangeSite.NewPosition(line, AFTER_FIRST_NOTE), Key.ONE_SHARP),
            new KeyEditCase("a key change given another key",
                () -> compactSong(Key.NO_ACCIDENTALS, "3s | K:ONE_FLAT 4 3n", FOLLOWING_LINE), FIRST_LINE,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, AFTER_FIRST_BARLINE)), Key.ONE_SHARP),
            new KeyEditCase("a key change given the key in front of it, which deletes it",
                () -> compactSong(Key.NO_ACCIDENTALS, "3s | K:ONE_SHARP 4 3", FOLLOWING_LINE), FIRST_LINE,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, AFTER_FIRST_BARLINE)), Key.NO_ACCIDENTALS),
            new KeyEditCase("a key change given the key in front of it, behind a closing repeat that stays",
                () -> compactSong(Key.NO_ACCIDENTALS, "3s :| K:ONE_SHARP 4 3", FOLLOWING_LINE), FIRST_LINE,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, AFTER_FIRST_BARLINE)), Key.NO_ACCIDENTALS),
            new KeyEditCase("a key change given the key in front of it, behind an annotated barline that stays",
                () -> compactSong(Key.NO_ACCIDENTALS, "3s |a K:ONE_SHARP 4 3", FOLLOWING_LINE), FIRST_LINE,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, AFTER_FIRST_BARLINE)), Key.NO_ACCIDENTALS),
            new KeyEditCase("a line key change that deletes a later key change behind a closing repeat that stays",
                () -> compactSong(Key.NO_ACCIDENTALS, "4 3n :| K:ONE_SHARP 4 3s", FOLLOWING_LINE), FIRST_LINE,
                KeyChangeSite.LineKey::new, Key.ONE_SHARP),
            new KeyEditCase("a line key change that deletes a later key change behind an annotated barline that stays",
                () -> compactSong(Key.NO_ACCIDENTALS, "4 3n |a K:ONE_SHARP 4 3s", FOLLOWING_LINE), FIRST_LINE,
                KeyChangeSite.LineKey::new, Key.ONE_SHARP),
            new KeyEditCase("a line key change that ends the accidentals in force from the line before",
                () -> compactSong(Key.NO_ACCIDENTALS, LINE_LEAVING_FLATS_IN_FORCE, "3 4", FOLLOWING_LINE), SECOND_LINE,
                KeyChangeSite.LineKey::new, Key.ONE_SHARP),
            new KeyEditCase("a key change inserted behind a note altered by the line before",
                () -> compactSong(Key.NO_ACCIDENTALS, LINE_LEAVING_FLATS_IN_FORCE, "3 4 3n", FOLLOWING_LINE), SECOND_LINE,
                line -> new KeyChangeSite.NewPosition(line, AFTER_FIRST_NOTE), Key.ONE_SHARP),
            new KeyEditCase("a deleted key change, behind which an accidental of the line before is in force again",
                () -> compactSong(
                    Key.NO_ACCIDENTALS, LINE_LEAVING_FLATS_IN_FORCE, "3 | K:ONE_SHARP 4 3", FOLLOWING_LINE), SECOND_LINE,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, AFTER_FIRST_BARLINE)), Key.NO_ACCIDENTALS)
        );
    }
}
