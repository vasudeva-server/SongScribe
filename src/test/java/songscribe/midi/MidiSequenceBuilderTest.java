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
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.sound.midi.InvalidMidiDataException;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.ArticulationType;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementLocation;
import songscribe.dom.Key;
import songscribe.dom.LineDraft;
import songscribe.dom.NoteElement;
import songscribe.dom.PlayOrder;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TempoMarking;
import songscribe.midi.MidiSequences.Bend;
import songscribe.midi.MidiSequences.Expression;
import songscribe.midi.MidiSequences.Mark;
import songscribe.midi.MidiSequences.NoteSpeed;
import songscribe.midi.MidiSequences.Strike;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.semiquaver;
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
import static songscribe.midi.MidiLetters.sliding;
import static songscribe.midi.MidiLetters.song;
import static songscribe.midi.MidiSequences.PLAIN_PLAYBACK;
import static songscribe.midi.MidiSequences.REPEATED_PLAYBACK;
import static songscribe.midi.MidiSequences.bends;
import static songscribe.midi.MidiSequences.expectedMicrosecondsPerQuarter;
import static songscribe.midi.MidiSequences.expressions;
import static songscribe.midi.MidiSequences.marks;
import static songscribe.midi.MidiSequences.noteSpeeds;
import static songscribe.midi.MidiSequences.playbackOf;
import static songscribe.midi.MidiSequences.playing;
import static songscribe.midi.MidiSequences.releaseTicks;
import static songscribe.midi.MidiSequences.shareOf;
import static songscribe.midi.MidiSequences.strikes;
import static songscribe.midi.PlaybackChannel.NORMAL_EXPRESSION;
import static songscribe.NullGuards.assertNonNull;

/**
 * What the sequences that {@link MidiSequenceBuilder} builds hold.
 *
 * <p>Markers: one {@link ReachedElementMarker} for each step of the
 * {@link songscribe.dom.PlayOrder}, at the tick where playback reaches it.
 *
 * <p>Speeds: each element plays at the speed in force at its location in the score, scaled by the
 * playback tempo, also for the element that playback lands on after a repeat jumps back or an
 * ending is skipped; a note sounds for the share that its override or the playback gives; the tick
 * of an element does not depend on the tempo or the note duration that the playback chooses; and
 * the sequence ends where the last played element's written duration ends.
 *
 * <p>Lead-in: a lead-in sequence strikes and times the song from the lead-in start, and then the
 * whole song, each as a build of that part alone does; the repeat tick is the length of the first
 * part.
 *
 * <p>Slides: the pitch of a glissando, a fall and a grace note with a glissando, and the state of
 * the channel after them.
 *
 * <p>Ties: a tie chain plays as one note, and a tied note that playback leaves without reaching the
 * note its tie leads to is released.
 *
 * <p>Velocities: notes strike as {@link VelocityMap#from} decides, by the dynamic in force in score
 * order and the accent.
 */
class MidiSequenceBuilderTest extends UnitTest {

    private static final long QUARTER = BeatUnit.CROTCHET.ticks();

    private static final int SLOWER_BPM = Tempo.DEFAULT.beatsPerMinute().value() / 2;

    private static final Tempo SLOWER_TEMPO = new Tempo(
        BeatUnit.CROTCHET, new BeatsPerMinute(SLOWER_BPM), new TempoMarking.Metronome(""));

    private static final int C_INDEX_IN_THREE_CROTCHETS = 2;

    @Nested
    class LeadIn {

