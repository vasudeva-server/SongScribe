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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;
import songscribe.dom.SyllableText;
import songscribe.engraving.StaffHeaderMetrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.note;

/**
 * A line whose last note carries a syllable that opens a hyphen or a melisma into the next line is
 * solved at every staff width in a range: wherever the solve fits, the connector laid out after the
 * syllable is at least its minimum length, so it shows inside the staff that clips everything past
 * its end. A line's first note keeps the first-note gap before its ink, its accidental included,
 * and its syllable keeps its clearance from the header; removing the accidental or the syllable
 * never moves the note right. The "?" of a missing lyric keeps the usual gap from a syllable beside
 * it, and a note that a tie reaches has no "?" and gets no room for one.
 */
class HorizontalSpacingCalculatorTest extends UnitTest {

    private static final int LYRICS_FONT_SIZE = 12;

    private static final LyricFontMetrics LYRIC_FONT_METRICS =
        LyricFontMetrics.forFont(new Font(Font.SANS_SERIF, Font.PLAIN, LYRICS_FONT_SIZE));

    private static final LyricMeasurement LATIN = new LyricMeasurement(LYRIC_FONT_METRICS, Script.LATIN);

    /** Far wider than a notehead and the line rest after it, so its reach decides where the line ends. */
    private static final String LONG_SYLLABLE = "supercalifragilistic";

    private static final double LONG_SYLLABLE_WIDTH_SS =
        LYRIC_FONT_METRICS.lyricBoxWidthSs(Objects.requireNonNull(SyllableText.from(LONG_SYLLABLE)));

