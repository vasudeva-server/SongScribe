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
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.connectorOpeningEnds;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.layOut;

/**
 * On a line that ends in a cautionary key signature, a tie, a hyphen and a melisma line that continue
 * on the next line all stop the same distance from the barline before the accidentals, whichever draws
 * it, the cautionary or the music. At every staff width at which the line fits, the hyphen or the melisma line keeps its
 * minimum length in front of that barline. A tie and a melisma line that enter a line start the same
 * distance past its header, with or without a key signature.
 */
class LineCrossingLimitsTest extends UnitTest {

    /** On the middle line, whose pitch {@link #NEXT_KEY} does not alter, so the tie joins one pitch. */
    private static final int STAFF_POSITION = 0;

    private static final Key NEXT_KEY = Key.TWO_SHARPS;

    private static final double NARROWEST_LINE_WIDTH_SS = 1.0;
    private static final double WIDEST_LINE_WIDTH_SS = 60.0;
    private static final double LINE_WIDTH_STEP_SS = 0.1;

    private static final double TOLERANCE_SS = 0.0001;

    private enum LineEnd {
        NOTE,
        BAR_LINE
    }

    private record CrossingCase(LineEnd lineEnd, SyllableEnd syllableEnd) {}

    static Stream<CrossingCase> crossingCases() {
        return connectorOpeningEnds().flatMap(syllableEnd ->
            Stream.of(LineEnd.values()).map(lineEnd -> new CrossingCase(lineEnd, syllableEnd)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("crossingCases")
    void testEveryMarkIntoTheNextLineStopsAtTheBarLineBeforeACautionary(CrossingCase testCase) {
        var lineWidthsSs = lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS, LINE_WIDTH_STEP_SS).toArray();
        var fittingWidthsSs = new ArrayList<Double>();

        for (var lineWidthSs : lineWidthsSs) {
            var song = atLineWidth(lineWidthSs, () -> songWithCrossingMarks(testCase));
            var layout = layOut(song.getLine(0));

            if (layout.overflowsStaffWidth()) {
                continue;
            }

            fittingWidthsSs.add(lineWidthSs);

            var exitXSs = barLineXSs(testCase.lineEnd(), song, layout) - LineCrossingLimits.CAUTIONARY_GAP_SS;
            var connectors = layout.getLyricConnectors();

            assertThat(layout.tieLayouts()).hasSize(1);
            assertThat(layout.tieLayouts().getFirst().endXSs())
                .as("the end of the tie at a staff width of %s", lineWidthSs)
                .isCloseTo(exitXSs, within(TOLERANCE_SS));
            assertThat(connectors).hasSize(1);

            var connector = connectors.getFirst();

            assertThat(connector.endXSs())
                .as("the end of the %s at a staff width of %s", connector.kind(), lineWidthSs)
                .isCloseTo(exitXSs, within(TOLERANCE_SS));
            assertThat(connector.endXSs() - connector.startXSs())
                .as("the length of the %s at a staff width of %s", connector.kind(), lineWidthSs)
                .isGreaterThanOrEqualTo(minimumLengthSs(testCase.syllableEnd()) - TOLERANCE_SS);
        }

        assertThat(fittingWidthsSs)
            .as("the range holds widths that fit and widths that do not")
            .isNotEmpty()
            .hasSizeLessThan(lineWidthsSs.length);
    }

    static Stream<Key> headerKeys() {
        return Stream.of(Key.NO_ACCIDENTALS, NEXT_KEY);
    }

    @ParameterizedTest
    @MethodSource("headerKeys")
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
        tieAcrossTheLineBreak(song);

        var layout = layOut(song.getLine(1), LyricLayoutBuilder.EnteringMark.EXTENDER);
        var entryXSs = layout.staffHeader().rightEdgeXSs() + LineCrossingLimits.HEADER_GAP_SS;

        assertThat(layout.tieLayouts()).hasSize(1);
        assertThat(layout.tieLayouts().getFirst().startXSs()).isCloseTo(entryXSs, within(TOLERANCE_SS));
        assertThat(layout.getLyricConnectors()).hasSize(1);
        assertThat(layout.getLyricConnectors().getFirst().startXSs()).isCloseTo(entryXSs, within(TOLERANCE_SS));
    }

    private static double minimumLengthSs(SyllableEnd syllableEnd) {
        return syllableEnd.continuesWord()
            ? LYRIC_MEASUREMENT.metrics().widths().hyphenWidthSs()
            : LyricWidths.MIN_MELISMA_LENGTH_SS;
    }

    private static double barLineXSs(LineEnd lineEnd, Song song, LayoutResult layout) {
        return switch (lineEnd) {
            case NOTE -> {
                assertThat(layout.cautionary()).isInstanceOf(CautionaryKeySignature.Placement.WithBarLine.class);
                yield ((CautionaryKeySignature.Placement.WithBarLine) layout.cautionary()).barLineXSs();
            }

            case BAR_LINE -> {
                assertThat(layout.cautionary())
                    .isInstanceOf(CautionaryKeySignature.Placement.AccidentalsOnly.class);
                yield layout.getElementXSs(song.getLine(0).getElement(1));
            }
        };
    }

    /** One note with a long syllable, tied to the first note of a second line in another key. */
    private static Song songWithCrossingMarks(CrossingCase testCase) {
        var song = buildSong(
            line -> {
                line.line().setKey(Key.NO_ACCIDENTALS);
                line.append(withLyric(
                    note(STAFF_POSITION),
                    Script.LATIN,
                    new Lyric.Syllable(text(LONG_SYLLABLE), testCase.syllableEnd())));

                if (testCase.lineEnd() == LineEnd.BAR_LINE) {
                    line.append(singleBarline());
                }
            },
            line -> {
                line.line().setKey(NEXT_KEY);
                line.append(note(STAFF_POSITION));
            });

        tieAcrossTheLineBreak(song);

        return song;
    }

    /** Ties the first note of the first line, which no other note follows there. */
    private static void tieAcrossTheLineBreak(Song song) {
        var line = song.getLine(0);

        song.withModification(() -> line.addTie((NoteElement) line.getElement(0)));
    }
}
