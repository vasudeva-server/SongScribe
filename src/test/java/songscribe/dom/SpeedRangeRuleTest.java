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

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.message.mutation.ElementField;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.TempoSongs.NO_MARK;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.lines;
import static songscribe.dom.TempoSongs.marks;
import static songscribe.dom.TempoSongs.songOf;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * {@link SpeedRangeRule}'s promise, kept by every edit: afterwards every speed in the song is in
 * range, each beat change that took the speed out of range, given the marks that stay before it,
 * is removed, and each removal is reported once.
 */
class SpeedRangeRuleTest extends UnitTest {

    private static final int FAST_BPM = 192;
    private static final int SLIGHTLY_FASTER_BPM = 200;
    private static final int SLOW_BPM = 48;
    private static final int SLOWEST_BPM = BeatsPerMinute.MIN;

    private static final int LINE = 0;

    /** The index of the tempo change in the third case. */
    private static final int TEMPO_CHANGE_INDEX = 2;

    private static Attachment eighthSpeed() {
        return beatChange(BeatUnit.SEMI_BREVE, BeatUnit.QUAVER);
    }

    /**
     * @param description       the case, as the test's display name
     * @param lines             the marks of each element of each line, in song order
     * @param edit              the edit, inside a modification bracket
     * @param standingAfterEdit whether the element at each index of the line still holds a mark
     * @param expectedRemovals  how many beat changes the edit's report lists as removed
     */
    private record SpeedRangeCase(
        String description,
        List<List<@Nullable Attachment>> lines,
        Consumer<Song> edit,
        List<Boolean> standingAfterEdit,
        int expectedRemovals
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("speedRangeCases")
    void testAnEditLeavesEverySpeedInRangeAndReportsEachBeatChangeItRemoved(SpeedRangeCase testCase) {
        var song = songOf(tempo(BeatUnit.CROTCHET, FAST_BPM), testCase.lines());
        var line = song.getLine(LINE);
        assertThat(TempoMap.of(song).firstOutOfRange()).as("the marks stand in range before the edit").isNull();

        ReportRecorder.whileRecording(recorder -> {
            song.withModification(() -> testCase.edit().accept(song));

            assertThat(TempoMap.of(song).firstOutOfRange()).as("every speed is in range afterwards").isNull();
            assertThat(marked(line)).containsExactlyElementsOf(testCase.standingAfterEdit());
            assertThat(recorder.reports().stream().flatMap(List::stream).map(ReportedChange::heading))
                .containsExactlyElementsOf(
                    Collections.nCopies(testCase.expectedRemovals(), ChangeHeading.BEAT_CHANGES_REMOVED));
        });
    }

    private static List<Boolean> marked(Line line) {
        return line.getElements().stream()
            .map(element -> element.findAttachment(AttachmentKind.METRONOME) != null)
            .toList();
    }

    private static Consumer<Song> setSongTempoTo(int beatsPerMinute) {
        return song -> song.setTempo(tempo(BeatUnit.CROTCHET, beatsPerMinute));
    }

    static Stream<SpeedRangeCase> speedRangeCases() {
        var halfSpeed = beatChange(BeatUnit.MINIM, BeatUnit.CROTCHET);

        return Stream.of(
            new SpeedRangeCase("an edit that leaves every speed in range removes nothing",
                lines(marks(NO_MARK, eighthSpeed(), halfSpeed)),
                setSongTempoTo(SLIGHTLY_FASTER_BPM),
                List.of(false, true, true), 0),

            // Slowed to SLOW_BPM the first mark is out, and the second is out only while the first
            // stands: without it the second leaves the speed at a half.
            new SpeedRangeCase("removing a beat change brings a later one back into range, so one is removed",
                lines(marks(NO_MARK, eighthSpeed(), halfSpeed)),
                setSongTempoTo(SLOW_BPM),
                List.of(false, false, true), 1),

            // The tempo change decouples the two beat changes: each is judged against its own speed.
            new SpeedRangeCase("each offender is removed and reported once",
                lines(marks(NO_MARK, eighthSpeed(), tempoChange(BeatUnit.CROTCHET, FAST_BPM), eighthSpeed())),
                song -> {
                    song.setTempo(tempo(BeatUnit.CROTCHET, SLOWEST_BPM));

                    var line = song.getLine(LINE);
                    var element = line.getElement(TEMPO_CHANGE_INDEX);

                    line.modifyElement(TEMPO_CHANGE_INDEX, ElementField.METRONOME,
                        () -> element.putAttachment(tempoChange(BeatUnit.CROTCHET, SLOWEST_BPM)));
                },
                List.of(false, false, true, false), 2)
        );
    }
}
