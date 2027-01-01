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

package songscribe.layout;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.AccidentalState;
import songscribe.dom.ElementSubstitution;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.NullGuards.assertNonNull;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.EditOutcome;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.SECOND_NOTE_INDEX;
import static songscribe.layout.LineLayouts.SHORT_SYLLABLE;
import static songscribe.layout.LineLayouts.TwoFilledLines;
import static songscribe.layout.LineLayouts.assertAcceptedExactlyWhereTheLineLeftFits;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.fillers;
import static songscribe.layout.LineLayouts.fineLineWidths;
import static songscribe.layout.LineLayouts.legalLineWidths;
import static songscribe.layout.LineLayouts.narrowestSongToFit;
import static songscribe.layout.LineLayouts.overfullSong;
import static songscribe.layout.LineLayouts.restOnSecondNote;
import static songscribe.layout.LineLayouts.substitutionAt;

/**
 * {@link EditFitGate#judge}'s promise: a refusal leaves every note — live and detached —
 * exactly as it was, and an acceptance leaves live notes exactly as they were too, stamping only
 * the notes not yet on any line, which nothing else will stamp before the caller inserts them. An
 * edit that changes another line is accepted exactly where that line then fits, a refusal names the
 * line that has no room, and an edit that leaves the other line as it was is accepted however full it is. An edit of the only line of a song is accepted exactly
 * where the line that it leaves fits.
 */
class EditFitGateTest extends UnitTest {

    private static final int F = 3;
    private static final int A = 1;

    private static final double LINE_WIDTH_STEP_SS = 0.1;

    private static final int EDITED_LINE = 0;

    private static final int OTHER_LINE = 1;

    /**
     * A line of two decided notes, a detached note projected between them carrying a sharp that
     * breaks the chain, and the walk's real restamps for that projection: one for the detached
     * note itself and one for the live note now stranded past it.
     */
    private record Fixture(NoteElement live, NoteElement detached,
                            AccidentalState liveStateBefore, AccidentalState detachedStateBefore,
                            EditFitGate.Edit edit) {
    }

    /** One line: the two notes of a {@link Fixture}, then the fillers. */
    private static Song fixtureSong(int fillerCount) {
        return SongFactory.compactSong(Key.NO_ACCIDENTALS, F + "f " + F + LineLayouts.fillerNotes(fillerCount));
    }

    /** @param song of {@link #fixtureSong} */
    private static Fixture fixtureIn(Song song) {
        var line = song.getLine(0);
        var live = (NoteElement) line.getElement(1);
        var detached = StaffElementFactory.note(F, Accidental.SHARP);
        var edit = EditFitGate.Edit.of(ProjectedEdit.inserting(line, 1, List.of(detached)).settled());

        assertThat(edit.restamps())
            .as("the edit must change the live note, or a check that stamps nothing would pass")
            .anyMatch(restamp -> restamp.note() == live && !restamp.state().equals(live.accidentalState()));

        return new Fixture(live, detached, live.accidentalState(), detached.accidentalState(), edit);
    }

    @Test
    void testARefusalLeavesEveryLiveAndDetachedNoteAsItWas() {
        var fixture = fixtureIn(overfullSong(EditFitGateTest::fixtureSong, EDITED_LINE));

        var verdict = EditFitGate.judge(fixture.edit(), LYRIC_MEASUREMENT);

        var editedLine = assertNonNull(fixture.live().getParentLine());

        assertThat(verdict).isEqualTo(new EditFitGate.Verdict.EditedLineFull(editedLine));
        assertThat(fixture.live().accidentalState()).isEqualTo(fixture.liveStateBefore());
        assertThat(fixture.detached().accidentalState())
            .as("a refusal never stamps a note the caller will not insert")
            .isEqualTo(fixture.detachedStateBefore());
    }

    @Test
    void testAnAcceptanceLeavesLiveNotesAsTheyWereAndStampsOnlyTheDetachedNote() {
        var fixture = fixtureIn(fixtureSong(0));

        var verdict = EditFitGate.judge(fixture.edit(), LYRIC_MEASUREMENT);

        assertThat(verdict).isEqualTo(new EditFitGate.Verdict.Fits());
        assertThat(fixture.live().accidentalState())
            .as("the song's own walk stamps live notes for good once the edit is recorded; the gate must not")
            .isEqualTo(fixture.liveStateBefore());
        assertThat(fixture.detached().chainedAccidental())
            .as("a detached note is about to be inserted already decided, since nothing else will stamp it")
            .isEqualTo(fixture.edit().restamps().stream()
                .filter(restamp -> restamp.note() == fixture.detached())
                .findFirst().orElseThrow().state());
    }

