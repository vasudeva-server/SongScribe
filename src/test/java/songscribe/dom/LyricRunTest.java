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
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.undo.MutationReplayer;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.BatchReplay.NO_FONT_CHANGES;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.demiSemiquaverRest;
import static songscribe.dom.StaffElementFactory.doubleBarline;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.minim;
import static songscribe.dom.StaffElementFactory.minimRest;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverRest;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatLeftRight;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.semibreve;
import static songscribe.dom.StaffElementFactory.semibreveRest;
import static songscribe.dom.StaffElementFactory.semiquaver;
import static songscribe.dom.StaffElementFactory.semiquaverRest;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * Which insertions break a word or a melisma and which are transparent to one, as
 * {@link ElementType#interruptsLyricChain()}'s Javadoc and the rule in {@code guides/subsystems/lyrics.md}
 * under <em>Rules</em> that begins "Continue a word and a melisma across a line break" state them:
 * on one line, and at a line break that a word crosses, where undo restores the word.
 */
class LyricRunTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    /** The index every insertion here lands at unless its row says otherwise: after the first element. */
    private static final int INSERTION_INDEX = 1;

    private static final int AFTER_SECOND_ELEMENT = 2;

    private static final String FIRST_SYLLABLE = "hal";

    private static final String LAST_SYLLABLE = "le";

    private static final String RUN_SYLLABLE = "la";

    private static final String OPENING_BROKEN = "hal";

    private static final String OPENING_CONTINUING = "hal-";

    /** Inserts into the one line of a song, inside a modification bracket where the row needs one. */
    @FunctionalInterface
    private interface InsertStep {
        void insert(Song song, Line line);
    }

    /**
     * One insertion into a one-line song.
     *
     * @param description      the case, as the test's display name
     * @param elements         the line's elements, in order
     * @param step             the insertion
     * @param expectedNotation the line's {@link LyricNotes#notation(Line)} afterwards
     */
    private record InsertionCase(
        String description, List<StaffElement> elements, InsertStep step, List<String> expectedNotation
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * An {@link InsertionCase} that inserts one element of {@code type}.
     *
     * @param type the type of the inserted element
     * @param row  the case
     */
    private record ElementTypeRow(ElementType type, InsertionCase row) {}

    /** One element to insert, with the name its row reports. */
    private record InsertedElement(String description, Supplier<StaffElement> element) {}

    /**
     * The types whose rows are missing from {@link #elementTypeRows()}: a final double barline may
     * only be appended to the last line of a song, so no insertion between two notes can place one.
     */
    private static final Set<ElementType> NOT_INSERTABLE_BETWEEN_TWO_NOTES =
        EnumSet.of(ElementType.FINAL_DOUBLE_BARLINE);

    @ParameterizedTest(name = "{0}")
    @MethodSource("insertionCases")
    void testAnInsertionBreaksOrSparesAWordAndAMelismaAsTheInsertedElementsTypeDecides(InsertionCase testCase) {
        var song = songOfLines(testCase.elements());
        var line = song.getLine(FIRST_LINE);

        testCase.step().insert(song, line);

        assertThat(notation(line)).containsExactlyElementsOf(testCase.expectedNotation());
    }

    /**
     * Fails when an {@link ElementType} has no row in {@link #elementTypeRows()}. The types in
     * {@link #NOT_INSERTABLE_BETWEEN_TWO_NOTES} have none: a final double barline may only be
     * appended to the last line of a song, so no insertion between two notes can place one.
     */
    @Test
    void testTheElementTypeRowsCoverEveryElementTypeAnInsertionCanPlaceBetweenTwoNotes() {
        var expected = Stream.of(ElementType.values())
            .filter(type -> !NOT_INSERTABLE_BETWEEN_TWO_NOTES.contains(type))
            .toList();

        assertThat(elementTypeRows().map(ElementTypeRow::type)).containsExactlyInAnyOrderElementsOf(expected);
    }

    static Stream<InsertionCase> insertionCases() {
        return Stream.of(
            elementTypeRows().map(ElementTypeRow::row),
            melismaRows(),
            distantNeighborRows(),
            insertedRunRows(),
            Stream.of(untrackedInsertionRow()),
            wordCarrierRows()
        ).flatMap(rows -> rows);
    }

    private static Stream<ElementTypeRow> elementTypeRows() {
        return Stream.of(
            typeRow(semibreve(), List.of("hal", "", "le")),
            typeRow(minim(), List.of("hal", "", "le")),
            typeRow(crotchet(), List.of("hal", "", "le")),
            typeRow(quaver(), List.of("hal", "", "le")),
            typeRow(semiquaver(), List.of("hal", "", "le")),
            typeRow(demiSemiquaver(), List.of("hal", "", "le")),
            typeRow(graceQuaver(), List.of("hal", "", "le")),
            typeRow(repeatLeft(), List.of("hal", "", "le")),
            typeRow(repeatRight(), List.of("hal", "", "le")),
            typeRow(repeatLeftRight(), List.of("hal", "", "le")),
            typeRow(semibreveRest(), List.of("hal-", "", "le")),
            typeRow(minimRest(), List.of("hal-", "", "le")),
            typeRow(crotchetRest(), List.of("hal-", "", "le")),
            typeRow(quaverRest(), List.of("hal-", "", "le")),
            typeRow(semiquaverRest(), List.of("hal-", "", "le")),
            typeRow(demiSemiquaverRest(), List.of("hal-", "", "le")),
            typeRow(breathMark(), List.of("hal-", "", "le")),
            typeRow(singleBarline(), List.of("hal-", "", "le")),
            typeRow(doubleBarline(), List.of("hal-", "", "le")),
            typeRow(keyChange(Key.TWO_SHARPS), List.of("hal-", "", "", "le"), singleBarline())
        );
    }

    /**
     * @param inserted       the element inserted between the word's two syllables
     * @param expected       the line afterwards
     * @param leadingContext the elements that must stand in front of {@code inserted} for the line to
     *                       admit it, such as the barline a key change stands behind
     */
    private static ElementTypeRow typeRow(
        StaffElement inserted, List<String> expected, StaffElement... leadingContext
    ) {
        var context = List.of(leadingContext);
        var elements = new ArrayList<StaffElement>();

        elements.add(syllable(FIRST_SYLLABLE, SyllableEnd.CONTINUES));
        elements.addAll(context);
        elements.add(syllable(LAST_SYLLABLE, SyllableEnd.WORD_END));

        var type = inserted.getType();

        return new ElementTypeRow(type, new InsertionCase(
            type + " inserted inside a hyphenated word",
            elements,
            insertingAt(INSERTION_INDEX + context.size(), List.of(inserted)),
            expected));
    }

    private static Stream<InsertionCase> melismaRows() {
        return Stream.of(
            new InsertionCase("a rest inserted inside a melisma leaves it running",
                melisma(),
                insertingAt(INSERTION_INDEX, List.of(crotchetRest())),
                List.of("hal_", "", "|")),
            new InsertionCase("a note inserted inside a melisma breaks it and removes its carrier",
                melisma(),
                insertingAt(INSERTION_INDEX, List.of(crotchet())),
                List.of("hal", "", ""))
        );
    }

    private static List<StaffElement> melisma() {
        return List.of(syllable(FIRST_SYLLABLE, SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA_END));
    }

    private static Stream<InsertionCase> distantNeighborRows() {
        return Stream.of(
            new InsertionCase("the word ends on a syllable standing past a barline before the insertion",
                List.of(syllable(FIRST_SYLLABLE, SyllableEnd.CONTINUES), singleBarline(),
                    syllable(LAST_SYLLABLE, SyllableEnd.WORD_END)),
                insertingAt(AFTER_SECOND_ELEMENT, List.of(crotchet())),
                List.of("hal", "", "", "le")),
            new InsertionCase("a new word starts on a syllable standing past a rest after the insertion",
                List.of(syllable(FIRST_SYLLABLE, SyllableEnd.CONTINUES), crotchetRest(),
                    syllable(LAST_SYLLABLE, SyllableEnd.WORD_END)),
                insertingAt(INSERTION_INDEX, List.of(crotchet())),
                List.of("hal", "", "", "le")),
            new InsertionCase("the melisma breaks past a rest on either side of the insertion",
                List.of(syllable(FIRST_SYLLABLE, SyllableEnd.MELISMA), crotchetRest(), crotchetRest(),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)),
                insertingAt(AFTER_SECOND_ELEMENT, List.of(crotchet())),
                List.of("hal", "", "", "", ""))
        );
    }

    private static Stream<InsertionCase> insertedRunRows() {
        return Stream.of(
            new InsertionCase("a run mixing a barline with a note breaks the word",
                twoContinuingSyllables(),
                insertingAt(INSERTION_INDEX, List.of(singleBarline(), crotchet())),
                List.of("la", "", "", "la-")),
            new InsertionCase("a run of a barline and a key change leaves the word whole",
                twoContinuingSyllables(),
                insertingAt(INSERTION_INDEX, List.of(singleBarline(), keyChange(Key.TWO_SHARPS))),
                List.of("la-", "", "", "la-"))
        );
    }

    private static List<StaffElement> twoContinuingSyllables() {
        return List.of(syllable(RUN_SYLLABLE, SyllableEnd.CONTINUES), syllable(RUN_SYLLABLE, SyllableEnd.CONTINUES));
    }

    private static InsertionCase untrackedInsertionRow() {
        return new InsertionCase("a paired grace note inserted untracked before a melisma's stop leaves no stop on it",
            List.of(syllable(RUN_SYLLABLE, SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA_END), crotchet()),
            (song, line) -> {
                var provisional = line.insertProvisionally(INSERTION_INDEX, pairedGrace(null));
                song.withModification(provisional::commit);
            },
            List.of("la", "", "", ""));
    }

    private static Stream<InsertionCase> wordCarrierRows() {
        return Stream.of(
            new InsertionCase("a note inserted after a word's carrier ends the word and removes its carriers",
                wordWithCarrier(),
                insertingAt(AFTER_SECOND_ELEMENT, List.of(crotchet())),
                List.of("la", "", "", "la")),
            new InsertionCase("a paired grace note inserted untracked inside a word ends the word and removes its carriers",
                wordWithCarrier(),
                (song, line) -> {
                    var provisional = line.insertProvisionally(INSERTION_INDEX, pairedGrace(null));
                    song.withModification(provisional::commit);
                },
                List.of("la", "", "", "la"))
        );
    }

    private static List<StaffElement> wordWithCarrier() {
        return List.of(
            syllable(RUN_SYLLABLE, SyllableEnd.CONTINUES),
            carrier(Lyric.Carrier.Kind.HYPHEN),
            syllable(RUN_SYLLABLE, SyllableEnd.WORD_END));
    }

    private static InsertStep insertingAt(int index, List<StaffElement> run) {
        return (song, line) -> song.withModification(() -> line.insertRun(index, run));
    }

    static Stream<InsertedElement> transparentElements() {
        return Stream.of(
            new InsertedElement("a rest bears a carrier but never a syllable", StaffElementFactory::crotchetRest),
            new InsertedElement("a barline", StaffElementFactory::singleBarline),
            new InsertedElement("a breath mark", StaffElementFactory::breathMark),
            new InsertedElement("a key change", () -> keyChange(Key.NO_ACCIDENTALS))
        );
    }

    static Stream<InsertedElement> interruptingElements() {
        return Stream.of(
            new InsertedElement("a note is a syllable slot arriving empty", StaffElementFactory::crotchet),
            new InsertedElement("a grace note is one too", StaffElementFactory::graceQuaver),
            new InsertedElement("a repeat ends a section, so nothing runs through it",
                StaffElementFactory::repeatLeft)
        );
    }

    /** The gap at a line break that an insertion lands in. */
    private enum LineBreakGap {
        END_OF_FIRST_LINE {
            @Override
            void insert(Song song, StaffElement element) {
                var line = song.getLine(FIRST_LINE);
                line.insertRun(line.elementCount(), List.of(element));
            }

            @Override
            int closingIndexAfterInsertion() {
                return 0;
            }
        },
        START_OF_SECOND_LINE {
            @Override
            void insert(Song song, StaffElement element) {
                song.getLine(SECOND_LINE).insertRun(0, List.of(element));
            }

            @Override
            int closingIndexAfterInsertion() {
                return 1;
            }
        };

        abstract void insert(Song song, StaffElement element);

        /** Where the second line's syllable stands once the element is in. */
        abstract int closingIndexAfterInsertion();
    }

    /**
     * One element inserted at a line break that a word crosses, and what the word's first syllable
     * then reads as.
     *
     * @param gap             where the element lands
     * @param element         the element
     * @param openingNotation the first line's syllable afterwards
     */
    private record LineBreakInsertion(LineBreakGap gap, InsertedElement element, String openingNotation) {

        @Override
        public String toString() {
            return element.description() + ", at the " + gap;
        }
    }

    static Stream<LineBreakInsertion> lineBreakInsertions() {
        return Stream.of(LineBreakGap.values()).flatMap(gap -> Stream.concat(
            interruptingElements().map(element -> new LineBreakInsertion(gap, element, OPENING_BROKEN)),
            transparentElements().map(element -> new LineBreakInsertion(gap, element, OPENING_CONTINUING))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineBreakInsertions")
    void testAnInsertionAtALineBreakBreaksAWordCrossingItAsWithinALineAndUndoRestoresTheWord(
        LineBreakInsertion testCase
    ) {
        var song = songOfLines(List.of(List.of(syllable(FIRST_SYLLABLE, SyllableEnd.CONTINUES)),
            List.of(syllable(LAST_SYLLABLE, SyllableEnd.WORD_END))));
        var recorder = new BatchRecorder();

        try {
            song.withModification(() -> testCase.gap().insert(song, testCase.element().element().get()));

            assertThat(notation(song.getLine(FIRST_LINE)).getFirst()).isEqualTo(testCase.openingNotation());
            assertThat(notation(song.getLine(SECOND_LINE)).get(testCase.gap().closingIndexAfterInsertion()))
                .isEqualTo(LAST_SYLLABLE);

            MutationReplayer.undoBatch(song, NO_FONT_CHANGES, recorder.batches().getFirst());

            assertThat(notation(song.getLine(FIRST_LINE)).getFirst())
                .as("undo reopens the word")
                .isEqualTo(OPENING_CONTINUING);
            assertThat(notation(song.getLine(SECOND_LINE)).getFirst())
                .as("and closes it on the next line")
                .isEqualTo(LAST_SYLLABLE);
        } finally {
            recorder.dispose();
        }
    }
}
