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
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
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
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * That every attachment controller answers {@link DialogController#dataWasModified} by <em>value</em>.
 *
 * <p>"Every" is kept true by {@link #testCasesCoverEveryAttachmentController}, which pins the case
 * table below to {@link AttachmentDialogController}'s permitted subclasses. A fourth controller
 * fails that test rather than quietly going untested.
 *
 * <p>Each case hands the controller a <b>freshly built</b> value rather than the element's own
 * instance, so a controller comparing by identity fails here instead of passing on a shared
 * reference. That is the whole point: identity is what {@code equals} silently degrades to
 * for a type declaring no {@code equals}, and it degrades without failing.
 *
 * <p>What rides on the answer is whether the commit happens at all. A wrong {@code true} performs
 * a commit that writes nothing — an undo step and a dirtied document, and for the two
 * beat-defining kinds a {@code STRICT} tuplet re-validation that can drop a tuplet a lenient file
 * load accepted.
 */
class AttachmentDialogControllerTest extends UnitTest {

    private static final String ANNOTATION_TEXT = "dolce";
    private static final String OTHER_ANNOTATION_TEXT = "cresc.";
    private static final int SONG_BPM = Tempo.DEFAULT.beatsPerMinute().value();
    private static final int BPM_STEP = 20;
    private static final int SLOWER_BPM = SONG_BPM - BPM_STEP;
    private static final int OTHER_BPM = SONG_BPM + BPM_STEP;

    private static final BeatChange THREE_AGAINST_TWO = new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET);

    /** The speed that a dotted crotchet beat change from the song's tempo comes to. */
    private static final int THREE_AGAINST_TWO_BPM = THREE_AGAINST_TWO.applyTo(Tempo.DEFAULT.quarterNotesPerMinute())
        .wholeBeatsPerMinute(BeatUnit.CROTCHET).value();

    /** A beat change that quadruples the speed, so that it leaves the range from the fastest speed. */
    private static final BeatChange PAST_THE_FASTEST = new BeatChange(BeatUnit.CROTCHET, BeatUnit.SEMI_BREVE);

    private static Annotation annotation(String text) {
        return Annotation.of(text);
    }

    private static BeatChange beatChangeFrom(BeatUnit duration) {
        return new BeatChange(duration, BeatUnit.CROTCHET);
    }

    /**
     * One attachment kind's answer to the shared rule.
     *
     * @param description           the kind, naming the parameterized case
     * @param controllerType        the controller this case covers, which pins the table to the
     *                              sealed hierarchy
     * @param attachExisting        puts the value the element already carries onto it
     * @param askWithEqualValue     asks the kind's controller about a value equal to that one
     * @param askWithDifferentValue asks it about a value that differs
     */
    private record ModificationCase(
        String description,
        Class<? extends AttachmentDialogController<?>> controllerType,
        Consumer<StaffElement> attachExisting,
        Predicate<AttachmentTarget> askWithEqualValue,
        Predicate<AttachmentTarget> askWithDifferentValue
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ModificationCase> modificationCases() {
        return Stream.of(
            new ModificationCase(
                "annotation",
                AnnotationController.class,
                element -> element.putAttachment(
                    new AnnotationAttachment(annotation(ANNOTATION_TEXT))),
                target -> new AnnotationController(target)
                    .dataWasModified(annotation(ANNOTATION_TEXT)),
                target -> new AnnotationController(target)
                    .dataWasModified(annotation(OTHER_ANNOTATION_TEXT))
            ),
            new ModificationCase(
                "beat change",
                BeatChangeController.class,
                element -> element.putAttachment(
                    new BeatChangeAttachment(beatChangeFrom(BeatUnit.CROTCHET_DOTTED))),
                target -> new BeatChangeController(target)
                    .dataWasModified(beatChangeFrom(BeatUnit.CROTCHET_DOTTED)),
                target -> new BeatChangeController(target)
                    .dataWasModified(beatChangeFrom(BeatUnit.QUAVER))
            ),
            new ModificationCase(
                "tempo change",
                TempoChangeController.class,
                element -> element.putAttachment(
                    tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)),
                target -> new TempoChangeController(target)
                    .dataWasModified(tempo(BeatUnit.CROTCHET, SLOWER_BPM)),
                target -> new TempoChangeController(target)
                    .dataWasModified(tempo(BeatUnit.CROTCHET, OTHER_BPM))
            )
        );
    }

    /**
     * A one-note line whose note carries what {@code attachExisting} puts on it.
     *
     * @param attachExisting the attachment to place
     * @return a target naming that note, as an opened dialog would be bound to it
     */
    private static AttachmentTarget targetCarrying(Consumer<StaffElement> attachExisting) {
        var line = lineOf(crotchet());
        var element = line.getElement(0);

        attachExisting.accept(element);

        return new AttachmentTarget(line, element);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modificationCases")
    void testAValueEqualToTheOneOnTheElementIsNotAModification(ModificationCase testCase) {
        var target = targetCarrying(testCase.attachExisting());

        assertThat(testCase.askWithEqualValue().test(target)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modificationCases")
    void testAValueDifferingFromTheOneOnTheElementIsAModification(ModificationCase testCase) {
        var target = targetCarrying(testCase.attachExisting());

        assertThat(testCase.askWithDifferentValue().test(target)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modificationCases")
    void testAnElementCarryingNothingYetIsModifiedByAnyValue(ModificationCase testCase) {
        var target = targetCarrying(element -> {});

        assertThat(testCase.askWithEqualValue().test(target)).isTrue();
    }

    @Test
    void testCasesCoverEveryAttachmentController() {
        assertThat(modificationCases().<Class<?>>map(ModificationCase::controllerType))
            .containsExactlyInAnyOrderElementsOf(leavesOf(AttachmentDialogController.class).toList());
    }

    private static Stream<Class<?>> leavesOf(Class<?> type) {
        var permitted = type.getPermittedSubclasses();

        if (permitted == null) {
            return Stream.of(type);
        }

        return Stream.of(permitted).flatMap(AttachmentDialogControllerTest::leavesOf);
    }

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
        Function<AttachmentTarget, ValidationResult> ask,
        @Nullable Refusal refusal
    ) {}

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
    void testAMetronomeControllerRefusesARedundantMarkAndOneThatMakesAnotherRedundantAndAcceptsAnyOther(
        MarkValidationCase testCase
    ) {
        var result = testCase.ask().apply(testCase.target().get());

        var refusal = testCase.refusal();

        if (refusal == null) {
            assertThat(result.isValid()).isTrue();
        } else {
            assertThat(result.failures()).singleElement().satisfies(failure -> {
                assertThat(failure.titleKey()).isEqualTo(refusal.titleKey());
                assertThat(failure.message().key()).isEqualTo(refusal.messageKey());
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
                AttachmentDialogControllerTest::loneNote,
                target -> new TempoChangeController(target).validate(songTempo),
                redundant(Strings.ERROR_TEMPO_CHANGE_REDUNDANT)),
            new MarkValidationCase("a beat change that restates the beat and the speed",
                AttachmentDialogControllerTest::loneNote,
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
                AttachmentDialogControllerTest::loneNote,
                target -> new TempoChangeController(target).validate(tempo(BeatUnit.CROTCHET, SLOWER_BPM)),
                null),
            new MarkValidationCase("a beat change that changes the speed",
                AttachmentDialogControllerTest::loneNote,
                target -> new BeatChangeController(target).validate(THREE_AGAINST_TWO),
                null)
        );
    }
}
