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
package songscribe.midi;

import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ArticulationType;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.ElementLocation;
import songscribe.dom.PlayOrder;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TempoMarking;
import songscribe.midi.MidiSequences.NoteSpeed;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.midi.MidiLetters.A_POSITION;
import static songscribe.midi.MidiLetters.B_POSITION;
import static songscribe.midi.MidiLetters.C_POSITION;
import static songscribe.midi.MidiLetters.ENDING_OVER_B_AND_C;
import static songscribe.midi.MidiLetters.FIRST_LINE;
import static songscribe.midi.MidiLetters.articulated;
import static songscribe.midi.MidiLetters.letterOf;
import static songscribe.midi.MidiLetters.lineWithoutAccidentals;
import static songscribe.midi.MidiLetters.marked;
import static songscribe.midi.MidiLetters.oneLineSong;
import static songscribe.midi.MidiLetters.song;
import static songscribe.midi.MidiSequences.PLAIN_PLAYBACK;
import static songscribe.midi.MidiSequences.REPEATED_PLAYBACK;
import static songscribe.midi.MidiSequences.expectedMicrosecondsPerQuarter;
import static songscribe.midi.MidiSequences.marks;
import static songscribe.midi.MidiSequences.noteSpeeds;
import static songscribe.midi.MidiSequences.playbackOf;
import static songscribe.midi.MidiSequences.playing;
import static songscribe.midi.MidiSequences.releaseTicks;

/**
 * {@code MidiSequenceBuilder}: each element plays at the speed in force at its location in the
 * score, scaled by the playback tempo, also for the element that playback lands on after a repeat
 * jumps back or an ending is skipped; a note sounds for the share that its override or the
 * playback gives; the tick of an element does not depend on the tempo or the note duration that
 * the playback chooses; and the sequence ends where the last played element's written duration
 * ends.
 */
class MidiPlaybackSpeedTest extends UnitTest {

    private static final int SLOWER_BPM = Tempo.DEFAULT.beatsPerMinute().value() / 2;

    private static final MidiProgram PIANO = new MidiProgram(0);
    private static final long WHOLE_PERCENT = 100;
    private static final PlaybackNoteDuration SHORT_NOTES = PlaybackNoteDuration.PERCENT_32;

    private static final int C_INDEX_IN_THREE_CROTCHETS = 2;

    private static final int THREE_CROTCHETS = 3;

    /** A, B, A, B and C: {@link #tempoChangeInRepeat} played with its repeat taken. */
    private static final int NOTES_OF_THE_REPEATED_SECTION = 5;

    private static final QuarterNotesPerMinute SONG_SPEED = Tempo.DEFAULT.quarterNotesPerMinute();

    private static final Tempo SLOWER_TEMPO = new Tempo(
        BeatUnit.CROTCHET, new BeatsPerMinute(SLOWER_BPM), new TempoMarking.Metronome(""));

