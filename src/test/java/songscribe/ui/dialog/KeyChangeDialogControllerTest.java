/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.ui.dialog;

import java.awt.Font;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.KeyChangeSite;
import songscribe.dom.KeyEdit;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.layout.KeyEditFitCalculator;
import songscribe.layout.LyricMeasurement;
import songscribe.layout.LyricRenderMetrics;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.keyChangeAt;
import static songscribe.dom.SongFactory.lineWidths;
import static songscribe.dom.SongFactory.setLineWidth;

/**
 * {@link KeyChangeDialogController}: what each commit route writes, that each is one undo step,
 * and that an edit of an existing key change is measured as a swap.
 */
class KeyChangeDialogControllerTest extends UnitTest {

    private static final int LYRICS_FONT_SIZE = 12;

    private static final LyricMeasurement LYRIC_MEASUREMENT = new LyricMeasurement(
        LyricRenderMetrics.forFont(new Font(Font.SANS_SERIF, Font.PLAIN, LYRICS_FONT_SIZE)), Script.LATIN);

    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    private static final Key OTHER_KEY = Key.ONE_SHARP;

    /** The key an edit of the key change to {@link #OTHER_KEY} swaps in. */
    private static final Key SWAPPED_IN_KEY = Key.ONE_FLAT;

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    /** The index of the key change in {@link #KEY_CHANGE_TO_OTHER_KEY}. */
    private static final int KEY_CHANGE_INDEX = 2;

    /** The index between the two notes of {@link #TWO_NOTES}. */
    private static final int BETWEEN_TWO_NOTES = 1;

    /** The index behind the barline of {@link #TWO_NOTES_AND_A_BARLINE}. */
    private static final int BEHIND_THE_BARLINE = 2;

    private static final String KEY_CHANGE_TO_OTHER_KEY = "N | K:" + OTHER_KEY.name() + " N";

    private static final String TWO_NOTES = "N N";

    private static final String TWO_NOTES_AND_A_BARLINE = "N | N";

    private static final String TWO_NOTES_THEN_A_KEY_CHANGE_TO_OTHER_KEY =
        "N N | K:" + OTHER_KEY.name() + " N";

    private static final double NARROWEST_LINE_WIDTH_SS = 5.0;

    private static final double WIDEST_LINE_WIDTH_SS = 400.0;

    /**
     * What a line holds: its own key, and each element as its type, or as its key for a key change.
     */
    private record LineContents(@Nullable Key ownKey, List<Object> elements) {

        static LineContents of(Line line) {
            var elements = line.getElements().stream()
                               .map(element -> element instanceof KeyChangeElement keyChange
                                   ? (Object) keyChange.getKey()
                                   : element.getType())
                               .toList();

            return new LineContents(line.getKey(), elements);
        }
    }

