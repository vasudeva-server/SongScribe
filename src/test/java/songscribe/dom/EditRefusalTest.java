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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.MessageSubscription;
import songscribe.message.mutation.ElementField;
import songscribe.message.notification.EditWasRefusedNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.TempoSongs.NO_MARK;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.lines;
import static songscribe.dom.TempoSongs.marks;
import static songscribe.dom.TempoSongs.songOf;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * What {@link Song#edit}, {@link Song#editForResult} and {@link Song#whenAccepted} promise about an edit
 * that the song refuses, and about one it accepts.
 */
class EditRefusalTest extends UnitTest {

    private static final int FAST_BPM = 192;
    private static final int SLIGHTLY_FASTER_BPM = 200;
    private static final int SLOWEST_BPM = BeatsPerMinute.MIN;

    private static final int FIRST_LINE = 0;
    private static final int FIRST_ELEMENT = 0;

    /** The element that carries the tempo change in {@link #slowSongWithAFastSection}. */
    private static final int TEMPO_CHANGE_INDEX = 1;

    private static final String FOLLOW_UP = "follow-up";
    private static final String FIRST_FOLLOW_UP = "first follow-up";
    private static final String SECOND_FOLLOW_UP = "second follow-up";
    private static final String SONG_DID_CHANGE = "song did change";
    private static final String EDIT_WAS_REFUSED = "edit was refused";

    /** What a refused edit must leave as it was. */
    private record SongState(
        Tempo tempo,
        List<List<StaffElement>> elements,
        List<@Nullable Object> marks,
        List<Boolean> tiedToNext,
        Object lyrics,
        List<Key> runningKeys
    ) {

        static SongState of(Song song) {
            var elements = song.getLines().stream().map(line -> List.copyOf(line.getElements())).toList();
            var marks = new ArrayList<@Nullable Object>();
            var tiedToNext = new ArrayList<Boolean>();

            for (var line : elements) {
                for (var element : line) {
                    marks.add(switch (element.findAttachment(AttachmentKind.METRONOME)) {
                        case null -> null;
                        case TempoChangeAttachment tempoChange -> tempoChange.getTempo();
                        case BeatChangeAttachment beatChange -> beatChange.getBeatChange();
                    });
                    tiedToNext.add(element instanceof NoteElement note && note.isTiedToNext());
                }
            }

            return new SongState(
                song.getTempo(), elements, marks, tiedToNext, LyricNotes.notation(song),
                song.getLines().stream().map(Line::getRunningKey).toList());
        }
    }

    /** Records, in order, what an edit posts and the follow-ups that run. */
    private static final class EventRecorder {

        private final List<String> events = new ArrayList<>();
        private final MessageSubscription subscription = new MessageSubscription(this);

        @Handler
        void songDidChange(SongDidChangeNotification notification) {
            events.add(SONG_DID_CHANGE);
        }

        @Handler
        void editWasRefused(EditWasRefusedNotification notification) {
            events.add(EDIT_WAS_REFUSED);
        }

        static void whileRecording(Consumer<List<String>> body) {
            var recorder = new EventRecorder();

            try {
                body.accept(recorder.events);
            } finally {
                recorder.subscription.dispose();
            }
        }
    }

    /**
     * @param description the case, as the test's display name
     * @param song        a song whose speeds are all in range
     * @param edit        an edit that leaves a speed out of range
     */
    private record RefusedCase(String description, Supplier<Song> song, Consumer<Song> edit) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Attachment eighthSpeed() {
        return beatChange(BeatUnit.SEMI_BREVE, BeatUnit.QUAVER);
    }

    /** Without its tempo change, the beat change after it leaves the range. */
    private static Song slowSongWithAFastSection() {
        return songOf(
            tempo(BeatUnit.CROTCHET, SLOWEST_BPM),
            lines(marks(NO_MARK, tempoChange(BeatUnit.CROTCHET, FAST_BPM)), marks(NO_MARK, eighthSpeed())));
    }

    private static Song fastSong() {
        return songOf(tempo(BeatUnit.CROTCHET, FAST_BPM), lines(marks(NO_MARK, eighthSpeed())));
    }

    /** The element that carries the tempo change also ends a word and begins a tie. */
    private static Song slowSongWithAWordAndATieAtItsTempoChange() {
        var marked = syllable("lo", SyllableEnd.WORD_END);
        marked.putAttachment(tempoChange(BeatUnit.CROTCHET, FAST_BPM));
        var slowed = crotchet();
        slowed.putAttachment(eighthSpeed());

        var song = songOfLines(
            List.of(List.of(syllable("hel", SyllableEnd.CONTINUES), marked, crotchet(), slowed)));
        var line = song.getLine(FIRST_LINE);

        song.withoutMutationTracking(() -> {
            song.setTempo(tempo(BeatUnit.CROTCHET, SLOWEST_BPM));
            line.addTie(line.noteAt(TEMPO_CHANGE_INDEX));
        });

        return song;
    }

    private static void setTempo(Song song, int beatsPerMinute) {
        song.setTempo(tempo(BeatUnit.CROTCHET, beatsPerMinute));
    }

    private static void deleteElement(Song song, int index) {
        var line = song.getLine(FIRST_LINE);
        line.deleteRange(line.effectiveRange(ElementRange.single(index)));
    }

    static Stream<RefusedCase> refusedCases() {
        return Stream.of(
            new RefusedCase("a slower song tempo", EditRefusalTest::fastSong, song -> setTempo(song, SLOWEST_BPM)),

            new RefusedCase("removing a tempo change", EditRefusalTest::slowSongWithAFastSection, song -> {
                var line = song.getLine(FIRST_LINE);
                var element = line.getElement(TEMPO_CHANGE_INDEX);
                line.modifyElement(TEMPO_CHANGE_INDEX, ElementField.METRONOME,
                    () -> element.removeAttachment(AttachmentKind.METRONOME));
            }),

            new RefusedCase("deleting the note that carries a tempo change",
                EditRefusalTest::slowSongWithAFastSection, song -> deleteElement(song, TEMPO_CHANGE_INDEX)),

            new RefusedCase("a deletion that also repairs a word and removes a tie",
                EditRefusalTest::slowSongWithAWordAndATieAtItsTempoChange,
                song -> deleteElement(song, TEMPO_CHANGE_INDEX)),

            new RefusedCase("deleting the line that carries a tempo change",
                EditRefusalTest::slowSongWithAFastSection, song -> song.deleteLine(FIRST_LINE)),

            // The edit deletes only the first note. The song then removes the mark of the note that
            // stands first.
            new RefusedCase("a deletion after which the song removes the mark that stands on the first element",
                EditRefusalTest::slowSongWithAFastSection, song -> deleteElement(song, FIRST_ELEMENT)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedCases")
    void testARefusedEditLeavesTheSongAsItWasAndRunsNoFollowUp(RefusedCase testCase) {
        var song = testCase.song().get();
        assertThat(TempoMap.of(song).firstOutOfRange()).as("the fixture starts in range").isNull();

        var before = SongState.of(song);

        try (var undo = new SongUndo()) {
            EventRecorder.whileRecording(events -> {
                var outcome = song.edit(null, () -> {
                    song.whenAccepted(() -> events.add(FOLLOW_UP));
                    testCase.edit().accept(song);
                });

                assertThat(outcome).isEqualTo(EditOutcome.REFUSED);
                assertThat(events).containsExactly(EDIT_WAS_REFUSED);
            });

            assertThat(SongState.of(song)).isEqualTo(before);
            assertThat(undo.history().isModified()).as("the song is modified").isFalse();
        }
    }

    @Test
    void testARefusedEditAnswersNoValueAndTheNextEditIsAccepted() {
        var song = fastSong();

        var refused = song.editForResult(null, () -> {
            setTempo(song, SLOWEST_BPM);
            return true;
        });
        var accepted = song.editForResult(null, () -> {
            setTempo(song, SLIGHTLY_FASTER_BPM);
            return true;
        });

        assertThat(refused).isEqualTo(new EditAnswer.Refused<Boolean>());
        assertThat(accepted).isEqualTo(new EditAnswer.Accepted<>(true));
        assertThat(song.getTempo()).isEqualTo(tempo(BeatUnit.CROTCHET, SLIGHTLY_FASTER_BPM));
    }

    @Test
    void testAnAcceptedEditRunsItsFollowUpBeforeTheSongDidChangeNotification() {
        var song = fastSong();

        EventRecorder.whileRecording(events -> {
            var outcome = song.edit(null, () -> {
                // Out of range until the outer bracket ends: only the outermost bracket judges.
                song.withModification(() -> setTempo(song, SLOWEST_BPM));
                song.whenAccepted(() -> events.add(FOLLOW_UP));
                setTempo(song, SLIGHTLY_FASTER_BPM);
            });

            assertThat(outcome).isEqualTo(EditOutcome.ACCEPTED);
            assertThat(events).containsExactly(FOLLOW_UP, SONG_DID_CHANGE);
        });
    }

    @Test
    void testSeveralFollowUpsRunInTheOrderOfTheCalls() {
        var song = fastSong();
        var ran = new ArrayList<String>();

        song.edit(null, () -> {
            song.whenAccepted(() -> ran.add(FIRST_FOLLOW_UP));
            setTempo(song, SLIGHTLY_FASTER_BPM);
            song.whenAccepted(() -> ran.add(SECOND_FOLLOW_UP));
        });

        assertThat(ran).containsExactly(FIRST_FOLLOW_UP, SECOND_FOLLOW_UP);
    }

    @Test
    void testAFollowUpWithNoOpenEditRunsAtOnce() {
        var song = fastSong();
        var ran = new ArrayList<String>();

        song.whenAccepted(() -> ran.add(FOLLOW_UP));

        assertThat(ran).containsExactly(FOLLOW_UP);
    }
}
