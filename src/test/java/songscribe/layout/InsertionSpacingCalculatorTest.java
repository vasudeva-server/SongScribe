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

package songscribe.layout;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.AccidentalChain;
import songscribe.dom.ElementSubstitution;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.STAFF_RIGHT_MARGIN_SS;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.layOut;

/**
 * {@link InsertionSpacingCalculator} measures the line as the committed layout will: a key change
 * already on the line is measured against the key a pasted key change in front of it establishes,
 * and a note inserted first, or as the host of a grace note, lands where the committed layout puts
 * it: the host as far from its grace note. An edit is accepted exactly
 * where the line that it leaves fits.
 */
class InsertionSpacingCalculatorTest extends UnitTest {

    private static final Key LINE_KEY = Key.NO_ACCIDENTALS;
    private static final Key EXISTING_CHANGE_KEY = Key.TWO_SHARPS;
    private static final Key PASTED_CHANGE_KEY = Key.SEVEN_FLATS;

    /** Between the line's first note and the barline its key change stands behind. */
    private static final int INSERTION_INDEX = 1;

    /** Where {@link songscribe.dom.SongFactory#notesAroundKeyChange} puts its key change. */
    private static final int EXISTING_KEY_CHANGE_INDEX = 2;

    private static final int SECOND_NOTE_INDEX = 1;

    private static final int STAFF_POSITION = 3;

    private static final double TOLERANCE_SS = 0.0001;

    private static final double FINE_STEP_SS = 0.02;

    /** Wide enough to reach past the note that is inserted beside it. */
    private static final String LONG_SYLLABLE = "supercalifragilistic";

    private static final String SHORT_SYLLABLE = "a";

    @Test
    void testAnExistingKeyChangeIsMeasuredAgainstThePastedKeyInFrontOfIt() {
        var song = buildSong(line -> {
            line.line().setKey(LINE_KEY);
            notesAroundKeyChange(line, EXISTING_CHANGE_KEY);
        });
        var line = song.getLine(0);
        var existingKeyChange = line.getElement(EXISTING_KEY_CHANGE_INDEX);
        var fragment = List.<StaffElement>of(singleBarline(), keyChange(PASTED_CHANGE_KEY), crotchet());

        var widthBeforePasteSs = ElementColumnBuilder.buildLightweightColumn(existingKeyChange).getWidthSs();
        var projectedColumns = MeasuredLine
            .from(ProjectedEdit.inserting(line, INSERTION_INDEX, fragment), LYRIC_MEASUREMENT)
            .columns();
        var projectedWidthSs = projectedColumns.get(EXISTING_KEY_CHANGE_INDEX + fragment.size()).getWidthSs();

        song.withModification(() -> line.insertRun(INSERTION_INDEX, fragment));

        var committedWidthSs = ElementColumnBuilder.buildLightweightColumn(existingKeyChange).getWidthSs();

        assertThat(committedWidthSs)
            .as("the fixture reaches the case only if the pasted key changes what the existing key change draws")
            .isNotEqualTo(widthBeforePasteSs);
        assertThat(projectedWidthSs).isEqualTo(committedWidthSs);
    }

    @Test
    void testANoteWithAnAccidentalInsertedFirstLandsWhereTheCommittedLayoutPutsIt() {
        var song = buildSong(line -> line.append(crotchet()));
        var line = song.getLine(0);
        var inserted = note(STAFF_POSITION, Accidental.DOUBLE_FLAT);

        var insertion = InsertionSpacingCalculator.calculateInsertion(
            ProjectedEdit.inserting(line, 0, List.of(inserted)), layOut(line), LYRIC_MEASUREMENT);

        song.withModification(() -> line.insertRun(0, List.of(inserted)));

        var committedXSs = layOut(line).getElementXSs(inserted);

        assertThat(committedXSs)
            .as("the fixture reaches the case only if the accidental moves the note past the gap end")
            .isGreaterThan(HorizontalSpacingCalculator.calculateFirstInkXSs(line));
        assertThat(insertion.insertedElementXSs()).isCloseTo(committedXSs, within(TOLERANCE_SS));
    }

    /** Every position but that of the grace note, because a host cannot sound its grace note's pitch. */
    static IntStream hostPositions() {
        return IntStream.rangeClosed(StaffPosition.MIN.value(), StaffPosition.MAX.value())
            .filter(position -> position != STAFF_POSITION);
    }

