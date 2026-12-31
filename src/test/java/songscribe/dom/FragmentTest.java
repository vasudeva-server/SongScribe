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
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.StaffElementRun.InsertionTarget;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.EMPTY_LINE;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.lineOfNotation;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.trillOver;

/**
 * What a {@link Fragment} holds and does.
 *
 * <p>{@link Fragment#capture} copies a range of a line: a span goes with it only when both its
 * ends are inside, and a tie or a glissando only when the note it leads to is. A line start never goes
 * with it. Every paste lands fresh objects, so one capture can be pasted again and again.
 *
 * <p>A fragment carries its own key changes, so the same content can change the key in one place
 * and restate it in another. A paste leaves out a key change that restates the running key.
 */
class FragmentTest extends UnitTest {

    /** A key that the fragment's key change does change. */
    private static final Key DESTINATION_KEY = Key.NO_ACCIDENTALS;

    /** The key a fragment's own key change establishes when it is meant to be a real change. */
    private static final Key FRAGMENT_KEY = Key.TWO_SHARPS;

    private static final String FOUR_QUAVERS = "Q Q Q Q";

    private static final String BREATH_MARK_LINE = "6 B 6";

    /** The line a paste lands on where it must not be at the start of the song. */
    private static final int DESTINATION_LINE = 1;

    /** The span the capture cases hold: the middle two of {@link #FOUR_QUAVERS}. */
    private static final ElementRange CAPTURED_SPAN = new ElementRange(1, 2);

    /** The first index of {@link #endingFragment}: the note the ending is anchored on. */
    private static final int ENDING_ANCHOR_INDEX = 0;

    /** The index of the barline that ends the ending, in front of the key change. */
    private static final int ENDING_END_INDEX = 3;

    /** The compact notation of a barline that goes with a key change that restates the key. */
    private static final String BARE_BARLINE = "|";

    /** The compact notation of a barline that stays when a key change that restates the key goes. */
    private static final String ANNOTATED_BARLINE = "|a";

    /** The index of the key change, behind the barline that ends the ending. */
    private static final int KEY_CHANGE_INDEX = 4;

    /**
     * A fragment that starts with a barline, holds two repeated sections that each take an ending,
     * and ends in a key change that restates {@link #FRAGMENT_KEY}.
     */
    private static final String LEADING_BAR_NOTATION =
        "| 6 :| 6 | 6 |: 6 | 6 :| 6 | K:" + FRAGMENT_KEY.name() + " 6";

    /** In {@link #LEADING_BAR_NOTATION}, the barline that stands first: the first ending's anchor. */
    private static final int LEADING_BAR_INDEX = 0;

    /** In {@link #LEADING_BAR_NOTATION}, the note behind the leading barline. */
    private static final int FIRST_NOTE_INDEX = 1;

    /** In {@link #LEADING_BAR_NOTATION}, the barline the first ending ends on. */
    private static final int FIRST_ENDING_END_INDEX = 4;

    /** In {@link #LEADING_BAR_NOTATION}, the barline the second ending is anchored on. */
    private static final int SECOND_ENDING_ANCHOR_INDEX = 8;

    /**
     * In {@link #LEADING_BAR_NOTATION}, the barline in front of the redundant key change, which
     * the second ending ends on.
     */
    private static final int PAIR_BARLINE_INDEX = 12;

    /** In {@link #LEADING_BAR_NOTATION}, the redundant key change. */
    private static final int PAIR_KEY_CHANGE_INDEX = 13;

    /** A line of {@link #FOUR_QUAVERS} holding a trill over {@link #CAPTURED_SPAN}. */
    private static Line quaversWithTrill() {
        var line = lineOfNotation(FOUR_QUAVERS);

        addInEdit(line.getSong(), () -> trillOver(line, CAPTURED_SPAN));

        return line;
    }

