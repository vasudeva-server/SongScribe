/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.dom;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.songOfElements;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * {@link StartingMark}: the mark that an edit would leave on the song's first element is foreseen
 * before the edit, and the user's answer settles it in the edit's own bracket.
 *
 * <p>Every song starts at {@link Tempo#DEFAULT}.
 */
class StartingMarkTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    private static final int SLOWER_STEP_BPM = 20;
    private static final int SLOWER_BPM = Tempo.DEFAULT.beatsPerMinute().value() - SLOWER_STEP_BPM;

    private static final String SONG_MARKING = "Andante";
    private static final String CHANGE_MARKING = "Allegro";

    /** A song speed for which the dotted crotchet beat change gives a speed that is not whole. */
    private static final int UNEVEN_SONG_BPM = 100;

    /** What "dotted crotchet = crotchet" makes of {@link #UNEVEN_SONG_BPM}, rounded to whole beats. */
    private static final int UNEVEN_SONG_BPM_AFTER_BEAT_CHANGE = 67;

    /**
     * @param found    what the prediction answered
     * @param expected the mark it must answer, or {@code null} when it must answer nothing
     */
    private record Prediction(@Nullable StartingMark found, @Nullable Attachment expected) {}

    private static Prediction predictionOf(
        List<List<StaffElement>> lines,
        Function<Song, @Nullable StartingMark> predict,
        @Nullable Attachment expected
    ) {
        return new Prediction(predict.apply(songOfElements(Tempo.DEFAULT, lines)), expected);
    }

    private static Function<Song, @Nullable StartingMark> replacing(
        int lineIndex, ElementRange range, List<StaffElement> inserted
    ) {
        return song -> StartingMark.ofEdit(ProjectedEdit.replacing(song.getLine(lineIndex), range, inserted));
    }

    private static Function<Song, @Nullable StartingMark> deletingLine(int lineIndex) {
        return song -> StartingMark.ofLineDeletion(song.getLine(lineIndex));
    }

    /**
     * @param description the case, as the test's display name
     * @param prediction  builds the song and predicts the edit
     */
    private record PredictionCase(String description, Supplier<Prediction> prediction) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("predictionCases")
    void testTheMarkThatAnEditLeavesOnTheFirstElementIsForeseen(PredictionCase testCase) {
        var prediction = testCase.prediction().get();
        var found = prediction.found();
        var expected = prediction.expected();

        if (expected == null) {
            assertThat(found).isNull();
        } else {
            assertThat(found).isNotNull();
            assertThat(found.mark()).isSameAs(expected);
        }
    }

    static Stream<PredictionCase> predictionCases() {
        return Stream.of(
            new PredictionCase("a range deleted so that a marked note stands first", () -> {
                var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);

                return predictionOf(
                    List.of(List.of(crotchet(), crotchet(), marked(crotchet(), mark))),
                    replacing(FIRST_LINE, new ElementRange(0, 1), List.of()),
                    mark);
            }),

            new PredictionCase("a range deleted so that an unmarked note stands first", () ->
                predictionOf(
                    List.of(List.of(crotchet(), crotchet(), marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)))),
                    replacing(FIRST_LINE, ElementRange.single(0), List.of()),
                    null)),

            new PredictionCase("a marked note that already stands first and stays", () -> {
                var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);

                return predictionOf(
                    List.of(List.of(marked(crotchet(), mark), crotchet())),
                    replacing(FIRST_LINE, ElementRange.single(1), List.of()),
                    mark);
            }),

            new PredictionCase("a marked note that replaces the first note", () -> {
                var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);

                return predictionOf(
                    List.of(List.of(crotchet(), crotchet())),
                    replacing(FIRST_LINE, ElementRange.single(0), List.of(marked(crotchet(), mark))),
                    mark);
            }),

            new PredictionCase("a first line emptied, so that the next line's marked note stands first", () -> {
                var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);

                return predictionOf(
                    List.of(List.of(crotchet()), List.of(marked(crotchet(), mark))),
                    replacing(FIRST_LINE, ElementRange.single(0), List.of()),
                    mark);
            }),

            new PredictionCase("a first line deleted, so that the next line's marked note stands first", () -> {
                var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);

                return predictionOf(
                    List.of(List.of(crotchet()), List.of(marked(crotchet(), mark))),
                    deletingLine(FIRST_LINE),
                    mark);
            }),

            new PredictionCase("a first line deleted, so that the next line's unmarked note stands first", () ->
                predictionOf(
                    List.of(List.of(crotchet()), List.of(crotchet(), marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)))),
                    deletingLine(FIRST_LINE),
                    null)),

            new PredictionCase("a line other than the first deleted", () -> {
                var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);

                return predictionOf(
                    List.of(List.of(marked(crotchet(), mark)), List.of(crotchet())),
                    deletingLine(SECOND_LINE),
                    mark);
            }),

            new PredictionCase("the only line deleted", () ->
                predictionOf(List.of(List.of(crotchet())), deletingLine(FIRST_LINE), null)),

            new PredictionCase("a leading barline that the song removes after the deletion", () -> {
                var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);

                return predictionOf(
                    List.of(List.of(crotchet(), singleBarline(), marked(crotchet(), mark))),
                    replacing(FIRST_LINE, ElementRange.single(0), List.of()),
                    mark);
            }),

            new PredictionCase("a leading barline and the key change behind it", () -> {
                var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);

                return predictionOf(
                    List.of(List.of(
                        crotchet(), singleBarline(), keyChange(Key.ONE_SHARP), marked(crotchet(), mark))),
                    replacing(FIRST_LINE, ElementRange.single(0), List.of()),
                    mark);
            }));
    }

    /**
     * An edit that deletes the first of the two notes of the song's one line, so that the second,
     * which holds {@code mark}, stands first.
     *
     * @param description  the case, as the test's display name
     * @param songTempo    the song's own tempo
     * @param mark         builds the mark on the second note
     * @param answer       the user's answer
     * @param expectedTempo the song's tempo afterwards
     */
    private record AnswerCase(
        String description,
        Tempo songTempo,
        Supplier<MetronomeAttachment> mark,
        StartingMark.Answer answer,
        Tempo expectedTempo
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("answerCases")
    void testTheAnswerRemovesTheMarkWithoutAReportAndSetsTheSongsTempoAsItStates(AnswerCase testCase) {
        var markedNote = marked(crotchet(), testCase.mark().get());
        var song = songOfElements(testCase.songTempo(), List.of(List.of(crotchet(), markedNote)));
        var line = song.getLine(FIRST_LINE);
        var startingMark = StartingMark.ofEdit(ProjectedEdit.replacing(line, ElementRange.single(0), List.of()));

        assertThat(startingMark).isNotNull();

        ReportRecorder.whileRecording(reports -> {
            song.edit(null, () -> {
                line.deleteRange(line.effectiveRange(ElementRange.single(0)));
                startingMark.apply(testCase.answer());
            });

            assertThat(markedNote.findAttachment(AttachmentKind.METRONOME)).isNull();
            assertThat(line.getElement(0)).isSameAs(markedNote);
            assertThat(song.getTempo()).isEqualTo(testCase.expectedTempo());
            assertThat(reports.reports().stream().flatMap(List::stream)).isEmpty();
        });
    }

    static Stream<AnswerCase> answerCases() {
        var songTempo = new Tempo(
            BeatUnit.CROTCHET, new BeatsPerMinute(UNEVEN_SONG_BPM), new TempoMarking.Metronome(SONG_MARKING));
        var changedTempo = new Tempo(
            BeatUnit.QUAVER, new BeatsPerMinute(SLOWER_BPM), new TempoMarking.Metronome(CHANGE_MARKING));

        return Stream.of(
            new AnswerCase("remove a tempo change", songTempo,
                () -> new TempoChangeAttachment(changedTempo), StartingMark.Answer.REMOVE, songTempo),
            new AnswerCase("remove a beat change", songTempo,
                () -> new BeatChangeAttachment(new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)),
                StartingMark.Answer.REMOVE, songTempo),
            new AnswerCase("update to a tempo change", songTempo,
                () -> new TempoChangeAttachment(changedTempo), StartingMark.Answer.UPDATE, changedTempo),
            new AnswerCase("update to a beat change that keeps the song's marking", songTempo,
                () -> new BeatChangeAttachment(new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)),
                StartingMark.Answer.UPDATE,
                new Tempo(BeatUnit.CROTCHET, new BeatsPerMinute(UNEVEN_SONG_BPM_AFTER_BEAT_CHANGE),
                    songTempo.marking())));
    }
}
