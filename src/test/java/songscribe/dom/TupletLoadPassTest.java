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
import java.util.function.Function;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.loadCompactSong;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.ratioOf;
import static songscribe.dom.TempoSongs.SLOWER_BPM;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * {@link TupletLoadPass#run}: the one place a read tuplet becomes a {@link Tuplet}. A stated ratio
 * is kept when the validator accepts it, an absent one is derived and reported, and a tuplet the
 * validator rejects is dropped with the validator's reason. An added tuplet carries the offset the
 * file stated. A later tuplet replaces an earlier one that starts on the same note, and the one
 * replaced is reported. A tempo change or a beat change on an added tuplet after its first element
 * is removed and reported, and does not count for the ratio of a later tuplet.
 */
class TupletLoadPassTest extends UnitTest {

    private static final int PITCH = 3;

    /** The line under test: the second, behind a line of one note. */
    private static final int LINE = 1;
    private static final String LEADING_LINE = String.valueOf(PITCH);

    private static final int TRIPLET_GRADE = TupletGrade.TRIPLET.number();

    /** Three crotchets, which {@link #SPAN} covers. */
    private static final String THREE_NOTES = PITCH + " " + PITCH + " " + PITCH;
    private static final ElementRange SPAN = new ElementRange(0, 2);

    private static final TupletNormalTime TWO_CROTCHETS = ratioOf(TRIPLET_NORMAL_NOTES, NoteValue.QUARTER);

    /** Six crotchets, which {@link #LONGER_SPAN} covers and which last as long as three minims. */
    private static final String SIX_NOTES = THREE_NOTES + " " + THREE_NOTES;
    private static final ElementRange LONGER_SPAN = new ElementRange(0, 5);

    private static final TupletNormalTime TWO_MINIMS = ratioOf(TRIPLET_NORMAL_NOTES, NoteValue.HALF);

    /** A ratio whose normal-note count equals the grade, which states no tuplet at all. */
    private static final TupletNormalTime SAME_COUNT = ratioOf(TRIPLET_GRADE, NoteValue.QUARTER);

    /**
     * Five crotchets, which {@link #FIVE_NOTE_SPAN} covers. Under the default beat their quintuplet
     * is five in the time of four; under a dotted-crotchet beat it is {@link #THREE_CROTCHETS}.
     */
    private static final String FIVE_NOTES = THREE_NOTES + " " + PITCH + " " + PITCH;
    private static final int SPAN_BEGIN = 0;
    private static final int FIVE_NOTE_LAST = 4;
    private static final ElementRange FIVE_NOTE_SPAN = new ElementRange(SPAN_BEGIN, FIVE_NOTE_LAST);

    private static final int DOTTED_BEAT_QUINTUPLET_NORMAL_NOTES = 3;
    private static final TupletNormalTime THREE_CROTCHETS =
        ratioOf(DOTTED_BEAT_QUINTUPLET_NORMAL_NOTES, NoteValue.QUARTER);

    private static final int DEFAULT_BEAT_QUINTUPLET_NORMAL_NOTES = 4;
    private static final TupletNormalTime FOUR_CROTCHETS =
        ratioOf(DEFAULT_BEAT_QUINTUPLET_NORMAL_NOTES, NoteValue.QUARTER);

    /** {@link #FIVE_NOTES} behind {@link #THREE_NOTES}. */
    private static final ElementRange FIVE_NOTE_SPAN_BEHIND_TRIPLET = FIVE_NOTE_SPAN.shiftedBy(SPAN.size());

    private static final int MIDDLE_NOTE = SPAN.begin() + 1;

    private static final UserOffset OFFSET = new UserOffset(new Ss(0.75), new Ss(1.5));

    /**
     * One pending tuplet that the pass adds.
     *
     * @param description    the case, as the test's display name
     * @param notes          the notes of {@link #LINE}
     * @param span           the elements the tuplet covers
     * @param grade          the tuplet's grade
     * @param statedRatio    the ratio the file states, or {@code null} when it states none
     * @param arrange        what the reader found on {@link #LINE} besides the tuplet
     * @param expectedRatio  the ratio the added tuplet has
     * @param expectedReport what the pass records for it
     */
    private record AddedCase(
        String description,
        String notes,
        ElementRange span,
        TupletGrade grade,
        @Nullable TupletNormalTime statedRatio,
        Consumer<Line> arrange,
        TupletNormalTime expectedRatio,
        List<ReportedChange> expectedReport
    ) {

        /** A triplet of two crotchets' time over {@link #SPAN} of {@link #THREE_NOTES}. */
        AddedCase(String description, @Nullable TupletNormalTime statedRatio, List<ReportedChange> expectedReport) {
            this(description, THREE_NOTES, SPAN, TupletGrade.TRIPLET, statedRatio, line -> {}, TWO_CROTCHETS,
                expectedReport);
        }

        /**
         * A triplet of two crotchets' time over {@link #SPAN} of {@link #THREE_NOTES}, whose note at
         * {@code markedIndex} has {@code mark}, which the pass removes.
         */
        AddedCase(String description, int markedIndex, MetronomeAttachment mark, ChangeHeading heading) {
            this(description, THREE_NOTES, SPAN, TupletGrade.TRIPLET, TWO_CROTCHETS,
                line -> line.getElement(markedIndex).putAttachment(mark), TWO_CROTCHETS,
                List.of(markRemoved(heading)));
        }
    }

    private static ReportedChange markRemoved(ChangeHeading heading) {
        return new ReportedChange(
            heading, ChangeReason.General.METRONOME_MARK_INSIDE_TUPLET, ReportedChanges.onLine(LINE));
    }

    /**
     * One pending tuplet over {@link #SPAN} that the pass drops.
     *
     * @param description the case, as the test's display name
     * @param statedRatio the ratio the file states
     * @param reason      the validator's reason, which the pass reports
     */
    private record DroppedCase(String description, TupletNormalTime statedRatio, ChangeReason reason) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("addedCases")
    void testAPendingTupletIsAddedWithItsRatioAndOffset(AddedCase testCase) throws RefusedSongException {
        var loaded = loadWithTuplets(testCase.notes(), line -> {
            testCase.arrange().accept(line);

            return List.of(pendingOver(line, testCase.span(), testCase.grade(), testCase.statedRatio()));
        });
        var line = EditRelay.open(loaded).getLine(LINE);

        assertThat(loaded.report().changes()).isEqualTo(testCase.expectedReport());
        assertThat(line.spanRegistry().findSpans(Tuplet.class)).singleElement().satisfies(tuplet -> {
            assertThat(tuplet.range()).isEqualTo(testCase.span());
            assertThat(tuplet.getGrade()).isEqualTo(testCase.grade());
            assertThat(tuplet.getRatio()).isEqualTo(testCase.expectedRatio());
            assertThat(tuplet.getUserOffset()).isEqualTo(OFFSET);
        });
        assertThat(line.getElements(testCase.span()).stream().skip(1))
            .allSatisfy(element -> assertThat(element.findAttachment(AttachmentKind.METRONOME)).isNull());
    }

    static Stream<AddedCase> addedCases() {
        return Stream.of(
            new AddedCase("a stated ratio the validator accepts is kept and not reported",
                TWO_CROTCHETS, List.of()),
            new AddedCase("an absent ratio is derived from the beat and reported as updated", null,
                List.of(new ReportedChange(
                    ChangeHeading.TUPLETS_UPDATED,
                    new ChangeReason.RatioDerived(TupletGrade.TRIPLET, TWO_CROTCHETS),
                    ReportedChanges.onLine(LINE)))),
            new AddedCase("an absent ratio is derived at the beat that another tempo gives",
                FIVE_NOTES, FIVE_NOTE_SPAN, TupletGrade.QUINTUPLET, null,
                line -> line.getElement(SPAN_BEGIN)
                    .putAttachment(new TempoChangeAttachment(SongFactory.DOTTED_BEAT_TEMPO)),
                THREE_CROTCHETS,
                List.of(new ReportedChange(
                    ChangeHeading.TUPLETS_UPDATED,
                    new ChangeReason.RatioDerived(TupletGrade.QUINTUPLET, THREE_CROTCHETS),
                    ReportedChanges.onLine(LINE)))),
            new AddedCase("a tempo change on the middle note is removed",
                MIDDLE_NOTE, tempoChange(BeatUnit.CROTCHET, SLOWER_BPM), ChangeHeading.TEMPO_CHANGES_REMOVED),
            new AddedCase("a tempo change on the last note is removed",
                SPAN.end(), tempoChange(BeatUnit.CROTCHET, SLOWER_BPM), ChangeHeading.TEMPO_CHANGES_REMOVED),
            new AddedCase("a beat change on the middle note is removed",
                MIDDLE_NOTE, beatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET),
                ChangeHeading.BEAT_CHANGES_REMOVED)
        );
    }

    @Test
    void testARemovedTempoChangeDoesNotGiveItsBeatToALaterTuplet() throws RefusedSongException {
        var loaded = loadWithTuplets(
            THREE_NOTES + " " + FIVE_NOTES,
            line -> {
                line.getElement(MIDDLE_NOTE)
                    .putAttachment(new TempoChangeAttachment(SongFactory.DOTTED_BEAT_TEMPO));

                return List.of(
                    pendingOver(line, SPAN, TWO_CROTCHETS),
                    pendingOver(line, FIVE_NOTE_SPAN_BEHIND_TRIPLET, TupletGrade.QUINTUPLET, null));
            });

        assertThat(loaded.report().changes()).containsExactly(
            markRemoved(ChangeHeading.TEMPO_CHANGES_REMOVED),
            new ReportedChange(
                ChangeHeading.TUPLETS_UPDATED,
                new ChangeReason.RatioDerived(TupletGrade.QUINTUPLET, FOUR_CROTCHETS),
                ReportedChanges.onLine(LINE)));
    }

    @Test
    void testADroppedTupletKeepsTheTempoChangeInsideIt() throws RefusedSongException {
        var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);
        var loaded = loadWithTuplets(THREE_NOTES, line -> {
            line.getElement(MIDDLE_NOTE).putAttachment(mark);

            return List.of(pendingOver(line, SPAN, SAME_COUNT));
        });

        assertThat(EditRelay.open(loaded)
            .getLine(LINE).getElement(MIDDLE_NOTE).findAttachment(AttachmentKind.METRONOME))
            .isSameAs(mark);
        assertThat(loaded.report().changes()).extracting(ReportedChange::heading)
            .containsExactly(ChangeHeading.TUPLETS_REMOVED);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("droppedCases")
    void testAPendingTupletTheValidatorRejectsIsDroppedWithItsReason(DroppedCase testCase)
        throws RefusedSongException {
        var loaded = loadWithTuplet(testCase.statedRatio());
        var line = EditRelay.open(loaded).getLine(LINE);

        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.TUPLETS_REMOVED,
            testCase.reason(),
            ReportedChanges.onLine(LINE)));
        assertThat(line.spanRegistry().findSpans(Tuplet.class)).isEmpty();
    }

    static Stream<DroppedCase> droppedCases() {
        return Stream.of(
            new DroppedCase("a stated ratio the validator rejects is dropped with the validator's reason",
                SAME_COUNT, TupletValidator.Reason.NUMBER_EQUALS_NORMAL_NOTES)
        );
    }

    @Test
    void testTheLaterOfTwoTupletsThatStartOnOneNoteReplacesTheEarlier() throws RefusedSongException {
        var loaded = loadWithTuplets(
            SIX_NOTES,
            line -> List.of(
                pendingOver(line, SPAN, TWO_CROTCHETS),
                pendingOver(line, LONGER_SPAN, TWO_MINIMS)));
        var line = EditRelay.open(loaded).getLine(LINE);

        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.TUPLETS_REMOVED,
            ChangeReason.General.REPLACED,
            ReportedChanges.onLine(LINE)));
        assertThat(line.spanRegistry().findSpans(Tuplet.class)).singleElement().satisfies(tuplet -> {
            assertThat(tuplet.range()).isEqualTo(LONGER_SPAN);
            assertThat(tuplet.getRatio()).isEqualTo(TWO_MINIMS);
        });
    }

    /**
     * Loads a song whose {@link #LINE} holds {@link #THREE_NOTES}, with one pending tuplet over
     * {@link #SPAN}.
     */
    private static SongLoad.LoadedSong loadWithTuplet(@Nullable TupletNormalTime statedRatio)
        throws RefusedSongException {
        return loadWithTuplets(THREE_NOTES, line -> List.of(pendingOver(line, SPAN, statedRatio)));
    }

    /**
     * Loads a song whose {@link #LINE} holds {@code notes}, behind a line of one note, with the
     * given pending tuplets as the only marks the reader found.
     *
     * @param tupletsOn gives the pending tuplets of {@link #LINE}, in the order the reader found them
     */
    private static SongLoad.LoadedSong loadWithTuplets(String notes, Function<Line, List<PendingTuplet>> tupletsOn)
        throws RefusedSongException {
        return loadCompactSong(
            song -> PendingMarksFactory.tuplets(tupletsOn.apply(song.getLine(LINE))),
            Key.NO_ACCIDENTALS, LEADING_LINE, notes);
    }

    private static PendingTuplet pendingOver(
        Line line, ElementRange span, @Nullable TupletNormalTime statedRatio
    ) {
        return pendingOver(line, span, TupletGrade.TRIPLET, statedRatio);
    }

    private static PendingTuplet pendingOver(
        Line line, ElementRange span, TupletGrade grade, @Nullable TupletNormalTime statedRatio
    ) {
        return new PendingTuplet(MarkEnds.in(line, span), grade, statedRatio, OFFSET);
    }
}
