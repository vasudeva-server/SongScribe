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
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static songscribe.dom.SongFactory.loadCompactSong;
import static songscribe.dom.SongFactory.loadCompactSongWithEndings;

/** {@link SpanLoadPass}: which of the spans a file states a load adds, and which it drops and reports. */
class SpanLoadPassTest extends UnitTest {

    /**
     * {@link SpanLoadPass#run}: the one place a read hairpin becomes a {@link Hairpin}. A pending
     * hairpin that {@link Hairpin#spanning} accepts is added over the range it names, with the kind and
     * the two offsets the file stated; one it refuses is dropped and reported with its reason.
     */
    @Nested
    class Hairpins {

        private static final int PITCH = 3;

        /** The line under test: the second, behind a line of one note. */
        private static final int LINE = 1;
        private static final String LEADING_LINE = String.valueOf(PITCH);

        /** The three elements every single-hairpin case spans. */
        private static final ElementRange SPAN = new ElementRange(0, 2);

        /** The range of a second hairpin that shares more than one element with one over {@link #SPAN}. */
        private static final ElementRange OVERLAPPING_SPAN = new ElementRange(1, 3);

        private static final String FOUR_NOTES = PITCH + " " + PITCH + " " + PITCH + " " + PITCH;

        private static final UserOffset OFFSET = new UserOffset(new Ss(0.75), new Ss(1.5));

        /**
         * One pending hairpin over {@link #SPAN} that the pass adds.
         *
         * @param description the case, as the test's display name
         * @param kind        the kind the file states
         */
        private record AddedCase(String description, Hairpin.Kind kind) {}

        /**
         * One pending crescendo over {@link #SPAN} that the pass drops.
         *
         * @param description the case, as the test's display name
         * @param notation    the song's one line, in compact notation
         * @param refusal  the reason reported for the dropped hairpin
         */
        private record DroppedCase(String description, String notation, ChangeReason refusal) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("addedCases")
        void testAPendingHairpinIsAddedWithItsKindAndBothOffsets(AddedCase testCase) throws RefusedSongException {
            var loaded = load(PITCH + " " + PITCH + " " + PITCH, line -> List.of(pending(testCase.kind(), line, SPAN)));
            var line = EditRelay.open(loaded).getLine(LINE);

            assertThat(loaded.report().isEmpty()).isTrue();
            assertThat(line.spanRegistry().findSpans(Hairpin.class)).singleElement().satisfies(hairpin -> {
                assertThat(hairpin.getKind()).isEqualTo(testCase.kind());
                assertThat(hairpin.range()).isEqualTo(SPAN);
                assertThat(hairpin.getUserOffset()).isEqualTo(OFFSET);
            });
        }

        static Stream<AddedCase> addedCases() {
            return Stream.of(Hairpin.Kind.values())
                .map(kind -> new AddedCase("a " + kind + " over three notes is added as the file states it", kind));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("droppedCases")
        void testAPendingHairpinTheFactoryRefusesIsDroppedWithItsReason(DroppedCase testCase)
            throws RefusedSongException {
            var loaded = load(testCase.notation(), line -> List.of(pending(Hairpin.Kind.CRESCENDO, line, SPAN)));

            assertThat(EditRelay.open(loaded).getLine(LINE).spanRegistry().findSpans(Hairpin.class)).isEmpty();
            assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
                ChangeHeading.HAIRPINS_REMOVED,
                testCase.refusal(),
                ReportedChanges.onLine(LINE)));
        }

        static Stream<DroppedCase> droppedCases() {
            return Stream.of(
                new DroppedCase("a hairpin that ends on a rest is dropped",
                    PITCH + " " + PITCH + " R", ChangeReason.HairpinEndpoint.UNUSABLE)
            );
        }

