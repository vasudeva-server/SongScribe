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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.LayoutChange;
import songscribe.message.mutation.LayoutField;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.LyricsField;
import songscribe.message.mutation.MetadataChange;
import songscribe.message.mutation.MetadataField;
import songscribe.message.mutation.Mutation;

import static org.assertj.core.api.Assertions.assertThat;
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
 * the song operation an edit uses, and reads the part of the song that the change moves.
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

    /** The edit, and the reading of the song that the edit changes. */
    private record Arranged(Runnable edit, Supplier<Object> reading) {}

    private record DeliveryCase(String description, Function<Song, Arranged> arrange) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** What the reading was at each step, and the batch the edit delivered. */
    private record Outcome(Object before, Object afterEdit, Object afterUndo, Object afterRedo,
                           List<Mutation> batch) {}

    private static Stream<DeliveryCase> deliveryCases() {
        return Stream.of(
            new DeliveryCase("an element inserted", song -> {
                var line = song.getLine(FIRST_LINE);
                return new Arranged(() -> line.addElement(SECOND_ELEMENT, quaver()), elementsOf(line));
            }),
            new DeliveryCase("an element deleted", song -> {
                var line = song.getLine(FIRST_LINE);
                return new Arranged(
                    () -> line.removeRange(StaffElementRun.ElementRange.single(SECOND_ELEMENT)),
                    elementsOf(line));
            }),
            new DeliveryCase("a note's pitch changed", song -> {
                var line = song.getLine(FIRST_LINE);
                return new Arranged(
                    () -> move(line, FIRST_ELEMENT, OTHER),
                    () -> ((NoteElement) line.getElement(FIRST_ELEMENT)).getStaffPosition());
            }),
            new DeliveryCase("an element replaced", song -> {
                var line = song.getLine(FIRST_LINE);
                return new Arranged(
                    () -> line.setElementStructurally(FIRST_ELEMENT, quaver()), elementsOf(line));
            }),
            new DeliveryCase("a line inserted", song -> new Arranged(
                () -> song.addLine(PLACE_AFTER_FIRST_LINE, new Line(song)), linesOf(song))),
            new DeliveryCase("a line deleted", song -> new Arranged(
                () -> song.removeLine(FIRST_LINE), linesOf(song))),
            new DeliveryCase("a line's key changed", song -> {
                var line = song.getLine(FIRST_LINE);
                return new Arranged(() -> line.setKey(Key.ONE_SHARP), line::getKey);
            }),
            new DeliveryCase("a span added", song -> {
                var line = song.getLine(FIRST_LINE);
                return new Arranged(
                    () -> beamOver(line, new StaffElementRun.ElementRange(FIRST_ELEMENT, SECOND_ELEMENT)).addTo(),
                    spansOf(line));
            }),
            new DeliveryCase("a span removed", song -> {
                var line = song.getLine(FIRST_LINE);
                var beam = beamOver(line, new StaffElementRun.ElementRange(FIRST_ELEMENT, SECOND_ELEMENT));
                song.withoutMutationTracking(beam::addTo);

                return new Arranged(beam::removeFrom, spansOf(line));
            }),
            new DeliveryCase("a tie added", song -> {
                var line = song.getLine(FIRST_LINE);
                var anchor = (NoteElement) line.getElement(FIRST_ELEMENT);
                return new Arranged(() -> line.addTie(anchor), anchor::isTiedToNext);
            }),
            new DeliveryCase("a tie removed", song -> {
                var line = song.getLine(FIRST_LINE);
                var anchor = (NoteElement) line.getElement(FIRST_ELEMENT);
                song.withoutMutationTracking(() -> line.addTie(anchor));

                return new Arranged(() -> line.removeTie(anchor), anchor::isTiedToNext);
            }),
            new DeliveryCase("the song's metadata changed", song -> new Arranged(
                () -> song.setMetadata(withTitle(song.getMetadata(), NEW_TITLE)), song::getMetadata)),
            new DeliveryCase("the song's tempo changed", song -> new Arranged(
                () -> song.setTempo(new Tempo(
                    song.getTempo().beat(),
                    new BeatsPerMinute(NEW_BEATS_PER_MINUTE),
                    song.getTempo().marking())),
                song::getTempo)),
            new DeliveryCase("the song's footnotes changed", song -> new Arranged(
                () -> song.setFootnotes(FOOTNOTES), song::getFootnotes)),
            new DeliveryCase("the song's fonts changed", song -> new Arranged(
                () -> song.setFonts(largerTitleFont(song)),
                () -> song.getFonts().getFont(FontKey.TITLE).getSize())),
            new DeliveryCase("the song's row height changed", song -> new Arranged(
                () -> song.setRowHeightAdjustmentSs(song.getRowHeightAdjustmentSs() + SHIFT_SS),
                song::getRowHeightAdjustmentSs)),
            new DeliveryCase("the song's under lyrics changed", song -> new Arranged(
                () -> song.setUnderLyrics(LYRICS), song::getUnderLyrics)),
            new DeliveryCase("the song's Bangla lyrics changed", song -> new Arranged(
                () -> song.setBanglaLyrics(LYRICS), song::getBanglaLyrics)),
            new DeliveryCase("the song's translated lyrics changed", song -> new Arranged(
                () -> song.setTranslatedLyrics(LYRICS), song::getTranslatedLyrics))
        );
    }

    private static Supplier<Object> linesOf(Song song) {
        return () -> List.copyOf(song.getLines());
    }

    private static Supplier<Object> elementsOf(Line line) {
        return () -> List.copyOf(line.getElements());
    }

    private static Supplier<Object> spansOf(Line line) {
        return () -> List.copyOf(line.spanRegistry().getSpans());
    }

    private static DocumentFonts largerTitleFont(Song song) {
        var current = song.getFonts().getFont(FontKey.TITLE);
        var fonts = DocumentFonts.defaultFonts();
        fonts.setFont(FontKey.TITLE, current.getPSName(), current.getSize() + FONT_SIZE_STEP);

        return fonts;
    }

    private static Outcome deliver(DeliveryCase testCase) {
        var song = lineOfQuavers(QUAVERS).getSong();
        var arranged = testCase.arrange().apply(song);
        var recorder = new BatchRecorder();

        try {
            var before = arranged.reading().get();
            song.withModification(arranged.edit());
            var afterEdit = arranged.reading().get();

            var delivered = recorder.edits().getFirst();
            delivered.undo();
            var afterUndo = arranged.reading().get();

            delivered.redo();
            var afterRedo = arranged.reading().get();

            return new Outcome(before, afterEdit, afterUndo, afterRedo, delivered.mutations());
        } finally {
            recorder.dispose();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deliveryCases")
    void testAnUndoRestoresTheSongAndARedoMakesItWhatTheEditMadeIt(DeliveryCase testCase) {
        var outcome = deliver(testCase);

        assertThat(outcome.afterEdit()).as("the edit changes the reading").isNotEqualTo(outcome.before());
        assertThat(outcome.afterUndo()).as("after the undo").isEqualTo(outcome.before());
        assertThat(outcome.afterRedo()).as("after the redo").isEqualTo(outcome.afterEdit());
    }

    @Test
    void testTheCasesCoverEveryKindOfChangeAndEveryFieldOfAKind() {
        var delivered = deliveryCases()
            .flatMap(testCase -> deliver(testCase).batch().stream())
            .toList();

        var kinds = delivered.stream().map(Object::getClass).collect(Collectors.toSet());
        var fields = delivered.stream().flatMap(DeliveredEditTest::fieldOf).collect(Collectors.toSet());

        assertThat(kinds).containsExactlyInAnyOrderElementsOf(leavesOf(Mutation.class));
        assertThat(fields).containsExactlyInAnyOrderElementsOf(allFields());
    }

    private static Set<Class<?>> leavesOf(Class<?> type) {
        var permitted = type.getPermittedSubclasses();

        if (permitted == null) {
            return Set.of(type);
        }

        var leaves = new HashSet<Class<?>>();
        Arrays.stream(permitted).forEach(subclass -> leaves.addAll(leavesOf(subclass)));

        return leaves;
    }

    private static Stream<Enum<?>> fieldOf(Mutation mutation) {
        return switch (mutation) {
            case MetadataChange change -> Stream.of(change.field());
            case LayoutChange change -> Stream.of(change.field());
            case LyricsChange change -> Stream.of(change.field());
            default -> Stream.empty();
        };
    }

    private static List<Enum<?>> allFields() {
        return Stream.of(MetadataField.values(), LayoutField.values(), LyricsField.values())
            .flatMap(Arrays::stream)
            .<Enum<?>>map(field -> field)
            .toList();
    }

    /**
     * What the edit moved the note from and to, and which of them an undo or a redo delivers
     * before and after.
     */
    private enum Direction {
        UNDO(OTHER, TIED),
        REDO(TIED, OTHER);

        private final int staffPositionBefore;
        private final int staffPositionAfter;

        Direction(int staffPositionBefore, int staffPositionAfter) {
            this.staffPositionBefore = staffPositionBefore;
            this.staffPositionAfter = staffPositionAfter;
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
        var recorder = new BatchRecorder();

        try {
            song.withModification(() -> move(line, FIRST_ELEMENT, OTHER));
            direction.run(recorder.edits().getFirst());

            assertThat(recorder.batches().getLast()).singleElement().isInstanceOfSatisfying(
                ElementModification.class,
                change -> {
                    assertThat(staffPositionOf(change.beforeElement())).as("before the replay")
                        .isEqualTo(direction.staffPositionBefore);
                    assertThat(staffPositionOf(change.afterElement())).as("after the replay")
                        .isEqualTo(direction.staffPositionAfter);
                });
        } finally {
            recorder.dispose();
        }
    }

    private static int staffPositionOf(StaffElement note) {
        return ((NoteElement) note).getStaffPosition().value();
    }
}
