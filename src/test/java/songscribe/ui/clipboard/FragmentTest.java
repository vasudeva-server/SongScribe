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

package songscribe.ui.clipboard;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Ending;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.LyricNotes;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.EffectiveRange;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;
import songscribe.dom.Trill;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * What a {@link Fragment} holds and does.
 *
 * <p>{@link Fragment#capture} copies a range of a line: a span goes with it only when both its
 * ends are inside, a tie or a glissando only when the note it leads to is, and a final barline is
 * normalized to a plain double one. {@link Fragment#instantiate} gives fresh objects on every call, so one capture
 * can be pasted again and again.
 *
 * <p>A fragment carries the key of the line it came from, not the key of the line it is pasted
 * into, so the same clipboard content is stranded in one destination and meaningful in another.
 * {@link Fragment#withoutRedundantKeyChanges} answers which of its own key changes arrive
 * restating what is already running.
 *
 * <p>That reduction happens before the clones are inserted rather than after, so the chain walk,
 * the fit measurement and the span reconciliation all read the run that actually
 * lands. That is why it is asserted on the fragment rather than on the destination line.
 */
class FragmentTest extends UnitTest {

    /** The key running at the insertion point in every key-change case here. */
    private static final Key DESTINATION_KEY = Key.NO_ACCIDENTALS;

    /** The key a fragment's own key change establishes when it is meant to be a real change. */
    private static final Key FRAGMENT_KEY = Key.TWO_SHARPS;

    /** An empty line follows each case's line, so it is never the song's last. */
    private static final String EMPTY_LINE = "";

    private static final String FOUR_QUAVERS = "Q Q Q Q";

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

    /** The line of a one-line song whose notation is {@code notation}. */
    private static Line lineOfNotation(String notation) {
        return compactSong(Key.NO_ACCIDENTALS, notation, EMPTY_LINE, EMPTY_LINE).getLine(0);
    }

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

        return Fragment.capture(line, wholeRangeOf(line));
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

        var fragment = Fragment.capture(line, testCase.range());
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
        var fragment = Fragment.capture(quaversWithTrill(), testCase.range());

        assertThat(fragment.spans()).isEmpty();
    }

    static Stream<RangeCase> rangesMissingAnEnd() {
        return Stream.of(
            new RangeCase("the range stops on the span's anchor", new ElementRange(0, CAPTURED_SPAN.begin())),
            new RangeCase("the range starts on the span's end", new ElementRange(CAPTURED_SPAN.end(), CAPTURED_SPAN.end() + 1))
        );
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

        var fragment = Fragment.capture(line, testCase.range());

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

        line.getSong().withModification(() -> line.write(source, new ElementWrite.SetSlide(testCase.slide())));

        var fragment = Fragment.capture(line, testCase.range());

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
    void testACapturedFinalBarlineBecomesAPlainDoubleBarline() {
        var song = buildSong(line -> {
            line.append(crotchet());
            line.append(finalDoubleBarline());
        });
        var line = song.getLine(0);

        var fragment = Fragment.capture(line, wholeRangeOf(line));

        assertThat(fragment.elements().getLast().getType()).isEqualTo(ElementType.DOUBLE_BARLINE);
        assertThat(line.getElement(line.elementCount() - 1).getType())
            .as("the source line keeps its final barline")
            .isEqualTo(ElementType.FINAL_DOUBLE_BARLINE);
    }

    @Test
    void testALoneOrphanGraceNoteGivesAnEmptyFragment() {
        // A glissando between notes of one pitch is removed by the edit, so the host is another pitch.
        var line = lineOfNotation("g1 6");
        line.getSong().withModification(
            () -> line.write((NoteElement) line.getElement(0), new ElementWrite.SetSlide(Slide.GLISSANDO)));

        var fragment = Fragment.capture(line, ElementRange.single(0));

        assertThat(fragment.elements()).isEmpty();
        assertThat(fragment.spans()).isEmpty();
    }

    @Test
    void testEveryInstantiationHoldsFreshElementsAndSpansAnchoredOnThem() {
        var captured = Fragment.capture(quaversWithTrill(), new ElementRange(0, CAPTURED_SPAN.end() + 1));

        var first = captured.instantiate();
        var second = captured.instantiate();

        for (var instance : List.of(first, second)) {
            assertThat(instance.elements()).hasSameSizeAs(captured.elements());

            for (var index = 0; index < instance.elements().size(); index++) {
                assertThat(instance.elements().get(index))
                    .isNotSameAs(captured.elements().get(index))
                    .isNotSameAs(
                        (instance == first ? second : first).elements().get(index));
            }

            assertThat(instance.spans()).singleElement().satisfies(span -> {
                assertThat(span).isNotSameAs(captured.spans().getFirst());
                assertThat(span.getAnchorElement()).isSameAs(instance.elements().get(CAPTURED_SPAN.begin()));
                assertThat(span.getEndElement()).isSameAs(instance.elements().get(CAPTURED_SPAN.end()));
            });
        }
    }

    @Test
    void testAFragmentStrandingNothingIsReturnedUnchanged() {
        var fragment = endingFragment(BARE_BARLINE);

        var reduction = fragment.withoutRedundantKeyChanges(DESTINATION_KEY);

        assertThat(reduction.fragment())
            .as("the key change changes the key where it lands, so there is nothing to remove")
            .isSameAs(fragment);
        assertThat(reduction.strandedSpans()).isEmpty();
    }

    @Test
    void testAKeyChangeLandingOnTheKeyAlreadyRunningGoesWithItsBarlineAndTheSpansEndingOnThem() {
        var fragment = endingFragment(BARE_BARLINE);
        var elements = fragment.elements();
        var trill = fragment.spans().stream().filter(Trill.class::isInstance).findFirst().orElseThrow();
        var ending = fragment.spans().stream().filter(Ending.class::isInstance).findFirst().orElseThrow();

        var reduction = fragment.withoutRedundantKeyChanges(FRAGMENT_KEY);

        var staying = new ArrayList<>(elements);
        staying.remove(KEY_CHANGE_INDEX);
        staying.remove(ENDING_END_INDEX);

        assertThat(reduction.fragment().elements())
            .as("the pair goes and the elements either side of it stay")
            .containsExactlyElementsOf(staying);
        assertThat(reduction.fragment().spans())
            .as("a span clear of the pair stays")
            .containsExactly(trill);
        assertThat(reduction.strandedSpans())
            .as("the ending ends on the barline, so it goes with the pair")
            .singleElement()
            .isSameAs(ending);
        assertThat(elements.get(ENDING_END_INDEX).getType()).isEqualTo(ElementType.SINGLE_BARLINE);
        assertThat(elements.get(KEY_CHANGE_INDEX).getType()).isEqualTo(ElementType.KEY_CHANGE);
    }

    @Test
    void testAnAnnotatedBarlineStaysWhenItsKeyChangeGoesAndSoDoesTheSpanThatEndsOnIt() {
        var fragment = endingFragment(ANNOTATED_BARLINE);

        var reduction = fragment.withoutRedundantKeyChanges(FRAGMENT_KEY);

        var staying = new ArrayList<>(fragment.elements());
        staying.remove(KEY_CHANGE_INDEX);

        assertThat(reduction.fragment().elements()).containsExactlyElementsOf(staying);
        assertThat(reduction.fragment().spans()).containsExactlyElementsOf(fragment.spans());
        assertThat(reduction.strandedSpans()).isEmpty();
    }

    @Test
    void testAClosingRepeatStaysWhenItsKeyChangeGoes() {
        var note = crotchet();
        var repeat = repeatRight();
        var fragment = new Fragment(List.of(note, repeat, keyChange(FRAGMENT_KEY)), List.of());

        var reduction = fragment.withoutRedundantKeyChanges(FRAGMENT_KEY);

        assertThat(reduction.fragment().elements()).containsExactly(note, repeat);
    }

    @Test
    void testAFragmentThatIsOnlyARedundantKeyChangeWithItsBarlineIsReducedToNothing() {
        var fragment = new Fragment(List.of(singleBarline(), keyChange(FRAGMENT_KEY)), List.of());

        var reduction = fragment.withoutRedundantKeyChanges(FRAGMENT_KEY);

        assertThat(reduction.fragment().elements()).isEmpty();
        assertThat(reduction.fragment().spans()).isEmpty();
        assertThat(reduction.strandedSpans()).isEmpty();
    }

    @Test
    void testDroppingTheLeadingBarlinesStrandsTheSpansOnThemAndKeepsTheSpansStrandedBefore() {
        var line = lineOfNotation(LEADING_BAR_NOTATION);
        var song = line.getSong();

        addInEdit(song, () -> endingOver(line, new ElementRange(LEADING_BAR_INDEX, FIRST_ENDING_END_INDEX)));
        addInEdit(song, () -> endingOver(line, new ElementRange(SECOND_ENDING_ANCHOR_INDEX, PAIR_BARLINE_INDEX)));
        addInEdit(song, () -> trillOver(line, ElementRange.single(FIRST_NOTE_INDEX)));

        var fragment = Fragment.capture(line, wholeRangeOf(line));
        var elements = fragment.elements();
        var onLeadingBar = spanAnchoredOn(fragment, elements.get(LEADING_BAR_INDEX));
        var onPair = spanAnchoredOn(fragment, elements.get(SECOND_ENDING_ANCHOR_INDEX));
        var trill = spanAnchoredOn(fragment, elements.get(FIRST_NOTE_INDEX));

        var reduction = fragment.withoutRedundantKeyChanges(FRAGMENT_KEY).withoutLeadingBars();
        var dropped = reduction.droppedLeadingBars();

        assertThat(dropped).isNotNull();
        assertThat(dropped.ranges())
            .as("the leading barline is the one dropped")
            .extracting(EffectiveRange::range)
            .containsExactly(ElementRange.single(LEADING_BAR_INDEX));
        assertThat(dropped.movedKey()).as("no key change stands behind it").isNull();

        var staying = new ArrayList<>(elements);
        staying.remove(PAIR_KEY_CHANGE_INDEX);
        staying.remove(PAIR_BARLINE_INDEX);
        staying.remove(LEADING_BAR_INDEX);

        assertThat(reduction.fragment().elements())
            .as("the leading barline and the redundant pair go")
            .containsExactlyElementsOf(staying);
        assertThat(reduction.fragment().spans())
            .as("a span clear of every dropped element stays")
            .containsExactly(trill);
        assertThat(reduction.strandedSpans())
            .as("the span stranded before the drop, then the span the drop strands")
            .satisfiesExactly(
                stranded -> assertThat(stranded).isSameAs(onPair),
                stranded -> assertThat(stranded).isSameAs(onLeadingBar));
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

        var fragment = Fragment.capture(line, testCase.range());

        assertThat(LyricNotes.notation(fragment.elements())).isEqualTo(testCase.expected());
    }

    private static Span<?> spanAnchoredOn(Fragment fragment, StaffElement anchor) {
        return fragment.spans().stream()
            .filter(span -> span.getAnchorElement() == anchor)
            .findFirst()
            .orElseThrow();
    }
}
