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
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.SongFactory.LineBuilder;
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
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * How a key runs forward over the lines of a song, as {@link KeyInheritance} states it: which lines a
 * key reaches, what an edit that moves a key does to the lines behind it, and what a load settles.
 */
class KeyInheritanceTest extends UnitTest {

    /** The key line 0 establishes, and so the key the song is in until something moves it. */
    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;

    /** Where {@link SongFactory#notesAroundKeyChange} puts its key change. */
    private static final int KEY_CHANGE_INDEX = 2;

    /**
     * Which lines a key reaches: {@link KeyInheritance#inheritanceFrom}, the one statement of the rule
     * that a key runs forward to the first line with a key of its own, and
     * {@link KeyInheritance#keyMoveReach}, which a view reads to learn which lines to re-solve after a
     * key move.
     *
     * <p>Every case runs against the same shape of song, so each answer can be told from its
     * neighbors: a first line in the document key, an inheriting line leaving off in another key by
     * way of a mid-line key change, a plain inheriting line, a line with a key of its own, and a last
     * line inheriting from it.
     */
    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    class Reach {

        /** The key the second line's mid-line key change leaves it in. */
        private static final Key MID_LINE_KEY = Key.THREE_FLATS;

        /** The key the fourth line establishes for itself. */
        private static final Key OWN_KEY = Key.ONE_SHARP;

        /** A key no line of the song is in, so an answer carrying it came from the caller. */
        private static final Key SUPPOSED_KEY = Key.TWO_SHARPS;

        private static final int KEYED_LINE = 3;
        private static final int LAST_LINE = 4;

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
                return BatchRecorder.readWhileRecording(song, recorder -> {
                    edit.accept(song);

                    assertThat(recorder.mutationLists()).as("the batches the edit delivers").hasSize(1);
                    var records = recorder.mutationLists().getFirst().stream().filter(askedAbout).toList();
                    assertThat(records).as("the records asked about").hasSize(1);

                    return song.keyInheritance().keyMoveReach(records.getFirst());
                });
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
                SongFactory.noteLine(DOCUMENT_KEY),
                line -> notesAroundKeyChange(line, MID_LINE_KEY),
                SongFactory.noteLine(),
                SongFactory.noteLine(OWN_KEY),
                SongFactory.noteLine());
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
                            song.withModification(() -> line.write(keyChange, new ElementWrite.SetKey(SUPPOSED_KEY)));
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

    /**
     * What an edit that moves a key does to the keys the lines behind it run in: a line's own key
     * changing, a mid-line key change inserted, removed, replaced or edited in place, and a line
     * entering or leaving the song. A line enters an open song as a new empty line, or by the undo of
     * its deletion.
     *
     * <p>A line that enters or leaves changes which line the next line <em>follows</em>, so a line the
     * edit never named can end up in the wrong key. Nothing reports the miss — the line simply draws a
     * different header signature and re-spells every note under it — so what each propagation case
     * asserts is the key <em>every</em> line runs in, not the one line the edit was about.
     */
    @Nested
    class AfterAnEdit {

        /** The key the line under test establishes for itself, in the cases that give it one. */
        private static final Key OWN_KEY = Key.TWO_SHARPS;

        /** The key the line under test leaves off in, by way of a key change partway along it. */
        private static final Key MID_LINE_KEY = Key.THREE_FLATS;

        /** The key a line standing behind the one under test establishes for itself. */
        private static final Key FOLLOWER_KEY = Key.ONE_SHARP;

        /**
         * One edit that moves a key, and the key every line is left running in.
         *
         * @param description  the case, which doubles as the parameterized display name
         * @param song         the song to edit, built fresh for the case
         * @param edit         the edit to make
         * @param expectedKeys the key each line runs in afterwards, in song order
         */
        private record PropagationCase(
            String description,
            Supplier<Song> song,
            Consumer<Song> edit,
            List<Key> expectedKeys) {

            @Override
            public String toString() {
                return description;
            }
        }