    private record UndoLabelCase(String description, int lineIndex, String expectedKey) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record InsertionCase(String description, String notation, int insertionIndex) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * @param notation the one line of a song that starts in {@link #DOCUMENT_KEY}
     * @param site     builds the site the commit writes at
     * @param key      the key the commit writes
     * @param expected the line after the commit
     */
    private record StrandingCase(
        String description, String notation, Function<Line, KeyChangeSite> site, Key key, LineContents expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<StrandingCase> strandingCases() {
        var onlyNotes = List.<Object>of(ElementType.CROTCHET, ElementType.CROTCHET);

        return Stream.of(
            new StrandingCase("a line key change strands the key change behind it",
                KEY_CHANGE_TO_OTHER_KEY, KeyChangeSite.LineKey::new, OTHER_KEY,
                new LineContents(OTHER_KEY, onlyNotes)),
            new StrandingCase("a key change set to the key before it",
                KEY_CHANGE_TO_OTHER_KEY,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, KEY_CHANGE_INDEX)), DOCUMENT_KEY,
                new LineContents(DOCUMENT_KEY, onlyNotes)),
            new StrandingCase("an inserted key change strands a later one",
                TWO_NOTES_THEN_A_KEY_CHANGE_TO_OTHER_KEY,
                line -> new KeyChangeSite.NewPosition(line, BETWEEN_TWO_NOTES), OTHER_KEY,
                new LineContents(DOCUMENT_KEY, List.of(
                    ElementType.CROTCHET, ElementType.SINGLE_BARLINE, OTHER_KEY,
                    ElementType.CROTCHET, ElementType.CROTCHET))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strandingCases")
    void testACommitThatStrandsAKeyChangeRemovesItWithItsBarlineInOneUndoStep(StrandingCase testCase) {
        var song = compactSong(DOCUMENT_KEY, testCase.notation());
        var line = song.getLine(FIRST_LINE);
        var before = LineContents.of(line);

        try (var undo = new SongUndo()) {
            commit(testCase.site().apply(line), testCase.key());

            assertThat(LineContents.of(line)).as("the line after the commit").isEqualTo(testCase.expected());
            assertThat(undo.edits()).as("the edits").hasSize(1);

            undo.history().undo();

            assertThat(LineContents.of(line)).as("the line after one undo").isEqualTo(before);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("undoLabelCases")
    void testALineKeyChangeIsNamedAddOrChangeByWhetherTheLineHadAKeyOfItsOwn(UndoLabelCase testCase) {
        var song = compactSong(DOCUMENT_KEY, TWO_NOTES, TWO_NOTES);
        var line = song.getLine(testCase.lineIndex());

        try (var undo = new SongUndo()) {
            commit(new KeyChangeSite.LineKey(line), OTHER_KEY);

            assertThat(undo.edits()).as("the edits").hasSize(1);
            assertThat(undo.history().undoLabel())
                .isEqualTo(Strings.get(Strings.ACTION_EDIT_UNDO_LABELED, Strings.get(testCase.expectedKey())));
        }
    }

    static Stream<UndoLabelCase> undoLabelCases() {
        return Stream.of(
            new UndoLabelCase("a line that inherits its key is named Add",
                SECOND_LINE, Strings.ACTION_EDIT_OP_ADD_KEY),
            new UndoLabelCase("a line with a key of its own is named Change",
                FIRST_LINE, Strings.ACTION_EDIT_OP_CHANGE_KEY)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("insertionCases")
    void testAnInsertionStandsBehindABarlineAndOneUndoTakesItBack(InsertionCase testCase) {
        var song = compactSong(DOCUMENT_KEY, testCase.notation());
        var line = song.getLine(FIRST_LINE);
        var before = LineContents.of(line);

        try (var undo = new SongUndo()) {
            commit(new KeyChangeSite.NewPosition(line, testCase.insertionIndex()), OTHER_KEY);

            assertThat(LineContents.of(line)).as("the line after the insertion").isEqualTo(new LineContents(
                DOCUMENT_KEY,
                List.of(ElementType.CROTCHET, ElementType.SINGLE_BARLINE, OTHER_KEY, ElementType.CROTCHET)));
            assertThat(undo.edits()).as("the edits").hasSize(1);

            undo.history().undo();

            assertThat(LineContents.of(line)).as("the line after one undo").isEqualTo(before);
        }
    }

    static Stream<InsertionCase> insertionCases() {
        return Stream.of(
            new InsertionCase("a position after a note takes a barline first",
                TWO_NOTES, BETWEEN_TWO_NOTES),
            new InsertionCase("a position after a barline takes the key change alone",
                TWO_NOTES_AND_A_BARLINE, BEHIND_THE_BARLINE)
        );
    }

    @Test
    void testAKeyChangeEditedOnAFullLineIsMeasuredAsASwapNotAnInsertion() {
        var song = compactSong(DOCUMENT_KEY, KEY_CHANGE_TO_OTHER_KEY);
        var line = song.getLine(FIRST_LINE);
        var lineWidthSs = lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS)
            .filter(width -> swapFitsAt(song, line, width))
            .findFirst()
            .orElseThrow();
        setLineWidth(song, lineWidthSs);

        assertThat(KeyEditFitCalculator.fits(
            KeyEdit.of(new KeyChangeSite.NewPosition(line, KEY_CHANGE_INDEX), SWAPPED_IN_KEY), LYRIC_MEASUREMENT))
            .as("measured as an insertion, the edit would not fit")
            .isFalse();

        var controller = new KeyChangeDialogController(
            new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, KEY_CHANGE_INDEX)), LYRIC_MEASUREMENT);

        assertThat(controller.ops().validate().apply(SWAPPED_IN_KEY).isValid()).isTrue();
    }

    private static void commit(KeyChangeSite site, Key key) {
        new KeyChangeDialogController(site, LYRIC_MEASUREMENT).ops().commit().apply(key);
    }

    private static boolean swapFitsAt(Song song, Line line, double lineWidthSs) {
        setLineWidth(song, lineWidthSs);

        return KeyEditFitCalculator.fits(
            KeyEdit.of(new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, KEY_CHANGE_INDEX)), SWAPPED_IN_KEY), LYRIC_MEASUREMENT);
    }
}