        @Test
        void testEachPartOfALeadInSequencePlaysAsItDoesAlone() throws Exception {
            var song = song(new SongFactory.LineBuilder[] {
                lineWithoutAccidentals(line -> {
                    line.append(note(A_POSITION));
                    line.append(note(B_POSITION));
                    line.append(marked(
                        marked(note(C_POSITION), new TempoChangeAttachment(SLOWER_TEMPO)),
                        new DynamicAttachment(DynamicType.FORTE)));
                })
            }, null);
            var fromC = new ElementLocation(FIRST_LINE, C_INDEX_IN_THREE_CROTCHETS);

            var built = MidiSequenceBuilder.buildWithLeadIn(song, PLAIN_PLAYBACK, fromC);

            var leadIn = MidiSequenceBuilder.build(song, PLAIN_PLAYBACK, fromC);
            var wholeSong = playbackOf(song, PLAIN_PLAYBACK);
            var wholeStrikes = strikes(wholeSong);
            assertThat(wholeStrikes.getFirst().velocity())
                .as("a dynamic that carried over from the end would change the first note")
                .isNotEqualTo(wholeStrikes.getLast().velocity());
            assertThat(built.repeatTick()).isEqualTo(leadIn.getTickLength());
            assertThat(strikes(built.sequence()))
                .extracting(Strike::tick, Strike::pitch, Strike::velocity)
                .containsExactlyElementsOf(Stream.concat(
                        strikes(leadIn).stream()
                            .map(strike -> tuple(strike.tick(), strike.pitch(), strike.velocity())),
                        wholeStrikes.stream()
                            .map(strike -> tuple(
                                built.repeatTick() + strike.tick(), strike.pitch(), strike.velocity())))
                    .toList());
            assertThat(noteSpeeds(built.sequence()))
                .containsExactlyElementsOf(
                    Stream.concat(noteSpeeds(leadIn).stream(), noteSpeeds(wholeSong).stream()).toList());
        }
    }

    @Nested
    class Markers {

        /** The elements of {@code |: A :| B}. */
        private static final int OPENER_INDEX = 0;
        private static final int A_INDEX = 1;
        private static final int CLOSER_INDEX = 2;
        private static final int B_INDEX = 3;

        @Test
        void testTheSequenceMarksEachStepAtTheTickWherePlaybackReachesIt() throws Exception {
            var song = oneLineSong(line -> {
                line.append(repeatLeft());
                line.append(note(A_POSITION));
                line.append(repeatRight());
                line.append(note(B_POSITION));
            });

            var sequence = playbackOf(song, REPEATED_PLAYBACK);

            assertThat(marks(sequence)).containsExactly(
                markAt(0, OPENER_INDEX),
                markAt(0, A_INDEX),
                markAt(QUARTER, A_INDEX),
                markAt(2 * QUARTER, CLOSER_INDEX),
                markAt(2 * QUARTER, B_INDEX));
        }

        private static Mark markAt(long tick, int elementIndex) {
            return new Mark(tick, new ElementLocation(FIRST_LINE, elementIndex));
        }
    }

    @Nested
    class Speeds {

        private static final PlaybackNoteDuration SHORT_NOTES = PlaybackNoteDuration.PERCENT_32;

        private static final int THREE_CROTCHETS = 3;

        /** A, B, A, B and C: {@link #tempoChangeInRepeat} played with its repeat taken. */
        private static final int NOTES_OF_THE_REPEATED_SECTION = 5;

        private static final QuarterNotesPerMinute SONG_SPEED = Tempo.DEFAULT.quarterNotesPerMinute();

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