        @ParameterizedTest(name = "{0} first")
        @MethodSource("oppositeKindOrders")
        void testOfTwoOverlappingPendingHairpinsOfOppositeKindsTheLaterIsDropped(Hairpin.Kind first)
            throws RefusedSongException {
            var second = first.opposite();

            var loaded = load(FOUR_NOTES,
                line -> List.of(pending(first, line, SPAN), pending(second, line, OVERLAPPING_SPAN)));

            assertThat(EditRelay.open(loaded)
                .getLine(LINE).spanRegistry().findSpans(Hairpin.class)).singleElement().satisfies(hairpin -> {
                assertThat(hairpin.getKind()).isEqualTo(first);
                assertThat(hairpin.range()).isEqualTo(SPAN);
            });
            assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
                ChangeHeading.HAIRPINS_REMOVED,
                ChangeReason.General.HAIRPIN_OPPOSITE_OVERLAP,
                ReportedChanges.onLine(LINE)));
        }

        static Stream<Hairpin.Kind> oppositeKindOrders() {
            return Stream.of(Hairpin.Kind.values());
        }

        /**
         * Loads a song whose {@link #LINE} is {@code notation}, behind a line of one note, with the
         * hairpins {@code hairpinsOn} names over that line as the only marks the reader found.
         */
        private static SongLoad.LoadedSong load(
            String notation, Function<Line, List<PendingHairpin>> hairpinsOn
        ) throws RefusedSongException {
            return loadCompactSong(
                song -> PendingMarksFactory.hairpins(hairpinsOn.apply(song.getLine(LINE))),
                Key.NO_ACCIDENTALS, LEADING_LINE, notation);
        }

        private static PendingHairpin pending(Hairpin.Kind kind, Line line, ElementRange range) {
            return new PendingHairpin(kind, MarkEnds.in(line, range), OFFSET);
        }
    }

    /**
     * A load keeps each ending of a file that is well formed against the endings before it, and
     * reports each one it drops, as {@link SpanLoadPass#runEndings} promises when a song holds more
     * than one.
     */
    @Nested
    class Endings {

        private static final Key STARTING_KEY = Key.NO_ACCIDENTALS;

        /**
         * Two notes, a closing repeat, two notes, a closing repeat and two notes. An ending from index 1
         * to 4 and one from index 4 to 7 share the note at index 4.
         */
        private static final String SHARED_ELEMENT = "3 3 :| 3 3 :| 3 3";

        private static final ElementRange SHARED_FIRST = new ElementRange(1, 4);

        private static final ElementRange SHARED_SECOND = new ElementRange(4, 7);

        /**
         * Two notes, a closing repeat, two notes, a barline, two notes, a closing repeat and two notes.
         * The barline anchors the second ending, whose closing repeat has no opening repeat before it
         * that the first ending's closing repeat has not already closed.
         */
        private static final String BACK_TO_BACK = "3 3 :| 3 3 | 3 3 :| 3 3";

        private static final ElementRange BACK_TO_BACK_FIRST = new ElementRange(1, 4);

        private static final ElementRange BACK_TO_BACK_SECOND = new ElementRange(5, 10);

        /** {@link #BACK_TO_BACK} with an opening repeat between the two endings. */
        private static final String TWO_SECTIONS = "3 3 :| 3 3 |: 3 | 3 3 :| 3 3";

        private static final ElementRange TWO_SECTIONS_FIRST = new ElementRange(1, 4);

        private static final ElementRange TWO_SECTIONS_SECOND = new ElementRange(7, 12);

        /**
         * One song of two endings, and what a load leaves of them.
         *
         * @param description the case, as the test's display name
         * @param notation    the song's one line, in compact notation
         * @param endings     the endings the file states
         * @param kept        those of {@code endings} that the load adds
         * @param refusals    the reason reported for each ending the load drops
         */
        private record EndingsCase(
            String description,
            String notation,
            List<ElementRange> endings,
            List<ElementRange> kept,
            List<ChangeReason> refusals
        ) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("endingsCases")
        void testALoadKeepsEachWellFormedEndingAndReportsEachOneItDrops(EndingsCase testCase)
            throws RefusedSongException {
            var loaded = loadCompactSongWithEndings(testCase.endings(), STARTING_KEY, testCase.notation());
            var line = EditRelay.open(loaded).getLine(0);

            assertThat(line.spanRegistry().findSpans(Ending.class)).extracting(Ending::getEndElement)
                .containsExactlyInAnyOrderElementsOf(
                    testCase.kept().stream().map(range -> line.getElement(range.end())).toList());
            assertThat(loaded.report().changes())
                .extracting(ReportedChange::heading, ReportedChange::reason)
                .containsExactlyElementsOf(testCase.refusals().stream()
                    .map(reason -> tuple(ChangeHeading.ENDINGS_REMOVED, reason))
                    .toList());
        }

        static Stream<EndingsCase> endingsCases() {
            return Stream.of(
                new EndingsCase("of two endings that share an element, the second is dropped and reported",
                    SHARED_ELEMENT, List.of(SHARED_FIRST, SHARED_SECOND), List.of(SHARED_FIRST),
                    List.of(ChangeReason.General.ENDING_OVERLAP)),
                new EndingsCase(
                    "of two back-to-back endings with no repeat opened between them, the second is dropped and reported",
                    BACK_TO_BACK, List.of(BACK_TO_BACK_FIRST, BACK_TO_BACK_SECOND), List.of(BACK_TO_BACK_FIRST),
                    List.of(ChangeReason.General.ENDING_NO_OPEN_SECTION)),
                new EndingsCase("two endings in two repeated sections both stay and nothing is reported",
                    TWO_SECTIONS, List.of(TWO_SECTIONS_FIRST, TWO_SECTIONS_SECOND),
                    List.of(TWO_SECTIONS_FIRST, TWO_SECTIONS_SECOND),
                    List.of()));
        }
    }
}
