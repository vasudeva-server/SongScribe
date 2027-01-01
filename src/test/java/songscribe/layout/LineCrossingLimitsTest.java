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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.Lyric;
import songscribe.dom.LyricNotes.UnsungFollower;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.connectorOpeningEnds;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.barTypes;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.layOut;

/**
 * On a line that ends in a cautionary key signature, a tie, a hyphen and a melisma line that continue
 * on the next line all stop the same distance from the barline before the accidentals, whether the
 * cautionary or the music draws it. The hyphen and the melisma line do so also when a rest or, for a
 * melisma, a note with no syllable follows the last syllable, and a melisma line that a paired grace note
 * opens does so when the host carries it on. At every staff width, also one that the line overflows, the
 * hyphen or the melisma line keeps its minimum length in front of that barline. On a line with no
 * cautionary, a mark stops at a barline or repeat that stands flush with the end of the staff and at the
 * margin otherwise, and only a tie keeps a gap there. A tie and a melisma line that enter a line start the
 * same distance past its header, with or without a key signature.
 */
class LineCrossingLimitsTest extends UnitTest {

    /** On the middle line, whose pitch {@link #NEXT_KEY} does not alter, so the tie joins one pitch. */
    private static final int STAFF_POSITION = 0;

    private static final Key NEXT_KEY = Key.TWO_SHARPS;

    private static final double LINE_WIDTH_STEP_SS = 0.1;

    /** Far more than any rounding, so that the last element is plainly short of the staff end. */
    private static final double SHORTFALL_SS = 1.0;

    private enum LineEnd {
        NO_BAR_LINE,
        BAR_LINE
    }

    /** The elements of a line from its one syllable on, in front of any barline. */
    private sealed interface LastElements {

        List<StaffElement> newElements(Lyric.Syllable syllable);

        record TiedNote() implements LastElements {
            @Override
            public List<StaffElement> newElements(Lyric.Syllable syllable) {
                return List.of(withLyric(note(STAFF_POSITION), Script.LATIN, syllable));
            }
        }

        record NoteAndFollower(UnsungFollower follower) implements LastElements {
            @Override
            public List<StaffElement> newElements(Lyric.Syllable syllable) {
                return List.of(
                    withLyric(note(STAFF_POSITION), Script.LATIN, syllable), follower.newElement());
            }
        }

        /** The syllable must open a melisma, which the host carries on into the next line. */
        record PairedGraceNoteAndHost() implements LastElements {
            @Override
            public List<StaffElement> newElements(Lyric.Syllable syllable) {
                return List.of(pairedGrace(syllable), carrier(Lyric.Carrier.Kind.MELISMA));
            }
        }
    }

    /**
     * @param lastElements only a {@link LastElements.TiedNote} has a tie into the next line. A tie crosses
     *                     the line break only from the line's last note, so a follower leaves none, and the
     *                     case of the paired grace note is about its melisma alone.
     */
    private record CrossingCase(LineEnd lineEnd, SyllableEnd syllableEnd, LastElements lastElements) {

        boolean hasTie() {
            return lastElements instanceof LastElements.TiedNote;
        }
    }