    /**
     * Narrower than a notehead, which the test checks, so it reaches less far left than the note's
     * ink. The first-note gap is far wider than the syllable's clearance from the header, so the
     * gap decides where the note goes.
     */
    private static final String SHORT_SYLLABLE = "i";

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
                LyricConnectorLayout.Kind.HYPHEN, LYRIC_FONT_METRICS.widths().hyphenWidthSs()),
            new OpenConnectorCase("a melisma", SyllableEnd.MELISMA,
                LyricConnectorLayout.Kind.DANGLING_EXTENDER, LyricWidths.MIN_MELISMA_LENGTH_SS)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("openConnectorCases")
    void testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable(OpenConnectorCase testCase) {
        Supplier<Song> build = () -> buildSong(
            line -> {
                var note = crotchet();
                ElementWrite.writeDetached(note,
                    new ElementWrite.PutLyric(LATIN.script(), new Lyric.Syllable(text(LONG_SYLLABLE), testCase.end())));
                line.append(note);
            },
            line -> line.append(crotchet()));
        var line = build.get().getLine(0);

        assertThat(line.getElement(line.elementCount() - 1).getLyricForScript(LATIN.script()))
            .as("the fixture reaches the case only if the line ends with the note that opens the connector")
            .isNotNull();

        var margins = lineWidths(NARROWEST_MARGIN_SS, WIDEST_MARGIN_SS, MARGIN_STEP_SS).toArray();
        var fittingCount = 0;

        for (var marginSs : margins) {
            var connectorLengthSs = connectorLengthIfFits(build, LATIN, testCase.kind(), marginSs);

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
     * A line's first note, after a header with or without a key signature.
     *
     * @param description      the case, which doubles as the parameterized display name
     * @param key              the line's key, which decides the header's shape
     * @param accidental       the accidental the note carries, or {@code null} for none
     * @param syllable         the note's syllable, or {@code null} for none
     * @param syllableDecides  whether the syllable's clearance, rather than the first-note gap,
     *                         decides where the note goes
     */
    private record FirstNoteCase(
        String description,
        Key key,
        @Nullable Accidental accidental,
        @Nullable String syllable,
        boolean syllableDecides
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<FirstNoteCase> firstNoteCases() {
        return Stream.of(Key.NO_ACCIDENTALS, Key.TWO_SHARPS).flatMap(key -> Stream.of(
            new FirstNoteCase("a bare note after " + key, key, null, null, false),
            new FirstNoteCase("an accidental after " + key, key, Accidental.DOUBLE_FLAT, null, false),
            new FirstNoteCase("a short syllable under a bare note after " + key, key, null, SHORT_SYLLABLE, false),
            new FirstNoteCase("a short syllable under an accidental after " + key,
                key, Accidental.DOUBLE_FLAT, SHORT_SYLLABLE, false),
            new FirstNoteCase("a long syllable under a bare note after " + key, key, null, LONG_SYLLABLE, true),
            new FirstNoteCase("a long syllable under an accidental after " + key,
                key, Accidental.DOUBLE_FLAT, LONG_SYLLABLE, true)
        ));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("firstNoteCases")
    void testTheFirstNoteKeepsTheGapToItsInkAndItsSyllableKeepsItsClearance(FirstNoteCase testCase) {
        var line = lineWithFirstNote(testCase.key(), testCase.accidental(), testCase.syllable());
        var columns = new ElementColumnBuilder(LATIN).buildColumns(line);
        var column = columns.getFirst();
        var anchorXSs = HorizontalSpacingCalculator.calculateAnchorXSs(column, line);
        var gapEndXSs = HorizontalSpacingCalculator.calculateFirstInkXSs(line);
        var inkLeftXSs = anchorXSs + column.getLeftExtentSs();

        column.setXSs(anchorXSs);

        assertThat(inkLeftXSs)
            .as("the note's ink, its accidental included, keeps the first-note gap")
            .isGreaterThanOrEqualTo(gapEndXSs - TOLERANCE_SS);

        if (testCase.syllable() != null) {
            var headerRightEdgeXSs = HorizontalSpacingCalculator.calculateHeaderRightEdgeSs(line);
            var syllableBox = firstSyllableBox(columns, line, headerRightEdgeXSs);
            var syllableLimitXSs = headerRightEdgeXSs + StaffHeaderMetrics.FIRST_SYLLABLE_CLEARANCE_SS;

            assertThat(syllableBox.xSs())
                .as("the syllable keeps its clearance from the header")
                .isGreaterThanOrEqualTo(syllableLimitXSs - TOLERANCE_SS);

            if (testCase.syllableDecides()) {
                assertThat(syllableBox.xSs())
                    .as("a note the syllable moves moves only as far as the syllable needs")
                    .isCloseTo(syllableLimitXSs, within(TOLERANCE_SS));
                return;
            }

            assertThat(syllableBox.widthSs())
                .as("the fixture reaches the case only if the syllable is narrower than the notehead")
                .isLessThan(column.getNoteheadWidthSs());
        }

        assertThat(inkLeftXSs)
            .as("a note the syllable does not move has exactly the first-note gap before its ink")
            .isCloseTo(gapEndXSs, within(TOLERANCE_SS));
    }

    static Stream<String> firstSyllables() {
        return Stream.of(SHORT_SYLLABLE, LONG_SYLLABLE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("firstSyllables")
    void testRemovingTheAccidentalOrTheSyllableNeverMovesTheFirstNoteRight(String syllable) {
        var key = Key.TWO_SHARPS;
        var bothXSs = anchorXSs(lineWithFirstNote(key, Accidental.DOUBLE_FLAT, syllable));
        var withoutAccidentalXSs = anchorXSs(lineWithFirstNote(key, null, syllable));
        var withoutSyllableXSs = anchorXSs(lineWithFirstNote(key, Accidental.DOUBLE_FLAT, null));

        assertThat(withoutAccidentalXSs)
            .as("the note without its accidental")
            .isLessThanOrEqualTo(bothXSs + TOLERANCE_SS);
        assertThat(withoutSyllableXSs)
            .as("the note without its syllable")
            .isLessThanOrEqualTo(bothXSs + TOLERANCE_SS);
    }

    private static Line lineWithFirstNote(Key key, @Nullable Accidental accidental, @Nullable String syllable) {
        var song = buildSong(line -> {
            line.line().setKey(key);
            var first = note(STAFF_POSITION, accidental);

            if (syllable != null) {
                ElementWrite.writeDetached(first,
                    new ElementWrite.PutLyric(Script.LATIN, new Lyric.Syllable(text(syllable), SyllableEnd.WORD_END)));
            }

            line.append(first);
        });

        return song.getLine(0);
    }

    private static ElementColumn firstColumn(Line line) {
        return new ElementColumnBuilder(LATIN).buildColumns(line).getFirst();
    }

    /**
     * A line that starts with two notes, one with a wide syllable and one with a missing lyric.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param notes       makes the two notes
     */
    private record MissingLyricCase(String description, Supplier<List<NoteElement>> notes) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MissingLyricCase> missingLyricCases() {
        return Stream.of(
            new MissingLyricCase("a \"?\" before a syllable",
                () -> List.of(crotchet(), syllable(LONG_SYLLABLE, SyllableEnd.WORD_END))),
            new MissingLyricCase("a syllable before a \"?\"",
                () -> List.of(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END), crotchet())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("missingLyricCases")
    void testAMissingLyricMarkAndASyllableKeepTheUsualGap(MissingLyricCase testCase) {
        // The rests give a compressed line gaps that close up.
        Supplier<Song> build = () -> buildSong(
            line -> {
                testCase.notes().get().forEach(line::append);
                line.append(crotchetRest());
                line.append(crotchetRest());
            },
            line -> line.append(crotchet()));
        var lineLengthsSs = new ArrayList<Double>();

        for (var widthSs : lineWidths(NARROWEST_MARGIN_SS, WIDEST_MARGIN_SS, MARGIN_STEP_SS).toArray()) {
            var line = atLineWidth(widthSs, build).getLine(0);
            var columns = placedColumnsIfFits(line);

            if (columns == null) {
                continue;
            }

            var first = columns.getFirst();
            var second = columns.get(1);

            assertThat(LONG_SYLLABLE_WIDTH_SS / 2)
                .as("the fixture reaches the case only if the notes alone do not keep the two apart")
                .isGreaterThan(line.getSong().getLineRest().valueSs() + first.getRightExtentSs());

            var result = LyricLayoutBuilder.build(
                columns,
                LYRIC_FONT_METRICS.widths(),
                new LyricLayoutBuilder.LineEdges(LyricLayoutBuilder.EnteringMark.NONE, 0, widthSs));
            var firstBox = textBox(result, first);
            var secondBox = textBox(result, second);

            assertThat(secondBox.xSs() - (firstBox.xSs() + firstBox.widthSs()))
                .as("the gap at a staff width of %s", widthSs)
                .isGreaterThanOrEqualTo(first.getMinGapToNextSyllableSs() - TOLERANCE_SS);

            lineLengthsSs.add(columns.getLast().getXSs());
        }

        assertThat(lineLengthsSs.getFirst())
            .as("the range holds a line compressed to its limit and one that is not compressed")
            .isLessThan(lineLengthsSs.getLast());
    }

    @Test
    void testANoteThatATieReachesAsksForNoRoomBeforeASyllable() {
        var tiedGapSs = gapBeforeTheSyllable(TieToSecondNote.TIED);
        var untiedGapSs = gapBeforeTheSyllable(TieToSecondNote.UNTIED);

        assertThat(tiedGapSs).isLessThan(untiedGapSs);
    }

    private enum TieToSecondNote {
        TIED,
        UNTIED
    }

    /**
     * The distance from the second of two notes with no lyric to a note after it that has a wide
     * syllable.
     */
    private static double gapBeforeTheSyllable(TieToSecondNote tie) {
        var line = atLineWidth(WIDEST_MARGIN_SS, () -> buildSong(draft -> {
            var anchor = crotchet();
            draft.append(anchor);
            draft.append(crotchet());
            draft.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));

            if (tie == TieToSecondNote.TIED) {
                draft.line().addTie(anchor);
            }
        })).getLine(0);
        var columns = Objects.requireNonNull(placedColumnsIfFits(line));

        return columns.get(2).getXSs() - columns.get(1).getXSs();
    }

    /**
     * @return the columns of {@code line} where the solve puts them, or {@code null} when the line
     *     does not fit
     */
    private static @Nullable List<ElementColumn> placedColumnsIfFits(Line line) {
        var columns = new ElementColumnBuilder(LATIN).buildColumns(line);
        var solution = HorizontalSpacingCalculator.solveLine(columns, line);
        var gapLengthsSs = solution.result().gapLengthsSs();

        if (gapLengthsSs == null) {
            return null;
        }

        columns.getFirst().setXSs(solution.firstXSs());

        for (var i = 1; i < columns.size(); i++) {
            columns.get(i).setXSs(columns.get(i - 1).getXSs() + gapLengthsSs[i - 1]);
        }

        return columns;
    }

    /** The box of the syllable, or of the "?" of a missing one, under {@code column}. */
    private static LyricBoxLayout textBox(LyricLayoutBuilder.Result result, ElementColumn column) {
        var element = column.getElement();

        return column.isLyricMissing()
            ? Objects.requireNonNull(result.placeholders().get(element))
            : Objects.requireNonNull(result.boxes().get(element)).getFirst();
    }

    /** The syllable box of the line's first note, laid out after the first column is placed. */
    private static LyricBoxLayout firstSyllableBox(List<ElementColumn> columns, Line line, double headerRightEdgeXSs) {
        var edges = new LyricLayoutBuilder.LineEdges(
            LyricLayoutBuilder.EnteringMark.NONE, headerRightEdgeXSs, WIDEST_MARGIN_SS);
        var result = LyricLayoutBuilder.build(columns, LYRIC_FONT_METRICS.widths(), edges);

        var boxes = result.boxes().get(line.getElement(0));

        if (boxes == null) {
            throw new IllegalStateException("the line's first note has no syllable box");
        }

        return boxes.getFirst();
    }

    private static double anchorXSs(Line line) {
        return HorizontalSpacingCalculator.calculateAnchorXSs(firstColumn(line), line);
    }

    /**
     * @param build builds the song, whose first line is the one measured, at the line width in force
     * @return the length of the {@code kind} connector into the next line when the first line of the
     *         song built at a line width of {@code marginSs} fits, and empty when it does not
     */
    private static OptionalDouble connectorLengthIfFits(
        Supplier<Song> build, LyricMeasurement lyricMeasurement, LyricConnectorLayout.Kind kind, double marginSs) {

        var line = atLineWidth(marginSs, build).getLine(0);

        var columns = new ElementColumnBuilder(lyricMeasurement).buildColumns(line);
        var solution = HorizontalSpacingCalculator.solveLine(columns, line);

        if (solution.isInfeasible()) {
            return OptionalDouble.empty();
        }

        columns.getFirst().setXSs(solution.firstXSs());

        var edges = new LyricLayoutBuilder.LineEdges(
            LyricLayoutBuilder.EnteringMark.NONE,
            HorizontalSpacingCalculator.calculateHeaderRightEdgeSs(line),
            marginSs);
        var result = LyricLayoutBuilder.build(columns, lyricMeasurement.metrics().widths(), edges);
        var connector = result.connectors().stream()
            .filter(candidate -> candidate.kind() == kind)
            .findFirst()
            .orElseThrow();

        return OptionalDouble.of(connector.endXSs() - connector.startXSs());
    }
}
