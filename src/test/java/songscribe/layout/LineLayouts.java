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
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import songscribe.dom.ElementSubstitution;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.LinePlace;
import songscribe.dom.Lyric;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;
import songscribe.dom.TerminalType;
import songscribe.engraving.LyricMetrics;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.FontSize;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.StaffElementFactory.barTypesBeforeTheSongsEnd;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.elementOf;

/**
 * Lays out and measures lines of songs at the line width that the song of the line has, with Latin lyrics
 * in the default document fonts unless a method takes a {@link LyricMeasurement}, and holds what the tests
 * of whether a line fits share.
 */
public final class LineLayouts {

    /** Wide enough that a line of a few notes fits at natural spacing. */
    static final double STAFF_RIGHT_MARGIN_SS = 60.0;

    /** Wide enough to reach past the note that is beside it. */
    static final String LONG_SYLLABLE = "supercalifragilistic";

    static final String SHORT_SYLLABLE = "a";

    /**
     * Wider than a paired grace note and its host together in {@link #SANS_SERIF_MEASUREMENT}, which each
     * test that uses it checks. Centered on the pair, it reaches less far left than the first-note gap
     * leaves room for; centered on the grace note, it would reach farther.
     */
    static final String SYLLABLE_WIDER_THAN_A_PAIR = "wonders";

    static final int SECOND_NOTE_INDEX = 1;

    /** How far apart two measurements in staff spaces can be and still be the same. */
    static final double TOLERANCE_SS = 0.0001;

    /** Far narrower than half a word space, which a check with a wrong syllable gap is off by. */
    private static final double FINE_STEP_SS = 0.02;

    private static final double NARROWEST_LINE_WIDTH_SS = 1.0;
    private static final double WIDEST_LINE_WIDTH_SS = 100.0;

    /** Far narrower than any accidental, so the narrowest fitting width leaves no room for one. */
    private static final double LINE_WIDTH_STEP_SS = 0.1;

    /** Far narrower than the shortest connector, so the sweep holds a line that barely fits. */
    private static final double SWEEP_STEP_SS = 0.05;

    private static final int SANS_SERIF_FONT_SIZE = 12;

    private static final int NARROWER_LYRICS_FONT_SIZE = 12;

    private static final int WIDER_LYRICS_FONT_SIZE = 2 * NARROWER_LYRICS_FONT_SIZE;

    public static final DocumentFont NARROWER_LYRICS_FONT = lyricsFontAt(NARROWER_LYRICS_FONT_SIZE);

    public static final DocumentFont WIDER_LYRICS_FONT = lyricsFontAt(WIDER_LYRICS_FONT_SIZE);

    public static final LyricMeasurement LYRIC_MEASUREMENT = LyricMeasurement.of(
        DocumentFonts.defaultFonts().getFont(FontKey.LYRICS), Script.LATIN);

    /** Latin lyrics in a plain sans serif font. */
    static final LyricMeasurement SANS_SERIF_MEASUREMENT = LyricMeasurement.of(
        new Font(Font.SANS_SERIF, Font.PLAIN, SANS_SERIF_FONT_SIZE), Script.LATIN);

    private LineLayouts() {}

    private static DocumentFont lyricsFontAt(int size) {
        return new DocumentFont(FontKey.LYRICS.builtInFont().psName(), new FontSize(size));
    }

    /** The default document fonts, but with {@code lyricsFont} for the lyrics. */
    public static DocumentFonts fontsWithLyrics(DocumentFont lyricsFont) {
        return DocumentFonts.defaultFonts().withFont(FontKey.LYRICS, lyricsFont);
    }

    /**
     * A column of {@code element} with no lyric, built apart from any line.
     *
     * @param element not a key change that is on no line
     */
    static ElementColumn bareColumn(StaffElement element) {
        return new ElementColumn(
            measuredAsItStands(element), LinePlace.IN_LINE, new ElementColumn.NoLyric(), null,
            LYRIC_MEASUREMENT.metrics().widths());
    }