    @ParameterizedTest
    @MethodSource("hostPositions")
    void testTheHostOfAGraceNoteLandsWhereTheCommittedLayoutPutsIt(int hostPosition) {
        var line = buildSong(draft -> draft.append(crotchet())).getLine(0);

        assertHostLandsWhereCommitted(line, INSERTION_INDEX, note(hostPosition));
    }

    /** A tie that passes over the grace note is judged by the pitch of the host, which has none yet. */
    @Test
    void testAHostAtThePitchOfATieOverTheGraceNoteLandsWhereTheCommittedLayoutPutsIt() {
        assertHostLandsWhereCommitted(songWithTiedNotes().getLine(0), SECOND_NOTE_INDEX, crotchet());
    }

    private static void assertHostLandsWhereCommitted(Line line, int graceIndex, NoteElement host) {
        var song = line.getSong();
        var grace = graceQuaver(STAFF_POSITION);
        var provisional = line.insertProvisionally(graceIndex, grace);
        var hostStateBefore = host.accidentalState();

        var layoutBefore = layOut(line);

        var insertion = InsertionSpacingCalculator.calculateInsertion(
            provisional.projectedPairing(host), layoutBefore, LYRIC_MEASUREMENT);

        assertThat(host.accidentalState()).as("the measurement leaves the host as it was").isEqualTo(hostStateBefore);

        song.withModification(() -> {
            provisional.commit();
            line.insertRun(graceIndex + 1, List.of(host));
            line.write(grace, new ElementWrite.SetSlide(Slide.GLISSANDO));
            line.normalizeGracePair(graceIndex);
        });

        // From the grace note, because the lyrics of the edited line can move the grace note too.
        var committed = layOut(line);
        var committedGapSs = committed.getElementXSs(host) - committed.getElementXSs(grace);

        assertThat(insertion.insertedElementXSs() - layoutBefore.getElementXSs(grace))
            .isCloseTo(committedGapSs, within(TOLERANCE_SS));
    }

    @Test
    void testAKeyChangeThatThePasteRemovesIsNotMeasured() {
        var song = buildSong(line -> {
            line.line().setKey(LINE_KEY);
            notesAroundKeyChange(line, EXISTING_CHANGE_KEY);
        });
        var line = song.getLine(0);
        var fragment = List.<StaffElement>of(singleBarline(), keyChange(EXISTING_CHANGE_KEY), crotchet());

        var measuredLine = MeasuredLine.from(
            ProjectedEdit.inserting(line, INSERTION_INDEX, fragment).withoutRestatedKeyChanges(), LYRIC_MEASUREMENT);

        assertThat(measuredLine.columns())
            .extracting(column -> column.getElement().getType())
            .containsExactly(
                ElementType.CROTCHET, ElementType.SINGLE_BARLINE, ElementType.KEY_CHANGE,
                ElementType.CROTCHET, ElementType.CROTCHET);
    }

    @Test
    void testANoteIsAcceptedOnALineWithLyricsExactlyWhereTheLineItLeavesFits() {
        assertAcceptedExactlyWhereTheLineLeftFits(() -> {
            var songBefore = songWithLyrics(List.of(LONG_SYLLABLE, LONG_SYLLABLE));
            var songLeft = songWithLyrics(List.of(LONG_SYLLABLE, LONG_SYLLABLE));
            var lineBefore = songBefore.getLine(0);
            var lineLeft = songLeft.getLine(0);
            songLeft.withModification(() -> lineLeft.insertRun(INSERTION_INDEX, List.of(crotchet())));

            var measuredLine = InsertionSpacingCalculator.calculateInsertion(
                ProjectedEdit.inserting(lineBefore, INSERTION_INDEX, List.of(crotchet())),
                layOut(lineBefore), LYRIC_MEASUREMENT).measuredLine();

            return new EditedLines(measuredLine, lineLeft);
        });
    }

    @Test
    void testARestOnTheSecondNoteOfAGlissandoIsAcceptedExactlyWhereTheLineItLeavesFits() {
        assertAcceptedExactlyWhereTheLineLeftFits(() -> {
            var lineBefore = songWithGlissando().getLine(0);
            var songLeft = songWithGlissando();
            var lineLeft = songLeft.getLine(0);
            songLeft.withModification(restOnSecondNote(lineLeft)::make);

            var measuredLine = MeasuredLine.from(restOnSecondNote(lineBefore).projectedEdit(), LYRIC_MEASUREMENT);

            return new EditedLines(measuredLine, lineLeft);
        });
    }

