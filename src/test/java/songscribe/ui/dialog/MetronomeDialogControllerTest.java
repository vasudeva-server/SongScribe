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
package songscribe.ui.dialog;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.StaffElement;
import songscribe.dom.Tempo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.TempoSongs.SLOWER_BPM;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

/** A tempo change or a beat change is refused for the first reason that applies. */
class MetronomeDialogControllerTest extends UnitTest {

    private static final BeatChange THREE_AGAINST_TWO = new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET);

    /** The speed that a dotted crotchet beat change from the song's tempo comes to. */
    private static final int THREE_AGAINST_TWO_BPM = THREE_AGAINST_TWO.applyTo(Tempo.DEFAULT.quarterNotesPerMinute())
        .wholeBeatsPerMinute(BeatUnit.CROTCHET).value();

    /** A beat change that quadruples the speed, so that it leaves the range from the fastest speed. */
    private static final BeatChange PAST_THE_FASTEST = new BeatChange(BeatUnit.CROTCHET, BeatUnit.SEMI_BREVE);

    /**
     * One metronome controller's answer about a mark proposed for a note that has none.
     *
     * @param description the case, as the test's display name
     * @param target      the note that takes the proposed mark, in a song at {@link Tempo#DEFAULT}
     * @param ask         validates the proposed mark in the controller of its kind
     * @param refusal     the title and the message that refuse it, or {@code null} when the
     *                    controller accepts it
     */
    private record MarkValidationCase(
        String description,
        Supplier<AttachmentTarget> target,
        Function<AttachmentTarget, @Nullable ValidationFailure> ask,
        @Nullable Refusal refusal
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * @param titleKey   the {@link Strings} key of the title of the refusal
     * @param messageKey the {@link Strings} key of its message
     */
    private record Refusal(String titleKey, String messageKey) {}

    private static final Refusal OUT_OF_RANGE =
        new Refusal(Strings.ALERT_TITLE_SPEED_OUT_OF_RANGE, Strings.ERROR_BEAT_CHANGE_OUT_OF_RANGE);

    private static Refusal redundant(String messageKey) {
        return new Refusal(Strings.ALERT_TITLE_REDUNDANT_MARK, messageKey);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markValidationCases")
    void testAMarkIsRefusedForTheFirstReasonThatAppliesAndAcceptedWhenNoneDoes(MarkValidationCase testCase) {
        var failure = testCase.ask().apply(testCase.target().get());

        var refusal = testCase.refusal();

        if (refusal == null) {
            assertThat(failure).isNull();
        } else {
            assertThat(failure).isNotNull().satisfies(given -> {
                assertThat(given.titleKey()).isEqualTo(refusal.titleKey());
                assertThat(given.message().key()).isEqualTo(refusal.messageKey());
            });
        }
    }

    /** The only note of a song. */
    private static AttachmentTarget loneNote() {
        return targetIn(List.of(crotchet()), 0);
    }

    /** The first of two notes, the second of which carries {@code laterMark}. */
    private static AttachmentTarget noteBefore(MetronomeAttachment laterMark) {
        return targetIn(List.of(crotchet(), noteWith(laterMark)), 0);
    }

    /**
     * The first note of a repeated section that does not start the song, and whose last note
     * carries {@code lastMark}.
     */
    private static AttachmentTarget firstNoteOfASectionEndingWith(MetronomeAttachment lastMark) {
        var sectionStart = crotchet();
        var elements = List.of(crotchet(), repeatLeft(), sectionStart, noteWith(lastMark), repeatRight());

        return targetIn(elements, elements.indexOf(sectionStart));
    }

    private static StaffElement noteWith(MetronomeAttachment mark) {
        return marked(crotchet(), mark);
    }

    /**
     * The third note of a song whose second note states the fastest speed, followed by
     * {@code after}.
     */
    private static AttachmentTarget targetAtTheFastestSpeed(List<StaffElement> after) {
        var elements = new ArrayList<StaffElement>();
        elements.add(crotchet());
        elements.add(noteWith(tempoChange(BeatUnit.SEMI_BREVE, BeatsPerMinute.MAX)));
        elements.add(crotchet());
        elements.addAll(after);

        return targetIn(elements, 2);
    }

    private static AttachmentTarget targetIn(List<StaffElement> elements, int index) {
        var line = songOfLines(elements).getLine(0);

        return new AttachmentTarget(line, line.getElement(index));
    }

    static Stream<MarkValidationCase> markValidationCases() {
        var songTempo = Tempo.DEFAULT;

        return Stream.of(
            new MarkValidationCase("a tempo change that restates the song's tempo",
                MetronomeDialogControllerTest::loneNote,
                target -> new TempoChangeController(target).validate(songTempo),
                redundant(Strings.ERROR_TEMPO_CHANGE_REDUNDANT)),
            new MarkValidationCase("a beat change that restates the beat and the speed",
                MetronomeDialogControllerTest::loneNote,
                target -> new BeatChangeController(target).validate(new BeatChange(songTempo.beat(), songTempo.beat())),
                redundant(Strings.ERROR_BEAT_CHANGE_REDUNDANT)),
            new MarkValidationCase("a tempo change that makes the next tempo change redundant",
                () -> noteBefore(tempoChange(BeatUnit.CROTCHET, THREE_AGAINST_TWO_BPM)),
                target -> new TempoChangeController(target).validate(tempo(BeatUnit.CROTCHET, THREE_AGAINST_TWO_BPM)),
                redundant(Strings.ERROR_MARK_MAKES_ANOTHER_REDUNDANT)),
            new MarkValidationCase("a beat change that makes the next tempo change redundant",
                () -> noteBefore(tempoChange(BeatUnit.CROTCHET, THREE_AGAINST_TWO_BPM)),
                target -> new BeatChangeController(target).validate(THREE_AGAINST_TWO),
                redundant(Strings.ERROR_MARK_MAKES_ANOTHER_REDUNDANT)),
            new MarkValidationCase("a beat change that takes the speed out of range",
                () -> targetAtTheFastestSpeed(List.of()),
                target -> new BeatChangeController(target).validate(PAST_THE_FASTEST),
                OUT_OF_RANGE),
            new MarkValidationCase("a beat change that is out of range and leaves another mark redundant",
                () -> targetAtTheFastestSpeed(List.of(noteWith(beatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET)))),
                target -> new BeatChangeController(target).validate(PAST_THE_FASTEST),
                OUT_OF_RANGE),
            new MarkValidationCase("a tempo change that is redundant and leaves another mark redundant",
                () -> targetIn(List.of(crotchet(), crotchet(), noteWith(beatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET))), 1),
                target -> new TempoChangeController(target).validate(songTempo),
                redundant(Strings.ERROR_TEMPO_CHANGE_REDUNDANT)),
            new MarkValidationCase("a tempo change that restates the tempo at the start of a section that ends slower",
                () -> firstNoteOfASectionEndingWith(tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)),
                target -> new TempoChangeController(target).validate(songTempo),
                null),
            new MarkValidationCase("a tempo change that changes the speed",
                MetronomeDialogControllerTest::loneNote,
                target -> new TempoChangeController(target).validate(tempo(BeatUnit.CROTCHET, SLOWER_BPM)),
                null),
            new MarkValidationCase("a beat change that changes the speed",
                MetronomeDialogControllerTest::loneNote,
                target -> new BeatChangeController(target).validate(THREE_AGAINST_TWO),
                null)
        );
    }
}