    @Test
    void testARestampThatWidensAnotherFullLineIsRefusedAndLeavesEveryNoteAsItWas() {
        var song = narrowestSongToFit(
            fillerCount -> SongFactory.compactSong(
                Key.NO_ACCIDENTALS, String.valueOf(F), A + " " + A + " " + F + LineLayouts.fillerNotes(fillerCount)),
            OTHER_LINE);
        var other = (NoteElement) song.getLine(OTHER_LINE).getElement(2);
        var detached = StaffElementFactory.note(F, Accidental.FLAT);

        var edit = appending(song.getLine(EDITED_LINE), detached);
        var otherStateBefore = other.accidentalState();
        var detachedStateBefore = detached.accidentalState();

        assertThat(edit.restamps())
            .as("the flat must reach the other line's note, which then has to draw a cancel")
            .anyMatch(restamp -> restamp.note() == other);

        var verdict = EditFitGate.judge(edit, LYRIC_MEASUREMENT);

        assertThat(verdict).isEqualTo(new EditFitGate.Verdict.OtherLineFull());
        assertThat(other.accidentalState()).isEqualTo(otherStateBefore);
        assertThat(detached.accidentalState())
            .as("a refusal never stamps a note the caller will not insert")
            .isEqualTo(detachedStateBefore);
    }

    @Test
    void testAnotherFullLineWhoseDrawnAccidentalsStayTheSameDoesNotRefuseTheEdit() {
        var song = overfullSong(
            fillerCount -> SongFactory.compactSong(
                Key.NO_ACCIDENTALS, String.valueOf(F),
                A + " " + A + " " + F + "s" + LineLayouts.fillerNotes(fillerCount)),
            OTHER_LINE);
        var otherLine = song.getLine(OTHER_LINE);
        var other = (NoteElement) otherLine.getElement(2);
        var drawnBefore = other.accidentalState().drawn();

        var edit = appending(song.getLine(EDITED_LINE), StaffElementFactory.note(F, Accidental.SHARP));

        assertThat(committedLineFits(otherLine))
            .as("the other line must be too full as it stands")
            .isFalse();
        assertThat(edit.restamps())
            .as("the edit must reach the other line's note and leave what it draws")
            .anyMatch(restamp -> restamp.note() == other && Objects.equals(restamp.state().drawn(), drawnBefore));

        assertThat(EditFitGate.judge(edit, LYRIC_MEASUREMENT)).isEqualTo(new EditFitGate.Verdict.Fits());
    }