    /**
     * A fragment of {@code note, repeat, note, barline, key change, note}, with an ending over the
     * first four and a trill over the first note. It is what {@link Fragment#capture} produces for
     * the whole of a line whose key change, to {@link #FRAGMENT_KEY}, stands behind the barline that
     * ends the ending.
     *
     * @param endBarline the compact notation of the barline that ends the ending
     */
    private static Fragment endingFragment(String endBarline) {
        var song = compactSong(
            Key.NO_ACCIDENTALS, "6 :| 6 " + endBarline + " K:" + FRAGMENT_KEY.name() + " 6", EMPTY_LINE, EMPTY_LINE);
        var line = song.getLine(0);

        addInEdit(song, () -> endingOver(line, new ElementRange(ENDING_ANCHOR_INDEX, ENDING_END_INDEX)));
        addInEdit(song, () -> trillOver(line, ElementRange.single(ENDING_ANCHOR_INDEX)));

        return FragmentPasteFactory.captured(line, wholeRangeOf(line));
    }

    /**
     * A range of {@link #quaversWithTrill}'s line, and what capturing it makes of the trill.
     *
     * @param description the case, as the test's display name
     * @param range       the range captured
     */
    private record RangeCase(String description, ElementRange range) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("rangesHoldingBothEnds")
    void testASpanWithBothEndsInTheRangeIsCapturedOntoTheClones(RangeCase testCase) {
        var line = quaversWithTrill();

        var fragment = FragmentPasteFactory.captured(line, testCase.range());
        var firstIndex = CAPTURED_SPAN.begin() - testCase.range().begin();
        var lastIndex = CAPTURED_SPAN.end() - testCase.range().begin();

        assertThat(fragment.spans()).singleElement().satisfies(span -> {
            assertThat(span).isInstanceOf(Trill.class);
            assertThat(span.getAnchorElement()).isSameAs(fragment.elements().get(firstIndex));
            assertThat(span.getEndElement()).isSameAs(fragment.elements().get(lastIndex));
        });
    }

