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

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.NullGuards.assertNonNull;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.editableLine;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.barTypes;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.doubleBarline;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatLeftRight;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * {@link Ending#spanning}: which ranges of a line hold an ending, per the class invariant on
 * {@link Ending}, and the reason it gives for each range it refuses — including the section rule,
 * which reads the song across lines, and the rule that no bar follows the end bar. And the sweep
 * every edit runs through {@link Ending#outcomeFor}: an ending whose single barline is deleted moves
 * to the nearest note or rest of its bracket, an edit that would leave an attached ending ill formed
 * removes it and reports the reason, and every other edit keeps it, with {@link Ending#spanning}
 * still accepting the kept ending's range afterward. Also which bar is
 * an ending's end bar ({@link Ending#getEndBar}), and which elements an ending over a selection
 * covers ({@link Ending#spanningContentOf}).
 */
class EndingTest extends UnitTest {

    private static final Spanning.Refused<Ending> NOT_VALID = refusal(
        ChangeReason.General.ENDING_NOT_VALID, Spanning.Cause.RANGE);
    private static final Spanning.Refused<Ending> OVERLAPS_ENDING = refusal(
        ChangeReason.General.ENDING_OVERLAP, Spanning.Cause.OTHER_SPAN);
    private static final Spanning.Refused<Ending> NO_OPEN_SECTION = refusal(
        ChangeReason.General.ENDING_NO_OPEN_SECTION, Spanning.Cause.RANGE);
    private static final Spanning.Refused<Ending> SPLIT_NOT_RIGHT_REPEAT = refusal(
        ChangeReason.General.ENDING_SPLIT_NOT_RIGHT_REPEAT, Spanning.Cause.RANGE);
    private static final Spanning.Refused<Ending> BAR_AFTER_END = refusal(
        ChangeReason.General.ENDING_BAR_AFTER_END, Spanning.Cause.RANGE);

    private static Spanning.Refused<Ending> refusal(ChangeReason reason, Spanning.Cause cause) {
        return new Spanning.Refused<>(reason, cause, ChangeHeading.ENDINGS_REMOVED);
    }

    /** What an ending may end on, besides a note or a rest: the bars that end a section. */
    private static final Set<ElementType> ENDING_TERMINAL_BARS = EnumSet.of(
        ElementType.SINGLE_BARLINE,
        ElementType.DOUBLE_BARLINE,
        ElementType.FINAL_DOUBLE_BARLINE,
        ElementType.REPEAT_LEFT);

    /** A line holding one well-formed, attached ending, on the song that line belongs to. */
    private record Fixture(Song song, Line line, Ending ending) {}

    /** Builds {@code range} of {@code line} into an ending, asserts it is accepted, and attaches
     * it to {@code line}. */
    private static Ending attachEnding(Line line, ElementRange range) {
        var ending = endingOver(line, range);
        ending.addTo();
        return ending;
    }

    /**
     * Appends a well-formed ending to {@code line}: {@code anchor}, {@code split}, one note in
     * the second bracket, and {@code end}. Returns the range it occupies. Not attached — the
     * caller decides whether the candidate this describes should be.
     */
    private static ElementRange addEnding(
        Line line, StaffElement anchor, StaffElement split, StaffElement end
    ) {
        var anchorIndex = line.elementCount();
        line.addElement(anchor);
        line.addElement(split);
        line.addElement(crotchet());
        line.addElement(end);
        return new ElementRange(anchorIndex, line.elementCount() - 1);
    }

    /**
     * A freshly built line, and the candidate range {@code arrange} builds on it, which holds an
     * ending.
     *
     * @param description the case, as the test's display name
     * @param newLine     builds an empty line of a real song, with any earlier lines the case
     *                    needs
     * @param arrange     builds the line's elements, including any ending already on it, and
     *                    returns the candidate range to test
     */
    private record AcceptedCase(String description, Supplier<Line> newLine, Function<Line, ElementRange> arrange) {

        /** A case on a line with no line before it. */
        AcceptedCase(String description, Function<Line, ElementRange> arrange) {
            this(description, () -> editableLine(), arrange);
        }
    }

    /**
     * A freshly built line, and the candidate range {@code arrange} builds on it, which holds no
     * ending.
     *
     * @param description the case, as the test's display name
     * @param newLine     builds an empty line of a real song, with any earlier lines the case
     *                    needs
     * @param arrange     builds the line's elements, including any ending already on it, and
     *                    returns the candidate range to test
     * @param refusal     what {@link Ending#spanning} answers for the candidate range
     */
    private record RefusedCase(
        String description,
        Supplier<Line> newLine,
        Function<Line, ElementRange> arrange,
        Spanning.Refused<Ending> refusal
    ) {

        /** A case on a line with no line before it. */
        RefusedCase(String description, Function<Line, ElementRange> arrange, Spanning.Refused<Ending> refusal) {
            this(description, () -> editableLine(), arrange, refusal);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedCases")
    void testSpanningAcceptsAnEndingOverAWellFormedRange(AcceptedCase testCase) {
        var line = testCase.newLine().get();
        var span = arranged(line, testCase.arrange());

        assertThat(Ending.spanning(line, span)).isInstanceOf(Spanning.Spanned.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedCases")
    void testSpanningNamesTheReasonAndCauseItRefusesTheRange(RefusedCase testCase) {
        var line = testCase.newLine().get();
        var span = arranged(line, testCase.arrange());

        assertThat(Ending.spanning(line, span)).isEqualTo(testCase.refusal());
    }

    /**
     * A selection, and the ending over it.
     *
     * @param description the selection, as the test's display name
     * @param notation    the one line the selection is on
     * @param selected    the selected elements
     * @param ending      the range the ending covers, or {@code null} when it is refused as not valid
     */
    private record EndingSelectionCase(
        String description,
        String notation,
        ElementRange selected,
        @Nullable ElementRange ending
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("endingSelectionCases")
    void testAnEndingOverASelectionCoversItsContentFromTheOpeningBarToTheFinalBar(EndingSelectionCase testCase) {
        var line = compactSong(Key.NO_ACCIDENTALS, testCase.notation()).getLine(0);
        var answer = Ending.spanningContentOf(line, testCase.selected());
        var covered = testCase.ending();

        if (covered == null) {
            assertThat(answer).isEqualTo(NOT_VALID);
            return;
        }

        assertThat(answer).isInstanceOf(Spanning.Spanned.class);

        var ending = ((Spanning.Spanned<Ending>) answer).span();

        assertThat(ending.getAnchorElement()).isSameAs(line.getElement(covered.begin()));
        assertThat(ending.getEndElement()).isSameAs(line.getElement(covered.end()));
    }

    static Stream<EndingSelectionCase> endingSelectionCases() {
        return Stream.of(
            new EndingSelectionCase("a selection that stops just before the final bar reaches it",
                "3 :| 3 F", new ElementRange(0, 2), new ElementRange(0, 3)),
            new EndingSelectionCase("a selection that stops elsewhere ends there",
                "3 :| 3 3 F", new ElementRange(0, 2), new ElementRange(0, 2)),
            new EndingSelectionCase("a selection that starts on the note after a single barline starts on the barline",
                "3 | 3 :| 3", new ElementRange(2, 4), new ElementRange(1, 4)),
            new EndingSelectionCase("a single note holds no right repeat to split an ending",
                "3", ElementRange.single(0), null),
            new EndingSelectionCase("a selection that stops on a breath mark before a single barline",
                "3 :| 3 B | 3", new ElementRange(0, 3), new ElementRange(0, 2)),
            new EndingSelectionCase("a selection that stops on a note whose breath mark stands before the final bar",
                "3 :| 3 B F", new ElementRange(0, 2), new ElementRange(0, 4)),
            new EndingSelectionCase("a selection that stops on the breath mark before the final bar",
                "3 :| 3 B F", new ElementRange(0, 3), new ElementRange(0, 4)),
            new EndingSelectionCase("a selection that stops on a grace note",
                "3 :| 3 g4 3", new ElementRange(0, 3), new ElementRange(0, 2)),
            new EndingSelectionCase("a selection that stops on a key change",
                "3 :| 3 | K:ONE_FLAT 3", new ElementRange(0, 4), new ElementRange(0, 3)),
            new EndingSelectionCase("a selection that starts on a grace note",
                "3 g4 3 :| 3", new ElementRange(1, 4), new ElementRange(2, 4)),
            new EndingSelectionCase("a selection that starts on a key change behind a single barline",
                "3 | K:ONE_FLAT 3 :| 3", new ElementRange(2, 5), new ElementRange(1, 5)),
            new EndingSelectionCase("a selection that holds only a breath mark",
                "3 B 3", ElementRange.single(1), null),
            new EndingSelectionCase("a selection that holds only a grace note",
                "3 g4 3", ElementRange.single(1), null),
            new EndingSelectionCase("a selection that holds only a key change",
                "3 | K:ONE_FLAT 3", ElementRange.single(2), null)
        );
    }

    /**
     * @param end the ending's end element, a note or a rest
     * @param after what follows {@code end}
     * @param endBar the end bar, one of {@code after}; {@code null} when the ending has none
     */
    private record EndBarCase(
        String description, StaffElement end, List<StaffElement> after, @Nullable StaffElement endBar) {

        static EndBarCase reaching(
            StaffElement end, String description, StaffElement endBar, StaffElement... between) {
            return new EndBarCase(
                description, end, Stream.concat(Arrays.stream(between), Stream.of(endBar)).toList(), endBar);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<EndBarCase> endBarCases() {
        var found = Stream.<StaffElement>of(crotchet(), crotchetRest()).flatMap(end -> {
            var kind = end.getType().name();

            return Stream.of(
                EndBarCase.reaching(end, "a bar after the end " + kind, doubleBarline()),
                EndBarCase.reaching(
                    end, "a bar after the breath mark of the end " + kind, doubleBarline(), breathMark())
            );
        });
        var others = Stream.of(
            new EndBarCase("nothing after the end note", crotchet(), List.of(), null),
            new EndBarCase("a breath mark that ends the line", crotchet(), List.of(breathMark()), null),
            new EndBarCase("a note between the end note and the bar",
                crotchet(), List.of(crotchet(), doubleBarline()), null),
            new EndBarCase("a note between the breath mark and the bar",
                crotchet(), List.of(breathMark(), crotchet(), doubleBarline()), null),
            new EndBarCase("a grace note between the end note and the bar",
                crotchet(), List.of(graceQuaver(), doubleBarline()), null)
        );

        return Stream.concat(found, others);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endBarCases")
    void testTheEndBarOfAnEndNoteOrRestIsTheBarThatOnlyABreathMarkMaySeparateFromIt(EndBarCase testCase) {
        var line = editableLine();
        var after = testCase.after().toArray(StaffElement[]::new);
        var range = arranged(line, endingFollowedBy(testCase.end(), after));

        assertThat(endingOver(line, range).getEndBar()).isSameAs(testCase.endBar());
    }

    /** Runs {@code arrange} as a fixture builder does, outside any modification bracket. */
    private static ElementRange arranged(Line line, Function<Line, ElementRange> arrange) {
        var range = new AtomicReference<@Nullable ElementRange>();
        line.getSong().withoutMutationTracking(() -> range.set(arrange.apply(line)));

        return assertNonNull(range.get());
    }

    /** A fixture anchored on a note or a rest: anchor, a right repeat, content, an end note. */
    private static Consumer<Line> durationAnchorFixture(Supplier<StaffElement> anchor) {
        return line -> {
            line.addElement(anchor.get());
            line.addElement(repeatRight());
            line.addElement(crotchet());
            line.addElement(crotchet());
        };
    }

    /** A fixture anchored on a bar: anchor, content, a right repeat, content, an end note. */
    private static Consumer<Line> barAnchorFixture(Supplier<StaffElement> anchor) {
        return line -> {
            line.addElement(anchor.get());
            line.addElement(crotchet());
            line.addElement(repeatRight());
            line.addElement(crotchet());
            line.addElement(crotchet());
        };
    }

    /** Adapts a fixture that populates a whole line into an {@code arrange} whose candidate range is
     * that whole line. */
    private static Function<Line, ElementRange> wholeLine(Consumer<Line> populate) {
        return line -> {
            populate.accept(line);
            return wholeRangeOf(line);
        };
    }

    /**
     * A line holding an ending's elements — anchor, right repeat, one note, and the end — followed
     * by {@code after}, and the range of the ending alone.
     */
    private static Function<Line, ElementRange> endingFollowedBy(StaffElement end, StaffElement... after) {
        return line -> {
            var range = addEnding(line, crotchet(), repeatRight(), end);

            for (var element : after) {
                line.addElement(element);
            }

            return range;
        };
    }

    /**
     * Elements in front of a note or rest anchor, then a fixture anchored on it; the candidate
     * range runs from the anchor to the end of the line.
     */
    private static Function<Line, ElementRange> anchoredAfter(
        Supplier<StaffElement> anchor, List<Supplier<StaffElement>> inFront
    ) {
        return line -> {
            for (var element : inFront) {
                line.addElement(element.get());
            }

            var anchorIndex = line.elementCount();
            durationAnchorFixture(anchor).accept(line);

            return new ElementRange(anchorIndex, line.elementCount() - 1);
        };
    }

    /** The empty last line of a song whose earlier line is {@code earlierLine}, in compact notation. */
    private static Supplier<Line> lineAfter(String earlierLine) {
        return () -> editableLine(earlierLine);
    }

    /** The first line of a song whose second line is {@code laterLine}. */
    private static Supplier<Line> lineBefore(String laterLine) {
        return () -> compactSong(Key.NO_ACCIDENTALS, "", laterLine).getLine(0);
    }

    /** A line of a real song whose elements are {@code anchor} through {@code end}, in a song of one line. */
    private static Supplier<Line> lineOfEnding(StaffElement end) {
        return () -> buildSong(line -> addEnding(line.line(), crotchet(), repeatRight(), end)).getLine(0);
    }

    private static final Supplier<StaffElement> NOTE = StaffElementFactory::crotchet;

    static Stream<AcceptedCase> acceptedCases() {
        // The only bar an ending anchors on or opens behind; refusedCases holds every other bar.
        var barAnchors = Stream.of(ElementType.SINGLE_BARLINE)
            .map(type -> new AcceptedCase("a " + type + " anchor is accepted",
                wholeLine(barAnchorFixture(() -> bar(type)))));

        var barsInFront = Stream.of(ElementType.SINGLE_BARLINE)
            .map(type -> new AcceptedCase("a note anchor after a " + type + " is accepted",
                anchoredAfter(NOTE, List.of(() -> bar(type)))));

        var terminalEnds = barTypes()
            .filter(ENDING_TERMINAL_BARS::contains)
            .map(type -> new AcceptedCase("a " + type + " end is accepted",
                lineOfEnding(bar(type)), UnitTest::wholeRangeOf));

        var fixed = Stream.of(
            new AcceptedCase("a note anchor at the start of the line, with a note end as the second bracket's "
                + "content, is accepted",
                wholeLine(durationAnchorFixture(StaffElementFactory::crotchet))),
            new AcceptedCase("a rest anchor is accepted",
                wholeLine(durationAnchorFixture(StaffElementFactory::crotchetRest))),
            new AcceptedCase("a note anchor after a note is accepted",
                anchoredAfter(NOTE, List.of(NOTE))),
            new AcceptedCase("a rest end is the second bracket's content",
                lineOfEnding(crotchetRest()), UnitTest::wholeRangeOf),
            new AcceptedCase("an end note followed by a bar that is the last element of its line is accepted",
                endingFollowedBy(crotchet(), singleBarline())),
            new AcceptedCase("a bar at the start of the next line is not read",
                lineBefore("|"), endingFollowedBy(singleBarline())),
            new AcceptedCase("a split behind an opening repeat on an earlier line is accepted",
                lineAfter(":| |: 3"),
                line -> addEnding(line, crotchet(), repeatRight(), crotchet())),
            new AcceptedCase("a repeat opening between two endings gives the later one an open section",
                line -> {
                    attachEnding(line, addEnding(line, crotchet(), repeatRight(), crotchet()));
                    line.addElement(repeatLeft());
                    line.addElement(crotchet());
                    return addEnding(line, crotchet(), repeatRight(), crotchet());
                })
        );

        return Stream.of(fixed, barAnchors, barsInFront, terminalEnds).flatMap(stream -> stream);
    }

    static Stream<RefusedCase> refusedCases() {
        var barAnchors = barTypes()
            .filter(type -> type != ElementType.SINGLE_BARLINE)
            .map(type -> new RefusedCase("a " + type + " anchor is refused",
                wholeLine(barAnchorFixture(() -> bar(type))), NOT_VALID));

        var barsInFront = barTypes()
            .filter(type -> type != ElementType.SINGLE_BARLINE)
            .map(type -> new RefusedCase("a note anchor after a " + type + " is refused",
                anchoredAfter(NOTE, List.of(() -> bar(type))), NOT_VALID));

        var interiorBarsInFirstBracket = barTypes()
            .filter(type -> !type.closesRepeat())
            .map(type -> new RefusedCase("a " + type + " inside the first bracket is refused",
                wholeLine(line -> {
                    line.addElement(crotchet());
                    line.addElement(bar(type));
                    line.addElement(crotchet());
                    line.addElement(repeatRight());
                    line.addElement(crotchet());
                }),
                NOT_VALID));

        var interiorBarsInSecondBracket = barTypes()
            .map(type -> new RefusedCase("a " + type + " inside the second bracket is refused",
                wholeLine(line -> {
                    line.addElement(crotchet());
                    line.addElement(repeatRight());
                    line.addElement(crotchet());
                    line.addElement(bar(type));
                    line.addElement(crotchet());
                }),
                NOT_VALID));

        var nonTerminalEnds = barTypes()
            .filter(type -> !ENDING_TERMINAL_BARS.contains(type))
            .map(type -> new RefusedCase("a " + type + " end is refused",
                lineOfEnding(bar(type)), UnitTest::wholeRangeOf, NOT_VALID));

        var fixed = Stream.of(
            new RefusedCase("a rest anchor after a REPEAT_LEFT_RIGHT is refused",
                anchoredAfter(StaffElementFactory::crotchetRest, List.of(StaffElementFactory::repeatLeftRight)),
                NOT_VALID),
            new RefusedCase("a grace note end is refused",
                lineOfEnding(graceQuaver()), UnitTest::wholeRangeOf, NOT_VALID),

            new RefusedCase("no bar strictly inside closes a repeat, so there is no split",
                wholeLine(line -> {
                    line.addElement(crotchet());
                    line.addElement(crotchet());
                    line.addElement(crotchet());
                }),
                NOT_VALID),

            new RefusedCase("a REPEAT_LEFT_RIGHT split is refused with its own reason",
                wholeLine(line -> {
                    line.addElement(crotchet());
                    line.addElement(repeatLeftRight());
                    line.addElement(crotchet());
                    line.addElement(singleBarline());
                }),
                SPLIT_NOT_RIGHT_REPEAT),

            new RefusedCase("a bar directly after the end bar is refused",
                endingFollowedBy(singleBarline(), singleBarline()),
                BAR_AFTER_END),

            new RefusedCase("a bar after the bar that follows an end note is refused",
                endingFollowedBy(crotchet(), singleBarline(), singleBarline()),
                BAR_AFTER_END),

            new RefusedCase("a bar after the bar that follows an end note with a breath mark is refused",
                endingFollowedBy(crotchet(), breathMark(), singleBarline(), singleBarline()),
                BAR_AFTER_END),

            new RefusedCase("a split that a double barline stands behind has no open section",
                line -> {
                    line.addElement(doubleBarline());
                    line.addElement(crotchet());
                    return addEnding(line, crotchet(), repeatRight(), crotchet());
                },
                NO_OPEN_SECTION),

            new RefusedCase("a split behind a closing repeat on an earlier line has no open section",
                lineAfter(":| 3"),
                line -> addEnding(line, crotchet(), repeatRight(), crotchet()),
                NO_OPEN_SECTION),

            new RefusedCase("a candidate whose split crosses the earlier ending's split has no open section",
                line -> {
                    attachEnding(line, addEnding(line, crotchet(), repeatRight(), crotchet()));
                    line.addElement(crotchet());
                    return addEnding(line, crotchet(), repeatRight(), crotchet());
                },
                NO_OPEN_SECTION),

            new RefusedCase("a candidate overlapping an ending already on the line is refused",
                line -> {
                    var existingRange = addEnding(line, crotchet(), repeatRight(), crotchet());
                    attachEnding(line, existingRange);
                    return existingRange;
                },
                OVERLAPS_ENDING)
        );

        var pastNonContent = Stream.<Supplier<StaffElement>>of(
                StaffElementFactory::graceQuaver, () -> keyChange(Key.ONE_SHARP))
            .flatMap(nonContent -> {
                var type = nonContent.get().getType();

                return Stream.of(
                    new RefusedCase("a " + type + " between a DOUBLE_BARLINE and a note anchor does not hide the bar",
                        anchoredAfter(NOTE, List.of(StaffElementFactory::doubleBarline, nonContent)),
                        NOT_VALID),

                    new RefusedCase("a bracket that holds only a " + type + " holds no content",
                        wholeLine(line -> {
                            line.addElement(crotchet());
                            line.addElement(repeatRight());
                            line.addElement(nonContent.get());
                            line.addElement(doubleBarline());
                        }),
                        NOT_VALID),

                    new RefusedCase("a bar after the end bar, past a " + type + ", is refused",
                        endingFollowedBy(singleBarline(), nonContent.get(), singleBarline()),
                        BAR_AFTER_END));
            });

        return Stream.of(
                fixed, barAnchors, barsInFront, interiorBarsInFirstBracket, interiorBarsInSecondBracket,
                nonTerminalEnds, pastNonContent)
            .flatMap(stream -> stream);
    }

    /**
     * A fixture and an edit to apply to it that leaves its ending well formed.
     *
     * @param description  the case, as the test's display name
     * @param buildFixture builds a fresh line with one well-formed ending attached
     * @param edit         the edit to apply to the fixture's line, inside a modification bracket
     */
    private record KeepCase(String description, Supplier<Fixture> buildFixture, Consumer<Line> edit) {}

    /**
     * A fixture and an edit to apply to it that leaves its ending ill formed.
     *
     * @param description  the case, as the test's display name
     * @param buildFixture builds a fresh line with one well-formed ending attached
     * @param edit         the edit to apply to the fixture's line, inside a modification bracket
     * @param reason       the reason the ending is removed for
     */
    private record RemoveCase(
        String description, Supplier<Fixture> buildFixture, Consumer<Line> edit, ChangeReason reason
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("keepCases")
    void testAnEditThatLeavesTheEndingWellFormedKeepsItUnreportedAndSpanningStillAcceptsItsRange(KeepCase testCase) {
        var fixture = testCase.buildFixture().get();
        var song = fixture.song();
        var line = fixture.line();
        var ending = fixture.ending();

        ReportRecorder.whileRecording(song, reports -> {
            song.withModification(() -> testCase.edit().accept(line));

            assertThat(line.spanRegistry().getSpans()).contains(ending);
            assertThat(reports.reports()).as("a kept ending is not reported").isEmpty();
        });

        // spanning refuses a range that an ending on the line already covers, so the kept ending
        // comes off for the question
        var range = ending.range();

        song.withoutMutationTracking(ending::removeFrom);

        assertThat(Ending.spanning(line, range)).isInstanceOf(Spanning.Spanned.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removeCases")
    void testAnEditThatLeavesTheEndingIllFormedRemovesItAndReportsTheReason(RemoveCase testCase) {
        var fixture = testCase.buildFixture().get();
        var song = fixture.song();
        var line = fixture.line();
        var ending = fixture.ending();

        ReportRecorder.whileRecording(song, reports -> {
            song.withModification(() -> testCase.edit().accept(line));

            assertThat(line.spanRegistry().getSpans()).doesNotContain(ending);
            ReportedChanges.assertOnlyEntry(
                reports.reports(), ChangeHeading.ENDINGS_REMOVED, testCase.reason());
        });
    }

    /**
     * The deletion of one element that an ending starts or ends on.
     *
     * @param buildFixture builds a fresh line with one well-formed ending attached
     * @param deletedIndex the index of the element that is deleted
     * @param moved        the range of the ending afterwards
     */
    private record MoveCase(
        String description, Supplier<Fixture> buildFixture, int deletedIndex, ElementRange moved
    ) {}

    static Stream<MoveCase> moveCases() {
        return Stream.of(
            new MoveCase("an ending that started on the barline starts on the note behind it",
                () -> frontedFixture(singleBarline(), crotchet()),
                FRONTED_ANCHOR_INDEX, new ElementRange(1, 4)),

            new MoveCase("an ending that started on the barline starts on the rest behind a grace note",
                () -> fixtureOf(new ElementRange(1, 5),
                    crotchet(), singleBarline(), graceQuaver(), crotchetRest(), repeatRight(), crotchet()),
                1, new ElementRange(2, 4)),

            new MoveCase("an ending that ended on the barline ends on the note in front of it",
                () -> fixtureOf(new ElementRange(NOTE_A_INDEX, END_INDEX),
                    crotchet(), crotchet(), repeatRight(), crotchet(), singleBarline(), crotchet()),
                END_INDEX, new ElementRange(NOTE_A_INDEX, NOTE_Y_INDEX)),

            new MoveCase("an ending that ended on the barline ends on the note in front of a breath mark",
                () -> fixtureOf(new ElementRange(NOTE_A_INDEX, END_INDEX + 1),
                    crotchet(), crotchet(), repeatRight(), crotchet(), breathMark(), singleBarline(), crotchet()),
                END_INDEX + 1, new ElementRange(NOTE_A_INDEX, NOTE_Y_INDEX)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("moveCases")
    void testAnEndingWhoseSingleBarlineIsDeletedMovesUnreportedAndOneUndoPutsItBack(MoveCase testCase) {
        var fixture = testCase.buildFixture().get();
        var song = fixture.song();
        var line = fixture.line();
        var rangeBefore = fixture.ending().range();
        var before = SongReading.from(song);

        ReportRecorder.whileRecording(song, reports -> BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> line.removeRange(ElementRange.single(testCase.deletedIndex())));

            assertThat(line.spanRegistry().findEndings()).extracting(Ending::range).containsExactly(testCase.moved());
            assertThat(reports.reports()).as("a moved ending is not reported").isEmpty();

            recorder.edits().getFirst().undo();

            assertThat(line.spanRegistry().findEndings()).extracting(Ending::range).containsExactly(rangeBefore);
            assertThat(SongReading.from(song)).as("one undo restores the song").isEqualTo(before);
        }));
    }

    /** The fixture line {@code A X :| Y ||}, with the ending over all five elements. */
    private static final int NOTE_A_INDEX = 0;
    private static final int NOTE_X_INDEX = 1;
    private static final int SPLIT_INDEX = 2;
    private static final int NOTE_Y_INDEX = 3;
    private static final int END_INDEX = 4;

    /**
     * A real song of two lines, the first holding {@code elements} and the second empty, and an
     * ending attached to {@code endingRange} of the first. Mutation tracking is on, so an edit
     * runs inside {@link Song#withModification}.
     */
    private static Fixture fixtureOf(ElementRange endingRange, StaffElement... elements) {
        var song = buildSong(line -> Arrays.stream(elements).forEach(line::append), line -> { });
        var line = song.getLine(0);
        var ending = addWithoutTracking(song, () -> endingOver(line, endingRange));

        return new Fixture(song, line, ending);
    }

    private static Fixture noteAnchorFixture() {
        return fixtureOf(new ElementRange(NOTE_A_INDEX, END_INDEX),
            crotchet(), crotchet(), repeatRight(), crotchet(), doubleBarline());
    }

    /** The bar-anchor fixture {@code <anchor> X :| Y Z}, with the ending over all five. */
    private static Fixture barAnchoredEnding(StaffElement anchor) {
        return fixtureOf(new ElementRange(NOTE_A_INDEX, END_INDEX),
            anchor, crotchet(), repeatRight(), crotchet(), crotchet());
    }

    /** The note-anchor fixture whose first bracket holds only the anchor: {@code A :| X Y}. */
    private static final int SOLE_CONTENT_END_INDEX = 3;

    private static Fixture soleContentAnchorFixture() {
        return fixtureOf(new ElementRange(NOTE_A_INDEX, SOLE_CONTENT_END_INDEX),
            crotchet(), repeatRight(), crotchet(), crotchet());
    }

    /** The anchor's index in a {@link #frontedFixture} with one element in front of it. */
    private static final int FRONTED_ANCHOR_INDEX = 1;

    /** The anchor's index in a {@link #frontedFixture} with three elements in front of it. */
    private static final int THRICE_FRONTED_ANCHOR_INDEX = 3;

    /**
     * The line {@code <inFront...> <anchor> X :| Y ||}, with the ending from the anchor through
     * the end.
     */
    private static Fixture frontedFixture(StaffElement anchor, StaffElement... inFront) {
        var elements = Stream.concat(
                Arrays.stream(inFront),
                Stream.of(anchor, crotchet(), repeatRight(), crotchet(), doubleBarline()))
            .toArray(StaffElement[]::new);

        return fixtureOf(new ElementRange(inFront.length, elements.length - 1), elements);
    }

    static Stream<KeepCase> keepCases() {
        return Stream.of(
            new KeepCase("deleting a note that is not the bracket's only content keeps the ending",
                EndingTest::noteAnchorFixture,
                line -> line.removeRange(ElementRange.single(NOTE_X_INDEX))),

            new KeepCase("inserting a bar at the anchor's index keeps the ending",
                EndingTest::noteAnchorFixture,
                line -> line.addElement(NOTE_A_INDEX, singleBarline())),

            new KeepCase("inserting a note inside a bracket keeps the ending",
                EndingTest::noteAnchorFixture,
                line -> line.addElement(NOTE_X_INDEX, crotchet()))
        );
    }

    static Stream<RemoveCase> removeCases() {
        return Stream.of(
            new RemoveCase("deleting the anchor removes the ending",
                EndingTest::noteAnchorFixture,
                line -> line.removeRange(ElementRange.single(NOTE_A_INDEX)),
                ChangeReason.General.ENDPOINT_DELETED),

            new RemoveCase("deleting the end removes the ending",
                EndingTest::noteAnchorFixture,
                line -> line.removeRange(ElementRange.single(END_INDEX)),
                ChangeReason.General.ENDPOINT_DELETED),

            new RemoveCase("deleting a SINGLE_BARLINE anchor with the only note of the first bracket removes the ending",
                () -> frontedFixture(singleBarline(), crotchet()),
                line -> line.removeRange(new ElementRange(FRONTED_ANCHOR_INDEX, FRONTED_ANCHOR_INDEX + 1)),
                ChangeReason.General.ENDPOINT_DELETED),

            new RemoveCase("deleting a SINGLE_BARLINE anchor directly behind a repeat removes the ending",
                () -> frontedFixture(singleBarline(), crotchet(), repeatLeftRight()),
                line -> line.removeRange(ElementRange.single(FRONTED_ANCHOR_INDEX + 1)),
                ChangeReason.General.ENDPOINT_DELETED),

            new RemoveCase("deleting the split removes the ending",
                EndingTest::noteAnchorFixture,
                line -> line.removeRange(ElementRange.single(SPLIT_INDEX)),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("deleting the second bracket's only content removes the ending",
                EndingTest::noteAnchorFixture,
                line -> line.removeRange(ElementRange.single(NOTE_Y_INDEX)),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("inserting a bar at the end's index removes the ending",
                EndingTest::noteAnchorFixture,
                line -> line.addElement(END_INDEX, singleBarline()),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("replacing a bracket's content note with a bar removes the ending",
                EndingTest::noteAnchorFixture,
                line -> line.setElement(NOTE_X_INDEX, singleBarline()),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("replacing a SINGLE_BARLINE anchor with a DOUBLE_BARLINE removes the ending",
                () -> barAnchoredEnding(singleBarline()),
                line -> line.setElement(NOTE_A_INDEX, doubleBarline()),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("replacing the anchor that is the first bracket's only content with a bar removes the ending",
                EndingTest::soleContentAnchorFixture,
                line -> line.setElement(NOTE_A_INDEX, singleBarline()),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("inserting a REPEAT_RIGHT in front of a note anchor removes the ending",
                EndingTest::noteAnchorFixture,
                line -> line.addElement(NOTE_A_INDEX, repeatRight()),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("replacing the note in front of a note anchor with a DOUBLE_BARLINE removes the ending",
                () -> frontedFixture(crotchet(), crotchet()),
                line -> line.setElement(FRONTED_ANCHOR_INDEX - 1, doubleBarline()),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("deleting the only note between a REPEAT_LEFT and a note anchor removes the ending",
                () -> frontedFixture(crotchet(), crotchet(), repeatLeft(), crotchet()),
                line -> line.removeRange(ElementRange.single(THRICE_FRONTED_ANCHOR_INDEX - 1)),
                ChangeReason.General.ENDING_NOT_VALID),

            new RemoveCase("replacing a SINGLE_BARLINE anchor after a REPEAT_LEFT_RIGHT with a note removes the ending",
                () -> frontedFixture(singleBarline(), repeatLeftRight()),
                line -> line.setElement(FRONTED_ANCHOR_INDEX, crotchet()),
                ChangeReason.General.ENDING_NOT_VALID)
        );
    }
}