                new SpeedCase("the playback tempo scales each speed in force",
                    new SongFactory.LineBuilder[] {
                        lineWithoutAccidentals(line -> {
                            line.append(note(A_POSITION));
                            line.append(marked(note(B_POSITION), new TempoChangeAttachment(SLOWER_TEMPO)));
                        })
                    },
                    null,
                    playing(PlaybackTempo.PERCENT_150, PlaybackNoteDuration.PERCENT_100, PlayOrder.Repeats.NOT_TAKEN),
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
         * @param articulation the note's articulation, or {@code null} for none
         */
        private record ShareCase(
            String description, PlaybackNoteDuration noteDuration, @Nullable ArticulationType articulation
        ) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("shareCases")
        void testANoteSoundsForTheShareThatItsOwnOverrideOrThePlaybackGives(ShareCase testCase) throws Exception {
            var articulation = testCase.articulation();
            var song = oneLineSong(line -> line.append(articulation == null
                ? note(A_POSITION)
                : articulated(note(A_POSITION), articulation)));

            var releaseTick = releaseTicks(playbackOf(song, playing(testCase.noteDuration()))).getLast();

            var override = articulation == null ? null : articulation.getMidiDurationPercent();
            var percent = override != null ? override : testCase.noteDuration().percent();
            assertThat(releaseTick).isEqualTo(shareOf(BeatUnit.CROTCHET.ticks(), percent));
        }

        static Stream<ShareCase> shareCases() {
            return Stream.of(PlaybackNoteDuration.values()).flatMap(duration -> Stream.concat(
                Stream.of(new ShareCase(duration + ", no articulation", duration, null)),
                Stream.of(ArticulationType.values())
                    .map(articulation -> new ShareCase(duration + ", " + articulation, duration, articulation))));
        }

        static Stream<PlaybackSettings> allTempoAndDurationSettings() {
            return Stream.of(PlaybackTempo.values()).flatMap(tempo -> Stream.of(PlaybackNoteDuration.values())
                .map(duration -> playing(tempo, duration, PlayOrder.Repeats.TAKEN)));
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
            var shortNotesWithRepeats = playing(PlaybackTempo.PERCENT_100, SHORT_NOTES, PlayOrder.Repeats.TAKEN);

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

    @Nested
    class Slides {

        /** How close a pitch bend comes to a whole number of semitones. */
        private static final double BEND_TOLERANCE = 0.01;

        private static final PlaybackSettings SHORT_NOTES = playing(PlaybackNoteDuration.PERCENT_32);
        private static final PlaybackSettings NORMAL_NOTES = playing(PlaybackNoteDuration.PERCENT_66);

        private static final int GRACE_INDEX = 0;
        private static final int HOST_INDEX = 1;

        /**
         * Two notes a glissando or a grace note joins.
         *
         * @param description  the case, as the test's display name
         * @param from         the staff position of the first note
         * @param to           the staff position of the second
         */
        private record Pair(String description, int from, int to) {}

        static Stream<Pair> pairs() {
            return Stream.of(
                new Pair("falling", A_POSITION, C_POSITION),
                new Pair("rising", C_POSITION, A_POSITION));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("pairs")
        void testAGlissandoReleasesOneTickEarlyAndSlidesToThePitchOfItsTarget(Pair pair) throws Exception {
            var song = oneLineSong(line -> {
                line.append(sliding(articulated(note(pair.from()), ArticulationType.STACCATO), Slide.GLISSANDO));
                line.append(note(pair.to()));
            });

            var sequence = playbackOf(song, SHORT_NOTES);

            var interval = pitchAt(song, 1) - pitchAt(song, 0);
            assertThat(releaseTicks(sequence).getFirst()).isEqualTo(QUARTER - 1);
            assertThat(bends(sequence))
                .filteredOn(bend -> bend.tick() <= QUARTER)
                .anySatisfy(bend -> assertThat(bend.semitones()).isCloseTo(interval, within(BEND_TOLERANCE)))
                .allSatisfy(bend -> assertThat(Math.abs(bend.semitones()))
                    .isLessThanOrEqualTo(Math.abs(interval) + BEND_TOLERANCE));
            assertThat(strikes(sequence).getLast().bendSemitones()).isZero();
        }

        @ParameterizedTest(name = "staccato: {0}")
        @ValueSource(booleans = {false, true})
        void testAFallKeepsItsArticulationAndSlidesDownToItsRelease(boolean staccato) throws Exception {
            var song = oneLineSong(line -> {
                var falling = staccato
                    ? articulated(note(A_POSITION), ArticulationType.STACCATO)
                    : note(A_POSITION);
                line.append(sliding(falling, Slide.FALL));
                line.append(note(A_POSITION));
            });

            var sequence = playbackOf(song, NORMAL_NOTES);

            var release = releaseTicks(sequence).getFirst();
            var percent = staccato
                ? assertNonNull(ArticulationType.STACCATO.getMidiDurationPercent())
                : PlaybackNoteDuration.PERCENT_66.percent();
            assertThat(release).isEqualTo(shareOf(QUARTER, percent));

            var fallBends = bends(sequence).stream().filter(bend -> bend.tick() <= release).toList();
            assertThat(fallBends).extracting(Bend::semitones).isSortedAccordingTo((first, second) ->
                Double.compare(second, first));
            assertThat(fallBends.getLast().semitones()).isNegative();
            assertThat(strikes(sequence).getLast().bendSemitones()).isZero();
        }

        @Test
        void testTheNoteAfterAFallStrikesAtTheNormalExpression() throws Exception {
            var song = oneLineSong(line -> {
                line.append(sliding(note(A_POSITION), Slide.FALL));
                line.append(note(A_POSITION));
            });

            assertThat(strikes(playbackOf(song, NORMAL_NOTES))).extracting(Strike::expression)
                .containsExactly(NORMAL_EXPRESSION, NORMAL_EXPRESSION);
        }

        @Test
        void testASequenceThatEndsInASlideLeavesTheChannelUnbentAndAtTheExpressionItStartedWith() throws Exception {
            var song = oneLineSong(line -> {
                line.append(sliding(note(A_POSITION), Slide.FALL));
            });

            var sequence = playbackOf(song, NORMAL_NOTES);

            assertThat(expressions(sequence)).extracting(Expression::value)
                .anyMatch(value -> value < NORMAL_EXPRESSION)
                .startsWith(NORMAL_EXPRESSION)
                .endsWith(NORMAL_EXPRESSION);
            assertThat(bends(sequence).getLast().semitones()).isZero();
        }

        @Test
        void testTheSlideFromAGraceNoteEndsAtTheNormalExpression() throws Exception {
            var song = oneLineSong(line -> {
                line.append(sliding(graceQuaver(A_POSITION), Slide.GLISSANDO));
                line.append(note(C_POSITION));
            });

            var sequence = playbackOf(song, NORMAL_NOTES);

            assertThat(strikes(sequence).getFirst().expression()).isLessThan(NORMAL_EXPRESSION);
            assertThat(expressions(sequence).getLast().value()).isEqualTo(NORMAL_EXPRESSION);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("pairs")
        void testAGraceNoteWithAGlissandoStartsItsHostAtItsPitchAndSofter(Pair pair) throws Exception {
            var song = oneLineSong(line -> {
                line.append(sliding(graceQuaver(pair.from()), Slide.GLISSANDO));
                line.append(note(pair.to()));
            });
            var alone = oneLineSong(line -> line.append(note(pair.to())));

            var sequence = playbackOf(song, NORMAL_NOTES);

            var host = pitchAt(song, HOST_INDEX);
            assertThat(strikes(sequence)).extracting(Strike::pitch).containsExactly(host);
            var strike = strikes(sequence).getFirst();
            assertThat(strike.tick()).isZero();
            assertThat(strike.bendSemitones()).isCloseTo(pitchAt(song, GRACE_INDEX) - host, within(BEND_TOLERANCE));
            assertThat(bends(sequence).getLast().semitones()).isZero();
            assertThat(strike.velocity()).isLessThan(strikes(playbackOf(alone, NORMAL_NOTES)).getFirst().velocity());
        }

        /**
         * A host, short enough that its own slide would start before the slide from its grace note ends.
         *
         * @param description  the case, as the test's display name
         * @param host         makes the host, with no slide
         * @param slide        the slide that ends the host
         * @param isOwnSlideHeard whether the slide from the grace note leaves time for {@code slide}
         */
        private record ShortHost(
            String description, Supplier<NoteElement> host, Slide slide, boolean isOwnSlideHeard) {}

        static Stream<ShortHost> shortHosts() {
            return Stream.of(
                new ShortHost("a glissando that is shortened",
                    () -> semiquaver(B_POSITION, Stem.AUTO), Slide.GLISSANDO, true),
                new ShortHost("a glissando with no time left",
                    () -> demiSemiquaver(B_POSITION, Stem.AUTO), Slide.GLISSANDO, false),
                new ShortHost("a fall that is shortened",
                    () -> quaver(B_POSITION, Stem.AUTO), Slide.FALL, true),
                new ShortHost("a fall with no time left",
                    () -> semiquaver(B_POSITION, Stem.AUTO), Slide.FALL, false));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("shortHosts")
        void testTheSlideFromAGraceNoteKeepsItsLengthAndTheSlideOfItsHostGivesUpTime(ShortHost testCase)
            throws Exception {
            var slideIn = bends(playbackOf(graceNoteBefore(testCase.host().get()), NORMAL_NOTES));

            var actual = bends(playbackOf(
                graceNoteBefore(sliding(testCase.host().get(), testCase.slide())), NORMAL_NOTES));

            assertThat(slideIn).isNotEmpty();
            assertThat(actual).startsWith(slideIn.toArray(Bend[]::new));

            var ownSlide = actual.subList(slideIn.size(), actual.size());

            if (testCase.isOwnSlideHeard()) {
                assertThat(ownSlide)
                    .allSatisfy(bend -> assertThat(bend.tick()).isGreaterThanOrEqualTo(slideIn.getLast().tick()))
                    .anySatisfy(bend -> assertThat(bend.semitones()).isNotZero());
            } else {
                assertThat(ownSlide).isEmpty();
            }
        }

        /** A grace note that slides into {@code host}, and a note after it. */
        private static Song graceNoteBefore(NoteElement host) {
            return oneLineSong(line -> {
                line.append(sliding(graceQuaver(C_POSITION), Slide.GLISSANDO));
                line.append(host);
                line.append(note(A_POSITION));
            });
        }

        private static int pitchAt(Song song, int elementIndex) {
            return ((NoteElement) song.getLine(FIRST_LINE).getElement(elementIndex)).getPitch();
        }
    }

    @Nested
    class Ties {

        private static final int PITCH = 3;

        /** The written notes of a tied pair, and of a chain with a middle note. */
        private static final int PAIR_NOTES = 2;
        private static final int CHAIN_NOTES = 3;

        private static final long END_OF_THIRD_NOTE = 3 * QUARTER;

        /** Shorter than the written length, so the release shows which notes of a chain are shortened. */
        private static final PlaybackNoteDuration CHAIN_NOTE_DURATION = PlaybackNoteDuration.PERCENT_66;

        /**
         * A tie chain, and how many written notes it joins.
         *
         * @param description  the case, as the test's display name
         * @param lines        the song's lines in compact notation, holding the chain and bars
         * @param writtenNotes the written notes the chain joins
         */
        private record ChainCase(String description, String[] lines, int writtenNotes) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("chainCases")
        void testAChainStrikesOnceAndReleasesWhereItsLastNoteReleases(ChainCase testCase) throws Exception {
            var chain = playbackOf(compactSong(Key.NO_ACCIDENTALS, testCase.lines()), playing(CHAIN_NOTE_DURATION));

            var startOfLastNote = (testCase.writtenNotes() - 1) * QUARTER;
            assertThat(strikes(chain)).extracting(Strike::tick).containsExactly(0L);
            assertThat(releaseTicks(chain))
                .as("one release, after the last note of the chain sounds for its share, the earlier ones in full")
                .containsExactly(startOfLastNote + shareOf(QUARTER, CHAIN_NOTE_DURATION.percent()));
        }

        static Stream<ChainCase> chainCases() {
            return Stream.of(
                new ChainCase("a tied pair", new String[] {PITCH + " ~ " + PITCH}, PAIR_NOTES),
                new ChainCase("a tied pair across a barline", new String[] {PITCH + " ~ | " + PITCH}, PAIR_NOTES),
                new ChainCase("a tied pair across a line break", new String[] {PITCH + " ~", "" + PITCH}, PAIR_NOTES),
                new ChainCase("a chain of three",
                    new String[] {PITCH + " ~ " + PITCH + " ~ " + PITCH}, CHAIN_NOTES),
                new ChainCase("a chain of three across a line break",
                    new String[] {PITCH + " ~ " + PITCH + " ~", "" + PITCH}, CHAIN_NOTES)
            );
        }

        /**
         * A tie that the order of play parts.
         *
         * @param description the case, as the test's display name
         * @param line        the song's one line
         * @param ending      the range an ending covers, or {@code null}
         * @param settings    how the playback sounds the song
         * @param start       where playback starts
         * @param strikeTicks where notes strike
         * @param releaseTicks where notes release
         */
        private record PartedCase(
            String description,
            SongFactory.LineBuilder line,
            @Nullable ElementRange ending,
            PlaybackSettings settings,
            ElementLocation start,
            List<Long> strikeTicks,
            List<Long> releaseTicks
        ) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("partedCases")
        void testATieThatTheOrderOfPlayPartsReleasesAndStrikesAgain(PartedCase testCase) throws Exception {
            var song = song(new SongFactory.LineBuilder[] {testCase.line()}, testCase.ending());

            var sequence = MidiSequenceBuilder.build(song, testCase.settings(), testCase.start());

            assertThat(strikes(sequence)).extracting(Strike::tick).containsExactlyElementsOf(testCase.strikeTicks());
            assertThat(releaseTicks(sequence)).containsExactlyElementsOf(testCase.releaseTicks());
        }

        private static void appendTied(LineDraft line) {
            var tied = note(A_POSITION);
            line.append(tied);
            line.line().addTie(tied);
        }

        static Stream<PartedCase> partedCases() {
            return Stream.of(
                new PartedCase("a repeat that goes back releases the tied note, and reaches its target later",
                    lineWithoutAccidentals(line -> {
                        line.append(repeatLeft());
                        appendTied(line);
                        line.append(repeatRight());
                        line.append(note(A_POSITION));
                    }),
                    null, REPEATED_PLAYBACK, ElementLocation.SONG_START,
                    List.of(0L, QUARTER), List.of(QUARTER, END_OF_THIRD_NOTE)),

                new PartedCase("a skipped first ending releases the note tied into it",
                    lineWithoutAccidentals(line -> {
                        line.append(repeatLeft());
                        appendTied(line);
                        line.append(note(A_POSITION));
                        line.append(repeatRight());
                        line.append(note(C_POSITION));
                    }),
                    ENDING_OVER_B_AND_C, PLAIN_PLAYBACK, ElementLocation.SONG_START,
                    List.of(0L, QUARTER), List.of(QUARTER, 2 * QUARTER)),

                new PartedCase("playback that starts on the note a tie leads to strikes it",
                    lineWithoutAccidentals(line -> {
                        appendTied(line);
                        line.append(note(A_POSITION));
                    }),
                    null, PLAIN_PLAYBACK, new ElementLocation(FIRST_LINE, 1),
                    List.of(0L), List.of(QUARTER))
            );
        }
    }

    @Nested
    class Velocities {

        /**
         * @param description the case, as the test's display name
         * @param lines       the song's lines
         * @param settings    how the playback sounds the song
         * @param start       where playback starts
         * @param expected    the dynamic under which each note that sounds strikes, in order
         */
        private record DynamicCase(
            String description,
            SongFactory.LineBuilder[] lines,
            PlaybackSettings settings,
            ElementLocation start,
            List<DynamicType> expected
        ) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("dynamicCases")
        void testEachNoteStrikesUnderTheDynamicInForceAtItsLocation(DynamicCase testCase) throws Exception {
            var song = song(testCase.lines(), null);

            var sequence = MidiSequenceBuilder.build(song, testCase.settings(), testCase.start());

            var expected = testCase.expected().stream()
                .map(dynamic -> velocityOfOneNote(under(note(A_POSITION), dynamic)))
                .toList();
            assertThat(strikes(sequence)).extracting(Strike::velocity).containsExactlyElementsOf(expected);
        }

        static Stream<DynamicCase> dynamicCases() {
            var mezzoForte = DynamicType.MEZZO_FORTE;
            var piano = DynamicType.PIANO;
            var forte = DynamicType.FORTE;

            return Stream.of(
                new DynamicCase("a note before any dynamic strikes mezzo-forte",
                    new SongFactory.LineBuilder[] {
                        lineWithoutAccidentals(line -> {
                            line.append(note(A_POSITION));
                            line.append(under(note(A_POSITION), forte));
                            line.append(note(A_POSITION));
                        })
                    },
                    PLAIN_PLAYBACK, ElementLocation.SONG_START, List.of(mezzoForte, forte, forte)),

                new DynamicCase("a dynamic holds over the lines after it",
                    new SongFactory.LineBuilder[] {
                        lineWithoutAccidentals(line -> line.append(under(note(A_POSITION), piano))),
                        lineWithoutAccidentals(line -> line.append(note(A_POSITION)))
                    },
                    PLAIN_PLAYBACK, ElementLocation.SONG_START, List.of(piano, piano)),

                new DynamicCase("a repeat jumping back does not carry a later dynamic with it",
                    new SongFactory.LineBuilder[] {
                        lineWithoutAccidentals(line -> {
                            line.append(repeatLeft());
                            line.append(note(A_POSITION));
                            line.append(under(note(A_POSITION), forte));
                            line.append(repeatRight());
                        })
                    },
                    REPEATED_PLAYBACK, ElementLocation.SONG_START,
                    List.of(mezzoForte, forte, mezzoForte, forte)),

                new DynamicCase("playback from a note keeps the dynamic written before it",
                    new SongFactory.LineBuilder[] {
                        lineWithoutAccidentals(line -> {
                            line.append(under(note(A_POSITION), piano));
                            line.append(note(A_POSITION));
                        })
                    },
                    PLAIN_PLAYBACK, new ElementLocation(FIRST_LINE, 1), List.of(piano))
            );
        }

        @ParameterizedTest
        @EnumSource(DynamicType.class)
        void testANoteStrikesWithTheShareOfTheMaximumThatItsDynamicStates(DynamicType dynamic) {
            var velocity = velocityOfOneNote(under(note(A_POSITION), dynamic));

            var oneVelocityStep = 1.0 / Velocity.MAX;
            assertThat((double) velocity / Velocity.MAX)
                .isCloseTo(dynamic.getVelocityFraction(), within(oneVelocityStep));
        }

        @ParameterizedTest
        @EnumSource(DynamicType.class)
        void testAnAccentStrikesHarderThanItsDynamicUpToTheMaximum(DynamicType dynamic) {
            var plain = velocityOfOneNote(under(note(A_POSITION), dynamic));

            var accented = velocityOfOneNote(
                articulated(under(note(A_POSITION), dynamic), ArticulationType.ACCENT));

            if (plain == Velocity.MAX) {
                assertThat(accented).isEqualTo(Velocity.MAX);
            } else {
                assertThat(accented).isGreaterThan(plain).isLessThanOrEqualTo(Velocity.MAX);
            }
        }

        private static NoteElement under(NoteElement note, DynamicType dynamic) {
            return marked(note, new DynamicAttachment(dynamic));
        }

        private static int velocityOfOneNote(NoteElement note) {
            var song = oneLineSong(line -> line.append(note));

            try {
                return strikes(MidiSequences.playbackOf(song, PLAIN_PLAYBACK)).getFirst().velocity();
            } catch (InvalidMidiDataException invalid) {
                throw new AssertionError(invalid);
            }
        }
    }
}
