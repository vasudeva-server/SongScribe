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
import java.util.function.Supplier;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.layout.LineLayouts.EditOutcome;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.SECOND_NOTE_INDEX;
import static songscribe.layout.LineLayouts.assertAcceptedExactlyWhereTheLineLeftFits;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.fineLineWidths;
import static songscribe.layout.LineLayouts.layOut;
import static songscribe.layout.LineLayouts.songWithTiedNotes;

/**
 * {@link InsertionSpacingCalculator} places an inserted note as the committed layout will: a note
 * inserted first, or as the host of a grace note, lands where the committed layout puts it, the host
 * as far from its grace note. An insertion is accepted exactly where the line that it leaves fits.
 */
class InsertionSpacingCalculatorTest extends UnitTest {

    /** Behind the line's first note. */
    private static final int INSERTION_INDEX = 1;

    private static final int STAFF_POSITION = 3;

    private static final double TOLERANCE_SS = 0.0001;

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
    void testANoteIsAcceptedOnALineWithLyricsExactlyWhereTheLineItLeavesFits() {
        assertAcceptedExactlyWhereTheLineLeftFits(fineLineWidths(), () -> {
            var songBefore = songWithLyrics(List.of(LONG_SYLLABLE, LONG_SYLLABLE));
            var songLeft = songWithLyrics(List.of(LONG_SYLLABLE, LONG_SYLLABLE));
            var lineBefore = songBefore.getLine(0);
            var lineLeft = songLeft.getLine(0);
            songLeft.withModification(() -> lineLeft.insertRun(INSERTION_INDEX, List.of(crotchet())));

            var measuredLine = InsertionSpacingCalculator.calculateInsertion(
                ProjectedEdit.inserting(lineBefore, INSERTION_INDEX, List.of(crotchet())),
                layOut(lineBefore), LYRIC_MEASUREMENT).measuredLine();

            return new EditOutcome(measuredLine.fits(), committedLineFits(lineLeft));
        });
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

    private static boolean hasRoomForFalls(Line line, int... indices) {
        return InsertionSpacingCalculator.hasRoomForSlides(line, indices, Slide.FALL, LYRIC_MEASUREMENT);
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
