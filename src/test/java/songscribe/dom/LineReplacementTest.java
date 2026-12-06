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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.undo.MutationReplayer;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.BatchReplay.NO_FONT_CHANGES;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * How {@link Line#replace} repairs the lyric chains around the element it replaces, as its Javadoc
 * states: the type of the new element decides whether a chain ends at it or closes up across it, a
 * new element that cannot bear a syllable drops the replaced lyric, and a new element that keeps the
 * lyric changes no chain. Undo of the replacement restores the line.
 */
class LineReplacementTest extends UnitTest {

    private static final int REPLACED_INDEX = 1;

    private static final int LAST_INDEX = 2;

    private static final String FIRST_SYLLABLE = "hal";

    private static final String MIDDLE_SYLLABLE = "ri";

    private static final String LAST_SYLLABLE = "le";

    private static final String NEXT_WORD = "la";

    /**
     * The types that no row replaces a barline inside a chain with. A final double barline stands
     * only last on the last line of a song, so it cannot stand between two lyrics. A key change
     * stands only behind a barline, so it cannot take the place of one.
     */
    private static final Set<ElementType> NOT_PLACEABLE_FOR_A_BARLINE_INSIDE_A_CHAIN =
        EnumSet.of(ElementType.FINAL_DOUBLE_BARLINE, ElementType.KEY_CHANGE);

    /**
     * The staff position of the note after the replaced barline: not the default one that a note
     * converted from the barline takes, so a grace note there does not sound the pitch of the note
     * after it, which the song does not hold ({@link SamePitchRule}).
     */
    private static final int AFTER_BARLINE_STAFF_POSITION = 1;

    /** The chain that runs over the replaced barline. */
    private enum ChainKind {
        WORD {
            @Override
            List<StaffElement> elements() {
                return List.of(syllable(FIRST_SYLLABLE, SyllableEnd.CONTINUES), singleBarline(),
                    afterBarline(new Lyric.Syllable(Song.Script.LATIN, text(LAST_SYLLABLE), SyllableEnd.WORD_END)));
            }

            @Override
            List<String> notationAfterReplacement(ElementType newType) {
                return newType.interruptsLyricChain()
                    ? List.of("hal", "", "le")
                    : List.of("hal-", "", "le");
            }
        },
        MELISMA {
            @Override
            List<StaffElement> elements() {
                return List.of(syllable(FIRST_SYLLABLE, SyllableEnd.MELISMA), singleBarline(),
                    afterBarline(new Lyric.Carrier(Song.Script.LATIN, Lyric.Carrier.Kind.MELISMA_END)));
            }

            @Override
            List<String> notationAfterReplacement(ElementType newType) {
                return newType.interruptsLyricChain()
                    ? List.of("hal", "", "")
                    : List.of("hal_", "", "|");
            }
        };

        /** New elements on each call: a word or a melisma over a barline at {@link #REPLACED_INDEX}. */
        abstract List<StaffElement> elements();

        abstract List<String> notationAfterReplacement(ElementType newType);

        private static NoteElement afterBarline(Lyric lyric) {
            return withLyric(StaffElementFactory.note(AFTER_BARLINE_STAFF_POSITION), lyric);
        }
    }

    /**
     * One replacement in a one-line song.
     *
     * @param description      the case, as the test's display name
     * @param elements         the line's elements, in order
     * @param index            the index of the replaced element
     * @param newType          the type the replaced element is converted to
     * @param expectedNotation the line's {@link LyricNotes#notation(Line)} after the replacement
     */
    private record ReplacementCase(
        String description,
        Supplier<List<StaffElement>> elements,
        int index,
        ElementType newType,
        List<String> expectedNotation
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("replacementCases")
    void testAReplacementRepairsTheLyricChainsAsTheNewElementDecidesAndUndoRestoresThem(ReplacementCase testCase) {
        var song = songOfLines(testCase.elements().get());
        var line = song.getLine(0);
        var before = notation(line);
        var replacing = StaffElement.convertedFrom(testCase.newType(), line.getElement(testCase.index()));
        var recorder = new BatchRecorder();

        try {
            song.withModification(
                () -> line.replace(ElementChange.Replacement.single(line, testCase.index(), replacing)));

            assertThat(notation(line)).containsExactlyElementsOf(testCase.expectedNotation());

            MutationReplayer.undoBatch(song, NO_FONT_CHANGES, recorder.batches().getFirst());

            assertThat(notation(line)).as("undo restores the lyrics").containsExactlyElementsOf(before);
        } finally {
            recorder.dispose();
        }
    }

    static Stream<ReplacementCase> replacementCases() {
        return Stream.of(barlineReplacementRows(), syllableDroppingRows(), lyricKeepingRows())
            .flatMap(rows -> rows);
    }

    /**
     * Every type a barline inside a chain can be converted to, in a word and in a melisma. A type
     * that interrupts lyric chains ends the chain at it; every other type, a note included, leaves
     * the chain running across it.
     */
    private static Stream<ReplacementCase> barlineReplacementRows() {
        return Stream.of(ElementType.values())
            .filter(type -> !NOT_PLACEABLE_FOR_A_BARLINE_INSIDE_A_CHAIN.contains(type))
            .flatMap(type -> Stream.of(ChainKind.values()).map(kind -> new ReplacementCase(
                type + " replaces a barline inside a " + kind,
                kind::elements,
                REPLACED_INDEX,
                type,
                kind.notationAfterReplacement(type))));
    }

    /** A crotchet rest cannot bear a syllable, so the chain closes up as on a deletion. */
    private static Stream<ReplacementCase> syllableDroppingRows() {
        return Stream.of(
            new ReplacementCase("a rest replaces the middle syllable of a word",
                LineReplacementTest::threeSyllableWord, REPLACED_INDEX, ElementType.CROTCHET_REST,
                List.of("hal-", "", "le")),
            new ReplacementCase("a rest replaces the last syllable of a word",
                () -> List.of(syllable(FIRST_SYLLABLE, SyllableEnd.CONTINUES),
                    syllable(MIDDLE_SYLLABLE, SyllableEnd.WORD_END), syllable(NEXT_WORD, SyllableEnd.WORD_END)),
                REPLACED_INDEX, ElementType.CROTCHET_REST,
                List.of("hal", "", "la")),
            new ReplacementCase("a rest replaces a carrier inside a melisma",
                LineReplacementTest::melismaOverThreeNotes, REPLACED_INDEX, ElementType.CROTCHET_REST,
                List.of("hal_", "", "|")),
            new ReplacementCase("a rest replaces the stop carrier of a melisma",
                LineReplacementTest::melismaOverThreeNotes, LAST_INDEX, ElementType.CROTCHET_REST,
                List.of("hal_", "|", "")),
            new ReplacementCase("a rest replaces the syllable of a melisma",
                LineReplacementTest::melismaOverThreeNotes, 0, ElementType.CROTCHET_REST,
                List.of("", "", ""))
        );
    }

    /** A note converted to another duration keeps its lyric. */
    private static Stream<ReplacementCase> lyricKeepingRows() {
        return Stream.of(
            new ReplacementCase("a quaver replaces the middle syllable of a word",
                LineReplacementTest::threeSyllableWord, REPLACED_INDEX, ElementType.QUAVER,
                List.of("hal-", "ri-", "le")),
            new ReplacementCase("a quaver replaces a carrier inside a melisma",
                LineReplacementTest::melismaOverThreeNotes, REPLACED_INDEX, ElementType.QUAVER,
                List.of("hal_", "~", "|"))
        );
    }

    private static List<StaffElement> threeSyllableWord() {
        return List.of(syllable(FIRST_SYLLABLE, SyllableEnd.CONTINUES), syllable(MIDDLE_SYLLABLE, SyllableEnd.CONTINUES),
            syllable(LAST_SYLLABLE, SyllableEnd.WORD_END));
    }

    private static List<StaffElement> melismaOverThreeNotes() {
        return List.of(syllable(FIRST_SYLLABLE, SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA_END));
    }
}
