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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static songscribe.dom.SongFactory.DOTTED_BEAT_TEMPO;
import static songscribe.dom.SongFactory.EMPTY_LINE;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineOfNotation;
import static songscribe.dom.SpanFactory.DUPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.dupletOver;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.ratioOf;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.doubleBarline;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * What {@link PasteSpanReconciliation} promises, as the paste runs it, by two rules.
 *
 * <p>The straddle rule ({@link PasteSpanReconciliation#reconcile}): a destination span that the
 * paste lands inside of is removed or kept by its kind, and the fragment's spans of the kinds
 * that decides are dropped.
 *
 * <p>The target rule ({@link PasteSpanReconciliation#settle}): every pasted span is judged by its
 * kind's own rule against the line as the paste leaves it. An accepted span is added as the one
 * its rule built, carrying the pasted span's user state, and a refused one is not added and is
 * reported with the rule's reason.
 *
 * <p>Both run through {@link FragmentPaste#land}, inside the modification bracket a paste runs
 * in, so what is asserted is what the song holds and what the paste reports.
 *
 * <p>The tables of both rules are pinned to the kinds {@link Span} permits, so a new kind fails a
 * test until a row says what each rule does with it.
 */
class PasteSpanReconciliationTest extends UnitTest {

    private static final UserOffset USER_OFFSET = new UserOffset(new Ss(0.25), new Ss(-1.5));

    /** The notation of a line that holds the shape an ending covers whole. */
    private static final String ENDING_LINE = "6 :| 6 |";

    private static final String QUAVER_TOKEN = "Q";
    private static final String TWO_QUAVERS = "Q Q";
    private static final String THREE_QUAVERS = "Q Q Q";
    private static final String FOUR_QUAVERS = "Q Q Q Q";

    /** The index a fragment lands at inside a destination span that covers the whole line. */
    private static final int STRADDLE_INDEX = 2;

    /** In {@link #FOUR_QUAVERS}. */
    private static final ElementRange FIRST_TWO_NOTES = new ElementRange(0, 1);

    /** In {@link #FOUR_QUAVERS}. */
    private static final ElementRange LAST_TWO_NOTES = new ElementRange(2, 3);

    private static final int FIRST_LINE = 0;

    /** What a paste does with the destination's span that it lands inside of. */
    private enum DestinationFate { REMOVED, KEPT }

    /** What a paste does with the fragment's span. */
    private enum FragmentFate { ADDED, DROPPED }

    /**
     * A destination span that a paste lands inside of, and a span of the fragment pasted into it.
     *
     * @param description     the case, as the test's display name
     * @param destinationKind the kind of the destination's span
     * @param notation        the compact notation of the line both spans cover in full
     * @param destinationSpan builds the destination's span over the whole of a line
     * @param fragmentSpan    builds the fragment's span over the whole of a line
     * @param destinationFate what happens to the destination's span
     * @param fragmentFate    what happens to the fragment's span
     */
    private record StraddleCase(
        String description,
        Class<?> destinationKind,
        String notation,
        Function<Line, Span<?>> destinationSpan,
        Function<Line, Span<?>> fragmentSpan,
        DestinationFate destinationFate,
        FragmentFate fragmentFate
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("straddleCases")
    void testAStraddledSpanAndTheFragmentsSpanStayOrGoByKindAndEachLossHasItsReason(StraddleCase testCase) {
        var destination = lineOfNotation(testCase.notation());
        var destinationSpan = testCase.destinationSpan().apply(destination);
        addInEdit(destination.getSong(), () -> destinationSpan);

        var source = lineOfNotation(testCase.notation());
        addInEdit(source.getSong(), () -> testCase.fragmentSpan().apply(source));

        var pasted = paste(
            FragmentPasteFactory.captured(source, wholeRangeOf(source)), destination, STRADDLE_INDEX);

        var reasons = new ArrayList<ChangeReason>();
        var destinationKept = testCase.destinationFate() == DestinationFate.KEPT;
        var fragmentAdded = testCase.fragmentFate() == FragmentFate.ADDED;

        if (!destinationKept) {
            reasons.add(ChangeReason.General.PASTE_STRADDLED);
        }

        if (!fragmentAdded) {
            reasons.add(ChangeReason.General.PASTE_FRAGMENT_DROPPED);
        }

        assertThat(pasted.spansOnLine().stream().filter(span -> span == destinationSpan))
            .hasSize(destinationKept ? 1 : 0);
        assertThat(pasted.spansOnLine().stream().filter(span -> span != destinationSpan))
            .hasSize(fragmentAdded ? 1 : 0);
        assertThat(pasted.reports())
            .extracting(ReportedChange::reason)
            .containsExactlyInAnyOrderElementsOf(reasons);
    }

    @Test
    void testNotesPastedInsideAnEndingLeaveItOnTheLine() {
        var destination = lineOfNotation(ENDING_LINE);
        var destinationEnding = endingOver(destination, wholeRangeOf(destination));
        addInEdit(destination.getSong(), () -> destinationEnding);
        var source = lineOfNotation(THREE_QUAVERS);

        var reports = FragmentPasteFactory.land(
            FragmentPasteFactory.readyPaste(
                FragmentPasteFactory.captured(source, wholeRangeOf(source)), destination, 1),
            destination);

        assertThat(destination.spanRegistry().getSpans()).containsExactly(destinationEnding);
        assertThat(reports).isEmpty();
    }

    @Test
    void testAnEndingPastedInsideAnEndingTakesBothOffTheLineAndEachHasItsReason() {
        var destination = lineOfNotation(ENDING_LINE);
        addInEdit(destination.getSong(), () -> endingOver(destination, wholeRangeOf(destination)));
        var source = lineOfNotation(ENDING_LINE);
        addInEdit(source.getSong(), () -> endingOver(source, wholeRangeOf(source)));

        var pasted = paste(
            FragmentPasteFactory.captured(source, wholeRangeOf(source)), destination, STRADDLE_INDEX);

        assertThat(pasted.spansOnLine()).isEmpty();
        assertThat(pasted.reports())
            .extracting(ReportedChange::heading, ReportedChange::reason)
            .containsExactlyInAnyOrder(
                tuple(ChangeHeading.ENDINGS_REMOVED, ChangeReason.General.ENDING_NOT_VALID),
                tuple(ChangeHeading.ENDINGS_REMOVED, ChangeReason.General.PASTE_FRAGMENT_DROPPED));
    }

    @ParameterizedTest
    @EnumSource(Hairpin.Kind.class)
    void testACrescendoAndADiminuendoPastedTogetherIntoAHairpinReplaceIt(Hairpin.Kind destinationKind) {
        var destination = lineOfNotation(FOUR_QUAVERS);
        var destinationHairpin = hairpin(destination, destinationKind);
        addInEdit(destination.getSong(), () -> destinationHairpin);
        var source = lineOfNotation(FOUR_QUAVERS);
        addInEdit(source.getSong(), () -> hairpinOver(source, Hairpin.Kind.CRESCENDO, FIRST_TWO_NOTES));
        addInEdit(source.getSong(), () -> hairpinOver(source, Hairpin.Kind.DIMINUENDO, LAST_TWO_NOTES));

        var pasted = paste(
            FragmentPasteFactory.captured(source, wholeRangeOf(source)), destination, STRADDLE_INDEX);

        assertThat(pasted.spansOnLine().stream().filter(span -> span == destinationHairpin)).isEmpty();
        assertThat(pasted.spansOnLine().stream()
            .sorted(Comparator.comparingInt(Span::requireAnchorElementIndex))
            .map(span -> ((Hairpin) span).getKind()))
            .containsExactly(Hairpin.Kind.CRESCENDO, Hairpin.Kind.DIMINUENDO);
        assertThat(pasted.reports())
            .extracting(ReportedChange::reason)
            .containsExactly(ChangeReason.General.PASTE_STRADDLED);
    }

    /**
     * An ending has no row, because the straddle rule does not remove one: the tests above show when
     * it stays and when its own rule removes it.
     */
    @Test
    void testTheStraddleTableAndTheEndingTestsCoverEveryKindOfSpan() {
        assertThat(Stream.concat(
            straddleCases().<Class<?>>map(StraddleCase::destinationKind).distinct(), Stream.of(Ending.class)))
            .containsExactlyInAnyOrder(Span.class.getPermittedSubclasses());
    }

    static Stream<StraddleCase> straddleCases() {
        var oppositeHairpins = Stream.of(Hairpin.Kind.values())
            .map(destinationKind -> new StraddleCase(
                "a straddled " + destinationKind + " is removed for a fragment " + destinationKind.opposite(),
                Hairpin.class, FOUR_QUAVERS, line -> hairpin(line, destinationKind),
                line -> hairpin(line, destinationKind.opposite()),
                DestinationFate.REMOVED, FragmentFate.ADDED));
        var sameHairpins = Stream.of(Hairpin.Kind.values())
            .map(kind -> new StraddleCase(
                "a straddled " + kind + " is kept and the fragment's " + kind + " is dropped",
                Hairpin.class, FOUR_QUAVERS, line -> hairpin(line, kind), line -> hairpin(line, kind),
                DestinationFate.KEPT, FragmentFate.DROPPED));
        var others = Stream.of(
            new StraddleCase("a straddled tuplet is removed and the fragment's tuplets are dropped",
                Tuplet.class, THREE_QUAVERS, PasteSpanReconciliationTest::tuplet, PasteSpanReconciliationTest::tuplet,
                DestinationFate.REMOVED, FragmentFate.DROPPED),
            new StraddleCase("a straddled beam is removed and the fragment's beams are dropped",
                Beam.class, FOUR_QUAVERS, line -> beamOver(line, wholeRangeOf(line)),
                line -> beamOver(line, wholeRangeOf(line)),
                DestinationFate.REMOVED, FragmentFate.DROPPED),
            new StraddleCase("a straddled trill is removed and the fragment's trill is kept",
                Trill.class, FOUR_QUAVERS, line -> trillOver(line, wholeRangeOf(line)),
                line -> trillOver(line, wholeRangeOf(line)),
                DestinationFate.REMOVED, FragmentFate.ADDED),
            new StraddleCase("a straddled tuplet does not drop the fragment's beam",
                Tuplet.class, THREE_QUAVERS, PasteSpanReconciliationTest::tuplet,
                line -> beamOver(line, wholeRangeOf(line)),
                DestinationFate.REMOVED, FragmentFate.ADDED));

        return Stream.of(others, oppositeHairpins, sameHairpins).flatMap(cases -> cases);
    }

    /**
     * A span the target rule accepts, copied from a source line and pasted onto an empty line.
     *
     * @param description the case, as the test's display name
     * @param kind        the kind of the span
     * @param notation    the compact notation of the source line, which the span covers in full
     * @param span        builds the span over the whole of a line
     */
    private record AcceptedCase(
        String description,
        Class<?> kind,
        String notation,
        Function<Line, Span<?>> span
    ) {}

    /** What a paste of one span left in the song, with the fragment span it pasted. */
    private record Pasted(Span<?> fragmentSpan, List<Span<?>> spansOnLine, List<ReportedChange> reports) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedCases")
    void testAnAcceptedSpanIsAddedAsANewSpanCarryingItsUserOffsetsAndNothingIsReported(AcceptedCase testCase) {
        var pasted = pasteOntoEmptyLine(testCase);

        assertThat(pasted.reports()).isEmpty();
        assertThat(pasted.spansOnLine()).singleElement()
            .isInstanceOf(testCase.kind())
            .isNotSameAs(pasted.fragmentSpan())
            .satisfies(span -> assertThat(span.getUserOffset()).isEqualTo(USER_OFFSET));
    }

    @ParameterizedTest
    @EnumSource(Hairpin.Kind.class)
    void testAPastedHairpinKeepsItsDirection(Hairpin.Kind kind) {
        var pasted = pasteOntoEmptyLine(hairpinCase(kind));

        assertThat(pasted.spansOnLine()).singleElement()
            .isInstanceOfSatisfying(Hairpin.class, hairpin -> assertThat(hairpin.getKind()).isEqualTo(kind));
    }

    @Test
    void testAPastedTupletKeepsItsOwnRatio() {
        var pasted = pasteOntoEmptyLine(new AcceptedCase("a duplet", Tuplet.class, TWO_QUAVERS,
            line -> dupletOver(line, wholeRangeOf(line), NoteValue.EIGHTH)));

        assertThat(pasted.spansOnLine()).singleElement().isInstanceOfSatisfying(Tuplet.class, tuplet -> {
            assertThat(tuplet.getGrade()).isEqualTo(TupletGrade.DUPLET);
            assertThat(tuplet.getRatio()).isEqualTo(ratioOf(DUPLET_NORMAL_NOTES, NoteValue.EIGHTH));
        });
        assertThat(pasted.reports()).isEmpty();
    }

    @Test
    void testTheAcceptedCasesCoverEveryKindOfSpan() {
        assertThat(acceptedCases().map(AcceptedCase::kind).distinct())
            .containsExactlyInAnyOrder(Span.class.getPermittedSubclasses());
    }

    static Stream<AcceptedCase> acceptedCases() {
        return Stream.concat(
            Stream.of(
                new AcceptedCase("an ending onto an empty line", Ending.class, ENDING_LINE,
                    line -> endingOver(line, wholeRangeOf(line))),
                new AcceptedCase("a tuplet of three quavers", Tuplet.class, THREE_QUAVERS,
                    PasteSpanReconciliationTest::tuplet),
                new AcceptedCase("a beam", Beam.class, THREE_QUAVERS, line -> beamOver(line, wholeRangeOf(line))),
                new AcceptedCase("a trill", Trill.class, THREE_QUAVERS, line -> trillOver(line, wholeRangeOf(line)))),
            Stream.of(Hairpin.Kind.values()).map(PasteSpanReconciliationTest::hairpinCase));
    }

    private static AcceptedCase hairpinCase(Hairpin.Kind kind) {
        return new AcceptedCase("a " + kind, Hairpin.class, THREE_QUAVERS, line -> hairpin(line, kind));
    }

    /** The paste of one case's span, with the user offsets it carries, onto an empty line. */
    private static Pasted pasteOntoEmptyLine(AcceptedCase testCase) {
        var source = lineOfNotation(testCase.notation());
        var span = testCase.span().apply(source);
        span.setUserOffset(USER_OFFSET);
        addInEdit(source.getSong(), () -> span);

        var destination = lineOfNotation(EMPTY_LINE);

        return paste(FragmentPasteFactory.captured(source, wholeRangeOf(source)), destination, 0);
    }

    /**
     * An ending pasted into a destination that refuses it.
     *
     * @param description the case, as the test's display name
     * @param elements    the elements of the destination line
     * @param insertIndex where on the destination the fragment lands
     * @param refusal     the reason the destination refuses the ending
     */
    private record RefusedEndingCase(
        String description,
        Supplier<List<StaffElement>> elements,
        ToIntFunction<Line> insertIndex,
        ChangeReason refusal
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedEndingCases")
    void testAnEndingTheDestinationRefusesIsNotAddedAndIsReportedWithTheRulesReason(RefusedEndingCase testCase) {
        var source = lineOfNotation(ENDING_LINE);
        addInEdit(source.getSong(), () -> endingOver(source, wholeRangeOf(source)));

        var elements = testCase.elements().get();
        var destination = buildSong(
            line -> {
                line.line().setKey(Key.NO_ACCIDENTALS);
                elements.forEach(line::append);
            },
            line -> { },
            line -> { }
        ).getLine(FIRST_LINE);

        var pasted = paste(
            FragmentPasteFactory.captured(source, wholeRangeOf(source)),
            destination,
            testCase.insertIndex().applyAsInt(destination));

        assertThat(pasted.spansOnLine()).isEmpty();
        assertThat(pasted.reports()).singleElement().satisfies(report -> {
            assertThat(report.heading()).isEqualTo(ChangeHeading.ENDINGS_REMOVED);
            assertThat(report.reason()).isEqualTo(testCase.refusal());
        });
    }

    static Stream<RefusedEndingCase> refusedEndingCases() {
        return Stream.of(
            new RefusedEndingCase("after a double barline, its anchor is refused",
                () -> List.of(crotchet(), doubleBarline()), Line::elementCount,
                ChangeReason.General.ENDING_NOT_VALID),
            new RefusedEndingCase("in front of a barline, its end bar is refused",
                () -> List.of(crotchet(), singleBarline()), line -> line.elementCount() - 1,
                ChangeReason.General.ENDING_BAR_AFTER_END)
        );
    }

    private static final ElementRange FIRST_TRIPLET = new ElementRange(0, 2);
    private static final ElementRange SECOND_TRIPLET = new ElementRange(3, 5);

    /**
     * {@code length} quavers of a one-line song, the one at {@code markedIndex} carrying a tempo
     * change. A triplet over that quaver can only come from an older file.
     */
    private static Line quaversWithTempoChangeAt(int length, int markedIndex) {
        var line = lineOfNotation(String.join(" ", Collections.nCopies(length, QUAVER_TOKEN)));

        line.getSong().withModification(() -> line.write(
            line.getElement(markedIndex), new ElementWrite.PutAttachment(new TempoChangeAttachment(DOTTED_BEAT_TEMPO))));

        return line;
    }

    private static void addTriplet(Line source, ElementRange range) {
        addInEdit(source.getSong(), () -> tripletOver(source, range, NoteValue.EIGHTH));
    }

    private static void assertOnlyTheMetronomeMarkIsReported(List<ReportedChange> reports) {
        assertThat(reports).containsExactly(new ReportedChange(
            ChangeHeading.TUPLETS_REMOVED,
            TupletValidator.Reason.METRONOME_MARK,
            new LineRange(FIRST_LINE, FIRST_LINE)));
    }

    @Test
    void testEverySpanOfAFragmentIsEitherAddedOrReportedNeverBoth() {
        var source = quaversWithTempoChangeAt(SECOND_TRIPLET.end() + 1, SECOND_TRIPLET.end());
        addTriplet(source, FIRST_TRIPLET);
        addTriplet(source, SECOND_TRIPLET);
        var captured = new ElementRange(FIRST_TRIPLET.begin(), SECOND_TRIPLET.end());

        var pasted = paste(FragmentPasteFactory.captured(source, captured), lineOfNotation(EMPTY_LINE), 0);

        assertThat(pasted.spansOnLine()).singleElement().isInstanceOfSatisfying(Tuplet.class, tuplet ->
            assertThat(tuplet.range()).isEqualTo(FIRST_TRIPLET));
        assertOnlyTheMetronomeMarkIsReported(pasted.reports());
    }

    private static Tuplet tuplet(Line line) {
        return tripletOver(line, wholeRangeOf(line), NoteValue.EIGHTH);
    }

    private static Hairpin hairpin(Line line, Hairpin.Kind kind) {
        return hairpinOver(line, kind, wholeRangeOf(line));
    }

    /**
     * Pastes {@code fragment} at {@code insertIndex} of {@code destination}, as the paste does:
     * inside a modification bracket, reduced for the key running there.
     *
     * @return the spans the destination holds afterwards, and what the paste reported
     */
    private static Pasted paste(Fragment fragment, Line destination, int insertIndex) {
        var fragmentSpan = fragment.spans().getFirst();
        var reports = FragmentPasteFactory.land(
            FragmentPasteFactory.readyPaste(fragment, destination, insertIndex), destination);

        return new Pasted(fragmentSpan, List.copyOf(destination.spanRegistry().getSpans()), reports);
    }
}