    /**
     * What runs from the end of the edited line onto the first note of the other line, so that this
     * note misses no syllable before the edit.
     *
     * @param newSong builds a song whose other line has a long syllable behind that note, which makes it
     *                the longer one of two lines with the same number of fillers
     */
    private record LineBreakCase(String description, TwoFilledLines newSong) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LineBreakCase> lineBreakCases() {
        return Stream.of(
            new LineBreakCase("a tie", (editedLineFillers, otherLineFillers) -> buildSong(
                line -> {
                    fillers(editedLineFillers).forEach(line::append);
                    var anchor = syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END);
                    line.append(anchor);
                    line.line().addTie(anchor);
                },
                line -> {
                    line.append(crotchet());
                    line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                    fillers(otherLineFillers).forEach(line::append);
                })),
            new LineBreakCase("a melisma", LineLayouts::songWithMelismaOntoNextLine));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineBreakCases")
    void testARefusalNamesTheLineThatHasNoRoom(LineBreakCase testCase) {
        record VerdictAt(double lineWidthSs, EditFitGate.Verdict verdict, EditFitGate.Verdict expected) {}

        IntFunction<Song> songLeftByEdit = fillerCount -> {
            var song = testCase.newSong().song(fillerCount, fillerCount);
            var line = song.getLine(EDITED_LINE);
            song.withModification(
                () -> line.insertRun(line.elementCount(), List.of(StaffElementFactory.note(F))));

            return song;
        };
        var fillerCount = LineLayouts.fewestFillers(
            count -> !committedLineFits(songLeftByEdit.apply(count).getLine(EDITED_LINE)));

        var verdicts = legalLineWidths(LINE_WIDTH_STEP_SS)
            .mapToObj(lineWidthSs -> atLineWidth(lineWidthSs, () -> {
                var songBefore = testCase.newSong().song(fillerCount, fillerCount);
                var songLeft = songLeftByEdit.apply(fillerCount);
                var lineBefore = songBefore.getLine(EDITED_LINE);
                var editedLine = songLeft.getLine(EDITED_LINE);
                var edit = appending(lineBefore, StaffElementFactory.note(F));

                EditFitGate.Verdict expected;

                if (!committedLineFits(editedLine)) {
                    expected = new EditFitGate.Verdict.EditedLineFull(lineBefore);
                } else if (!committedLineFits(songLeft.getLine(OTHER_LINE))) {
                    expected = new EditFitGate.Verdict.OtherLineFull();
                } else {
                    expected = new EditFitGate.Verdict.Fits();
                }

                return new VerdictAt(lineWidthSs, EditFitGate.judge(edit, LYRIC_MEASUREMENT), expected);
            }))
            .toList();

        assertThat(verdicts).allSatisfy(measured ->
            assertThat(measured.verdict())
                .as("at a line width of %s ss", measured.lineWidthSs())
                .isEqualTo(measured.expected()));
        assertThat(verdicts)
            .as("the widths measured include one where the edited line is too full, one where only the next line "
                + "is, and one where both lines fit")
            .anySatisfy(measured ->
                assertThat(measured.expected()).isInstanceOf(EditFitGate.Verdict.EditedLineFull.class))
            .anySatisfy(measured ->
                assertThat(measured.expected()).isInstanceOf(EditFitGate.Verdict.OtherLineFull.class))
            .anySatisfy(measured ->
                assertThat(measured.expected()).isInstanceOf(EditFitGate.Verdict.Fits.class));
    }

