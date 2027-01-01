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
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.LineRest;
import songscribe.dom.LineStartNotation;
import songscribe.dom.NoteElement;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineRest;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.movedSideways;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.layout.LineLayouts.EditOutcome;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.SECOND_NOTE_INDEX;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.assertAcceptedExactlyWhereTheLineLeftFits;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.fillers;
import static songscribe.layout.LineLayouts.fineLineWidths;
import static songscribe.layout.LineLayouts.layOut;
import static songscribe.layout.LineLayouts.songWithTiedNotes;

/**
 * {@link InsertionPlacement} places an inserted note as the committed layout will: a note
 * inserted first, after a beamed note whose offset the layout limits, inside a hairpin, between a
 * hairpin and the dynamic in front of it, or as the host of a grace note, and a rest inserted between two
 * syllables, land where the committed layout puts them, the host as far from its grace note. An insertion
 * is accepted exactly where the line that it leaves fits.
 */
class InsertionPlacementTest extends UnitTest {

    /** Behind the line's first note. */
    private static final int INSERTION_INDEX = 1;

    private static final int STAFF_POSITION = 3;

    /** Leftward, and longer than the line. */
    private static final double OFFSET_PAST_THE_FIRST_NOTE_SS = -LineLayouts.WIDEST_LINE_WIDTH_SS;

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

    @Test
    void testARestInsertedBetweenTwoWideSyllablesLandsWhereTheCommittedLayoutPutsIt() {
        var line = songWithTwoWideSyllables(0).getLine(0);

        assertInsertedLandsWhereCommitted(line, INSERTION_INDEX, crotchetRest());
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

        var song = atLineRest(new LineRest(LineRest.MIN_SS), () -> buildSong(draft -> {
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
        var insertion = InsertionPlacement.of(layOut(line), index, inserted);

        line.getSong().withModification(() -> line.insertRun(index, List.of(inserted)));

        assertThat(insertion.xSs())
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

        var insertion = InsertionPlacement.ofHost(layoutBefore, provisional, host);

        assertThat(host.accidentalState()).as("the measurement leaves the host as it was").isEqualTo(hostStateBefore);

        song.withModification(() -> provisional.pairWith(() -> {
            line.insertRun(graceIndex + 1, List.of(host));

            return host;
        }));

        // From the grace note, because the lyrics of the edited line can move the grace note too.
        var committed = layOut(line);
        var committedGapSs = committed.getElementXSs(host) - committed.getElementXSs(grace);

        assertThat(insertion.xSs() - layoutBefore.getElementXSs(grace))
            .isCloseTo(committedGapSs, within(TOLERANCE_SS));
    }

    /**
     * @param line     the line before the insertion, in the notation of {@link LineStartNotation}
     * @param inserted the compact notation of the inserted element
     */
    private record ShiftCase(String description, String line, int index, String inserted) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ShiftCase> shiftCases() {
        return Stream.of(
            new ShiftCase("a note between two notes", "N N", INSERTION_INDEX, "N"),
            new ShiftCase("a rest between two wide syllables",
                "*N=" + LONG_SYLLABLE + " N=" + LONG_SYLLABLE, INSERTION_INDEX, "R"),
            new ShiftCase("a rest before the opening of the song, which takes the line start",
                "*N=a N", 0, "R"),
            new ShiftCase("a rest behind the barline of a line start, which takes the line start",
                "*N=a N=b | *N=c N=d", 3, "R"),
            new ShiftCase("a second breath mark in front of a line start at a rest, whose syllable then gets a barline",
                "*N=a N=b | *R B R N=c N=d", 6, "B"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shiftCases")
    void testTheNextElementOfTheLineBehindAnInsertedOneMovesByTheShift(ShiftCase testCase) {
        var line = LineStartNotation.song(testCase.line()).getLine(0);
        var next = line.getElement(testCase.index());
        var nextXSsBefore = layOut(line).getElementXSs(next);
        var inserted = LineStartNotation.elements(testCase.inserted());

        var insertion = InsertionPlacement.of(layOut(line), testCase.index(), inserted.getFirst());
        line.getSong().withModification(() -> line.insertRun(testCase.index(), inserted));

        assertThat(nextXSsBefore + insertion.shiftForSubsequentElementsSs())
            .isCloseTo(layOut(line).getElementXSs(next), within(TOLERANCE_SS));
    }

    @Test
    void testANoteIsAcceptedOnALineWithLyricsExactlyWhereTheLineItLeavesFits() {
        assertAcceptedExactlyWhereTheLineLeftFits(fineLineWidths(), fillerCount -> {
            var songBefore = songWithTwoWideSyllables(fillerCount);
            var songLeft = songWithTwoWideSyllables(fillerCount);
            var lineBefore = songBefore.getLine(0);
            var lineLeft = songLeft.getLine(0);
            songLeft.withModification(() -> lineLeft.insertRun(INSERTION_INDEX, List.of(crotchet())));

            var insertion = InsertionPlacement.of(layOut(lineBefore), INSERTION_INDEX, crotchet());

            return new EditOutcome(insertion.fits(), committedLineFits(lineLeft));
        });
    }

    /** One line: two notes with a long word each, then the fillers. */
    private static Song songWithTwoWideSyllables(int fillerCount) {
        return buildSong(line -> {
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            fillers(fillerCount).forEach(line::append);
        });
    }
}
