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

import java.util.function.Supplier;
import java.util.stream.DoubleStream;

import songscribe.dom.ElementSubstitution;
import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;
import songscribe.font.DocumentFonts;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * Lays out and measures lines of songs in the default document fonts, with Latin lyrics, at the line
 * width that the song of the line has, and holds what the tests of whether a line fits share.
 */
public final class LineLayouts {

    /** Wide enough that a line of a few notes fits at natural spacing. */
    static final double STAFF_RIGHT_MARGIN_SS = 60.0;

    /** Wide enough to reach past the note that is beside it. */
    static final String LONG_SYLLABLE = "supercalifragilistic";

    static final int SECOND_NOTE_INDEX = 1;

    /** Far narrower than half a word space, which a check with a wrong syllable gap is off by. */
    private static final double FINE_STEP_SS = 0.02;

    private static final double NARROWEST_LINE_WIDTH_SS = 1.0;
    private static final double WIDEST_LINE_WIDTH_SS = 100.0;

    /** Far narrower than any accidental, so the narrowest fitting width leaves no room for one. */
    private static final double LINE_WIDTH_STEP_SS = 0.1;

    public static final LyricMeasurement LYRIC_MEASUREMENT = new LyricMeasurement(
        LyricFontMetrics.forFont(DocumentFonts.defaultFonts().getLyricsFont()), Script.LATIN);

    private LineLayouts() {}

    /**
     * The song that {@code build} answers at the narrowest line width at which its line
     * {@code lineIndex}, as it stands, fits, so that an accidental or a wider key signature makes it
     * too full. {@code build} runs once for each width tried.
     */
    public static Song narrowestSongToFit(Supplier<Song> build, int lineIndex) {
        return narrowestSongToFit(build, lineIndex, LYRIC_MEASUREMENT);
    }

    /** As {@link #narrowestSongToFit(Supplier, int)}, with the lyrics measured by {@code lyricMeasurement}. */
    public static Song narrowestSongToFit(Supplier<Song> build, int lineIndex, LyricMeasurement lyricMeasurement) {
        var lineWidths = lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS, LINE_WIDTH_STEP_SS).iterator();

        while (lineWidths.hasNext()) {
            var song = atLineWidth(lineWidths.nextDouble(), build);

            if (LyricEditFitCalculator.lineFits(song.getLine(lineIndex), lyricMeasurement)) {
                return song;
            }
        }

        throw new AssertionError("the line fits at no width in the sweep");
    }

    /** Whether {@code line} fits, as the committed layout solves it. */
    static boolean committedLineFits(Line line) {
        var columns = new ElementColumnBuilder(LYRIC_MEASUREMENT).buildColumns(line).columns();

        return !HorizontalSpacingCalculator.solveLine(columns, line).isInfeasible();
    }

    /**
     * @param accepted     whether the check accepts the edit
     * @param leftLineFits whether what the edit leaves fits: the one line that the check decides on, or
     *                     every line that the edit leaves, as the check promises
     */
    record EditOutcome(boolean accepted, boolean leftLineFits) {}

    /**
     * Fails unless the edit is accepted at exactly the line widths where what it leaves fits, and
     * {@code lineWidthsSs} holds a width of each kind. The fit is that of
     * {@link EditOutcome#leftLineFits}: of one line, or of every line that the edit leaves.
     *
     * @param outcomeAtWidth builds its songs and judges the edit, at the line width in force
     */
    static void assertAcceptedExactlyWhereTheLineLeftFits(
        DoubleStream lineWidthsSs, Supplier<EditOutcome> outcomeAtWidth) {

        record OutcomeAt(double lineWidthSs, EditOutcome outcome) {}

        var outcomes = lineWidthsSs
            .mapToObj(lineWidthSs -> new OutcomeAt(lineWidthSs, atLineWidth(lineWidthSs, outcomeAtWidth)))
            .toList();

        assertThat(outcomes).allSatisfy(measured ->
            assertThat(measured.outcome().accepted())
                .as("at a line width of %s ss", measured.lineWidthSs())
                .isEqualTo(measured.outcome().leftLineFits()));
        assertThat(outcomes)
            .as("the widths measured include one where the line overflows and one where it fits")
            .anySatisfy(measured -> assertThat(measured.outcome().leftLineFits()).isFalse())
            .anySatisfy(measured -> assertThat(measured.outcome().leftLineFits()).isTrue());
    }

    /** Line widths up to {@link #STAFF_RIGHT_MARGIN_SS}, fine enough to find a wrong syllable gap. */
    static DoubleStream fineLineWidths() {
        return lineWidths(FINE_STEP_SS, STAFF_RIGHT_MARGIN_SS, FINE_STEP_SS);
    }

    /** One line: a sung note tied to a note with no lyric, then a syllable that reaches back to that note. */
    static Song songWithTiedNotes() {
        return buildSong(line -> {
            var anchor = syllable(LONG_SYLLABLE, SyllableEnd.WORD_END);
            line.append(anchor);
            line.append(crotchet());
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            line.line().addTie(anchor);
        });
    }

    static ElementSubstitution restOnSecondNote(Line line) {
        return substitutionAt(line, SECOND_NOTE_INDEX, ElementType.CROTCHET_REST);
    }

    static ElementSubstitution substitutionAt(Line line, int index, ElementType type) {
        return new ElementSubstitution(line, index, StaffElement.convertedFrom(type, line.getElement(index)));
    }

    /** Lays out {@code line} as a line that no word continues onto. */
    static LayoutResult layOut(Line line) {
        return layOut(line, LYRIC_MEASUREMENT);
    }

    /** Lays out {@code line} as a line that no word continues onto. */
    static LayoutResult layOut(Line line, LyricMeasurement lyricMeasurement) {
        return new LayoutEngine(lyricMeasurement).layout(line, LyricLayoutBuilder.EnteringMark.NONE);
    }

    static LayoutResult layOut(Line line, LyricLayoutBuilder.EnteringMark enteringMark) {
        return new LayoutEngine(LYRIC_MEASUREMENT).layout(line, enteringMark);
    }
}
