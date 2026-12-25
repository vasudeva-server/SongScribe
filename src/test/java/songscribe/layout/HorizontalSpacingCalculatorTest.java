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
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Direction;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.LyricNotes.UnsungFollower;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.HairpinMetrics;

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
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * A line whose last syllable opens a hyphen or a melisma into the next line is solved at every staff
 * width in a range, also when a rest or, for a melisma, a note with no syllable follows the
 * syllable: wherever the solve fits, the connector laid out after the syllable is at least its
 * minimum length, so it shows inside the staff that clips everything past its end. On a line
 * that ends in a cautionary key signature, the connector has that length in front of the barline
 * before the accidentals. A
 * grace note with no glissando and the note after it each keep room for their own syllable. A melisma
 * that a paired grace note's host ends is at least its minimum length before the next syllable. A
 * line's first note keeps the first-note gap before its ink, its accidental included, and its syllable
 * keeps its clearance from the header; removing the accidental or the syllable never moves the note
 * right. The "?" of a missing lyric keeps the usual gap from a syllable beside
 * it, and a note that a tie reaches has no "?" and gets no room for one. A hairpin has room for its
 * minimum length while the line has it, gets shorter only when every other gap is at its narrowest, and
 * never makes a line too long.
 */
class HorizontalSpacingCalculatorTest extends UnitTest {

    private static final int LYRICS_FONT_SIZE = 12;

    private static final LyricFontMetrics LYRIC_FONT_METRICS =
        LyricFontMetrics.forFont(new Font(Font.SANS_SERIF, Font.PLAIN, LYRICS_FONT_SIZE));

    private static final LyricMeasurement LATIN = new LyricMeasurement(LYRIC_FONT_METRICS, Script.LATIN);

    private static final double LONG_SYLLABLE_WIDTH_SS = LYRIC_FONT_METRICS.syllableWidthSs(text(LONG_SYLLABLE));

    /**
     * Narrower than a notehead, which the test checks, so it reaches less far left than the note's
     * ink. The first-note gap is far wider than the syllable's clearance from the header, so the
     * gap decides where the note goes.
     */
    private static final String SHORT_SYLLABLE = "i";

    /**
     * Wider than a paired grace note and its host together, which the test checks. Centered on the
     * pair, it reaches less far left than the first-note gap leaves room for; centered on the grace
     * note, it would reach farther.
     */
    private static final String SYLLABLE_WIDER_THAN_A_PAIR = "wonders";

    private static final int STAFF_POSITION = 3;

    /** High enough over the default grace note that the stems of the two stand side by side. */
    private static final int STEM_DOWN_STAFF_POSITION = -3;

    private static final double SYLLABLE_WIDTH_MARGIN_SS = 0.3;
    private static final double SYLLABLE_WIDTH_STEP_SS = 0.1;

    private static final double NARROWEST_MARGIN_SS = 1.0;
    private static final double WIDEST_MARGIN_SS = 60.0;
    private static final double MARGIN_STEP_SS = 0.05;

