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

import java.awt.geom.Point2D;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.LineDraft;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SpanFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.Stem;
import songscribe.dom.SyllableEnd;
import songscribe.dom.TerminalType;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.StaffPosition;
import songscribe.engraving.StemMetrics;
import songscribe.font.DocumentFonts;
import songscribe.hit.HitTarget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.elementOf;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOfType;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.STAFF_RIGHT_MARGIN_SS;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.narrowestSongToFit;

/**
 * A preview shown after the last element of a line that has room to spare is where the committed
 * layout puts the element. A bar in front of a cautionary key signature stays the last element: what
 * the pointer places past the music goes in front of it. On a line too full for the element, the
 * preview is centered in the room between the last element and the barline that closes the line, or
 * the end of the staff on a line with no barline. Over the bar that closes a line that fits, the
 * preview of another bar is where the committed layout puts the bar that replaces it. Over the bar
 * that closes an overfull line, the preview of a bar is centered on that bar.
 * <p>
 * A click finds a beam from the outer edge of its first stem to the outer edge of its last stem, which
 * is where the beam is drawn.
 */
class LayoutHitTesterTest extends UnitTest {

    /** Over no element of a line that ends inside the margin. */
    private static final double MOUSE_PAST_THE_LINE_SS = 2 * STAFF_RIGHT_MARGIN_SS;

    private static final int APPENDED_POSITION = 3;

    private static final double STORED_OFFSET_SS = 1.5;

    private static final int FULL_LINE_NOTE_COUNT = 4;

    /** Below the middle line, where a stem points up. */
    private static final int UP_STEM_POSITION = 3;

    /** Less than half the width of a stem. */
    private static final double INSIDE_EDGE_SS = 0.01;

    /** Makes a "?" far wider than a notehead. */
    private static final float LARGE_LYRIC_FONT_SCALE = 4;

    private static final LyricMeasurement LARGE_LYRICS = largeLyrics();