        /**
         * A song whose second line leaves off in {@link #MID_LINE_KEY}, ahead of {@code followers}.
         *
         * @param ownKey    the key the second line establishes for itself, or null to leave it
         *                  inheriting
         * @param followers the lines standing behind it, in song order
         */
        private static Song songWithKeyMoveOnTheSecondLine(@Nullable Key ownKey,
            LineBuilder... followers) {
            var builders = new ArrayList<LineBuilder>();

            builders.add(SongFactory.noteLine(DOCUMENT_KEY));

            builders.add(line -> {
                if (ownKey != null) {
                    line.line().setKey(ownKey);
                }

                notesAroundKeyChange(line, MID_LINE_KEY);
            });

            builders.addAll(List.of(followers));

            return buildSong(builders.toArray(new LineBuilder[0]));
        }

        private static void deleteTheSecondLineAndUndo(Song song) {
            BatchRecorder.whileRecording(song, recorder -> {
                song.withModification(() -> song.deleteLine(SECOND_LINE));
                recorder.edits().getFirst().undo();
            });
        }

        private static List<Key> runningKeysOf(Song song) {
            var keys = new ArrayList<Key>();

            for (var lineIndex = 0; lineIndex < song.lineCount(); lineIndex++) {
                keys.add(song.getLine(lineIndex).getRunningKey());
            }

            return keys;
        }

        static Stream<PropagationCase> propagationCases() {
            return Stream.of(
                new PropagationCase(
                    "the undo of the deletion of a keyed line ahead of inheriting lines moves what they run in",
                    () -> songWithKeyMoveOnTheSecondLine(OWN_KEY, SongFactory.noteLine(), SongFactory.noteLine()),
                    AfterAnEdit::deleteTheSecondLineAndUndo,
                    List.of(DOCUMENT_KEY, OWN_KEY, MID_LINE_KEY, MID_LINE_KEY)),
                new PropagationCase(
                    "the undo of the deletion of an inheriting line ahead of inheriting lines moves what they "
                        + "run in",
                    () -> songWithKeyMoveOnTheSecondLine(null, SongFactory.noteLine(), SongFactory.noteLine()),
                    AfterAnEdit::deleteTheSecondLineAndUndo,
                    List.of(DOCUMENT_KEY, DOCUMENT_KEY, MID_LINE_KEY, MID_LINE_KEY)),
                new PropagationCase(
                    "a line leaving hands its place on to the next line and moves nothing past it",
                    () -> songWithKeyMoveOnTheSecondLine(
                        OWN_KEY, SongFactory.noteLine(), SongFactory.noteLine(FOLLOWER_KEY), SongFactory.noteLine()),
                    song -> song.deleteLine(SECOND_LINE),
                    List.of(DOCUMENT_KEY, DOCUMENT_KEY, FOLLOWER_KEY, FOLLOWER_KEY)),
                new PropagationCase(
                    "a line's own key changing leaves the lines past its mid-line key change where they were",
                    () -> songWithKeyMoveOnTheSecondLine(null, SongFactory.noteLine(), SongFactory.noteLine()),
                    song -> song.withModification(() -> song.getLine(SECOND_LINE).setKey(OWN_KEY)),
                    List.of(DOCUMENT_KEY, OWN_KEY, MID_LINE_KEY, MID_LINE_KEY)),
                new PropagationCase(
                    "a mid-line key change removed hands the line's own key on to the lines inheriting "
                        + "past it, up to a line with its own key",
                    () -> songWithKeyMoveOnTheSecondLine(
                        OWN_KEY, SongFactory.noteLine(), SongFactory.noteLine(FOLLOWER_KEY), SongFactory.noteLine()),
                    song -> {
                        var line = song.getLine(SECOND_LINE);
                        song.withModification(
                            () -> line.deleteRange(line.effectiveRange(
                                StaffElementRun.ElementRange.single(KEY_CHANGE_INDEX))));
                    },
                    List.of(DOCUMENT_KEY, OWN_KEY, OWN_KEY, FOLLOWER_KEY, FOLLOWER_KEY)),
                new PropagationCase(
                    "a mid-line key change inserted moves the lines inheriting past it",
                    () -> songWithKeyMoveOnTheSecondLine(null, SongFactory.noteLine(), SongFactory.noteLine()),
                    song -> {
                        var line = song.getLine(THIRD_LINE);
                        song.withModification(() -> {
                            line.addElement(singleBarline());
                            line.addElement(keyChange(OWN_KEY));
                            line.addElement(crotchet());
                        });
                    },
                    List.of(DOCUMENT_KEY, DOCUMENT_KEY, MID_LINE_KEY, OWN_KEY)),
                new PropagationCase(
                    "a mid-line key change edited in place moves the lines inheriting past it",
                    () -> songWithKeyMoveOnTheSecondLine(null, SongFactory.noteLine(), SongFactory.noteLine()),
                    song -> {
                        var line = song.getLine(SECOND_LINE);
                        var keyChange = (KeyChangeElement) line.getElement(KEY_CHANGE_INDEX);
                        song.withModification(() -> line.write(keyChange, new ElementWrite.SetKey(OWN_KEY)));
                    },
                    List.of(DOCUMENT_KEY, DOCUMENT_KEY, OWN_KEY, OWN_KEY)),
                new PropagationCase(
                    "a mid-line key change removed on its own hands the line's own key on to the lines "
                        + "inheriting past it",
                    () -> songWithKeyMoveOnTheSecondLine(OWN_KEY, SongFactory.noteLine(), SongFactory.noteLine()),
                    song -> {
                        var line = song.getLine(SECOND_LINE);
                        song.withModification(() -> line.removeElement(KEY_CHANGE_INDEX));
                    },
                    List.of(DOCUMENT_KEY, OWN_KEY, OWN_KEY, OWN_KEY)),
                new PropagationCase(
                    "a mid-line key change replaced by one establishing another key moves the lines "
                        + "inheriting past it",
                    () -> songWithKeyMoveOnTheSecondLine(null, SongFactory.noteLine(), SongFactory.noteLine()),
                    song -> {
                        var line = song.getLine(SECOND_LINE);
                        song.withModification(() -> line.setElement(KEY_CHANGE_INDEX, keyChange(OWN_KEY)));
                    },
                    List.of(DOCUMENT_KEY, DOCUMENT_KEY, OWN_KEY, OWN_KEY)),
                new PropagationCase(
                    "an empty line inserted before the first line runs in the key the old first line ran in",
                    () -> buildSong(SongFactory.noteLine(OWN_KEY)),
                    song -> song.insertEmptyLine(FIRST_LINE),
                    List.of(OWN_KEY, OWN_KEY)));
        }

