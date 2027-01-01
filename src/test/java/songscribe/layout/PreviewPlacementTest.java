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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.LineDraft;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.Stem;
import songscribe.dom.SyllableEnd;
import songscribe.dom.TerminalType;
import songscribe.engraving.StaffPosition;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineNotLastInItsSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.elementOf;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.WIDEST_LINE_WIDTH_SS;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.narrowestSongToFit;

class PreviewPlacementTest extends UnitTest {

    /** Over no element of a line that ends inside the margin. */
    private static final double MOUSE_PAST_THE_LINE_SS = 2 * WIDEST_LINE_WIDTH_SS;

    private static final int APPENDED_POSITION = 3;

    private static final double STORED_OFFSET_SS = 1.5;

    private static final int NOTE_COUNT = 4;

    private static final double LINE_WIDTH_STEP_SS = 0.1;

    /** Makes a "?" far wider than a notehead. */
    private static final float LARGE_LYRIC_FONT_SCALE = 4;

    private static final LyricMeasurement LARGE_LYRICS = largeLyrics();

    private static LyricMeasurement largeLyrics() {
        var font = DocumentFonts.defaultFonts().getFont(FontKey.LYRICS);

        return LyricMeasurement.of(font.deriveFont(font.getSize2D() * LARGE_LYRIC_FONT_SCALE), Script.LATIN);
    }

    /**
     * The types that no edit appends, although {@link Line#canInsertRunAt} does not refuse them. A
     * key change stands only behind a barline and in front of a note, and only the song places its
     * final double barline.
     */
    private static final Set<ElementType> NEVER_APPENDED =
        EnumSet.of(ElementType.KEY_CHANGE, ElementType.FINAL_DOUBLE_BARLINE);

    private record AppendedCase(String description, Supplier<StaffElement> newElement) {
        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<AppendedCase> appendedCases() {
        var line = lineNotLastInItsSong(draft -> draft.append(crotchet()));

        return appendedCasesAt(line, line.effectiveElementCount());
    }

    /** Every type that may be appended to {@code line} at {@code index}, and a note with an accidental. */
    private static Stream<AppendedCase> appendedCasesAt(Line line, int index) {
        var types = Stream.of(ElementType.values())
            .filter(type -> !NEVER_APPENDED.contains(type))
            .filter(type -> line.canInsertRunAt(index, List.of(elementOf(type))))
            .map(type -> new AppendedCase(type.name(), () -> atAppendedPosition(type)));

        return Stream.concat(types, Stream.of(new AppendedCase(
            "CROTCHET with a sharp", () -> note(APPENDED_POSITION, Accidental.SHARP))));
    }

