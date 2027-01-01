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
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.FootnotesChange;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.LyricsField;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.PageSetupChange;
import songscribe.message.mutation.RowHeightAdjustmentChange;
import songscribe.message.mutation.SongMetadataChange;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TempoChange;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;
import songscribe.util.SealedTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LineEdits.choose;
import static songscribe.dom.LineEdits.move;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SongMetadataFactory.withTitle;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * What {@link DeliveredEdit#undo} and {@link DeliveredEdit#redo} promise for every kind of change
 * an edit records: undo restores the song to what it was before the edit, and redo makes it what
 * the edit made it.
 *
 * <p>Each row of the table makes one kind of change, or one field of a kind that holds a field, by
 * the song operation an edit uses.
 */
class DeliveredEditTest extends UnitTest {

    private static final int QUAVERS = 4;
    private static final int FIRST_LINE = 0;
    private static final int FIRST_ELEMENT = 0;
    private static final int SECOND_ELEMENT = 1;
    private static final int PLACE_AFTER_FIRST_LINE = 1;
    private static final int TIED = 3;
    private static final int OTHER = 4;
    private static final int NEW_BEATS_PER_MINUTE = 90;
    private static final double SHIFT_SS = 1.0;
    private static final int FONT_SIZE_STEP = 1;
    private static final String NEW_TITLE = "Another title";
    private static final String FOOTNOTES = "A footnote";
    private static final String LYRICS = "la la";

    /**
     * One kind of change, and the field of it for a kind that holds a field. The batch that the
     * edit delivers must hold a change of that kind and field.
     *
     * @param arrange prepares the song, and answers the edit to make on it
     */
    private record DeliveryCase(String description, Class<? extends Mutation> kind,
                                Optional<Enum<?>> field, Function<Song, Runnable> arrange) {

        boolean isTheChange(Mutation mutation) {
            return kind.isInstance(mutation)
                && field.map(expected -> fieldOf(mutation).anyMatch(expected::equals)).orElse(true);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /** The whole song at each step, and the batch the edit delivered. */
    private record Outcome(SongReading before, SongReading afterEdit, SongReading afterUndo,
                           SongReading afterRedo, List<Mutation> mutations) {}

    private static DeliveryCase caseOf(String description, Class<? extends Mutation> kind,
                                       Function<Song, Runnable> arrange) {
        return new DeliveryCase(description, kind, Optional.empty(), arrange);
    }

    private static DeliveryCase caseOf(String description, Class<? extends Mutation> kind,
                                       Enum<?> field, Function<Song, Runnable> arrange) {
        return new DeliveryCase(description, kind, Optional.of(field), arrange);
    }

    private static Stream<DeliveryCase> deliveryCases() {
        return Stream.of(
            caseOf("an element inserted", ElementInsertion.class,
                song -> () -> song.getLine(FIRST_LINE).addElement(SECOND_ELEMENT, quaver())),
            caseOf("an element deleted", ElementDeletion.class,
                song -> () -> song.getLine(FIRST_LINE)
                    .removeRange(StaffElementRun.ElementRange.single(SECOND_ELEMENT))),
            caseOf("a note's pitch changed", ElementModification.class,
                song -> () -> move(song.getLine(FIRST_LINE), FIRST_ELEMENT, OTHER)),
            caseOf("an element replaced", ElementReplacement.class,
                song -> () -> song.getLine(FIRST_LINE).setElement(FIRST_ELEMENT, quaver())),
            caseOf("a line inserted", LineInsertion.class,
                song -> () -> song.insertEmptyLine(PLACE_AFTER_FIRST_LINE)),
            caseOf("a line deleted", LineDeletion.class, song -> () -> song.deleteLine(FIRST_LINE)),
            caseOf("a line's key changed", LineKeyChange.class,
                song -> () -> song.getLine(FIRST_LINE).setKey(Key.ONE_SHARP)),
            caseOf("a span added", SpanAddition.class, song -> () -> beamOverFirstTwo(song).addTo()),
            caseOf("a span removed", SpanRemoval.class, song -> {
                var beam = beamOverFirstTwo(song);
                song.withoutMutationTracking(beam::addTo);

                return beam::removeFrom;
            }),
            caseOf("a tie added", TieAddition.class, song -> {
                var line = song.getLine(FIRST_LINE);

                return () -> line.addTie(line.noteAt(FIRST_ELEMENT));
            }),
            caseOf("a tie removed", TieRemoval.class, song -> {
                var line = song.getLine(FIRST_LINE);
                var anchor = line.noteAt(FIRST_ELEMENT);
                song.withoutMutationTracking(() -> line.addTie(anchor));

                return () -> line.removeTie(anchor);
            }),
            caseOf("an accidental restamped by the chain walk", AccidentalRestamp.class,
                song -> () -> choose(song.getLine(FIRST_LINE), FIRST_ELEMENT, Accidental.SHARP)),
            caseOf("the song's metadata changed", SongMetadataChange.class,
                song -> () -> song.setMetadata(withTitle(song.getMetadata(), NEW_TITLE))),
            caseOf("the song's tempo changed", TempoChange.class, song -> {
                var tempo = song.getTempo();

                return () -> song.setTempo(
                    new Tempo(tempo.beat(), new BeatsPerMinute(NEW_BEATS_PER_MINUTE), tempo.marking()));
            }),
            caseOf("the song's footnotes changed", FootnotesChange.class,
                song -> () -> song.setFootnotes(FOOTNOTES)),
            caseOf("the song's fonts changed", FontChange.class,
                song -> () -> song.setFonts(largerTitleFont(song))),
            caseOf("the song's page setup changed", PageSetupChange.class,
                song -> () -> song.setPageSetup(PageSetup.ofNewSong(PaperSize.A4))),
            caseOf("the song's row height changed", RowHeightAdjustmentChange.class,
                song -> () -> song.setRowHeightAdjustmentSs(new Ss(song.getRowHeightAdjustmentSs().value() + SHIFT_SS))),
            caseOf("the song's under lyrics changed", LyricsChange.class, LyricsField.UNDER,
                song -> () -> song.setUnderLyrics(LYRICS)),
            caseOf("the song's Bangla lyrics changed", LyricsChange.class, LyricsField.BANGLA,
                song -> () -> song.setBanglaLyrics(LYRICS)),
            caseOf("the song's translated lyrics changed", LyricsChange.class, LyricsField.TRANSLATED,
                song -> () -> song.setTranslatedLyrics(LYRICS))
        );
    }

    private static Beam beamOverFirstTwo(Song song) {
        return beamOver(
            song.getLine(FIRST_LINE), new StaffElementRun.ElementRange(FIRST_ELEMENT, SECOND_ELEMENT));
    }

    private static DocumentFonts largerTitleFont(Song song) {
        var current = song.getFonts().get(FontKey.TITLE);
        return DocumentFonts.defaultFonts()
            .withFont(FontKey.TITLE, new DocumentFont(current.psName(), new FontSize(current.size().points() + FONT_SIZE_STEP)));
    }

    private static Outcome deliver(DeliveryCase testCase) {
        var song = lineOfQuavers(QUAVERS).getSong();
        var edit = testCase.arrange().apply(song);
        return BatchRecorder.readWhileRecording(song, recorder -> {
            var before = SongReading.from(song);
            song.withModification(edit);
            var afterEdit = SongReading.from(song);

            var delivered = recorder.edits().getFirst();
            delivered.undo();
            var afterUndo = SongReading.from(song);

            delivered.redo();
            var afterRedo = SongReading.from(song);

            return new Outcome(before, afterEdit, afterUndo, afterRedo, delivered.batch().mutations());
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deliveryCases")
    void testAnUndoRestoresTheSongAndARedoMakesItWhatTheEditMadeIt(DeliveryCase testCase) {
        var outcome = deliver(testCase);

        assertThat(outcome.mutations()).as("the batch holds the change the case is about")
            .anySatisfy(mutation -> assertThat(testCase.isTheChange(mutation)).isTrue());
        assertThat(outcome.afterEdit()).as("the edit changes the song").isNotEqualTo(outcome.before());
        assertThat(outcome.afterUndo()).as("after the undo").isEqualTo(outcome.before());
        assertThat(outcome.afterRedo()).as("after the redo").isEqualTo(outcome.afterEdit());
    }

    @Test
    void testTheCasesCoverEveryKindOfChangeAndEveryFieldOfAKind() {
        var cases = deliveryCases().toList();

        var kinds = cases.stream().<Class<?>>map(DeliveryCase::kind).collect(Collectors.toSet());
        var fields = cases.stream().flatMap(testCase -> testCase.field().stream())
            .collect(Collectors.toSet());

        assertThat(kinds).containsExactlyInAnyOrderElementsOf(SealedTypes.leavesOf(Mutation.class));
        assertThat(fields).containsExactlyInAnyOrderElementsOf(allFields());
    }

    private static Stream<Enum<?>> fieldOf(Mutation mutation) {
        return (mutation instanceof LyricsChange change) ? Stream.of(change.field()) : Stream.empty();
    }

    private static List<Enum<?>> allFields() {
        return Arrays.<Enum<?>>asList(LyricsField.values());
    }

    /**
     * What the edit moved the note from and to, and which of them an undo or a redo delivers
     * before and after.
     */
    private enum Direction {
        UNDO(OTHER, TIED, 1),
        REDO(TIED, OTHER, 2);

        private final int staffPositionBefore;
        private final int staffPositionAfter;
        /** The batches {@link #run} delivers: one for each undo and each redo it performs. */
        private final int replayedBatchCount;

        Direction(int staffPositionBefore, int staffPositionAfter, int replayedBatchCount) {
            this.staffPositionBefore = staffPositionBefore;
            this.staffPositionAfter = staffPositionAfter;
            this.replayedBatchCount = replayedBatchCount;
        }

        void run(DeliveredEdit edit) {
            switch (this) {
                case UNDO -> edit.undo();
                case REDO -> {
                    edit.undo();
                    edit.redo();
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void testAnUndoAndARedoEachDeliverTheChangesTheyMake(Direction direction) {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED + " " + OTHER);
        var line = song.getLine(FIRST_LINE);
        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> move(line, FIRST_ELEMENT, OTHER));
            var batchCountBeforeReplay = recorder.mutationLists().size();
            direction.run(recorder.edits().getFirst());

            assertThat(recorder.edits()).as("a replay delivers no new edit").hasSize(1);
            assertThat(recorder.mutationLists()).as("one batch for each undo and redo")
                .hasSize(batchCountBeforeReplay + direction.replayedBatchCount);
            assertThat(recorder.mutationLists().getLast()).singleElement().isInstanceOfSatisfying(
                ElementModification.class,
                change -> {
                    assertThat(staffPositionOf(change.beforeElement())).as("before the replay")
                        .isEqualTo(direction.staffPositionBefore);
                    assertThat(staffPositionOf(change.afterElement())).as("after the replay")
                        .isEqualTo(direction.staffPositionAfter);
                });
        });
    }

    @Test
    void testTheRevisionChangesWithEachDeliveredEditUndoAndRedoButNotWithAnUntrackedChange() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED + " " + OTHER);
        var line = song.getLine(FIRST_LINE);
        BatchRecorder.whileRecording(song, recorder -> {
            var initial = song.getRevision();

            song.withoutMutationTracking(() -> move(line, FIRST_ELEMENT, OTHER));
            assertThat(song.getRevision()).as("after an untracked change").isEqualTo(initial);

            song.withModification(() -> move(line, FIRST_ELEMENT, TIED));
            var afterEdit = song.getRevision();
            assertThat(afterEdit).as("after an edit").isNotEqualTo(initial);

            recorder.edits().getFirst().undo();
            var afterUndo = song.getRevision();
            assertThat(afterUndo).as("after the undo").isNotEqualTo(afterEdit);

            recorder.edits().getFirst().redo();
            assertThat(song.getRevision()).as("after the redo").isNotIn(initial, afterEdit, afterUndo);
        });
    }

    private static int staffPositionOf(StaffElement note) {
        return ((NoteElement) note).getStaffPosition().value();
    }
}