        /** Edits that bring a line's own key and the key it would inherit together. */
        static Stream<RedundancyCase> redundancyCases() {
            return Stream.of(
                new RedundancyCase(
                    "an empty line inserted before the first line",
                    () -> buildSong(SongFactory.noteLine(DOCUMENT_KEY)),
                    song -> song.insertEmptyLine(FIRST_LINE)),
                new RedundancyCase(
                    "the line between two lines in one key deleted",
                    () -> buildSong(SongFactory.noteLine(DOCUMENT_KEY), SongFactory.noteLine(OWN_KEY), SongFactory.noteLine(DOCUMENT_KEY)),
                    song -> song.deleteLine(SECOND_LINE)),
                new RedundancyCase(
                    "a line set to the key the next line has",
                    () -> buildSong(SongFactory.noteLine(DOCUMENT_KEY), SongFactory.noteLine(OWN_KEY), SongFactory.noteLine(DOCUMENT_KEY)),
                    song -> song.withModification(() -> song.getLine(SECOND_LINE).setKey(DOCUMENT_KEY))),
                new RedundancyCase(
                    "a mid-line key change edited to the key the next line has",
                    () -> songWithKeyMoveOnTheSecondLine(null, SongFactory.noteLine(OWN_KEY)),
                    song -> {
                        var line = song.getLine(SECOND_LINE);
                        var keyChange = (KeyChangeElement) line.getElement(KEY_CHANGE_INDEX);
                        song.withModification(() -> line.write(keyChange, new ElementWrite.SetKey(OWN_KEY)));
                    }));
        }

