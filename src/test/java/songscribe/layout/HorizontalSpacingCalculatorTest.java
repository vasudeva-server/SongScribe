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

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.LineStartNotation;
import songscribe.dom.Lyric;
import songscribe.dom.LyricNotes.UnsungFollower;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.HairpinMetrics;
import songscribe.engraving.LyricMetrics;
import songscribe.layout.LineLayouts.FittedLine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.connectorOpeningEnds;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.restOf;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.SANS_SERIF_MEASUREMENT;
import static songscribe.layout.LineLayouts.SHORT_SYLLABLE;
import static songscribe.layout.LineLayouts.SYLLABLE_WIDER_THAN_A_PAIR;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.fillers;
import static songscribe.layout.LineLayouts.fittedLines;
import static songscribe.layout.LineLayouts.withFillersBehind;
import static songscribe.layout.LineLayouts.withFillersInFront;

/**
 * A line whose last syllable opens a hyphen or a melisma into the next line is solved at every staff
 * width in a range, also when a rest or, for a melisma, a note with no syllable follows the
 * syllable: wherever the solve fits, the connector laid out after the syllable is at least its
 * minimum length, so it shows inside the staff that clips everything past its end. The last syllable of a
 * line that fits ends inside that staff. A grace note with no glissando and the note after it each keep
 * room for their own syllable. A melisma that a paired grace note's host ends is at least its minimum
 * length before the next syllable. The "?" of a missing lyric keeps the usual gap from a syllable beside
 * it, and a note that a tie reaches has no "?" and gets no room for one. Lyric text keeps the word gap from
 * the note column of a rest beside it, and a rest widens no gap in a line with no lyrics. A hairpin has
 * room for its minimum length while the line has it, widens no gap that already holds that length, gets
 * shorter only when every other gap is at its narrowest, and never makes a line too long.
 */
class HorizontalSpacingCalculatorTest extends UnitTest {

    private static final LyricFontMetrics LYRIC_FONT_METRICS = SANS_SERIF_MEASUREMENT.metrics();

    private static final double LONG_SYLLABLE_WIDTH_SS = LYRIC_FONT_METRICS.syllableWidthSs(text(LONG_SYLLABLE));

    /** High enough over the default grace note that the stems of the two stand side by side. */
    private static final int STEM_DOWN_STAFF_POSITION = -3;

    private static final double SYLLABLE_WIDTH_MARGIN_SS = 0.3;
    private static final double SYLLABLE_WIDTH_STEP_SS = 0.1;