    /**
     * An edit that can change which notes of its line miss a syllable.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param newSong     builds the song before the edit, with a number of fillers at the end of its line
     * @param projected   the edit of the line it is given, not made
     * @param make        makes the same edit on the line it is given
     */
    private record MissingSyllableCase(
        String description, IntFunction<Song> newSong, Function<Line, ProjectedEdit> projected, Consumer<Line> make) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MissingSyllableCase> missingSyllableCases() {
        return Stream.of(
            new MissingSyllableCase("a note between two tied notes at their pitch, so the tie ends on it",
                LineLayouts::songWithTiedNotes,
                line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(crotchet())).settled(),
                line -> line.insertRun(SECOND_NOTE_INDEX, List.of(crotchet()))),
            new MissingSyllableCase("a note between two tied notes at another pitch, so the tie goes",
                LineLayouts::songWithTiedNotes,
                line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(StaffElementFactory.note(F))).settled(),
                line -> line.insertRun(SECOND_NOTE_INDEX, List.of(StaffElementFactory.note(F)))),
            new MissingSyllableCase("a note at their pitch in the place of the second tied note, so the tie stays",
                LineLayouts::songWithTiedNotes,
                line -> noteOnSecondNote(line).projectedEdit(),
                line -> noteOnSecondNote(line).make()),
            new MissingSyllableCase("a paste at their pitch over the second tied note, which deletes it, so the tie goes",
                LineLayouts::songWithTiedNotes,
                line -> ProjectedEdit.replacing(
                    line, ElementRange.single(SECOND_NOTE_INDEX), List.of(crotchet())).settled(),
                line -> pasteNoteOver(line, SECOND_NOTE_INDEX)),
            new MissingSyllableCase("a repeat inside a word, which ends the word",
                EditFitGateTest::songWithWord,
                line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(repeatLeft())).settled(),
                line -> line.insertRun(SECOND_NOTE_INDEX, List.of(repeatLeft()))),
            new MissingSyllableCase("a repeat inside a melisma, which ends the melisma",
                LineLayouts::songWithMelisma,
                line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(repeatLeft())).settled(),
                line -> line.insertRun(SECOND_NOTE_INDEX, List.of(repeatLeft()))),
            new MissingSyllableCase("a rest in the place of a note inside a melisma",
                LineLayouts::songWithMelisma,
                line -> restOnSecondNote(line).projectedEdit(),
                line -> restOnSecondNote(line).make()),
            new MissingSyllableCase("a rest in the place of the note that starts a melisma",
                LineLayouts::songWithMelisma,
                line -> restOnFirstNote(line).projectedEdit(),
                line -> restOnFirstNote(line).make()),
            new MissingSyllableCase("a paste over the start of a melisma",
                LineLayouts::songWithMelisma,
                line -> ProjectedEdit.replacing(line, ElementRange.single(0), List.of(crotchet())).settled(),
                line -> pasteNoteOver(line, 0)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("missingSyllableCases")
    void testAnEditThatCanLeaveASyllableMissingIsAcceptedExactlyWhereTheLineItLeavesFits(
        MissingSyllableCase testCase) {

        assertAcceptedExactlyWhereItsLineFits(testCase.newSong(), testCase.projected(), testCase.make());
    }

    /** The two syllables have room beside each other at widths that leave no room for the rest. */
    @Test
    void testARestBetweenTwoSyllablesIsAcceptedExactlyWhereItsLineHasRoomForItsGaps() {
        IntFunction<Song> newSong = fillerCount -> buildSong(line -> {
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            fillers(fillerCount).forEach(line::append);
        });

        Function<Line, ProjectedEdit> insertingRest =
            line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(crotchetRest())).settled();

        assertAcceptedExactlyWhereItsLineFits(
            newSong, insertingRest, line -> line.insertRun(SECOND_NOTE_INDEX, List.of(crotchetRest())));

        var fullLine = narrowestSongToFit(newSong, EDITED_LINE).getLine(EDITED_LINE);

        assertThat(EditFitGate.judge(insertingRest.apply(fullLine), LYRIC_MEASUREMENT))
            .as("on a line that the two syllables fill")
            .isInstanceOf(EditFitGate.Verdict.EditedLineFull.class);
    }

    /**
     * @param newSong   builds the song before the edit, with a number of fillers at the end of its line
     * @param projected the edit of the line it is given, not made
     * @param make      makes the same edit on the line it is given
     */
    private static void assertAcceptedExactlyWhereItsLineFits(
        IntFunction<Song> newSong, Function<Line, ProjectedEdit> projected, Consumer<Line> make) {

        assertAcceptedExactlyWhereTheLineLeftFits(fineLineWidths(), fillerCount -> {
            var edit = projected.apply(newSong.apply(fillerCount).getLine(EDITED_LINE));
            var songLeft = newSong.apply(fillerCount);
            var lineLeft = songLeft.getLine(EDITED_LINE);
            songLeft.withModification(() -> make.accept(lineLeft));

            return new EditOutcome(
                EditFitGate.judge(edit, LYRIC_MEASUREMENT) instanceof EditFitGate.Verdict.Fits,
                committedLineFits(lineLeft));
        });
    }

    private static void pasteNoteOver(Line line, int index) {
        line.deleteRange(line.effectiveRange(ElementRange.single(index)));
        line.insertRun(index, List.of(crotchet()));
    }

    /** One line: a word of two syllables with a note between them, the second syllable long, then the fillers. */
    private static Song songWithWord(int fillerCount) {
        return buildSong(line -> {
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.CONTINUES));
            line.append(carrier(Lyric.Carrier.Kind.HYPHEN));
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            fillers(fillerCount).forEach(line::append);
        });
    }

    private static ElementSubstitution restOnFirstNote(Line line) {
        return substitutionAt(line, 0, ElementType.CROTCHET_REST);
    }

    private static ElementSubstitution noteOnSecondNote(Line line) {
        return substitutionAt(line, SECOND_NOTE_INDEX, ElementType.CROTCHET);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineBreakCases")
    void testABarlineThatKeepsWhatRunsOntoAFullNextLineIsAccepted(LineBreakCase testCase) {
        var song = overfullSong(fillerCount -> testCase.newSong().song(0, fillerCount), OTHER_LINE);

        assertThat(committedLineFits(song.getLine(OTHER_LINE)))
            .as("the other line must be too full as it stands")
            .isFalse();
        assertThat(EditFitGate.judge(
            appending(song.getLine(EDITED_LINE), singleBarline()), LYRIC_MEASUREMENT))
            .isEqualTo(new EditFitGate.Verdict.Fits());
    }

    private static EditFitGate.Edit appending(Line line, StaffElement element) {
        return EditFitGate.Edit.of(ProjectedEdit.inserting(line, line.elementCount(), List.of(element)).settled());
    }
}
