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
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.SongFactory.LineBuilder;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.layout.OpeningNoteOffsetLimits;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.ElementInsertion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.addLines;
import static songscribe.dom.SongFactory.loadCompactSong;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.SongFactory.loadSongOfLines;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.ratioOf;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.crotchetWithGlissando;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.dom.TempoSongs.SLOWER_BPM;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * {@link SongLoad#run}: the report it returns, songs whose load depends on the order of two stages,
 * the refusal of a song that holds a stranded key change, and the song it hands back.
 */
class SongLoadTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    /** The line the report test's changes are made on, behind a line of its own. */
    private static final int REPORTED_LINE_INDEX = 1;


    /** The three notes of the tuplet the file did not give a ratio. */
    private static final ElementRange DERIVED_TUPLET = new ElementRange(0, 2);

    /** The three notes of the tuplet whose stated ratio the validator rejects. */
    private static final ElementRange DROPPED_TUPLET = new ElementRange(3, 5);

    /** Two notes with no split inside them, which is no ending. */
    private static final ElementRange DROPPED_ENDING = new ElementRange(6, 7);

    private static final int BARLINE_INDEX = 8;
    private static final int BREATH_MARK_INDEX = 9;

    /** A note and the rest after it: a hairpin cannot end on a rest. */
    private static final ElementRange DROPPED_HAIRPIN = new ElementRange(BREATH_MARK_INDEX + 1, BREATH_MARK_INDEX + 2);

    private static final TupletGrade REPAIRED_TUPLET_GRADE = TupletGrade.TRIPLET;

    private static final int PITCH = 3;

    /** The speed of the song's own tempo, which a redundant tempo change restates. */
    private static final int SONG_BPM = Tempo.DEFAULT.beatsPerMinute().value();

    /** How many times a crotchet beat's speed the beat change "semibreve = quaver" divides by. */
    private static final int EIGHTHS_TO_THE_SEMIBREVE = BeatUnit.SEMI_BREVE.ticks() / BeatUnit.QUAVER.ticks();

    /** The slowest song tempo, which only the fast section that a mark states keeps the eighth speed in range. */
    private static final int SLOW_SONG_BPM = BeatsPerMinute.MIN;

    private static final int FAST_SECTION_BPM = SLOW_SONG_BPM * EIGHTHS_TO_THE_SEMIBREVE;

    private static final int LEADING_ELEMENT_INDEX = 0;

    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    /** A key a line establishes for itself, and that a key change on it then restates. */
    private static final Key OWN_KEY = Key.TWO_SHARPS;

    /** A key a mid-line key change really changes to, and that a later key change then restates. */
    private static final Key CHANGED_KEY = Key.THREE_FLATS;

    private static final String TIED_QUAVERS = "Q Q";

    private static final ElementRange TIED_PAIR = new ElementRange(0, 1);

    private static final List<ElementType> TWO_NOTES_AND_TERMINAL =
        List.of(ElementType.CROTCHET, ElementType.CROTCHET, ElementType.FINAL_DOUBLE_BARLINE);

    /** Loads a case's song. */
    @FunctionalInterface
    interface SongSource {
        SongLoad.LoadedSong load() throws RefusedSongException;
    }

    /** Asserts what a case's load must have done. */
    @FunctionalInterface
    interface Verification {
        void verify(SongLoad.LoadedSong loaded);
    }

    @Test
    void testTheReportHoldsTheBuildsEntriesAndThenTheStagesEntriesEachInTheOrderRecorded()
        throws RefusedSongException {
        var loaded = loadSongThatSeveralStagesRepair();

        assertThat(loaded.report().changes()).containsExactly(
            new ReportedChange(
                ChangeHeading.ACCIDENTALS_CONVERTED,
                ChangeReason.General.ACCIDENTALS_CONVERTED,
                null),
            new ReportedChange(
                ChangeHeading.TUPLETS_UPDATED,
                new ChangeReason.RatioDerived(REPAIRED_TUPLET_GRADE, ratioOf(TRIPLET_NORMAL_NOTES, NoteValue.QUARTER)),
                ReportedChanges.onLine(REPORTED_LINE_INDEX)),
            new ReportedChange(
                ChangeHeading.TUPLETS_REMOVED,
                TupletValidator.Reason.NUMBER_EQUALS_NORMAL_NOTES,
                ReportedChanges.onLine(REPORTED_LINE_INDEX)),
            new ReportedChange(
                ChangeHeading.ENDINGS_REMOVED,
                ChangeReason.General.ENDING_NOT_VALID,
                ReportedChanges.onLine(REPORTED_LINE_INDEX)),
            new ReportedChange(
                ChangeHeading.HAIRPINS_REMOVED,
                ChangeReason.HairpinEndpoint.UNUSABLE,
                ReportedChanges.onLine(REPORTED_LINE_INDEX)),
            new ReportedChange(
                ChangeHeading.BREATH_MARKS_REMOVED,
                ChangeReason.General.BREATH_MARK_HOST,
                ReportedChanges.onLine(REPORTED_LINE_INDEX)));
    }

    @Test
    void testACleanLoadGivesAnEmptyReport() throws RefusedSongException {
        var loaded = loadSong(line -> {
            line.append(crotchet());
            line.append(singleBarline());
            line.append(crotchet());
        });

        assertThat(loaded.report().isEmpty()).isTrue();
    }

    /**
     * A song that two load stages settle as asserted only in the order that the phases of
     * {@link SongLoad} give them.
     *
     * @param description  the case, as the test's display name
     * @param verification asserts the settled song and its report
     */
    private record OrderCase(String description, SongSource source, Verification verification) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("orderCases")
    void testASongWhoseLoadDependsOnTheOrderOfTwoStagesIsSettledAsTheirOrderPromises(OrderCase testCase)
        throws RefusedSongException {
        testCase.verification().verify(testCase.source().load());
    }

    static Stream<OrderCase> orderCases() {
        return Stream.of(
            new OrderCase("an attachment is taken and reported before the element that holds it is removed",
                () -> loadSongOfLines(List.of(List.of(
                    crotchet(), marked(finalDoubleBarline(), new FermataAttachment()), crotchet()))),
                loaded -> assertThat(loaded.report().changes()).containsExactly(
                    new ReportedChange(
                        ChangeHeading.FERMATAS_REMOVED,
                        MarkDamage.WRONG_ELEMENT,
                        ReportedChanges.onLine(FIRST_LINE)),
                    new ReportedChange(
                        ChangeHeading.FINAL_BARLINES_REMOVED,
                        ChangeReason.General.FINAL_BARLINE_NOT_LAST,
                        ReportedChanges.onLine(FIRST_LINE)))),

            new OrderCase("a glissando that leads to a final barline is judged before the barline is removed",
                () -> loadSongOfLines(List.of(List.of(crotchetWithGlissando(), finalDoubleBarline(), crotchet()))),
                loaded -> {
                    assertThat(EditRelay.open(loaded).getLine(FIRST_LINE).noteAt(0).getSlide()).isNull();
                    assertThat(loaded.report().changes()).extracting(ReportedChange::heading)
                        .containsExactly(ChangeHeading.GLISSANDOS_REMOVED, ChangeHeading.FINAL_BARLINES_REMOVED);
                }),

            new OrderCase("a grace note inside a word holds its carrier when the glissando in front of it is removed",
                () -> loadSongOfLines(List.of(List.of(
                    syllable("a", SyllableEnd.CONTINUES),
                    pairedGrace(null),
                    graceQuaver(),
                    syllable("b", SyllableEnd.WORD_END)))),
                loaded -> assertThat(notation(EditRelay.open(loaded).getLine(FIRST_LINE)))
                    .containsExactly("a-", "-", "-", "b", "")),

            new OrderCase("a tempo change that a removed leading barline leaves on the first element is removed",
                () -> loadSongOfLines(List.of(List.of(
                    singleBarline(), marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)), crotchet()))),
                loaded -> {
                    assertThat(EditRelay.open(loaded).getLine(FIRST_LINE).getElement(LEADING_ELEMENT_INDEX)
                        .findAttachment(AttachmentKind.METRONOME)).isNull();
                    assertThat(loaded.report().changes()).containsExactly(
                        new ReportedChange(
                            ChangeHeading.LEADING_BARS_REMOVED,
                            ChangeReason.General.LEADING_BAR,
                            ReportedChanges.onLine(FIRST_LINE)),
                        new ReportedChange(
                            ChangeHeading.TEMPO_CHANGES_REMOVED,
                            ChangeReason.General.MARK_FIRST_ELEMENT,
                            ReportedChanges.onLine(FIRST_LINE)));
                }),

            new OrderCase("a beam over a tied pair is refused and reported while the tie stays",
                () -> loadCompactSong(
                    song -> {
                        var line = song.getLine(FIRST_LINE);

                        return marksOf(
                            List.of(new PendingBeam(MarkEnds.in(line, TIED_PAIR))),
                            List.of(new PendingTie(ElementInLine.at(line, TIED_PAIR.begin()))));
                    },
                    DOCUMENT_KEY, TIED_QUAVERS),
                loaded -> {
                    var line = EditRelay.open(loaded).getLine(FIRST_LINE);

                    assertThat(line.noteAt(0).isTiedToNext()).isTrue();
                    assertThat(line.spanRegistry().findSpans(Beam.class)).isEmpty();
                    assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
                        ChangeHeading.BEAMS_REMOVED,
                        ChangeReason.General.BEAM_TIED_NOTES,
                        ReportedChanges.onLine(FIRST_LINE)));
                }),

            new OrderCase("a song that starts with a breath mark and a barline loses both",
                () -> loadCompactSong(DOCUMENT_KEY, "B | " + PITCH + " " + PITCH),
                loaded -> {
                    assertThat(SongReading.typesOf(EditRelay.open(loaded).getLine(FIRST_LINE)))
                        .containsExactlyElementsOf(TWO_NOTES_AND_TERMINAL);
                    assertThat(loaded.report().changes()).extracting(ReportedChange::heading)
                        .containsExactly(ChangeHeading.BREATH_MARKS_REMOVED, ChangeHeading.LEADING_BARS_REMOVED);
                }),

            new OrderCase("a stage that takes the mark that made a later mark necessary leaves the later mark redundant",
                () -> loadSongOfLines(List.of(List.of(
                    crotchet(),
                    marked(breathMark(), tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)),
                    crotchet(),
                    marked(crotchet(), tempoChange(Tempo.DEFAULT.beat(), SONG_BPM))))),
                loaded -> {
                    var line = EditRelay.open(loaded).getLine(FIRST_LINE);

                    assertThat(line.getElement(1).findAttachment(AttachmentKind.METRONOME)).isNull();
                    assertThat(line.getElement(3).findAttachment(AttachmentKind.METRONOME)).isNull();
                    assertThat(loaded.report().changes()).containsExactly(
                        new ReportedChange(
                            ChangeHeading.TEMPO_CHANGES_REMOVED,
                            MarkDamage.WRONG_ELEMENT,
                            ReportedChanges.onLine(FIRST_LINE)),
                        new ReportedChange(
                            ChangeHeading.TEMPO_CHANGES_REMOVED,
                            ChangeReason.General.TEMPO_CHANGE_REDUNDANT,
                            ReportedChanges.onLine(FIRST_LINE)));
                }),

            new OrderCase("the final accidental stamp sees a removed final double barline",
                () -> loadCompactSong(DOCUMENT_KEY, PITCH + "f F " + PITCH),
                loaded -> {
                    var adopting = EditRelay.open(loaded).getLine(FIRST_LINE).noteAt(1).chainedAccidental();

                    assertThat(adopting.sounding()).isEqualTo(Accidental.FLAT);
                    assertThat(adopting.type())
                        .as("nothing stands between the two notes once the barline is gone")
                        .isEqualTo(ChainedAccidental.ChainType.IMPLICIT);
                }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strandedCases")
    void testALoadRefusesASongWithAKeyChangeRestatingTheKeyInEffectAndNamesItsLine(StrandedCase testCase) {
        assertThatThrownBy(() -> loadSong(testCase.lines()))
            .isInstanceOfSatisfying(StrandedKeyChangeException.class, thrown ->
                assertThat(thrown.lineNumber()).isEqualTo(testCase.lineNumber()));
    }

    /**
     * A song that holds a stranded key change.
     *
     * @param description the case, as the test's display name
     * @param lines       builds the song's lines
     * @param lineNumber  the 1-based number of the line that holds the first stranded key change
     */
    private record StrandedCase(String description, LineBuilder[] lines, int lineNumber) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<StrandedCase> strandedCases() {
        return Stream.of(
            new StrandedCase("a key change restating its own line's key",
                new LineBuilder[] {
                    line -> {
                        line.line().setKey(DOCUMENT_KEY);
                        line.append(crotchet());
                    },
                    line -> {
                        line.line().setKey(OWN_KEY);
                        notesAroundKeyChange(line, OWN_KEY);
                    }},
                2),
            new StrandedCase("a key change restating the key the line before it left off in",
                new LineBuilder[] {
                    line -> {
                        line.line().setKey(DOCUMENT_KEY);
                        line.append(crotchet());
                    },
                    line -> notesAroundKeyChange(line, CHANGED_KEY),
                    line -> notesAroundKeyChange(line, CHANGED_KEY)},
                3));
    }

    @Test
    void testAKeyChangeThatChangesTheKeyInEffectSurvivesTheLoad() throws RefusedSongException {
        var loaded = loadSong(
            line -> {
                line.line().setKey(DOCUMENT_KEY);
                line.append(crotchet());
            },
            line -> notesAroundKeyChange(line, CHANGED_KEY));

        assertThat(EditRelay.open(loaded).getLine(SECOND_LINE).getElements())
            .filteredOn(KeyChangeElement.class::isInstance)
            .singleElement()
            .isInstanceOfSatisfying(KeyChangeElement.class, keyChange ->
                assertThat(keyChange.getKey()).isEqualTo(CHANGED_KEY));
    }

    @Test
    void testTheFirstEditAfterALoadThatRepairsReachesTheListenerAloneWithoutTheRepairsOfTheLoad()
        throws RefusedSongException {
        var loaded = loadSongThatSeveralStagesRepair();
        var song = EditRelay.open(loaded);
        var line = song.getLine(FIRST_LINE);
        var inserted = crotchet();

        // An entry in front of the opening note of the song would move the line start of the lyrics too.
        var behindOpening = 1;

        assertThat(loaded.report().changes()).as("the load repaired the song").isNotEmpty();

        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> line.insertRun(behindOpening, List.of(inserted)));

            assertThat(recorder.edits()).singleElement().satisfies(edit ->
                assertThat(edit.batch().mutations()).satisfiesExactly(
                    insertion -> assertThat(insertion).isEqualTo(new ElementInsertion(line, behindOpening, inserted)),
                    decision -> assertThat(decision)
                        .as("a fresh note has no accidental state of its own until the chain walk decides it")
                        .isInstanceOfSatisfying(AccidentalRestamp.class, restamp ->
                            assertThat(restamp.note()).isSameAs(inserted))));
        });
    }

    /**
     * A slow song whose beat change stays in range only while a fast tempo change stands before it.
     *
     * @param description the case, as the test's display name
     * @param elements    the elements of the song's one line
     */
    private record RefusedLoadCase(String description, List<StaffElement> elements) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedLoadCases")
    void testALoadWhoseRepairTakesTheMarkThatKeptALaterBeatChangeInRangeIsRefused(RefusedLoadCase testCase) {
        assertThatThrownBy(() -> loadSlowSong(testCase.elements()))
            .isInstanceOf(SpeedOutOfRangeException.class);
    }

    static Stream<RefusedLoadCase> refusedLoadCases() {
        var fastSection = tempoChange(BeatUnit.CROTCHET, FAST_SECTION_BPM);

        return Stream.of(
            new RefusedLoadCase("a mark on the first element",
                List.of(marked(crotchet(), fastSection), crotchet(), marked(crotchet(), eighthSpeed()))),
            new RefusedLoadCase("a mark on a barline",
                List.of(crotchet(), marked(singleBarline(), fastSection), marked(crotchet(), eighthSpeed()))));
    }

    /**
     * A slow song whose beat change takes the speed out of range, and that the load removes.
     *
     * @param description the case, as the test's display name
     * @param elements    the elements of the song's one line
     * @param reason      why the load removes the beat change
     */
    private record RemovedMarkCase(String description, List<StaffElement> elements, ChangeReason reason) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removedMarkCases")
    void testALoadDoesNotRefuseASongWhoseOutOfRangeSpeedIsOnAMarkTheLoadRemoves(RemovedMarkCase testCase)
        throws RefusedSongException {
        var loaded = loadSlowSong(testCase.elements());

        var line = EditRelay.open(loaded).getLine(FIRST_LINE);

        assertThat(line.getElements()).allSatisfy(element ->
            assertThat(element.findAttachment(AttachmentKind.METRONOME)).isNull());
        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.BEAT_CHANGES_REMOVED,
            testCase.reason(),
            ReportedChanges.onLine(FIRST_LINE)));
    }

    static Stream<RemovedMarkCase> removedMarkCases() {
        return Stream.of(
            new RemovedMarkCase("a beat change on the first element",
                List.of(marked(crotchet(), eighthSpeed()), crotchet()),
                ChangeReason.General.MARK_FIRST_ELEMENT),
            new RemovedMarkCase("a beat change on a barline",
                List.of(crotchet(), marked(singleBarline(), eighthSpeed()), crotchet()),
                MarkDamage.WRONG_ELEMENT));
    }

    /** Loads a song of one line holding {@code elements}, at {@link #SLOW_SONG_BPM}. */
    private static SongLoad.LoadedSong loadSlowSong(List<StaffElement> elements) throws RefusedSongException {
        return SongLoad.<RuntimeException, RuntimeException>run(
            SongFactory.testPageSetup(), SongFactory.testLayout(), new OpeningNoteOffsetLimits(), song -> {
                song.setTempo(tempo(BeatUnit.CROTCHET, SLOW_SONG_BPM));
                addLines(song, draft -> elements.forEach(draft::append));

                return PendingMarksFactory.none();
            });
    }

    private static Attachment eighthSpeed() {
        return beatChange(BeatUnit.SEMI_BREVE, BeatUnit.QUAVER);
    }

    private static PendingMarks marksOf(List<PendingBeam> beams, List<PendingTie> ties) {
        return new PendingMarks(
            List.of(), List.of(), List.of(), beams, List.of(), ties, PendingMarks.LineStartMarks.STATED);
    }

    private static SongLoad.LoadedSong loadSongThatSeveralStagesRepair() throws RefusedSongException {
        var sameCount = ratioOf(REPAIRED_TUPLET_GRADE.number(), NoteValue.QUARTER);

        return SongLoad.<RuntimeException, RuntimeException>run(SongFactory.testPageSetup(), SongFactory.testLayout(), new OpeningNoteOffsetLimits(), song -> {
            addLines(song,
                leadingLine -> leadingLine.append(crotchet()),
                line -> {
                    for (var i = 0; i < BARLINE_INDEX; i++) {
                        line.append(crotchet());
                    }

                    line.append(singleBarline());
                    line.append(breathMark());
                    line.append(crotchet());
                    line.append(crotchetRest());
                });
            song.report(RecordedChange.accidentalsConverted());

            var line = song.getLine(REPORTED_LINE_INDEX);

            return new PendingMarks(
                List.of(pendingTuplet(line, DERIVED_TUPLET, null), pendingTuplet(line, DROPPED_TUPLET, sameCount)),
                List.of(new PendingEnding(MarkEnds.in(line, DROPPED_ENDING), UserOffset.NONE)),
                List.of(new PendingHairpin(
                    Hairpin.Kind.CRESCENDO, MarkEnds.in(line, DROPPED_HAIRPIN), UserOffset.NONE)),
                List.of(), List.of(), List.of(), PendingMarks.LineStartMarks.STATED);
        });
    }

    private static PendingTuplet pendingTuplet(
        Line line, ElementRange span, @Nullable TupletNormalTime statedRatio
    ) {
        return new PendingTuplet(MarkEnds.in(line, span), REPAIRED_TUPLET_GRADE, statedRatio, UserOffset.NONE);
    }
}
