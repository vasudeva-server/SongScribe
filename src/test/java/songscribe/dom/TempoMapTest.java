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
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.dom.TempoSongs.NO_MARK;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.lines;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.marks;
import static songscribe.dom.TempoSongs.songOf;
import static songscribe.dom.TempoSongs.songOfElements;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * {@link TempoMap}'s contract: what each element's mark makes of the beat and the speed in force,
 * whether it changes the beat, whether it changes the speed, and where the speed first leaves the
 * range.
 *
 * <p>Every song starts at {@link Tempo#DEFAULT}. The marks are {@link TempoSongs}'.
 */
class TempoMapTest extends UnitTest {

    private static final Tempo SONG_TEMPO = Tempo.DEFAULT;
    private static final QuarterNotesPerMinute SONG_SPEED = SONG_TEMPO.quarterNotesPerMinute();
    private static final int SONG_BPM = SONG_TEMPO.beatsPerMinute().value();
    private static final int SLOWER_STEP_BPM = 20;
    private static final int HALF_SPEED_BPM = SONG_BPM / 2;
    private static final int SOME_SLOWER_BPM = SONG_BPM - SLOWER_STEP_BPM;
    private static final int DOUBLE_SPEED_BPM = SONG_BPM * 2;
    private static final int THREE_AGAINST_TWO_BPM = new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)
        .applyTo(SONG_SPEED).wholeBeatsPerMinute(BeatUnit.CROTCHET).value();
    private static final int SLOWER_REPEAT_BPM = SONG_BPM - SLOWER_STEP_BPM / 2;
    private static final String OTHER_DESCRIPTION = "Allegro";

    /**
     * What is in force at one element.
     *
     * @param beat         the beat the element counts in
     * @param speed        the speed the element plays at
     * @param beatChanges  whether the element's beat differs from the beat before it
     * @param speedChanges whether the element's speed differs from the speed before it
     */
    private record InForce(BeatUnit beat, QuarterNotesPerMinute speed, boolean beatChanges, boolean speedChanges) {}

    /**
     * @param description the case, as the test's display name
     * @param lines       the marks of each element of each line, in song order
     * @param expected    what is in force at every element, in song order
     */
    private record InForceCase(String description, List<List<@Nullable Attachment>> lines, List<InForce> expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("inForceCases")
    void testEachMarkSetsWhatIsInForceAtItsElementAndAfterIt(InForceCase testCase) {
        var tempoMap = TempoMap.of(songOf(SONG_TEMPO, testCase.lines()));
        var actual = new ArrayList<InForce>();

        for (var i = 0; i < testCase.lines().size(); i++) {
            for (var j = 0; j < testCase.lines().get(i).size(); j++) {
                var location = new ElementLocation(i, j);

                actual.add(new InForce(
                    tempoMap.beatAt(location),
                    tempoMap.quarterNotesPerMinuteAt(location),
                    tempoMap.beatChangesAt(location),
                    tempoMap.speedChangesAt(location)));
            }
        }

        assertThat(actual).isEqualTo(testCase.expected());
    }

    static Stream<InForceCase> inForceCases() {
        var songSpeed = SONG_SPEED;
        var songBeat = SONG_TEMPO.beat();
        var slower = tempo(BeatUnit.QUAVER, SOME_SLOWER_BPM);
        var halved = tempo(songBeat, HALF_SPEED_BPM);
        var newBeatSameSpeed = tempo(BeatUnit.QUAVER, DOUBLE_SPEED_BPM);
        var threeAgainstTwo = new BeatChange(BeatUnit.CROTCHET_DOTTED, songBeat);
        var toMinim = new BeatChange(songBeat, BeatUnit.MINIM);
        var restating = new BeatChange(songBeat, songBeat);
        var unmarked = new InForce(songBeat, songSpeed, false, false);

        return Stream.of(
            new InForceCase("no mark: the song's tempo holds throughout, across a line break",
                lines(marks(NO_MARK, NO_MARK), marks(NO_MARK)),
                List.of(unmarked, unmarked, unmarked)),

            new InForceCase("a tempo change takes effect at its element and holds across a line break",
                lines(marks(NO_MARK, new TempoChangeAttachment(slower)), marks(NO_MARK)),
                List.of(
                    unmarked,
                    new InForce(slower.beat(), slower.quarterNotesPerMinute(), true, true),
                    new InForce(slower.beat(), slower.quarterNotesPerMinute(), false, false))),

            new InForceCase("a tempo change that restates the beat changes the speed and not the beat",
                lines(marks(new TempoChangeAttachment(halved))),
                List.of(new InForce(songBeat, halved.quarterNotesPerMinute(), false, true))),

            new InForceCase("a tempo change to a new beat at the same speed changes the beat and not the speed",
                lines(marks(new TempoChangeAttachment(newBeatSameSpeed))),
                List.of(new InForce(newBeatSameSpeed.beat(), songSpeed, true, false))),

            new InForceCase("a beat change that keeps the beat scales the speed and not the beat",
                lines(marks(NO_MARK, new BeatChangeAttachment(threeAgainstTwo))),
                List.of(unmarked, new InForce(songBeat, threeAgainstTwo.applyTo(songSpeed), false, true))),

            new InForceCase("a beat change to a new beat scales the speed and the beat",
                lines(marks(new BeatChangeAttachment(toMinim))),
                List.of(new InForce(BeatUnit.MINIM, toMinim.applyTo(songSpeed), true, true))),

            new InForceCase("a beat change that restates the beat and the speed changes nothing",
                lines(marks(new BeatChangeAttachment(restating))),
                List.of(unmarked)),

            new InForceCase("a beat change scales the speed that a tempo change set",
                lines(marks(new TempoChangeAttachment(slower), new BeatChangeAttachment(toMinim))),
                List.of(
                    new InForce(slower.beat(), slower.quarterNotesPerMinute(), true, true),
                    new InForce(BeatUnit.MINIM, toMinim.applyTo(slower.quarterNotesPerMinute()), true, true)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(BeatUnit.class)
    void testABeatChangeFromABeatToItselfChangesNothingWhateverTheBeat(BeatUnit beat) {
        var song = songOf(
            tempo(BeatUnit.CROTCHET, SOME_SLOWER_BPM),
            lines(marks(
                beatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET),
                beatChange(beat, beat))));
        var tempoMap = TempoMap.of(song);
        var scaled = new ElementLocation(0, 0);
        var restated = new ElementLocation(0, 1);

        assertThat(tempoMap.speedChangesAt(scaled)).as("the 3:2 change scales the speed").isTrue();
        assertThat(tempoMap.speedChangesAt(restated)).isFalse();
        assertThat(tempoMap.quarterNotesPerMinuteAt(restated)).isEqualTo(tempoMap.quarterNotesPerMinuteAt(scaled));
    }

    /**
     * @param description the case, as the test's display name
     * @param lines       the marks of each element of each line, in song order
     * @param expected    the first element whose own mark takes the speed out of range, or
     *                    {@code null} when none does
     */
    private record OutOfRangeCase(
        String description,
        List<List<@Nullable Attachment>> lines,
        @Nullable ElementLocation expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("outOfRangeCases")
    void testTheFirstElementWhoseMarkLeavesTheRangeIsTheFirstInSongOrder(OutOfRangeCase testCase) {
        var tempoMap = TempoMap.of(songOf(SONG_TEMPO, testCase.lines()));

        assertThat(tempoMap.firstOutOfRange()).isEqualTo(testCase.expected());
    }

    static Stream<OutOfRangeCase> outOfRangeCases() {
        var fourTimesFaster = beatChange(BeatUnit.CROTCHET, BeatUnit.SEMI_BREVE);
        var eightTimesSlower = beatChange(BeatUnit.SEMI_BREVE, BeatUnit.QUAVER);

        return Stream.of(
            new OutOfRangeCase("every speed in range",
                lines(marks(NO_MARK, fourTimesFaster)), null),
            new OutOfRangeCase("a beat change past the fastest speed",
                lines(marks(fourTimesFaster, fourTimesFaster, NO_MARK)), new ElementLocation(0, 1)),
            new OutOfRangeCase("a beat change past the slowest speed",
                lines(marks(eightTimesSlower, eightTimesSlower)), new ElementLocation(0, 1)),
            new OutOfRangeCase("the first of several offenders, across lines",
                lines(marks(NO_MARK, fourTimesFaster), marks(fourTimesFaster, fourTimesFaster)),
                new ElementLocation(1, 0))
        );
    }

    /**
     * @param description the case, as the test's display name
     * @param lines       the elements of each line, in song order, with their marks
     * @param expected    where the redundant marks are, in song order
     */
    private record RedundantCase(
        String description, List<List<StaffElement>> lines, List<ElementLocation> expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("redundantCases")
    void testAMarkIsRedundantWhenItLeavesTheBeatAndTheSpeedAsTheyWereUnlessItRestatesATempoForARepeat(
        RedundantCase testCase
    ) {
        var tempoMap = TempoMap.of(songOfElements(SONG_TEMPO, testCase.lines()));

        assertThat(tempoMap.redundantMarks()).extracting(TempoMap.PlacedMark::location)
            .containsExactlyElementsOf(testCase.expected());
    }

    private static StaffElement noteWith(@Nullable Attachment mark) {
        return marked(crotchet(), mark);
    }

    private static Attachment songTempoRestated() {
        return tempoChange(SONG_TEMPO.beat(), SONG_BPM);
    }

    private static Attachment songTempoWithOtherDescription() {
        return new TempoChangeAttachment(
            new Tempo(SONG_TEMPO.beat(), SONG_TEMPO.beatsPerMinute(), new TempoMarking.Metronome(OTHER_DESCRIPTION)));
    }

    private static Attachment threeAgainstTwo() {
        return beatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET);
    }

    private static Attachment noEffect() {
        return beatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET);
    }

    private static Attachment sameSpeedInAnotherBeat() {
        return tempoChange(BeatUnit.QUAVER, DOUBLE_SPEED_BPM);
    }

    private static Attachment slowerRepeatTempo() {
        return tempoChange(SONG_TEMPO.beat(), SLOWER_REPEAT_BPM);
    }

    static Stream<RedundantCase> redundantCases() {
        var none = List.<ElementLocation>of();

        return Stream.of(
            new RedundantCase("a tempo change that repeats the song's tempo",
                List.of(List.of(noteWith(songTempoRestated()))), List.of(new ElementLocation(0, 0))),

            new RedundantCase("a tempo change that repeats the song's tempo with another description",
                List.of(List.of(noteWith(songTempoWithOtherDescription()))), List.of(new ElementLocation(0, 0))),

            new RedundantCase("a tempo change that repeats the result of a beat change",
                List.of(List.of(noteWith(threeAgainstTwo()), noteWith(tempoChange(BeatUnit.CROTCHET, THREE_AGAINST_TWO_BPM)))),
                List.of(new ElementLocation(0, 1))),

            new RedundantCase("a beat change with no effect",
                List.of(List.of(noteWith(noEffect()))), List.of(new ElementLocation(0, 0))),

            new RedundantCase("a tempo change that returns to the song's tempo after a beat change",
                List.of(List.of(noteWith(threeAgainstTwo()), noteWith(songTempoRestated()))), none),

            new RedundantCase("each of two equal beat changes that change the speed",
                List.of(List.of(noteWith(threeAgainstTwo()), noteWith(threeAgainstTwo()))), none),

            new RedundantCase("a restatement at the start of a repeated section that ends at another tempo",
                List.of(repeatedSection(noteWith(songTempoRestated()), noteWith(slowerRepeatTempo()))), none),

            new RedundantCase("a restatement in a section that crosses a line break",
                List.of(
                    List.of(crotchet(), repeatLeft()),
                    List.of(noteWith(songTempoRestated()), noteWith(slowerRepeatTempo()), repeatRight())),
                none),

            new RedundantCase("a restatement in a section whose tempo changes later, past a barline",
                List.of(List.of(
                    crotchet(), repeatLeft(), noteWith(songTempoRestated()), crotchet(), singleBarline(),
                    noteWith(slowerRepeatTempo()), repeatRight())),
                none),

            new RedundantCase("a restatement in a section whose closing repeat differs only in the beat",
                List.of(repeatedSection(noteWith(songTempoRestated()), noteWith(sameSpeedInAnotherBeat()))), none),

            new RedundantCase("a restatement before a closing repeat that no opening repeat matches",
                List.of(List.of(crotchet(), noteWith(songTempoRestated()), noteWith(slowerRepeatTempo()),
                    repeatRight())),
                List.of(new ElementLocation(0, 1))),

            new RedundantCase("a restatement in a section that ends at its first tempo",
                List.of(repeatedSection(noteWith(songTempoRestated()), crotchet())),
                List.of(new ElementLocation(0, 2))),

            new RedundantCase("a tempo change after the first note of a section",
                List.of(List.of(
                    crotchet(), repeatLeft(), crotchet(), noteWith(songTempoRestated()),
                    noteWith(slowerRepeatTempo()), repeatRight())),
                List.of(new ElementLocation(0, 3))),

            new RedundantCase("a restatement in a section with no closing repeat",
                List.of(List.of(crotchet(), repeatLeft(), noteWith(songTempoRestated()),
                    noteWith(slowerRepeatTempo()))),
                List.of(new ElementLocation(0, 2))),

            new RedundantCase("a restatement in a section that starts at the start of the song",
                List.of(List.of(repeatLeft(), noteWith(songTempoRestated()), noteWith(slowerRepeatTempo()),
                    repeatRight())),
                List.of(new ElementLocation(0, 1))),

            new RedundantCase("a beat change with no effect in a repeated section is not a restatement",
                List.of(repeatedSection(noteWith(noEffect()), noteWith(slowerRepeatTempo()))),
                List.of(new ElementLocation(0, 2)))
        );
    }

    /**
     * A note, a left repeat, {@code first}, {@code last} and a right repeat.
     */
    private static List<StaffElement> repeatedSection(StaffElement first, StaffElement last) {
        return List.of(crotchet(), repeatLeft(), first, last, repeatRight());
    }

    /**
     * @param description the case, as the test's display name
     * @param lines       the marks of each element of each line, in song order
     * @param location    the element that takes the mark
     * @param mark        the mark
     */
    private record WithMarkCase(
        String description, List<List<@Nullable Attachment>> lines, ElementLocation location, MetronomeAttachment mark
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("withMarkCases")
    void testAMapWithAMarkAnswersAsAMapOfASongThatHoldsItAndLeavesTheSongAlone(WithMarkCase testCase) {
        var song = songOf(SONG_TEMPO, testCase.lines());
        var twin = songOf(SONG_TEMPO, testCase.lines());
        var marksBefore = marksOf(song);

        twin.elementAt(testCase.location()).putAttachment(testCase.mark());

        var withMark = TempoMap.withMark(song, testCase.location(), testCase.mark());

        assertThat(answersOf(twin, withMark)).isEqualTo(answersOf(twin, TempoMap.of(twin)));
        assertThat(marksOf(song)).isEqualTo(marksBefore);
    }

    static Stream<WithMarkCase> withMarkCases() {
        var first = new ElementLocation(0, 0);
        var slower = new TempoChangeAttachment(tempo(BeatUnit.CROTCHET, SOME_SLOWER_BPM));
        var toMinim = new BeatChangeAttachment(new BeatChange(BeatUnit.CROTCHET, BeatUnit.MINIM));
        var restated = new TempoChangeAttachment(SONG_TEMPO);

        return Stream.of(
            new WithMarkCase("a tempo change on an unmarked element",
                lines(marks(NO_MARK, NO_MARK), marks(NO_MARK)), new ElementLocation(0, 1), slower),
            new WithMarkCase("a beat change that replaces a tempo change",
                lines(marks(tempoChange(BeatUnit.QUAVER, DOUBLE_SPEED_BPM), NO_MARK)), first, toMinim),
            new WithMarkCase("a mark that is itself redundant",
                lines(marks(NO_MARK, NO_MARK)), first, restated),
            new WithMarkCase("a mark that makes a later mark redundant",
                lines(marks(NO_MARK), marks(tempoChange(BeatUnit.CROTCHET, SOME_SLOWER_BPM))), first, slower),
            new WithMarkCase("a beat change before another beat change",
                lines(marks(NO_MARK, beatChange(BeatUnit.CROTCHET, BeatUnit.SEMI_BREVE))), first, toMinim)
        );
    }

    private static List<@Nullable Attachment> marksOf(Song song) {
        var found = new ArrayList<@Nullable Attachment>();

        for (var line : song.getLines()) {
            for (var element : line.getElements()) {
                found.add(element.findAttachment(AttachmentKind.METRONOME));
            }
        }

        return found;
    }

    /** Every answer {@code tempoMap} gives for {@code song}, in a form that compares by value. */
    private static List<@Nullable Object> answersOf(Song song, TempoMap tempoMap) {
        var answers = new ArrayList<@Nullable Object>();
        var lines = song.getLines();

        for (var i = 0; i < lines.size(); i++) {
            for (var j = 0; j < lines.get(i).getElements().size(); j++) {
                var location = new ElementLocation(i, j);

                answers.add(List.of(
                    tempoMap.beatAt(location),
                    tempoMap.quarterNotesPerMinuteAt(location),
                    tempoMap.beatChangesAt(location),
                    tempoMap.speedChangesAt(location)));
            }
        }

        answers.add(tempoMap.redundantMarks());
        answers.add(tempoMap.firstOutOfRange());

        return answers;
    }
}
