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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.ElementType.Kind;
import songscribe.dom.SongFactory.LineBuilder;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.loadCompactSong;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.ratioOf;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * What {@link BreathMarkLoadPass#run} promises about a freshly parsed song: every breath mark
 * that does not follow a duration element is removed, a run of consecutive breath marks keeps at
 * most its first, and each line that loses a breath mark is reported once, in line order, before
 * any span that the removal takes.
 */
class BreathMarkLoadPassTest extends UnitTest {

    /** The elements the pass leaves behind, the song's own final barline included. */
    private static final int REMAINING_ELEMENT_COUNT = 8;
    private static final int REMAINING_BREATH_MARK_AFTER_NOTE_INDEX = 3;
    private static final int REMAINING_FIRST_OF_CONSECUTIVE_PAIR_INDEX = 5;
    private static final int FIRST_LOSING_LINE_INDEX = 0;
    private static final int SECOND_LOSING_LINE_INDEX = 2;

    /** A line index of the song under test that holds the breath marks, after zero, one or two lines. */
    @ParameterizedTest(name = "line {0}")
    @ValueSource(ints = {0, 1, 2})
    void testEveryBreathMarkNotFollowingADurationElementIsRemovedAndItsLineReportedOnce(int lineIndex)
        throws RefusedSongException {
        var builders = new LineBuilder[lineIndex + 1];

        for (var i = 0; i < lineIndex; i++) {
            builders[i] = line -> line.append(crotchet());
        }

        builders[lineIndex] = line -> {
            line.append(breathMark());       // leads the line — removed
            line.append(crotchet());
            line.append(singleBarline());
            line.append(breathMark());       // follows a barline — removed
            line.append(crotchet());
            line.append(breathMark());       // follows a note — kept
            line.append(crotchet());
            line.append(breathMark());       // first of a consecutive pair, follows a note — kept
            line.append(breathMark());       // second of the pair, follows a breath mark — removed
            line.append(crotchet());
            line.append(finalDoubleBarline());
        };

        var loaded = SongFactory.loadSong(builders);
        var song = loaded.song();

        assertThat(loaded.report().changes()).containsExactly(removedOn(lineIndex));

        var line = song.getLine(lineIndex);
        assertThat(line.elementCount()).isEqualTo(REMAINING_ELEMENT_COUNT);
        assertThat(line.getElement(REMAINING_BREATH_MARK_AFTER_NOTE_INDEX).getType().isBreathMark()).isTrue();
        assertThat(line.getElement(REMAINING_FIRST_OF_CONSECUTIVE_PAIR_INDEX).getType().isBreathMark()).isTrue();
    }

    /** The kinds a breath mark may follow: a pitched note and a rest. */
    private static final Set<Kind> KINDS_A_BREATH_MARK_MAY_FOLLOW = EnumSet.of(Kind.NOTE, Kind.REST);

    /** One row for every kind, so that a new kind reaches the test. */
    static Stream<Arguments> kindsInFrontOfABreathMark() {
        return Stream.of(Kind.values())
            .map(kind -> Arguments.of(kind, KINDS_A_BREATH_MARK_MAY_FOLLOW.contains(kind)));
    }

    @ParameterizedTest(name = "{0}: kept = {1}")
    @MethodSource("kindsInFrontOfABreathMark")
    void testABreathMarkStaysOnlyAfterAPitchedNoteOrARest(Kind kindInFront, boolean kept)
        throws RefusedSongException {
        var before = elementsEndingWith(kindInFront);
        LineBuilder builder = line -> {
            before.forEach(line::append);
            line.append(breathMark());
            line.append(crotchet());
            line.append(finalDoubleBarline());
        };

        var loaded = SongFactory.loadSong(builder);

        var markIndex = before.size();
        assertThat(loaded.song().getLine(0).getElement(markIndex).getType().isBreathMark()).isEqualTo(kept);
        assertThat(loaded.report().changes())
            .isEqualTo(kept ? List.<ReportedChange>of() : List.of(removedOn(0)));
    }

    /** Elements that end with an element of {@code kind}, a valid start of a line. */
    private static List<StaffElement> elementsEndingWith(Kind kind) {
        return switch (kind) {
            case NOTE -> List.of(crotchet());
            case GRACE_NOTE -> List.of(crotchet(), graceQuaver());
            case REST -> List.of(crotchetRest());
            case BARLINE -> List.of(crotchet(), singleBarline());
            case REPEAT -> List.of(crotchet(), repeatLeft());
            case BREATH_MARK -> List.of(crotchet(), breathMark());
            case KEY_CHANGE -> List.of(crotchet(), singleBarline(), keyChange(Key.ONE_SHARP));
        };
    }

    @Test
    void testEachLineThatLosesABreathMarkIsReportedOnceInLineOrder() throws RefusedSongException {
        LineBuilder losesTwo = line -> {
            line.append(breathMark());       // leads the line — removed
            line.append(crotchet());
            line.append(singleBarline());
            line.append(breathMark());       // follows a barline — removed
            line.append(crotchet());
        };
        LineBuilder losesNone = line -> {
            line.append(crotchet());
            line.append(breathMark());       // follows a note — kept
        };
        LineBuilder losesOne = line -> {
            line.append(crotchet());
            line.append(singleBarline());
            line.append(breathMark());       // follows a barline — removed
            line.append(crotchet());
            line.append(finalDoubleBarline());
        };

        var loaded = SongFactory.loadSong(losesTwo, losesNone, losesOne);

        assertThat(loaded.report().changes()).containsExactly(
            removedOn(FIRST_LOSING_LINE_INDEX),
            removedOn(SECOND_LOSING_LINE_INDEX)
        );
    }

    /** Two notes, two breath marks and a note: the second breath mark is removed. */
    private static final String TUPLET_AROUND_BREATH_MARKS = "3 3 B B 3";

    /** From the first note of {@link #TUPLET_AROUND_BREATH_MARKS} to its last. */
    private static final ElementRange TUPLET = new ElementRange(0, 4);

    @Test
    void testTheEntryForARemovedBreathMarkPrecedesTheEntryForTheTupletItsRemovalTakes()
        throws RefusedSongException {
        var loaded = loadCompactSong(
            song -> new PendingMarks(
                List.of(new PendingTuplet(
                    MarkEnds.in(song.getLine(FIRST_LOSING_LINE_INDEX), TUPLET), TupletGrade.TRIPLET,
                    ratioOf(TRIPLET_NORMAL_NOTES, NoteValue.QUARTER), UserOffset.NONE)),
                List.of(), List.of(), List.of(), List.of(), List.of()),
            Key.NO_ACCIDENTALS, TUPLET_AROUND_BREATH_MARKS);

        assertThat(loaded.report().changes()).extracting(ReportedChange::heading)
            .containsExactly(ChangeHeading.BREATH_MARKS_REMOVED, ChangeHeading.TUPLETS_REMOVED);
    }

    /** The entry the pass records for line {@code lineIndex} when it loses a breath mark. */
    private static ReportedChange removedOn(int lineIndex) {
        return new ReportedChange(
            ChangeHeading.BREATH_MARKS_REMOVED,
            ChangeReason.General.BREATH_MARK_HOST,
            new LineRange(lineIndex, lineIndex));
    }
}