    /**
     * An edit that can change which notes of its line miss a syllable.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param newSong     builds the song before the edit
     * @param projected   the edit of the line it is given, not made
     * @param make        makes the same edit on the line it is given
     */
    private record MissingSyllableCase(
        String description, Supplier<Song> newSong, Function<Line, ProjectedEdit> projected, Consumer<Line> make) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MissingSyllableCase> missingSyllableCases() {
        return Stream.of(
            new MissingSyllableCase("a note between two tied notes at their pitch, so the tie ends on it",
                InsertionSpacingCalculatorTest::songWithTiedNotes,
                line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(crotchet())),
                line -> line.insertRun(SECOND_NOTE_INDEX, List.of(crotchet()))),
            new MissingSyllableCase("a note between two tied notes at another pitch, so the tie goes",
                InsertionSpacingCalculatorTest::songWithTiedNotes,
                line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(note(STAFF_POSITION))),
                line -> line.insertRun(SECOND_NOTE_INDEX, List.of(note(STAFF_POSITION)))),
            new MissingSyllableCase("a note at their pitch in the place of the second tied note, so the tie stays",
                InsertionSpacingCalculatorTest::songWithTiedNotes,
                line -> noteOnSecondNote(line).projectedEdit(),
                line -> noteOnSecondNote(line).make()),
            new MissingSyllableCase("a paste at their pitch over the second tied note, which deletes it, so the tie goes",
                InsertionSpacingCalculatorTest::songWithTiedNotes,
                line -> ProjectedEdit.replacing(
                    line, ElementRange.single(SECOND_NOTE_INDEX), List.of(crotchet())),
                line -> pasteNoteOver(line, SECOND_NOTE_INDEX)),
            new MissingSyllableCase("a repeat inside a word, which ends the word",
                InsertionSpacingCalculatorTest::songWithWord,
                line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(repeatLeft())),
                line -> line.insertRun(SECOND_NOTE_INDEX, List.of(repeatLeft()))),
            new MissingSyllableCase("a repeat inside a melisma, which ends the melisma",
                InsertionSpacingCalculatorTest::songWithMelisma,
                line -> ProjectedEdit.inserting(line, SECOND_NOTE_INDEX, List.of(repeatLeft())),
                line -> line.insertRun(SECOND_NOTE_INDEX, List.of(repeatLeft()))),
            new MissingSyllableCase("a rest in the place of a note inside a melisma",
                InsertionSpacingCalculatorTest::songWithMelisma,
                line -> restOnSecondNote(line).projectedEdit(),
                line -> restOnSecondNote(line).make()),
            new MissingSyllableCase("a rest in the place of the note that starts a melisma",
                InsertionSpacingCalculatorTest::songWithMelisma,
                line -> restOnFirstNote(line).projectedEdit(),
                line -> restOnFirstNote(line).make()),
            new MissingSyllableCase("a paste over the start of a melisma",
                InsertionSpacingCalculatorTest::songWithMelisma,
                line -> ProjectedEdit.replacing(line, ElementRange.single(0), List.of(crotchet())),
                line -> pasteNoteOver(line, 0)));
    }

    private static void pasteNoteOver(Line line, int index) {
        line.deleteRange(line.effectiveRange(ElementRange.single(index)));
        line.insertRun(index, List.of(crotchet()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("missingSyllableCases")
    void testAnEditThatCanLeaveASyllableMissingIsAcceptedExactlyWhereTheLineItLeavesFits(
        MissingSyllableCase testCase) {

        assertAcceptedExactlyWhereTheLineLeftFits(() -> {
            var edit = testCase.projected().apply(testCase.newSong().get().getLine(0));
            // As the fit gate does, so that a new note has a pitch when the tie is judged.
            edit.walk().forEach(AccidentalChain.Restamp::stampProvisionally);

            var measuredLine = MeasuredLine.from(edit, LYRIC_MEASUREMENT);
            var songLeft = testCase.newSong().get();
            var lineLeft = songLeft.getLine(0);
            songLeft.withModification(() -> testCase.make().accept(lineLeft));

            return new EditedLines(measuredLine, lineLeft);
        });
    }

    /**
     * @param measuredLine the line that the check measures, before the edit
     * @param lineLeft     an equal line of another song, after the edit
     */
    private record EditedLines(MeasuredLine measuredLine, Line lineLeft) {}

    /**
     * @param editedLinesAtWidth builds both songs, at the line width in force
     */
    private static void assertAcceptedExactlyWhereTheLineLeftFits(Supplier<EditedLines> editedLinesAtWidth) {
        var verdicts = fineLineWidths()
            .mapToObj(lineWidthSs -> atLineWidth(lineWidthSs, () -> {
                var lines = editedLinesAtWidth.get();

                return new VerdictAt(lineWidthSs, lines.measuredLine().fits(), committedLineFits(lines.lineLeft()));
            }))
            .toList();

        assertThat(verdicts).allSatisfy(verdict ->
            assertThat(verdict.accepted())
                .as("at a line width of %s ss", verdict.lineWidthSs())
                .isEqualTo(verdict.leftLineFits()));
        assertThat(verdicts)
            .as("the widths measured include one where the line overflows and one where it fits")
            .anySatisfy(verdict -> assertThat(verdict.leftLineFits()).isFalse())
            .anySatisfy(verdict -> assertThat(verdict.leftLineFits()).isTrue());
    }

    @Test
    void testSlidesThatFitOneAtATimeButNotTogetherAreRefused() {
        Supplier<Song> threeNotes = () -> buildSong(line -> {
            line.append(crotchet());
            line.append(crotchet());
            line.append(crotchet());
        });
        var narrowestForEachAloneSs = fineLineWidths()
            .filter(lineWidthSs -> {
                var line = atLineWidth(lineWidthSs, threeNotes).getLine(0);

                return hasRoomForFalls(line, 0) && hasRoomForFalls(line, 1);
            })
            .findFirst()
            .orElseThrow();
        var line = atLineWidth(narrowestForEachAloneSs, threeNotes).getLine(0);

        assertThat(hasRoomForFalls(line, 0, 1)).isFalse();
    }

    /**
     * @param accepted     whether the check accepts the edit
     * @param leftLineFits whether the line fits once the edit is made
     */
    private record VerdictAt(double lineWidthSs, boolean accepted, boolean leftLineFits) {}

    private static boolean hasRoomForFalls(Line line, int... indices) {
        return InsertionSpacingCalculator.hasRoomForSlides(line, indices, Slide.FALL, LYRIC_MEASUREMENT);
    }

    /** Steps far narrower than half a word space, which a check with a wrong syllable gap is off by. */
    private static DoubleStream fineLineWidths() {
        return lineWidths(FINE_STEP_SS, STAFF_RIGHT_MARGIN_SS, FINE_STEP_SS);
    }

    /** One line of three notes, with a glissando from the first to the second. */
    private static Song songWithGlissando() {
        return buildSong(line -> {
            var first = crotchet();
            ElementWrite.writeDetached(first, new ElementWrite.SetSlide(Slide.GLISSANDO));
            line.append(first);
            line.append(note(STAFF_POSITION));
            line.append(crotchet());
        });
    }

    /** One line: a sung note tied to a note with no lyric, then a syllable that reaches back to that note. */
    private static Song songWithTiedNotes() {
        return buildSong(line -> {
            var anchor = syllable(LONG_SYLLABLE, SyllableEnd.WORD_END);
            line.append(anchor);
            line.append(crotchet());
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            line.line().addTie(anchor);
        });
    }

    /** One line: a word of two syllables with a note between them, the second syllable long. */
    private static Song songWithWord() {
        return buildSong(line -> {
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.CONTINUES));
            line.append(carrier(Lyric.Carrier.Kind.HYPHEN));
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
        });
    }

    /** One line: a melisma of three notes, then a long syllable. */
    private static Song songWithMelisma() {
        return buildSong(line -> {
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.MELISMA));
            line.append(carrier(Lyric.Carrier.Kind.MELISMA));
            line.append(carrier(Lyric.Carrier.Kind.MELISMA_END));
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
        });
    }

    private static ElementSubstitution restOnFirstNote(Line line) {
        return substitutionAt(line, 0, ElementType.CROTCHET_REST);
    }

    private static ElementSubstitution restOnSecondNote(Line line) {
        return substitutionAt(line, SECOND_NOTE_INDEX, ElementType.CROTCHET_REST);
    }

    private static ElementSubstitution noteOnSecondNote(Line line) {
        return substitutionAt(line, SECOND_NOTE_INDEX, ElementType.CROTCHET);
    }

    private static ElementSubstitution substitutionAt(Line line, int index, ElementType type) {
        return new ElementSubstitution(line, index, StaffElement.convertedFrom(type, line.getElement(index)));
    }

    /** One line of notes, each with one word of {@code words}. */
    private static Song songWithLyrics(List<String> words) {
        return buildSong(line -> {
            for (var word : words) {
                line.append(syllable(word, SyllableEnd.WORD_END));
            }
        });
    }
}