        /**
         * @param description the case, which doubles as the parameterized display name
         * @param song        the song to edit, built fresh for the case
         * @param edit        the edit to make, as one undo step
         */
        private record RedundancyCase(String description, Supplier<Song> song, Consumer<Song> edit) {

            @Override
            public String toString() {
                return description;
            }
        }

        private static List<@Nullable Key> ownKeysOf(Song song) {
            var keys = new ArrayList<@Nullable Key>();
            song.getLines().forEach(line -> keys.add(line.getKey()));
            return keys;
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("redundancyCases")
        void testALineGivesUpAKeyThatAnEditMakesRedundantAndUndoAndRedoRestoreEachKey(RedundancyCase testCase) {
            var song = testCase.song().get();
            var before = ownKeysOf(song);
            BatchRecorder.whileRecording(song, recorder -> {
                testCase.edit().accept(song);

                assertKeyPropagationInvariant(song);
                var after = ownKeysOf(song);
                var edit = recorder.edits().getFirst();

                edit.undo();
                assertThat(ownKeysOf(song)).as("the own keys after the undo").isEqualTo(before);

                edit.redo();
                assertThat(ownKeysOf(song)).as("the own keys after the redo").isEqualTo(after);
                assertKeyPropagationInvariant(song);
            });
        }

        @Test
        void testAKeyRedundantOnlyPartWayThroughAnEditStays() {
            var song = songWithKeyMoveOnTheSecondLine(null, SongFactory.noteLine(DOCUMENT_KEY));
            var line = song.getLine(SECOND_LINE);

            song.withModification(() -> {
                line.removeElement(KEY_CHANGE_INDEX);
                line.addElement(KEY_CHANGE_INDEX, keyChange(OWN_KEY));
            });

            assertThat(runningKeysOf(song)).containsExactly(DOCUMENT_KEY, DOCUMENT_KEY, DOCUMENT_KEY);
            assertThat(song.getLine(THIRD_LINE).getKey()).isEqualTo(DOCUMENT_KEY);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("propagationCases")
        void testAKeyMovingEditLeavesEveryLineInTheKeyTheLineBeforeItEndsIn(PropagationCase testCase) {
            var song = testCase.song().get();

            testCase.edit().accept(song);

            assertThat(runningKeysOf(song)).isEqualTo(testCase.expectedKeys());
            assertKeyPropagationInvariant(song);
        }
    }

    /**
     * {@link KeyInheritance#settleAfterParsing}, as {@link SongLoad#run} runs it: a line whose own key
     * equals the key it inherits gives that key up, and the load does not report it; a document whose
     * first line names no key loads in {@link Key#DEFAULT}.
     */
    @Nested
    class OnLoad {

        private static final Key OTHER_KEY = Key.TWO_SHARPS;

        @Test
        void testALineWhoseOwnKeyEqualsItsInheritedKeyLoadsWithNoKeyOfItsOwn() throws RefusedSongException {
            var loaded = loadSong(SongFactory.noteLine(DOCUMENT_KEY), SongFactory.noteLine(DOCUMENT_KEY), SongFactory.noteLine(OTHER_KEY));
            var song = EditRelay.open(loaded);

            assertThat(song.getLine(FIRST_LINE).getKey()).isEqualTo(DOCUMENT_KEY);
            assertThat(song.getLine(SECOND_LINE).getKey()).isNull();
            assertThat(song.getLine(THIRD_LINE).getKey()).isEqualTo(OTHER_KEY);
            assertThat(loaded.report().changes()).isEmpty();
        }

        @Test
        void testADocumentWhoseFirstLineNamesNoKeyLoadsInTheDefaultKey() throws RefusedSongException {
            var song = EditRelay.open(loadSong(SongFactory.noteLine()));

            assertThat(song.getLine(FIRST_LINE).getKey()).isEqualTo(Key.DEFAULT);
        }
    }
}
