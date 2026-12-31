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

import java.awt.geom.Rectangle2D;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.LineStartNotation;
import songscribe.dom.NoteElement;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.Stem;
import songscribe.engraving.Staff;
import songscribe.font.TextMeasurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.NullGuards.assertNonNull;
import static songscribe.dom.SongFactory.MID_LINE_KEY_CHANGE_INDEX;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.singleBarline;

class LayoutResultTest extends UnitTest {

    /** A note, and how far from its origin the far edge of a mark it carries lies. */
    private record MarkedNoteCase(
        String description, Supplier<NoteElement> note, ToDoubleFunction<NoteElement> markFarEdgeXSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MarkedNoteCase> markedNoteCases() {
        return Stream.of(
            new MarkedNoteCase(
                "a note with a sharp",
                () -> note(0, Accidental.SHARP),
                NoteGeometry::inkLeftSs),
            new MarkedNoteCase(
                "an unbeamed quaver with its stem up",
                () -> quaver(0, new Stem.Forced(Direction.UP)),
                note -> {
                    var flagBoxSs = StemGeometry.flagBBoxLocalSs(note, Beaming.UNBEAMED);

                    assertThat(flagBoxSs).as("the note has a flag").isNotNull();

                    return flagBoxSs.rightSs();
                }),
            new MarkedNoteCase(
                "a dotted note with no flag",
                () -> noteOfType(ElementType.CROTCHET, 0, Stem.AUTO, Dots.ONE),
                note -> DotGeometry.dotsRightExtentSs(note, Beaming.UNBEAMED)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markedNoteCases")
    void testTheRectangleOfANoteCoversItsNoteheadAndNotItsMark(MarkedNoteCase noteCase) {
        var note = noteCase.note().get();
        var layout = LineLayouts.layOut(buildSong(draft -> draft.append(note)).getLine(0));
        var rect = layout.elementHitRectSs(note);
        var noteheadLeftXSs = layout.getElementXSs(note);
        var noteheadHalfWidthSs = note.getGlyphWidthSs() / 2;
        var noteheadCenterXSs = noteheadLeftXSs + noteheadHalfWidthSs;
        var markFarEdgeXSs = noteheadLeftXSs + noteCase.markFarEdgeXSs().applyAsDouble(note);
        // The rectangle and the notehead share a center, so one distance from it places the mark against both.
        var markReachSs = Math.abs(markFarEdgeXSs - noteheadCenterXSs);

        assertThat(markReachSs).as("the mark reaches past the notehead").isGreaterThan(noteheadHalfWidthSs);
        assertThat(rect.getCenterX()).isCloseTo(noteheadCenterXSs, within(LineLayouts.TOLERANCE_SS));
        assertThat(markReachSs).as("the mark reaches past the rectangle").isGreaterThan(rect.getWidth() / 2);
    }

    /**
     * An element that starts a line of the lyric text, on a line whose first element holds a syllable.
     *
     * @param song      its first line holds the element
     * @param index     the index of the element
     * @param centerXSs where the center of its mark is
     */
    private record LineStartMarkCase(
        String description, Supplier<Song> song, int index, ToDoubleBiFunction<LayoutResult, StaffElement> centerXSs) {

        /**
         * @param leftEdgeXSs the left edge of what stands at the note in the lyric row, or of the notehead
         *                    when nothing does
         */
        static LineStartMarkCase onNote(
            String description, Supplier<Song> song, int index,
            ToDoubleBiFunction<LayoutResult, StaffElement> leftEdgeXSs) {

            return new LineStartMarkCase(description, song, index, (layout, note) ->
                leftEdgeXSs.applyAsDouble(layout, note) - LineStartMarkLayout.CENTER_LEFT_OF_CONTENT_SS);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LineStartMarkCase> lineStartMarkCases() {
        ToDoubleBiFunction<LayoutResult, StaffElement> placeholderLeft =
            (layout, note) -> assertNonNull(layout.getLyricPlaceholder(note)).xSs();

        return Stream.of(
            LineStartMarkCase.onNote("a note with a syllable that reaches farther left than the notehead",
                () -> LineStartNotation.song("*N=" + LineLayouts.LONG_SYLLABLE + " N"), 0,
                (layout, note) -> assertNonNull(layout.getLyricBox(note)).xSs()),
            LineStartMarkCase.onNote("a note that misses a syllable",
                () -> LineStartNotation.song("*N=a N=b | *N N=c"), 3, placeholderLeft),
            LineStartMarkCase.onNote("a note that a tie reaches, which misses no syllable",
                () -> buildSong(draft -> {
                    LineStartNotation.elements("*N=a *N").forEach(draft::append);
                    draft.line().addTie((NoteElement) draft.line().getElement(0));
                }), 1,
                LayoutResult::getElementXSs),
            new LineStartMarkCase("a rest",
                () -> LineStartNotation.song("*N=a N=b | *R N=c N=d"), 3,
                (layout, rest) -> layout.getElementXSs(rest) + rest.getGlyphWidthSs() / 2));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineStartMarkCases")
    void testTheMarkOfALineStartStandsLeftOfWhatIsAtANoteOrUnderARestAndIsAsTallAsTheLyricRow(
        LineStartMarkCase testCase
    ) {
        var line = testCase.song().get().getLine(0);
        var element = line.getElement(testCase.index());
        var layout = LineLayouts.layOut(line);
        var lyricRow = layout.lyricBoxRectSs(assertNonNull(layout.getLyricBox(line.getElement(0))));

        var mark = layout.getLineStartMark(element);

        assertThat(mark).isNotNull();
        assertThat(mark.centerXSs())
            .isCloseTo(testCase.centerXSs().applyAsDouble(layout, element), within(LineLayouts.TOLERANCE_SS));

        // The row is measured from the middle staff line, and the mark from the top of the line.
        assertThat(mark.topYSs() - layout.paintAboveMidlineSs())
            .isCloseTo(lyricRow.getMinY(), within(LineLayouts.TOLERANCE_SS));
        assertThat(mark.bottomYSs() - layout.paintAboveMidlineSs())
            .isCloseTo(lyricRow.getMaxY(), within(LineLayouts.TOLERANCE_SS));
    }

    @Test
    void testOnlyTheMusicalStartOfALineHasAMark() {
        var line = LineStartNotation.song("*N=a N=b R | *R N=c N |").getLine(0);
        var layout = LineLayouts.layOut(line);

        assertThat(IntStream.range(0, line.elementCount())
            .filter(index -> layout.getLineStartMark(line.getElement(index)) != null))
            .containsExactly(0, 4);
    }

    /** Lines whose marked element is a rest that starts a line of the lyrics, in {@link LineStartNotation}. */
    static Stream<String> linesWithAStartingRest() {
        var wide = LineLayouts.LONG_SYLLABLE;

        return Stream.of(
            "^*R N=" + wide + " N=b",
            "*N=a N=" + wide + " | ^*R N=" + wide + " N=d",
            "*N=a N=" + wide + " | ^*R R N=" + wide + " N=d",
            "*N=a N | ^*R N N=d",
            "*N=a N=b- | ^*R N N=d",
            "*N=a N=" + wide + "- | ^*R N N=d");
    }

    @ParameterizedTest
    @MethodSource("linesWithAStartingRest")
    void testNothingInTheLyricRowMeetsTheMarkUnderAStartingRest(String notation) {
        var line = LineStartNotation.song(notation).getLine(0);
        var restIndex = LineStartNotation.marked(notation).elementIndex();
        var layout = LineLayouts.layOut(line);
        var mark = assertNonNull(layout.getLineStartMark(line.getElement(restIndex)));
        var markLeftXSs = mark.centerXSs() - LineStartMarkLayout.THICKNESS_SS / 2;
        var markRightXSs = mark.centerXSs() + LineStartMarkLayout.THICKNESS_SS / 2;
        var firstNoteBehindRest = line.getElement(assertNonNull(line.lyricStartOf(restIndex)));

        var textExtents = line.getElements().stream()
            .flatMap(element -> Stream.of(layout.getLyricBox(element), layout.getLyricPlaceholder(element))
                .filter(Objects::nonNull))
            .map(box -> new Footprint(box.xSs(), box.widthSs()));
        var connectorExtents = layout.getLyricConnectors().stream().map(LyricConnectorLayout::extent);
        // What the renderer draws in place of the hyphen while the lyric editor is open on the note.
        var hyphensToOpenEditor = layout.getLyricConnectors().stream()
            .filter(connector -> connector.kind() == LyricConnectorLayout.Kind.DANGLING_HYPHEN)
            .map(hyphen -> Footprint.spanning(
                hyphen.extent().xSs(),
                assertNonNull(layout.hyphenEndTowardXSs(hyphen, firstNoteBehindRest))));

        assertThat(Stream.of(textExtents, connectorExtents, hyphensToOpenEditor).flatMap(extents -> extents))
            .isNotEmpty()
            .allSatisfy(extent -> assertThat(extent.rightXSs() <= markLeftXSs || extent.xSs() >= markRightXSs)
                .as("%s is clear of the mark from %s to %s", extent, markLeftXSs, markRightXSs)
                .isTrue());
    }

    /**
     * @param notation        a line whose marked element is the bar of a line start
     * @param iconPlaceInBar where the icons are centered, as a fraction of the width of the bar
     */
    private record LyricLineBarCase(String notation, double iconPlaceInBar) {

        private static final double LEADING_EDGE = 0;
        private static final double CENTER = 0.5;
        private static final double TRAILING_EDGE = 1;

        @Override
        public String toString() {
            return notation;
        }
    }

    static Stream<LyricLineBarCase> lyricLineBarCases() {
        return Stream.of(
            new LyricLineBarCase("*N=a N=b ^| *N=c N=d", LyricLineBarCase.CENTER),
            new LyricLineBarCase("*N=a N=b ^|| *N=c N=d", LyricLineBarCase.CENTER),
            new LyricLineBarCase("*N=a N=b ^|: *N=c N=d", LyricLineBarCase.LEADING_EDGE),
            new LyricLineBarCase("*N=a N=b ^:| *N=c N=d", LyricLineBarCase.TRAILING_EDGE),
            new LyricLineBarCase("*N=a N=b ^:|: *N=c N=d", LyricLineBarCase.CENTER),
            new LyricLineBarCase("*N=a N=b ^| K:TWO_FLATS *N=c N=d", LyricLineBarCase.CENTER),
            new LyricLineBarCase("*N=a N=b ^| *R N=c N=d", LyricLineBarCase.CENTER),
            new LyricLineBarCase("*N=a N=b | N=c N=d ^| *N=e N=f", LyricLineBarCase.CENTER));
    }

    /** The extent of the marks of {@code icon}, drawn where it says for {@code iconCenterXSs}. */
    private static Rectangle2D inkSs(LyricLineBarIcon icon, double iconCenterXSs) {
        var ink = TextMeasurement.inkBounds(icon.glyph(), LyricLineBarIcon.FONT);
        var originSs = icon.originSs(iconCenterXSs);

        return new Rectangle2D.Double(
            originSs.getX() + ink.leftBearing(), originSs.getY() - ink.aboveBaseline(), ink.width(), ink.height());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricLineBarCases")
    void testOnlyTheBarOfALineStartHasIconsAndTheyStandAtItsPlaceAboveAndBelowTheStaff(LyricLineBarCase testCase) {
        var notation = testCase.notation();
        var line = LineStartNotation.song(notation).getLine(0);
        var barIndex = LineStartNotation.marked(notation).elementIndex();
        var bar = line.getElement(barIndex);
        var layout = LineLayouts.layOut(line);
        var expectedXSs = layout.getElementXSs(bar) + testCase.iconPlaceInBar() * bar.getGlyphWidthSs();
        var iconCenterXSs = assertNonNull(layout.lyricLineBarIconCenterXSs(barIndex));
        var inks = LyricLineBarIcon.ALL.stream().map(icon -> inkSs(icon, iconCenterXSs)).toList();

        assertThat(iconCenterXSs).isCloseTo(expectedXSs, within(LineLayouts.TOLERANCE_SS));
        assertThat(inks).allSatisfy(ink ->
            assertThat(ink.getCenterX()).isCloseTo(iconCenterXSs, within(LineLayouts.TOLERANCE_SS)));
        assertThat(inks).satisfiesExactlyInAnyOrder(
            above -> assertThat(above.getMaxY()).isLessThan(-Staff.STAFF_HALF_SS),
            below -> assertThat(below.getMinY()).isGreaterThan(Staff.STAFF_HALF_SS));
        assertThat(IntStream.range(0, line.elementCount()).filter(index -> index != barIndex))
            .allSatisfy(index -> assertThat(layout.lyricLineBarIconCenterXSs(index)).isNull());
    }

    @Test
    void testTheRectangleOfAKeyChangeCoversItsWholeSignature() {
        var line = buildSong(draft -> notesAroundKeyChange(draft, Key.SEVEN_FLATS)).getLine(0);
        var keyChange = line.getElement(MID_LINE_KEY_CHANGE_INDEX);
        var layout = LineLayouts.layOut(line);
        var rect = layout.elementHitRectSs(keyChange);

        assertThat(rect.getMinX()).isLessThanOrEqualTo(layout.getElementXSs(keyChange));
        assertThat(rect.getMaxX())
            .isGreaterThanOrEqualTo(layout.getElementXSs(keyChange) + keyChange.getGlyphWidthSs());
    }

    @Test
    void testTheRectangleOfABarlineReachesEquallyFarPastBothOfItsSides() {
        var barline = singleBarline();
        var layout = LineLayouts.layOut(buildSong(draft -> draft.append(barline)).getLine(0));
        var rect = layout.elementHitRectSs(barline);

        assertThat(rect.getWidth()).isGreaterThan(barline.getGlyphWidthSs());
        assertThat(rect.getCenterX())
            .isCloseTo(layout.getElementXSs(barline) + barline.getGlyphWidthSs() / 2, within(LineLayouts.TOLERANCE_SS));
    }
}
