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

package songscribe.layout;

import java.awt.Font;
import java.util.OptionalDouble;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.note;

/**
 * A line whose last note carries a syllable that opens a hyphen or a melisma into the next line is
 * solved at every staff width in a range: wherever the solve fits, the connector laid out after the
 * syllable is at least its minimum length, so it shows inside the staff that clips everything past
 * its end. A line's first syllable moves its note right only as far as it reaches left of the
 * note's own column.
 */
class HorizontalSpacingCalculatorTest extends UnitTest {

    private static final int LYRICS_FONT_SIZE = 12;

    private static final LyricRenderMetrics LYRIC_RENDER_METRICS =
        LyricRenderMetrics.forFont(new Font(Font.SANS_SERIF, Font.PLAIN, LYRICS_FONT_SIZE));

    /** Far wider than a notehead and the line rest after it, so its reach decides where the line ends. */
    private static final String LONG_SYLLABLE = "supercalifragilistic";

    /** Narrower than a double flat and a notehead, so the accidental reaches further left. */
    private static final String SHORT_SYLLABLE = "na";

    private static final int STAFF_POSITION = 3;

    private static final double NARROWEST_MARGIN_SS = 1.0;
    private static final double WIDEST_MARGIN_SS = 60.0;
    private static final double MARGIN_STEP_SS = 0.05;

    private static final double TOLERANCE_SS = 0.0001;

    /**
     * A connector that the line's last syllable opens into the next line.
     *
     * @param description     the case, which doubles as the parameterized display name
     * @param end             how the last syllable relates to the next
     * @param kind            the connector the syllable opens
     * @param minimumLengthSs the shortest the connector may be
     */
    private record OpenConnectorCase(
        String description,
        SyllableEnd end,
        LyricConnectorLayout.Kind kind,
        double minimumLengthSs
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<OpenConnectorCase> openConnectorCases() {
        return Stream.of(
            new OpenConnectorCase("a hyphen", SyllableEnd.CONTINUES,
                LyricConnectorLayout.Kind.HYPHEN, LYRIC_RENDER_METRICS.hyphenWidthSs()),
            new OpenConnectorCase("a melisma", SyllableEnd.MELISMA,
                LyricConnectorLayout.Kind.DANGLING_EXTENDER, LyricLayoutBuilder.MIN_MELISMA_LENGTH_SS)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("openConnectorCases")
    void testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable(OpenConnectorCase testCase) {
        var script = Song.Script.LATIN;
        var song = buildSong(
            line -> {
                var note = crotchet();
                note.putLyric(new Lyric.Syllable(script, text(LONG_SYLLABLE), testCase.end()));
                line.addElement(note);
            },
            line -> line.addElement(crotchet()));
        var line = song.getLine(0);

        assertThat(line.getElement(line.elementCount() - 1).getLyricForScript(script))
            .as("the fixture reaches the case only if the line ends with the note that opens the connector")
            .isNotNull();

        var margins = DoubleStream
            .iterate(NARROWEST_MARGIN_SS, marginSs -> marginSs <= WIDEST_MARGIN_SS, marginSs -> marginSs + MARGIN_STEP_SS)
            .toArray();
        var fittingCount = 0;

        for (var marginSs : margins) {
            var connectorLengthSs = connectorLengthIfFits(line, script, testCase.kind(), marginSs);

            if (connectorLengthSs.isEmpty()) {
                continue;
            }

            fittingCount++;

            assertThat(connectorLengthSs.getAsDouble())
                .as("the connector into the next line at a staff width of %s", marginSs)
                .isGreaterThanOrEqualTo(testCase.minimumLengthSs() - TOLERANCE_SS);
        }

        assertThat(fittingCount)
            .as("the range holds widths that fit and widths that do not")
            .isPositive()
            .isLessThan(margins.length);
    }

    /**
     * A line's first note carrying a syllable.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param accidental  the accidental the note carries, or {@code null} for none
     * @param syllable    the note's syllable
     * @param moves       whether the syllable reaches left of the column, so the note moves right
     */
    private record FirstSyllableCase(
        String description,
        @Nullable Accidental accidental,
        String syllable,
        boolean moves
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<FirstSyllableCase> firstSyllableCases() {
        return Stream.of(
            new FirstSyllableCase("a short syllable under an accidental", Accidental.DOUBLE_FLAT, SHORT_SYLLABLE, false),
            new FirstSyllableCase("a long syllable under an accidental", Accidental.DOUBLE_FLAT, LONG_SYLLABLE, true),
            new FirstSyllableCase("a long syllable under a bare note", null, LONG_SYLLABLE, true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("firstSyllableCases")
    void testAFirstSyllableMovesItsNoteOnlyAsFarAsItReachesLeftOfTheColumn(FirstSyllableCase testCase) {
        var script = Song.Script.LATIN;
        var song = buildSong(line -> {
            var first = note(STAFF_POSITION, testCase.accidental());
            first.putLyric(new Lyric.Syllable(script, text(testCase.syllable()), SyllableEnd.WORD_END));
            line.addElement(first);
        });
        var line = song.getLine(0);
        var column = new ElementColumnBuilder(LYRIC_RENDER_METRICS).buildColumns(line).getFirst();

        var firstElementXSs = HorizontalSpacingCalculator.calculateFirstElementXSs(line);
        var anchorXSs = HorizontalSpacingCalculator.calculateAnchorXSs(column, line);
        // The syllable is centered under the notehead.
        var syllableLeftXSs = anchorXSs + column.getNoteheadWidthSs() / 2 - column.getSyllableWidthSs() / 2;
        var columnLeftXSs = firstElementXSs + column.getLeftExtentSs();

        assertThat(anchorXSs > firstElementXSs + TOLERANCE_SS)
            .as("the fixture reaches the case only if the note moves exactly when the case says")
            .isEqualTo(testCase.moves());
        assertThat(syllableLeftXSs)
            .as("the syllable reaches no further left than the column does unmoved")
            .isGreaterThanOrEqualTo(columnLeftXSs - TOLERANCE_SS);

        if (testCase.moves()) {
            assertThat(syllableLeftXSs)
                .as("a moved note moves only as far as the syllable needs")
                .isCloseTo(columnLeftXSs, within(TOLERANCE_SS));
        }
    }

    /**
     * @return the length of the {@code kind} connector into the next line when the line fits
     *         {@code marginSs}, and empty when it does not
     */
    private static OptionalDouble connectorLengthIfFits(
        Line line, Song.Script script, LyricConnectorLayout.Kind kind, double marginSs) {

        var columns = new ElementColumnBuilder(LYRIC_RENDER_METRICS).buildColumns(line);
        var solution = HorizontalSpacingCalculator.solveLine(columns, line, marginSs);

        if (solution.isInfeasible()) {
            return OptionalDouble.empty();
        }

        columns.getFirst().setXSs(solution.firstXSs());

        var edges = new LyricLayoutBuilder.LineEdges(
            LyricLayoutBuilder.EnteringMark.NONE,
            HorizontalSpacingCalculator.calculateHeaderRightEdgeSs(line),
            marginSs);
        var result = LyricLayoutBuilder.build(columns, script, LYRIC_RENDER_METRICS.layoutWidths(), edges);
        var connector = result.connectors().stream()
            .filter(candidate -> candidate.kind() == kind)
            .findFirst()
            .orElseThrow();

        return OptionalDouble.of(connector.endXSs() - connector.startXSs());
    }
}