    /**
     * A connector that the last syllable of a line with no cautionary opens into the next line.
     *
     * @param description     the case, which doubles as the parameterized display name
     * @param elements        makes the elements that the line holds
     * @param kind            the connector the syllable opens
     * @param minimumLengthSs the shortest the connector may be
     */
    private record OpenConnectorCase(
        String description,
        Supplier<List<StaffElement>> elements,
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
            connectorOpeningEnds().map(HorizontalSpacingCalculatorTest::lastSyllableCase),
            connectorOpeningEnds().flatMap(HorizontalSpacingCalculatorTest::followedSyllableCases),
            Stream.of(new OpenConnectorCase("a melisma that a paired grace note opens and its host carries on",
                () -> List.of(
                    pairedGrace(new Lyric.Syllable(text(LONG_SYLLABLE), SyllableEnd.MELISMA)),
                    carrier(Lyric.Carrier.Kind.MELISMA)),
                LyricConnectorLayout.Kind.EXTENDER, LyricMetrics.MIN_MELISMA_LENGTH_SS)),
            connectorOpeningEnds().map(HorizontalSpacingCalculatorTest::narrowSyllableOnAPairCase)
        ).flatMap(Function.identity());
    }

    /** The syllable ends left of the host, whose notehead ends the line. */
    private static OpenConnectorCase narrowSyllableOnAPairCase(SyllableEnd end) {
        Supplier<StaffElement> host = end.continuesWord()
            ? () -> crotchet()
            : () -> carrier(Lyric.Carrier.Kind.MELISMA);

        return connectorCase(
            "a narrow syllable on a paired grace note that ends in " + end,
            () -> List.of(pairedGrace(new Lyric.Syllable(text(SHORT_SYLLABLE), end)), host.get()),
            end);
    }

    /** The case of a line whose one syllable ends in {@code end}, which must open a connector. */
    private static OpenConnectorCase lastSyllableCase(SyllableEnd end) {
        return connectorCase(
            "a syllable that ends in " + end,
            () -> List.of(syllable(LONG_SYLLABLE, end)),
            end);
    }

    private static Stream<OpenConnectorCase> followedSyllableCases(SyllableEnd end) {
        return UnsungFollower.after(end).map(follower -> connectorCase(
            "a syllable that ends in " + end + ", followed by " + follower,
            () -> List.of(syllable(LONG_SYLLABLE, end), follower.newElement()),
            end));
    }

    private static OpenConnectorCase connectorCase(
        String description, Supplier<List<StaffElement>> elements, SyllableEnd end) {

        var kind = end.continuesWord()
            ? LyricConnectorLayout.Kind.HYPHEN
            : LyricConnectorLayout.Kind.EXTENDER;

        return new OpenConnectorCase(description, elements, kind,
            LineLayouts.minimumConnectorLengthSs(end, LYRIC_FONT_METRICS.widths()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("openConnectorCases")
    void testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable(OpenConnectorCase testCase) {
        var fittedLines = fittedLines(
            fillerCount -> buildSong(
                line -> withFillersInFront(testCase.elements().get(), fillerCount).forEach(line::append),
                line -> line.append(crotchet())),
            SANS_SERIF_MEASUREMENT);

        var expectedMark = testCase.kind() == LyricConnectorLayout.Kind.HYPHEN
            ? LyricLayoutBuilder.EnteringMark.HYPHEN
            : LyricLayoutBuilder.EnteringMark.EXTENDER;

        for (var fitted : fittedLines) {
            assertThat(fitted.layout().getLyricMarkIntoNextLine())
                .as("the connector runs into the next line at a line width of %s", fitted.lineWidthSs())
                .isEqualTo(expectedMark);
            var connector = fitted.layout().getLyricConnectors().stream()
                .filter(candidate -> candidate.kind() == testCase.kind())
                .findFirst()
                .orElseThrow();

            assertThat(connector.extent().widthSs())
                .as("the connector into the next line at a line width of %s", fitted.lineWidthSs())
                .isGreaterThanOrEqualTo(testCase.minimumLengthSs() - TOLERANCE_SS);
        }
    }

    /**
     * @param description         the case, which doubles as the parameterized display name
     * @param elements            makes the elements that the line ends in
     * @param lastSyllableFromEnd how many elements from the end of the line the one that holds the line's
     *                            last syllable stands, 1 for the last element
     */
    private record LastSyllableCase(
        String description, Supplier<List<NoteElement>> elements, int lastSyllableFromEnd) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LastSyllableCase> lastSyllableCases() {
        return Stream.of(
            new LastSyllableCase("an ordinary note",
                () -> List.of(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)), 1),
            new LastSyllableCase("a grace note with no glissando and a note",
                () -> List.of(unpairedGrace(SHORT_SYLLABLE), syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)), 1),
            new LastSyllableCase("a paired grace note and its host",
                () -> List.of(
                    pairedGrace(new Lyric.Syllable(text(LONG_SYLLABLE), SyllableEnd.WORD_END)), crotchet()), 2));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lastSyllableCases")
    void testTheLastSyllableOfALineThatFitsEndsInsideTheStaff(LastSyllableCase testCase) {
        var fittedLines = fittedLines(
            fillerCount -> buildSong(
                line -> withFillersInFront(testCase.elements().get(), fillerCount).forEach(line::append),
                line -> line.append(crotchet())),
            SANS_SERIF_MEASUREMENT);

        for (var fitted : fittedLines) {
            var columns = fitted.columns();
            var box = textBox(fitted.layout(), columns.get(columns.size() - testCase.lastSyllableFromEnd()));

            assertThat(box.xSs() + box.widthSs())
                .as("the end of the syllable at a line width of %s", fitted.lineWidthSs())
                .isLessThanOrEqualTo(fitted.lineWidthSs() + TOLERANCE_SS);
        }
    }

    /**
     * The syllable is set in lyrics fonts of many sizes, so that its width goes in fine steps from
     * narrower than the pair at its closest to wider than the pair at its widest.
     */
    @Test
    void testTheMelismaOfAPairIsNeverShorterThanItsMinimumBeforeTheNextSyllable() {
        IntFunction<Song> build = fillerCount -> buildSong(
            line -> {
                line.append(pairedGrace(
                    new Lyric.Syllable(text(SYLLABLE_WIDER_THAN_A_PAIR), SyllableEnd.MELISMA)));
                line.append(withLyric(
                    note(STEM_DOWN_STAFF_POSITION), Script.LATIN, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END)));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                fillers(fillerCount).forEach(line::append);
            },
            line -> line.append(crotchet()));
        var pairWidths = PairWidths.of(fittedLines(build, SANS_SERIF_MEASUREMENT));
        var narrowestSyllableSs = pairWidths.closestSs() - SYLLABLE_WIDTH_MARGIN_SS;
        var widestSyllableSs = pairWidths.farthestSs() + SYLLABLE_WIDTH_MARGIN_SS;
        var widthsBetween = 0;
        var extenderCount = 0;
        var overfullExtenderCount = 0;

        for (var targetSs = narrowestSyllableSs; targetSs <= widestSyllableSs; targetSs += SYLLABLE_WIDTH_STEP_SS) {
            var metrics = metricsForSyllableWidth(SYLLABLE_WIDER_THAN_A_PAIR, targetSs);
            var syllableWidthSs = metrics.syllableWidthSs(text(SYLLABLE_WIDER_THAN_A_PAIR));
            var lyricMeasurement = new LyricMeasurement(metrics, Script.LATIN);
            var fittedLines = fittedLines(build, lyricMeasurement);
            var widths = PairWidths.of(fittedLines);

            if (syllableWidthSs > widths.closestSs() && syllableWidthSs < widths.farthestSs()) {
                widthsBetween++;
            }

            for (var fitted : fittedLines) {
                assertThat(fitted.columns().get(1).stemDirection())
                    .as("the fixture reaches the case only if the host's stem points down")
                    .isEqualTo(Direction.DOWN);

                extenderCount += assertEveryMelismaIsLongEnough(fitted.layout(),
                    "a syllable %s wide at a line width of %s".formatted(syllableWidthSs, fitted.lineWidthSs()));
            }

            overfullExtenderCount += assertEveryMelismaIsLongEnough(
                layOutOverfull(build, lyricMeasurement),
                "a syllable %s wide on a line that overflows".formatted(syllableWidthSs));
        }

        assertThat(widthsBetween)
            .as("syllable widths wider than the pair at its closest and narrower than it at its widest")
            .isPositive();
        assertThat(extenderCount)
            .as("melisma lines drawn on the lines that fit")
            .isPositive();
        assertThat(overfullExtenderCount)
            .as("melisma lines drawn on the lines that overflow")
            .isPositive();
    }

    /** @return how many melisma lines that end on the line {@code layout} draws */
    private static int assertEveryMelismaIsLongEnough(LayoutResult layout, String syllable) {
        var extenders = layout.getLyricConnectors().stream()
            .filter(connector -> connector.kind() == LyricConnectorLayout.Kind.EXTENDER)
            .toList();

        assertThat(extenders)
            .allSatisfy(extender -> assertThat(extender.extent().widthSs())
                .as("the melisma after %s", syllable)
                .isGreaterThanOrEqualTo(LyricMetrics.MIN_MELISMA_LENGTH_SS - TOLERANCE_SS));

        return extenders.size();
    }

    /** The first line of what {@code build} answers, with so many fillers that it is far too full. */
    private static LayoutResult layOutOverfull(IntFunction<Song> build, LyricMeasurement lyricMeasurement) {
        var layout = LineLayouts.layOut(
            LineLayouts.overfullSong(build, 0, lyricMeasurement).getLine(0), lyricMeasurement);

        assertThat(layout.overflowsStaffWidth()).as("the line overflows").isTrue();

        return layout;
    }

    /**
     * From the origin of a line's first note, a paired grace note, to the right edge of its host's
     * notehead.
     */
    private record PairWidths(double closestSs, double farthestSs) {

        /** @param fittedLines the same line at ascending staff widths */
        static PairWidths of(List<FittedLine> fittedLines) {
            return new PairWidths(widthSs(fittedLines.getFirst()), widthSs(fittedLines.getLast()));
        }

        private static double widthSs(FittedLine fitted) {
            var columns = fitted.columns();

            return columns.get(1).getNoteheadRightEdgeXSs() - columns.getFirst().getXSs();
        }
    }

    /** The metrics of the lyrics font at the size at which {@code syllable} is {@code widthSs} wide. */
    private static LyricFontMetrics metricsForSyllableWidth(String syllable, double widthSs) {
        var scale = widthSs / LYRIC_FONT_METRICS.syllableWidthSs(text(syllable));
        var lyricsFont = LYRIC_FONT_METRICS.lyricsFont();

        return LyricFontMetrics.forFont(lyricsFont.deriveFont((float) (lyricsFont.getSize2D() * scale)));
    }

    /** A grace note with no glissando, which holds {@code syllable} as an ordinary note does. */
    private static NoteElement unpairedGrace(String syllable) {
        return withLyric(graceQuaver(), Script.LATIN, new Lyric.Syllable(text(syllable), SyllableEnd.WORD_END));
    }

    /**
     * A line that starts with notes that each have a syllable or a missing lyric, a wide syllable among
     * the first two.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param notes       makes the notes
     * @param gapSs       the least gap between what stands under one note and under the next
     */
    private record NeighborLyricsCase(String description, Supplier<List<NoteElement>> notes, double gapSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NeighborLyricsCase> neighborLyricsCases() {
        var widths = LYRIC_FONT_METRICS.widths();
        var gapAfterWordSs = widths.gapAfterSyllableSs(SyllableEnd.WORD_END);

        return Stream.of(
            new NeighborLyricsCase("a \"?\" before a syllable",
                () -> List.of(crotchet(), syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)),
                widths.wordGapSs()),
            new NeighborLyricsCase("a syllable before a \"?\"",
                () -> List.of(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END), crotchet()),
                gapAfterWordSs),
            new NeighborLyricsCase("a grace note with no glissando before a long syllable and another one",
                () -> List.of(
                    unpairedGrace(SHORT_SYLLABLE),
                    syllable(LONG_SYLLABLE, SyllableEnd.WORD_END),
                    syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)),
                gapAfterWordSs),
            new NeighborLyricsCase("a long syllable on a grace note with no glissando",
                () -> List.of(
                    unpairedGrace(LONG_SYLLABLE),
                    syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END)),
                gapAfterWordSs));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("neighborLyricsCases")
    void testNeighboringLyricsKeepTheUsualGap(NeighborLyricsCase testCase) {
        // The rests give a compressed line gaps that close up.
        IntFunction<Song> build = fillerCount -> buildSong(
            line -> {
                testCase.notes().get().forEach(line::append);
                line.append(crotchetRest());
                line.append(crotchetRest());
                fillers(fillerCount).forEach(line::append);
            },
            line -> line.append(crotchet()));
        var fittedLines = fittedLines(build, SANS_SERIF_MEASUREMENT);

        for (var fitted : fittedLines) {
            assertNeighboringLyricsKeepTheirGap(
                testCase, fitted.layout(), "at a line width of " + fitted.lineWidthSs());
        }

        assertThat(fittedLines.getFirst().columns().getLast().getXSs())
            .as("the range holds a line compressed to its limit and one that is not compressed")
            .isLessThan(fittedLines.getLast().columns().getLast().getXSs());

        assertNeighboringLyricsKeepTheirGap(
            testCase, layOutOverfull(build, SANS_SERIF_MEASUREMENT), "on a line that overflows");
    }

    private static void assertNeighboringLyricsKeepTheirGap(
        NeighborLyricsCase testCase, LayoutResult layout, String where) {

        var lineColumns = layout.lineColumns();
        var columns = lineColumns.columns();
        var lineRestSs = lineColumns.line().getSong().getLineRest().valueSs();

        assertThat(LONG_SYLLABLE_WIDTH_SS / 2)
            .as("the fixture reaches the case only if the notes alone do not keep the two apart")
            .isGreaterThan(lineRestSs + columns.getFirst().getRightExtentSs());

        for (var i = 1; i < testCase.notes().get().size(); i++) {
            var leftBox = textBox(layout, columns.get(i - 1));
            var rightBox = textBox(layout, columns.get(i));

            assertThat(rightBox.xSs() - (leftBox.xSs() + leftBox.widthSs()))
                .as("the gap before note %s %s", i, where)
                .isGreaterThanOrEqualTo(testCase.gapSs() - TOLERANCE_SS);
        }
    }

    @Test
    void testANoteThatATieReachesAsksForNoRoomBeforeASyllable() {
        var line = buildSong(draft -> {
            var anchor = crotchet();
            draft.append(anchor);
            draft.append(crotchet());
            draft.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            draft.line().addTie(anchor);
        }).getLine(0);
        var layout = LineLayouts.layOut(line, SANS_SERIF_MEASUREMENT);
        var columns = layout.lineColumns().columns();
        var tiedColumn = columns.get(1);
        var sungColumn = columns.get(2);
        var syllableLeftReachSs = sungColumn.getXSs() - textBox(layout, sungColumn).xSs();

        assertThat(layout.overflowsStaffWidth()).as("the line overflows").isFalse();
        assertThat(sungColumn.getXSs() - tiedColumn.getXSs())
            .as("the distance from the tied note to the note with the syllable")
            .isCloseTo(syllableLeftReachSs + LYRIC_FONT_METRICS.widths().wordGapSs(), within(TOLERANCE_SS));
    }

    /**
     * A line that holds a rest with lyric text directly beside it.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param elements    makes the elements that the line holds
     * @param textBefore  the element whose lyric text stands in front of the rest, or {@code null}
     * @param rest        the index of the rest
     * @param textAfter   the element whose lyric text stands behind the rest, or {@code null}
     */
    private record RestBesideLyricCase(
        String description, Supplier<List<StaffElement>> elements, @Nullable Integer textBefore, int rest,
        @Nullable Integer textAfter
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RestBesideLyricCase> restBesideLyricCases() {
        return Stream.of(
            new RestBesideLyricCase("a wide syllable in front of a rest",
                () -> List.of(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END), crotchetRest()), 0, 1, null),
            new RestBesideLyricCase("a wide syllable behind a rest",
                () -> List.of(crotchetRest(), syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)), null, 0, 1),
            new RestBesideLyricCase("a wide syllable on each side of a rest",
                () -> List.of(
                    syllable(LONG_SYLLABLE, SyllableEnd.WORD_END),
                    crotchetRest(),
                    syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)),
                0, 1, 2),
            new RestBesideLyricCase("a wide syllable on each side of a rest with a dot",
                () -> List.of(
                    syllable(LONG_SYLLABLE, SyllableEnd.WORD_END),
                    restOf(NoteValue.QUARTER, Dots.ONE),
                    syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)),
                0, 1, 2),
            new RestBesideLyricCase("a word that passes a rest",
                () -> List.of(
                    syllable(LONG_SYLLABLE, SyllableEnd.CONTINUES),
                    crotchetRest(),
                    syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)),
                0, 1, 2),
            new RestBesideLyricCase("a \"?\" in front of a rest",
                () -> List.of(crotchet(), crotchetRest(), syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)), 0, 1, 2),
            new RestBesideLyricCase("a \"?\" behind a rest",
                () -> List.of(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END), crotchetRest(), crotchet()), 0, 1, 2),
            new RestBesideLyricCase("the host of a paired grace note in front of a rest",
                () -> List.of(
                    pairedGrace(new Lyric.Syllable(text(LONG_SYLLABLE), SyllableEnd.WORD_END)),
                    crotchet(),
                    crotchetRest()),
                0, 2, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("restBesideLyricCases")
    void testLyricTextKeepsTheWordGapFromTheNoteColumnOfARest(RestBesideLyricCase testCase) {
        IntFunction<Song> build = fillerCount -> buildSong(
            line -> withFillersBehind(testCase.elements().get(), fillerCount).forEach(line::append),
            line -> line.append(crotchet()));

        for (var fitted : fittedLines(build, SANS_SERIF_MEASUREMENT)) {
            assertLyricTextIsClearOfTheRest(
                testCase, fitted.layout(), "at a line width of " + fitted.lineWidthSs());
        }

        // Every gap of this line is at its narrowest.
        assertLyricTextIsClearOfTheRest(
            testCase, layOutOverfull(build, SANS_SERIF_MEASUREMENT), "on a line that overflows");
    }

    private static void assertLyricTextIsClearOfTheRest(
        RestBesideLyricCase testCase, LayoutResult layout, String where) {

        var columns = layout.lineColumns().columns();
        var rest = columns.get(testCase.rest());
        var textBefore = testCase.textBefore();
        var textAfter = testCase.textAfter();
        var leastGapSs = LYRIC_FONT_METRICS.widths().wordGapSs() - TOLERANCE_SS;

        if (textBefore != null) {
            var box = textBox(layout, columns.get(textBefore));

            assertThat(rest.getLeftEdgeXSs() - (box.xSs() + box.widthSs()))
                .as("the gap in front of the rest %s", where)
                .isGreaterThanOrEqualTo(leastGapSs);
        }

        if (textAfter != null) {
            var box = textBox(layout, columns.get(textAfter));

            assertThat(box.xSs() - rest.getRightEdgeXSs())
                .as("the gap behind the rest %s", where)
                .isGreaterThanOrEqualTo(leastGapSs);
        }
    }

    @Test
    void testARestThatStartsALineOfTheLyricsAndOneThatStartsNoneGiveTheSameDistances() {
        var syllable = "N=" + LONG_SYLLABLE;
        var starting = columnXSsOfOverfull("*N=a " + syllable + " | *R " + syllable + " N=d");
        var notStarting = columnXSsOfOverfull("*N=a " + syllable + " | R " + syllable + " N=d");

        assertThat(starting).isEqualTo(notStarting);
    }

    /** @param notation a line in the notation of {@link LineStartNotation} */
    private static List<Double> columnXSsOfOverfull(String notation) {
        IntFunction<Song> build =
            fillerCount -> LineStartNotation.song(notation + LineLayouts.fillerNotation(fillerCount));

        return layOutOverfull(build, SANS_SERIF_MEASUREMENT)
            .lineColumns().columns().stream()
            .map(ElementColumn::getXSs)
            .toList();
    }

    /**
     * In the default lyrics font, the ink of the notes and the rests keeps them farther apart than the "?"
     * under each note asks for.
     */
    @Test
    void testARestWidensNoGapInALineWithNoLyrics() {
        var columns = LineLayouts.columnsOf(LineStartNotation.song("*N R R N").getLine(0)).columns();

        assertThat(IntStream.range(0, columns.size() - 1)).allSatisfy(gapIndex -> {
            var gapWithNoText = ColumnGap.isolated(
                LineLayouts.bareColumn(columns.get(gapIndex).getElement()),
                LineLayouts.bareColumn(columns.get(gapIndex + 1).getElement()));

            assertThat(gapWithNoText.lyricRequirementSs()).isZero();
            assertThat(ColumnGap.at(columns, gapIndex).strutSs())
                .isCloseTo(gapWithNoText.strutSs(), within(TOLERANCE_SS));
        });
    }

    /** The place of the notes of a hairpin on a line that has notes on both sides of them. */
    private static final class HairpinLine {
        static final int FIRST_INDEX = 2;
        static final int SECOND_INDEX = 3;
        static final int THIRD_INDEX = 4;

        /** Without the fillers behind these notes. */
        static final int LENGTH = 7;
    }

    /** A hairpin still to be added to a line. */
    private record HairpinSpec(Hairpin.Kind kind, ElementRange range) {}

    /**
     * A line of {@link HairpinLine#LENGTH} crotchets, and any fillers behind them, with one hairpin, or two
     * that meet.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param dynamics    the text dynamic on each note that has one, by the index of the note
     * @param hairpins    in line order
     */
    private record HairpinCase(
        String description, Map<Integer, DynamicType> dynamics, List<HairpinSpec> hairpins) {

        HairpinCase withoutHairpins() {
            return new HairpinCase(description, dynamics, List.of());
        }

        /** The fewest fillers with which the line does not fit at the least line width. */
        int fewestFillersToOverflow() {
            return LineLayouts.fewestFillers(fillerCount -> !laidOut(fillerCount).fits());
        }

        WedgedLine laidOutAt(double lineWidthSs, int fillerCount) {
            return atLineWidth(lineWidthSs, () -> laidOut(fillerCount));
        }

        WedgedLine laidOutWithRoomToSpare() {
            return laidOut(0);
        }

        WedgedLine laidOutOverfull() {
            return laidOut(LineLayouts.overfullSong(this::newSong, 0));
        }

        private WedgedLine laidOut(int fillerCount) {
            return laidOut(newSong(fillerCount));
        }

        /** Adds the hairpins to {@code song}. */
        private WedgedLine laidOut(Song song) {
            var line = song.getLine(0);
            var added = hairpins.stream()
                .map(spec -> addInEdit(song, () -> hairpinOver(line, spec.kind(), spec.range())))
                .toList();

            return new WedgedLine(line, added, LineLayouts.layOut(line));
        }

        /** The song without its hairpins, which never make a line too long. */
        private Song newSong(int fillerCount) {
            return buildSong(
                draft -> {
                    IntStream.range(0, HairpinLine.LENGTH).forEach(index -> draft.append(noteAt(index)));
                    fillers(fillerCount).forEach(draft::append);
                },
                draft -> draft.append(crotchet()));
        }

        private StaffElement noteAt(int index) {
            var dynamicType = dynamics.get(index);

            return dynamicType == null ? crotchet() : marked(crotchet(), new DynamicAttachment(dynamicType));
        }

        /** Whether the room of a hairpin can widen the gap after the note at {@code index}. */
        boolean reachesGapAfter(int index) {
            var reached = Stream.concat(
                dynamics.keySet().stream(),
                hairpins.stream().flatMap(spec -> Stream.of(spec.range().begin(), spec.range().end())))
                .mapToInt(Integer::intValue)
                .summaryStatistics();

            return index >= reached.getMin() && index < reached.getMax();
        }

        @Override
        public String toString() {
            return description;
        }
    }

    private record WedgedLine(Line line, List<Hairpin> hairpins, LayoutResult layout) {

        boolean fits() {
            return !layout.overflowsStaffWidth();
        }

        List<DecorationLayout> wedges() {
            return hairpins.stream()
                .map(hairpin -> layout.decorationLayouts().requireDecorationLayout(hairpin))
                .toList();
        }

        boolean hasShortWedge() {
            return wedges().stream()
                .anyMatch(wedge -> wedge.widthSs() < HairpinMetrics.MINIMUM_LENGTH_SS - TOLERANCE_SS);
        }

        /** The fillers included. */
        int noteCount() {
            return line.elementCount();
        }

        double noteXSs(int index) {
            return layout.getElementXSs(line.getElement(index));
        }

        double gapAfterSs(int index) {
            return noteXSs(index + 1) - noteXSs(index);
        }
    }

    private static HairpinSpec hairpinOverTwoNotes() {
        return new HairpinSpec(
            Hairpin.Kind.CRESCENDO, new ElementRange(HairpinLine.FIRST_INDEX, HairpinLine.SECOND_INDEX));
    }

    /** The gap between the two notes always holds the wedge, so the hairpin never asks for room. */
    private static HairpinCase twoNotesWithNoDynamic() {
        return new HairpinCase("two notes with no dynamic", Map.of(), List.of(hairpinOverTwoNotes()));
    }

    static Stream<HairpinCase> hairpinCases() {
        return Stream.concat(Stream.of(twoNotesWithNoDynamic()), hairpinCasesWithADynamic());
    }

    static Stream<HairpinCase> hairpinCasesWithADynamic() {
        var overTwoNotes = hairpinOverTwoNotes();
        var overThreeNotes = new HairpinSpec(
            Hairpin.Kind.CRESCENDO, new ElementRange(HairpinLine.FIRST_INDEX, HairpinLine.THIRD_INDEX));
        var fromSecondNote = new HairpinSpec(
            Hairpin.Kind.DIMINUENDO, new ElementRange(HairpinLine.SECOND_INDEX, HairpinLine.THIRD_INDEX));

        return Stream.of(
            new HairpinCase("two notes with a dynamic on the first",
                Map.of(HairpinLine.FIRST_INDEX, DynamicType.FORTE), List.of(overTwoNotes)),
            new HairpinCase("two notes with a dynamic on the last",
                Map.of(HairpinLine.SECOND_INDEX, DynamicType.FORTE), List.of(overTwoNotes)),
            new HairpinCase("two notes with a dynamic on each",
                Map.of(HairpinLine.FIRST_INDEX, DynamicType.MEZZO_FORTE,
                    HairpinLine.SECOND_INDEX, DynamicType.FORTISSIMO),
                List.of(overTwoNotes)),
            new HairpinCase("three notes with a dynamic on the first and on the third",
                Map.of(HairpinLine.FIRST_INDEX, DynamicType.MEZZO_FORTE,
                    HairpinLine.THIRD_INDEX, DynamicType.FORTISSIMO),
                List.of(overThreeNotes)),
            new HairpinCase("two notes with a dynamic on the first, and a diminuendo from the second",
                Map.of(HairpinLine.FIRST_INDEX, DynamicType.FORTE), List.of(overTwoNotes, fromSecondNote)),
            new HairpinCase("two notes with a dynamic on the first and on the note after the second",
                Map.of(HairpinLine.FIRST_INDEX, DynamicType.FORTE,
                    HairpinLine.THIRD_INDEX, DynamicType.MEZZO_FORTE),
                List.of(overTwoNotes))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hairpinCases")
    void testEveryWedgeHasItsMinimumLengthOnALineWithRoomToSpare(HairpinCase testCase) {
        var wedges = testCase.laidOutWithRoomToSpare().wedges();

        assertThat(wedges).allSatisfy(wedge ->
            assertThat(wedge.widthSs()).isGreaterThanOrEqualTo(HairpinMetrics.MINIMUM_LENGTH_SS - TOLERANCE_SS));
    }

    @Test
    void testAHairpinMovesNoNoteOnALineWithRoomToSpareWhenItsWedgeHasItsMinimumLengthWithoutIt() {
        var testCase = twoNotesWithNoDynamic();

        assertSameNotePlaces(
            testCase.laidOutWithRoomToSpare(), testCase.withoutHairpins().laidOutWithRoomToSpare());
    }

    private static void assertSameNotePlaces(WedgedLine wedged, WedgedLine bare) {
        for (var i = 0; i < wedged.noteCount(); i++) {
            assertThat(wedged.noteXSs(i)).as("note %d", i).isCloseTo(bare.noteXSs(i), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hairpinCasesWithADynamic")
    void testAWedgeGetsShorterOnlyWhenEveryOtherGapIsAtItsNarrowest(HairpinCase testCase) {
        var fillerCount = testCase.fewestFillersToOverflow();
        var overfull = testCase.laidOutOverfull();
        var lengthsBeforeSs = testCase.hairpins().stream().map(_ -> 0.0).toList();
        var linesWithAShortWedge = 0;

        for (var lineWidthSs : LineLayouts.sweptLineWidths().toArray()) {
            var wedged = testCase.laidOutAt(lineWidthSs, fillerCount);

            if (!wedged.fits()) {
                continue;
            }

            var lengthsSs = wedged.wedges().stream().map(DecorationLayout::widthSs).toList();

            for (var i = 0; i < lengthsSs.size(); i++) {
                assertThat(lengthsSs.get(i))
                    .as("the length of wedge %d at a line width of %s, against a narrower line", i, lineWidthSs)
                    .isGreaterThanOrEqualTo(lengthsBeforeSs.get(i) - TOLERANCE_SS);
            }

            lengthsBeforeSs = lengthsSs;

            if (!wedged.hasShortWedge()) {
                continue;
            }

            linesWithAShortWedge++;

            for (var i = 0; i < wedged.noteCount() - 1; i++) {
                if (!testCase.reachesGapAfter(i)) {
                    assertThat(wedged.gapAfterSs(i))
                        .as("the gap after note %d at a line width of %s", i, lineWidthSs)
                        .isCloseTo(overfull.gapAfterSs(i), within(TOLERANCE_SS));
                }
            }
        }

        assertThat(linesWithAShortWedge).as("the lines with a short wedge").isPositive();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hairpinCases")
    void testALineFitsWithItsHairpinsExactlyWhenItFitsWithoutThem(HairpinCase testCase) {
        var bare = testCase.withoutHairpins();
        var fillerCount = bare.fewestFillersToOverflow();
        var fittingLines = 0;
        var lineWidthsSs = LineLayouts.sweptLineWidths().toArray();

        for (var lineWidthSs : lineWidthsSs) {
            var fitsWithout = bare.laidOutAt(lineWidthSs, fillerCount).fits();

            assertThat(testCase.laidOutAt(lineWidthSs, fillerCount).fits())
                .as("whether the line fits at a line width of %s", lineWidthSs)
                .isEqualTo(fitsWithout);

            if (fitsWithout) {
                fittingLines++;
            }
        }

        assertThat(fittingLines)
            .as("the range holds widths that fit and widths that do not")
            .isPositive()
            .isLessThan(lineWidthsSs.length);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hairpinCases")
    void testHairpinsMoveNoNoteOnALineThatIsFarTooFull(HairpinCase testCase) {
        var wedged = testCase.laidOutOverfull();

        assertThat(wedged.fits()).isFalse();
        assertSameNotePlaces(wedged, testCase.withoutHairpins().laidOutOverfull());
    }

    /** The box of the syllable, or of the "?" of a missing one, under {@code column}. */
    private static LyricBoxLayout textBox(LayoutResult layout, ElementColumn column) {
        var element = column.getElement();
        var box = column.isLyricMissing() ? layout.getLyricPlaceholder(element) : layout.getLyricBox(element);

        assertThat(box).as("the box of the syllable or the \"?\" of %s", column).isNotNull();

        return box;
    }
}
