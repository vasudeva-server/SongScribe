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
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.Key;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.semiquaver;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.SHORT_SYLLABLE;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.SpringAssertions.assertSameLengths;

/**
 * The lyric lift widens every gap that takes it by its weight times one amount for the whole line, just
 * enough for the syllable that is shortest of room. A line whose syllables fit gets no lift. A lift-exempt
 * gap is not widened and has no say in the lift, and neither has the flag of a note. No strut changes.
 */
class LyricLiftTest extends UnitTest {

    private static final int BEAMED_NOTES = 4;

    /** On the middle line, so that the direction of its stem alone decides what the note's flag reaches. */
    private static final int FLAGGED_STAFF_POSITION = 0;

    private enum LineRoom {
        SHORT_OF_ROOM,
        SYLLABLES_FIT
    }

    /** @param room whether a gap that takes the lift is shorter at rest than its lyrics need */
    private record LiftCase(String description, LineRoom room, Song song) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LiftCase> liftCases() {
        var beamed = buildSong(line -> IntStream.range(0, BEAMED_NOTES).forEach(
            index -> line.append(sung(semiquaver(), index == 1 ? LONG_SYLLABLE : SHORT_SYLLABLE))));
        addInEdit(beamed, () -> beamOver(beamed.getLine(0), new ElementRange(0, BEAMED_NOTES - 1)));

        return Stream.of(
            new LiftCase("only short syllables", LineRoom.SYLLABLES_FIT, buildSong(line -> {
                line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
            })),
            new LiftCase("one long syllable among short ones", LineRoom.SHORT_OF_ROOM, buildSong(line -> {
                line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
                line.append(crotchet());
            })),
            new LiftCase("flagged notes", LineRoom.SHORT_OF_ROOM, buildSong(line -> {
                line.append(sung(quaver(), LONG_SYLLABLE));
                line.append(sung(quaver(), LONG_SYLLABLE));
                line.append(sung(quaver(), SHORT_SYLLABLE));
            })),
            new LiftCase("beamed notes, whose gaps weigh less", LineRoom.SHORT_OF_ROOM, beamed),
            new LiftCase("a long syllable on a grace note with no glissando", LineRoom.SHORT_OF_ROOM,
                songWithLongSyllablesOnAGraceNoteAndItsHost()),
            new LiftCase("a paired grace note", LineRoom.SHORT_OF_ROOM, buildSong(line -> {
                line.append(pairedGrace(new Lyric.Syllable(text(LONG_SYLLABLE), SyllableEnd.WORD_END)));
                line.append(crotchet());
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            })),
            new LiftCase("a key change behind its barline", LineRoom.SHORT_OF_ROOM, buildSong(line -> {
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(singleBarline());
                line.append(keyChange(Key.TWO_SHARPS));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            })));
    }

    private static NoteElement sung(NoteElement note, String syllable) {
        return withLyric(note, Script.LATIN, new Lyric.Syllable(text(syllable), SyllableEnd.WORD_END));
    }

    /** The first gap is lift-exempt, and its two syllables need more room than those of any other gap. */
    private static Song songWithLongSyllablesOnAGraceNoteAndItsHost() {
        return buildSong(line -> {
            line.append(sung(graceQuaver(), LONG_SYLLABLE));
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
        });
    }

    /** One gap of a line, before and after the lift. */
    private record LiftedGap(int index, ColumnGap gap, Spring before, Spring after) {

        boolean takesTheLift() {
            return !before.liftExempt();
        }

        double requirementSs() {
            return gap.lyricRequirementSs();
        }

        boolean isShortOfRoom() {
            return requirementSs() > before.restSs();
        }

        boolean isExactlyAsLongAsItsRequirement() {
            return Math.abs(after.restSs() - requirementSs()) <= TOLERANCE_SS;
        }

        double growthForItsWeightSs() {
            return (after.restSs() - before.restSs()) / before.weight();
        }

        @Override
        public String toString() {
            return "gap " + index;
        }
    }

    private static List<LiftedGap> liftedGaps(Song song) {
        var columns = LineLayouts.columnsOf(song.getLine(0)).columns();
        var sprungGaps = SprungGap.inLineOrder(columns, song.getLineRest());
        var lifted = LyricLift.applyLyricLift(sprungGaps);

        assertThat(lifted).extracting(SprungGap::gap)
            .containsExactlyElementsOf(sprungGaps.stream().map(SprungGap::gap).toList());

        return IntStream.range(0, sprungGaps.size())
            .mapToObj(i -> new LiftedGap(
                i, sprungGaps.get(i).gap(), sprungGaps.get(i).spring(), lifted.get(i).spring()))
            .toList();
    }

    private static List<LiftedGap> gapsThatTakeTheLift(List<LiftedGap> gaps) {
        return gaps.stream().filter(LiftedGap::takesTheLift).toList();
    }

    /** The lift of a line, which must hold a gap that the lift leaves longer than its requirement. */
    private static double liftSs(List<LiftedGap> gaps) {
        return gapsThatTakeTheLift(gaps).stream()
            .filter(gap -> !gap.isExactlyAsLongAsItsRequirement())
            .mapToDouble(LiftedGap::growthForItsWeightSs)
            .findFirst()
            .orElseThrow();
    }

