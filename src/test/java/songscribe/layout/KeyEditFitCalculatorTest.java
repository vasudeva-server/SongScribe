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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeSite;
import songscribe.dom.KeyEdit;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SongFactory.LineBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.setLineWidth;
import static songscribe.dom.SongFactory.songWithKeyedSecondLine;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * Which lines a key edit is measured over, and that the measurement agrees with the layout the
 * edit leaves.
 *
 * <p>A change to a line's own key is measured at every line width in a range over two songs that
 * differ only in whether their dense second line inherits the edited key or has one of its own. A
 * second line that inherits is re-keyed by the edit and so is measured; one with a key of its own
 * is not. So an edit the inheriting song accepts is one the keyed song accepts too, and at some
 * width the inheriting song's second line is what refuses it.
 *
 * <p>Every kind of key edit is measured at every width against the song that it leaves once
 * committed, each of whose lines is solved as the committed layout solves it: the query accepts
 * exactly where every line of that song fits.
 */
class KeyEditFitCalculatorTest extends UnitTest {

    /** The key the first line establishes before the edit. */
    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    /** The key the edit establishes: the widest there is, so the header it puts on an inheriting line is too. */
    private static final Key EDITED_KEY = Key.SEVEN_SHARPS;

    /** The key the dense second line establishes in the song where it does not inherit. */
    private static final Key FOLLOWER_OWN_KEY = Key.ONE_FLAT;

    /** How many notes the second line holds: far more than the first, so it is the line that overflows. */
    private static final int DENSE_NOTE_COUNT = 24;

    /** Between the first line's two notes, where an inserted key change needs a barline in front of it. */
    private static final int INSERTION_INDEX = 1;

    /** Where {@link songscribe.dom.SongFactory#notesAroundKeyChange} puts its key change. */
    private static final int KEY_CHANGE_INDEX = 2;

    private static final double NARROWEST_LINE_WIDTH_SS = 5.0;
    private static final double WIDEST_LINE_WIDTH_SS = 200.0;

    private static final int LYRICS_FONT_SIZE = 12;

    /** The notes here hold no lyrics, so the lyrics font measures nothing. */
    private static final LyricMeasurement LYRIC_MEASUREMENT = new LyricMeasurement(
        LyricRenderMetrics.forFont(new Font(Font.SANS_SERIF, Font.PLAIN, LYRICS_FONT_SIZE)), Script.LATIN);

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    private static final String ONE_NOTE_LINE = "N";

    /** Enough notes that this line, rather than the other line of its song, is the one that overflows. */
    private static final String DENSE_LINE = "N N N N N N N N N N N N";

    /** Its second note, at the position of the note of {@link #ONE_NOTE_LINE}, has a note in front of it. */
    private static final String E_THEN_DENSE_LINE = "4 " + DENSE_LINE;

    /** A line with a key change to four sharps at {@link #KEY_CHANGE_INDEX}. */
    private static final String KEY_CHANGE_LINE = "N | K:FOUR_SHARPS N";

    /** As {@link #KEY_CHANGE_LINE}, with room for a key change in front of the one it holds. */
    private static final String TWO_NOTES_THEN_KEY_CHANGE_LINE = "N N | K:FOUR_SHARPS N";

    /** A first line holding one note. */
    private static final LineBuilder ONE_NOTE = line -> line.append(crotchet());

    /**
     * The line-key edit measured at one line width, over both songs.
     *
     * @param lineWidthSs            the line width measured at
     * @param inheritingFollowerFits whether the edit fits when the second line inherits
     * @param keyedFollowerFits      whether it fits when the second line has a key of its own
     */
    private record FitsAt(double lineWidthSs, boolean inheritingFollowerFits, boolean keyedFollowerFits) {}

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

    private List<FitsAt> measurements;

    @BeforeAll
    void measureTheLineKeyEditAtEveryLineWidth() {
        var inheritingFollower = songWithDenseSecondLine(ONE_NOTE, null);
        var keyedFollower = songWithDenseSecondLine(ONE_NOTE, FOLLOWER_OWN_KEY);

        measurements = lineWidths()
            .mapToObj(lineWidthSs -> new FitsAt(
                lineWidthSs,
                lineKeyChangeFitsAt(inheritingFollower, lineWidthSs),
                lineKeyChangeFitsAt(keyedFollower, lineWidthSs)))
            .toList();
    }

    /**
     * A first line in {@link #DOCUMENT_KEY} holding what {@code firstLine} adds, and a second line
     * holding {@link #DENSE_NOTE_COUNT} notes.
     *
     * @param firstLine      adds the first line's elements
     * @param followerOwnKey the key the second line establishes, or null to leave it inheriting
     */
    private static Song songWithDenseSecondLine(LineBuilder firstLine, @Nullable Key followerOwnKey) {
        return buildSong(
            line -> {
                line.line().setKey(DOCUMENT_KEY);
                firstLine.build(line);
            },
            line -> {
                if (followerOwnKey != null) {
                    line.line().setKey(followerOwnKey);
                }

                for (var noteCount = 0; noteCount < DENSE_NOTE_COUNT; noteCount++) {
                    line.append(crotchet());
                }
            });
    }

