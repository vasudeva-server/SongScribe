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
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeSite;
import songscribe.dom.KeyEdit;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.keyChangeAt;
import static songscribe.dom.SongFactory.songWithKeyedSecondLine;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * A key edit is judged on the lines that it changes, and only on those.
 *
 * <p>Every kind of key edit is measured at every line width in a range against the song that it
 * leaves once committed, each of whose lines is solved as the committed layout solves it. Where the
 * edit changes every line that can overflow, the query accepts exactly where every line of that song
 * fits. A line that the edit does not change never refuses it, however full that line is.
 */
class KeyEditFitCalculatorTest extends UnitTest {

    /** The key the first line establishes before the edit. */
    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    /** The key the edit establishes: the widest there is, so the header it puts on an inheriting line is too. */
    private static final Key EDITED_KEY = Key.SEVEN_SHARPS;

    /** Between a line's first two notes, where an inserted key change needs a barline in front of it. */
    private static final int INSERTION_INDEX = 1;

    /** Where {@link songscribe.dom.SongFactory#notesAroundKeyChange} puts its key change. */
    private static final int KEY_CHANGE_INDEX = 2;

    private static final double NARROWEST_LINE_WIDTH_SS = 5.0;
    private static final double WIDEST_LINE_WIDTH_SS = 200.0;
    private static final double LINE_WIDTH_STEP_SS = 1.0;

    /** Too narrow for {@link #FULL_LINE}, and wide enough for a line of a few notes and key changes. */
    private static final double FULL_LINE_WIDTH_SS = 40.0;

    private static final int LYRICS_FONT_SIZE = 12;

    private static final LyricMeasurement LYRIC_MEASUREMENT = new LyricMeasurement(
        LyricRenderMetrics.forFont(new Font(Font.SANS_SERIF, Font.PLAIN, LYRICS_FONT_SIZE)), Script.LATIN);

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    private static final String ONE_NOTE_LINE = "N";

    private static final String TWO_NOTE_LINE = "N N";

    /** Enough notes that this line, rather than the other line of its song, is the one that overflows. */
    private static final String DENSE_LINE = "N N N N N N N N N N N N";

    private static final String FULL_LINE = DENSE_LINE + " " + DENSE_LINE;

    /** Its second note, at the position of the note of {@link #ONE_NOTE_LINE}, has a note in front of it. */
    private static final String E_THEN_DENSE_LINE = "4 " + DENSE_LINE;

    /** A line with a key change to four sharps at {@link #KEY_CHANGE_INDEX}. */
    private static final String KEY_CHANGE_LINE = "N | K:FOUR_SHARPS N";

    /** As {@link #KEY_CHANGE_LINE}, with room for a key change in front of the one it holds. */
    private static final String TWO_NOTES_THEN_KEY_CHANGE_LINE = "N N | K:FOUR_SHARPS N";

    /** As {@link #KEY_CHANGE_LINE}, with a later key change to one sharp. */
    private static final String TWO_KEY_CHANGES_LINE = KEY_CHANGE_LINE + " | K:ONE_SHARP N";

