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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;

/**
 * The song-start rule as {@link SongStartRule} keeps it when an edit's modification bracket
 * closes: an edit that leaves a barline first in the song removes the barline, moves the key
 * change behind it onto the line and reports the removal. {@link Line#adoptDroppedLeadingBars} is
 * the same removal for a run that is to land at the start of the song.
 */
class SongStartRuleTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int FIRST_NOTE_INDEX = 0;

    private static final String LEADING_BAR_AND_KEY_CHANGE = "| K:TWO_SHARPS 3 3";

    private static final List<ElementType> AFTER_THE_DELETION =
        List.of(ElementType.CROTCHET, ElementType.CROTCHET);

    private static final ReportedChange LEADING_BAR_KEY_REPORTED = new ReportedChange(
        ChangeHeading.LEADING_BARS_REMOVED,
        ChangeReason.General.LEADING_BAR_KEY,
        new LineRange(FIRST_LINE, FIRST_LINE));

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

        ReportRecorder.whileRecording(reports -> {
            song.withModification(() -> testCase.deletion().accept(song));

            var line = song.getLine(FIRST_LINE);

            assertThat(typesOf(line)).containsExactlyElementsOf(AFTER_THE_DELETION);
            assertThat(line.getKey()).isEqualTo(Key.TWO_SHARPS);
            assertThat(reports.reports()).singleElement().isEqualTo(List.of(LEADING_BAR_KEY_REPORTED));
        });
    }

    @Test
    void testTheKeyOfBarsDroppedFromARunBecomesTheKeyOfTheLineTheRunLandsOnAndIsReported() {
        var song = compactSong(Key.NO_ACCIDENTALS, "3 3");
        var dropped = compactSong(Key.NO_ACCIDENTALS, LEADING_BAR_AND_KEY_CHANGE).getLine(FIRST_LINE).leadingBars();

        assertThat(dropped).isNotNull();

        ReportRecorder.whileRecording(reports -> {
            song.withModification(() -> song.getLine(FIRST_LINE).adoptDroppedLeadingBars(dropped));

            assertThat(song.getLine(FIRST_LINE).getKey()).isEqualTo(Key.TWO_SHARPS);
            assertThat(reports.reports()).singleElement().isEqualTo(List.of(LEADING_BAR_KEY_REPORTED));
        });
    }

    private static List<ElementType> typesOf(Line line) {
        return line.getElements().stream().map(StaffElement::getType).toList();
    }
}
