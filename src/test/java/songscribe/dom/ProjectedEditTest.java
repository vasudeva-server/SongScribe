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

package songscribe.dom;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.ProjectedWalks.assertWalkAgreesWithLanding;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.songWithKeyedSecondLine;

/**
 * {@link ProjectedEdit}'s promise, stated on its class Javadoc: an edit's preview and its result
 * cannot disagree about a note. A projected walk, taken before anything commits, is compared
 * against the same edit committed for real, over every note: one the projection restamped holds
 * the state it predicted, and every other note keeps the state it had.
 */
class ProjectedEditTest extends UnitTest {

    private static final int F = 3;
    private static final int OTHER = 4;

    /** A song, the projected edit, and the same edit committed through the live route. */
    private record Fixture(Song song, ProjectedEdit edit, Runnable land) {}

    private record ProjectionCase(String description, Supplier<Fixture> arrange) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("projectionCases")
    void testAProjectedWalkAgreesWithWhatActuallyLandsWhenTheEditCommits(ProjectionCase testCase) {
        var fixture = testCase.arrange().get();
        var edit = fixture.edit();

        assertWalkAgreesWithLanding(fixture.song(), edit.inserted(), edit.walk(), fixture.land());
    }

    /**
     * One note inserted at the end of a one-line song in {@link Key#NO_ACCIDENTALS}.
     *
     * @param description the case, as the test's display name
     * @param notation    the line's compact notation
     * @param inserted    the note to insert
     * @param expected    the alteration the inserted note sounds once the edit lands
     */
    private record DecidedCase(
        String description, String notation, Supplier<NoteElement> inserted, Accidental expected
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("decidedCases")
    void testAnInsertedNoteIsDecidedBeforeItLandsAsTheChainWalkWillDecideIt(DecidedCase testCase) {
        var line = compactSong(Key.NO_ACCIDENTALS, testCase.notation()).getLine(0);
        var inserted = testCase.inserted().get();
        var edit = ProjectedEdit.inserting(line, line.elementCount(), List.of(inserted));

        assertThat(edit.decidedFor(inserted).sounding()).isEqualTo(testCase.expected());
    }

    /**
     * @param description the case, as the test's display name
     * @param song        builds the song before the edit
     * @param edit        the edit to the first line
     * @param expected    the key the line after the edited one starts in once the edit lands, or null
     *                    when the edited line is the last
     */
    private record NextLineCase(
        String description, Supplier<Song> song, Function<Line, ProjectedEdit> edit, @Nullable Key expected
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nextLineCases")
    void testTheLineAfterTheEditedOneStartsInTheKeyItWillHaveOnceTheEditLands(NextLineCase testCase) {
        var line = testCase.song().get().getLine(0);

        assertThat(testCase.edit().apply(line).nextLineStartKey()).isEqualTo(testCase.expected());
    }

    static Stream<NextLineCase> nextLineCases() {
        return Stream.of(
            new NextLineCase("an edited line that is the last",
                () -> compactSong(Key.NO_ACCIDENTALS, F + " " + OTHER),
                line -> ProjectedEdit.inserting(line, 0, List.of(StaffElementFactory.note(F))), null),
            new NextLineCase("a following line that inherits the key the edit moves the edited line to",
                () -> compactSong(Key.NO_ACCIDENTALS, F + " " + OTHER, String.valueOf(OTHER)),
                line -> ProjectedEdit.inserting(line, 0, List.of(StaffElementFactory.note(F)))
                    .movingLineKeyTo(Key.ONE_SHARP),
                Key.ONE_SHARP),
            new NextLineCase("a following line that inherits the key a fragment ends the edited line in",
                () -> compactSong(Key.NO_ACCIDENTALS, F + " " + OTHER, String.valueOf(OTHER)),
                line -> ProjectedEdit.inserting(line, line.elementCount(), List.of(
                    StaffElementFactory.singleBarline(), StaffElementFactory.keyChange(Key.ONE_SHARP))),
                Key.ONE_SHARP),
            new NextLineCase("a following line with a key of its own",
                () -> songWithKeyedSecondLine(Key.ONE_FLAT, F + " " + OTHER, String.valueOf(OTHER)),
                line -> ProjectedEdit.inserting(line, 0, List.of(StaffElementFactory.note(F)))
                    .movingLineKeyTo(Key.ONE_SHARP),
                Key.ONE_FLAT)
        );
    }

    static Stream<DecidedCase> decidedCases() {
        return Stream.of(
            new DecidedCase("a bare note adopts the sharp in force at its staff position",
                F + "s " + OTHER, () -> StaffElementFactory.note(F), Accidental.SHARP),
            new DecidedCase("a bare note with nothing in force at its staff position sounds the key's alteration",
                String.valueOf(OTHER), () -> StaffElementFactory.note(F), Accidental.NATURAL),
            new DecidedCase("a note with its own accidental keeps it",
                F + "s " + OTHER, () -> StaffElementFactory.note(F, Accidental.FLAT), Accidental.FLAT)
        );
    }

    static Stream<ProjectionCase> projectionCases() {
        return Stream.of(
            new ProjectionCase("a note replaced by a key change", ProjectedEditTest::replacementCase),
            new ProjectionCase("a fragment holding a key change past its first element, inserted",
                ProjectedEditTest::fragmentWithKeyChangeCase),
            new ProjectionCase("a fragment inserted at the start of the song under a new starting key",
                ProjectedEditTest::newStartingKeyCase),
            new ProjectionCase("a line emptied under a new starting key",
                ProjectedEditTest::emptiedUnderNewStartingKeyCase),
            new ProjectionCase("a key change that makes the own key of the next line redundant",
                ProjectedEditTest::redundantFollowingKeyCase),
            new ProjectionCase("a line after the first, with a key of its own that ends the walk back",
                ProjectedEditTest::ownKeyOfEditedLineAfterTheFirstCase));
    }

    /**
     * The edited line is not the first, so the line before it is not projected, and the key that
     * line leaves off in decides whether the own key of the edited line restates it. It does not,
     * so the own key ends the walk back: an accidental in force at the end of the line before is
     * not in force at the start of the edited line, and the inserted note does not adopt it.
     */
    private static Fixture ownKeyOfEditedLineAfterTheFirstCase() {
        var song = SongFactory.buildSong(
            line -> {
                line.line().setKey(Key.ONE_FLAT);
                line.append(StaffElementFactory.note(F, Accidental.SHARP));
            },
            line -> {
                line.line().setKey(Key.NO_ACCIDENTALS);
                line.append(StaffElementFactory.note(OTHER));
            });
        var line = song.getLine(1);
        var inserted = List.<StaffElement>of(StaffElementFactory.note(F));

        return new Fixture(song, ProjectedEdit.inserting(line, 0, inserted), () -> line.insertRun(0, inserted));
    }

    private static Fixture replacementCase() {
        var song = compactSong(Key.NO_ACCIDENTALS, F + "f | " + OTHER + " " + F);
        var line = song.getLine(0);
        var keyChange = StaffElementFactory.keyChange(Key.ONE_SHARP);
        var noteBehindTheBarline = 2;

        return new Fixture(song,
            ProjectedEdit.replacing(line, ElementRange.single(noteBehindTheBarline), List.of(keyChange)),
            () -> line.setElement(noteBehindTheBarline, keyChange));
    }

    /**
     * The paste route: the projection walks the whole fragment as one edit, and the paste lands it
     * through {@link Line#insertRun}, one insertion at a time. The key the fragment brings in
     * moves notes after it on this line and on the line that inherits from it.
     */
    private static Fixture fragmentWithKeyChangeCase() {
        var song = compactSong(Key.NO_ACCIDENTALS, F + "f " + OTHER + " " + F, OTHER + " " + F);
        var line = song.getLine(0);
        var fragment = List.<StaffElement>of(
            StaffElementFactory.note(OTHER), StaffElementFactory.singleBarline(),
            StaffElementFactory.keyChange(Key.ONE_SHARP), StaffElementFactory.note(F, Accidental.NATURAL));

        return new Fixture(song,
            ProjectedEdit.inserting(line, 1, fragment),
            () -> line.insertRun(1, fragment));
    }

    /**
     * A paste at the start of the song whose dropped key change moves its key onto the line: the
     * projection starts the line in that key, and the paste lands it as the line's own key ahead
     * of the fragment. The fragment carries nothing that ends what is in force, so only the moved
     * key carries the walk past it, to every note on this line and the line that inherits.
     */
    private static Fixture newStartingKeyCase() {
        var song = compactSong(Key.NO_ACCIDENTALS, F + " " + OTHER + " " + F + "s", OTHER + " " + F);
        var line = song.getLine(0);
        var fragment = List.<StaffElement>of(StaffElementFactory.note(F), StaffElementFactory.note(OTHER));

        return new Fixture(song,
            ProjectedEdit.inserting(line, 0, fragment).movingLineKeyTo(Key.ONE_SHARP),
            () -> {
                line.setKey(Key.ONE_SHARP);
                line.insertRun(0, fragment);
            });
    }

    /**
     * An edit that empties its line and moves the key the line starts in: the scan view answers
     * the moved key for the edited line, and the line after it, which inherits, starts in that key
     * too, so its notes are walked in the new key though no element of the edited line is left to
     * carry the walk there.
     */
    private static Fixture emptiedUnderNewStartingKeyCase() {
        var song = compactSong(Key.NO_ACCIDENTALS, String.valueOf(F), OTHER + " " + F);
        var line = song.getLine(0);
        var emptied = ElementRange.single(0);

        return new Fixture(song,
            ProjectedEdit.replacing(line, emptied, List.of()).movingLineKeyTo(Key.ONE_SHARP),
            () -> {
                line.setKey(Key.ONE_SHARP);
                line.removeRange(emptied);
            });
    }

    /**
     * A key change in the fragment gives the next line the key that it holds as its own, so the edit
     * clears that key and what is in force on the edited line reaches the next line.
     */
    private static Fixture redundantFollowingKeyCase() {
        var song = songWithKeyedSecondLine(Key.ONE_SHARP, OTHER + " " + F + "n", OTHER + " " + F);
        var line = song.getLine(0);
        var fragment = List.<StaffElement>of(
            StaffElementFactory.singleBarline(), StaffElementFactory.keyChange(Key.ONE_SHARP));

        return new Fixture(song, ProjectedEdit.inserting(line, 1, fragment), () -> line.insertRun(1, fragment));
    }
}
