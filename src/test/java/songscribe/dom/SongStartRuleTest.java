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
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.addCompactElements;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.lineOfNotation;
import static songscribe.dom.SongFactory.loadCompactSong;
import static songscribe.dom.SongFactory.loadCompactSongWithEnding;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;

/**
 * The song-start rule of {@link SongStartRule}, as a load and an edit keep it: a barline or repeat
 * never stands first in a song.
 */
class SongStartRuleTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    /**
     * The song-start rule as {@link SongStartRule} keeps it when an edit's modification bracket
     * closes: an edit that leaves a barline first in the song removes the barline, moves the key
     * change behind it onto the line and reports the removal. A paste at the start of the song does the
     * same for the barlines that {@link Fragment#preparePasteAt} drops from its fragment.
     */
    @Nested
    class Editing {

        private static final int FIRST_NOTE_INDEX = 0;

        private static final String LEADING_BAR_AND_KEY_CHANGE = "| K:TWO_SHARPS 3 3";

        private static final List<ElementType> AFTER_THE_DELETION =
            List.of(ElementType.CROTCHET, ElementType.CROTCHET);

        private static final ReportedChange LEADING_BAR_KEY_REPORTED = new ReportedChange(
            ChangeHeading.LEADING_BARS_REMOVED,
            ChangeReason.General.LEADING_BAR_KEY,
            ReportedChanges.onLine(FIRST_LINE));

        /**
         * @param notations the lines of a song that starts in {@link Key#NO_ACCIDENTALS}
         * @param deletion  the deletion, which exposes a barline at the start of the song
         */
        private record DeletionCase(String description, List<String> notations, Consumer<Song> deletion) {

            @Override
            public String toString() {
                return description;
            }
        }

        static Stream<DeletionCase> deletionCases() {
            return Stream.of(
                new DeletionCase("the first note before a barline deleted",
                    List.of("3 " + LEADING_BAR_AND_KEY_CHANGE),
                    song -> {
                        var line = song.getLine(FIRST_LINE);
                        line.deleteRange(line.effectiveRange(ElementRange.single(FIRST_NOTE_INDEX)));
                    }),
                new DeletionCase("the first line deleted, which passes the song start to a line that begins with a barline",
                    List.of("3 3", LEADING_BAR_AND_KEY_CHANGE),
                    song -> song.deleteLine(FIRST_LINE)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("deletionCases")
        void testADeletionThatLeavesABarlineFirstRemovesItAndMovesItsKeyOntoTheLine(DeletionCase testCase) {
            var song = compactSong(Key.NO_ACCIDENTALS, testCase.notations().toArray(String[]::new));

            ReportRecorder.whileRecording(song, reports -> {
                song.withModification(() -> testCase.deletion().accept(song));

                var line = song.getLine(FIRST_LINE);

                assertThat(SongReading.typesOf(line)).containsExactlyElementsOf(AFTER_THE_DELETION);
                assertThat(line.getKey()).isEqualTo(Key.TWO_SHARPS);
                assertThat(reports.reports()).singleElement().isEqualTo(List.of(LEADING_BAR_KEY_REPORTED));
            });
        }

        @Test
        void testTheKeyOfBarsDroppedFromARunBecomesTheKeyOfTheLineTheRunLandsOnAndIsReported() {
            var song = compactSong(Key.NO_ACCIDENTALS, "3 3");
            var line = song.getLine(FIRST_LINE);
            var original = List.copyOf(line.getElements());
            var source = lineOfNotation("6 " + LEADING_BAR_AND_KEY_CHANGE);
            var fragment = FragmentPasteFactory.captured(source, new ElementRange(1, 3));
            var paste = FragmentPasteFactory.readyPaste(fragment, line, FIRST_NOTE_INDEX);

            ReportRecorder.whileRecording(song, reports -> {
                song.withModification(paste::land);

                assertThat(SongReading.typesOf(line))
                    .containsExactly(ElementType.CROTCHET, ElementType.CROTCHET, ElementType.CROTCHET);
                assertThat(line.getElements().subList(1, line.elementCount())).containsExactlyElementsOf(original);
                assertThat(line.getKey()).isEqualTo(Key.TWO_SHARPS);
                assertThat(reports.reports()).singleElement().isEqualTo(List.of(LEADING_BAR_KEY_REPORTED));
            });
        }
    }

    /**
     * {@link SongStartRule#removeLeadingBars}, as {@link SongLoad#run} runs it: a barline or repeat that
     * stands first in a loaded song is removed and reported on the line it stood on, with the key change behind
     * it, and an ending on it moves to the first note; the song's terminal is never removed.
     */
    @Nested
    class Loading {

        private static final int SECOND_LINE = 1;

        /** The two notes and the final barline a case's last line keeps. */
        private static final List<ElementType> TWO_NOTES_AND_FINAL_BAR =
            List.of(ElementType.CROTCHET, ElementType.CROTCHET, ElementType.FINAL_DOUBLE_BARLINE);

        /** Loads a case's song. */
        @FunctionalInterface
        private interface SongSource {
            SongLoad.LoadedSong load() throws RefusedSongException;
        }

        /**
         * A song the pass loads, and what the pass must leave of it.
         *
         * @param description   the case, as the test's display name
         * @param song          loads the song, the way a parse leaves it
         * @param lineIndex     the line the first element of the song stands on
         * @param typesAfter    the types of that line's elements afterwards
         * @param ownKeyAfter   the line's own key afterwards, {@code null} when it inherits
         * @param keyAfter      the key the line's elements sound in afterwards
         * @param reported      the report entries, in order of removal
         */
        private record LoadCase(
            String description,
            SongSource song,
            int lineIndex,
            List<ElementType> typesAfter,
            @Nullable Key ownKeyAfter,
            Key keyAfter,
            List<ReportedChange> reported
        ) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("loadCases")
        void testEveryLeadingBarLineIsRemovedAndReportedOnItsLine(LoadCase testCase) throws RefusedSongException {
            var loaded = testCase.song().load();
            var line = EditRelay.open(loaded).getLine(testCase.lineIndex());

            assertThat(SongReading.typesOf(line)).containsExactlyElementsOf(testCase.typesAfter());
            assertThat(line.getRunningKey()).isEqualTo(testCase.keyAfter());
            assertThat(line.getKey()).isEqualTo(testCase.ownKeyAfter());
            assertThat(loaded.report().changes()).containsExactlyElementsOf(testCase.reported());
        }

        private static ReportedChange removed(ChangeReason reason, LineRange where) {
            return new ReportedChange(ChangeHeading.LEADING_BARS_REMOVED, reason, where);
        }

        static Stream<LoadCase> loadCases() {
            return Stream.of(
                new LoadCase("a song that starts with two barlines loses both, one entry for the line",
                    () -> loadCompactSong(Key.NO_ACCIDENTALS, "| | 3 3 F"),
                    FIRST_LINE, TWO_NOTES_AND_FINAL_BAR, Key.NO_ACCIDENTALS, Key.NO_ACCIDENTALS,
                    List.of(removed(ChangeReason.General.LEADING_BAR, ReportedChanges.onLine(FIRST_LINE)))),

                new LoadCase("two barlines with a key change behind the second: the key change's key moves onto the line",
                    () -> loadCompactSong(Key.NO_ACCIDENTALS, "| | K:TWO_SHARPS 3 3 F"),
                    FIRST_LINE, TWO_NOTES_AND_FINAL_BAR, Key.TWO_SHARPS, Key.TWO_SHARPS,
                    List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ReportedChanges.onLine(FIRST_LINE)))),

                new LoadCase("a first line of only barlines and a barline starting the second: one entry per line",
                    () -> loadCompactSong(Key.NO_ACCIDENTALS, "| |", "| 3 3 F"),
                    SECOND_LINE, TWO_NOTES_AND_FINAL_BAR, null, Key.NO_ACCIDENTALS,
                    List.of(removed(ChangeReason.General.LEADING_BAR, ReportedChanges.onLine(FIRST_LINE)), removed(ChangeReason.General.LEADING_BAR, ReportedChanges.onLine(SECOND_LINE)))),

                new LoadCase("a song that holds only its terminal keeps it and reports nothing",
                    () -> loadSong(line -> {
                        line.line().setKey(Key.NO_ACCIDENTALS);
                        line.append(finalDoubleBarline());
                    }),
                    FIRST_LINE, List.of(ElementType.FINAL_DOUBLE_BARLINE), Key.NO_ACCIDENTALS, Key.NO_ACCIDENTALS,
                    List.of()),

                new LoadCase("an empty first line and a barline starting the second: the entry is on the second",
                    () -> loadCompactSong(Key.NO_ACCIDENTALS, "", "| 3 3 F"),
                    SECOND_LINE, TWO_NOTES_AND_FINAL_BAR, null, Key.NO_ACCIDENTALS,
                    List.of(removed(ChangeReason.General.LEADING_BAR, ReportedChanges.onLine(SECOND_LINE)))),

                new LoadCase("a barline with a key change behind it takes the key change along and moves its key onto the line",
                    () -> loadCompactSong(Key.NO_ACCIDENTALS, "| K:TWO_SHARPS 3 3 F"),
                    FIRST_LINE, TWO_NOTES_AND_FINAL_BAR, Key.TWO_SHARPS, Key.TWO_SHARPS,
                    List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ReportedChanges.onLine(FIRST_LINE)))),

                new LoadCase("several barlines each with a key change: the line ends in the last key",
                    () -> loadCompactSong(Key.NO_ACCIDENTALS, "| K:TWO_SHARPS | K:FOUR_SHARPS 3 3 F"),
                    FIRST_LINE, TWO_NOTES_AND_FINAL_BAR, Key.FOUR_SHARPS, Key.FOUR_SHARPS,
                    List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ReportedChanges.onLine(FIRST_LINE)))),

                new LoadCase("barlines followed by the terminal leave the terminal alone",
                    () -> loadCompactSong(Key.NO_ACCIDENTALS, "| | F"),
                    FIRST_LINE, List.of(ElementType.FINAL_DOUBLE_BARLINE), Key.NO_ACCIDENTALS, Key.NO_ACCIDENTALS,
                    List.of(removed(ChangeReason.General.LEADING_BAR, ReportedChanges.onLine(FIRST_LINE)))),

                new LoadCase("a barline with a key change followed by the terminal leaves the terminal in the moved key",
                    () -> loadCompactSong(Key.NO_ACCIDENTALS, "| K:TWO_SHARPS F"),
                    FIRST_LINE, List.of(ElementType.FINAL_DOUBLE_BARLINE), Key.TWO_SHARPS, Key.TWO_SHARPS,
                    List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ReportedChanges.onLine(FIRST_LINE)))),

                new LoadCase("a later line with its own key keeps it when the first line's key moves",
                    () -> loadSong(
                        first -> {
                            first.line().setKey(Key.NO_ACCIDENTALS);
                            addCompactElements(first, "| K:TWO_SHARPS 3 3");
                        },
                        second -> {
                            second.line().setKey(Key.FOUR_SHARPS);
                            addCompactElements(second, "3 3 F");
                        }),
                    SECOND_LINE, TWO_NOTES_AND_FINAL_BAR, Key.FOUR_SHARPS, Key.FOUR_SHARPS,
                    List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ReportedChanges.onLine(FIRST_LINE))))
            );
        }

        static Stream<ElementType> startingBarTypes() {
            return StaffElementFactory.barTypesBeforeTheSongsEnd();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("startingBarTypes")
        void testABarOfAnyTypeButTheTerminalThatStartsASongIsRemovedAndReported(ElementType type)
            throws RefusedSongException {
            var loaded = loadSong(line -> {
                line.line().setKey(Key.NO_ACCIDENTALS);
                line.append(StaffElementFactory.bar(type));
                addCompactElements(line, "3 3");
            });

            assertThat(SongReading.typesOf(EditRelay.open(loaded).getLine(FIRST_LINE)))
                .containsExactlyElementsOf(TWO_NOTES_AND_FINAL_BAR);
            assertThat(loaded.report().changes())
                .containsExactly(removed(ChangeReason.General.LEADING_BAR, ReportedChanges.onLine(FIRST_LINE)));
        }

        /** @param leadingBars the bars that go; the ending starts on the last of them */
        @ParameterizedTest
        @ValueSource(strings = {"|", "|: |"})
        void testAnEndingOnARemovedLeadingBarlineMovesToTheFirstNoteUnreported(String leadingBars)
            throws RefusedSongException {
            var barCount = SongFactory.compactTokens(leadingBars).size();
            var lastNoteIndex = 4;
            var ending = new ElementRange(barCount - 1, barCount + lastNoteIndex);

            var loaded = loadCompactSongWithEnding(ending, Key.NO_ACCIDENTALS, leadingBars + " 3 3 :| 3 3");

            assertThat(EditRelay.open(loaded).getLine(FIRST_LINE).spanRegistry().findEndings())
                .extracting(Ending::range)
                .containsExactly(new ElementRange(0, lastNoteIndex));
            assertThat(loaded.report().changes()).extracting(ReportedChange::heading)
                .containsExactly(ChangeHeading.LEADING_BARS_REMOVED);
        }
    }
}