    /**
     * A connector that the line's last syllable opens into the next line.
     *
     * @param description     the case, which doubles as the parameterized display name
     * @param elements        makes the elements that the line holds
     * @param kind            the connector the syllable opens
     * @param minimumLengthSs the shortest the connector may be
     * @param ending          what stands at the end of the staff after those elements
     */
    private record OpenConnectorCase(
        String description,
        Supplier<List<StaffElement>> elements,
        LyricConnectorLayout.Kind kind,
        double minimumLengthSs,
        Ending ending
    ) {

        OpenConnectorCase(
            String description,
            Supplier<List<StaffElement>> elements,
            LyricConnectorLayout.Kind kind,
            double minimumLengthSs) {

            this(description, elements, kind, minimumLengthSs, Ending.NO_CAUTIONARY);
        }

        OpenConnectorCase endingIn(Ending other) {
            Supplier<List<StaffElement>> ended = other == Ending.CAUTIONARY_BEHIND_BAR_LINE
                ? () -> Stream.concat(elements.get().stream(), Stream.of(singleBarline())).toList()
                : elements;

            return new OpenConnectorCase(description + ", " + other, ended, kind, minimumLengthSs, other);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /** What the next line's key makes of the end of the first line. */
    private enum Ending {
        NO_CAUTIONARY,
        CAUTIONARY_WITH_ITS_OWN_BAR_LINE,
        CAUTIONARY_BEHIND_BAR_LINE
    }

    static Stream<OpenConnectorCase> openConnectorCases() {
        return baseOpenConnectorCases()
            .flatMap(testCase -> Stream.of(Ending.values()).map(testCase::endingIn));
    }

    private static Stream<OpenConnectorCase> baseOpenConnectorCases() {
        return Stream.of(
            connectorOpeningEnds().map(HorizontalSpacingCalculatorTest::lastSyllableCase),
            connectorOpeningEnds().flatMap(HorizontalSpacingCalculatorTest::followedSyllableCases),
            Stream.of(new OpenConnectorCase("a melisma that a paired grace note opens and its host carries on",
                () -> List.of(
                    pairedGrace(new Lyric.Syllable(text(LONG_SYLLABLE), SyllableEnd.MELISMA)),
                    carrier(Lyric.Carrier.Kind.MELISMA)),
                LyricConnectorLayout.Kind.DANGLING_EXTENDER, LyricWidths.MIN_MELISMA_LENGTH_SS))
        ).flatMap(Function.identity());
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
            : LyricConnectorLayout.Kind.DANGLING_EXTENDER;

        return new OpenConnectorCase(description, elements, kind,
            LineLayouts.minimumConnectorLengthSs(end, LYRIC_FONT_METRICS.widths()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("openConnectorCases")
    void testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable(OpenConnectorCase testCase) {
        var fittedLines = fittedLines(() -> buildSong(
            line -> testCase.elements().get().forEach(line::append),
            line -> {
                if (testCase.ending() != Ending.NO_CAUTIONARY) {
                    line.line().setKey(Key.TWO_SHARPS);
                }

                line.append(crotchet());
            }));

        for (var fitted : fittedLines) {
            assertThat(fitted.cautionary() != null)
                .as("the fixture reaches the case only if the line ends as the case says")
                .isEqualTo(testCase.ending() != Ending.NO_CAUTIONARY);

            var connector = fitted.lyrics().connectors().stream()
                .filter(candidate -> candidate.kind() == testCase.kind())
                .findFirst()
                .orElseThrow();

            assertThat(connector.endXSs() - connector.startXSs())
                .as("the connector into the next line at a staff width of %s", fitted.widthSs())
                .isGreaterThanOrEqualTo(testCase.minimumLengthSs() - TOLERANCE_SS);
        }
    }

    @Test
    void testALineThatEndsInAGraceNoteWithNoGlissandoAndANoteKeepsTheNotesSyllableInsideTheStaff() {
        var fittedLines = fittedLines(() -> buildSong(
            line -> {
                line.append(unpairedGrace(SHORT_SYLLABLE));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            },
            line -> line.append(crotchet())));

        for (var fitted : fittedLines) {
            var box = textBox(fitted.lyrics(), fitted.columns().getLast());

            assertThat(box.xSs() + box.widthSs())
                .as("the end of the syllable at a staff width of %s", fitted.widthSs())
                .isLessThanOrEqualTo(fitted.widthSs() + TOLERANCE_SS);
        }
    }

    /**
     * The syllable is set in lyrics fonts of many sizes, so that its width goes in fine steps from
     * narrower than the pair at its closest to wider than the pair at its widest.
     */
    @Test
    void testTheMelismaOfAPairIsNeverShorterThanItsMinimumBeforeTheNextSyllable() {
        Supplier<Song> build = () -> buildSong(
            line -> {
                line.append(pairedGrace(
                    new Lyric.Syllable(text(SYLLABLE_WIDER_THAN_A_PAIR), SyllableEnd.MELISMA)));
                line.append(withLyric(
                    note(STEM_DOWN_STAFF_POSITION), Script.LATIN, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END)));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            },
            line -> line.append(crotchet()));
        var pairWidths = PairWidths.of(fittedLines(build));
        var narrowestSyllableSs = pairWidths.closestSs() - SYLLABLE_WIDTH_MARGIN_SS;
        var widestSyllableSs = pairWidths.farthestSs() + SYLLABLE_WIDTH_MARGIN_SS;
        var widthsBetween = 0;
        var extenderCount = 0;

        for (var targetSs = narrowestSyllableSs; targetSs <= widestSyllableSs; targetSs += SYLLABLE_WIDTH_STEP_SS) {
            var metrics = metricsForSyllableWidth(SYLLABLE_WIDER_THAN_A_PAIR, targetSs);
            var syllableWidthSs = metrics.syllableWidthSs(text(SYLLABLE_WIDER_THAN_A_PAIR));
            var fittedLines = fittedLines(build, new LyricMeasurement(metrics, Script.LATIN));
            var widths = PairWidths.of(fittedLines);

            if (syllableWidthSs > widths.closestSs() && syllableWidthSs < widths.farthestSs()) {
                widthsBetween++;
            }

            for (var fitted : fittedLines) {
                assertThat(fitted.columns().get(1).stemDirection())
                    .as("the fixture reaches the case only if the host's stem points down")
                    .isEqualTo(Direction.DOWN);

                var extenders = fitted.lyrics().connectors().stream()
                    .filter(connector -> connector.kind() == LyricConnectorLayout.Kind.EXTENDER)
                    .toList();
                extenderCount += extenders.size();

                assertThat(extenders)
                    .allSatisfy(extender -> assertThat(extender.endXSs() - extender.startXSs())
                        .as("the melisma after a syllable %s wide at a staff width of %s",
                            syllableWidthSs, fitted.widthSs())
                        .isGreaterThanOrEqualTo(LyricWidths.MIN_MELISMA_LENGTH_SS - TOLERANCE_SS));
            }
        }

        assertThat(widthsBetween)
            .as("syllable widths wider than the pair at its closest and narrower than it at its widest")
            .isPositive();
        assertThat(extenderCount)
            .as("melisma lines drawn over the whole sweep")
            .isPositive();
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

        return LyricFontMetrics.forFont(
            LYRIC_FONT_METRICS.lyricsFont().deriveFont((float) (LYRICS_FONT_SIZE * scale)));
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
        return LineLayouts.headerKeys().flatMap(key -> Stream.of(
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
        var columns = new ElementColumnBuilder(LATIN).buildColumns(line).columns();
        var column = columns.getFirst();
        var anchorXSs = HorizontalSpacingCalculator.solveLine(columns, line).firstXSs();
        var header = new StaffHeader(line.getRunningKey());
        var gapEndXSs = header.firstInkXSs();
        var inkLeftXSs = anchorXSs + column.getLeftExtentSs();

        column.setSpacedXSs(anchorXSs);

        assertThat(inkLeftXSs)
            .as("the note's ink, its accidental included, keeps the first-note gap")
            .isGreaterThanOrEqualTo(gapEndXSs - TOLERANCE_SS);

        if (testCase.syllable() != null) {
            var syllableBox = firstSyllableBox(columns, line, header.rightEdgeXSs());
            var syllableLimitXSs = header.firstSyllableLimitXSs();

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

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#headerKeys")
    void testASyllableWiderThanAPairThatTheGapKeepsClearDoesNotMoveTheFirstNote(Key key) {
        var fittedLines = fittedLines(() -> buildSong(
            line -> {
                line.line().setKey(key);
                line.append(pairedGrace(
                    new Lyric.Syllable(text(SYLLABLE_WIDER_THAN_A_PAIR), SyllableEnd.WORD_END)));
                line.append(crotchet());
            },
            line -> line.append(crotchet())));

        for (var fitted : fittedLines) {
            var grace = fitted.columns().getFirst();
            var host = fitted.columns().getLast();
            var box = textBox(fitted.lyrics(), grace);
            var header = new StaffHeader(fitted.line().getRunningKey());
            var syllableLimitXSs = header.firstSyllableLimitXSs();

            assertThat(box.widthSs())
                .as("the fixture reaches the case only if the syllable is wider than the pair")
                .isGreaterThan(host.getNoteheadRightEdgeXSs() - grace.getXSs());
            assertThat(grace.getNoteheadCenterXSs() - box.widthSs() / 2)
                .as("the fixture reaches the case only if the syllable centered on the grace note is not clear")
                .isLessThan(syllableLimitXSs);
            assertThat(box.xSs())
                .as("the syllable keeps its clearance from the header at a staff width of %s", fitted.widthSs())
                .isGreaterThanOrEqualTo(syllableLimitXSs - TOLERANCE_SS);
            assertThat(grace.getLeftEdgeXSs())
                .as("the note has exactly the first-note gap before its ink")
                .isCloseTo(header.firstInkXSs(), within(TOLERANCE_SS));
        }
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
        var noteCount = testCase.notes().get().size();
        // The rests give a compressed line gaps that close up.
        var fittedLines = fittedLines(() -> buildSong(
            line -> {
                testCase.notes().get().forEach(line::append);
                line.append(crotchetRest());
                line.append(crotchetRest());
            },
            line -> line.append(crotchet())));
        var lineLengthsSs = new ArrayList<Double>();

        for (var fitted : fittedLines) {
            var columns = fitted.columns();

            assertThat(LONG_SYLLABLE_WIDTH_SS / 2)
                .as("the fixture reaches the case only if the notes alone do not keep the two apart")
                .isGreaterThan(
                    fitted.line().getSong().getLineRest().valueSs() + columns.getFirst().getRightExtentSs());

            for (var i = 1; i < noteCount; i++) {
                var leftBox = textBox(fitted.lyrics(), columns.get(i - 1));
                var rightBox = textBox(fitted.lyrics(), columns.get(i));

                assertThat(rightBox.xSs() - (leftBox.xSs() + leftBox.widthSs()))
                    .as("the gap before note %s at a staff width of %s", i, fitted.widthSs())
                    .isGreaterThanOrEqualTo(testCase.gapSs() - TOLERANCE_SS);
            }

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
        var columns = Objects.requireNonNull(placeIfFits(line, LATIN)).lineColumns().columns();

        return columns.get(2).getXSs() - columns.get(1).getXSs();
    }

    /** The place of the notes of a hairpin on a line that has notes on both sides of them. */
    private static final class HairpinLine {
        static final int FIRST_INDEX = 2;
        static final int SECOND_INDEX = 3;
        static final int THIRD_INDEX = 4;
        static final int LENGTH = 7;
    }

    /** A hairpin still to be added to a line. */
    private record HairpinSpec(Hairpin.Kind kind, ElementRange range) {}

    /**
     * A line of {@link HairpinLine#LENGTH} crotchets with one hairpin, or two that meet.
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

        WedgedLine laidOutAt(double lineWidthSs) {
            return atLineWidth(lineWidthSs, this::laidOut);
        }

        WedgedLine laidOutOverfull() {
            return LineLayouts.atOverfullWidth(this::laidOut);
        }

        private WedgedLine laidOut() {
            var song = buildSong(
                draft -> IntStream.range(0, HairpinLine.LENGTH).forEach(index -> draft.append(noteAt(index))),
                draft -> draft.append(crotchet()));
            var line = song.getLine(0);
            var added = hairpins.stream()
                .map(spec -> addInEdit(song, () -> hairpinOver(line, spec.kind(), spec.range())))
                .toList();

            return new WedgedLine(line, added, LineLayouts.layOut(line));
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

        List<LayoutResult.DecorationLayout> wedges() {
            return hairpins.stream()
                .map(hairpin -> layout.decorationLayouts().requireDecorationLayout(hairpin))
                .toList();
        }

        boolean hasShortWedge() {
            return wedges().stream()
                .anyMatch(wedge -> wedge.widthSs() < HairpinMetrics.MINIMUM_LENGTH_SS - TOLERANCE_SS);
        }

        double noteXSs(int index) {
            return layout.getElementXSs(line.getElement(index));
        }

        double gapAfterSs(int index) {
            return noteXSs(index + 1) - noteXSs(index);
        }
    }

    static Stream<HairpinCase> hairpinCases() {
        var overTwoNotes = new HairpinSpec(
            Hairpin.Kind.CRESCENDO, new ElementRange(HairpinLine.FIRST_INDEX, HairpinLine.SECOND_INDEX));
        var overThreeNotes = new HairpinSpec(
            Hairpin.Kind.CRESCENDO, new ElementRange(HairpinLine.FIRST_INDEX, HairpinLine.THIRD_INDEX));
        var fromSecondNote = new HairpinSpec(
            Hairpin.Kind.DIMINUENDO, new ElementRange(HairpinLine.SECOND_INDEX, HairpinLine.THIRD_INDEX));

        return Stream.of(
            new HairpinCase("two notes with no dynamic", Map.of(), List.of(overTwoNotes)),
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
        var wedges = testCase.laidOutAt(WIDEST_MARGIN_SS).wedges();

        assertThat(wedges).allSatisfy(wedge ->
            assertThat(wedge.widthSs()).isGreaterThanOrEqualTo(HairpinMetrics.MINIMUM_LENGTH_SS - TOLERANCE_SS));

        for (var i = 1; i < wedges.size(); i++) {
            var before = wedges.get(i - 1);

            assertThat(wedges.get(i).xSs())
                .as("the start of a wedge that meets the one before it")
                .isGreaterThanOrEqualTo(before.xSs() + before.widthSs() - TOLERANCE_SS);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hairpinCases")
    void testAWedgeGetsShorterOnlyWhenEveryOtherGapIsAtItsNarrowest(HairpinCase testCase) {
        var overfull = testCase.laidOutOverfull();
        var lengthsBeforeSs = testCase.hairpins().stream().map(_ -> 0.0).toList();
        var linesWithAShortWedge = 0;

        for (var lineWidthSs : hairpinLineWidths()) {
            var wedged = testCase.laidOutAt(lineWidthSs);

            if (!wedged.fits()) {
                continue;
            }

            var lengthsSs = wedged.wedges().stream().map(LayoutResult.DecorationLayout::widthSs).toList();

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

            for (var i = 0; i < HairpinLine.LENGTH - 1; i++) {
                if (!testCase.reachesGapAfter(i)) {
                    assertThat(wedged.gapAfterSs(i))
                        .as("the gap after note %d at a line width of %s", i, lineWidthSs)
                        .isCloseTo(overfull.gapAfterSs(i), within(TOLERANCE_SS));
                }
            }
        }

        if (!testCase.dynamics().isEmpty()) {
            assertThat(linesWithAShortWedge).as("the lines with a short wedge").isPositive();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hairpinCases")
    void testALineFitsWithItsHairpinsExactlyWhenItFitsWithoutThem(HairpinCase testCase) {
        var bare = testCase.withoutHairpins();
        var fittingLines = 0;
        var lineWidthsSs = hairpinLineWidths();

        for (var lineWidthSs : lineWidthsSs) {
            var fitsWithout = bare.laidOutAt(lineWidthSs).fits();

            assertThat(testCase.laidOutAt(lineWidthSs).fits())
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
        var bare = testCase.withoutHairpins().laidOutOverfull();

        assertThat(wedged.fits()).isFalse();

        for (var i = 0; i < HairpinLine.LENGTH; i++) {
            assertThat(wedged.noteXSs(i)).as("note %d", i).isCloseTo(bare.noteXSs(i), within(TOLERANCE_SS));
        }
    }

    private static double[] hairpinLineWidths() {
        return lineWidths(NARROWEST_MARGIN_SS, WIDEST_MARGIN_SS, MARGIN_STEP_SS).toArray();
    }

    private record PlacedLine(LineColumns lineColumns, HorizontalPlacement placement) {}

    /** @return {@code null} when {@code line} does not fit */
    private static @Nullable PlacedLine placeIfFits(Line line, LyricMeasurement lyricMeasurement) {
        var lineColumns = new ElementColumnBuilder(lyricMeasurement).buildColumns(line);
        var placement = HorizontalPlacement.of(lineColumns);

        return placement.staffFit() == StaffFit.OVERFLOWS ? null : new PlacedLine(lineColumns, placement);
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
            LyricLayoutBuilder.EnteringMark.NONE,
            new LineCrossingLimits(headerRightEdgeXSs, WIDEST_MARGIN_SS, LineEndAnchor.STAFF));
        var result = LyricLayoutBuilder.build(columns, LYRIC_FONT_METRICS.widths(), edges);

        var boxes = result.boxes().get(line.getElement(0));

        if (boxes == null) {
            throw new IllegalStateException("the line's first note has no syllable box");
        }

        return boxes.getFirst();
    }

    private static double anchorXSs(Line line) {
        return HorizontalSpacingCalculator.solveLine(
            new ElementColumnBuilder(LATIN).buildColumns(line).columns(), line).firstXSs();
    }

    /**
     * A line that fits, with its columns where the solve puts them and its lyrics laid out.
     */
    private record FittedLine(
        double widthSs,
        Line line,
        List<ElementColumn> columns,
        CautionaryKeySignature.@Nullable Placement cautionary,
        LyricLayoutBuilder.Result lyrics
    ) {}

    /**
     * The first line of the song that {@code build} answers, at each line width in the range at which
     * it fits. Fails unless the range holds widths that fit and widths that do not.
     *
     * @param build builds the song at the line width in force
     * @return the fitted lines at ascending line widths
     */
    private static List<FittedLine> fittedLines(Supplier<Song> build) {
        return fittedLines(build, LATIN);
    }

    /** As {@link #fittedLines(Supplier)}, with the lyrics measured by {@code lyricMeasurement}. */
    private static List<FittedLine> fittedLines(Supplier<Song> build, LyricMeasurement lyricMeasurement) {
        var widthsSs = lineWidths(NARROWEST_MARGIN_SS, WIDEST_MARGIN_SS, MARGIN_STEP_SS).toArray();
        var fittedLines = new ArrayList<FittedLine>();

        for (var widthSs : widthsSs) {
            var line = atLineWidth(widthSs, build).getLine(0);
            var placed = placeIfFits(line, lyricMeasurement);

            if (placed != null) {
                var lineColumns = placed.lineColumns();
                var columns = lineColumns.columns();
                var header = new StaffHeader(line.getRunningKey());
                var cautionary = placed.placement().cautionaryPlacement();
                var edges = new LyricLayoutBuilder.LineEdges(
                    LyricLayoutBuilder.EnteringMark.NONE,
                    LineCrossingLimits.forLyrics(header, lineColumns, cautionary));
                var lyrics = LyricLayoutBuilder.build(columns, lyricMeasurement.metrics().widths(), edges);
                fittedLines.add(new FittedLine(widthSs, line, columns, cautionary, lyrics));
            }
        }

        assertThat(fittedLines)
            .as("the range holds widths that fit and widths that do not")
            .isNotEmpty()
            .hasSizeLessThan(widthsSs.length);

        return fittedLines;
    }
}
