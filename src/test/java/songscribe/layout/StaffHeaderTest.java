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

import java.awt.Font;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.Script;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.SANS_SERIF_MEASUREMENT;
import static songscribe.layout.LineLayouts.SYLLABLE_WIDER_THAN_A_PAIR;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.fittedLines;
import static songscribe.layout.LineLayouts.layOut;

/**
 * A line's first note keeps the first-note gap before its ink, its accidental included, and its syllable
 * keeps its clearance from the header. The note stands no farther right than those two require, so
 * removing the accidental or the syllable never moves it right. The "?" of a missing lyric asks for no
 * clearance.
 */
class StaffHeaderTest extends UnitTest {

    /**
     * Narrower than a notehead, which the test checks, so it reaches less far left than the note's
     * ink. The first-note gap is far wider than the syllable's clearance from the header, so the
     * gap decides where the note goes.
     */
    private static final String SYLLABLE_NARROWER_THAN_A_NOTEHEAD = "i";

    private static final int STAFF_POSITION = 3;

    /** So large that a "?" is wider than the first-note gap leaves room for, which the test checks. */
    private static final int HUGE_LYRICS_FONT_SIZE = 240;

    /**
     * A line's first note, after a header with or without a key signature.
     *
     * @param description      the case, which doubles as the parameterized display name
     * @param key              the line's key, which decides the header's shape
     * @param accidental       the accidental the note carries, or {@code null} for none
     * @param syllable         the note's syllable, or {@code null} for none
     * @param syllableDecides  whether the syllable's clearance, rather than the first-note gap,
     *                         decides where the note goes
     */
    private record FirstNoteCase(
        String description,
        Key key,
        @Nullable Accidental accidental,
        @Nullable String syllable,
        boolean syllableDecides
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<FirstNoteCase> firstNoteCases() {
        return LineLayouts.headerKeys().flatMap(key -> Stream.of(
            new FirstNoteCase("a bare note after " + key, key, null, null, false),
            new FirstNoteCase("an accidental after " + key, key, Accidental.DOUBLE_FLAT, null, false),
            new FirstNoteCase("a short syllable under a bare note after " + key,
                key, null, SYLLABLE_NARROWER_THAN_A_NOTEHEAD, false),
            new FirstNoteCase("a short syllable under an accidental after " + key,
                key, Accidental.DOUBLE_FLAT, SYLLABLE_NARROWER_THAN_A_NOTEHEAD, false),
            new FirstNoteCase("a long syllable under a bare note after " + key, key, null, LONG_SYLLABLE, true),
            new FirstNoteCase("a long syllable under an accidental after " + key,
                key, Accidental.DOUBLE_FLAT, LONG_SYLLABLE, true)
        ));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("firstNoteCases")
    void testTheFirstNoteKeepsTheGapToItsInkAndItsSyllableKeepsItsClearance(FirstNoteCase testCase) {
        var layout = layOut(
            lineWithFirstNote(testCase.key(), testCase.accidental(), testCase.syllable()),
            SANS_SERIF_MEASUREMENT);
        var columns = layout.lineColumns().columns();
        var column = columns.getFirst();
        var header = new StaffHeader(testCase.key());
        var firstXSs = header.firstColumnXSs(columns);
        var gapEndXSs = header.firstInkXSs();
        var inkLeftXSs = firstXSs + column.getLeftExtentSs();

        assertThat(inkLeftXSs)
            .as("the note's ink, its accidental included, keeps the first-note gap")
            .isGreaterThanOrEqualTo(gapEndXSs - TOLERANCE_SS);

        if (testCase.syllable() != null) {
            var syllableBox = layout.getLyricBox(column.getElement());
            assertThat(syllableBox).as("the box of the syllable").isNotNull();
            var syllableXSs = firstXSs + offsetSs(syllableBox, column);
            var syllableLimitXSs = header.firstSyllableLimitXSs();

            assertThat(syllableXSs)
                .as("the syllable keeps its clearance from the header")
                .isGreaterThanOrEqualTo(syllableLimitXSs - TOLERANCE_SS);

            if (testCase.syllableDecides()) {
                assertThat(syllableXSs)
                    .as("a note the syllable moves moves only as far as the syllable needs")
                    .isCloseTo(syllableLimitXSs, within(TOLERANCE_SS));
                return;
            }

            assertThat(syllableBox.widthSs())
                .as("the fixture reaches the case only if the syllable is narrower than the notehead")
                .isLessThan(column.getNoteheadWidthSs());
        }

        assertThat(inkLeftXSs)
            .as("a note the syllable does not move has exactly the first-note gap before its ink")
            .isCloseTo(gapEndXSs, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#headerKeys")
    void testASyllableWiderThanAPairThatTheGapKeepsClearDoesNotMoveTheFirstNote(Key key) {
        var header = new StaffHeader(key);
        var syllableLimitXSs = header.firstSyllableLimitXSs();
        var fittedLines = fittedLines(
            fillerCount -> buildSong(
                line -> {
                    line.line().setKey(key);
                    line.append(pairedGrace(
                        new Lyric.Syllable(text(SYLLABLE_WIDER_THAN_A_PAIR), SyllableEnd.WORD_END)));
                    line.append(crotchet());
                    LineLayouts.fillers(fillerCount).forEach(line::append);
                },
                line -> line.append(crotchet())),
            SANS_SERIF_MEASUREMENT);

        for (var fitted : fittedLines) {
            var columns = fitted.columns();
            var grace = columns.getFirst();
            var host = columns.get(1);
            var box = fitted.layout().getLyricBox(grace.getElement());
            assertThat(box)
                .as("the box of the syllable at a line width of %s", fitted.lineWidthSs())
                .isNotNull();
            var firstXSs = header.firstColumnXSs(columns);
            var graceCenterXSs = firstXSs + grace.getNoteheadCenterXSs() - grace.getXSs();

            assertThat(box.widthSs())
                .as("the fixture reaches the case only if the syllable is wider than the pair")
                .isGreaterThan(host.getNoteheadRightEdgeXSs() - grace.getXSs());
            assertThat(graceCenterXSs - box.widthSs() / 2)
                .as("the fixture reaches the case only if the syllable centered on the grace note is not clear")
                .isLessThan(syllableLimitXSs);
            assertThat(firstXSs + offsetSs(box, grace))
                .as("the syllable keeps its clearance from the header at a line width of %s", fitted.lineWidthSs())
                .isGreaterThanOrEqualTo(syllableLimitXSs - TOLERANCE_SS);
            assertThat(firstXSs + grace.getLeftExtentSs())
                .as("the note has exactly the first-note gap before its ink")
                .isCloseTo(header.firstInkXSs(), within(TOLERANCE_SS));
        }
    }

    static Stream<String> firstSyllables() {
        return Stream.of(SYLLABLE_NARROWER_THAN_A_NOTEHEAD, LONG_SYLLABLE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("firstSyllables")
    void testRemovingTheAccidentalOrTheSyllableNeverMovesTheFirstNoteRight(String syllable) {
        var bothXSs = firstColumnXSs(Accidental.DOUBLE_FLAT, syllable);

        assertThat(firstColumnXSs(null, syllable))
            .as("the note without its accidental")
            .isLessThanOrEqualTo(bothXSs + TOLERANCE_SS);
        assertThat(firstColumnXSs(Accidental.DOUBLE_FLAT, null))
            .as("the note without its syllable")
            .isLessThanOrEqualTo(bothXSs + TOLERANCE_SS);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#headerKeys")
    void testAMissingLyricWiderThanTheGapLeavesRoomForDoesNotMoveTheFirstNote(Key key) {
        var hugeFont = new Font(Font.SANS_SERIF, Font.PLAIN, HUGE_LYRICS_FONT_SIZE);
        var layout = layOut(
            lineWithFirstNote(key, null, null),
            LyricMeasurement.of(hugeFont, Script.LATIN));
        var columns = layout.lineColumns().columns();
        var column = columns.getFirst();
        var header = new StaffHeader(key);
        var firstXSs = header.firstColumnXSs(columns);
        var placeholder = layout.getLyricPlaceholder(column.getElement());

        assertThat(placeholder).as("the box of the \"?\"").isNotNull();

        assertThat(firstXSs + offsetSs(placeholder, column))
            .as("the fixture reaches the case only if the \"?\" starts left of where a syllable may")
            .isLessThan(header.firstSyllableLimitXSs());
        assertThat(firstXSs + column.getLeftExtentSs())
            .as("the note has exactly the first-note gap before its ink")
            .isCloseTo(header.firstInkXSs(), within(TOLERANCE_SS));
    }

    /** How far right of the origin of its column the box starts, negative for left. */
    private static double offsetSs(LyricBoxLayout box, ElementColumn column) {
        return box.xSs() - column.getXSs();
    }

    private static double firstColumnXSs(@Nullable Accidental accidental, @Nullable String syllable) {
        var key = Key.TWO_SHARPS;
        var layout = layOut(lineWithFirstNote(key, accidental, syllable), SANS_SERIF_MEASUREMENT);

        return new StaffHeader(key).firstColumnXSs(layout.lineColumns().columns());
    }

    private static Line lineWithFirstNote(Key key, @Nullable Accidental accidental, @Nullable String syllable) {
        var song = buildSong(line -> {
            line.line().setKey(key);
            var first = note(STAFF_POSITION, accidental);

            line.append(syllable == null
                ? first
                : withLyric(first, Script.LATIN, new Lyric.Syllable(text(syllable), SyllableEnd.WORD_END)));
        });

        return song.getLine(0);
    }
}