    private static DoubleStream lineWidths() {
        return SongFactory.lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS);
    }

    private static boolean lineKeyChangeFitsAt(Song song, double lineWidthSs) {
        setLineWidth(song, lineWidthSs);

        return KeyEditFitCalculator.fits(
            KeyEdit.of(KeyChangeSite.lineKey(song.getLine(FIRST_LINE)), EDITED_KEY), LYRIC_MEASUREMENT);
    }

    /** Whether every line of {@code song} fits, as the committed layout solves it. */
    private static boolean everyLineFits(Song song) {
        var staffRightMarginSs = song.getLineWidthSs().value();

        for (var line : song.getLines()) {
            var columns = new ElementColumnBuilder(LYRIC_MEASUREMENT).buildColumns(line);

            if (HorizontalSpacingCalculator.solveLine(columns, line, staffRightMarginSs).isInfeasible()) {
                return false;
            }
        }

        return true;
    }

    private static KeyChangeSite lineKeyOf(Song song, int lineIndex) {
        return KeyChangeSite.lineKey(song.getLine(lineIndex));
    }

    private static KeyChangeSite keyChangeIn(Song song) {
        return KeyChangeSite.existingKeyChange(song.getLine(FIRST_LINE), KEY_CHANGE_INDEX);
    }

    private static KeyChangeSite betweenFirstTwoNotesOf(Song song) {
        return KeyChangeSite.newPosition(song.getLine(FIRST_LINE), INSERTION_INDEX);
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
                DOCUMENT_KEY, List.of("N N", DENSE_LINE),
                KeyEditFitCalculatorTest::betweenFirstTwoNotesOf, EDITED_KEY),
            new KeyEditCase("an inserted key change that makes a later key change cancel more",
                Key.TWO_SHARPS, List.of(TWO_NOTES_THEN_KEY_CHANGE_LINE),
                KeyEditFitCalculatorTest::betweenFirstTwoNotesOf, Key.SEVEN_FLATS),
            new KeyEditCase("an inserted key change that deletes a later key change",
                Key.TWO_SHARPS, List.of(TWO_NOTES_THEN_KEY_CHANGE_LINE),
                KeyEditFitCalculatorTest::betweenFirstTwoNotesOf, Key.FOUR_SHARPS),
            new KeyEditCase("a key change swapped for one establishing a wider key",
                DOCUMENT_KEY, List.of(KEY_CHANGE_LINE, DENSE_LINE),
                KeyEditFitCalculatorTest::keyChangeIn, EDITED_KEY),
            new KeyEditCase("a swapped key change that makes a later key change cancel more",
                Key.TWO_SHARPS, List.of(KEY_CHANGE_LINE + " | K:ONE_SHARP N"),
                KeyEditFitCalculatorTest::keyChangeIn, Key.SEVEN_FLATS),
            new KeyEditCase("a key change given the key in front of it, which deletes it",
                Key.TWO_SHARPS, List.of(KEY_CHANGE_LINE), KeyEditFitCalculatorTest::keyChangeIn, Key.TWO_SHARPS));
    }

    @Test
    void testAnEditThatFitsOverAnInheritingLineFitsWhenThatLineHasAKeyOfItsOwn() {
        assertThat(measurements).allSatisfy(fitsAt ->
            assertThat(!fitsAt.inheritingFollowerFits() || fitsAt.keyedFollowerFits())
                .as("at a line width of %s ss", fitsAt.lineWidthSs())
                .isTrue());
    }

    @Test
    void testALineInheritingTheEditedKeyIsMeasuredAndCanRefuseTheEdit() {
        assertThat(measurements).anySatisfy(fitsAt -> {
            assertThat(fitsAt.keyedFollowerFits()).isTrue();
            assertThat(fitsAt.inheritingFollowerFits()).isFalse();
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyEditCases")
    void testAKeyEditIsAcceptedExactlyWhereTheSongItLeavesFits(KeyEditCase testCase) {
        var songBefore = testCase.newSong().get();
        var songLeft = testCase.newSong().get();
        songLeft.withModification(testCase.editOf(songLeft)::apply);

        var verdicts = lineWidths()
            .mapToObj(lineWidthSs -> {
                setLineWidth(songBefore, lineWidthSs);
                setLineWidth(songLeft, lineWidthSs);

                return new VerdictAt(
                    lineWidthSs,
                    KeyEditFitCalculator.fits(testCase.editOf(songBefore), LYRIC_MEASUREMENT),
                    everyLineFits(songLeft));
            })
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
