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
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.ElementWrite;
import songscribe.dom.Lyric;
import songscribe.dom.Script;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;

/**
 * A word that continues from the line before onto a first note that holds the word's carrier is
 * drawn as a hyphen from that note's notehead to the next syllable, and onto a first note that holds the
 * word's next syllable as one hyphen cell in front of it; no hyphen enters a line after a word that
 * ended. A glissando is hidden while a grace note waits for its host between its two notes.
 */
class LayoutEngineTest extends UnitTest {

    private static final double TOLERANCE_SS = 0.0001;

    private static final int STAFF_POSITION = 3;

    private static final int GLISSANDO_SOURCE_POSITION = 6;
    private static final int GLISSANDO_TARGET_POSITION = 2;

    /** Far above the first note, so a segment to the grace note would be long enough to draw. */
    private static final int WAITING_GRACE_POSITION = -4;

    /**
     * The second line of a two-line song, laid out.
     *
     * @param description the case, as the test's display name
     * @param firstLine   the elements of the line before
     * @param secondLine  the elements of the line laid out
     * @param hyphenFrom  the note whose notehead the entering hyphen starts at
     * @param hyphenTo    the note whose syllable the entering hyphen ends at
     * @param accidental  whether {@code hyphenFrom} carries an accidental
     */
    private record EnteringHyphenCase(
        String description,
        List<StaffElement> firstLine,
        List<StaffElement> secondLine,
        StaffElement hyphenFrom,
        StaffElement hyphenTo,
        boolean accidental
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<EnteringHyphenCase> enteringHyphenCases() {
        var carried = carrier(Lyric.Carrier.Kind.HYPHEN);
        var landing = syllable("na", SyllableEnd.WORD_END);
        var accidentalCarried = withLyric(
            note(STAFF_POSITION, Accidental.DOUBLE_FLAT), Script.LATIN, new Lyric.Carrier(Lyric.Carrier.Kind.HYPHEN));
        var accidentalLanding = syllable("na", SyllableEnd.WORD_END);

        return Stream.of(
            new EnteringHyphenCase("a word continued onto a first note that holds its carrier",
                List.of(syllable("je", SyllableEnd.CONTINUES)),
                List.of(carried, landing),
                carried, landing, false),
            new EnteringHyphenCase("a word continued onto a first note with an accidental that holds its carrier",
                List.of(syllable("je", SyllableEnd.CONTINUES)),
                List.of(accidentalCarried, accidentalLanding),
                accidentalCarried, accidentalLanding, true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("enteringHyphenCases")
    void testAWordContinuedOntoACarrierOnTheFirstNoteDrawsAHyphenFromItsNotehead(EnteringHyphenCase testCase) {
        var song = songOfLines(testCase.firstLine(), testCase.secondLine());

        var result = layOutSecondLine(song);
        var hyphens = hyphensOf(result);
        var fromColumn = result.requireElementColumn(testCase.hyphenFrom());

        if (testCase.accidental()) {
            assertThat(fromColumn.getLeftEdgeXSs())
                .as("the fixture reaches the case only if the accidental stands left of the notehead")
                .isLessThan(fromColumn.getNoteheadLeftEdgeXSs());
        }

        assertThat(hyphens).as("one hyphen enters the line").hasSize(1);

        var hyphen = hyphens.getFirst();
        var boxes = result.getLyricBoxes(testCase.hyphenTo());

        assertThat(boxes).as("the note the hyphen ends at holds a syllable").hasSize(1);
        assertThat(hyphen.startXSs())
            .as("the hyphen starts at the notehead of the first note")
            .isCloseTo(fromColumn.getNoteheadLeftEdgeXSs(), within(TOLERANCE_SS));
        assertThat(hyphen.endXSs())
            .as("the hyphen ends at the next syllable")
            .isCloseTo(boxes.getFirst().xSs(), within(TOLERANCE_SS));
    }

    @Test
    void testAWordThatEndedOnTheLineBeforeDrawsNoHyphenIntoTheLine() {
        var song = songOfLines(
            List.of(syllable("je", SyllableEnd.WORD_END)),
            List.of(crotchet(), syllable("na", SyllableEnd.WORD_END)));

        var result = layOutSecondLine(song);

        assertThat(hyphensOf(result)).as("no hyphen enters the line").isEmpty();
    }

    @Test
    void testAWordContinuedOntoAFirstNoteThatHoldsItsSyllableDrawsOneHyphenCellInFrontOfIt() {
        var continuation = syllable("na", SyllableEnd.WORD_END);
        var song = songOfLines(List.of(syllable("je", SyllableEnd.CONTINUES)), List.of(continuation, crotchet()));

        var result = layOutSecondLine(song);
        var hyphens = hyphensOf(result);
        var boxes = result.getLyricBoxes(continuation);

        assertThat(hyphens).as("one hyphen enters the line").hasSize(1);
        assertThat(boxes).as("the first note holds the continued syllable").hasSize(1);

        var hyphen = hyphens.getFirst();

        assertThat(hyphen.endXSs())
            .as("the hyphen ends at the continued syllable")
            .isCloseTo(boxes.getFirst().xSs(), within(TOLERANCE_SS));
        assertThat(hyphen.endXSs() - hyphen.startXSs())
            .as("the hyphen spans one hyphen cell")
            .isCloseTo(LineLayouts.LYRIC_MEASUREMENT.metrics().widths().hyphenCellWidthSs(), within(TOLERANCE_SS));
    }

    @Test
    void testAGlissandoIsNotLaidOutWhileAGraceNoteWaitsBetweenItsNotes() {
        var source = note(GLISSANDO_SOURCE_POSITION);
        ElementWrite.writeDetached(source, new ElementWrite.SetSlide(Slide.GLISSANDO));
        var song = songOfLines(List.of(source, note(GLISSANDO_TARGET_POSITION)));
        var line = song.getLine(0);

        assertThat(LineLayouts.layOut(line).getSlideLayout(source))
            .as("before the grace note lands")
            .isInstanceOf(SlideLayout.Glissando.class);

        line.insertProvisionally(1, graceQuaver(WAITING_GRACE_POSITION));

        assertThat(LineLayouts.layOut(line).getSlideLayout(source)).as("while the grace note waits").isNull();
    }

    /** Lays out the first line too, because its layout gives the second line its entering mark. */
    @ParameterizedTest
    @ValueSource(ints = {-10, -8, -6, 6, 8, 10, 12})
    void testATieOnALedgerLineSeatsAsOneOnAnOuterStaffLineWhenItsStemsAreNotOpposed(int staffPosition) {
        var ledger = new StaffPosition(staffPosition);
        var outerLine = new StaffPosition(Integer.signum(staffPosition) * StaffPosition.OUTERMOST_STAFF_LINE_SP);
        var arcSign = Integer.signum(staffPosition);

        assertThat(LayoutEngine.tieSeatSs(ledger, arcSign, false, LayoutEngine.TieStems.NOT_OPPOSED))
            .isEqualTo(LayoutEngine.tieSeatSs(outerLine, arcSign, false, LayoutEngine.TieStems.NOT_OPPOSED));
    }

    @ParameterizedTest
    @ValueSource(ints = {-10, -9, -8, -7, -6, -5, 5, 6, 7, 8, 9, 10, 11, 12})
    void testATieWithOpposedStemsSeatsAtTheHeadBoxEdgeEverywhereBeyondTheStaff(int staffPosition) {
        var arcSign = Integer.signum(staffPosition);

        assertThat(LayoutEngine.tieSeatSs(
            new StaffPosition(staffPosition), arcSign, false, LayoutEngine.TieStems.OPPOSED))
            .isEqualTo(Staff.HALF_SPACE_SS);
    }

    private static LayoutResult layOutSecondLine(Song song) {
        var first = LineLayouts.layOut(song.getLine(0));

        return LineLayouts.layOut(song.getLine(1), first.getLyricMarkIntoNextLine());
    }

    private static List<LyricConnectorLayout> hyphensOf(LayoutResult result) {
        return result.getLyricConnectors().stream()
            .filter(connector -> connector.kind() == LyricConnectorLayout.Kind.HYPHEN)
            .toList();
    }
}