    /**
     * {@code element} with the width that it answers itself.
     *
     * @param element not a key change that is on no line
     */
    static ElementColumn.MeasuredElement measuredAsItStands(StaffElement element) {
        return new ElementColumn.MeasuredElement(element, element.getGlyphWidthSs());
    }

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

            if (LyricFitCalculator.lineFits(song.getLine(lineIndex), lyricMeasurement)) {
                return song;
            }
        }

        throw new AssertionError("the line fits at no width in the sweep");
    }

    /** One line, whose only note sings a long syllable. */
    public static Song songWithLongSyllable() {
        return buildSong(line -> line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END)));
    }

    /**
     * {@link #songWithLongSyllable} at the narrowest line width at which its line fits with Latin lyrics
     * in {@code lyricsFont}. The song itself has the default document fonts.
     */
    public static Song songThatJustFits(DocumentFont lyricsFont) {
        return narrowestSongToFit(
            LineLayouts::songWithLongSyllable, 0, LyricMeasurement.of(lyricsFont.resolve(), Script.LATIN));
    }

    /**
     * What {@code build} answers at a line width so narrow that a line of a note and anything after
     * it does not fit even with every gap at its narrowest.
     */
    static <T> T atOverfullWidth(Supplier<T> build) {
        return atLineWidth(NARROWEST_LINE_WIDTH_SS, build);
    }

    /** The keys that give a staff header no key signature and one with accidentals. */
    static Stream<Key> headerKeys() {
        return Stream.of(Key.NO_ACCIDENTALS, Key.TWO_SHARPS);
    }

    /** The shortest that the connector which a syllable ending in {@code end} opens may be. */
    static double minimumConnectorLengthSs(SyllableEnd end, LyricWidths widths) {
        return end.continuesWord() ? widths.hyphenWidthSs() : LyricMetrics.MIN_MELISMA_LENGTH_SS;
    }

    /** Where the barline stands that the cautionary of {@code layout} draws; it must draw one. */
    static double cautionaryBarLineXSs(LayoutResult layout) {
        var placement = layout.cautionaryPlacement();

        assertThat(placement).isInstanceOf(CautionaryKeySignature.Placement.WithBarLine.class);

        return ((CautionaryKeySignature.Placement.WithBarLine) placement).barLineXSs();
    }

    static StaffElement lastElementOf(Line line) {
        return line.getElement(line.elementCount() - 1);
    }

    static LineColumns columnsOf(Line line) {
        return new ElementColumnBuilder(LYRIC_MEASUREMENT).buildColumns(line);
    }

    /** Whether {@code line} fits, as the committed layout solves it. */
    static boolean committedLineFits(Line line) {
        var columns = columnsOf(line).columns();

        return HorizontalSpacingCalculator.solveLine(columns, line).staffFit() == StaffFit.WITHIN_STAFF;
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

    /** Line widths from one that a line of two notes overflows to {@link #STAFF_RIGHT_MARGIN_SS}. */
    static DoubleStream sweptLineWidths() {
        return lineWidths(NARROWEST_LINE_WIDTH_SS, STAFF_RIGHT_MARGIN_SS, SWEEP_STEP_SS);
    }

    /** A line that fits, laid out in a song that is {@code lineWidthSs} wide. */
    record FittedLine(double lineWidthSs, LayoutResult layout) {

        List<ElementColumn> columns() {
            return layout.lineColumns().columns();
        }
    }

    /**
     * The first line of the song that {@code build} answers, at each of the {@link #sweptLineWidths} at
     * which it fits. Fails unless the sweep holds widths that fit and widths that do not.
     *
     * @param build builds the song at the line width in force
     * @return the fitted lines at ascending line widths
     */
    static List<FittedLine> fittedLines(Supplier<Song> build, LyricMeasurement lyricMeasurement) {
        var lineWidthsSs = sweptLineWidths().toArray();
        var fittedLines = DoubleStream.of(lineWidthsSs)
            .mapToObj(lineWidthSs -> new FittedLine(
                lineWidthSs, layOut(atLineWidth(lineWidthSs, build).getLine(0), lyricMeasurement)))
            .filter(line -> !line.layout().overflowsStaffWidth())
            .toList();

        assertThat(fittedLines)
            .as("the range holds widths that fit and widths that do not")
            .isNotEmpty()
            .hasSizeLessThan(lineWidthsSs.length);

        return fittedLines;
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

    /** One line: a melisma of three notes, then a long syllable. */
    static Song songWithMelisma() {
        return buildSong(line -> {
            line.append(syllable(SHORT_SYLLABLE, SyllableEnd.MELISMA));
            line.append(carrier(Lyric.Carrier.Kind.MELISMA));
            line.append(carrier(Lyric.Carrier.Kind.MELISMA_END));
            line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
        });
    }

    /** A melisma that runs onto the first note of the second line, then a long syllable. */
    static Song songWithMelismaOntoNextLine() {
        return buildSong(
            line -> line.append(syllable(SHORT_SYLLABLE, SyllableEnd.MELISMA)),
            line -> {
                line.append(carrier(Lyric.Carrier.Kind.MELISMA_END));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            });
    }

    static ElementSubstitution restOnSecondNote(Line line) {
        return substitutionAt(line, SECOND_NOTE_INDEX, ElementType.CROTCHET_REST);
    }

    static ElementSubstitution substitutionAt(Line line, int index, ElementType type) {
        return new ElementSubstitution(line, index, StaffElement.convertedFrom(type, line.getElement(index)));
    }

    /** A line of a note and a bar that closes the line. The bar is the last element. */
    record ClosedLine(String description, Supplier<Song> song) {

        /** A new line that fits the staff. */
        Line fitting() {
            return song.get().getLine(0);
        }

        /** A new line that does not fit even with every gap at its narrowest. */
        Line overfull() {
            return atOverfullWidth(this::fitting);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * Each bar that can close a line: in front of a cautionary key signature every bar type but the final
     * double barline, which only the last line of a song holds, and at the end of the song every
     * {@link TerminalType}.
     */
    static Stream<ClosedLine> linesClosedByABar() {
        var beforeCautionary = barTypesBeforeTheSongsEnd().map(barType -> new ClosedLine(
            barType + " in front of a cautionary",
            () -> buildSong(
                draft -> {
                    draft.append(crotchet());
                    draft.append(elementOf(barType));
                },
                draft -> draft.line().setKey(Key.TWO_SHARPS))));
        var endingTheSong = Stream.of(TerminalType.values()).map(terminalType -> new ClosedLine(
            terminalType + " at the end of the song",
            () -> buildSong(draft -> {
                draft.append(crotchet());
                draft.append(elementOf(terminalType.elementType()));
            })));

        return Stream.concat(beforeCautionary, endingTheSong);
    }

    /** Lays out {@code line} as a line that no word continues onto. */
    public static LayoutResult layOut(Line line) {
        return layOut(line, LYRIC_MEASUREMENT);
    }

    /** Lays out {@code line} as a line that no word continues onto. */
    static LayoutResult layOut(Line line, LyricMeasurement lyricMeasurement) {
        return new LayoutEngine(lyricMeasurement).layout(line, LyricLayoutBuilder.EnteringMark.NONE);
    }

    static LayoutResult layOut(Line line, LyricLayoutBuilder.EnteringMark enteringMark) {
        return new LayoutEngine(LYRIC_MEASUREMENT).layout(line, enteringMark);
    }

    /** Lays out the line at {@code lineIndex} with the melisma or the word that enters it. */
    public static LayoutResult layOutInSong(Song song, int lineIndex) {
        var layout = layOut(song.getLine(0));

        for (var i = 1; i <= lineIndex; i++) {
            layout = layOut(song.getLine(i), layout.getLyricMarkIntoNextLine());
        }

        return layout;
    }
}
