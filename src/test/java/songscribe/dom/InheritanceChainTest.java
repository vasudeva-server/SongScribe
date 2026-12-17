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
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.Mutation;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * Which lines a key reaches: {@link KeyInheritance#inheritanceFrom}, the one statement of the rule that a
 * key runs forward to the first line with a key of its own, and {@link KeyInheritance#keyMoveReach}, which
 * a view reads to learn which lines to re-solve after a key move.
 *
 * <p>Every case runs against the same shape of song, so each answer can be told from its
 * neighbors: a first line in the document key, an inheriting line leaving off in another key by
 * way of a mid-line key change, a plain inheriting line, a line with a key of its own, and a last
 * line inheriting from it.
 */
class InheritanceChainTest extends UnitTest {

    /** The key line 0 establishes. */
    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    /** The key the second line's mid-line key change leaves it in. */
    private static final Key MID_LINE_KEY = Key.THREE_FLATS;

    /** The key the fourth line establishes for itself. */
    private static final Key OWN_KEY = Key.ONE_SHARP;

    /** A key no line of the song is in, so an answer carrying it came from the caller. */
    private static final Key SUPPOSED_KEY = Key.TWO_SHARPS;

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;
    private static final int KEYED_LINE = 3;
    private static final int LAST_LINE = 4;

    /** Where the second line's key change stands: after a note and the barline that precedes it. */
    private static final int KEY_CHANGE_INDEX = 2;

    /**
     * One expected line of a chain: one that inherits, or the one that stops the chain.
     *
     * @param lineIndex    the line's index
     * @param inheritedKey the key it must be reported inheriting
     */
    private record Link(int lineIndex, Key inheritedKey) {}

    /**
     * One chain query, and the chain it must answer.
     *
     * @param description        the case, which doubles as the parameterized display name
     * @param originIndex        the line the chain starts after
     * @param originEndKey       the key to suppose that line leaves off in
     * @param expectedInheriting the inheriting lines, in song order
     * @param expectedStop       the line that stops the chain, or null when none does
     */
    private record ChainCase(
        String description,
        int originIndex,
        Key originEndKey,
        List<Link> expectedInheriting,
        @Nullable Link expectedStop) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * One edit, and the record of it whose reach is asked for.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param edit        makes one edit, in a modification bracket of its own
     * @param askedAbout  accepts exactly one record of the batch the edit delivers
     */
    private record RecordedEdit(String description, Consumer<Song> edit, Predicate<Mutation> askedAbout) {

        /** The reach, in {@code song} as the edit leaves it, of the record the song made. */
        List<Line> makeAndAskReach(Song song) {
            var recorder = new BatchRecorder();

            try {
                edit.accept(song);

                assertThat(recorder.batches()).as("the batches the edit delivers").hasSize(1);
                var records = recorder.batches().getFirst().stream().filter(askedAbout).toList();
                assertThat(records).as("the records asked about").hasSize(1);

                return song.keyInheritance().keyMoveReach(records.getFirst());
            } finally {
                recorder.dispose();
            }
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * One edit that moves a key, and the lines the move reaches.
     *
     * @param expected the indices of the lines reached, in song order, in the song as the edit
     *                 leaves it
     */
    private record ReachCase(RecordedEdit edit, List<Integer> expected) {

        @Override
        public String toString() {
            return edit.toString();
        }
    }

    private Song chainSong;

    @BeforeAll
    void buildChainSong() {
        chainSong = fiveLineSong();
    }

    /** The song every case runs against; see the class Javadoc for its shape. */
    private static Song fiveLineSong() {
        return buildSong(
            line -> {
                line.line().setKey(DOCUMENT_KEY);
                line.append(crotchet());
            },
            line -> notesAroundKeyChange(line, MID_LINE_KEY),
            line -> line.append(crotchet()),
            line -> {
                line.line().setKey(OWN_KEY);
                line.append(crotchet());
            },
            line -> line.append(crotchet()));
    }

    static Stream<ChainCase> chainCases() {
        return Stream.of(
            new ChainCase(
                "carried through a mid-line key change to the first line with a key of its own",
                FIRST_LINE, SUPPOSED_KEY,
                List.of(new Link(SECOND_LINE, SUPPOSED_KEY), new Link(THIRD_LINE, MID_LINE_KEY)),
                new Link(KEYED_LINE, MID_LINE_KEY)),
            new ChainCase(
                "started from the supposed end key rather than the one the origin leaves off in",
                THIRD_LINE, SUPPOSED_KEY,
                List.of(),
                new Link(KEYED_LINE, SUPPOSED_KEY)),
            new ChainCase(
                "run to the end of the song when no later line has a key of its own",
                KEYED_LINE, OWN_KEY,
                List.of(new Link(LAST_LINE, OWN_KEY)),
                null),
            new ChainCase(
                "empty after the last line",
                LAST_LINE, OWN_KEY,
                List.of(),
                null));
    }

    static Stream<ReachCase> reachCases() {
        return Stream.of(
            new ReachCase(
                new RecordedEdit(
                    "a line's own key reaches the line before it, itself, and every line inheriting past "
                        + "it, whether or not that line's key moved",
                    song -> song.withModification(() -> song.getLine(SECOND_LINE).setKey(SUPPOSED_KEY)),
                    LineKeyChange.class::isInstance),
                List.of(FIRST_LINE, SECOND_LINE, THIRD_LINE)),
            new ReachCase(
                new RecordedEdit(
                    "a mid-line key change reaches its own line and the lines inheriting past it",
                    song -> song.withModification(() -> {
                        var line = song.getLine(SECOND_LINE);
                        line.addElement(singleBarline());
                        line.addElement(keyChange(SUPPOSED_KEY));
                        line.addElement(crotchet());
                    }),
                    mutation -> mutation instanceof ElementInsertion insertion
                        && insertion.element().getType().isKeyChange()),
                List.of(SECOND_LINE, THIRD_LINE)),
            new ReachCase(
                new RecordedEdit(
                    "an empty line inserted reaches the line before it, itself, and the line that inherits "
                        + "past it",
                    song -> song.withModification(() -> song.insertEmptyLine(THIRD_LINE)),
                    LineInsertion.class::isInstance),
                List.of(SECOND_LINE, THIRD_LINE, KEYED_LINE)),
            new ReachCase(
                new RecordedEdit(
                    "a mid-line key change deleted reaches its own line and the lines inheriting past it",
                    song -> {
                        var line = song.getLine(SECOND_LINE);
                        song.withModification(() -> line.deleteRange(line.effectiveRange(
                            StaffElementRun.ElementRange.single(KEY_CHANGE_INDEX))));
                    },
                    mutation -> mutation instanceof ElementDeletion deletion
                        && deletion.deletedElements().stream().anyMatch(element -> element.getType().isKeyChange())),
                List.of(SECOND_LINE, THIRD_LINE)),
            new ReachCase(
                new RecordedEdit(
                    "a mid-line key change edited in place reaches its own line and the lines inheriting "
                        + "past it",
                    song -> {
                        var line = song.getLine(SECOND_LINE);
                        var keyChange = (KeyChangeElement) line.getElement(KEY_CHANGE_INDEX);
                        song.withModification(() -> line.modifyElement(
                            KEY_CHANGE_INDEX, ElementField.KEY, () -> keyChange.setKey(SUPPOSED_KEY)));
                    },
                    mutation -> mutation instanceof ElementModification modification
                        && modification.fields().contains(ElementField.KEY)),
                List.of(SECOND_LINE, THIRD_LINE)),
            new ReachCase(
                new RecordedEdit(
                    "a line deleted reaches the line before it and the lines that inherit past that line",
                    song -> song.withModification(() -> song.deleteLine(SECOND_LINE)),
                    LineDeletion.class::isInstance),
                List.of(FIRST_LINE, SECOND_LINE)),
            new ReachCase(
                new RecordedEdit(
                    "the own key of the first line reaches itself and every line inheriting past it",
                    song -> song.withModification(() -> song.getLine(FIRST_LINE).setKey(SUPPOSED_KEY)),
                    LineKeyChange.class::isInstance),
                List.of(FIRST_LINE, SECOND_LINE, THIRD_LINE)));
    }

    static Stream<RecordedEdit> editsReachingNoLine() {
        return Stream.of(
            new RecordedEdit(
                "a deletion of the last line, once a later deletion in the same batch has removed the "
                    + "line it re-derives from",
                song -> song.withModification(() -> {
                    song.deleteLine(LAST_LINE);
                    song.deleteLine(KEYED_LINE);
                }),
                mutation -> mutation instanceof LineDeletion deletion && deletion.lineIndex() == LAST_LINE),
            new RecordedEdit(
                "an insertion of a note",
                song -> song.withModification(() -> song.getLine(THIRD_LINE).addElement(crotchet())),
                ElementInsertion.class::isInstance));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainCases")
    void testTheChainRunsFromTheLineAfterTheOriginThroughTheFirstLineWithAKeyOfItsOwn(ChainCase testCase) {
        var chain = chainSong.keyInheritance().inheritanceFrom(
            chainSong.getLine(testCase.originIndex()), testCase.originEndKey());

        var expectedStop = testCase.expectedStop();
        var expected = new KeyInheritance.InheritanceChain(
            testCase.expectedInheriting().stream()
                .map(link -> new KeyInheritance.Inheritance(chainSong.getLine(link.lineIndex()), link.inheritedKey()))
                .toList(),
            (expectedStop == null)
                ? null
                : new KeyInheritance.InheritanceChain.Stop(
                    chainSong.getLine(expectedStop.lineIndex()), expectedStop.inheritedKey()));

        assertThat(chain).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reachCases")
    void testAKeyMoveReachesItsLineTheLineBeforeWhenItsCautionaryChangesAndEveryLineInheritingPastIt(
        ReachCase testCase) {
        var song = fiveLineSong();

        var reach = testCase.edit().makeAndAskReach(song);

        assertThat(reach).containsExactlyElementsOf(testCase.expected().stream().map(song::getLine).toList());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("editsReachingNoLine")
    void testAnEditThatMovesNoKeyOrLeavesNoLineToReDeriveFromReachesNoLine(RecordedEdit edit) {
        assertThat(edit.makeAndAskReach(fiveLineSong())).isEmpty();
    }
}