    @ParameterizedTest
    @MethodSource("appendedCases")
    void testAnAppendedElementLandsWhereItsPreviewIs(AppendedCase appendedCase) {
        // The positions of the note in front of the preview reach both stem directions.
        for (var positionBefore = StaffPosition.MIN.value(); positionBefore <= StaffPosition.MAX.value(); positionBefore++) {
            var noteBefore = note(positionBefore);
            var line = lineNotLastInItsSong(draft -> draft.append(noteBefore));

            assertAppendedLandsWherePreviewed(line, appendedCase.newElement().get());
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {-STORED_OFFSET_SS, STORED_OFFSET_SS})
    void testAnElementAppendedAfterANoteWithAStoredOffsetLandsWhereItsPreviewIs(double offsetSs) {
        var noteBefore = crotchet();
        StaffElementFactory.movedSideways(noteBefore, offsetSs);

        assertAppendedLandsWherePreviewed(lineNotLastInItsSong(draft -> draft.append(noteBefore)), crotchet());
    }

    static Stream<Arguments> appendedCasesAtEachLineEnd() {
        return Stream.of(LineEnd.values()).flatMap(lineEnd -> {
            var line = lineEnd.song().getLine(0);

            return appendedCasesAt(line, insertionIndexPastTheLine(line))
                .map(appendedCase -> arguments(lineEnd, appendedCase));
        });
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("appendedCasesAtEachLineEnd")
    void testAnElementAppendedToALineLandsWhereItsPreviewIsHoweverTheLineEnds(
        LineEnd lineEnd, AppendedCase appendedCase) {

        var line = lineEnd.song().getLine(0);
        var index = insertionIndexPastTheLine(line);
        var endingElement = index < line.elementCount() ? line.getElement(index) : null;

        assertAppendedLandsWherePreviewed(line, appendedCase.newElement().get());

        if (endingElement != null) {
            assertThat(LineLayouts.lastElementOf(line)).as("the bar still ends the line").isSameAs(endingElement);
        }
    }

    @Test
    void testAGraceNoteAppendedToALineThatItsLyricsWidenLandsWhereItsPreviewIs() {
        var widenedLine = lineNotLastInItsSong(draft -> {
            draft.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            draft.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            draft.append(crotchet());
        });
        var bareLine = lineNotLastInItsSong(draft -> {
            draft.append(crotchet());
            draft.append(crotchet());
            draft.append(crotchet());
        });
        var appended = graceQuaver(APPENDED_POSITION);

        assertThat(previewGapSs(widenedLine, appended)).isGreaterThan(previewGapSs(bareLine, appended));
        assertAppendedLandsWherePreviewed(widenedLine, appended);
    }

    /** The "?" of the last note is wider than its notehead, so the element after it must give it room. */
    @Test
    void testAnElementAppendedAfterAWideMissingSyllableMarkLandsWhereItsPreviewIs() {
        var line = lineNotLastInItsSong(draft -> draft.append(crotchet()));
        var appended = crotchet();

        assertThat(previewGapSs(line, appended, LARGE_LYRICS))
            .isGreaterThan(previewGapSs(line, appended, LineLayouts.LYRIC_MEASUREMENT));
        assertAppendedLandsWherePreviewed(line, appended, LARGE_LYRICS);
    }

    /** What closes the room after the last element of a line. */
    private enum LineEnd {
        FINAL_BARLINE {
            @Override
            Song song(int fillerCount) {
                return buildSong(draft -> {
                    appendNotes(draft, fillerCount);
                    draft.append(elementOf(ElementType.FINAL_DOUBLE_BARLINE));
                });
            }

            @Override
            double boundarySs(Line line, LayoutResult layout) {
                return layout.getElementXSs(line.getElement(line.effectiveElementCount()));
            }
        },
        STAFF_END {
            @Override
            Song song(int fillerCount) {
                return buildSong(draft -> appendNotes(draft, fillerCount), draft -> {});
            }

            @Override
            double boundarySs(Line line, LayoutResult layout) {
                return line.getSong().getLineWidthSs().value();
            }
        },
        BARLINE_OF_A_CAUTIONARY {
            @Override
            Song song(int fillerCount) {
                return buildSong(draft -> appendNotes(draft, fillerCount), PreviewPlacementTest::changeKey);
            }

            @Override
            double boundarySs(Line line, LayoutResult layout) {
                return LineLayouts.cautionaryBarLineXSs(layout);
            }
        },
        BARLINE_BEFORE_A_CAUTIONARY {
            @Override
            Song song(int fillerCount) {
                return buildSong(
                    draft -> {
                        appendNotes(draft, fillerCount);
                        draft.append(elementOf(ElementType.DOUBLE_BARLINE));
                    },
                    PreviewPlacementTest::changeKey);
            }

            @Override
            double boundarySs(Line line, LayoutResult layout) {
                return layout.getElementXSs(LineLayouts.lastElementOf(line));
            }
        };

        /** A song whose first line ends this way, with the fillers at the start of that line. */
        abstract Song song(int fillerCount);

        Song song() {
            return song(0);
        }

        abstract double boundarySs(Line line, LayoutResult layout);
    }

    private static void changeKey(LineDraft draft) {
        draft.line().setKey(Key.TWO_SHARPS);
    }

    private static void appendNotes(LineDraft draft, int fillerCount) {
        LineLayouts.fillers(fillerCount).forEach(draft::append);

        for (var i = 0; i < NOTE_COUNT; i++) {
            draft.append(crotchet());
        }
    }

    @ParameterizedTest
    @EnumSource(LineEnd.class)
    void testAPreviewThatDoesNotFitIsCenteredInTheRoomAfterTheLastElement(LineEnd lineEnd) {
        var line = narrowestSongToFit(lineEnd::song, 0).getLine(0);
        var boundarySs = lineEnd.boundarySs(line, LineLayouts.layOut(line));

        assertPreviewCenteredInTheRoomAfterTheLastElement(line, crotchet(), boundarySs);
    }

    @Test
    void testAPreviewOfABarThatDoesNotFitBeforeACautionaryIsCenteredInTheRoomToTheEndOfTheStaff() {
        var line = lineTooFullForABarBeforeACautionary(ElementType.DOUBLE_BARLINE);

        assertPreviewCenteredInTheRoomAfterTheLastElement(
            line, elementOf(ElementType.DOUBLE_BARLINE), line.getSong().getLineWidthSs().value());
    }

    /** Fails when {@code preview} fits after the last element of {@code line}, which then holds it. */
    private static void assertPreviewCenteredInTheRoomAfterTheLastElement(
        Line line, StaffElement preview, double boundarySs) {

        var index = insertionIndexPastTheLine(line);
        var layout = LineLayouts.layOut(line);
        var lastElement = line.getElement(index - 1);
        var previewXSs = previewXSs(line, preview, LineLayouts.LYRIC_MEASUREMENT);
        var roomBeforeSs = previewXSs - (layout.getElementXSs(lastElement) + lastElement.getGlyphWidthSs());
        var roomAfterSs = boundarySs - (previewXSs + preview.getGlyphWidthSs());

        assertThat(roomBeforeSs).isCloseTo(roomAfterSs, within(TOLERANCE_SS));
        assertMarkerStandsAt(previewXSs, layout, index, preview);

        line.getSong().withModification(() -> line.insertRun(index, List.of(preview)));

        assertThat(committedLineFits(line)).as("the line fits with %s", preview.getType()).isFalse();
    }

    private static void assertMarkerStandsAt(
        double previewXSs, LayoutResult layout, int index, StaffElement element) {

        assertThat(new PreviewPlacement(layout, element).insertionMarkerXSs(index))
            .as("the insertion marker")
            .isCloseTo(previewXSs, within(TOLERANCE_SS));
    }

    /**
     * A line in front of a cautionary that draws its own barline, at the widest line width where a bar
     * after its last note ends past the end of the staff even with every gap at its narrowest.
     */
    private static Line lineTooFullForABarBeforeACautionary(ElementType barType) {
        var fillerCount = LineLayouts.fewestFillers(
            count -> barEndsPastTheStaff(lineBeforeACautionary(count), barType));
        var lineWidthSs = LineLayouts.legalLineWidths(LINE_WIDTH_STEP_SS)
            .filter(widthSs -> barEndsPastTheStaff(
                atLineWidth(widthSs, () -> lineBeforeACautionary(fillerCount)), barType))
            .max()
            .orElseThrow(() -> new AssertionError("the bar ends inside the staff at every width in the sweep"));

        return atLineWidth(lineWidthSs, () -> lineBeforeACautionary(fillerCount));
    }

    private static Line lineBeforeACautionary(int fillerCount) {
        return LineEnd.BARLINE_OF_A_CAUTIONARY.song(fillerCount).getLine(0);
    }

    /** Puts the bar on {@code line}. */
    private static boolean barEndsPastTheStaff(Line line, ElementType barType) {
        var song = line.getSong();
        var bar = elementOf(barType);
        var index = insertionIndexPastTheLine(line);
        song.withModification(() -> line.insertRun(index, List.of(bar)));

        return LineLayouts.layOut(line).requireElementColumn(bar).getRightEdgeXSs() > song.getLineWidthSs().value();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#linesClosedByABar")
    void testABarThatReplacesTheBarThatClosesALineThatFitsLandsWhereItsPreviewIs(LineLayouts.ClosedLine closedLine) {
        assertThat(replacementsOfTheClosingBar(closedLine.fitting())).isNotEmpty().allSatisfy(type -> {
            var line = closedLine.fitting();
            var layout = LineLayouts.layOut(line);
            var closingIndex = line.elementCount() - 1;

            assertThat(layout.isPinnedAtStaffEnd(line.getElement(closingIndex))).as("the bar is pinned").isTrue();

            var previewXSs = previewXSsAt(layout, lastElementCenterXSs(layout, line), elementOf(type));

            replaceTheClosingBar(line, type);

            var replacement = line.getElement(closingIndex);

            assertThat(replacement.getType()).isEqualTo(type);
            assertThat(previewXSs)
                .as("the preview of %s", type)
                .isCloseTo(LineLayouts.layOut(line).getElementXSs(replacement), within(TOLERANCE_SS));
        });
    }

    /** Every other bar type that the bar that closes {@code line} can become. */
    private static List<ElementType> replacementsOfTheClosingBar(Line line) {
        var closingIndex = line.elementCount() - 1;
        var closingType = line.getElement(closingIndex).getType();
        var types = line.isTerminalAt(closingIndex)
            ? Stream.of(TerminalType.values()).map(TerminalType::elementType)
            : StaffElementFactory.barTypesBeforeTheSongsEnd();

        return types.filter(type -> type != closingType).toList();
    }

    private static void replaceTheClosingBar(Line line, ElementType type) {
        var song = line.getSong();
        var closingIndex = line.elementCount() - 1;

        song.withModification(() -> {
            if (line.isTerminalAt(closingIndex)) {
                var terminalType = type.terminalType();
                assertThat(terminalType).isNotNull();
                song.replaceTerminal(terminalType);
            } else {
                LineLayouts.substitutionAt(line, closingIndex, type).make();
            }
        });
    }

    /** Fails when a pointer at that X is not over the last element. */
    private static double lastElementCenterXSs(LayoutResult layout, Line line) {
        var lastElement = LineLayouts.lastElementOf(line);
        var centerXSs = layout.getElementXSs(lastElement) + lastElement.getGlyphWidthSs() / 2;

        assertThat(new LayoutHitTester(layout).previewSlotAt(centerXSs))
            .as("the pointer is over the last element")
            .isEqualTo(new PreviewSlot.OnElement(line.elementCount() - 1));

        return centerXSs;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#linesClosedByABar")
    void testAPreviewOfABarOverTheBarThatClosesAnOverfullLineIsCenteredOnThatBar(LineLayouts.ClosedLine closedLine) {
        var line = closedLine.overfull();
        var layout = LineLayouts.layOut(line);
        var closingBarCenterSs = lastElementCenterXSs(layout, line);
        var previews = StaffElementFactory.barTypes()
            .map(StaffElementFactory::elementOf)
            .toList();

        assertThat(layout.overflowsStaffWidth()).as("the line is overfull").isTrue();
        assertThat(previews).allSatisfy(preview -> {
            var previewXSs = previewXSsAt(layout, closingBarCenterSs, preview);

            assertThat(previewXSs + preview.getGlyphWidthSs() / 2)
                .as("the center of a preview of %s", preview.getType())
                .isCloseTo(closingBarCenterSs, within(TOLERANCE_SS));
        });
    }

    @Test
    void testAPreviewOnALineThatHoldsOnlyTheBarThatEndsTheSongIsBesideItWhereTheElementLands() {
        var line = buildSong(draft -> draft.append(elementOf(ElementType.FINAL_DOUBLE_BARLINE))).getLine(0);
        var preview = crotchet();

        var previewXSs = new PreviewPlacement(LineLayouts.layOut(line), preview)
            .previewXSs(new PreviewSlot.OnElement(0));
        line.getSong().withModification(() -> line.insertRun(0, List.of(preview)));

        assertThat(previewXSs).isCloseTo(LineLayouts.layOut(line).getElementXSs(preview), within(TOLERANCE_SS));
    }

    /** A line with no element in front of its line-closing bar, if it has one. */
    private record BareLineCase(String description, Supplier<Line> line) {
        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<BareLineCase> bareLineCases() {
        return Stream.of(
            new BareLineCase("no elements", () -> lineNotLastInItsSong(draft -> {})),
            new BareLineCase(
                "only the final double barline",
                () -> buildSong(draft -> draft.append(elementOf(ElementType.FINAL_DOUBLE_BARLINE))).getLine(0)),
            new BareLineCase(
                "only a double barline in front of a cautionary",
                () -> buildSong(
                    draft -> draft.append(crotchet()),
                    draft -> draft.append(elementOf(ElementType.DOUBLE_BARLINE)),
                    PreviewPlacementTest::changeKey).getLine(1)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bareLineCases")
    void testAPreviewBesideTheElementsOfABareLineStandsWhereTheElementLands(BareLineCase bareLineCase) {
        var line = bareLineCase.line().get();
        var preview = crotchet();
        var placement = new PreviewPlacement(LineLayouts.layOut(line), preview);
        var previewXSsByIndex = IntStream.rangeClosed(0, line.elementCount())
            .mapToDouble(index -> placement.previewXSs(new PreviewSlot.Beside(index)))
            .toArray();
        var markerXSsByIndex = IntStream.rangeClosed(0, line.elementCount())
            .mapToDouble(placement::insertionMarkerXSs)
            .toArray();

        line.getSong().withModification(() -> line.insertRun(0, List.of(preview)));

        var landedXSs = LineLayouts.layOut(line).getElementXSs(preview);

        assertThat(previewXSsByIndex)
            .as("the preview at each index")
            .containsOnly(new double[] {landedXSs}, within(TOLERANCE_SS));
        assertThat(markerXSsByIndex)
            .as("the insertion marker at each index")
            .containsOnly(new double[] {landedXSs}, within(TOLERANCE_SS));
    }

    @Test
    void testAPreviewBeforeTheFirstElementStandsLeftOfIt() {
        var line = lineEndingIn(crotchet());
        var layout = LineLayouts.layOut(line);
        var preview = crotchet();

        assertThat(new PreviewPlacement(layout, preview).previewXSs(new PreviewSlot.Beside(0)))
            .isLessThan(layout.getElementXSs(line.getElement(0)));
    }

    @Test
    void testAPreviewBetweenTwoElementsIsCenteredInTheRoomBetweenThem() {
        var line = lineEndingIn(crotchet());
        var layout = LineLayouts.layOut(line);
        var first = line.getElement(0);
        // A width that differs from that of the notes around it.
        var preview = elementOf(ElementType.SEMIBREVE);

        var previewXSs = new PreviewPlacement(layout, preview).previewXSs(new PreviewSlot.Beside(1));
        var roomBeforeSs = previewXSs - (layout.getElementXSs(first) + first.getGlyphWidthSs());
        var roomAfterSs = layout.getElementXSs(line.getElement(1)) - (previewXSs + preview.getGlyphWidthSs());

        assertThat(roomBeforeSs).isCloseTo(roomAfterSs, within(TOLERANCE_SS));
        assertMarkerStandsAt(previewXSs, layout, 1, preview);
    }

    /** Which part of an element a preview over that element shares with it. */
    private enum SharedPart {
        CENTER {
            @Override
            double xSs(double leftXSs, double widthSs) {
                return leftXSs + widthSs / 2;
            }
        },
        RIGHT_EDGE {
            @Override
            double xSs(double leftXSs, double widthSs) {
                return leftXSs + widthSs;
            }
        };

        abstract double xSs(double leftXSs, double widthSs);
    }

    /** The mouse is over the last element of {@code line}. */
    private record HoverCase(String description, Supplier<Line> line, StaffElement preview, SharedPart sharedPart) {
        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<HoverCase> hoverCases() {
        return Stream.of(
            new HoverCase(
                "over a note", () -> lineEndingIn(crotchet()), elementOf(ElementType.SEMIBREVE), SharedPart.CENTER),
            new HoverCase(
                "over a rest", () -> lineEndingIn(crotchetRest()), elementOf(ElementType.SEMIBREVE), SharedPart.CENTER),
            new HoverCase(
                "a note over the final barline",
                () -> LineEnd.FINAL_BARLINE.song().getLine(0), crotchet(), SharedPart.RIGHT_EDGE),
            new HoverCase(
                "a note over a pinned bar in front of a cautionary",
                () -> LineEnd.BARLINE_BEFORE_A_CAUTIONARY.song().getLine(0), crotchet(), SharedPart.CENTER));
    }

    @ParameterizedTest
    @MethodSource("hoverCases")
    void testAPreviewOverAnElementIsPlacedOnThatElement(HoverCase hoverCase) {
        var line = hoverCase.line().get();
        var layout = LineLayouts.layOut(line);
        var hovered = LineLayouts.lastElementOf(line);
        var preview = hoverCase.preview();
        var hoveredWidthSs = hovered.getGlyphWidthSs();
        var previewWidthSs = preview.getGlyphWidthSs();

        assertThat(layout.isPinnedAtStaffEnd(hovered)).as("a bar is pinned").isEqualTo(hovered.getType().isBar());
        assertThat(previewWidthSs)
            .as("the widths differ, so that the centers and the edges cannot both agree")
            .isNotCloseTo(hoveredWidthSs, within(TOLERANCE_SS));

        var previewXSs = previewXSsAt(layout, lastElementCenterXSs(layout, line), preview);
        var sharedPart = hoverCase.sharedPart();

        assertThat(sharedPart.xSs(previewXSs, previewWidthSs))
            .isCloseTo(sharedPart.xSs(layout.getElementXSs(hovered), hoveredWidthSs), within(TOLERANCE_SS));
    }

    private static Line lineEndingIn(StaffElement lastElement) {
        return lineNotLastInItsSong(draft -> {
            draft.append(crotchet());
            draft.append(lastElement);
        });
    }

    /** A new element of {@code type}, at {@link #APPENDED_POSITION} when it is a note. */
    private static StaffElement atAppendedPosition(ElementType type) {
        var element = elementOf(type);

        return element instanceof NoteElement ? noteOfType(type, APPENDED_POSITION, Stem.AUTO, Dots.NONE) : element;
    }

    private static double previewXSs(Line line, StaffElement appended, LyricMeasurement lyricMeasurement) {
        return previewXSsAt(LineLayouts.layOut(line, lyricMeasurement), MOUSE_PAST_THE_LINE_SS, appended);
    }

    /** The X of {@code preview} with the pointer at {@code mouseXSs}. */
    private static double previewXSsAt(LayoutResult layout, double mouseXSs, StaffElement preview) {
        return new PreviewPlacement(layout, preview)
            .previewXSs(new LayoutHitTester(layout).previewSlotAt(mouseXSs));
    }

    private static int insertionIndexPastTheLine(Line line) {
        return new LayoutHitTester(LineLayouts.layOut(line)).findInsertionIndex(MOUSE_PAST_THE_LINE_SS);
    }

    /** From the origin of the last element of {@code line} to that of the preview after it. */
    private static double previewGapSs(Line line, StaffElement appended) {
        return previewGapSs(line, appended, LineLayouts.LYRIC_MEASUREMENT);
    }

    private static double previewGapSs(Line line, StaffElement appended, LyricMeasurement lyricMeasurement) {
        var lastElement = line.getElement(line.effectiveElementCount() - 1);

        return previewXSs(line, appended, lyricMeasurement)
            - LineLayouts.layOut(line, lyricMeasurement).getElementXSs(lastElement);
    }

    private static void assertAppendedLandsWherePreviewed(Line line, StaffElement appended) {
        assertAppendedLandsWherePreviewed(line, appended, LineLayouts.LYRIC_MEASUREMENT);
    }

    private static void assertAppendedLandsWherePreviewed(
        Line line, StaffElement appended, LyricMeasurement lyricMeasurement) {

        var index = insertionIndexPastTheLine(line);
        var previewXSs = previewXSs(line, appended, lyricMeasurement);

        assertMarkerStandsAt(previewXSs, LineLayouts.layOut(line, lyricMeasurement), index, appended);

        line.getSong().withModification(() -> line.insertRun(index, List.of(appended)));

        assertThat(previewXSs)
            .as("%s after %s", appended.getType(), line.getElement(index - 1))
            .isCloseTo(LineLayouts.layOut(line, lyricMeasurement).getElementXSs(appended), within(TOLERANCE_SS));
    }
}
