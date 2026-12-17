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
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.addCompactElements;
import static songscribe.dom.SongFactory.loadCompactSong;
import static songscribe.dom.SongFactory.loadCompactSongWithEnding;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;

/**
 * {@link SongStartRule#removeLeadingBars}, as {@link SongLoad#run} runs it: a barline or repeat that
 * stands first in a loaded song is removed and reported on the line it stood on, with the key change behind
 * it, before any span that its removal takes; the song's terminal is never removed.
 */
class LeadingBarLoadTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    private static final LineRange ON_FIRST_LINE = new LineRange(FIRST_LINE, FIRST_LINE);
    private static final LineRange ON_SECOND_LINE = new LineRange(SECOND_LINE, SECOND_LINE);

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
        var line = loaded.song().getLine(testCase.lineIndex());

        assertThat(line.getElements().stream().map(StaffElement::getType)).containsExactlyElementsOf(testCase.typesAfter());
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
                List.of(removed(ChangeReason.General.LEADING_BAR, ON_FIRST_LINE))),

            new LoadCase("two barlines with a key change behind the second: the key change's key moves onto the line",
                () -> loadCompactSong(Key.NO_ACCIDENTALS, "| | K:TWO_SHARPS 3 3 F"),
                FIRST_LINE, TWO_NOTES_AND_FINAL_BAR, Key.TWO_SHARPS, Key.TWO_SHARPS,
                List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ON_FIRST_LINE))),

            new LoadCase("a first line of only barlines and a barline starting the second: one entry per line",
                () -> loadCompactSong(Key.NO_ACCIDENTALS, "| |", "| 3 3 F"),
                SECOND_LINE, TWO_NOTES_AND_FINAL_BAR, null, Key.NO_ACCIDENTALS,
                List.of(removed(ChangeReason.General.LEADING_BAR, ON_FIRST_LINE), removed(ChangeReason.General.LEADING_BAR, ON_SECOND_LINE))),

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
                List.of(removed(ChangeReason.General.LEADING_BAR, ON_SECOND_LINE))),

            new LoadCase("a barline with a key change behind it takes the key change along and moves its key onto the line",
                () -> loadCompactSong(Key.NO_ACCIDENTALS, "| K:TWO_SHARPS 3 3 F"),
                FIRST_LINE, TWO_NOTES_AND_FINAL_BAR, Key.TWO_SHARPS, Key.TWO_SHARPS,
                List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ON_FIRST_LINE))),

            new LoadCase("several barlines each with a key change: the line ends in the last key",
                () -> loadCompactSong(Key.NO_ACCIDENTALS, "| K:TWO_SHARPS | K:FOUR_SHARPS 3 3 F"),
                FIRST_LINE, TWO_NOTES_AND_FINAL_BAR, Key.FOUR_SHARPS, Key.FOUR_SHARPS,
                List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ON_FIRST_LINE))),

            new LoadCase("barlines followed by the terminal leave the terminal alone",
                () -> loadCompactSong(Key.NO_ACCIDENTALS, "| | F"),
                FIRST_LINE, List.of(ElementType.FINAL_DOUBLE_BARLINE), Key.NO_ACCIDENTALS, Key.NO_ACCIDENTALS,
                List.of(removed(ChangeReason.General.LEADING_BAR, ON_FIRST_LINE))),

            new LoadCase("a barline with a key change followed by the terminal leaves the terminal in the moved key",
                () -> loadCompactSong(Key.NO_ACCIDENTALS, "| K:TWO_SHARPS F"),
                FIRST_LINE, List.of(ElementType.FINAL_DOUBLE_BARLINE), Key.TWO_SHARPS, Key.TWO_SHARPS,
                List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ON_FIRST_LINE))),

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
                List.of(removed(ChangeReason.General.LEADING_BAR_KEY, ON_FIRST_LINE)))
        );
    }

    static Stream<ElementType> startingBarTypes() {
        return StaffElementFactory.barTypes().filter(type -> type != ElementType.FINAL_DOUBLE_BARLINE);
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

        assertThat(loaded.song().getLine(FIRST_LINE).getElements().stream().map(StaffElement::getType))
            .containsExactlyElementsOf(TWO_NOTES_AND_FINAL_BAR);
        assertThat(loaded.report().changes())
            .containsExactly(removed(ChangeReason.General.LEADING_BAR, ON_FIRST_LINE));
    }

    /** A leading barline, two notes, a right repeat and two notes. */
    private static final String ENDING_ON_LEADING_BAR = "| 3 3 :| 3 3";

    /** From the leading barline of {@link #ENDING_ON_LEADING_BAR} to its last note. */
    private static final ElementRange ENDING = new ElementRange(0, 5);

    @Test
    void testTheEntryForARemovedLeadingBarLinePrecedesTheEntryForTheEndingItsRemovalTakes()
        throws RefusedSongException {
        var loaded = loadCompactSongWithEnding(ENDING, Key.NO_ACCIDENTALS, ENDING_ON_LEADING_BAR);

        assertThat(loaded.report().changes()).extracting(ReportedChange::heading)
            .containsExactly(ChangeHeading.LEADING_BARS_REMOVED, ChangeHeading.ENDINGS_REMOVED);
    }
}
