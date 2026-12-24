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

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.SpanRemoval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static songscribe.dom.LineSpans.SPAN_ADJACENCY_REACH;
import static songscribe.dom.SongFactory.editableLine;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SongFactory.songOfQuavers;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.dupletOver;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverRest;
import static songscribe.dom.StaffElementFactory.repeatRight;

/**
 * What {@link Span#addTo} and {@link Span#removeFrom} promise across more than one call: a
 * removal may be repeated, an addition's displacements are applied once however often the
 * addition is replayed, and a deletion and the span it removes are undone and redone together.
 * Also what {@link Span#copy} carries, and what each {@link Span.RangePredicate} factory answers.
 */
class SpanTest extends UnitTest {

    private static final int LINE_LENGTH = 5;

    /** The crescendo on the line before the one under test is added. */
    private static final ElementRange EXISTING = new ElementRange(0, 2);

    /** A crescendo flush against {@link #EXISTING}, which a crescendo absorbs. */
    private static final ElementRange FLUSH =
        new ElementRange(EXISTING.end() + SPAN_ADJACENCY_REACH, LINE_LENGTH - 1);

    /** The diminuendo that separates two crescendos the deletion leaves touching. */
    private static final ElementRange BRIDGING_DIMINUENDO = new ElementRange(EXISTING.end(), EXISTING.end() + 3);

    /** The crescendo after {@link #BRIDGING_DIMINUENDO}, before the deletion. */
    private static final ElementRange LAST_CRESCENDO =
        new ElementRange(BRIDGING_DIMINUENDO.end(), BRIDGING_DIMINUENDO.end() + 2);

    /** How many elements the deletion between the two crescendos takes. */
    private static final int DELETED_COUNT = 2;

    /** The elements inside {@link #BRIDGING_DIMINUENDO}, which the deletion takes. */
    private static final ElementRange DELETED_BETWEEN =
        new ElementRange(EXISTING.end() + 1, EXISTING.end() + DELETED_COUNT);

    private static final int CHAIN_LINE_LENGTH = LAST_CRESCENDO.end() + 1;

    /** {@link #LAST_CRESCENDO} once {@link #DELETED_BETWEEN} is gone: it touches {@link #EXISTING}. */
    private static final ElementRange LAST_CRESCENDO_LEFT = LAST_CRESCENDO.shiftedBy(-DELETED_COUNT);

    @Test
    void testRemovingASpanASecondTimeChangesNothingAndThrowsNothing() {
        var song = songOfQuavers(LINE_LENGTH);
        var line = song.getLine(0);
        var removed = hairpinOver(line, Hairpin.Kind.CRESCENDO, EXISTING);
        var bystander = hairpinOver(line, Hairpin.Kind.DIMINUENDO, FLUSH);
        song.withModification(() -> {
            removed.addTo();
            bystander.addTo();
        });

        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> removed.removeFrom());

            var firstRemovalBatches = recorder.mutationLists().size();

            assertThatCode(() -> song.withModification(() -> removed.removeFrom())).doesNotThrowAnyException();

