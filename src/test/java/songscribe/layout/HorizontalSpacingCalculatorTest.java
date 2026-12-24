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
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Direction;
import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.SyllableEnd;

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
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;

/**
 * A line whose last syllable opens a hyphen or a melisma into the next line is solved at every staff
 * width in a range, also when a rest or, for a melisma, a note with no syllable follows the
 * syllable: wherever the solve fits, the connector laid out after the syllable is at least its
 * minimum length, so it shows inside the staff that clips everything past its end. A
 * grace note with no glissando and the note after it each keep room for their own syllable. A melisma
 * that a paired grace note's host ends is at least its minimum length before the next syllable. A
 * line's first note keeps the first-note gap before its ink, its accidental included, and its syllable
 * keeps its clearance from the header; removing the accidental or the syllable never moves the note
 * right. The "?" of a missing lyric keeps the usual gap from a syllable beside
 * it, and a note that a tie reaches has no "?" and gets no room for one.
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

    private static final double TOLERANCE_SS = 0.0001;

    /**
     * A connector that the line's last syllable opens into the next line.
     *
     * @param description     the case, which doubles as the parameterized display name
     * @param elements        makes the elements that the line holds
     * @param nextLineKey     the key of the next line; one other than the line's own puts a cautionary
     *                        at the end of the line
     * @param kind            the connector the syllable opens
     * @param minimumLengthSs the shortest the connector may be
     */
    private record OpenConnectorCase(
        String description,
        Supplier<List<StaffElement>> elements,
        Key nextLineKey,
        LyricConnectorLayout.Kind kind,
        double minimumLengthSs
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** What stands between the last syllable and the end of the line, which holds no syllable. */
    private enum Follower {
        REST(StaffElementFactory::crotchetRest),
        NOTE_WITHOUT_SYLLABLE(StaffElementFactory::crotchet);

        private final Supplier<StaffElement> element;

        Follower(Supplier<StaffElement> element) {
            this.element = element;
        }
    }

    private enum LineEnding {
        STAFF_END(Key.NO_ACCIDENTALS),
        BAR_LINE_AND_CAUTIONARY(Key.TWO_SHARPS);

        private final Key nextLineKey;

        LineEnding(Key nextLineKey) {
            this.nextLineKey = nextLineKey;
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
                Key.NO_ACCIDENTALS,
                LyricConnectorLayout.Kind.DANGLING_EXTENDER, LyricWidths.MIN_MELISMA_LENGTH_SS))
        ).flatMap(Function.identity());
    }

    /** The case of a line whose one syllable ends in {@code end}, which must open a connector. */
    private static OpenConnectorCase lastSyllableCase(SyllableEnd end) {
        return connectorCase(
            "a syllable that ends in " + end,
            () -> List.of(syllable(LONG_SYLLABLE, end)),
            LineEnding.STAFF_END,
            end);
    }

    private static Stream<OpenConnectorCase> followedSyllableCases(SyllableEnd end) {
        // A hyphen that a note with no syllable follows ends at that note, and never leaves the line.
        var followers = Stream.of(Follower.values())
            .filter(follower -> follower == Follower.REST || !end.continuesWord());

        return followers.flatMap(follower ->
            Stream.of(LineEnding.values()).map(ending -> connectorCase(
                "a syllable that ends in " + end + ", followed by " + follower + " and " + ending,
                () -> {
                    var elements = new ArrayList<StaffElement>();
                    elements.add(syllable(LONG_SYLLABLE, end));
                    elements.add(follower.element.get());

                    if (ending == LineEnding.BAR_LINE_AND_CAUTIONARY) {
                        elements.add(singleBarline());
                    }

                    return elements;
                },
                ending,
                end)));
    }

    private static OpenConnectorCase connectorCase(
        String description, Supplier<List<StaffElement>> elements, LineEnding ending, SyllableEnd end) {

        if (end.continuesWord()) {
            return new OpenConnectorCase(description, elements, ending.nextLineKey,
                LyricConnectorLayout.Kind.HYPHEN, LYRIC_FONT_METRICS.widths().hyphenWidthSs());
        }

        return new OpenConnectorCase(description, elements, ending.nextLineKey,
            LyricConnectorLayout.Kind.DANGLING_EXTENDER, LyricWidths.MIN_MELISMA_LENGTH_SS);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("openConnectorCases")
    void testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable(OpenConnectorCase testCase) {
        var fittedLines = fittedLines(() -> buildSong(
            line -> testCase.elements().get().forEach(line::append),
            line -> {
                line.line().setKey(testCase.nextLineKey());
                line.append(crotchet());
            }));

        for (var fitted : fittedLines) {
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
        return headerKeys().flatMap(key -> Stream.of(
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
        var anchorXSs = HorizontalSpacingCalculator.calculateAnchorXSs(columns, line);
        var header = new StaffHeader(line.getRunningKey());
        var gapEndXSs = header.firstInkXSs();
        var inkLeftXSs = anchorXSs + column.getLeftExtentSs();

        column.setXSs(anchorXSs);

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

    static Stream<Key> headerKeys() {
        return Stream.of(Key.NO_ACCIDENTALS, Key.TWO_SHARPS);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("headerKeys")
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
        var columns = Objects.requireNonNull(placedColumnsIfFits(line, LATIN));

        return columns.get(2).getXSs() - columns.get(1).getXSs();
    }

    /**
     * @return the columns of {@code line} where the solve puts them, or {@code null} when the line
     *     does not fit
     */
    private static @Nullable List<ElementColumn> placedColumnsIfFits(Line line, LyricMeasurement lyricMeasurement) {
        var columns = new ElementColumnBuilder(lyricMeasurement).buildColumns(line).columns();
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
            LyricLayoutBuilder.EnteringMark.NONE, new LineCrossingLimits(headerRightEdgeXSs, WIDEST_MARGIN_SS));
        var result = LyricLayoutBuilder.build(columns, LYRIC_FONT_METRICS.widths(), edges);

        var boxes = result.boxes().get(line.getElement(0));

        if (boxes == null) {
            throw new IllegalStateException("the line's first note has no syllable box");
        }

        return boxes.getFirst();
    }

    private static double anchorXSs(Line line) {
        return HorizontalSpacingCalculator.calculateAnchorXSs(
            new ElementColumnBuilder(LATIN).buildColumns(line).columns(), line);
    }

    /**
     * A line that fits, with its columns where the solve puts them and its lyrics laid out.
     */
    private record FittedLine(
        double widthSs, Line line, List<ElementColumn> columns, LyricLayoutBuilder.Result lyrics) {}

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
            var columns = placedColumnsIfFits(line, lyricMeasurement);

            if (columns != null) {
                var edges = new LyricLayoutBuilder.LineEdges(
                    LyricLayoutBuilder.EnteringMark.NONE,
                    new LineCrossingLimits(new StaffHeader(line.getRunningKey()).rightEdgeXSs(), widthSs));
                var lyrics = LyricLayoutBuilder.build(columns, lyricMeasurement.metrics().widths(), edges);
                fittedLines.add(new FittedLine(widthSs, line, columns, lyrics));
            }
        }

        assertThat(fittedLines)
            .as("the range holds widths that fit and widths that do not")
            .isNotEmpty()
            .hasSizeLessThan(widthsSs.length);

        return fittedLines;
    }
}