    static Stream<RangeCase> rangesHoldingBothEnds() {
        return Stream.of(
            new RangeCase("the range is exactly the span", CAPTURED_SPAN),
            new RangeCase("the range reaches past both ends", new ElementRange(0, CAPTURED_SPAN.end() + 1))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rangesMissingAnEnd")
    void testASpanWithAnEndOutsideTheRangeIsDropped(RangeCase testCase) {
        var fragment = FragmentPasteFactory.captured(quaversWithTrill(), testCase.range());

        assertThat(fragment.spans()).isEmpty();
    }

    static Stream<RangeCase> rangesMissingAnEnd() {
        return Stream.of(
            new RangeCase("the range stops on the span's anchor", new ElementRange(0, CAPTURED_SPAN.begin())),
            new RangeCase("the range starts on the span's end", new ElementRange(CAPTURED_SPAN.end(), CAPTURED_SPAN.end() + 1))
        );
    }

    @Test
    void testACopyHoldsNoLineStartAndTheSourceLineKeepsItsOwn() {
        var notation = "*N=a N=b | *N=c N=d | *R N=e N=f";
        var line = LineStartNotation.song(notation).getLine(0);

        var fragment = FragmentPasteFactory.captured(line, wholeRangeOf(line));

        assertThat(LineStartNotation.notation(new DetachedRun(fragment.elements())))
            .isEqualTo("N=a N=b | N=c N=d | R N=e N=f");
        assertThat(LineStartNotation.notation(line)).isEqualTo(notation);
    }

    /**
     * A range of a line holding a note tied to the one after it, and whether the first note's
     * clone keeps the tie.
     *
     * @param description the case, as the test's display name
     * @param range       the range captured
     * @param tied        whether the first clone is tied to the next
     */
    private record TieCase(String description, ElementRange range, boolean tied) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("tieCases")
    void testACopiedNoteKeepsItsTieOnlyWhenTheNoteItEndsOnIsCopiedToo(TieCase testCase) {
        var line = lineOfNotation("6 ~ 6 6");

        var fragment = FragmentPasteFactory.captured(line, testCase.range());

        assertThat(fragment.elements().getFirst())
            .isInstanceOfSatisfying(NoteElement.class, clone ->
                assertThat(clone.isTiedToNext()).isEqualTo(testCase.tied()));
    }

    static Stream<TieCase> tieCases() {
        return Stream.of(
            new TieCase("the tie's end is copied too", new ElementRange(0, 1), true),
            new TieCase("the tie's end is not copied", new ElementRange(0, 0), false)
        );
    }

    /**
     * A range of a line whose first note has a slide, and whether the first note's clone keeps it.
     *
     * @param description the case, as the test's display name
     * @param notation    the line, whose first element is the note that gets the slide
     * @param slide       the slide of the first note
     * @param range       the range captured
     * @param kept        whether the first clone has the slide
     */
    private record SlideCase(String description, String notation, Slide slide, ElementRange range, boolean kept) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("slideCases")
    void testACopiedNoteKeepsItsGlissandoOnlyWhenTheNoteItLeadsToIsCopiedToo(SlideCase testCase) {
        var line = lineOfNotation(testCase.notation());
        var source = (NoteElement) line.getElement(0);

        setSlide(line, 0, testCase.slide());

        var fragment = FragmentPasteFactory.captured(line, testCase.range());

        assertThat(fragment.elements().getFirst())
            .isInstanceOfSatisfying(NoteElement.class, clone ->
                assertThat(clone.getSlide()).isEqualTo(testCase.kept() ? testCase.slide() : null));
        assertThat(source.getSlide()).as("the source note").isEqualTo(testCase.slide());
    }

    static Stream<SlideCase> slideCases() {
        return Stream.of(
            new SlideCase("the glissando's second note is copied too",
                "1 3 5", Slide.GLISSANDO, new ElementRange(0, 1), true),
            new SlideCase("the glissando's second note is not copied",
                "1 3 5", Slide.GLISSANDO, new ElementRange(0, 0), false),
            new SlideCase("a fall leads to no note",
                "1 3 5", Slide.FALL, new ElementRange(0, 0), true),
            new SlideCase("a paired grace note is copied with its host",
                "g1 6 6", Slide.GLISSANDO, new ElementRange(0, 1), true)
        );
    }

    @Test
    void testALoneOrphanGraceNoteGivesNoFragment() {
        // A glissando between notes of one pitch is removed by the edit, so the host is another pitch.
        var line = lineWithGlissando("g1 6", 0);

        var fragment = Fragment.capture(line, ElementRange.single(0));

        assertThat(fragment).isNull();
    }

    /**
     * A range of a line, and the elements a capture of it holds.
     *
     * @param description the case, as the test's display name
     * @param line        the line
     * @param range       the range captured
     * @param captured    the types the fragment holds
     */
    private record FittedRangeCase(String description, Line line, ElementRange range, List<ElementType> captured) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("fittedRangeCases")
    void testACaptureFitsTheRangeToWhatCanStandAlone(FittedRangeCase testCase) {
        var fragment = FragmentPasteFactory.captured(testCase.line(), testCase.range());

        assertThat(typesOf(fragment.elements())).isEqualTo(testCase.captured());
    }

    static Stream<FittedRangeCase> fittedRangeCases() {
        var keyChangeBehindBarline = "6 | K:" + FRAGMENT_KEY.name() + " 6";

        return Stream.of(
            new FittedRangeCase("a trailing breath mark is taken", lineOfNotation("6 B 6"), ElementRange.single(0),
                List.of(ElementType.CROTCHET, ElementType.BREATH_MARK)),
            new FittedRangeCase("a key change behind a barline is taken", lineOfNotation(keyChangeBehindBarline),
                new ElementRange(0, 1),
                List.of(ElementType.CROTCHET, ElementType.SINGLE_BARLINE, ElementType.KEY_CHANGE)),
            new FittedRangeCase("the barline in front of a key change is taken", lineOfNotation(keyChangeBehindBarline),
                new ElementRange(2, 3),
                List.of(ElementType.SINGLE_BARLINE, ElementType.KEY_CHANGE, ElementType.CROTCHET)),
            new FittedRangeCase("a paired grace note at the end is left out without its note",
                lineWithGlissando("6 g1 6", 1), new ElementRange(0, 1), List.of(ElementType.CROTCHET)),
            new FittedRangeCase("a paired grace note in front of the first note is left behind",
                lineWithGlissando("6 g1 6", 1), ElementRange.single(2), List.of(ElementType.CROTCHET))
        );
    }

    private static void setSlide(Line line, int index, Slide slide) {
        var note = (NoteElement) line.getElement(index);

        line.getSong().withModification(() -> line.write(note, new ElementWrite.SetSlide(slide)));
    }

    /** The line of {@code notation}, with a glissando on the note at {@code index}. */
    private static Line lineWithGlissando(String notation, int index) {
        var line = lineOfNotation(notation);

        setSlide(line, index, Slide.GLISSANDO);

        return line;
    }

    /**
     * A fragment, a place, and what preparing the paste gives where the fragment or the place holds
     * a breath mark.
     *
     * @param description the case, as the test's display name
     * @param source      the line captured from
     * @param range       the range captured
     * @param destination the line pasted into
     * @param target      where the fragment lands
     * @param outcome     the kind of the outcome
     * @param landing     the types that would land, after the user agrees where the outcome asks
     */
    private record BreathMarkCase(
        String description,
        String source,
        ElementRange range,
        Line destination,
        InsertionTarget target,
        Class<? extends FragmentPaste.Outcome> outcome,
        List<ElementType> landing
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("breathMarkCases")
    void testAPasteLeavesEveryBreathMarkDirectlyBehindANoteOrARest(BreathMarkCase testCase) {
        var fragment = FragmentPasteFactory.captured(lineOfNotation(testCase.source()), testCase.range());

        var outcome = fragment.preparePasteAt(testCase.destination(), testCase.target());

        List<? extends StaffElement> landing = switch (outcome) {
            case FragmentPaste.Outcome.Ready(var paste) -> paste.projectedEdit().inserted();
            case FragmentPaste.Outcome.NeedsBreathMarkRemoval(var paste) -> paste.projectedEdit().inserted();
            case FragmentPaste.Outcome.LoneBreathMark(), FragmentPaste.Outcome.BeforeBreathMark() -> List.of();
        };

        assertThat(outcome).isInstanceOf(testCase.outcome());
        assertThat(typesOf(landing)).isEqualTo(testCase.landing());
    }

    @Test
    void testTheBreathMarkTableCoversEveryOutcome() {
        assertThat(breathMarkCases().<Class<?>>map(BreathMarkCase::outcome).distinct())
            .containsExactlyInAnyOrder(FragmentPaste.Outcome.class.getPermittedSubclasses());
    }

    static Stream<BreathMarkCase> breathMarkCases() {
        var breathMark = ElementRange.single(1);
        var breathMarkAndNote = new ElementRange(1, 2);
        var emptyLine = lineOfNotation(EMPTY_LINE);
        var lineWithBreathMark = lineOfNotation(BREATH_MARK_LINE);
        var atStart = new InsertionTarget.AtIndex(0);
        var behindFirstNote = new InsertionTarget.AtIndex(1);
        var overBreathMark = replacing(lineWithBreathMark, breathMark);
        var keyChange = "K:" + FRAGMENT_KEY.name();

        return Stream.of(
            new BreathMarkCase("behind a note, a leading breath mark lands", BREATH_MARK_LINE, breathMarkAndNote,
                lineOfNotation("6"), behindFirstNote,
                FragmentPaste.Outcome.Ready.class, List.of(ElementType.BREATH_MARK, ElementType.CROTCHET)),
            new BreathMarkCase("with no note in front, a leading breath mark can be left out",
                BREATH_MARK_LINE, breathMarkAndNote, emptyLine, atStart,
                FragmentPaste.Outcome.NeedsBreathMarkRemoval.class, List.of(ElementType.CROTCHET)),
            new BreathMarkCase("with a breath mark already there, a leading breath mark can be left out",
                BREATH_MARK_LINE, breathMarkAndNote, lineWithBreathMark, behindFirstNote,
                FragmentPaste.Outcome.NeedsBreathMarkRemoval.class, List.of(ElementType.CROTCHET)),
            new BreathMarkCase("at the start of the song, the barline behind the breath mark is left out too",
                "6 B | 6", new ElementRange(1, 3), emptyLine, atStart,
                FragmentPaste.Outcome.NeedsBreathMarkRemoval.class, List.of(ElementType.CROTCHET)),
            new BreathMarkCase("a breath mark alone, with no note in front, cannot land",
                BREATH_MARK_LINE, breathMark, emptyLine, atStart,
                FragmentPaste.Outcome.LoneBreathMark.class, List.of()),
            new BreathMarkCase("a breath mark alone can replace a breath mark",
                BREATH_MARK_LINE, breathMark, lineWithBreathMark, overBreathMark,
                FragmentPaste.Outcome.Ready.class, List.of(ElementType.BREATH_MARK)),
            new BreathMarkCase("a breath mark and a note can replace a breath mark",
                BREATH_MARK_LINE, breathMarkAndNote, lineWithBreathMark, overBreathMark,
                FragmentPaste.Outcome.Ready.class, List.of(ElementType.BREATH_MARK, ElementType.CROTCHET)),
            new BreathMarkCase("a note lands in front of a breath mark",
                "6 6", ElementRange.single(0), lineWithBreathMark, behindFirstNote,
                FragmentPaste.Outcome.Ready.class, List.of(ElementType.CROTCHET)),
            new BreathMarkCase("a barline at the end cannot land in front of a breath mark",
                "6 | 6", new ElementRange(0, 1), lineWithBreathMark, behindFirstNote,
                FragmentPaste.Outcome.BeforeBreathMark.class, List.of()),
            new BreathMarkCase("when both ends break the rule, the end behind decides",
                "6 B 6 | 6", new ElementRange(1, 3), lineWithBreathMark, behindFirstNote,
                FragmentPaste.Outcome.BeforeBreathMark.class, List.of()),
            new BreathMarkCase("a breath mark alone cannot land in front of a breath mark",
                BREATH_MARK_LINE, breathMark, lineWithBreathMark, behindFirstNote,
                FragmentPaste.Outcome.LoneBreathMark.class, List.of()),
            new BreathMarkCase("a breath mark is alone when the barline behind it cannot start the song",
                "6 B | 6", breathMarkAndNote, emptyLine, atStart,
                FragmentPaste.Outcome.LoneBreathMark.class, List.of()),
            new BreathMarkCase("a breath mark is not alone when a dropped key change moves its key onto the line",
                "6 B | " + keyChange + " 6", new ElementRange(1, 3), emptyLine, atStart,
                FragmentPaste.Outcome.NeedsBreathMarkRemoval.class, List.of()),
            new BreathMarkCase("a breath mark is alone when the key change behind it restates the running key",
                "6 B | " + keyChange + " 6", new ElementRange(1, 3), destinationIn(FRAGMENT_KEY), atStart,
                FragmentPaste.Outcome.LoneBreathMark.class, List.of())
        );
    }

    private static InsertionTarget replacing(Line line, ElementRange range) {
        return new InsertionTarget.Replacing(line.effectiveRange(range));
    }

    /**
     * A fragment and a place where all or a part of it can land without a question.
     *
     * @param description the case, as the test's display name
     * @param source      the line captured from
     * @param range       the range captured
     * @param destination the line pasted into
     * @param target      where the fragment lands
     */
    private record ProjectionCase(
        String description, String source, ElementRange range, Line destination, InsertionTarget target
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("projectionCases")
    void testTheProjectedEditIsWhatThePasteLeaves(ProjectionCase testCase) {
        var fragment = FragmentPasteFactory.captured(lineOfNotation(testCase.source()), testCase.range());
        var line = testCase.destination();
        var original = List.copyOf(line.getElements());
        var paste = FragmentPasteFactory.readyPaste(fragment, line, testCase.target());

        var edit = paste.projectedEdit();
        var projectedLine = edit.projectedLine();
        var projectedElements = IntStream.range(0, projectedLine.elementCount())
            .mapToObj(projectedLine::getElement)
            .toList();
        var projectedKey = projectedLine.startKey();

        // Compared before the bracket closes, because the rules that run then can change the line.
        line.getSong().withModification(() -> {
            paste.land();

            var landed = line.getElements().stream().filter(element -> !original.contains(element)).toList();

            // StaffElement does not override equals, so these compare by identity.
            assertThat(edit.inserted()).isEqualTo(landed);
            assertThat(projectedElements).isEqualTo(List.copyOf(line.getElements()));
            assertThat(projectedKey).isEqualTo(line.getRunningKey());
        });
    }

    static Stream<ProjectionCase> projectionCases() {
        var keyChange = "K:" + FRAGMENT_KEY.name();
        var keyChangeLine = "6 | " + keyChange + " 6";
        var barlineToNote = new ElementRange(1, 3);
        var replacedLine = lineOfNotation("6 R 6");

        return Stream.of(
            new ProjectionCase("a plain insertion", "R2", ElementRange.single(0),
                lineOfNotation("6 6"), new InsertionTarget.AtIndex(1)),
            new ProjectionCase("a replaced range", "R2", ElementRange.single(0),
                replacedLine, replacing(replacedLine, ElementRange.single(1))),
            new ProjectionCase("a barline and a key change dropped at the start of the song",
                keyChangeLine, barlineToNote, lineOfNotation("6 6"), new InsertionTarget.AtIndex(0)),
            new ProjectionCase("a pasted key change that makes a later one of the line redundant",
                keyChangeLine, barlineToNote, lineOfNotation("6 6 | " + keyChange + " 6"),
                new InsertionTarget.AtIndex(1))
        );
    }

    /** An empty line, not the first of its song, with {@code key} running on it. */
    private static Line destinationIn(Key key) {
        return compactSong(key, EMPTY_LINE, EMPTY_LINE, EMPTY_LINE).getLine(DESTINATION_LINE);
    }

    private static List<ElementType> typesOf(List<? extends StaffElement> elements) {
        return elements.stream().map(StaffElement::getType).toList();
    }

    @Test
    void testEveryPasteLandsFreshElementsAndSpansAnchoredOnThem() {
        var captured = FragmentPasteFactory.captured(quaversWithTrill(), new ElementRange(0, CAPTURED_SPAN.end() + 1));
        var firstLine = destinationIn(DESTINATION_KEY);
        var secondLine = destinationIn(DESTINATION_KEY);

        for (var destination : List.of(firstLine, secondLine)) {
            FragmentPasteFactory.land(FragmentPasteFactory.readyPaste(captured, destination, 0), destination);
        }

        for (var destination : List.of(firstLine, secondLine)) {
            var landed = destination.getElements();

            assertThat(landed).hasSameSizeAs(captured.elements());

            for (var index = 0; index < landed.size(); index++) {
                assertThat(landed.get(index))
                    .isNotSameAs(captured.elements().get(index))
                    .isNotSameAs((destination == firstLine ? secondLine : firstLine).getElement(index));
            }

            assertThat(destination.spanRegistry().getSpans()).singleElement().satisfies(span -> {
                assertThat(span).isNotSameAs(captured.spans().getFirst());
                assertThat(span.getAnchorElement()).isSameAs(landed.get(CAPTURED_SPAN.begin()));
                assertThat(span.getEndElement()).isSameAs(landed.get(CAPTURED_SPAN.end()));
            });
        }
    }

    @Test
    void testAFragmentStrandingNothingLandsWhole() {
        var fragment = endingFragment(BARE_BARLINE);
        var destination = destinationIn(DESTINATION_KEY);

        var paste = FragmentPasteFactory.readyPaste(fragment, destination, 0);

        assertThat(typesOf(paste.projectedEdit().inserted()))
            .as("the key change changes the key where it lands, so there is nothing to remove")
            .isEqualTo(typesOf(fragment.elements()));
    }

    @Test
    void testAKeyChangeLandingOnTheKeyAlreadyRunningGoesWithItsBarlineAndTheSpansEndingOnThem() {
        var fragment = endingFragment(BARE_BARLINE);
        var destination = destinationIn(FRAGMENT_KEY);

        var paste = FragmentPasteFactory.readyPaste(fragment, destination, 0);

        var staying = new ArrayList<>(typesOf(fragment.elements()));
        staying.remove(KEY_CHANGE_INDEX);
        staying.remove(ENDING_END_INDEX);

        var reports = FragmentPasteFactory.land(paste, destination);

        assertThat(typesOf(destination.getElements()))
            .as("the pair goes and the elements either side of it stay")
            .isEqualTo(staying);
        assertThat(destination.spanRegistry().getSpans())
            .as("a span clear of the pair stays")
            .singleElement()
            .isInstanceOf(Trill.class);
        assertThat(reports)
            .as("the ending ends on the barline, so it goes with the pair, on the line that took the paste")
            .containsExactly(new ReportedChange(
                ChangeHeading.ENDINGS_REMOVED,
                ChangeReason.General.ENDPOINT_DELETED,
                new LineRange(DESTINATION_LINE, DESTINATION_LINE)
            ));
    }

    @Test
    void testAnAnnotatedBarlineStaysWhenItsKeyChangeGoesAndSoDoesTheSpanThatEndsOnIt() {
        var fragment = endingFragment(ANNOTATED_BARLINE);
        var destination = destinationIn(FRAGMENT_KEY);

        var paste = FragmentPasteFactory.readyPaste(fragment, destination, 0);

        var staying = new ArrayList<>(typesOf(fragment.elements()));
        staying.remove(KEY_CHANGE_INDEX);

        var reports = FragmentPasteFactory.land(paste, destination);

        assertThat(typesOf(destination.getElements())).isEqualTo(staying);
        assertThat(destination.spanRegistry().getSpans())
            .hasSameSizeAs(fragment.spans());
        assertThat(reports).isEmpty();
    }

    @Test
    void testAFragmentThatIsOnlyARedundantKeyChangeWithItsBarlineIsReducedToNothing() {
        var source = lineOfNotation("6 | K:" + FRAGMENT_KEY.name() + " 6");
        var fragment = FragmentPasteFactory.captured(source, new ElementRange(1, 2));

        var paste = FragmentPasteFactory.readyPaste(fragment, destinationIn(FRAGMENT_KEY), 0);

        assertThat(paste.projectedEdit().inserted()).isEmpty();
    }

    @Test
    void testDroppingTheLeadingBarlinesStrandsTheSpansOnThemAndKeepsTheSpansStrandedBefore() {
        var line = lineOfNotation(LEADING_BAR_NOTATION);
        var song = line.getSong();

        addInEdit(song, () -> endingOver(line, new ElementRange(LEADING_BAR_INDEX, FIRST_ENDING_END_INDEX)));
        addInEdit(song, () -> endingOver(line, new ElementRange(SECOND_ENDING_ANCHOR_INDEX, PAIR_BARLINE_INDEX)));
        addInEdit(song, () -> trillOver(line, ElementRange.single(FIRST_NOTE_INDEX)));

        var fragment = FragmentPasteFactory.captured(line, wholeRangeOf(line));
        var destination = compactSong(FRAGMENT_KEY, EMPTY_LINE, EMPTY_LINE, EMPTY_LINE).getLine(0);

        var paste = FragmentPasteFactory.readyPaste(fragment, destination, 0);

        var staying = new ArrayList<>(typesOf(fragment.elements()));
        staying.remove(PAIR_KEY_CHANGE_INDEX);
        staying.remove(PAIR_BARLINE_INDEX);
        staying.remove(LEADING_BAR_INDEX);

        var reports = FragmentPasteFactory.land(paste, destination);

        assertThat(typesOf(destination.getElements()))
            .as("the leading barline and the redundant pair go")
            .isEqualTo(staying);
        assertThat(destination.spanRegistry().getSpans())
            .as("a span clear of every dropped element stays")
            .singleElement()
            .isInstanceOf(Trill.class);
        assertThat(reports)
            .as("the dropped barline, then each ending that lost an endpoint")
            .extracting(ReportedChange::heading)
            .containsExactly(
                ChangeHeading.LEADING_BARS_REMOVED, ChangeHeading.ENDINGS_REMOVED, ChangeHeading.ENDINGS_REMOVED);
    }

    /**
     * A fragment pasted in place of one element of a line, and the line that results.
     *
     * @param description the case, as the test's display name
     * @param source      the line captured from
     * @param range       the range captured
     * @param destination the line pasted into
     * @param replaced    the range of the destination that the paste replaces
     * @param expected    the destination afterwards
     */
    private record ReplaceCase(
        String description,
        String source,
        ElementRange range,
        String destination,
        ElementRange replaced,
        String expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("replaceCases")
    void testAPasteOverARangeReplacesItWithWhatLands(ReplaceCase testCase) {
        var fragment = FragmentPasteFactory.captured(lineOfNotation(testCase.source()), testCase.range());
        var destination = compactSong(FRAGMENT_KEY, EMPTY_LINE, testCase.destination(), EMPTY_LINE)
            .getLine(DESTINATION_LINE);
        var paste = FragmentPasteFactory.readyPaste(
            fragment, destination, replacing(destination, testCase.replaced()));

        FragmentPasteFactory.land(paste, destination);

        assertThat(typesOf(destination.getElements()))
            .isEqualTo(typesOf(lineOfNotation(testCase.expected()).getElements()));
    }

    static Stream<ReplaceCase> replaceCases() {
        return Stream.of(
            new ReplaceCase("the fragment stands where the range stood", "R2", ElementRange.single(0),
                "6 R 6", ElementRange.single(1), "6 R2 6"),
            new ReplaceCase("the range goes when nothing is left to land",
                "6 | K:" + FRAGMENT_KEY.name() + " 6", new ElementRange(1, 2),
                "6 R 6", ElementRange.single(1), "6 6")
        );
    }

    /**
     * A range captured from a line of lyrics, and the lyrics the fragment holds.
     *
     * @param description the case, as the test's display name
     * @param elements    the line's elements, in order
     * @param range       the range captured
     * @param expected    what {@link LyricNotes#notation(List)} must read off the fragment's elements
     */
    private record LyricCase(
        String description, List<StaffElement> elements, ElementRange range, List<String> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LyricCase> lyricCases() {
        return Stream.of(
            new LyricCase("a word hyphenated across the tail ends on the last captured syllable",
                List.of(syllable("a", SyllableEnd.CONTINUES), syllable("b", SyllableEnd.CONTINUES),
                    syllable("c", SyllableEnd.WORD_END)),
                new ElementRange(0, 1),
                List.of("a-", "b")),
            new LyricCase("a word hyphenated across the head begins on the first captured syllable",
                List.of(syllable("hel", SyllableEnd.CONTINUES), syllable("lo", SyllableEnd.WORD_END)),
                ElementRange.single(1),
                List.of("lo")),
            new LyricCase("a word that runs in at the head loses its carriers",
                List.of(syllable("hel", SyllableEnd.CONTINUES), carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lo", SyllableEnd.WORD_END)),
                new ElementRange(1, 2),
                List.of("", "lo")),
            new LyricCase("a word that runs out at the tail ends on its last captured syllable and loses its carriers",
                List.of(syllable("hel", SyllableEnd.CONTINUES), carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lo", SyllableEnd.WORD_END)),
                new ElementRange(0, 1),
                List.of("hel", "")),
            new LyricCase("a melisma that runs out at the tail closes on the last captured lyric",
                List.of(syllable("la", SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)),
                new ElementRange(0, 1),
                List.of("la_", "|")),
            new LyricCase("a melisma that runs in at the head loses its carriers",
                List.of(syllable("la", SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)),
                new ElementRange(1, 2),
                List.of("", ""))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricCases")
    void testCapturedLyricsDoNotJoinWhatTheyAreCopiedNextTo(LyricCase testCase) {
        var line = buildSong(builder -> testCase.elements().forEach(builder::append)).getLine(0);

        var fragment = FragmentPasteFactory.captured(line, testCase.range());

        assertThat(LyricNotes.notation(fragment.elements())).isEqualTo(testCase.expected());
    }
}