    private static final BeatChange THREE_AGAINST_TWO = new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET);

    private static final QuarterNotesPerMinute SLOWER_SPEED = SLOWER_TEMPO.quarterNotesPerMinute();

    /**
     * A note that sounds, by letter, at a speed.
     *
     * @param letter the note, {@code A}, {@code B} or {@code C}
     * @param speed  the speed it must sound at
     */
    private record Played(String letter, QuarterNotesPerMinute speed) {}

    /**
     * @param description the case, as the test's display name
     * @param lines       the song's lines
     * @param ending      the range of the first line's elements an ending covers, or {@code null}
     * @param settings    how the playback sounds the song
     * @param expected    each note that sounds, in the order it sounds
     */
    private record SpeedCase(
        String description,
        SongFactory.LineBuilder[] lines,
        @Nullable ElementRange ending,
        PlaybackSettings settings,
        List<Played> expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("speedCases")
    void testEachNoteSoundsAtTheSpeedInForceAtItsLocation(SpeedCase testCase) throws Exception {
        var song = song(testCase.lines(), testCase.ending());

        var actual = noteSpeeds(playbackOf(song, testCase.settings()));

        assertThat(actual).extracting(note -> letterOf(note.pitch()))
            .containsExactlyElementsOf(testCase.expected().stream().map(Played::letter).toList());
        assertThat(actual).extracting(NoteSpeed::microsecondsPerQuarter)
            .containsExactlyElementsOf(testCase.expected().stream()
                .map(played -> microseconds(played.speed(), testCase.settings()))
                .toList());
    }

    static Stream<SpeedCase> speedCases() {
        var scaledByBeatChange = THREE_AGAINST_TWO.applyTo(SONG_SPEED);

        return Stream.of(
            new SpeedCase("a tempo change sets the speed of its note and the notes after it",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(marked(note(B_POSITION), new TempoChangeAttachment(SLOWER_TEMPO)));
                        line.append(note(C_POSITION));
                    })
                },
                null, PLAIN_PLAYBACK,
                List.of(new Played("A", SONG_SPEED), new Played("B", SLOWER_SPEED), new Played("C", SLOWER_SPEED))),

            new SpeedCase("a beat change scales the speed of its note and the notes after it",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(marked(note(B_POSITION), new BeatChangeAttachment(THREE_AGAINST_TWO)));
                        line.append(note(C_POSITION));
                    })
                },
                null, PLAIN_PLAYBACK,
                List.of(
                    new Played("A", SONG_SPEED),
                    new Played("B", scaledByBeatChange),
                    new Played("C", scaledByBeatChange))),

            new SpeedCase("a tempo change carries to the notes of the lines after it",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(marked(note(B_POSITION), new TempoChangeAttachment(SLOWER_TEMPO)));
                    }),
                    lineWithoutAccidentals(line -> line.append(note(C_POSITION)))
                },
                null, PLAIN_PLAYBACK,
                List.of(new Played("A", SONG_SPEED), new Played("B", SLOWER_SPEED), new Played("C", SLOWER_SPEED))),

            new SpeedCase("the playback tempo scales each speed in force",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(marked(note(B_POSITION), new TempoChangeAttachment(SLOWER_TEMPO)));
                    })
                },
                null,
                new PlaybackSettings(
                    PIANO, PlaybackTempo.PERCENT_150, PlaybackNoteDuration.PERCENT_100, PlayOrder.Repeats.NOT_TAKEN),
                List.of(new Played("A", SONG_SPEED), new Played("B", SLOWER_SPEED))),

            new SpeedCase("a repeat jumping back plays the section's first note at the speed written there",
                tempoChangeInRepeat(),
                null, REPEATED_PLAYBACK,
                List.of(
                    new Played("A", SONG_SPEED), new Played("B", SLOWER_SPEED),
                    new Played("A", SONG_SPEED), new Played("B", SLOWER_SPEED),
                    new Played("C", SLOWER_SPEED))),

            new SpeedCase("a skipped first ending lands on the second at the speed written there",
                tempoChangeInRepeat(),
                ENDING_OVER_B_AND_C, REPEATED_PLAYBACK,
                List.of(
                    new Played("A", SONG_SPEED), new Played("B", SLOWER_SPEED),
                    new Played("A", SONG_SPEED), new Played("C", SLOWER_SPEED))),

            new SpeedCase("with repeats off, a skipped first ending still sets the speed of what follows",
                tempoChangeInRepeat(),
                ENDING_OVER_B_AND_C, PLAIN_PLAYBACK,
                List.of(new Played("A", SONG_SPEED), new Played("C", SLOWER_SPEED)))
        );
    }

    /** {@code |: A B :| C}, with a tempo change on B. */
    private static SongFactory.LineBuilder[] tempoChangeInRepeat() {
        return new SongFactory.LineBuilder[] {
            lineWithoutAccidentals(line -> {
                line.append(repeatLeft());
                line.append(note(A_POSITION));
                line.append(marked(note(B_POSITION), new TempoChangeAttachment(SLOWER_TEMPO)));
                line.append(repeatRight());
                line.append(note(C_POSITION));
            })
        };
    }

    @Test
    void testPlaybackFromANoteSoundsItAtTheSpeedInForceAtItsLocation() throws Exception {
        var song = song(new SongFactory.LineBuilder[] {
            lineWithoutAccidentals(line -> {
                line.append(note(A_POSITION));
                line.append(marked(note(B_POSITION), new TempoChangeAttachment(SLOWER_TEMPO)));
                line.append(note(C_POSITION));
            })
        }, null);
        var fromC = new ElementLocation(FIRST_LINE, C_INDEX_IN_THREE_CROTCHETS);

        var actual = noteSpeeds(MidiSequenceBuilder.build(song, PLAIN_PLAYBACK, fromC));

        assertThat(actual).extracting(note -> letterOf(note.pitch())).containsExactly("C");
        assertThat(actual).extracting(NoteSpeed::microsecondsPerQuarter)
            .containsExactly(microseconds(SLOWER_SPEED, PLAIN_PLAYBACK));
    }

    /**
     * @param description  the case, as the test's display name
     * @param noteDuration the share the playback chooses
     * @param staccato     whether the note's articulation overrides it
     */
    private record ShareCase(String description, PlaybackNoteDuration noteDuration, boolean staccato) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("shareCases")
    void testANoteSoundsForTheShareThatItsOwnOverrideOrThePlaybackGives(ShareCase testCase) throws Exception {
        var song = oneLineSong(line -> line.append(testCase.staccato()
            ? articulated(note(A_POSITION), ArticulationType.STACCATO)
            : note(A_POSITION)));

        var releaseTick = releaseTicks(playbackOf(song, playing(testCase.noteDuration()))).getLast();

        var override = ArticulationType.STACCATO.getMidiDurationPercent();
        assertThat(override).isNotNull();
        var percent = testCase.staccato() ? override : testCase.noteDuration().percent();
        assertThat(releaseTick).isEqualTo(BeatUnit.CROTCHET.ticks() * (long) percent / WHOLE_PERCENT);
    }

    static Stream<ShareCase> shareCases() {
        return Stream.of(PlaybackNoteDuration.values()).flatMap(duration -> Stream.of(
            new ShareCase(duration + ", no articulation", duration, false),
            new ShareCase(duration + ", staccato", duration, true)));
    }

    static Stream<PlaybackSettings> allTempoAndDurationSettings() {
        return Stream.of(PlaybackTempo.values()).flatMap(tempo -> Stream.of(PlaybackNoteDuration.values())
            .map(duration -> new PlaybackSettings(PIANO, tempo, duration, PlayOrder.Repeats.TAKEN)));
    }

    @ParameterizedTest
    @MethodSource("allTempoAndDurationSettings")
    void testAnElementKeepsItsTickWhenASettingOtherThanTheRepeatsChanges(PlaybackSettings settings)
        throws Exception {
        var song = song(tempoChangeInRepeat(), null);

        var marks = marks(playbackOf(song, settings));

        assertThat(marks).isEqualTo(marks(playbackOf(song, REPEATED_PLAYBACK)));
    }

    /**
     * @param description the case, as the test's display name
     * @param lines       the song's lines
     * @param writtenCrotchets the written length of every element that plays, in crotchets
     * @param settings    how the playback sounds the song, with notes that release before their
     *                    written end
     */
    private record EndCase(
        String description, SongFactory.LineBuilder[] lines, int writtenCrotchets, PlaybackSettings settings
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("endCases")
    void testTheSequenceEndsWhereTheLastPlayedNotesWrittenDurationEnds(EndCase testCase) throws Exception {
        var song = song(testCase.lines(), null);

        var sequence = playbackOf(song, testCase.settings());

        var writtenEnd = (long) testCase.writtenCrotchets() * BeatUnit.CROTCHET.ticks();
        assertThat(releaseTicks(sequence).getLast())
            .as("the last note releases before its written end")
            .isLessThan(writtenEnd);
        assertThat(sequence.getTracks()[0].ticks()).isEqualTo(writtenEnd);
    }

    static Stream<EndCase> endCases() {
        var shortNotes = playing(SHORT_NOTES);
        var shortNotesWithRepeats = new PlaybackSettings(PIANO, PlaybackTempo.PERCENT_100, SHORT_NOTES, PlayOrder.Repeats.TAKEN);

        return Stream.of(
            new EndCase("three notes",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(note(B_POSITION));
                        line.append(note(C_POSITION));
                    })
                },
                THREE_CROTCHETS, shortNotes),
            new EndCase("a song that ends in a rest",
                new SongFactory.LineBuilder[] {
                    lineWithoutAccidentals(line -> {
                        line.append(note(A_POSITION));
                        line.append(note(B_POSITION));
                        line.append(crotchetRest());
                    })
                },
                THREE_CROTCHETS, shortNotes),
            new EndCase("a repeated section ends after the notes the repeat plays",
                tempoChangeInRepeat(),
                NOTES_OF_THE_REPEATED_SECTION, shortNotesWithRepeats)
        );
    }

    private static int microseconds(QuarterNotesPerMinute speed, PlaybackSettings settings) {
        return expectedMicrosecondsPerQuarter(speed, settings.playbackTempo());
    }
}