    private static void assertLineRoom(LineRoom room, List<LiftedGap> liftableGaps) {
        assertThat(liftableGaps.stream().anyMatch(LiftedGap::isShortOfRoom))
            .as("the fixture reaches the case only if the line has a gap that is short of room or has none")
            .isEqualTo(room == LineRoom.SHORT_OF_ROOM);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("liftCases")
    void testEveryGapThatTakesTheLiftHoldsItsLyricsAndSharesOneLift(LiftCase testCase) {
        var liftableGaps = gapsThatTakeTheLift(liftedGaps(testCase.song()));
        assertLineRoom(testCase.room(), liftableGaps);

        assertThat(liftableGaps).allSatisfy(gap ->
            assertThat(gap.after().restSs()).isGreaterThanOrEqualTo(gap.requirementSs() - TOLERANCE_SS));

        var longerGaps = liftableGaps.stream().filter(gap -> !gap.isExactlyAsLongAsItsRequirement()).toList();

        // With no such gap, no growth shows what the lift is.
        if (longerGaps.isEmpty()) {
            return;
        }

        var liftSs = longerGaps.getFirst().growthForItsWeightSs();

        assertThat(longerGaps).allSatisfy(gap ->
            assertThat(gap.growthForItsWeightSs()).isCloseTo(liftSs, within(TOLERANCE_SS)));
        assertThat(liftableGaps).allSatisfy(gap ->
            assertThat(gap.growthForItsWeightSs()).isGreaterThanOrEqualTo(liftSs - TOLERANCE_SS));
    }

    static Stream<LiftCase> casesShortOfRoomWithNoFlag() {
        return liftCases()
            .filter(testCase -> testCase.room() == LineRoom.SHORT_OF_ROOM)
            .filter(testCase -> gapsThatTakeTheLift(liftedGaps(testCase.song())).stream()
                .allMatch(gap -> gap.gap().prev().getFlagExtentSs() <= TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casesShortOfRoomWithNoFlag")
    void testTheLiftIsNoMoreThanTheGapThatIsShortestOfRoomNeeds(LiftCase testCase) {
        assertThat(gapsThatTakeTheLift(liftedGaps(testCase.song())))
            .anyMatch(LiftedGap::isExactlyAsLongAsItsRequirement);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("liftCases")
    void testTheLiftChangesNoStrutAndNoLiftExemptGap(LiftCase testCase) {
        for (var gap : liftedGaps(testCase.song())) {
            assertThat(gap.after().strutSs()).as("the strut of %s", gap).isEqualTo(gap.before().strutSs());

            if (!gap.takesTheLift()) {
                assertSameLengths(gap.after(), gap.before(), gap.toString());
            }
        }
    }

    static Stream<LiftCase> casesWhoseSyllablesFit() {
        return liftCases().filter(testCase -> testCase.room() == LineRoom.SYLLABLES_FIT);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casesWhoseSyllablesFit")
    void testALineWhoseSyllablesFitIsLeftAlone(LiftCase testCase) {
        assertThat(liftedGaps(testCase.song())).allSatisfy(gap ->
            assertThat(gap.after().restSs()).isEqualTo(gap.before().restSs()));
    }

    @Test
    void testALiftExemptGapHasNoSayInTheLift() {
        var gaps = liftedGaps(songWithLongSyllablesOnAGraceNoteAndItsHost());
        var exemptGap = gaps.getFirst();

        assertThat(exemptGap.takesTheLift()).as("whether the first gap takes the lift").isFalse();
        assertThat(exemptGap.requirementSs() - exemptGap.before().restSs())
            .as("how far the lift-exempt gap is short of room")
            .isGreaterThan(liftSs(gaps) + TOLERANCE_SS);
    }

    @Test
    void testTheStemDirectionOfAFlaggedNoteDoesNotChangeTheLift() {
        var stemUp = liftedGaps(songWithFlaggedNote(Direction.UP));
        var stemDown = liftedGaps(songWithFlaggedNote(Direction.DOWN));

        assertThat(flagExtentSs(stemUp))
            .as("the fixture reaches the case only if the flag reaches farther on one of the two stems")
            .isGreaterThan(flagExtentSs(stemDown) + TOLERANCE_SS);
        assertThat(liftSs(gapsAfterTheFlaggedNote(stemUp)))
            .as("the lift")
            .isPositive()
            .isCloseTo(liftSs(gapsAfterTheFlaggedNote(stemDown)), within(TOLERANCE_SS));
    }

    /** A line whose first note is flagged, with the gap that is shortest of room behind it. */
    private static Song songWithFlaggedNote(Direction stemDirection) {
        return buildSong(line -> {
            line.append(sung(quaver(FLAGGED_STAFF_POSITION, new Stem.Forced(stemDirection)), LONG_SYLLABLE));
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
        });
    }

    private static double flagExtentSs(List<LiftedGap> gaps) {
        return gaps.getFirst().gap().prev().getFlagExtentSs();
    }

    private static List<LiftedGap> gapsAfterTheFlaggedNote(List<LiftedGap> gaps) {
        return gaps.subList(1, gaps.size());
    }
}