            assertThat(recorder.mutationLists().stream().skip(firstRemovalBatches).flatMap(List::stream))
                .as("the second removal records nothing")
                .isEmpty();
            assertThat(line.spanRegistry().getSpans())
                .as("the second removal finds nothing of its own and leaves the other span standing")
                .containsExactly(bystander);
        });
    }

    @Test
    void testAnAdditionsDisplacementsAreAppliedOnceAcrossUndoAndRedo() {
        var song = songOfQuavers(CHAIN_LINE_LENGTH);
        var line = song.getLine(0);
        song.withModification(() -> {
            hairpinOver(line, Hairpin.Kind.CRESCENDO, EXISTING).addTo();
            hairpinOver(line, Hairpin.Kind.DIMINUENDO, BRIDGING_DIMINUENDO).addTo();
            hairpinOver(line, Hairpin.Kind.CRESCENDO, LAST_CRESCENDO).addTo();
            line.deleteRange(line.effectiveRange(DELETED_BETWEEN));
        });

        assertThat(crescendoRanges(line))
            .as("the arrangement leaves both crescendos touching and apart")
            .containsExactlyInAnyOrder(EXISTING, LAST_CRESCENDO_LEFT);

        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> line.setElement(LAST_CRESCENDO_LEFT.end(), quaverRest()));

            var edit = recorder.edits().getFirst();

            assertThat(crescendoRanges(line)).as("the edit removes the crescendo it ends").containsExactly(EXISTING);

            edit.undo();

            var replayBatch = recorder.mutationLists().getLast();

            assertThat(crescendoRanges(line))
                .as("undo puts the removed crescendo back without absorbing the one it touches")
                .containsExactlyInAnyOrder(EXISTING, LAST_CRESCENDO_LEFT);
            assertThat(replayBatch).as("the replay records no removal").noneMatch(SpanRemoval.class::isInstance);

            edit.redo();

            assertThat(crescendoRanges(line)).containsExactly(EXISTING);
        });
    }

    @Test
    void testADeletionAndTheSpanItRemovesAreUndoneAndRedoneTogether() {
        var song = songOfQuavers(LINE_LENGTH);
        var line = song.getLine(0);
        var elements = List.copyOf(line.getElements());
        var crescendo = hairpinOver(line, Hairpin.Kind.CRESCENDO, EXISTING);
        song.withModification(() -> crescendo.addTo());

        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> line.deleteRange(line.effectiveRange(EXISTING)));

            var edit = recorder.edits().getFirst();
            var survivors = elements.subList(EXISTING.end() + 1, elements.size());

            assertThat(line.getElements()).containsExactlyElementsOf(survivors);
            assertThat(line.spanRegistry().getSpans()).isEmpty();

            edit.undo();

            assertThat(line.getElements())
                .as("undo puts every deleted element back where it stood")
                .containsExactlyElementsOf(elements);
            assertThat(line.spanRegistry().getSpans()).containsExactly(crescendo);

            edit.redo();

            assertThat(line.getElements()).containsExactlyElementsOf(survivors);
            assertThat(line.spanRegistry().getSpans()).isEmpty();
        });
    }

    private static List<ElementRange> crescendoRanges(Line line) {
        return line.spanRegistry().getSpans().stream()
            .filter(span -> span instanceof Hairpin hairpin && hairpin.getKind() == Hairpin.Kind.CRESCENDO)
            .map(Span::range)
            .toList();
    }

    /**
     * {@link Span#copy}: a copy is a new span of the same concrete type over the elements it is
     * given, and it carries the state that defines its kind.
     */
    @Nested
    class Copying {

        /** Four quavers: the span every case copies covers the middle two. */
        private static final int COPY_LINE_LENGTH = 4;

        private static final ElementRange COPIED = new ElementRange(1, 2);

        /** A user offset a copy must carry: neither distance is the zero a new span starts with, or the other one. */
        private static final UserOffset USER_OFFSET = new UserOffset(new Ss(0.75), new Ss(-1.25));

        /**
         * One kind of span.
         *
         * @param description the kind, as the test's display name
         * @param kind        the kind's concrete class
         * @param line        builds the line the span is over
         * @param source      makes a span of the kind on the line {@code line} builds
         */
        private record KindCase(
            String description,
            Class<? extends Span<?>> kind,
            Supplier<Line> line,
            Function<Line, Span<?>> source
        ) {

            /** A kind over {@link #COPIED} of a line of quavers. */
            KindCase(String description, Class<? extends Span<?>> kind, Function<Line, Span<?>> source) {
                this(description, kind, () -> lineOfQuavers(COPY_LINE_LENGTH), source);
            }

            Span<?> newSource() {
                return source.apply(line.get());
            }
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("kindCases")
        void testACopyIsANewSpanOfTheSameTypeOverTheGivenElements(KindCase testCase) {
            var source = testCase.newSource();
            var newAnchor = quaver();
            var newEnd = quaver();

            var copy = copyOver(source, newAnchor, newEnd);

            assertThat(copy).isNotSameAs(source);
            assertThat(copy.getClass()).isEqualTo(source.getClass());
            assertThat(copy.getAnchorElement()).isSameAs(newAnchor);
            assertThat(copy.getEndElement()).isSameAs(newEnd);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("kindCases")
        void testACopyCarriesTheUserOffsetsOfItsSource(KindCase testCase) {
            var source = testCase.newSource();
            source.setUserOffset(USER_OFFSET);

            var copy = copyOver(source, quaver(), quaver());

            assertThat(copy.getUserOffset()).isEqualTo(USER_OFFSET);
        }

        @ParameterizedTest
        @EnumSource(Hairpin.Kind.class)
        void testAHairpinCopyKeepsItsKind(Hairpin.Kind kind) {
            var source = hairpinOver(lineOfQuavers(COPY_LINE_LENGTH), kind, COPIED);

            var copy = (Hairpin) copyOver(source, quaver(), quaver());

            assertThat(copy.getKind()).isEqualTo(kind);
        }

        @Test
        void testCasesCoverEveryConcreteSpanKind() {
            var permittedKinds = Span.class.getPermittedSubclasses();

            assertThat(permittedKinds).as("every permitted kind is a leaf, so each is a kind a row must cover")
                .allSatisfy(kind -> assertThat(kind.getPermittedSubclasses()).isNull());
            assertThat(kindCases().<Class<?>>map(KindCase::kind).distinct())
                .containsExactlyInAnyOrder(permittedKinds);
        }

        static Stream<KindCase> kindCases() {
            return Stream.of(
                new KindCase("a beam", Beam.class, line -> beamOver(line, COPIED)),
                new KindCase("a trill", Trill.class, line -> trillOver(line, COPIED)),
                new KindCase("a tuplet", Tuplet.class, line -> dupletOver(line, COPIED, NoteValue.EIGHTH)),
                new KindCase("a crescendo", Hairpin.class,
                    line -> hairpinOver(line, Hairpin.Kind.CRESCENDO, COPIED)),
                new KindCase("a diminuendo", Hairpin.class,
                    line -> hairpinOver(line, Hairpin.Kind.DIMINUENDO, COPIED)),
                new KindCase("an ending", Ending.class, Copying::newEndingLine, Copying::endingOnLine)
            );
        }

        /** An empty line of a real song, which an ending needs for its section rule. */
        private static Line newEndingLine() {
            return editableLine();
        }

        /** An ending over the whole of {@code line}, to which it adds a note, a right repeat and two notes. */
        private static Ending endingOnLine(Line line) {
            line.getSong().withoutMutationTracking(() -> {
                line.addElement(crotchet());
                line.addElement(repeatRight());
                line.addElement(crotchet());
                line.addElement(crotchet());
            });

            return endingOver(line, wholeRangeOf(line));
        }

        @Test
        void testATupletCopyKeepsTheGradeAndTheRatio() {
            var source = dupletOver(lineOfQuavers(COPY_LINE_LENGTH), COPIED, NoteValue.EIGHTH);

            var copy = (Tuplet) source.copy(quaver(), quaver());

            assertThat(copy.getGrade()).isEqualTo(source.getGrade());
            assertThat(copy.getRatio()).isEqualTo(source.getRatio());
        }

        /** Copies {@code source} over the given elements, which must suit its endpoint type. */
        private static <E extends StaffElement> Span<E> copyOver(
            Span<E> source, StaffElement anchor, StaffElement end
        ) {
            return source.copy(source.narrowEndpoint(anchor), source.narrowEndpoint(end));
        }
    }

    /**
     * What each {@link Span.RangePredicate} factory on {@link Span} answers for a span's own
     * anchor-to-end range.
     */
    @Nested
    class RangePredicates {

        /** The range and the element every case asks about. */
        private static final ElementRange RANGE = new ElementRange(2, 4);
        private static final int ELEMENT = 3;

        private static final int BEFORE_RANGE = 0;
        private static final int AFTER_RANGE = 6;

        /**
         * One predicate asked about one span range.
         *
         * @param description the case, as the test's display name
         * @param predicate   the predicate under test
         * @param spanRange   the span's own anchor-to-end range
         * @param expected    what the predicate answers
         */
        private record PredicateCase(
            String description,
            Span.RangePredicate predicate,
            ElementRange spanRange,
            boolean expected
        ) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("predicateCases")
        void testEachPredicateAnswersAsItsFactoryStates(PredicateCase testCase) {
            assertThat(testCase.predicate().test(testCase.spanRange()))
                .isEqualTo(testCase.expected());
        }

        static Stream<PredicateCase> predicateCases() {
            var insertion = Span.straddling(new StaffElementRun.InsertionTarget.AtIndex(ELEMENT));
            var replacement = Span.straddling(new StaffElementRun.InsertionTarget.Replacing(
                lineOfQuavers(AFTER_RANGE + 1).effectiveRange(RANGE)));

            return Stream.of(
                new PredicateCase("containing: an element inside the span",
                    Span.containing(ELEMENT), RANGE, true),
                new PredicateCase("containing: an element on an endpoint",
                    Span.containing(RANGE.begin()), RANGE, true),
                new PredicateCase("containing: an element on the end endpoint",
                    Span.containing(RANGE.end()), RANGE, true),
                new PredicateCase("containing: an element past the end",
                    Span.containing(AFTER_RANGE), RANGE, false),

                new PredicateCase("overlapping: a span sharing one element",
                    Span.overlapping(RANGE), new ElementRange(BEFORE_RANGE, RANGE.begin()), true),
                new PredicateCase("overlapping: a span wholly before",
                    Span.overlapping(RANGE), new ElementRange(BEFORE_RANGE, BEFORE_RANGE + 1), false),

                new PredicateCase("beyond an endpoint: a span ending on the range's first element",
                    Span.overlappingBeyondEndpoint(RANGE), new ElementRange(BEFORE_RANGE, RANGE.begin()), false),
                new PredicateCase("beyond an endpoint: a span anchored on the range's last element",
                    Span.overlappingBeyondEndpoint(RANGE), new ElementRange(RANGE.end(), AFTER_RANGE), false),
                new PredicateCase("beyond an endpoint: a span reaching past the range's first element",
                    Span.overlappingBeyondEndpoint(RANGE), new ElementRange(BEFORE_RANGE, ELEMENT), true),

                new PredicateCase("strictly containing: an element inside the span",
                    Span.strictlyContaining(ELEMENT), RANGE, true),
                new PredicateCase("strictly containing: an element on the anchor",
                    Span.strictlyContaining(RANGE.begin()), RANGE, false),
                new PredicateCase("strictly containing: an element on the end",
                    Span.strictlyContaining(RANGE.end()), RANGE, false),

                new PredicateCase("exactly: the range itself",
                    Span.exactly(RANGE), RANGE, true),
                new PredicateCase("exactly: a span one element longer",
                    Span.exactly(RANGE), new ElementRange(RANGE.begin(), RANGE.end() + 1), false),

                new PredicateCase("anchored at: a span anchored there",
                    Span.anchoredAt(ELEMENT), new ElementRange(ELEMENT, AFTER_RANGE), true),
                new PredicateCase("anchored at: a span ending there",
                    Span.anchoredAt(ELEMENT), new ElementRange(BEFORE_RANGE, ELEMENT), false),

                new PredicateCase("ending at: a span ending there",
                    Span.endingAt(ELEMENT), new ElementRange(BEFORE_RANGE, ELEMENT), true),
                new PredicateCase("ending at: a span anchored there",
                    Span.endingAt(ELEMENT), new ElementRange(ELEMENT, AFTER_RANGE), false),

                new PredicateCase("straddling an insertion: a span from before it to the element it lands on",
                    insertion, new ElementRange(BEFORE_RANGE, ELEMENT), true),
                new PredicateCase("straddling an insertion: a span anchored where it lands",
                    insertion, new ElementRange(ELEMENT, AFTER_RANGE), false),
                new PredicateCase("straddling an insertion: a span ending before it",
                    insertion, new ElementRange(BEFORE_RANGE, RANGE.begin()), false),

                new PredicateCase("straddling a replacement: a span from before the deleted range to past it",
                    replacement, new ElementRange(BEFORE_RANGE, AFTER_RANGE), true),
                new PredicateCase("straddling a replacement: a span ending on the deleted range's last element",
                    replacement, new ElementRange(BEFORE_RANGE, RANGE.end()), false),
                new PredicateCase(
                    "straddling a replacement: a span ending on the first element after the deleted range",
                    replacement, new ElementRange(BEFORE_RANGE, RANGE.end() + 1), true),
                new PredicateCase("straddling a replacement: a span ending inside the deleted range",
                    replacement, new ElementRange(BEFORE_RANGE, ELEMENT), false),
                new PredicateCase("straddling a replacement: a span wholly inside the deleted range",
                    replacement, RANGE, false)
            );
        }
    }
}