    /**
     * @param newSong builds the song before the edit
     * @param site    where the key is written
     * @param key     the key written there
     */
    private record KeyEditCase(
        String description, Supplier<Song> newSong, Function<Song, KeyChangeSite> site, Key key) {

        /**
         * @param startingKey the key the first line establishes before the edit
         * @param lines       the lines before the edit, as {@link SongFactory#compactSong} reads them
         */
        KeyEditCase(
            String description, Key startingKey, List<String> lines, Function<Song, KeyChangeSite> site, Key key) {

            this(description, () -> compactSong(startingKey, lines.toArray(String[]::new)), site, key);
        }

        KeyEdit editOf(Song song) {
            return KeyEdit.of(site.apply(song), key);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * A key edit measured at one line width, against the song it leaves.
     *
     * @param lineWidthSs  the line width measured at
     * @param editFits     whether the query accepts the edit
     * @param leftSongFits whether every line of the song the edit leaves fits
     */
    private record VerdictAt(double lineWidthSs, boolean editFits, boolean leftSongFits) {}

    /**
     * @param fullLineIndex the line that holds {@link #FULL_LINE}, which the edit does not change
     */
    private record FullLineCase(KeyEditCase keyEditCase, int fullLineIndex) {

        @Override
        public String toString() {
            return keyEditCase.description();
        }
    }

    private static DoubleStream lineWidths() {
        return SongFactory.lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS, LINE_WIDTH_STEP_SS);
    }

    private static KeyEditFitCalculator.Verdict judge(KeyEdit edit) {
        return KeyEditFitCalculator.judge(edit, LYRIC_MEASUREMENT);
    }

    /** Whether {@code line} fits, as the committed layout solves it. */
    private static boolean lineFits(Line line) {
        var columns = new ElementColumnBuilder(LYRIC_MEASUREMENT).buildColumns(line);

        return !HorizontalSpacingCalculator.solveLine(columns, line).isInfeasible();
    }

    private static boolean everyLineFits(Song song) {
        return song.getLines().stream().allMatch(KeyEditFitCalculatorTest::lineFits);
    }

    private static KeyChangeSite lineKeyOf(Song song, int lineIndex) {
        return new KeyChangeSite.LineKey(song.getLine(lineIndex));
    }

    private static KeyChangeSite keyChangeIn(Song song) {
        return new KeyChangeSite.ExistingKeyChange(keyChangeAt(song.getLine(FIRST_LINE), KEY_CHANGE_INDEX));
    }

    private static KeyChangeSite betweenFirstTwoNotesOf(Song song, int lineIndex) {
        return new KeyChangeSite.NewPosition(song.getLine(lineIndex), INSERTION_INDEX);
    }

    static Stream<KeyEditCase> keyEditCases() {
        return Stream.of(
            new KeyEditCase("a line key change that makes a later key change on its line cancel more",
                Key.TWO_SHARPS, List.of(KEY_CHANGE_LINE), song -> lineKeyOf(song, FIRST_LINE), Key.SEVEN_FLATS),
            new KeyEditCase("a line key change that deletes a later key change on its line",
                Key.TWO_SHARPS, List.of(KEY_CHANGE_LINE), song -> lineKeyOf(song, FIRST_LINE), Key.FOUR_SHARPS),
            new KeyEditCase("a line key change that makes a key change on an inheriting line cancel more",
                Key.TWO_SHARPS, List.of(ONE_NOTE_LINE, KEY_CHANGE_LINE),
                song -> lineKeyOf(song, FIRST_LINE), Key.SEVEN_FLATS),
            new KeyEditCase("a line key change that deletes a key change on an inheriting line",
                Key.TWO_SHARPS, List.of(ONE_NOTE_LINE, KEY_CHANGE_LINE),
                song -> lineKeyOf(song, FIRST_LINE), Key.FOUR_SHARPS),
            new KeyEditCase("a line key change that widens the cautionary on the line before",
                DOCUMENT_KEY, List.of(DENSE_LINE, ONE_NOTE_LINE),
                song -> lineKeyOf(song, SECOND_LINE), EDITED_KEY),
            new KeyEditCase("a line key change that makes the own key of the next line redundant",
                () -> songWithKeyedSecondLine(EDITED_KEY, ONE_NOTE_LINE, E_THEN_DENSE_LINE),
                song -> lineKeyOf(song, FIRST_LINE), EDITED_KEY),
            new KeyEditCase("a key change inserted between two notes, behind the barline it needs",
                DOCUMENT_KEY, List.of(TWO_NOTE_LINE, DENSE_LINE),
                song -> betweenFirstTwoNotesOf(song, FIRST_LINE), EDITED_KEY),
            new KeyEditCase("an inserted key change that makes a later key change cancel more",
                Key.TWO_SHARPS, List.of(TWO_NOTES_THEN_KEY_CHANGE_LINE),
                song -> betweenFirstTwoNotesOf(song, FIRST_LINE), Key.SEVEN_FLATS),
            new KeyEditCase("an inserted key change that deletes a later key change",
                Key.TWO_SHARPS, List.of(TWO_NOTES_THEN_KEY_CHANGE_LINE),
                song -> betweenFirstTwoNotesOf(song, FIRST_LINE), Key.FOUR_SHARPS),
            new KeyEditCase("a key change swapped for one establishing a wider key",
                DOCUMENT_KEY, List.of(KEY_CHANGE_LINE, DENSE_LINE),
                KeyEditFitCalculatorTest::keyChangeIn, EDITED_KEY),
            new KeyEditCase("a swapped key change that makes a later key change cancel more",
                Key.TWO_SHARPS, List.of(TWO_KEY_CHANGES_LINE),
                KeyEditFitCalculatorTest::keyChangeIn, Key.SEVEN_FLATS),
            new KeyEditCase("a key change inserted in front of a note that a tie from the line before ends on",
                KeyEditFitCalculatorTest::songWithTieOntoSecondLine,
                song -> new KeyChangeSite.NewPosition(song.getLine(SECOND_LINE), INSERTION_INDEX), EDITED_KEY),
            new KeyEditCase("a key change given the key in front of it, which deletes it",
                Key.TWO_SHARPS, List.of(KEY_CHANGE_LINE), KeyEditFitCalculatorTest::keyChangeIn, Key.TWO_SHARPS));
    }

    /**
     * The first line ends in a note tied to the first note of the second line, which stands behind a
     * barline, holds no lyric, and has a long syllable behind it.
     */
    private static Song songWithTieOntoSecondLine() {
        return buildSong(
            line -> {
                line.line().setKey(DOCUMENT_KEY);
                var anchor = syllable("a", SyllableEnd.WORD_END);
                line.append(anchor);
                line.line().addTie(anchor);
            },
            line -> {
                line.append(singleBarline());
                line.append(crotchet());
                line.append(syllable("supercalifragilistic", SyllableEnd.WORD_END));
            });
    }

    static Stream<FullLineCase> fullLineCases() {
        return Stream.of(
            new FullLineCase(
                new KeyEditCase("a line key change before a full line with a key of its own",
                    () -> songWithKeyedSecondLine(Key.ONE_FLAT, ONE_NOTE_LINE, FULL_LINE),
                    song -> lineKeyOf(song, FIRST_LINE), EDITED_KEY),
                SECOND_LINE),
            new FullLineCase(
                new KeyEditCase("a key change inserted in the middle of the line after a full line",
                    DOCUMENT_KEY, List.of(FULL_LINE, TWO_NOTE_LINE),
                    song -> betweenFirstTwoNotesOf(song, SECOND_LINE), EDITED_KEY),
                FIRST_LINE),
            new FullLineCase(
                new KeyEditCase("a swapped key change before a full line that inherits a later key change",
                    DOCUMENT_KEY, List.of(TWO_KEY_CHANGES_LINE, FULL_LINE),
                    KeyEditFitCalculatorTest::keyChangeIn, EDITED_KEY),
                SECOND_LINE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fullLineCases")
    void testAFullLineThatTheEditDoesNotChangeDoesNotRefuseTheEdit(FullLineCase testCase) {
        var keyEditCase = testCase.keyEditCase();
        var song = atLineWidth(FULL_LINE_WIDTH_SS, keyEditCase.newSong());

        assertThat(lineFits(song.getLine(testCase.fullLineIndex())))
            .as("the line that the edit does not change fits")
            .isFalse();
        assertThat(judge(keyEditCase.editOf(song))).isEqualTo(KeyEditFitCalculator.Verdict.FITS);
    }

    @Test
    void testCasesCoverEveryKindOfSite() {
        assertThat(keyEditCases().<Class<?>>map(testCase -> testCase.site().apply(testCase.newSong().get()).getClass()))
            .containsAll(List.of(KeyChangeSite.class.getPermittedSubclasses()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyEditCases")
    void testAKeyEditIsAcceptedExactlyWhereEveryLineItChangesFits(KeyEditCase testCase) {
        var verdicts = lineWidths()
            .mapToObj(lineWidthSs -> atLineWidth(lineWidthSs, () -> {
                var songBefore = testCase.newSong().get();
                var songLeft = testCase.newSong().get();
                songLeft.withModification(testCase.editOf(songLeft)::apply);

                return new VerdictAt(
                    lineWidthSs,
                    judge(testCase.editOf(songBefore)) == KeyEditFitCalculator.Verdict.FITS,
                    everyLineFits(songLeft));
            }))
            .toList();

        assertThat(verdicts).allSatisfy(verdict ->
            assertThat(verdict.editFits())
                .as("at a line width of %s ss", verdict.lineWidthSs())
                .isEqualTo(verdict.leftSongFits()));
        assertThat(verdicts)
            .as("the widths measured include one where the edit overflows and one where it fits")
            .anySatisfy(verdict -> assertThat(verdict.leftSongFits()).isFalse())
            .anySatisfy(verdict -> assertThat(verdict.leftSongFits()).isTrue());
    }
}