    static Stream<CrossingCase> crossingCases() {
        return Stream.of(LineEnd.values()).flatMap(lineEnd -> Stream.concat(
            connectorOpeningEnds().flatMap(syllableEnd -> Stream.concat(
                Stream.of(new CrossingCase(lineEnd, syllableEnd, new LastElements.TiedNote())),
                UnsungFollower.after(syllableEnd).map(follower ->
                    new CrossingCase(lineEnd, syllableEnd, new LastElements.NoteAndFollower(follower))))),
            Stream.of(new CrossingCase(
                lineEnd, SyllableEnd.MELISMA, new LastElements.PairedGraceNoteAndHost()))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("crossingCases")
    void testEveryMarkIntoTheNextLineStopsAtTheBarLineBeforeACautionary(CrossingCase testCase) {
        var fillerCount = LineLayouts.fewestFillers(
            count -> layOut(songWithCrossingMarks(testCase, count).getLine(0)).overflowsStaffWidth());
        var lineWidthsSs = LineLayouts.legalLineWidths(LINE_WIDTH_STEP_SS).toArray();
        var fittingWidthsSs = new ArrayList<Double>();

        for (var lineWidthSs : lineWidthsSs) {
            var song = atLineWidth(lineWidthSs, () -> songWithCrossingMarks(testCase, fillerCount));
            var layout = layOut(song.getLine(0));

            if (!layout.overflowsStaffWidth()) {
                fittingWidthsSs.add(lineWidthSs);
            }

            var exitXSs = barLineXSs(testCase.lineEnd(), song, layout) - LineCrossingLimits.CAUTIONARY_GAP_SS;
            var connectors = layout.getLyricConnectors();

            if (testCase.hasTie()) {
                assertThat(layout.tieLayouts()).hasSize(1);
                assertThat(layout.tieLayouts().getFirst().outerCurve().endXSs())
                    .as("the end of the tie at a staff width of %s", lineWidthSs)
                    .isCloseTo(exitXSs, within(TOLERANCE_SS));
            }

            assertThat(connectors).hasSize(1);

            var connector = connectors.getFirst();

            assertThat(connector.extent().rightXSs())
                .as("the end of the %s at a staff width of %s", connector.kind(), lineWidthSs)
                .isCloseTo(exitXSs, within(TOLERANCE_SS));
            assertThat(connector.extent().widthSs())
                .as("the length of the %s at a staff width of %s", connector.kind(), lineWidthSs)
                .isGreaterThanOrEqualTo(LineLayouts.minimumConnectorLengthSs(
                    testCase.syllableEnd(), LYRIC_MEASUREMENT.metrics().widths()) - TOLERANCE_SS);
        }

        assertThat(fittingWidthsSs)
            .as("the range holds widths that fit and widths that do not")
            .isNotEmpty()
            .hasSizeLessThan(lineWidthsSs.length);
    }

    @ParameterizedTest
    @MethodSource("songscribe.layout.LineLayouts#headerKeys")
    void testATieAndAMelismaThatEnterALineStartTheHeaderGapPastItsHeader(Key key) {
        var song = buildSong(
            line -> {
                line.line().setKey(key);
                line.append(withLyric(
                    note(STAFF_POSITION),
                    Script.LATIN,
                    new Lyric.Syllable(text(LONG_SYLLABLE), SyllableEnd.MELISMA)));
            },
            line -> line.append(withLyric(
                note(STAFF_POSITION), Script.LATIN, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END))));
        tieAcrossTheLineBreak(song, 0);

        var layout = layOut(song.getLine(1), LyricLayoutBuilder.EnteringMark.EXTENDER);
        var entryXSs = layout.staffHeader().rightEdgeXSs() + LineCrossingLimits.HEADER_GAP_SS;

        assertThat(layout.tieLayouts()).hasSize(1);
        assertThat(layout.tieLayouts().getFirst().outerCurve().startXSs())
            .isCloseTo(entryXSs, within(TOLERANCE_SS));
        assertThat(layout.getLyricConnectors()).hasSize(1);
        assertThat(layout.getLyricConnectors().getFirst().extent().xSs()).isCloseTo(entryXSs, within(TOLERANCE_SS));
    }

    /** Where the right edge of a line's last element stands. */
    private enum LastElementAt {
        STAFF_END,
        SHORT_OF_STAFF_END
    }

    private enum ExpectedStop {
        STAFF_MARGIN,
        LAST_BAR
    }

    private record LineEndCase(
        String description,
        Supplier<List<StaffElement>> elements,
        LastElementAt lastElementAt,
        ExpectedStop stop
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LineEndCase> lineEndCases() {
        var barCases = barTypes().flatMap(barType -> Stream.of(
            new LineEndCase("a %s flush with the staff end stops a mark".formatted(barType),
                () -> List.of(bar(barType)), LastElementAt.STAFF_END, ExpectedStop.LAST_BAR),
            new LineEndCase("a %s short of the staff end stops no mark".formatted(barType),
                () -> List.of(bar(barType)), LastElementAt.SHORT_OF_STAFF_END, ExpectedStop.STAFF_MARGIN)));
        var otherCases = Stream.of(
            new LineEndCase("a note at the staff end stops no mark",
                () -> List.of(note(STAFF_POSITION)), LastElementAt.STAFF_END, ExpectedStop.STAFF_MARGIN),
            new LineEndCase("a breath mark at the staff end stops no mark",
                () -> List.of(breathMark()), LastElementAt.STAFF_END, ExpectedStop.STAFF_MARGIN));

        return Stream.concat(barCases, otherCases);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineEndCases")
    void testOnALineWithNoCautionaryOnlyATieKeepsAGapFromWhereItStops(LineEndCase testCase) {
        var line = buildSong(builder -> testCase.elements().get().forEach(builder::append)).getLine(0);
        var columns = LineLayouts.columnsOf(line);
        var lineWidthSs = line.getSong().getLineWidthSs().value();
        var lastColumn = columns.columns().getLast();
        var shortfallSs = testCase.lastElementAt() == LastElementAt.STAFF_END ? 0.0 : SHORTFALL_SS;
        lastColumn.setSpacedXSs(lineWidthSs - lastColumn.getRightExtentSs() - shortfallSs);
        var stopXSs = testCase.stop() == ExpectedStop.LAST_BAR ? lastColumn.getXSs() : lineWidthSs;

        assertOnlyATieKeepsAGap(new StaffHeader(line.getRunningKey()), columns, stopXSs);
    }

    @Test
    void testOnAnEmptyLineWithNoCautionaryAMarkStopsAtTheMarginAndOnlyATieKeepsAGap() {
        var line = buildSong(_ -> {}).getLine(0);
        var columns = LineLayouts.columnsOf(line);

        assertOnlyATieKeepsAGap(
            new StaffHeader(line.getRunningKey()), columns, line.getSong().getLineWidthSs().value());
    }

    /**
     * @param stopXSs where a mark that continues on the next line stops
     */
    private static void assertOnlyATieKeepsAGap(StaffHeader header, LineColumns columns, double stopXSs) {
        assertThat(LineCrossingLimits.forLyrics(header, columns, null).exitXSs())
            .as("a hyphen or a melisma line")
            .isCloseTo(stopXSs, within(TOLERANCE_SS));
        assertThat(LineCrossingLimits.forTies(header, columns, null).exitXSs())
            .as("a tie")
            .isCloseTo(stopXSs - TieLayout.NOTE_HEAD_GAP_SS, within(TOLERANCE_SS));
    }

    private static double barLineXSs(LineEnd lineEnd, Song song, LayoutResult layout) {
        return switch (lineEnd) {
            case NO_BAR_LINE -> LineLayouts.cautionaryBarLineXSs(layout);

            case BAR_LINE -> {
                assertThat(layout.cautionaryPlacement())
                    .isInstanceOf(CautionaryKeySignature.Placement.AccidentalsOnly.class);
                yield layout.getElementXSs(song.getLine(0).getElements().getLast());
            }
        };
    }

    /**
     * The fillers and the elements of {@code testCase} with a long syllable, in front of a second line in
     * another key.
     */
    private static Song songWithCrossingMarks(CrossingCase testCase, int fillerCount) {
        var syllable = new Lyric.Syllable(text(LONG_SYLLABLE), testCase.syllableEnd());
        var song = buildSong(
            line -> {
                line.line().setKey(Key.NO_ACCIDENTALS);
                LineLayouts.withFillersInFront(testCase.lastElements().newElements(syllable), fillerCount)
                    .forEach(line::append);

                if (testCase.lineEnd() == LineEnd.BAR_LINE) {
                    line.append(singleBarline());
                }
            },
            line -> {
                line.line().setKey(NEXT_KEY);
                line.append(note(STAFF_POSITION));
            });

        if (testCase.hasTie()) {
            tieAcrossTheLineBreak(song, fillerCount);
        }

        return song;
    }

    /** @param noteIndex of a note of the first line that no other note follows there */
    private static void tieAcrossTheLineBreak(Song song, int noteIndex) {
        var line = song.getLine(0);

        song.withModification(() -> line.addTie(line.noteAt(noteIndex)));
    }
}