    private static LyricMeasurement largeLyrics() {
        var font = DocumentFonts.defaultFonts().getLyricsFont();

        return new LyricMeasurement(
            LyricFontMetrics.forFont(font.deriveFont(font.getSize2D() * LARGE_LYRIC_FONT_SCALE)), Script.LATIN);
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

    /**
     * Every type that may be inserted after the last element of a line, and a note with an
     * accidental.
     */
    static Stream<AppendedCase> appendedCases() {
        var line = lineNotLastInItsSong(draft -> draft.append(crotchet()));
        var end = line.effectiveElementCount();

        var types = Stream.of(ElementType.values())
            .filter(type -> !NEVER_APPENDED.contains(type))
            .filter(type -> line.canInsertRunAt(end, List.of(elementOf(type))))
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

    static Stream<Arguments> appendedCasesBeforeACautionary() {
        return Stream.of(LineEnd.BARLINE_OF_A_CAUTIONARY, LineEnd.BARLINE_BEFORE_A_CAUTIONARY)
            .flatMap(lineEnd -> appendedCases().map(appendedCase -> arguments(lineEnd, appendedCase)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("appendedCasesBeforeACautionary")
    void testAnElementAppendedToALineBeforeACautionaryLandsWhereItsPreviewIs(
        LineEnd lineEnd, AppendedCase appendedCase) {

        var line = lineEnd.song().getLine(0);
        var lastElement = LineLayouts.lastElementOf(line);

        assertAppendedLandsWherePreviewed(line, appendedCase.newElement().get());

        if (lineEnd == LineEnd.BARLINE_BEFORE_A_CAUTIONARY) {
            assertThat(LineLayouts.lastElementOf(line)).as("the bar still ends the line").isSameAs(lastElement);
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
            Song song() {
                return buildSong(draft -> {
                    appendFullLineNotes(draft);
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
            Song song() {
                return buildSong(LayoutHitTesterTest::appendFullLineNotes, draft -> {});
            }

            @Override
            double boundarySs(Line line, LayoutResult layout) {
                return line.getSong().getLineWidthSs().value();
            }
        },
        BARLINE_OF_A_CAUTIONARY {
            @Override
            Song song() {
                return buildSong(LayoutHitTesterTest::appendFullLineNotes, LayoutHitTesterTest::changeKey);
            }

            @Override
            double boundarySs(Line line, LayoutResult layout) {
                return LineLayouts.cautionaryBarLineXSs(layout);
            }
        },
        BARLINE_BEFORE_A_CAUTIONARY {
            @Override
            Song song() {
                return buildSong(
                    draft -> {
                        appendFullLineNotes(draft);
                        draft.append(elementOf(ElementType.DOUBLE_BARLINE));
                    },
                    LayoutHitTesterTest::changeKey);
            }

            @Override
            double boundarySs(Line line, LayoutResult layout) {
                return layout.getElementXSs(LineLayouts.lastElementOf(line));
            }
        };

        /** A song whose first line ends this way. */
        abstract Song song();

        abstract double boundarySs(Line line, LayoutResult layout);
    }

    private static void changeKey(LineDraft draft) {
        draft.line().setKey(Key.TWO_SHARPS);
    }

    private static void appendFullLineNotes(LineDraft draft) {
        for (var i = 0; i < FULL_LINE_NOTE_COUNT; i++) {
            draft.append(crotchet());
        }
    }

    @ParameterizedTest
    @EnumSource(LineEnd.class)
    void testAPreviewThatDoesNotFitIsCenteredInTheRoomAfterTheLastElement(LineEnd lineEnd) {
        var line = narrowestSongToFit(lineEnd::song, 0).getLine(0);
        var index = insertionIndexPastTheLine(line);
        var layout = LineLayouts.layOut(line);
        var lastElement = line.getElement(index - 1);
        var preview = crotchet();

        var previewXSs = previewXSs(line, preview, LineLayouts.LYRIC_MEASUREMENT);
        var roomBeforeSs = previewXSs - (layout.getElementXSs(lastElement) + lastElement.getGlyphWidthSs());
        var roomAfterSs = lineEnd.boundarySs(line, layout) - (previewXSs + preview.getGlyphWidthSs());

        assertThat(roomBeforeSs).isCloseTo(roomAfterSs, within(TOLERANCE_SS));

        line.getSong().withModification(() -> line.insertRun(index, List.of(preview)));

        assertThat(committedLineFits(line)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#linesClosedByABar")
    void testABarThatReplacesTheBarThatClosesALineThatFitsLandsWhereItsPreviewIs(LineLayouts.ClosedLine closedLine) {
        assertThat(replacementsOfTheClosingBar(closedLine.fitting())).isNotEmpty().allSatisfy(type -> {
            var line = closedLine.fitting();
            var layout = LineLayouts.layOut(line);
            var closingIndex = line.elementCount() - 1;

            assertThat(layout.isPinnedAtStaffEnd(line.getElement(closingIndex))).as("the bar is pinned").isTrue();

            var previewXSs = layout.previewXSs(
                closingIndex, closingBarCenterXSs(layout, line), elementOf(type));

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

    /** Fails when a pointer at that X is not over the bar. */
    private static double closingBarCenterXSs(LayoutResult layout, Line line) {
        var closingIndex = line.elementCount() - 1;
        var closingBar = line.getElement(closingIndex);
        var centerXSs = layout.getElementXSs(closingBar) + closingBar.getGlyphWidthSs() / 2;

        assertThat(layout.findElementAtXSs(centerXSs))
            .as("the pointer is over the closing bar")
            .isEqualTo(closingIndex);

        return centerXSs;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#linesClosedByABar")
    void testAPreviewOfABarOverTheBarThatClosesAnOverfullLineIsCenteredOnThatBar(LineLayouts.ClosedLine closedLine) {
        var line = closedLine.overfull();
        var layout = LineLayouts.layOut(line);
        var closingIndex = line.elementCount() - 1;
        var closingBarCenterSs = closingBarCenterXSs(layout, line);
        var previews = StaffElementFactory.barTypes()
            .map(StaffElementFactory::elementOf)
            .toList();

        assertThat(layout.overflowsStaffWidth()).as("the line is overfull").isTrue();
        assertThat(previews).allSatisfy(preview -> {
            var previewXSs = layout.previewXSs(closingIndex, closingBarCenterSs, preview);

            assertThat(previewXSs + preview.getGlyphWidthSs() / 2)
                .as("the center of a preview of %s", preview.getType())
                .isCloseTo(closingBarCenterSs, within(TOLERANCE_SS));
        });
    }

    @Test
    void testABeamIsHitFromTheOuterEdgeOfItsFirstStemToThatOfItsLast() {
        var first = quaver(UP_STEM_POSITION, Stem.AUTO);
        var last = quaver(UP_STEM_POSITION, Stem.AUTO);
        var line = SpanFactory.beamedSong(List.of(first, last)).getLine(0);
        var beam = line.spanRegistry().findBeamAt(0);

        assertThat(beam).as("the notes are beamed").isNotNull();

        var layout = LineLayouts.layOut(line);
        var beamLayout = layout.getBeamLayout(beam);

        assertThat(beamLayout).as("the beam is laid out").isNotNull();
        assertThat(beamLayout.direction()).isEqualTo(Direction.UP);

        var firstHeadLeftXSs = layout.getElementXSs(first);
        var firstStemLeftXSs = stemCenterXSs(layout, first) - StemMetrics.halfWidthSs();
        var lastStemRightXSs = stemCenterXSs(layout, last) + StemMetrics.halfWidthSs();
        var target = new HitTarget.Beam(beam);

        assertThat(hitOnBeam(layout, beamLayout, lastStemRightXSs - INSIDE_EDGE_SS))
            .as("just inside the right edge of the last stem")
            .isEqualTo(target);
        assertThat(hitOnBeam(layout, beamLayout, (firstHeadLeftXSs + firstStemLeftXSs) / 2))
            .as("over the first head, left of its stem")
            .isNotEqualTo(target);
    }

    private static double stemCenterXSs(LayoutResult layout, NoteElement note) {
        return StemGeometry.stemCenterXSs(note, layout.getElementXSs(note), Direction.UP);
    }

    /** What a click at {@code xSs} finds, halfway through the thickness of a beam over upward stems. */
    private static @Nullable HitTarget hitOnBeam(
        LayoutResult layout, LayoutResult.BeamLayout beamLayout, double xSs) {

        var ySs = beamLayout.line().yAtSs(xSs) + BeamMetrics.BEAM_THICKNESS_SS / 2;

        return layout.getHitRegistry().hitTest(new Point2D.Double(xSs, ySs));
    }

    /** A line with no final barline, which only the last line of a song ends with. */
    private static Line lineNotLastInItsSong(SongFactory.LineBuilder builder) {
        return buildSong(builder, draft -> {}).getLine(0);
    }

    /** A new element of {@code type}, at {@link #APPENDED_POSITION} when it is a note. */
    private static StaffElement atAppendedPosition(ElementType type) {
        var element = elementOf(type);

        return element instanceof NoteElement ? noteOfType(type, APPENDED_POSITION, Stem.AUTO, Dots.NONE) : element;
    }

    private static double previewXSs(Line line, StaffElement appended, LyricMeasurement lyricMeasurement) {
        return LineLayouts.layOut(line, lyricMeasurement)
            .previewXSs(insertionIndexPastTheLine(line), MOUSE_PAST_THE_LINE_SS, appended);
    }

    private static int insertionIndexPastTheLine(Line line) {
        return LineLayouts.layOut(line).findInsertionIndex(MOUSE_PAST_THE_LINE_SS);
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

        line.getSong().withModification(() -> line.insertRun(index, List.of(appended)));

        assertThat(previewXSs)
            .as("%s after %s", appended.getType(), line.getElement(index - 1))
            .isCloseTo(LineLayouts.layOut(line, lyricMeasurement).getElementXSs(appended), within(TOLERANCE_SS));
    }
}
