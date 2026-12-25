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

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.LineRest;
import songscribe.dom.NoteElement;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.StoredLayout;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLayout;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.testLayout;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.movedSideways;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.layout.LineLayouts.EditOutcome;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.SECOND_NOTE_INDEX;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.assertAcceptedExactlyWhereTheLineLeftFits;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.fineLineWidths;
import static songscribe.layout.LineLayouts.layOut;
import static songscribe.layout.LineLayouts.songWithTiedNotes;

/**
 * {@link InsertionSpacingCalculator} places an inserted note as the committed layout will: a note
 * inserted first, after a beamed note whose offset the layout limits, inside a hairpin, between a
 * hairpin and the dynamic in front of it, or as the host of a grace note, lands where the committed layout
 * puts it, the host as far from its grace note. An insertion is accepted exactly where the line that it leaves fits.
 */
class InsertionSpacingCalculatorTest extends UnitTest {

    /** Behind the line's first note. */
    private static final int INSERTION_INDEX = 1;

    private static final int STAFF_POSITION = 3;

    /** Leftward, and longer than the line. */
    private static final double OFFSET_PAST_THE_FIRST_NOTE_SS = -LineLayouts.STAFF_RIGHT_MARGIN_SS;

    @Test
    void testANoteWithAnAccidentalInsertedFirstLandsWhereTheCommittedLayoutPutsIt() {
        var line = buildSong(draft -> draft.append(crotchet())).getLine(0);
        var inserted = note(STAFF_POSITION, Accidental.DOUBLE_FLAT);

        assertInsertedLandsWhereCommitted(line, 0, inserted);

        assertThat(layOut(line).getElementXSs(inserted))
            .as("the fixture reaches the case only if the accidental moves the note past the gap end")
            .isGreaterThan(new StaffHeader(line.getRunningKey()).firstInkXSs());
    }

    @Test
    void testANoteInsertedAfterABeamedNoteWithALimitedOffsetLandsWhereTheCommittedLayoutPutsIt() {
        var first = quaver(STAFF_POSITION, Stem.AUTO);
        var last = quaver(STAFF_POSITION, Stem.AUTO);
        movedSideways(last, OFFSET_PAST_THE_FIRST_NOTE_SS);
        var line = beamedSong(List.of(first, last)).getLine(0);
        var layoutBefore = layOut(line);

        assertThat(layoutBefore.getElementXSs(last))
            .as("the layout limits the offset, which would carry the last note past the first one")
            .isGreaterThan(layoutBefore.getElementXSs(first));

        assertInsertedLandsWhereCommitted(line, line.effectiveElementCount(), crotchet());
    }

    /** The wedge needs more room between the two dynamics than three notes take at rest. */
    @Test
    void testANoteInsertedInsideACrescendoBetweenDynamicsLandsWhereTheCommittedLayoutPutsIt() {
        var song = buildSong(draft -> {
            draft.append(marked(crotchet(), new DynamicAttachment(DynamicAttachment.DynamicType.MEZZO_FORTE)));
            draft.append(marked(crotchet(), new DynamicAttachment(DynamicAttachment.DynamicType.FORTISSIMO)));
        });
        var line = song.getLine(0);
        var bothNotes = new ElementRange(0, SECOND_NOTE_INDEX);
        addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, bothNotes));

        assertInsertedLandsWhereCommitted(line, INSERTION_INDEX, crotchet());
    }

    static Stream<Arguments> dynamicPairs() {
        return Arrays.stream(DynamicType.values())
            .flatMap(first -> Arrays.stream(DynamicType.values()).map(last -> Arguments.of(first, last)));
    }

    /**
     * The dynamic in front of the crescendo places its left tip until a note stands between the two. The
     * notes are the shortest ones and the line rest is the narrowest, so that the gaps hold the least room
     * at rest.
     */
    @ParameterizedTest
    @MethodSource("dynamicPairs")
    void testANoteInsertedBetweenADynamicAndTheCrescendoAfterItLandsWhereTheCommittedLayoutPutsIt(
        DynamicType first, DynamicType last) {

        var layout = testLayout();
        var narrowestRest = new StoredLayout(
            layout.lineWidth(), new LineRest(LineRest.MIN_SS), layout.attributionUserYOffsetSs());
        var song = atLayout(narrowestRest, () -> buildSong(draft -> {
            draft.append(marked(demiSemiquaver(), new DynamicAttachment(first)));
            draft.append(demiSemiquaver());
            draft.append(marked(demiSemiquaver(), new DynamicAttachment(last)));
        }));
        var line = song.getLine(0);
        var lastTwoNotes = new ElementRange(SECOND_NOTE_INDEX, SECOND_NOTE_INDEX + 1);
        addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, lastTwoNotes));

        assertInsertedLandsWhereCommitted(line, INSERTION_INDEX, demiSemiquaver());
    }

    /** Leaves {@code inserted} in {@code line}. */
    private static void assertInsertedLandsWhereCommitted(Line line, int index, StaffElement inserted) {
        var insertion = InsertionSpacingCalculator.calculateInsertion(
            ProjectedEdit.inserting(line, index, List.of(inserted)), layOut(line));

        line.getSong().withModification(() -> line.insertRun(index, List.of(inserted)));

        assertThat(insertion.insertedElementXSs())
            .isCloseTo(layOut(line).getElementXSs(inserted), within(TOLERANCE_SS));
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
            provisional.projectedPairing(host), layoutBefore);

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
                layOut(lineBefore)).measuredLine();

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
